using Microsoft.AspNetCore.Authorization;
using System.Security.Claims;
using StrataTrace.Domain.Entities;
using StrataTrace.Domain.Enums;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using StrataTrace.Application.Contracts;
using StrataTrace.Infrastructure.Persistence;

namespace StrataTrace.Api.Controllers;

[Authorize]
[ApiController]
[Route("api/v1/structures")]
public sealed class StructuresController(StrataTraceDbContext db) : ControllerBase
{
    private Guid OrganisationId => Guid.TryParse(User.FindFirstValue("organisation_id"), out var id)
        ? id : throw new UnauthorizedAccessException("Missing organisation claim. Please sign in again.");

    public sealed record CreateStructureRequest(string Name, string AssetCode, string Type,
        decimal Latitude, decimal Longitude, string? Address);

    [HttpPost]
    public async Task<ActionResult<StructureDto>> Create([FromBody] CreateStructureRequest request, CancellationToken ct)
    {
        var name = request.Name?.Trim() ?? "";
        var code = request.AssetCode?.Trim().ToUpperInvariant() ?? "";
        if (name.Length is < 2 or > 150 || code.Length is < 3 or > 50)
            return BadRequest(new { code = "INVALID_STRUCTURE", message = "Enter a name and valid asset code." });
        if (!Enum.TryParse<StructureType>(request.Type.Replace(" ", ""), true, out var type))
            return BadRequest(new { code = "INVALID_TYPE", message = "Select a supported structure type." });
        if (request.Latitude is < -90 or > 90 || request.Longitude is < -180 or > 180)
            return BadRequest(new { code = "INVALID_COORDINATES" });
        var orgId = OrganisationId;
        if (await db.Structures.AnyAsync(x => x.OrganisationId == orgId && x.AssetCode == code, ct))
            return Conflict(new { code = "DUPLICATE_ASSET_CODE", message = "This asset code is already registered." });
        var structure = new Structure
        {
            StructureId = Guid.NewGuid(), OrganisationId = orgId, Name = name, AssetCode = code,
            Type = type, Latitude = request.Latitude, Longitude = request.Longitude,
            Address = request.Address?.Trim(), Version = 1
        };
        // A newly registered structure must offer at least one actual selectable element.
        structure.Elements.Add(new Element { ElementId = Guid.NewGuid(), StructureId = structure.StructureId,
            Label = "General inspection", Type = "Other" });
        db.Structures.Add(structure);
        await db.SaveChangesAsync(ct);
        return CreatedAtAction(nameof(GetById), new { id = structure.StructureId },
            new StructureDto(structure.StructureId, code, name, type.ToString(),
                structure.Latitude, structure.Longitude, 0, "LOW"));
    }

    [HttpGet]
    public async Task<ActionResult<IReadOnlyList<StructureDto>>> GetAll(
        CancellationToken cancellationToken)
    {
        var structures = await db.Structures
            .AsNoTracking()
            .Where(x => x.OrganisationId == OrganisationId)
            .Include(x => x.Elements)
                .ThenInclude(x => x.MonitoringCases)
            .ToListAsync(cancellationToken);

        var result = structures.Select(x =>
        {
            var cases = x.Elements.SelectMany(e => e.MonitoringCases).ToList();
            var risk = cases.Any(c => c.Severity is StrataTrace.Domain.Enums.Severity.High or StrataTrace.Domain.Enums.Severity.Critical)
                ? "HIGH"
                : "LOW";

            return new StructureDto(
   		 x.StructureId,
   		 x.AssetCode,
   		 x.Name,
   		 x.Type.ToString(),
   		 x.Latitude,
    		 x.Longitude,
   		 cases.Count(c => c.ClosedAt is null),
    		risk);
        }).ToList();

        return Ok(result);
    }

    [HttpGet("{id:guid}")]
    public async Task<ActionResult<StructureDetailDto>> GetById(
        Guid id,
        CancellationToken cancellationToken)
    {
        var structure = await db.Structures
            .AsNoTracking()
            .Include(x => x.Elements)
                .ThenInclude(x => x.MonitoringCases)
            .FirstOrDefaultAsync(x => x.StructureId == id && x.OrganisationId == OrganisationId, cancellationToken);

        if (structure is null)
            return NotFound();

        var elements = structure.Elements.Select(e =>
        {
            var cases = e.MonitoringCases.ToList();
            return new ElementDto(
                e.ElementId,
                e.Label,
                e.Type,
                $"{cases.Count} active monitoring cases",
                cases.Any(c => c.Severity is StrataTrace.Domain.Enums.Severity.High or StrataTrace.Domain.Enums.Severity.Critical));
        }).ToList();

        var lastObservation = await db.Observations.AsNoTracking()
            .Where(o => db.MonitoringCases.Any(c => c.CaseId == o.CaseId &&
                db.Elements.Any(e => e.ElementId == c.ElementId && e.StructureId == id)))
            .OrderByDescending(o => o.ObservedAt)
            .Select(o => (DateTimeOffset?)o.ObservedAt)
            .FirstOrDefaultAsync(cancellationToken);

        var caseDtos = structure.Elements.SelectMany(e => e.MonitoringCases)
            .OrderByDescending(x => x.Severity)
            .Select(c => new CaseDto(
                c.CaseId,
                c.CaseCode,
                c.Title,
                structure.Name,
                c.Severity.ToString().ToUpperInvariant(),
                c.Status == StrataTrace.Domain.Enums.CaseStatus.ReviewRequired
                    ? "Engineer review required"
                    : c.Status.ToString()))
            .ToList();

        return Ok(new StructureDetailDto(
    		structure.StructureId,
    		structure.AssetCode,
   		 structure.Name,
   		 structure.Type.ToString(),
   		 structure.Latitude,
   		 structure.Longitude,
   		 lastObservation?.ToString("dd MMM yyyy") ?? "No inspections recorded",
   		 caseDtos.Count,
   		 elements,
    		caseDtos));
   	 }
	
    [HttpGet("resolve/{assetCode}")]
    public async Task<ActionResult<StructureDto>> Resolve(
        string assetCode,
        CancellationToken cancellationToken)
    {
        var structure = await db.Structures
            .AsNoTracking()
            .FirstOrDefaultAsync(x => x.AssetCode == assetCode && x.OrganisationId == OrganisationId, cancellationToken);

        if (structure is null)
            return NotFound(new { code = "UNKNOWN_ASSET_CODE" });

        return Ok(new StructureDto(
    		structure.StructureId,
    		structure.AssetCode,
    		structure.Name,
    		structure.Type.ToString(),
    		structure.Latitude,
    		structure.Longitude,
    		0,
    		"OPEN"));
    }
}
