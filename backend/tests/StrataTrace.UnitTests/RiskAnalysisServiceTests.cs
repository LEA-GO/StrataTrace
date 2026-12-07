using StrataTrace.Application.Services;
using Xunit;

namespace StrataTrace.UnitTests;

public sealed class RiskAnalysisServiceTests
{
    private readonly RiskAnalysisService _service = new();

    [Fact]
    public void Analyse_ReadingsOneHourApart_UsesMinimumOneDayInterval()
    {
        var result = _service.Analyse(Guid.NewGuid(),
            [
                (DateTimeOffset.Parse("2026-10-14T09:00:00Z"), 1.20m),
                (DateTimeOffset.Parse("2026-10-14T10:00:00Z"), 1.68m)
            ]);
        Assert.Equal(0.480m, result.GrowthRateMmPerDay);
    }

    [Fact]
    public void Analyse_HighWidth_ReturnsHighAndReviewWarning()
    {
        var result = _service.Analyse(
            Guid.NewGuid(),
            [
                (DateTimeOffset.Parse("2026-07-01T10:00:00+02:00"), 2.7m),
                (DateTimeOffset.Parse("2026-08-13T10:00:00+02:00"), 3.4m)
            ]);

        Assert.Equal("HIGH", result.RiskTier);
        Assert.Contains("ENGINEER_REVIEW_REQUIRED", result.Warnings);
        Assert.Contains(result.ContributingRules, x => x.Contains("width"));
    }

    [Fact]
    public void Analyse_HighGrowth_ReturnsHigh()
    {
        var result = _service.Analyse(
            Guid.NewGuid(),
            [
                (DateTimeOffset.Parse("2026-08-01T10:00:00Z"), 2.0m),
                (DateTimeOffset.Parse("2026-08-11T10:00:00Z"), 2.2m)
            ]);

        Assert.Equal("HIGH", result.RiskTier);
        Assert.True(result.GrowthRateMmPerDay >= 0.015m);
        Assert.Contains(result.ContributingRules, x => x.Contains("Growth rate"));
        Assert.Equal(new[] { "ENGINEER_REVIEW_REQUIRED" }, result.Warnings);
    }

    [Fact]
    public void Analyse_NoMeasurements_ReturnsInsufficientData()
    {
        var result = _service.Analyse(Guid.NewGuid(), []);

        Assert.Equal("LOW", result.RiskTier);
        Assert.Equal(new[] { "No measurements are available." }, result.ContributingRules);
        Assert.Equal(new[] { "INSUFFICIENT_DATA" }, result.Warnings);
        Assert.Empty(result.Points);
    }

    [Fact]
    public void Analyse_OneMeasurement_ReturnsZeroGrowth()
    {
        var result = _service.Analyse(
            Guid.NewGuid(),
            [(DateTimeOffset.Parse("2026-08-13T10:00:00Z"), 1.6m)]);

        Assert.Equal(0m, result.GrowthRateMmPerDay);
        Assert.Equal("MODERATE", result.RiskTier);
        Assert.Contains("INSUFFICIENT_TREND_DATA", result.Warnings);
        Assert.Single(result.Points);
    }

    [Fact]
    public void Analyse_ModerateMeasurements_ReturnsModerateWithMonitoringRule()
    {
        var result = _service.Analyse(
            Guid.NewGuid(),
            [
                (DateTimeOffset.Parse("2026-08-01T10:00:00Z"), 1.4m),
                (DateTimeOffset.Parse("2026-08-11T10:00:00Z"), 1.5m)
            ]);

        Assert.Equal("MODERATE", result.RiskTier);
        Assert.Equal(0.010m, result.GrowthRateMmPerDay);
        Assert.Contains(result.ContributingRules, x => x.Contains("monitoring threshold"));
        Assert.Empty(result.Warnings);
    }

    [Fact]
    public void Analyse_ExactModerateGrowthThreshold_ReturnsModerate()
    {
        var result = _service.Analyse(
            Guid.NewGuid(),
            [
                (DateTimeOffset.Parse("2026-08-01T10:00:00Z"), 1.00m),
                (DateTimeOffset.Parse("2026-08-11T10:00:00Z"), 1.05m)
            ]);

        Assert.Equal(0.005m, result.GrowthRateMmPerDay);
        Assert.Equal("MODERATE", result.RiskTier);
        Assert.Equal(
            new[] { "Growth rate reached the configured monitoring threshold." },
            result.ContributingRules);
        Assert.Empty(result.Warnings);
    }

