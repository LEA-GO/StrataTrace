using StrataTrace.Application.Contracts;
using System.Globalization;

namespace StrataTrace.Application.Services;

public interface IRiskAnalysisService
{
    AnalysisDto Analyse(
        Guid caseId,
        IReadOnlyList<(DateTimeOffset ObservedAt, decimal WidthMm)> measurements);
}

public sealed class RiskAnalysisService : IRiskAnalysisService
{
    private const string LowRiskTier = "LOW";
    private const string ModerateRiskTier = "MODERATE";
    private const string HighRiskTier = "HIGH";
    private const string EngineerReviewRequiredWarning = "ENGINEER_REVIEW_REQUIRED";
    private const string InsufficientDataWarning = "INSUFFICIENT_DATA";
    private const string InsufficientTrendDataWarning = "INSUFFICIENT_TREND_DATA";

    private const decimal ModerateGrowthThreshold = 0.005m;
    private const decimal HighGrowthThreshold = 0.015m;
    private const decimal ModerateWidthThreshold = 1.5m;
    private const decimal HighWidthThreshold = 3.0m;

    public AnalysisDto Analyse(
        Guid caseId,
        IReadOnlyList<(DateTimeOffset ObservedAt, decimal WidthMm)> measurements)
    {
        var ordered = measurements
            .OrderBy(x => x.ObservedAt)
            .ThenBy(x => x.WidthMm)
            .ToList();

        if (ordered.Count == 0)
        {
            return new AnalysisDto(
                caseId, 0m, 0m, LowRiskTier,
                ["No measurements are available."],
                [InsufficientDataWarning],
                []);
        }

        var latest = ordered[^1];
        decimal growthRate = 0m;

        var previous = ordered
            .Take(ordered.Count - 1)
            .LastOrDefault(item => item.ObservedAt < latest.ObservedAt);

        if (previous != default)
        {
            // Avoid extrapolating measurements taken minutes apart into unrealistic daily rates.
            var days = Math.Max(1m, (decimal)(latest.ObservedAt - previous.ObservedAt).TotalDays);

            growthRate = decimal.Round(
                (latest.WidthMm - previous.WidthMm) / days,
                3,
                MidpointRounding.AwayFromZero);
        }

        var risk = ClassifyRisk(growthRate, latest.WidthMm);
        var rules = BuildContributingRules(growthRate, latest.WidthMm);
        var warnings = BuildWarnings(risk, ordered.Count);

        var points = ordered
            .Select(item => new TrendPointDto(
                item.ObservedAt.ToString("dd MMM yyyy", CultureInfo.InvariantCulture),
                item.WidthMm))
            .ToList();

        return new AnalysisDto(
            caseId,
            latest.WidthMm,
            growthRate,
            risk,
            rules,
            warnings,
            points);
    }

    private static string ClassifyRisk(decimal growthRate, decimal currentWidthMm) =>
        growthRate >= HighGrowthThreshold || currentWidthMm >= HighWidthThreshold
            ? HighRiskTier
            : growthRate >= ModerateGrowthThreshold || currentWidthMm >= ModerateWidthThreshold
                ? ModerateRiskTier
                : LowRiskTier;

    private static IReadOnlyList<string> BuildContributingRules(
        decimal growthRate,
        decimal currentWidthMm)
    {
        var rules = new List<string>();

        if (growthRate >= HighGrowthThreshold)
            rules.Add("Growth rate exceeded the configured review threshold.");
        else if (growthRate >= ModerateGrowthThreshold)
            rules.Add("Growth rate reached the configured monitoring threshold.");

        if (currentWidthMm >= HighWidthThreshold)
            rules.Add("Current crack width exceeded the configured width threshold.");
        else if (currentWidthMm >= ModerateWidthThreshold)
            rules.Add("Current crack width reached the configured monitoring threshold.");

        if (rules.Count == 0)
            rules.Add("Measurements remain below the configured monitoring thresholds.");

        return rules;
    }

    private static IReadOnlyList<string> BuildWarnings(string riskTier, int measurementCount)
    {
        var warnings = new List<string>();

        if (riskTier == HighRiskTier)
            warnings.Add(EngineerReviewRequiredWarning);

        if (measurementCount == 1)
            warnings.Add(InsufficientTrendDataWarning);

        return warnings;
    }
}
