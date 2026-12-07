using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using StrataTrace.Infrastructure.Persistence;

namespace StrataTrace.Api.Controllers;

[ApiController]
[Route("api/v1/health")]
public sealed class HealthController(StrataTraceDbContext db) : ControllerBase
{
    [HttpGet]
    public async Task<IActionResult> Get(CancellationToken cancellationToken)
    {
        var databaseReachable = await db.Database.CanConnectAsync(cancellationToken);
        var result = new
        {
            status = databaseReachable ? "ok" : "degraded",
            database = databaseReachable ? "reachable" : "unreachable",
            timestampUtc = DateTimeOffset.UtcNow
        };
        return databaseReachable ? Ok(result) : StatusCode(503, result);
    }
}
