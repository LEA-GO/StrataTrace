namespace StrataTrace.Application.Contracts;

public sealed record UserDto(
    Guid UserId,
    string DisplayName,
    string Email,
    string Role,
    string OrganisationName,
    Guid OrganisationId);

public sealed record AuthExchangeRequest(string Code);
public sealed record AuthExchangeResponse(string AccessToken, DateTimeOffset ExpiresAtUtc, UserDto User);

public sealed record CaseDto(
    Guid CaseId,
    string CaseCode,
    string Title,
    string StructureName,
    string RiskTier,
    string Subtitle);

public sealed record PortfolioDto(
    int AssignedCount,
    int HighRiskCount,
    int SyncPendingCount,
    IReadOnlyList<CaseDto> UrgentCases);

public sealed record StructureDto(
    Guid StructureId,
    string AssetCode,
    string Name,
    string Type,
    decimal Latitude,
    decimal Longitude,
    int OpenCases,
    string RiskTier);

public sealed record ElementDto(
    Guid ElementId,
    string Label,
    string Type,
    string Subtitle,
    bool Highlighted);

public sealed record StructureDetailDto(
    Guid StructureId,
    string AssetCode,
    string Name,
    string Type,
    decimal Latitude,
    decimal Longitude,
    string LastInspection,
    int OpenCases,
    IReadOnlyList<ElementDto> Elements,
    IReadOnlyList<CaseDto> Cases);

public sealed record CreateCaseRequest(
    Guid StructureId,
    Guid ElementId,
    string Title,
    string DefectCategory,
    string Severity);

public sealed record CreateCaseResponse(Guid CaseId, string CaseCode, long Version);

public sealed record MonitoringCaseDetailDto(
    Guid CaseId,
    string CaseCode,
    string Title,
    string StructureName,
    string RiskTier,
    string Subtitle,
    long Version);

public sealed record CreateObservationRequest(
    Guid OperationId,
    long BaseVersion,
    DateTimeOffset ObservedAt,
    string DefectType,
    string? Orientation,
    decimal? WidthMm,
    decimal? LengthMm,
    string? Notes);

public sealed record CreateObservationResponse(
    Guid ObservationId,
    long CaseVersion,
    decimal GrowthRateMmPerDay,
    string RiskTier,
    IReadOnlyList<string> Warnings);

public sealed record TrendPointDto(string Label, decimal WidthMm);

public sealed record AnalysisDto(
    Guid CaseId,
    decimal CurrentWidthMm,
    decimal GrowthRateMmPerDay,
    string RiskTier,
    IReadOnlyList<string> ContributingRules,
    IReadOnlyList<string> Warnings,
    IReadOnlyList<TrendPointDto> Points);

public sealed record ReviewRequest(
    Guid CaseId,
    string Decision,
    string? Comments,
    DateTimeOffset? DueAt);

public sealed record ReviewResponse(
    Guid ReviewId,
    Guid CaseId,
    string Decision,
    string CaseStatus,
    long CaseVersion,
    DateTimeOffset ReviewedAt);
