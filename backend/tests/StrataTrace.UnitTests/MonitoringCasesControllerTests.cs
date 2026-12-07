using System.Text.Json;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using Microsoft.Extensions.Logging.Abstractions;
using StrataTrace.Api.Controllers;
using StrataTrace.Application.Contracts;
using StrataTrace.Application.Services;
using StrataTrace.Domain.Entities;
using StrataTrace.Domain.Enums;
using StrataTrace.Infrastructure.Persistence;
using Xunit;
using System.Security.Claims;
using Microsoft.AspNetCore.Http;
using Microsoft.Extensions.DependencyInjection;

namespace StrataTrace.UnitTests;

public sealed class MonitoringCasesControllerTests
{
    private static readonly Guid TestOrganisationId = Guid.Parse("00000000-0000-0000-0000-000000001234");

    [Fact]
    public async Task CreateCaseAndObservation_PersistAndReloadAuthoritativeState()
    {
        await using var db = CreateDbContext();

        var (structureId, elementId) =
            await SeedStructureAndElement(db);

        var controller = CreateController(db);

        var createResult = await controller.CreateCase(
            new CreateCaseRequest(
                structureId,
                elementId,
                "South joint observation test",
                "CRACKING",
                "MODERATE"),
            CancellationToken.None);

        var created = Assert.IsType<CreatedAtActionResult>(createResult.Result);
        var createdCase = Assert.IsType<CreateCaseResponse>(created.Value);

        Assert.Equal(1L, createdCase.Version);

        var observedAt = DateTimeOffset.UtcNow.AddMinutes(-1);
        var observationResult = await controller.AddObservation(
            createdCase.CaseId,
            new CreateObservationRequest(
                OperationId: Guid.NewGuid(),
                BaseVersion: createdCase.Version,
                ObservedAt: observedAt,
                DefectType: "CRACK",
                Orientation: "NORTH_EAST_SOUTH_WEST",
                WidthMm: 3.4m,
                LengthMm: 420m,
                Notes: "Crack extends beyond the previous inspection marker."),
            CancellationToken.None);

        var observationOk =
            Assert.IsType<OkObjectResult>(observationResult.Result);
        var observationResponse =
            Assert.IsType<CreateObservationResponse>(observationOk.Value);

        Assert.Equal(2L, observationResponse.CaseVersion);

        var detailResult = await controller.GetById(
            createdCase.CaseId,
            CancellationToken.None);
        var detailOk = Assert.IsType<OkObjectResult>(detailResult.Result);
        var detail = Assert.IsType<MonitoringCaseDetailDto>(detailOk.Value);

        Assert.Equal("South joint observation test", detail.Title);
        Assert.Equal("West River Bridge", detail.StructureName);
        Assert.Equal(2L, detail.Version);

        var analysisResult = await controller.GetAnalysis(
            createdCase.CaseId,
            CancellationToken.None);
        var analysisOk = Assert.IsType<OkObjectResult>(analysisResult.Result);
        var analysis = Assert.IsType<AnalysisDto>(analysisOk.Value);

        Assert.Equal(3.4m, analysis.CurrentWidthMm);
        Assert.Single(analysis.Points);

        var storedObservation = await db.Observations
            .Include(x => x.Measurements)
            .SingleAsync(x => x.CaseId == createdCase.CaseId);

        Assert.Equal(observedAt, storedObservation.ObservedAt);
        Assert.Equal(
            "Crack extends beyond the previous inspection marker.",
            storedObservation.Notes);

        var storedMeasurement = Assert.Single(storedObservation.Measurements);
        Assert.Equal(3.4m, storedMeasurement.WidthMm);
        Assert.Equal(420m, storedMeasurement.LengthMm);

        Assert.Single(
            await db.AuditEvents
                .Where(x => x.EntityId == createdCase.CaseId)
                .ToListAsync());
    }

