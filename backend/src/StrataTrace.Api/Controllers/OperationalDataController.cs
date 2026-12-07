using System.Security.Claims;
using System.Text.Json;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using StrataTrace.Infrastructure.Persistence;
using StrataTrace.Domain.Entities;
using System.Security.Cryptography;
using StrataTrace.Application.Abstractions;

namespace StrataTrace.Api.Controllers;

[ApiController, Authorize, Route("api/v1")]
public sealed class OperationalDataController(IOperationalDocumentStore documents, IEvidenceBlobStore blobs, StrataTraceDbContext db) : ControllerBase
{
    public sealed record PushTokenRequest(string Token, string Platform = "android");
    public sealed record OperationalEventRequest(string Category, JsonElement Payload);

    [HttpPost("devices/push-token")]
    public async Task<IActionResult> RegisterPushToken([FromBody] PushTokenRequest request, CancellationToken ct) {
        if (string.IsNullOrWhiteSpace(request.Token) || request.Token.Length > 4096) return BadRequest(new { detail = "A valid push token is required." });
        var userId = CurrentUserId();
        var id = Convert.ToHexString(System.Security.Cryptography.SHA256.HashData(System.Text.Encoding.UTF8.GetBytes(userId + ":" + request.Token)));
        await documents.UpsertPushDeviceAsync(new(id, userId, request.Token.Trim(), request.Platform.Trim().ToLowerInvariant(), DateTimeOffset.UtcNow), ct);
        return Ok(new { registered = true });
    }

    [HttpPost("operational-events")]
    public async Task<IActionResult> AppendEvent([FromBody] OperationalEventRequest request, CancellationToken ct) {
        if (string.IsNullOrWhiteSpace(request.Category)) return BadRequest(new { detail = "Category is required." });
        var doc = new OperationalDocument(Guid.NewGuid().ToString("N"), request.Category.Trim(), CurrentUserId(), request.Payload.GetRawText(), DateTimeOffset.UtcNow);
        await documents.AppendEventAsync(doc, ct); return Created($"api/v1/operational-events/{doc.Id}", doc);
    }

    [HttpGet("operational-events")]
    public async Task<IActionResult> GetEvents([FromQuery] int take = 50, CancellationToken ct = default) => Ok(await documents.GetEventsAsync(CurrentUserId(), take, ct));

    // List observations belonging to a case in the signed-in user's organisation.
    // The mobile evidence picker needs these server IDs before it can attach photos.
    [HttpGet("monitoring-cases/{caseId:guid}/observations")]
    public async Task<IActionResult> CaseObservations(Guid caseId, CancellationToken ct)
    {
        if (!await CanAccessCase(caseId, ct)) return NotFound();

        var observations = await db.Observations.AsNoTracking()
            .Where(x => x.CaseId == caseId)
            .OrderByDescending(x => x.ObservedAt)
            .Take(100)
            .Select(x => new { x.ObservationId, x.ObservedAt, x.DefectType })
            .ToListAsync(ct);

        return Ok(observations.Select(x => new
        {
            observationId = x.ObservationId,
            observedAt = x.ObservedAt,
            defectType = x.DefectType.ToString()
        }));
    }

    [HttpPost("evidence")]
    [RequestSizeLimit(10 * 1024 * 1024 + 65536)]
    public async Task<IActionResult> UploadEvidence([FromForm] IFormFile file, [FromForm] Guid observationId, CancellationToken ct) {
        if (file is null || file.Length == 0 || file.Length > 10 * 1024 * 1024)
            return BadRequest(new { detail = "Evidence must be between 1 byte and 10 MB." });
        var observation = await db.Observations.AsNoTracking().FirstOrDefaultAsync(x => x.ObservationId == observationId, ct);
        if (observation is null) return NotFound(new { detail = "Observation not found." });
        if (!await CanAccessCase(observation.CaseId, ct)) return Forbid();
        var allowed = new Dictionary<string,string>(StringComparer.OrdinalIgnoreCase) {
            ["image/jpeg"]="jpg", ["image/png"]="png", ["image/webp"]="webp"
        };
        if (!allowed.TryGetValue(file.ContentType, out var ext)) return BadRequest(new { detail = "Unsupported evidence format." });
        await using var source = file.OpenReadStream();
        using var memory = new MemoryStream();
        await source.CopyToAsync(memory, ct);
        var bytes = memory.ToArray();
        var checksum = Convert.ToHexString(SHA256.HashData(bytes)).ToLowerInvariant();
        memory.Position = 0;
        BlobUploadResult saved;
        try
        {
            saved = await blobs.SaveAsync(memory, file.ContentType, ext, ct);
        }
        catch (Amazon.S3.AmazonS3Exception ex) when (
            ex.StatusCode == System.Net.HttpStatusCode.Forbidden)
        {
            // Storage failures must not produce an unhandled exception or
            // persist media rows that do not correspond to uploaded objects.
            return StatusCode(StatusCodes.Status503ServiceUnavailable, new {
                detail = "Evidence storage rejected the upload. Check Supabase S3 signing, bucket access and credentials."
            });
        }
        var entity = new MediaEvidence {
            MediaId = Guid.NewGuid(), ObservationId = observationId, ObjectKey = saved.BlobName,
            Sha256 = checksum, MediaType = file.ContentType,
            CapturedAt = DateTimeOffset.UtcNow, UploadState = "UPLOADED"
        };
        db.MediaEvidence.Add(entity);
        await db.SaveChangesAsync(ct);
        return Created($"api/v1/evidence/{entity.MediaId}", new {
            mediaId = entity.MediaId, observationId, fileName = file.FileName,
            contentType = file.ContentType, length = saved.Length, sha256 = checksum,
            uploadedAt = entity.CreatedAt
        });
    }