    [Fact]
    public void Analyse_ExactHighGrowthThreshold_ReturnsHighAndReviewWarning()
    {
        var result = _service.Analyse(
            Guid.NewGuid(),
            [
                (DateTimeOffset.Parse("2026-08-01T10:00:00Z"), 1.00m),
                (DateTimeOffset.Parse("2026-08-11T10:00:00Z"), 1.15m)
            ]);

        Assert.Equal(0.015m, result.GrowthRateMmPerDay);
        Assert.Equal("HIGH", result.RiskTier);
        Assert.Equal(
            new[] { "Growth rate exceeded the configured review threshold." },
            result.ContributingRules);
        Assert.Equal(new[] { "ENGINEER_REVIEW_REQUIRED" }, result.Warnings);
    }

    [Fact]
    public void Analyse_OneHighMeasurement_ReturnsReviewAndTrendWarningsInStableOrder()
    {
        var result = _service.Analyse(
            Guid.NewGuid(),
            [(DateTimeOffset.Parse("2026-08-13T10:00:00Z"), 3.2m)]);

        Assert.Equal("HIGH", result.RiskTier);
        Assert.Equal(
            new[]
            {
                "ENGINEER_REVIEW_REQUIRED",
                "INSUFFICIENT_TREND_DATA"
            },
            result.Warnings);
        Assert.Single(result.Points);
    }

    [Fact]
    public void Analyse_StableSmallCrack_ReturnsLow()
    {
        var result = _service.Analyse(
            Guid.NewGuid(),
            [
                (DateTimeOffset.Parse("2026-07-01T10:00:00+02:00"), 0.8m),
                (DateTimeOffset.Parse("2026-08-01T10:00:00+02:00"), 0.8m)
            ]);

        Assert.Equal("LOW", result.RiskTier);
        Assert.Equal(0m, result.GrowthRateMmPerDay);
        Assert.Equal(
            new[] { "Measurements remain below the configured monitoring thresholds." },
            result.ContributingRules);
        Assert.Empty(result.Warnings);
    }

    [Fact]
    public void Analyse_HighGrowthAndWidth_ReturnsRulesInStableOrder()
    {
        var result = _service.Analyse(
            Guid.NewGuid(),
            [
                (DateTimeOffset.Parse("2026-08-01T10:00:00Z"), 2.8m),
                (DateTimeOffset.Parse("2026-08-11T10:00:00Z"), 3.2m)
            ]);

        Assert.Equal("HIGH", result.RiskTier);
        Assert.Equal(
            new[]
            {
                "Growth rate exceeded the configured review threshold.",
                "Current crack width exceeded the configured width threshold."
            },
            result.ContributingRules);
        Assert.Equal(new[] { "ENGINEER_REVIEW_REQUIRED" }, result.Warnings);
    }

    [Fact]
    public void Analyse_DecreasingWidth_DoesNotArtificiallyEscalate()
    {
        var result = _service.Analyse(
            Guid.NewGuid(),
            [
                (DateTimeOffset.Parse("2026-07-01T10:00:00Z"), 1.4m),
                (DateTimeOffset.Parse("2026-08-01T10:00:00Z"), 1.2m)
            ]);

        Assert.True(result.GrowthRateMmPerDay < 0m);
        Assert.Equal("LOW", result.RiskTier);
    }

    [Fact]
    public void Analyse_OutOfOrderInput_UsesChronologicalOrder()
    {
        var result = _service.Analyse(
            Guid.NewGuid(),
            [
                (DateTimeOffset.Parse("2026-08-11T10:00:00Z"), 2.2m),
                (DateTimeOffset.Parse("2026-08-01T10:00:00Z"), 2.0m)
            ]);

        Assert.Equal(2.2m, result.CurrentWidthMm);
        Assert.True(result.GrowthRateMmPerDay > 0m);
        Assert.Equal("01 Aug 2026", result.Points[0].Label);
        Assert.Equal("11 Aug 2026", result.Points[1].Label);
    }

    [Fact]
    public void Analyse_DuplicateTimestamps_IsIndependentOfInputOrder()
    {
        var caseId = Guid.NewGuid();
        var earlier =
            (DateTimeOffset.Parse("2026-08-01T10:00:00Z"), 2.0m);
        var duplicateLower =
            (DateTimeOffset.Parse("2026-08-11T10:00:00Z"), 2.1m);
        var duplicateHigher =
            (DateTimeOffset.Parse("2026-08-11T10:00:00Z"), 2.2m);

        var forward = _service.Analyse(
            caseId,
            [earlier, duplicateLower, duplicateHigher]);

        var reversed = _service.Analyse(
            caseId,
            [duplicateHigher, duplicateLower, earlier]);

        Assert.Equal(forward.CurrentWidthMm, reversed.CurrentWidthMm);
        Assert.Equal(forward.GrowthRateMmPerDay, reversed.GrowthRateMmPerDay);
        Assert.Equal(forward.RiskTier, reversed.RiskTier);
        Assert.Equal(2.2m, forward.CurrentWidthMm);
        Assert.Equal(0.020m, forward.GrowthRateMmPerDay);
    }
}
