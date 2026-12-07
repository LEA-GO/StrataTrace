using System.ComponentModel.DataAnnotations;

namespace StrataTrace.Domain.Entities;

public sealed class Element
{
    public Guid ElementId { get; set; }
    public Guid StructureId { get; set; }
    public Structure? Structure { get; set; }
    [MaxLength(50)] public string Type { get; set; } = "Other";
    [MaxLength(50)] public string? Level { get; set; }
    [MaxLength(100)] public required string Label { get; set; }
    [MaxLength(250)] public string? LocationDescription { get; set; }
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
    public DateTimeOffset UpdatedAt { get; set; } = DateTimeOffset.UtcNow;
    public ICollection<MonitoringCase> MonitoringCases { get; set; } = new List<MonitoringCase>();
}