    [HttpGet("observations/{observationId:guid}/evidence")]
    public async Task<IActionResult> ObservationEvidence(Guid observationId, CancellationToken ct) {
        var exists = await db.Observations.AsNoTracking().AnyAsync(x => x.ObservationId == observationId, ct);
        if (!exists) return NotFound();
        var caseId = await db.Observations.AsNoTracking()
            .Where(x => x.ObservationId == observationId).Select(x => x.CaseId).FirstAsync(ct);
        if (!await CanAccessCase(caseId, ct)) return Forbid();
        var media = await db.MediaEvidence.AsNoTracking().Where(x => x.ObservationId == observationId)
            .OrderByDescending(x => x.CreatedAt).Select(x => new {
                mediaId = x.MediaId, observationId = x.ObservationId,
                contentType = x.MediaType, sha256 = x.Sha256, uploadedAt = x.CreatedAt,
                uploadState = x.UploadState
            }).ToListAsync(ct);
        return Ok(media);
    }

    [HttpGet("monitoring-cases/{caseId:guid}/evidence")]
    public async Task<IActionResult> CaseEvidence(Guid caseId, CancellationToken ct) {
        var exists = await db.MonitoringCases.AsNoTracking().AnyAsync(x => x.CaseId == caseId, ct);
        if (!exists) return NotFound();
        if (!await CanAccessCase(caseId, ct)) return Forbid();
        var media = await (from evidence in db.MediaEvidence.AsNoTracking()
                           join observation in db.Observations.AsNoTracking()
                           on evidence.ObservationId equals observation.ObservationId
                           where observation.CaseId == caseId
                           orderby evidence.CreatedAt descending
                           select new { mediaId = evidence.MediaId, observationId = evidence.ObservationId,
                               contentType = evidence.MediaType, sha256 = evidence.Sha256,
                               uploadedAt = evidence.CreatedAt, uploadState = evidence.UploadState })
                           .ToListAsync(ct);
        return Ok(media);
    }

    [HttpGet("evidence/{mediaId:guid}/content")]
    public async Task<IActionResult> DownloadEvidence(Guid mediaId, CancellationToken ct) {
        var record = await (from media in db.MediaEvidence.AsNoTracking()
                            join observation in db.Observations.AsNoTracking()
                            on media.ObservationId equals observation.ObservationId
                            where media.MediaId == mediaId
                            select new { media.ObjectKey, media.MediaType, observation.CaseId }).FirstOrDefaultAsync(ct);
        if (record is null) return NotFound();
        if (!await CanAccessCase(record.CaseId, ct)) return Forbid();
        var downloaded = await blobs.OpenReadAsync(record.ObjectKey, ct);
        if (downloaded is null) return NotFound(new { detail = "Evidence object is unavailable." });
        Response.Headers.CacheControl = "private, no-store";
        return File(downloaded.Content, record.MediaType.StartsWith("image/", StringComparison.OrdinalIgnoreCase)
            ? record.MediaType : "application/octet-stream");
    }

    private async Task<bool> CanAccessCase(Guid caseId, CancellationToken ct) {
        var userId = CurrentUserId();
        if (!Guid.TryParse(userId, out var parsedId)) return false;
        var organisation = await db.Users.AsNoTracking().Where(x => x.UserId == parsedId && x.IsActive)
            .Select(x => (Guid?)x.OrganisationId).FirstOrDefaultAsync(ct);
        if (organisation is null) return false;
        return await (from c in db.MonitoringCases.AsNoTracking()
                      join e in db.Elements.AsNoTracking() on c.ElementId equals e.ElementId
                      join structure in db.Structures.AsNoTracking() on e.StructureId equals structure.StructureId
                      where c.CaseId == caseId && structure.OrganisationId == organisation.Value
                      select c.CaseId).AnyAsync(ct);
    }

    private string CurrentUserId() => User.FindFirstValue(ClaimTypes.NameIdentifier) ?? User.FindFirstValue("sub") ?? throw new UnauthorizedAccessException("Authenticated user identifier is missing.");
}
