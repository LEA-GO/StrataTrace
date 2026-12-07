using System.ComponentModel.DataAnnotations;
using StrataTrace.Domain.Enums;

namespace StrataTrace.Domain.Entities;

public sealed class Structure
{
    public Guid StructureId { get; set; }
    public Guid OrganisationId { get; set; }
    public Organisation? Organisation { get; set; }
    [MaxLength(50)] public required string AssetCode { get; set; }
    [MaxLength(150)] public required string Name { get; set; }
    public StructureType Type { get; set; }
    public decimal Latitude { get; set; }
    public decimal Longitude { get; set; }
    public decimal LocationAccuracyM { get; set; }
    [MaxLength(250)] public string? Address { get; set; }
    [MaxLength(100)] public string? Material { get; set; }
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
    public DateTimeOffset UpdatedAt { get; set; } = DateTimeOffset.UtcNow;
    public long Version { get; set; } = 1;
    public ICollection<Element> Elements { get; set; } = new List<Element>();
}
