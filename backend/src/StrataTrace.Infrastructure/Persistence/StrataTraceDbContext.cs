using Microsoft.EntityFrameworkCore;
using StrataTrace.Domain.Entities;

namespace StrataTrace.Infrastructure.Persistence;

public sealed class StrataTraceDbContext(DbContextOptions<StrataTraceDbContext> options)
    : DbContext(options)
{
    public DbSet<Organisation> Organisations => Set<Organisation>();
    public DbSet<User> Users => Set<User>();
    public DbSet<Structure> Structures => Set<Structure>();
    public DbSet<Element> Elements => Set<Element>();
    public DbSet<MonitoringCase> MonitoringCases => Set<MonitoringCase>();
    public DbSet<Observation> Observations => Set<Observation>();
    public DbSet<Measurement> Measurements => Set<Measurement>();
    public DbSet<MediaEvidence> MediaEvidence => Set<MediaEvidence>();
    public DbSet<Review> Reviews => Set<Review>();
    public DbSet<AuditEvent> AuditEvents => Set<AuditEvent>();
    public DbSet<SyncOperation> SyncOperations => Set<SyncOperation>();
    public DbSet<ConflictRecord> ConflictRecords => Set<ConflictRecord>();
    public DbSet<Report> Reports => Set<Report>();
    public DbSet<Notification> Notifications => Set<Notification>();
    public DbSet<Device> Devices => Set<Device>();
    public DbSet<CorrectiveAction> CorrectiveActions => Set<CorrectiveAction>();

    protected override void OnModelCreating(ModelBuilder modelBuilder)
    {
        modelBuilder.Entity<Organisation>().HasKey(x => x.OrganisationId);
        modelBuilder.Entity<User>().HasKey(x => x.UserId);
        modelBuilder.Entity<Structure>().HasKey(x => x.StructureId);
        modelBuilder.Entity<Element>().HasKey(x => x.ElementId);
        modelBuilder.Entity<MonitoringCase>().HasKey(x => x.CaseId);
        modelBuilder.Entity<Observation>().HasKey(x => x.ObservationId);
        modelBuilder.Entity<Measurement>().HasKey(x => x.MeasurementId);
        modelBuilder.Entity<MediaEvidence>().HasKey(x => x.MediaId);
        modelBuilder.Entity<Review>().HasKey(x => x.ReviewId);
        modelBuilder.Entity<AuditEvent>().HasKey(x => x.AuditId);
        modelBuilder.Entity<SyncOperation>().HasKey(x => x.OperationId);
        modelBuilder.Entity<ConflictRecord>().HasKey(x => x.ConflictId);
        modelBuilder.Entity<Report>().HasKey(x => x.ReportId);
        modelBuilder.Entity<Notification>().HasKey(x => x.NotificationId);
        modelBuilder.Entity<Device>().HasKey(x => x.DeviceId);
        modelBuilder.Entity<CorrectiveAction>().HasKey(x => x.ActionId);

        modelBuilder.Entity<User>()
            .HasIndex(x => new { x.OrganisationId, x.Email })
            .IsUnique();

        modelBuilder.Entity<Structure>()
            .HasIndex(x => new { x.OrganisationId, x.AssetCode })
            .IsUnique();

        modelBuilder.Entity<MonitoringCase>()
            .HasIndex(x => x.CaseCode)
            .IsUnique();

        modelBuilder.Entity<Organisation>()
            .HasMany(x => x.Users)
            .WithOne(x => x.Organisation)
            .HasForeignKey(x => x.OrganisationId);

        modelBuilder.Entity<Organisation>()
            .HasMany(x => x.Structures)
            .WithOne(x => x.Organisation)
            .HasForeignKey(x => x.OrganisationId);

        modelBuilder.Entity<Structure>()
            .HasMany(x => x.Elements)
            .WithOne(x => x.Structure)
            .HasForeignKey(x => x.StructureId);

        modelBuilder.Entity<Element>()
            .HasMany(x => x.MonitoringCases)
            .WithOne(x => x.Element)
            .HasForeignKey(x => x.ElementId);

        modelBuilder.Entity<MonitoringCase>()
            .HasMany(x => x.Observations)
            .WithOne(x => x.Case)
            .HasForeignKey(x => x.CaseId);

        modelBuilder.Entity<MonitoringCase>()
            .HasMany(x => x.Reviews)
            .WithOne(x => x.Case)
            .HasForeignKey(x => x.CaseId);

        modelBuilder.Entity<Observation>()
            .HasMany(x => x.Measurements)
            .WithOne(x => x.Observation)
            .HasForeignKey(x => x.ObservationId);

        modelBuilder.Entity<Observation>()
            .HasMany(x => x.MediaEvidence)
            .WithOne(x => x.Observation)
            .HasForeignKey(x => x.ObservationId);
    }
}
