using System.Reflection;
using Microsoft.AspNetCore.Mvc;
using StrataTrace.Api.Controllers;
using Xunit;

namespace StrataTrace.UnitTests;

/// <summary>
/// Regression guard for the Android API contract. Missing/mismatched HTTP verbs
/// surface on phones as HTTP 404/405 even when Android itself builds successfully.
/// </summary>
public sealed class ApiRouteCompatibilityTests
{
    [Fact]
    public void StructuresCreate_ExposesPostOnVersionedRoute()
    {
        var route = typeof(StructuresController).GetCustomAttribute<RouteAttribute>();
        Assert.Equal("api/v1/structures", route?.Template);
        var method = typeof(StructuresController).GetMethod(nameof(StructuresController.Create));
        Assert.NotNull(method);
        Assert.NotNull(method!.GetCustomAttribute<HttpPostAttribute>());
    }

    [Fact]
    public void Activity_ExposesGetOnVersionedRoute()
    {
        var route = typeof(OperationalDataController).GetCustomAttribute<RouteAttribute>();
        Assert.Equal("api/v1", route?.Template);
        var method = typeof(OperationalDataController).GetMethod(nameof(OperationalDataController.GetEvents));
        Assert.NotNull(method);
        Assert.Equal("operational-events", method!.GetCustomAttribute<HttpGetAttribute>()?.Template);
    }

    [Fact]
    public void FirebaseExchange_ExposesPostOnVersionedRoute()
    {
        Assert.Equal("api/v1/auth/firebase",
            typeof(FirebaseSessionController).GetCustomAttribute<RouteAttribute>()?.Template);
        var method = typeof(FirebaseSessionController).GetMethod(nameof(FirebaseSessionController.Exchange));
        Assert.NotNull(method);
        Assert.Equal("exchange", method!.GetCustomAttribute<HttpPostAttribute>()?.Template);
    }
}
