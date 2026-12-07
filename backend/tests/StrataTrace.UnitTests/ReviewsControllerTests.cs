using System.Security.Claims;
using Microsoft.AspNetCore.Http;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.FileProviders;
using Microsoft.Extensions.Hosting;
using Microsoft.Extensions.Logging.Abstractions;
using StrataTrace.Api.Controllers;
using StrataTrace.Application.Contracts;
using StrataTrace.Domain.Entities;
using StrataTrace.Domain.Enums;
using StrataTrace.Infrastructure.Persistence;
using Xunit;

namespace StrataTrace.UnitTests;

public sealed class ReviewsControllerTests
{
    private static readonly Guid TestOrganisationId = Guid.Parse("00000000-0000-0000-0000-000000001234");

    [Fact]
    public async Task Create_ValidMonitorDecision_PersistsReviewStatusAndAudit()
    {
        await using var db = CreateDbContext();
        var monitoringCase = await SeedMonitoringCase(db);
        var controller = CreateController(db);

        var result = await controller.Create(
            new ReviewRequest(
                monitoringCase.CaseId,
                " monitor ",
                "  Continue weekly monitoring and review crack growth.  ",
                null),
            CancellationToken.None);

        var ok = Assert.IsType<OkObjectResult>(result.Result);
        var response = Assert.IsType<ReviewResponse>(ok.Value);

        Assert.Equal(monitoringCase.CaseId, response.CaseId);
        Assert.Equal("MONITOR", response.Decision);
        Assert.Equal("MONITORING", response.CaseStatus);
        Assert.Equal(6L, response.CaseVersion);

        var storedReview = await db.Reviews.SingleAsync();
        Assert.Equal(ReviewDecision.Monitor, storedReview.Decision);
        Assert.Equal(
            "Continue weekly monitoring and review crack growth.",
            storedReview.Comments);

        var storedCase = await db.MonitoringCases.SingleAsync();
        Assert.Equal(CaseStatus.Monitoring, storedCase.Status);
        Assert.Equal(6L, storedCase.Version);

        var audit = await db.AuditEvents.SingleAsync();
        Assert.Equal(storedReview.ReviewId, audit.EntityId);
        Assert.Equal(AuditAction.Reviewed, audit.Action);
    }

    [Fact]
    public async Task Create_MissingDecision_ReturnsValidationProblemWithoutPersistence()
    {
        await using var db = CreateDbContext();
        var monitoringCase = await SeedMonitoringCase(db);
        var controller = CreateController(db);

        var result = await controller.Create(
            new ReviewRequest(
                monitoringCase.CaseId,
                "   ",
                "Continue weekly monitoring.",
                null),
            CancellationToken.None);

        AssertValidationProblem(
            result.Result,
            "Engineer review decision is required.");
        await AssertNothingPersisted(db, expectedCaseVersion: 5);
    }

    [Fact]
    public async Task Create_ShortComments_ReturnsValidationProblemWithoutPersistence()
    {
        await using var db = CreateDbContext();
        var monitoringCase = await SeedMonitoringCase(db);
        var controller = CreateController(db);

        var result = await controller.Create(
            new ReviewRequest(
                monitoringCase.CaseId,
                "MONITOR",
                " short ",
                null),
            CancellationToken.None);

        AssertValidationProblem(
            result.Result,
            "Engineer comments must contain at least 10 characters.");
        await AssertNothingPersisted(db, expectedCaseVersion: 5);
    }

    [Fact]
    public async Task Create_UnsupportedDecision_ReturnsValidationProblemWithoutPersistence()
    {
        await using var db = CreateDbContext();
        var monitoringCase = await SeedMonitoringCase(db);
        var controller = CreateController(db);

        var result = await controller.Create(
            new ReviewRequest(
                monitoringCase.CaseId,
                "ACCEPT_WITHOUT_REVIEW",
                "Unsupported decision should be rejected.",
                null),
            CancellationToken.None);

        AssertValidationProblem(
            result.Result,
            "Unsupported engineer review decision.");
        await AssertNothingPersisted(db, expectedCaseVersion: 5);
    }

