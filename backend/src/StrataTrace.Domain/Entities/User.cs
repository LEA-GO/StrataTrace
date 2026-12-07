using System.ComponentModel.DataAnnotations;
using StrataTrace.Domain.Enums;

namespace StrataTrace.Domain.Entities;

public sealed class User
{
    public Guid UserId { get; set; }
    public Guid OrganisationId { get; set; }
    public Organisation? Organisation { get; set; }
    [MaxLength(200)] public required string ExternalSubject { get; set; }
    [MaxLength(320)] public required string Email { get; set; }
    [MaxLength(120)] public required string DisplayName { get; set; }
    public UserRole Role { get; set; } = UserRole.Inspector;
    [MaxLength(10)] public string Locale { get; set; } = "en-ZA";
    public bool IsActive { get; set; } = true;
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
    public DateTimeOffset UpdatedAt { get; set; } = DateTimeOffset.UtcNow;
}
