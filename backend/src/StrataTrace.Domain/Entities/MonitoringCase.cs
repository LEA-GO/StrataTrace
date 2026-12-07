using System.ComponentModel.DataAnnotations;
using StrataTrace.Domain.Enums;

namespace StrataTrace.Domain.Entities;

public sealed class MonitoringCase
{
    public Guid CaseId { get; set; }
    [MaxLength(30)] public required string CaseCode { get; set; }
    public Guid ElementId { get; set; }
    public Element? Element { get; set; }
    public Guid OpenedByUserId { get; set; }
    [MaxLength(180)] public required string Title { get; set; }
    public DefectCategory DefectCategory { get; set; }
    public CaseStatus Status { get; set; } = CaseStatus.Open;
    public Severity Severity { get; set; }
    public DateTimeOffset OpenedAt { get; set; } = DateTimeOffset.UtcNow;
    public DateTimeOffset? ClosedAt { get; set; }
    public long Version { get; set; } = 1;
    public ICollection<Observation> Observations { get; set; } = new List<Observation>();
    public ICollection<Review> Reviews { get; set; } = new List<Review>();
}
