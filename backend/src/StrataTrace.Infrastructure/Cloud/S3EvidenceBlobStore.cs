using Amazon;
using Amazon.Runtime;
using Amazon.S3;
using Amazon.S3.Model;
using StrataTrace.Application.Abstractions;

namespace StrataTrace.Infrastructure.Cloud;

/// <summary>Private S3-compatible blob storage (Supabase Storage). Secrets stay on the API host.</summary>
public sealed class S3EvidenceBlobStore : IEvidenceBlobStore, IDisposable
{
    private readonly AmazonS3Client _client;
    private readonly string _bucket;
    public S3EvidenceBlobStore(string endpoint, string region, string bucket, string accessKey, string secretKey)
    {
        if (!Uri.TryCreate(endpoint, UriKind.Absolute, out var uri) || uri.Scheme != Uri.UriSchemeHttps)
            throw new ArgumentException("Storage endpoint must be HTTPS.", nameof(endpoint));
        _bucket = !string.IsNullOrWhiteSpace(bucket) ? bucket : throw new ArgumentException("Bucket is required.");
        _client = new AmazonS3Client(new BasicAWSCredentials(accessKey, secretKey), new AmazonS3Config
        {
            ServiceURL = endpoint.TrimEnd('/'),
            // Supabase signs the complete /storage/v1/s3/bucket/key path.
            // Never rewrite this URL to a virtual-hosted bucket address.
            AuthenticationRegion = region,
            ForcePathStyle = true,
            // AWSSDK.S3 3.7.x uploads were rejected by Supabase (SignatureDoesNotMatch).
            // v4 works; only send checksums when an operation requires them.
            RequestChecksumCalculation = RequestChecksumCalculation.WHEN_REQUIRED,
            ResponseChecksumValidation = ResponseChecksumValidation.WHEN_REQUIRED
        });
    }

    public async Task<BlobUploadResult> SaveAsync(Stream stream, string contentType, string extension, CancellationToken ct = default)
    {
        var suffix = extension.Trim().TrimStart('.').ToLowerInvariant();
        if (suffix is not ("jpg" or "jpeg" or "png" or "webp"))
            throw new ArgumentException("Only supported photo formats are accepted.");
        var expectedType = suffix switch {
            "jpg" or "jpeg" => "image/jpeg", "png" => "image/png", "webp" => "image/webp", _ => ""
        };
        if (!string.Equals(contentType, expectedType, StringComparison.OrdinalIgnoreCase))
            throw new ArgumentException("File extension and MIME type must agree.");
        var length = stream.CanSeek ? stream.Length - stream.Position : 0;
        var key = $"{DateTime.UtcNow:yyyy/MM/dd}/{Guid.NewGuid():N}.{suffix}";
        // Buffer exactly once so the SDK can send a fixed-length, repeatable PUT.
        // Avoid chunked encoding and automatic SDK payload signing differences
        // seen with some S3-compatible gateways.
        using var payload = new MemoryStream();
        await stream.CopyToAsync(payload, ct);
        length = payload.Length;
        payload.Position = 0;
        var request = new PutObjectRequest
        {
            BucketName = _bucket,
            Key = key,
            InputStream = payload,
            ContentType = expectedType,
            AutoCloseStream = false,
            UseChunkEncoding = false,
            DisablePayloadSigning = true
        };
        // One deterministic request; do not blindly retry a rejected signature.
        // Replaying an incorrectly signed request cannot repair its credentials.
        await _client.PutObjectAsync(request, ct);
        return new BlobUploadResult(key, contentType, length, key);
    }

    public async Task<BlobDownloadResult?> OpenReadAsync(string key, CancellationToken ct = default)
    {
        try
        {
            using var response = await _client.GetObjectAsync(_bucket, key, ct);
            var copy = new MemoryStream();
            await response.ResponseStream.CopyToAsync(copy, ct);
            copy.Position = 0;
            return new BlobDownloadResult(copy, response.Headers.ContentType ?? "application/octet-stream");
        }
        catch (AmazonS3Exception ex) when (ex.StatusCode == System.Net.HttpStatusCode.NotFound)
        {
            return null;
        }
    }

    public void Dispose() => _client.Dispose();
}
