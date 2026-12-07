using StrataTrace.Domain.Enums;

namespace StrataTrace.Domain.Entities;

public sealed class SyncOperation
{
    public Guid OperationId { get; set; }
    public Guid UserId { get; set; }
    public string EntityType { get; set; } = string.Empty;
    public Guid EntityId { get; set; }
    public OperationType OperationType { get; set; }
    public long BaseVersion { get; set; }
    public string PayloadJson { get; set; } = "{}";
    public SyncStatus Status { get; set; } = SyncStatus.Pending;
    public int RetryCount { get; set; }
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
    public DateTimeOffset? LastAttemptAt { get; set; }
}

public sealed class ConflictRecord
{
    public Guid ConflictId { get; set; }
    public Guid OperationId { get; set; }
    public string EntityType { get; set; } = string.Empty;
    public Guid EntityId { get; set; }
    public string ClientValueJson { get; set; } = "{}";
    public string ServerValueJson { get; set; } = "{}";
    public string Status { get; set; } = "OPEN";
    public Guid? ResolvedByUserId { get; set; }
    public DateTimeOffset? ResolvedAt { get; set; }
}

public sealed class Report
{
    public Guid ReportId { get; set; }
    public Guid CaseId { get; set; }
    public Guid GeneratedByUserId { get; set; }
    public DateTimeOffset GeneratedAt { get; set; } = DateTimeOffset.UtcNow;
    public long DataVersion { get; set; }
    public string ObjectKey { get; set; } = string.Empty;
    public string Sha256 { get; set; } = string.Empty;
}

public sealed class Notification
{
    public Guid NotificationId { get; set; }
    public Guid UserId { get; set; }
    public string Type { get; set; } = string.Empty;
    public string ResourceType { get; set; } = string.Empty;
    public Guid? ResourceId { get; set; }
    public string TitleKey { get; set; } = string.Empty;
    public string BodyKey { get; set; } = string.Empty;
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
    public DateTimeOffset? ReadAt { get; set; }
}

public sealed class Device
{
    public Guid DeviceId { get; set; }
    public Guid UserId { get; set; }
    public string FcmToken { get; set; } = string.Empty;
    public string Locale { get; set; } = "en-ZA";
    public DateTimeOffset LastSeenAt { get; set; } = DateTimeOffset.UtcNow;
    public bool IsActive { get; set; } = true;
}

public sealed class CorrectiveAction
{
    public Guid ActionId { get; set; }
    public Guid CaseId { get; set; }
    public Guid? AssignedUserId { get; set; }
    public string Title { get; set; } = string.Empty;
    public string Priority { get; set; } = "NORMAL";
    public string Status { get; set; } = "OPEN";
    public DateTimeOffset? DueAt { get; set; }
    public DateTimeOffset? CompletedAt { get; set; }
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
    public DateTimeOffset UpdatedAt { get; set; } = DateTimeOffset.UtcNow;
}