    [Fact]
    public async Task Create_UnknownCase_ReturnsNotFoundWithoutPersistence()
    {
        await using var db = CreateDbContext();
        var controller = CreateController(db);

        var result = await controller.Create(
            new ReviewRequest(
                Guid.NewGuid(),
                "MONITOR",
                "Continue weekly monitoring.",
                null),
            CancellationToken.None);

        Assert.IsType<NotFoundResult>(result.Result);
        Assert.Empty(await db.Reviews.ToListAsync());
        Assert.Empty(await db.AuditEvents.ToListAsync());
    }

    private static void AssertValidationProblem(
        IActionResult? result,
        string expectedDetail)
    {
        var objectResult = Assert.IsAssignableFrom<ObjectResult>(result);
        var problem =
            Assert.IsType<ValidationProblemDetails>(objectResult.Value);

        Assert.Equal(StatusCodes.Status400BadRequest, objectResult.StatusCode);
        Assert.Equal(expectedDetail, problem.Detail);
    }

    private static async Task AssertNothingPersisted(
        StrataTraceDbContext db,
        long expectedCaseVersion)
    {
        Assert.Empty(await db.Reviews.ToListAsync());
        Assert.Empty(await db.AuditEvents.ToListAsync());

        var storedCase = await db.MonitoringCases.SingleAsync();
        Assert.Equal(CaseStatus.ReviewRequired, storedCase.Status);
        Assert.Equal(expectedCaseVersion, storedCase.Version);
    }

    private static StrataTraceDbContext CreateDbContext()
    {
        var options =
            new DbContextOptionsBuilder<StrataTraceDbContext>()
                .UseInMemoryDatabase(Guid.NewGuid().ToString())
                .Options;

        return new StrataTraceDbContext(options);
    }

    private static async Task<MonitoringCase> SeedMonitoringCase(
        StrataTraceDbContext db)
    {
        var monitoringCase = new MonitoringCase
        {
            CaseId = Guid.NewGuid(),
            CaseCode = "MC-REVIEW-TEST",
            ElementId = Guid.NewGuid(),
            OpenedByUserId = Guid.NewGuid(),
            Title = "Engineer review controller test case",
            DefectCategory = DefectCategory.Cracking,
            Status = CaseStatus.ReviewRequired,
            Severity = Severity.High,
            Version = 5
        };

        var structureId = Guid.NewGuid();
        db.Structures.Add(new Structure
        {
            StructureId = structureId,
            OrganisationId = TestOrganisationId,
            AssetCode = "STR-REVIEW-TEST",
            Name = "Review test structure",
            Type = StructureType.RoadBridge,
            Latitude = -26.2041m,
            Longitude = 28.0473m,
            LocationAccuracyM = 5m
        });
        db.Elements.Add(new Element
        {
            ElementId = monitoringCase.ElementId,
            StructureId = structureId,
            Label = "Review test element",
            Type = "Concrete"
        });
        db.MonitoringCases.Add(monitoringCase);
        await db.SaveChangesAsync();
        return monitoringCase;
    }

    private static ReviewsController CreateController(
        StrataTraceDbContext db)
    {
        var identity = new ClaimsIdentity(
            new[]
            {
                new Claim(
                    ClaimTypes.NameIdentifier,
                    DevelopmentSeeder.EngineerUserId.ToString()),
                new Claim(ClaimTypes.Role, "Engineer"),
                new Claim("organisation_id", TestOrganisationId.ToString())
            },
            "TestAuthentication");

        var serviceCollection = new ServiceCollection();
        serviceCollection.AddLogging();
        serviceCollection.AddControllers();
        serviceCollection.AddSingleton<IHostEnvironment>(
            new TestHostEnvironment());

        var services = serviceCollection.BuildServiceProvider();

        var httpContext = new DefaultHttpContext
        {
            User = new ClaimsPrincipal(identity),
            RequestServices = services,
            TraceIdentifier = "review-controller-test"
        };

        return new ReviewsController(
            db,
            NullLogger<ReviewsController>.Instance)
        {
            ControllerContext = new ControllerContext
            {
                HttpContext = httpContext
            }
        };
    }

    private sealed class TestHostEnvironment : IHostEnvironment
    {
        public string EnvironmentName { get; set; } = Environments.Development;
        public string ApplicationName { get; set; } = "StrataTrace.UnitTests";
        public string ContentRootPath { get; set; } = Directory.GetCurrentDirectory();
        public IFileProvider ContentRootFileProvider { get; set; } =
            new NullFileProvider();
    }
}
