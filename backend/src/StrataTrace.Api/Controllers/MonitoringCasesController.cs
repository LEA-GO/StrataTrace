using System.Security.Claims;
using Microsoft.AspNetCore.Authentication;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using StrataTrace.Application.Contracts;
using StrataTrace.Application.Abstractions;
using StrataTrace.Api.Services;
using System.Text.Json;
using StrataTrace.Application.Services;
using StrataTrace.Domain.Entities;
using StrataTrace.Domain.Enums;
using StrataTrace.Infrastructure.Persistence;

namespace StrataTrace.Api.Controllers;

[Authorize]
[ApiController]
[Route("api/v1/monitoring-cases")]
public sealed class MonitoringCasesController(
    StrataTraceDbContext db,
    IRiskAnalysisService riskAnalysis,
    ILogger<MonitoringCasesController> logger) : ControllerBase
{
    [HttpGet("{id:guid}")]
    public async Task<ActionResult<MonitoringCaseDetailDto>> GetById(
        Guid id,
        CancellationToken cancellationToken)
    {
        var monitoringCase = await db.MonitoringCases
            .AsNoTracking()
            .Include(x => x.Element)
                .ThenInclude(x => x!.Structure)
            .Where(x => x.CaseId == id && x.Element!.Structure!.OrganisationId == CurrentOrganisationId())
            .FirstOrDefaultAsync(cancellationToken);

        if (monitoringCase is null)
            return NotFound();

        return Ok(new MonitoringCaseDetailDto(
            monitoringCase.CaseId,
            monitoringCase.CaseCode,
            monitoringCase.Title,
            monitoringCase.Element?.Structure?.Name ?? "Unknown structure",
            monitoringCase.Severity.ToString().ToUpperInvariant(),
            monitoringCase.Status == CaseStatus.ReviewRequired
                ? "Latest obs. today • engineer review required"
                : monitoringCase.Status.ToString(),
            monitoringCase.Version));
    }

    [HttpPost]
    public async Task<ActionResult<CreateCaseResponse>> CreateCase(
        [FromBody] CreateCaseRequest request,
        CancellationToken cancellationToken)
    {
        var trimmedTitle = request.Title?.Trim() ?? string.Empty;

        if (trimmedTitle.Length is < 5 or > 180)
            return ValidationProblem("A descriptive case title between 5 and 180 characters is required.");

        if (!Enum.TryParse<DefectCategory>(request.DefectCategory, true, out var category))
            return ValidationProblem("Choose a supported defect category.");

        if (!Enum.TryParse<Severity>(request.Severity, true, out var severity))
            return ValidationProblem("Choose a supported intake severity.");

        var element = await db.Elements
            .FirstOrDefaultAsync(x => x.ElementId == request.ElementId && x.Structure!.OrganisationId == CurrentOrganisationId(), cancellationToken);

        if (element is null || element.StructureId != request.StructureId)
            return BadRequest(new { code = "ELEMENT_STRUCTURE_MISMATCH" });

        var userId = CurrentUserId();
        var uniqueCaseCode = $"MC-{Guid.NewGuid().ToString("N")[..10].ToUpperInvariant()}";

        var entity = new MonitoringCase
        {
            CaseId = Guid.NewGuid(),
            CaseCode = uniqueCaseCode,
            ElementId = request.ElementId,
            OpenedByUserId = userId,
            Title = trimmedTitle,
            DefectCategory = category,
            Severity = severity,
            Status = severity is Severity.High or Severity.Critical ? CaseStatus.ReviewRequired : CaseStatus.Open,
            Version = 1
        };

        db.MonitoringCases.Add(entity);
        db.AuditEvents.Add(Audit(entity.CaseId, userId, AuditAction.Created, new { entity.CaseCode, entity.Title }));
        await db.SaveChangesAsync(cancellationToken);

        await RecordActivity("CASE_CREATED", userId.ToString(), new { entity.CaseId, entity.CaseCode }, cancellationToken);
        logger.LogInformation("Monitoring case {CaseCode} created.", entity.CaseCode);
        return CreatedAtAction(
            nameof(GetAnalysis),
            new { id = entity.CaseId },
            new CreateCaseResponse(entity.CaseId, entity.CaseCode, entity.Version));
    }

    [HttpPost("{id:guid}/observations")]
    public async Task<ActionResult<CreateObservationResponse>> AddObservation(
        Guid id,
        [FromBody] CreateObservationRequest request,
        CancellationToken cancellationToken)
    {
        var monitoringCase = await db.MonitoringCases
            .Include(x => x.Observations)
            .ThenInclude(x => x.Measurements)
            .FirstOrDefaultAsync(x => x.CaseId == id && x.Element!.Structure!.OrganisationId == CurrentOrganisationId(), cancellationToken);

        if (monitoringCase is null)
            return NotFound();

        var existingOperation = await db.SyncOperations
            .AsNoTracking()
            .FirstOrDefaultAsync(x => x.OperationId == request.OperationId, cancellationToken);

        if (existingOperation is not null)
        {
            var existing = await db.Observations
                .AsNoTracking()
                .FirstOrDefaultAsync(
                    x => x.ObservationId == existingOperation.EntityId,
                    cancellationToken);

            var existingAnalysis = await AnalyseEntity(id, cancellationToken);

            return Ok(new CreateObservationResponse(
                existing?.ObservationId ?? Guid.Empty,
                monitoringCase.Version,
                existingAnalysis.GrowthRateMmPerDay,
                existingAnalysis.RiskTier,
                existingAnalysis.Warnings));
        }

        if (request.BaseVersion != monitoringCase.Version)
        {
            return Conflict(new
            {
                status = 409,
                code = "SYNC_CONFLICT",
                resourceId = id,
                clientBaseVersion = request.BaseVersion,
                serverVersion = monitoringCase.Version,
                resolution = "USER_REVIEW_REQUIRED"
            });
        }

        if (request.ObservedAt > DateTimeOffset.UtcNow.AddMinutes(5))
            return ValidationProblem("Observation time cannot be in the future.");

        if (request.WidthMm is null or < 0 or > 1000)
            return ValidationProblem("Width must be between 0 and 1000 mm.");

        if (request.LengthMm is null or < 0 or > 100000)
            return ValidationProblem("Length must be between 0 and 100000 mm.");

        var trimmedNotes = request.Notes?.Trim() ?? string.Empty;
        if (trimmedNotes.Length is < 10 or > 1000)
            return ValidationProblem("Observation notes must be between 10 and 1000 characters.");

        if (!Enum.TryParse<DefectType>(request.DefectType.Replace("_", ""), true, out var defectType) ||
            !Enum.IsDefined(defectType))
            return ValidationProblem("Choose a supported defect type.");

        if (string.IsNullOrWhiteSpace(request.Orientation) ||
            !Enum.TryParse<Orientation>(request.Orientation.Replace("_", ""), true, out var orientation) ||
            !Enum.IsDefined(orientation))
            return ValidationProblem("Choose a supported orientation.");

        var observation = new Observation
        {
            ObservationId = Guid.NewGuid(),
            CaseId = id,
            InspectorUserId = CurrentUserId(),
            ObservedAt = request.ObservedAt.ToUniversalTime(),
            DefectType = defectType,
            Orientation = orientation,
            Notes = trimmedNotes,
            Version = monitoringCase.Version + 1
        };

        observation.Measurements.Add(new Measurement
        {
            MeasurementId = Guid.NewGuid(),
            ObservationId = observation.ObservationId,
            WidthMm = request.WidthMm,
            LengthMm = request.LengthMm,
            Method = MeasurementMethod.VisualGauge
        });

        monitoringCase.Version++;
        db.Observations.Add(observation);
        db.SyncOperations.Add(new SyncOperation
        {
            OperationId = request.OperationId,
            UserId = CurrentUserId(),
            EntityType = nameof(Observation),
            EntityId = observation.ObservationId,
            OperationType = OperationType.Create,
            BaseVersion = request.BaseVersion,
            PayloadJson = "{}",
            Status = SyncStatus.Synced
        });

        await db.SaveChangesAsync(cancellationToken);

        var analysis = await AnalyseEntity(id, cancellationToken);
        await RecordActivity("OBSERVATION_SAVED", CurrentUserId().ToString(),
            new { CaseId = id, observation.ObservationId, analysis.RiskTier }, cancellationToken);
        if (analysis.RiskTier == "HIGH")
        {
            monitoringCase.Severity = Severity.High;
            monitoringCase.Status = CaseStatus.ReviewRequired;
            await db.SaveChangesAsync(cancellationToken);
            await RecordActivity("CRITICAL_RISK", CurrentUserId().ToString(),
                new { CaseId = id, monitoringCase.CaseCode, analysis.RiskTier }, cancellationToken);
            var alerts = HttpContext.RequestServices.GetService<PushAlertService>();
            if (alerts is not null)
                await alerts.SendAsync(CurrentUserId().ToString(), "Critical risk alert",
                    $"{monitoringCase.CaseCode} is HIGH. Engineer review required.", cancellationToken);
        }

        return Ok(new CreateObservationResponse(
            observation.ObservationId,
            monitoringCase.Version,
            analysis.GrowthRateMmPerDay,
            analysis.RiskTier,
            analysis.Warnings));
    }

    [HttpGet("{id:guid}/analysis")]
    public async Task<ActionResult<AnalysisDto>> GetAnalysis(
        Guid id,
        CancellationToken cancellationToken)
    {
        var exists = await db.MonitoringCases.AnyAsync(x => x.CaseId == id && x.Element!.Structure!.OrganisationId == CurrentOrganisationId(), cancellationToken);
        if (!exists)
            return NotFound();

        return Ok(await AnalyseEntity(id, cancellationToken));
    }

    private async Task<AnalysisDto> AnalyseEntity(Guid id, CancellationToken cancellationToken)
    {
        var measurements = await db.Observations
            .AsNoTracking()
            .Where(x => x.CaseId == id && x.Case!.Element!.Structure!.OrganisationId == CurrentOrganisationId())
            .OrderBy(x => x.ObservedAt)
            .SelectMany(x => x.Measurements.Select(m => new
            {
                x.ObservedAt,
                Width = m.WidthMm
            }))
            .Where(x => x.Width != null)
            .ToListAsync(cancellationToken);

        return riskAnalysis.Analyse(
            id,
            measurements.Select(x => (x.ObservedAt, x.Width!.Value)).ToList());
    }

    private async Task RecordActivity(string category, string userId, object payload, CancellationToken ct) {
        var store = HttpContext.RequestServices.GetService<IOperationalDocumentStore>();
        if (store is null) return;
        try {
            await store.AppendEventAsync(new OperationalDocument(Guid.NewGuid().ToString("N"),
                category, userId, JsonSerializer.Serialize(payload), DateTimeOffset.UtcNow), ct);
        } catch (Exception error) { logger.LogWarning(error, "Activity log unavailable for {Category}", category); }
    }

    private Guid CurrentUserId()
    {
        var sub = User.FindFirstValue(ClaimTypes.NameIdentifier) ?? User.FindFirstValue("sub");
        return Guid.TryParse(sub, out var id) ? id : throw new UnauthorizedAccessException("Missing authenticated user ID");
    }

    private Guid CurrentOrganisationId() => Guid.TryParse(User.FindFirstValue("organisation_id"), out var id)
        ? id : throw new UnauthorizedAccessException("Missing organisation claim");

    private AuditEvent Audit(Guid entityId, Guid userId, AuditAction action, object after) =>
        new()
        {
            AuditId = Guid.NewGuid(),
            OrganisationId = CurrentOrganisationId(),
            UserId = userId,
            EntityType = nameof(MonitoringCase),
            EntityId = entityId,
            Action = action,
            AfterState = System.Text.Json.JsonSerializer.Serialize(after),
            CorrelationId = HttpContext.TraceIdentifier
        };
}
