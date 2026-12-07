using System.IdentityModel.Tokens.Jwt;
using System.Security.Claims;
using System.Text;
using Microsoft.Extensions.Configuration;
using Microsoft.IdentityModel.Tokens;
using StrataTrace.Application.Abstractions;
using StrataTrace.Application.Contracts;

namespace StrataTrace.Infrastructure.Security;

public sealed class SessionTokenService(IConfiguration configuration) : ISessionTokenService
{
    public (string Token, DateTimeOffset ExpiresAtUtc) Create(UserDto user)
    {
        var issuer = configuration["Authentication:SessionJwt:Issuer"] ?? "StrataTrace.Api";
        var audience = configuration["Authentication:SessionJwt:Audience"] ?? "StrataTrace.Android";
        var signingKey = configuration["Authentication:SessionJwt:SigningKey"]
            ?? throw new InvalidOperationException("Session JWT signing key is not configured.");

        if (signingKey.Length < 32)
            throw new InvalidOperationException("Session JWT signing key must contain at least 32 characters.");

        var expires = DateTimeOffset.UtcNow.AddHours(2);
        var credentials = new SigningCredentials(
            new SymmetricSecurityKey(Encoding.UTF8.GetBytes(signingKey)),
            SecurityAlgorithms.HmacSha256);

        var claims = new[]
        {
            new Claim(JwtRegisteredClaimNames.Sub, user.UserId.ToString()),
            new Claim(JwtRegisteredClaimNames.Email, user.Email),
            new Claim(ClaimTypes.Name, user.DisplayName),
            new Claim(ClaimTypes.Role, user.Role),
            new Claim("organisation", user.OrganisationName),
            new Claim("organisation_id", user.OrganisationId.ToString())
        };

        var token = new JwtSecurityToken(
            issuer,
            audience,
            claims,
            notBefore: DateTime.UtcNow,
            expires: expires.UtcDateTime,
            signingCredentials: credentials);

        return (new JwtSecurityTokenHandler().WriteToken(token), expires);
    }
}
