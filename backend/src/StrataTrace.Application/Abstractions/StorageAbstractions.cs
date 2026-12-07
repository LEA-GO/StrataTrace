namespace StrataTrace.Application.Abstractions;

public sealed record OperationalDocument(string Id, string Category, string UserId, string PayloadJson, DateTimeOffset CreatedAt);
public sealed record PushDeviceDocument(string Id, string UserId, string Token, string Platform, DateTimeOffset UpdatedAt);
public sealed record BlobUploadResult(string BlobName, string ContentType, long Length, string Location);

public interface IOperationalDocumentStore
{
    Task UpsertPushDeviceAsync(PushDeviceDocument device, CancellationToken ct = default);
    Task<IReadOnlyList<PushDeviceDocument>> GetPushDevicesAsync(string userId, CancellationToken ct = default);
    Task AppendEventAsync(OperationalDocument document, CancellationToken ct = default);
    Task<IReadOnlyList<OperationalDocument>> GetEventsAsync(string userId, int take = 50, CancellationToken ct = default);
}

public sealed record BlobDownloadResult(Stream Content, string ContentType);

public interface IEvidenceBlobStore
{
    Task<BlobUploadResult> SaveAsync(Stream stream, string contentType, string extension, CancellationToken ct = default);
    Task<BlobDownloadResult?> OpenReadAsync(string key, CancellationToken ct = default);
}
