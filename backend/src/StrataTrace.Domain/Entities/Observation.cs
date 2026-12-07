using StrataTrace.Domain.Enums;

namespace StrataTrace.Domain.Entities;

public sealed class Observation
{
    public Guid ObservationId { get; set; }
    public Guid CaseId { get; set; }
    public MonitoringCase? Case { get; set; }
    public Guid InspectorUserId { get; set; }
    public DateTimeOffset ObservedAt { get; set; }
    public DefectType DefectType { get; set; }
    public Orientation? Orientation { get; set; }
    public string? Notes { get; set; }
    public Guid? SupersedesObservationId { get; set; }
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
    public long Version { get; set; } = 1;
    public ICollection<Measurement> Measurements { get; set; } = new List<Measurement>();
    public ICollection<MediaEvidence> MediaEvidence { get; set; } = new List<MediaEvidence>();
}
