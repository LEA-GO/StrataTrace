using StrataTrace.Domain.Enums;

namespace StrataTrace.Domain.Entities;

public sealed class AuditEvent
{
    public Guid AuditId { get; set; }
    public Guid OrganisationId { get; set; }
    public Guid? UserId { get; set; }
    public string EntityType { get; set; } = string.Empty;
    public Guid EntityId { get; set; }
    public AuditAction Action { get; set; }
    public string? BeforeState { get; set; }
    public string? AfterState { get; set; }
    public string CorrelationId { get; set; } = string.Empty;
    public DateTimeOffset OccurredAt { get; set; } = DateTimeOffset.UtcNow;
}
