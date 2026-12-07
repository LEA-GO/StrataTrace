using Microsoft.EntityFrameworkCore;
using StrataTrace.Domain.Entities;
using StrataTrace.Domain.Enums;

namespace StrataTrace.Infrastructure.Persistence;

public static class DevelopmentSeeder
{
    public static readonly Guid OrganisationId = Guid.Parse("10000000-0000-0000-0000-000000000001");
    public static readonly Guid InspectorUserId = Guid.Parse("20000000-0000-0000-0000-000000000001");
    public static readonly Guid EngineerUserId = Guid.Parse("20000000-0000-0000-0000-000000000002");
    public static readonly Guid StructureId = Guid.Parse("30000000-0000-0000-0000-000000000029");
    public static readonly Guid ElementId = Guid.Parse("40000000-0000-0000-0000-000000000007");
    public static readonly Guid CaseId = Guid.Parse("50000000-0000-0000-0000-000000000204");

    public static async Task SeedAsync(StrataTraceDbContext db, CancellationToken cancellationToken = default)
    {
        await db.Database.EnsureCreatedAsync(cancellationToken);

        if (await db.Organisations.AnyAsync(
        	x => x.OrganisationId == OrganisationId,
        	cancellationToken))
	{
    	    return;
	}

        var org = new Organisation
        {
            OrganisationId = OrganisationId,
            Name = "StrataTrace Engineering Demo"
        };

        var inspector = new User
        {
            UserId = InspectorUserId,
            OrganisationId = OrganisationId,
            ExternalSubject = "seed:neha.singh@stratatrace.co.za",
            Email = "neha.singh@stratatrace.co.za",
            DisplayName = "Neha Singh",
            Role = UserRole.Inspector
        };

        var engineer = new User
        {
            UserId = EngineerUserId,
            OrganisationId = OrganisationId,
            ExternalSubject = "seed:engineer@stratatrace.co.za",
            Email = "engineer@stratatrace.co.za",
            DisplayName = "Review Engineer",
            Role = UserRole.Engineer
        };

        var structure = new Structure
        {
            StructureId = StructureId,
            OrganisationId = OrganisationId,
            AssetCode = "STR-0029",
            Name = "West River Bridge",
            Type = StructureType.RoadBridge,
            Latitude = -26.2041m,
            Longitude = 28.0473m,
            LocationAccuracyM = 5m,
            Address = "Gauteng",
            Material = "Reinforced concrete",
            Version = 3
        };

        var element = new Element
        {
            ElementId = ElementId,
            StructureId = StructureId,
            Label = "West Abutment • Element E-07",
            Type = "Retained earth support",
            LocationDescription = "Expansion joint at west abutment"
        };

        var monitoringCase = new MonitoringCase
        {
            CaseId = CaseId,
            CaseCode = "MC-204",
            ElementId = ElementId,
            OpenedByUserId = InspectorUserId,
            Title = "Diagonal crack at expansion joint",
            DefectCategory = DefectCategory.Cracking,
            Status = CaseStatus.ReviewRequired,
            Severity = Severity.High,
            OpenedAt = new DateTimeOffset(2026, 5, 10, 8, 0, 0, TimeSpan.FromHours(2)).ToUniversalTime(),
            Version = 5
        };

        var observations = new[]
        {
            CreateObservation(new DateTimeOffset(2026, 5, 10, 8, 0, 0, TimeSpan.FromHours(2)).ToUniversalTime(), 2.1m, 360m, 1),
            CreateObservation(new DateTimeOffset(2026, 6, 3, 9, 15, 0, TimeSpan.FromHours(2)).ToUniversalTime(), 2.4m, 370m, 2),
            CreateObservation(new DateTimeOffset(2026, 7, 11, 10, 0, 0, TimeSpan.FromHours(2)).ToUniversalTime(), 2.8m, 380m, 3),
            CreateObservation(new DateTimeOffset(2026, 8, 13, 14, 32, 0, TimeSpan.FromHours(2)).ToUniversalTime(), 3.4m, 420m, 5)
        };

        await db.AddRangeAsync(org, inspector, engineer, structure, element, monitoringCase);
        await db.Observations.AddRangeAsync(observations);
        await db.SaveChangesAsync(cancellationToken);
    }

    private static Observation CreateObservation(
        DateTimeOffset observedAt,
        decimal width,
        decimal length,
        long version)
    {
        var observation = new Observation
        {
            ObservationId = Guid.NewGuid(),
            CaseId = CaseId,
            InspectorUserId = InspectorUserId,
            ObservedAt = observedAt,
            DefectType = DefectType.Crack,
            Orientation = Orientation.NorthEastSouthWest,
            Notes = "StrataTrace development seed observation.",
            Version = version
        };

        observation.Measurements.Add(new Measurement
        {
            MeasurementId = Guid.NewGuid(),
            ObservationId = observation.ObservationId,
            WidthMm = width,
            LengthMm = length,
            Method = MeasurementMethod.VisualGauge
        });

        return observation;
    }
}
