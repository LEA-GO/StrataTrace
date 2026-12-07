using System.Security.Claims;
using StrataTrace.Application.Contracts;

namespace StrataTrace.Application.Abstractions;

public interface ISessionTokenService
{
    (string Token, DateTimeOffset ExpiresAtUtc) Create(UserDto user);
}

public interface IOneTimeCodeStore
{
    string Create(ClaimsPrincipal principal);
    ClaimsPrincipal? Consume(string code);
}
