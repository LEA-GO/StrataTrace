using MongoDB.Driver;
using StrataTrace.Application.Abstractions;

namespace StrataTrace.Infrastructure.Cloud;

/// <summary>
/// Durable operational document database. MongoDB Atlas stores push registration
/// and operational event records independently of the Render container lifecycle.
/// </summary>
public sealed class MongoOperationalDocumentStore : IOperationalDocumentStore
{
    private readonly IMongoCollection<PushDeviceDocument> _devices;
    private readonly IMongoCollection<OperationalDocument> _events;

    public MongoOperationalDocumentStore(string connectionString, string databaseName)
    {
        if (string.IsNullOrWhiteSpace(connectionString))
            throw new ArgumentException("MongoDB connection string is required.", nameof(connectionString));
        if (string.IsNullOrWhiteSpace(databaseName))
            throw new ArgumentException("MongoDB database name is required.", nameof(databaseName));

        var database = new MongoClient(connectionString).GetDatabase(databaseName);
        _devices = database.GetCollection<PushDeviceDocument>("push_devices");
        _events = database.GetCollection<OperationalDocument>("operational_events");
    }

    public Task UpsertPushDeviceAsync(PushDeviceDocument device, CancellationToken ct = default) =>
        _devices.ReplaceOneAsync(x => x.Id == device.Id, device, new ReplaceOptions { IsUpsert = true }, ct);

    public async Task<IReadOnlyList<PushDeviceDocument>> GetPushDevicesAsync(string userId, CancellationToken ct = default) =>
        await _devices.Find(x => x.UserId == userId).ToListAsync(ct);

    public Task AppendEventAsync(OperationalDocument document, CancellationToken ct = default) =>
        _events.ReplaceOneAsync(x => x.Id == document.Id, document, new ReplaceOptions { IsUpsert = true }, ct);

    public async Task<IReadOnlyList<OperationalDocument>> GetEventsAsync(string userId, int take = 50, CancellationToken ct = default) =>
        await _events.Find(x => x.UserId == userId)
            .SortByDescending(x => x.CreatedAt)
            .Limit(Math.Clamp(take, 1, 100))
            .ToListAsync(ct);
}
