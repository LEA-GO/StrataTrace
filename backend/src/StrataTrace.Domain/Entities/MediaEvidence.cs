using System.ComponentModel.DataAnnotations;

namespace StrataTrace.Domain.Entities;

public sealed class MediaEvidence
{
    public Guid MediaId { get; set; }
    public Guid ObservationId { get; set; }
    public Observation? Observation { get; set; }
    [MaxLength(30)] public string MediaType { get; set; } = "PHOTO";
    [MaxLength(300)] public required string ObjectKey { get; set; }
    [MaxLength(300)] public string? ThumbnailKey { get; set; }
    [MaxLength(64)] public required string Sha256 { get; set; }
    public DateTimeOffset CapturedAt { get; set; }
    public decimal? Latitude { get; set; }
    public decimal? Longitude { get; set; }
    public decimal? OrientationDegrees { get; set; }
    [MaxLength(30)] public string UploadState { get; set; } = "PENDING";
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
}
