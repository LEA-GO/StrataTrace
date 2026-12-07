using StrataTrace.Application.Abstractions;
using Xunit;
using StrataTrace.Infrastructure.Cloud;

namespace StrataTrace.UnitTests;

public sealed class OperationalStorageTests
{
    [Fact]
    public async Task LocalBlobStore_SavesSupportedEvidenceWithGeneratedName()
    {
        var root = Path.Combine(Path.GetTempPath(), "stratatrace-tests", Guid.NewGuid().ToString("N"));
        try {
            var store = new LocalEvidenceBlobStore(root);
            await using var stream = new MemoryStream([1, 2, 3, 4]);
            var result = await store.SaveAsync(stream, "image/jpeg", "jpg");
            Assert.Equal(4, result.Length);
            Assert.EndsWith(".jpg", result.BlobName);
            Assert.True(File.Exists(result.Location));
        } finally { if (Directory.Exists(root)) Directory.Delete(root, true); }
    }

    [Fact]
    public async Task LocalBlobStore_ReturnsSavedEvidenceContent()
    {
        var root = Path.Combine(Path.GetTempPath(), "stratatrace-tests", Guid.NewGuid().ToString("N"));
        try
        {
            var store = new LocalEvidenceBlobStore(root);
            await using var upload = new MemoryStream([11, 22, 33]);
            var saved = await store.SaveAsync(upload, "image/png", "png");
            var downloaded = await store.OpenReadAsync(saved.BlobName);
            Assert.NotNull(downloaded);
            Assert.Equal("image/png", downloaded.ContentType);
            await using var content = downloaded.Content;
            using var output = new MemoryStream();
            await content.CopyToAsync(output);
            Assert.Equal(new byte[] { 11, 22, 33 }, output.ToArray());
        }
        finally
        {
            if (Directory.Exists(root)) Directory.Delete(root, recursive: true);
        }
    }

    [Fact]
    public async Task LocalBlobStore_RejectsExecutableExtension()
    {
        var store = new LocalEvidenceBlobStore(Path.Combine(Path.GetTempPath(), "stratatrace-tests", Guid.NewGuid().ToString("N")));
        await using var stream = new MemoryStream([1]);
        await Assert.ThrowsAsync<ArgumentException>(() => store.SaveAsync(stream, "application/octet-stream", "exe"));
    }
    [Fact]
    public async Task LiteDbStore_WritesAndReadsOperationalEvents()
    {
        var root = Path.Combine(
            Path.GetTempPath(),
            "stratatrace-tests",
            Guid.NewGuid().ToString("N")
        );
        Directory.CreateDirectory(root);
        var database = Path.Combine(root, "operational.db");

        try
        {
            var store = new LiteDbOperationalDocumentStore(database);
            var created = DateTimeOffset.UtcNow;
            var document = new OperationalDocument(
                "event-1",
                "inspection",
                "user-1",
                """{"status":"captured"}""",
                created
            );

            await store.AppendEventAsync(document);

            var result = await store.GetEventsAsync("user-1");

            var saved = Assert.Single(result);
            Assert.Equal(document.Id, saved.Id);
            Assert.Equal(document.Category, saved.Category);
            Assert.Equal(document.PayloadJson, saved.PayloadJson);
        }
        finally
        {
            if (Directory.Exists(root))
            {
                Directory.Delete(root, true);
            }
        }
    }

    [Fact]
    public async Task LiteDbStore_UpsertsAndReadsPushDevice()
    {
        var root = Path.Combine(
            Path.GetTempPath(),
            "stratatrace-tests",
            Guid.NewGuid().ToString("N")
        );
        Directory.CreateDirectory(root);
        var database = Path.Combine(root, "devices.db");

        try
        {
            var store = new LiteDbOperationalDocumentStore(database);
            var device = new PushDeviceDocument(
                "device-1",
                "user-1",
                "token-value",
                "android",
                DateTimeOffset.UtcNow
            );

            await store.UpsertPushDeviceAsync(device);

            var result = await store.GetPushDevicesAsync("user-1");

            var saved = Assert.Single(result);
            Assert.Equal(device.Id, saved.Id);
            Assert.Equal(device.Token, saved.Token);
            Assert.Equal(device.Platform, saved.Platform);
        }
        finally
        {
            if (Directory.Exists(root))
            {
                Directory.Delete(root, true);
            }
        }
    }

}
