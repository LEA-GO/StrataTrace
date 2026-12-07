using StrataTrace.Application.Abstractions;

namespace StrataTrace.Infrastructure.Cloud;

public sealed class LocalEvidenceBlobStore : IEvidenceBlobStore
{
    private readonly string _root;
    public LocalEvidenceBlobStore(string root) { _root = Path.GetFullPath(root); Directory.CreateDirectory(_root); }
    public async Task<BlobUploadResult> SaveAsync(Stream stream, string contentType, string extension, CancellationToken ct = default) {
        var safeExtension = extension.Trim().TrimStart('.').ToLowerInvariant();
        if (safeExtension is not ("jpg" or "jpeg" or "png" or "webp" or "pdf")) throw new ArgumentException("Unsupported evidence file extension.");
        var name = $"{DateTime.UtcNow:yyyy/MM/dd}/{Guid.NewGuid():N}.{safeExtension}";
        var path = Path.Combine(_root, name.Replace('/', Path.DirectorySeparatorChar));
        Directory.CreateDirectory(Path.GetDirectoryName(path)!);
        await using var output = File.Create(path); await stream.CopyToAsync(output, ct);
        return new BlobUploadResult(name, contentType, output.Length, path);
    }
    public Task<BlobDownloadResult?> OpenReadAsync(string key, CancellationToken ct = default) {
        var path = Path.GetFullPath(Path.Combine(_root, key.Replace('/', Path.DirectorySeparatorChar)));
        if (!path.StartsWith(_root + Path.DirectorySeparatorChar, StringComparison.Ordinal) || !File.Exists(path))
            return Task.FromResult<BlobDownloadResult?>(null);
        var extension = Path.GetExtension(path).ToLowerInvariant();
        var mime = extension switch { ".jpg" or ".jpeg" => "image/jpeg", ".png" => "image/png", ".webp" => "image/webp", _ => "application/octet-stream" };
        return Task.FromResult<BlobDownloadResult?>(new BlobDownloadResult(File.OpenRead(path), mime));
    }

}
