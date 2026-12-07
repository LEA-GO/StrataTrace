using System.Security.Claims;
using FirebaseAdmin;
using FirebaseAdmin.Auth;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using StrataTrace.Application.Abstractions;
using StrataTrace.Application.Contracts;
using StrataTrace.Domain.Entities;
using StrataTrace.Domain.Enums;
using StrataTrace.Infrastructure.Persistence;

namespace StrataTrace.Api.Controllers;

// A Firebase ID token is verified server-side; passwords never pass through this API.
[ApiController]
[Route("api/v1/auth/firebase")]
public sealed class FirebaseSessionController(
    StrataTraceDbContext db,
    ISessionTokenService sessions,
    ILogger<FirebaseSessionController> logger) : ControllerBase
{
    public sealed record ExchangeRequest(string IdToken);

    [HttpPost("exchange")]
    public async Task<ActionResult<AuthExchangeResponse>> Exchange(
        [FromBody] ExchangeRequest request, CancellationToken cancellationToken)
    {
        if (string.IsNullOrWhiteSpace(request.IdToken))
            return BadRequest(new { code = "MISSING_ID_TOKEN" });
        if (FirebaseApp.DefaultInstance is null)
            return StatusCode(503, new { code = "FIREBASE_AUTH_NOT_CONFIGURED" });

        FirebaseToken token;
        try
        {
            token = await FirebaseAuth.DefaultInstance.VerifyIdTokenAsync(request.IdToken, true);
        }
        catch (FirebaseAuthException)
        {
            return Unauthorized(new { code = "INVALID_OR_REVOKED_FIREBASE_TOKEN" });
        }

        var claims = token.Claims;
        var email = claims.TryGetValue("email", out var emailValue)
            ? emailValue?.ToString()?.Trim().ToLowerInvariant() : null;
        var emailVerified = claims.TryGetValue("email_verified", out var verified) &&
            string.Equals(verified?.ToString(), "true", StringComparison.OrdinalIgnoreCase);
        if (string.IsNullOrWhiteSpace(email) || !emailVerified)
            return Unauthorized(new { code = "EMAIL_VERIFICATION_REQUIRED" });

        var externalSubject = "firebase:" + token.Uid;
        var displayName = claims.TryGetValue("name", out var name) &&
            !string.IsNullOrWhiteSpace(name?.ToString())
            ? name!.ToString()!.Trim() : email.Split('@')[0];
        if (displayName.Length > 120) displayName = displayName[..120];

        // Match a verified identity first. Existing SSO users with an unambiguous
        // matching verified email can return to their existing organisation.
        var user = await db.Users.Include(x => x.Organisation)
            .FirstOrDefaultAsync(x => x.ExternalSubject == externalSubject, cancellationToken);
        if (user is null)
        {
            var matches = await db.Users.Include(x => x.Organisation)
                .Where(x => x.Email.ToLower() == email)
                .Take(2).ToListAsync(cancellationToken);
            if (matches.Count > 1)
                return Conflict(new { code = "ACCOUNT_AMBIGUOUS", message = "Contact your organisation administrator." });
            user = matches.SingleOrDefault();
        }

        if (user is null)
        {
            var organisation = new Organisation
            {
                OrganisationId = Guid.NewGuid(),
                Name = $"{displayName}'s Workspace"
            };
            user = new User
            {
                UserId = Guid.NewGuid(), OrganisationId = organisation.OrganisationId,
                Organisation = organisation, ExternalSubject = externalSubject,
                Email = email, DisplayName = displayName, Role = UserRole.Inspector
            };
            db.Users.Add(user);
        }
        else if (!user.IsActive)
        {
            return StatusCode(403, new { code = "ACCOUNT_DISABLED" });
        }
        else
        {
            // Keep existing SSO external subjects unchanged for cross-provider sign-in.
            if (user.ExternalSubject.StartsWith("firebase:", StringComparison.Ordinal))
                user.ExternalSubject = externalSubject;
            user.DisplayName = displayName;
            user.UpdatedAt = DateTimeOffset.UtcNow;
        }

        db.AuditEvents.Add(new AuditEvent
        {
            AuditId = Guid.NewGuid(), OrganisationId = user.OrganisationId,
            UserId = user.UserId, EntityType = nameof(User), EntityId = user.UserId,
            Action = AuditAction.Login, CorrelationId = HttpContext.TraceIdentifier
        });
        await db.SaveChangesAsync(cancellationToken);
        var dto = new UserDto(user.UserId, user.DisplayName, user.Email,
            user.Role.ToString(), user.Organisation?.Name ?? "StrataTrace", user.OrganisationId);
        var (jwt, expiry) = sessions.Create(dto);
        logger.LogInformation("Verified Firebase session issued for {UserId}", user.UserId);
        return Ok(new AuthExchangeResponse(jwt, expiry, dto));
    }
}
