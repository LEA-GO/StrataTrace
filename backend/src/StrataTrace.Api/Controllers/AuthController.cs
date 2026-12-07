using System.Security.Claims;
using Microsoft.AspNetCore.Authentication;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using StrataTrace.Application.Abstractions;
using StrataTrace.Application.Contracts;
using StrataTrace.Domain.Entities;
using StrataTrace.Domain.Enums;
using StrataTrace.Infrastructure.Persistence;

namespace StrataTrace.Api.Controllers;

[ApiController]
[Route("api/v1/auth/sso")]
public sealed class AuthController(
    StrataTraceDbContext db,
    IOneTimeCodeStore codes,
    ISessionTokenService sessionTokens,
    ILogger<AuthController> logger) : ControllerBase
{
    private static readonly HashSet<string> AllowedRedirectUris =
        ["stratatrace://auth/callback"];

    [HttpGet("start/{provider}")]
    public IActionResult Start(string provider, [FromQuery] string redirectUri)
    {
        if (!AllowedRedirectUris.Contains(redirectUri))
            return BadRequest(new { code = "INVALID_REDIRECT_URI" });

        var scheme = provider.ToLowerInvariant() switch
        {
            "google" => "Google",
            "microsoft" => "Microsoft",
            _ => null
        };

        if (scheme is null)
            return BadRequest(new { code = "UNSUPPORTED_PROVIDER" });

        var properties = new AuthenticationProperties
        {
            RedirectUri = Url.Action(
                nameof(Complete),
                "Auth",
                new { redirectUri },
                Request.Scheme)!
        };

        logger.LogInformation("Starting {Provider} SSO flow.", scheme);
        return Challenge(properties, scheme);
    }

    [HttpGet("complete")]
    public async Task<IActionResult> Complete([FromQuery] string redirectUri)
    {
        if (!AllowedRedirectUris.Contains(redirectUri))
            return BadRequest(new { code = "INVALID_REDIRECT_URI" });

        var result = await HttpContext.AuthenticateAsync("ExternalCookie");
        if (!result.Succeeded || result.Principal is null)
            return Unauthorized(new { code = "EXTERNAL_AUTHENTICATION_FAILED" });

        var code = codes.Create(result.Principal);
        await HttpContext.SignOutAsync("ExternalCookie");

        return Redirect($"{redirectUri}?code={Uri.EscapeDataString(code)}");
    }

    [HttpPost("exchange")]
    public async Task<ActionResult<AuthExchangeResponse>> Exchange(
        [FromBody] AuthExchangeRequest request,
        CancellationToken cancellationToken)
    {
        var principal = codes.Consume(request.Code);
        if (principal is null)
            return Unauthorized(new { code = "INVALID_OR_EXPIRED_CODE" });

        var subject =
            principal.FindFirstValue(ClaimTypes.NameIdentifier) ??
            principal.FindFirstValue("sub");

        var email =
            principal.FindFirstValue(ClaimTypes.Email) ??
            principal.FindFirstValue("email");

        var displayName =
            principal.FindFirstValue(ClaimTypes.Name) ??
            principal.FindFirstValue("name") ??
            email;

        if (string.IsNullOrWhiteSpace(subject) || string.IsNullOrWhiteSpace(email))
            return Unauthorized(new { code = "IDENTITY_CLAIMS_INCOMPLETE" });

        // Never automatically put a new user into the first (potentially unrelated)
        // organisation. Existing users are identified by their verified provider email.
        var normalizedEmail = email.Trim().ToLowerInvariant();
        var existing = await db.Users.Include(x => x.Organisation)
            .Where(x => x.Email.ToLower() == normalizedEmail)
            .Take(2).ToListAsync(cancellationToken);
        if (existing.Count > 1)
            return Conflict(new { code = "ACCOUNT_AMBIGUOUS", message = "Contact your organisation administrator." });

        var user = existing.SingleOrDefault();
        Organisation organisation;
        if (user is null)
        {
            organisation = new Organisation
            {
                OrganisationId = Guid.NewGuid(),
                Name = $"{(displayName ?? normalizedEmail.Split('@')[0])}'s Workspace"
            };
            user = new User
            {
                UserId = Guid.NewGuid(), OrganisationId = organisation.OrganisationId,
                ExternalSubject = "sso:" + subject,
                Email = normalizedEmail,
                DisplayName = (displayName ?? normalizedEmail)[..Math.Min((displayName ?? normalizedEmail).Length, 120)],
                Role = UserRole.Inspector
            };
            db.Organisations.Add(organisation);
            db.Users.Add(user);
        }
        else
        {
            if (!user.IsActive) return Forbid();
            organisation = user.Organisation!;
            user.DisplayName = (displayName ?? user.DisplayName)[..Math.Min((displayName ?? user.DisplayName).Length, 120)];
            user.UpdatedAt = DateTimeOffset.UtcNow;
        }

        db.AuditEvents.Add(new AuditEvent
        {
            AuditId = Guid.NewGuid(),
            OrganisationId = organisation.OrganisationId,
            UserId = user.UserId,
            EntityType = nameof(User),
            EntityId = user.UserId,
            Action = AuditAction.Login,
            CorrelationId = HttpContext.TraceIdentifier
        });

        await db.SaveChangesAsync(cancellationToken);

        var dto = new UserDto(
            user.UserId,
            user.DisplayName,
            user.Email,
            user.Role.ToString(),
            organisation.Name,
            user.OrganisationId);

        var (token, expires) = sessionTokens.Create(dto);

        logger.LogInformation(
            "SSO session issued for user {UserId} from organisation {OrganisationId}.",
            user.UserId,
            user.OrganisationId);

        return Ok(new AuthExchangeResponse(token, expires, dto));
    }

    [HttpPost("dev-login")]
    public ActionResult<AuthExchangeResponse> DevelopmentLogin()
    {
        if (!HttpContext.RequestServices
                .GetRequiredService<IHostEnvironment>()
                .IsDevelopment())
        {
            return NotFound();
        }

        var user = db.Users
            .Include(x => x.Organisation)
            .First(x => x.UserId == DevelopmentSeeder.InspectorUserId);

        var dto = new UserDto(
            user.UserId,
            user.DisplayName,
            user.Email,
            user.Role.ToString(),
            user.Organisation?.Name ?? "StrataTrace",
            user.OrganisationId);

        var (token, expires) = sessionTokens.Create(dto);
        return Ok(new AuthExchangeResponse(token, expires, dto));
    }
}