    [Fact]
    public async Task CreateCase_ElementFromAnotherStructure_ReturnsBadRequest()
    {
        await using var db = CreateDbContext();

        var (_, elementId) = await SeedStructureAndElement(db);
        var controller = CreateController(db);

        var result = await controller.CreateCase(
            new CreateCaseRequest(
                Guid.NewGuid(),
                elementId,
                "Mismatched structure element case",
                "CRACKING",
                "HIGH"),
            CancellationToken.None);

        Assert.IsType<BadRequestObjectResult>(result.Result);
        Assert.Empty(await db.MonitoringCases.ToListAsync());
        Assert.Empty(await db.AuditEvents.ToListAsync());
    }

    [Fact]
    public async Task AddObservation_StaleBaseVersion_ReturnsSyncConflict()
    {
        await using var db = CreateDbContext();

        var caseId = Guid.NewGuid();

        db.MonitoringCases.Add(new MonitoringCase
        {
            CaseId = caseId,
            CaseCode = "MC-TEST-409",
            ElementId = Guid.NewGuid(),
            OpenedByUserId = Guid.NewGuid(),
            Title = "Version conflict test case",
            DefectCategory = DefectCategory.Cracking,
            Status = CaseStatus.Open,
            Severity = Severity.Moderate,
            Version = 5
        });

        await db.SaveChangesAsync();
        await SeedCaseElement(db, caseId);

        var controller = CreateController(db);

        var request = new CreateObservationRequest(
            OperationId: Guid.NewGuid(),
            BaseVersion: 4,
            ObservedAt: DateTimeOffset.UtcNow,
            DefectType: "CRACK",
            Orientation: "NORTH_EAST_SOUTH_WEST",
            WidthMm: 1.2m,
            LengthMm: 120m,
            Notes: "Stale version test"
        );

        var result = await controller.AddObservation(
            caseId,
            request,
            CancellationToken.None
        );

        var conflict =
            Assert.IsType<ConflictObjectResult>(
                result.Result
            );

        Assert.Equal(
            409,
            conflict.StatusCode ?? 0
        );

        var payload =
            JsonSerializer.SerializeToElement(
                conflict.Value
            );

        Assert.Equal(
            "SYNC_CONFLICT",
            payload
                .GetProperty("code")
                .GetString()
        );

        Assert.Equal(
            caseId,
            payload
                .GetProperty("resourceId")
                .GetGuid()
        );

        Assert.Equal(
            4L,
            payload
                .GetProperty("clientBaseVersion")
                .GetInt64()
        );

        Assert.Equal(
            5L,
            payload
                .GetProperty("serverVersion")
                .GetInt64()
        );

        Assert.Equal(
            "USER_REVIEW_REQUIRED",
            payload
                .GetProperty("resolution")
                .GetString()
        );
    }

    [Fact]
    public async Task AddObservation_CurrentVersion_IncrementsCaseVersion()
    {
        await using var db = CreateDbContext();

        var caseId = Guid.NewGuid();

        db.MonitoringCases.Add(new MonitoringCase
        {
            CaseId = caseId,
            CaseCode = "MC-TEST-SYNC",
            ElementId = Guid.NewGuid(),
            OpenedByUserId = Guid.NewGuid(),
            Title = "Successful version test case",
            DefectCategory = DefectCategory.Cracking,
            Status = CaseStatus.Open,
            Severity = Severity.Moderate,
            Version = 5
        });

        await db.SaveChangesAsync();
        await SeedCaseElement(db, caseId);

        var controller = CreateController(db);

        var request = new CreateObservationRequest(
            OperationId: Guid.NewGuid(),
            BaseVersion: 5,
            ObservedAt: DateTimeOffset.UtcNow,
            DefectType: "CRACK",
            Orientation: "NORTH_EAST_SOUTH_WEST",
            WidthMm: 1.2m,
            LengthMm: 120m,
            Notes: "Correct version test"
        );

        var result = await controller.AddObservation(
            caseId,
            request,
            CancellationToken.None
        );

        var ok =
            Assert.IsType<OkObjectResult>(
                result.Result
            );

        var response =
            Assert.IsType<CreateObservationResponse>(
                ok.Value
            );

        Assert.Equal(
            6L,
            response.CaseVersion
        );

        var storedCase =
            await db.MonitoringCases
                .SingleAsync(
                    x => x.CaseId == caseId
                );

        Assert.Equal(
            6L,
            storedCase.Version
        );

        var storedObservation = await db.Observations
            .Include(x => x.Measurements)
            .SingleAsync(x => x.CaseId == caseId);

        Assert.Equal("Correct version test", storedObservation.Notes);

        var storedMeasurement = Assert.Single(storedObservation.Measurements);
        Assert.Equal(1.2m, storedMeasurement.WidthMm);
        Assert.Equal(120m, storedMeasurement.LengthMm);

        var syncOperation = await db.SyncOperations.SingleAsync();
        Assert.Equal(request.OperationId, syncOperation.OperationId);
        Assert.Equal(storedObservation.ObservationId, syncOperation.EntityId);
        Assert.Equal(SyncStatus.Synced, syncOperation.Status);
    }

