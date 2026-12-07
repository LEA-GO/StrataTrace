using Microsoft.AspNetCore.Authorization;
using System.Security.Claims;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using StrataTrace.Application.Contracts;
using StrataTrace.Infrastructure.Persistence;

namespace StrataTrace.Api.Controllers;

[Authorize]
[ApiController]
[Route("api/v1/portfolio")]
public sealed class PortfolioController(StrataTraceDbContext db) : ControllerBase
{
    private Guid OrgId => Guid.TryParse(User.FindFirstValue("organisation_id"), out var id) ? id : throw new UnauthorizedAccessException("Missing organisation claim");

    [HttpGet]
    public async Task<ActionResult<PortfolioDto>> Get(CancellationToken cancellationToken)
    {
        var cases = await db.MonitoringCases
            .AsNoTracking()
            .Include(x => x.Element!.Structure)
            .Where(x => x.Element!.Structure!.OrganisationId == OrgId)
            .OrderByDescending(x => x.Severity)
            .Take(4)
            .ToListAsync(cancellationToken);

        var urgent = cases.Select(x => new CaseDto(
            x.CaseId,
            x.CaseCode,
            x.Title,
            x.Element?.Structure?.Name ?? "Unknown structure",
            x.Severity.ToString().ToUpperInvariant(),
            x.Status == StrataTrace.Domain.Enums.CaseStatus.ReviewRequired
                ? "Engineer review required"
                : x.Status.ToString())).ToList();

        return Ok(new PortfolioDto(
            AssignedCount: await db.Structures.CountAsync(x => x.OrganisationId == OrgId, cancellationToken),
            HighRiskCount: await db.MonitoringCases.CountAsync(
                x => x.Element!.Structure!.OrganisationId == OrgId &&
                  (x.Severity == StrataTrace.Domain.Enums.Severity.High || x.Severity == StrataTrace.Domain.Enums.Severity.Critical),
                cancellationToken),
            SyncPendingCount: 0,
            UrgentCases: urgent));
    }
}
