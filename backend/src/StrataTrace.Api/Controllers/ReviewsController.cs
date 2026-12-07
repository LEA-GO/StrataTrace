using System.Security.Claims;
using Microsoft.AspNetCore.Authentication;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using StrataTrace.Application.Contracts;
using StrataTrace.Application.Abstractions;
using StrataTrace.Api.Services;
using System.Text.Json;
using StrataTrace.Domain.Entities;
using StrataTrace.Domain.Enums;
using StrataTrace.Infrastructure.Persistence;

namespace StrataTrace.Api.Controllers;

[Authorize]
[ApiController]
[Route("api/v1/reviews")]
public sealed class ReviewsController(
    StrataTraceDbContext db,
    ILogger<ReviewsController> logger) : ControllerBase
{
    [HttpPost]
    public async Task<ActionResult<ReviewResponse>> Create(
        [FromBody] ReviewRequest request,
        CancellationToken cancellationToken)
    {
        if (string.IsNullOrWhiteSpace(request.Decision))
            return ValidationProblem("Engineer review decision is required.");

        if (string.IsNullOrWhiteSpace(request.Comments))
            return ValidationProblem("Engineer comments are required.");

        var comments = request.Comments.Trim();

        if (comments.Length < 10)
            return ValidationProblem("Engineer comments must contain at least 10 characters.");

        if (comments.Length > 1000)
            return ValidationProblem("Engineer comments must be 1000 characters or fewer.");

        if (!Enum.TryParse<ReviewDecision>(request.Decision.Trim(), true, out var decision))
            return ValidationProblem("Unsupported engineer review decision.");

        var monitoringCase = await db.MonitoringCases
            .FirstOrDefaultAsync(x => x.CaseId == request.CaseId && x.Element!.Structure!.OrganisationId == Guid.Parse(User.FindFirstValue("organisation_id")!), cancellationToken);

        if (monitoringCase is null)
            return NotFound();

        var userId = CurrentUserId();
        var role = User.FindFirstValue(ClaimTypes.Role);

        // In a configured production SSO deployment this enforces the role claim.
        // The development seed allows the prototype workflow to be exercised locally.
        if (role != "Engineer" && role != "Administrator")
        {
            return Forbid();
        }

        var review = new Review
        {
            ReviewId = Guid.NewGuid(),
            CaseId = request.CaseId,
            ReviewerUserId = userId,
            Decision = decision,
            Comments = comments,
            DueAt = request.DueAt
        };

        monitoringCase.Status = decision switch
        {
            ReviewDecision.Escalate => CaseStatus.Escalated,
            ReviewDecision.Close => CaseStatus.Closed,
            ReviewDecision.Monitor => CaseStatus.Monitoring,
            ReviewDecision.RequestEvidence => CaseStatus.ReviewRequired,
            ReviewDecision.Return => CaseStatus.ReviewRequired,
            _ => monitoringCase.Status
        };

        monitoringCase.Version++;

        db.Reviews.Add(review);
        db.AuditEvents.Add(new AuditEvent
        {
            AuditId = Guid.NewGuid(),
            OrganisationId = Guid.TryParse(User.FindFirstValue("organisation_id"), out var orgId) ? orgId : throw new UnauthorizedAccessException("Missing organisation claim"),
            UserId = userId,
            EntityType = nameof(Review),
            EntityId = review.ReviewId,
            Action = decision == ReviewDecision.Escalate
                ? AuditAction.Escalated
                : AuditAction.Reviewed,
            AfterState = System.Text.Json.JsonSerializer.Serialize(new
            {
                decision = decision.ToString(),
                Comments = comments
            }),
            CorrelationId = HttpContext.TraceIdentifier
        });

        await db.SaveChangesAsync(cancellationToken);

        var eventStore = HttpContext.RequestServices.GetService<IOperationalDocumentStore>();
        if (eventStore is not null) {
            try {
                await eventStore.AppendEventAsync(new OperationalDocument(Guid.NewGuid().ToString("N"),
                    "ENGINEER_REVIEW", userId.ToString(),
                    JsonSerializer.Serialize(new { review.CaseId, review.ReviewId, decision = decision.ToString() }),
                    DateTimeOffset.UtcNow), cancellationToken);
            } catch (Exception error) { logger.LogWarning(error, "Unable to save operational activity"); }
        }
        var alerts = HttpContext.RequestServices.GetService<PushAlertService>();
        if (alerts is not null)
            await alerts.SendAsync(userId.ToString(), "Engineer review saved",
                $"Review completed for case {monitoringCase.CaseCode}.", cancellationToken, "review");

        logger.LogInformation(
            "Review {ReviewId} recorded for case {CaseId} with decision {Decision}.",
            review.ReviewId,
            review.CaseId,
            review.Decision);

        return Ok(new ReviewResponse(
            review.ReviewId,
            review.CaseId,
            review.Decision.ToString().ToUpperInvariant(),
            monitoringCase.Status.ToString().ToUpperInvariant(),
            monitoringCase.Version,
            review.ReviewedAt));
    }

    private Guid CurrentUserId()
    {
        var sub = User.FindFirstValue(ClaimTypes.NameIdentifier) ?? User.FindFirstValue("sub");
        return Guid.TryParse(sub, out var id) ? id : throw new UnauthorizedAccessException("Missing authenticated user ID");
    }
}