    [Fact]
    public async Task AddObservation_InvalidMeasurement_DoesNotPersist()
    {
        await using var db = CreateDbContext();

        var caseId = Guid.NewGuid();

        db.MonitoringCases.Add(new MonitoringCase
        {
            CaseId = caseId,
            CaseCode = "MC-TEST-VALIDATION",
            ElementId = Guid.NewGuid(),
            OpenedByUserId = Guid.NewGuid(),
            Title = "Observation validation test case",
            DefectCategory = DefectCategory.Cracking,
            Status = CaseStatus.Open,
            Severity = Severity.Moderate,
            Version = 1
        });

        await db.SaveChangesAsync();
        await SeedCaseElement(db, caseId);

        var controller = CreateController(db);

        var result = await controller.AddObservation(
            caseId,
            new CreateObservationRequest(
                OperationId: Guid.NewGuid(),
                BaseVersion: 1,
                ObservedAt: DateTimeOffset.UtcNow,
                DefectType: "CRACK",
                Orientation: "NORTH_EAST_SOUTH_WEST",
                WidthMm: 1000.1m,
                LengthMm: 120m,
                Notes: "Invalid width should not be stored."),
            CancellationToken.None);

        var validation = Assert.IsAssignableFrom<ObjectResult>(result.Result);
        var problem =
            Assert.IsType<ValidationProblemDetails>(validation.Value);
        Assert.Equal(
            "Width must be between 0 and 1000 mm.",
            problem.Detail);
        Assert.Empty(await db.Observations.ToListAsync());
        Assert.Empty(await db.Measurements.ToListAsync());
        Assert.Empty(await db.SyncOperations.ToListAsync());

        var storedCase = await db.MonitoringCases.SingleAsync();
        Assert.Equal(1L, storedCase.Version);
    }

    [Fact]
    public async Task AddObservation_RepeatedOperationId_IsIdempotent()
    {
        await using var db = CreateDbContext();

        var caseId = Guid.NewGuid();
        var operationId = Guid.NewGuid();

        db.MonitoringCases.Add(new MonitoringCase
        {
            CaseId = caseId,
            CaseCode = "MC-TEST-IDEMPOTENT",
            ElementId = Guid.NewGuid(),
            OpenedByUserId = Guid.NewGuid(),
            Title = "Observation idempotency test case",
            DefectCategory = DefectCategory.Cracking,
            Status = CaseStatus.Open,
            Severity = Severity.Moderate,
            Version = 1
        });

        await db.SaveChangesAsync();
        await SeedCaseElement(db, caseId);

        var controller = CreateController(db);
        var request = new CreateObservationRequest(
            OperationId: operationId,
            BaseVersion: 1,
            ObservedAt: DateTimeOffset.UtcNow,
            DefectType: "CRACK",
            Orientation: "NORTH_EAST_SOUTH_WEST",
            WidthMm: 1.8m,
            LengthMm: 220m,
            Notes: "Retrying this operation must not create a duplicate.");

        var firstResult = await controller.AddObservation(
            caseId,
            request,
            CancellationToken.None);
        var secondResult = await controller.AddObservation(
            caseId,
            request,
            CancellationToken.None);

        var firstOk = Assert.IsType<OkObjectResult>(firstResult.Result);
        var secondOk = Assert.IsType<OkObjectResult>(secondResult.Result);
        var firstResponse =
            Assert.IsType<CreateObservationResponse>(firstOk.Value);
        var secondResponse =
            Assert.IsType<CreateObservationResponse>(secondOk.Value);

        Assert.Equal(firstResponse.ObservationId, secondResponse.ObservationId);
        Assert.Equal(2L, secondResponse.CaseVersion);
        Assert.Single(await db.Observations.ToListAsync());
        Assert.Single(await db.Measurements.ToListAsync());
        Assert.Single(await db.SyncOperations.ToListAsync());

        var storedCase = await db.MonitoringCases.SingleAsync();
        Assert.Equal(2L, storedCase.Version);
    }

