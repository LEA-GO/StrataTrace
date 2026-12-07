using System.Collections.Concurrent;
using System.Security.Claims;
using StrataTrace.Application.Abstractions;

namespace StrataTrace.Infrastructure.Security;

public sealed class OneTimeCodeStore : IOneTimeCodeStore
{
    private sealed record Entry(ClaimsPrincipal Principal, DateTimeOffset ExpiresAt);

    private readonly ConcurrentDictionary<string, Entry> _codes = new();

    public string Create(ClaimsPrincipal principal)
    {
        Prune();
        var code = Convert.ToHexString(Guid.NewGuid().ToByteArray()) +
                   Convert.ToHexString(Guid.NewGuid().ToByteArray());

        _codes[code] = new Entry(principal, DateTimeOffset.UtcNow.AddMinutes(2));
        return code;
    }

    public ClaimsPrincipal? Consume(string code)
    {
        if (!_codes.TryRemove(code, out var entry))
            return null;

        return entry.ExpiresAt >= DateTimeOffset.UtcNow
            ? entry.Principal
            : null;
    }

    private void Prune()
    {
        var now = DateTimeOffset.UtcNow;
        foreach (var pair in _codes)
        {
            if (pair.Value.ExpiresAt < now)
                _codes.TryRemove(pair.Key, out _);
        }
    }
}
