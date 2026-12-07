using StrataTrace.Domain.Enums;

namespace StrataTrace.Domain.Entities;

public sealed class Measurement
{
    public Guid MeasurementId { get; set; }
    public Guid ObservationId { get; set; }
    public Observation? Observation { get; set; }
    public decimal? WidthMm { get; set; }
    public decimal? LengthMm { get; set; }
    public decimal? UncertaintyMm { get; set; }
    public MeasurementMethod Method { get; set; } = MeasurementMethod.VisualGauge;
    public decimal? Confidence { get; set; }
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
}
