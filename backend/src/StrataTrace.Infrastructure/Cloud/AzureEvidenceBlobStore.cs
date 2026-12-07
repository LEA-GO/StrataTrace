using Azure.Storage.Blobs;
using Azure.Storage.Blobs.Models;
using BlobDownloadResult = StrataTrace.Application.Abstractions.BlobDownloadResult;
using StrataTrace.Application.Abstractions;

namespace StrataTrace.Infrastructure.Cloud;

public sealed class AzureEvidenceBlobStore : IEvidenceBlobStore
{
    private readonly BlobContainerClient _container;
    public AzureEvidenceBlobStore(string connectionString, string containerName) {
        _container = new BlobContainerClient(connectionString, containerName);
        _container.CreateIfNotExists(PublicAccessType.None);
    }
    public async Task<BlobUploadResult> SaveAsync(Stream stream, string contentType, string extension, CancellationToken ct = default) {
        var safeExtension = extension.Trim().TrimStart('.').ToLowerInvariant();
        if (safeExtension is not ("jpg" or "jpeg" or "png" or "webp")) throw new ArgumentException("Unsupported evidence file extension.");
        var name = $"{DateTime.UtcNow:yyyy/MM/dd}/{Guid.NewGuid():N}.{safeExtension}";
        var client = _container.GetBlobClient(name);
        await client.UploadAsync(stream, new BlobUploadOptions { HttpHeaders = new BlobHttpHeaders { ContentType = contentType } }, ct);
        var props = await client.GetPropertiesAsync(cancellationToken: ct);
        return new BlobUploadResult(name, contentType, props.Value.ContentLength, client.Uri.ToString());
    }
    public async Task<BlobDownloadResult?> OpenReadAsync(string key, CancellationToken ct = default) {
        var client = _container.GetBlobClient(key);
        if (!await client.ExistsAsync(ct)) return null;
        var response = await client.DownloadStreamingAsync(cancellationToken: ct);
        return new BlobDownloadResult(response.Value.Content, response.Value.Details.ContentType ?? "application/octet-stream");
    }

}