    private static StrataTraceDbContext CreateDbContext()
    {
        var options =
            new DbContextOptionsBuilder<StrataTraceDbContext>()
                .UseInMemoryDatabase(
                    Guid.NewGuid().ToString()
                )
                .Options;

        return new StrataTraceDbContext(options);
    }

    private static async Task<(Guid StructureId, Guid ElementId)>
        SeedStructureAndElement(StrataTraceDbContext db)
    {
        var structureId = Guid.NewGuid();
        var elementId = Guid.NewGuid();

        db.Structures.Add(new Structure
        {
            StructureId = structureId,
            OrganisationId = TestOrganisationId,
            AssetCode = "STR-TEST-0029",
            Name = "West River Bridge",
            Type = StructureType.RoadBridge,
            Latitude = -26.2041m,
            Longitude = 28.0473m,
            LocationAccuracyM = 5m
        });

        db.Elements.Add(new Element
        {
            ElementId = elementId,
            StructureId = structureId,
            Label = "West Abutment • Element E-07",
            Type = "Retained earth support"
        });

        await db.SaveChangesAsync();
        return (structureId, elementId);
    }

    private static async Task SeedCaseElement(StrataTraceDbContext db, Guid caseId)
    {
        var monitoringCase = await db.MonitoringCases.SingleAsync(x => x.CaseId == caseId);
        var structureId = Guid.NewGuid();
        db.Structures.Add(new Structure
        {
            StructureId = structureId,
            OrganisationId = TestOrganisationId,
            AssetCode = $"STR-{caseId.ToString("N")[..12]}",
            Name = "Monitoring test structure",
            Type = StructureType.RoadBridge,
            Latitude = -26.2041m,
            Longitude = 28.0473m,
            LocationAccuracyM = 5m
        });
        db.Elements.Add(new Element
        {
            ElementId = monitoringCase.ElementId,
            StructureId = structureId,
            Label = "Monitoring test element",
            Type = "Concrete"
        });
        await db.SaveChangesAsync();
    }

    private static MonitoringCasesController CreateController(
    StrataTraceDbContext db
)
    {
        var userId = Guid.NewGuid();

        var identity =
            new ClaimsIdentity(
                new[]
                {
                new Claim(
                    ClaimTypes.NameIdentifier,
                    userId.ToString()
                ),
                new Claim("organisation_id", TestOrganisationId.ToString())
                },
                "TestAuthentication"
            );

        var httpContext =
            new DefaultHttpContext
            {
                User =
                    new ClaimsPrincipal(identity),
                RequestServices = new ServiceCollection().AddLogging().AddControllers().Services.BuildServiceProvider()
            };

        return new MonitoringCasesController(
            db,
            new RiskAnalysisService(),
            NullLogger<MonitoringCasesController>.Instance
        )
        {
            ControllerContext =
                new ControllerContext
                {
                    HttpContext = httpContext
                }
        };
    }
}
