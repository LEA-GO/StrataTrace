using System.ComponentModel.DataAnnotations;

namespace StrataTrace.Domain.Entities;

public sealed class Organisation
{
    public Guid OrganisationId { get; set; }
    [MaxLength(150)] public required string Name { get; set; }
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
    public DateTimeOffset UpdatedAt { get; set; } = DateTimeOffset.UtcNow;
    public ICollection<User> Users { get; set; } = new List<User>();
    public ICollection<Structure> Structures { get; set; } = new List<Structure>();
}
