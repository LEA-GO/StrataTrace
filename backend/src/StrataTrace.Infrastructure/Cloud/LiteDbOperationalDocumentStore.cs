using LiteDB;
using StrataTrace.Application.Abstractions;

namespace StrataTrace.Infrastructure.Cloud;

public sealed class LiteDbOperationalDocumentStore : IOperationalDocumentStore
{
    private readonly string _connectionString;
    public LiteDbOperationalDocumentStore(string path) { _connectionString = $"Filename={path};Connection=shared"; }
    public Task UpsertPushDeviceAsync(PushDeviceDocument device, CancellationToken ct = default) {
        using var db = new LiteDatabase(_connectionString); db.GetCollection<PushDeviceDocument>("push_devices").Upsert(device); return Task.CompletedTask;
    }
    public Task<IReadOnlyList<PushDeviceDocument>> GetPushDevicesAsync(string userId, CancellationToken ct = default) {
        using var db = new LiteDatabase(_connectionString); IReadOnlyList<PushDeviceDocument> result = db.GetCollection<PushDeviceDocument>("push_devices").Find(x => x.UserId == userId).ToList(); return Task.FromResult(result);
    }
    public Task AppendEventAsync(OperationalDocument document, CancellationToken ct = default) {
        using var db = new LiteDatabase(_connectionString); db.GetCollection<OperationalDocument>("operational_events").Upsert(document); return Task.CompletedTask;
    }
    public Task<IReadOnlyList<OperationalDocument>> GetEventsAsync(string userId, int take = 50, CancellationToken ct = default) {
        using var db = new LiteDatabase(_connectionString); IReadOnlyList<OperationalDocument> result = db.GetCollection<OperationalDocument>("operational_events").Find(x => x.UserId == userId).OrderByDescending(x => x.CreatedAt).Take(Math.Clamp(take,1,100)).ToList(); return Task.FromResult(result);
    }
}
