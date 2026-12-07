using StrataTrace.Domain.Enums;

namespace StrataTrace.Domain.Entities;

public sealed class Review
{
    public Guid ReviewId { get; set; }
    public Guid CaseId { get; set; }
    public MonitoringCase? Case { get; set; }
    public Guid ReviewerUserId { get; set; }
    public ReviewDecision Decision { get; set; }
    public string? Comments { get; set; }
    public DateTimeOffset ReviewedAt { get; set; } = DateTimeOffset.UtcNow;
    public DateTimeOffset? DueAt { get; set; }
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
}
