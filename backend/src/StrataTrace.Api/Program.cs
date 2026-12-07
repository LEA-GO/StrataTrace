using System.Text;
using Microsoft.AspNetCore.Authentication.Cookies;
using Microsoft.AspNetCore.Authentication.Google;
using Microsoft.AspNetCore.Authentication.JwtBearer;
using Microsoft.AspNetCore.Authentication.OpenIdConnect;
using Microsoft.AspNetCore.HttpOverrides;
using Microsoft.EntityFrameworkCore;
using Microsoft.IdentityModel.Tokens;
using Microsoft.OpenApi;
using StrataTrace.Application.Abstractions;
using StrataTrace.Application.Services;
using StrataTrace.Infrastructure.Persistence;
using StrataTrace.Infrastructure.Security;
using StrataTrace.Infrastructure.Cloud;
using StrataTrace.Api.Services;

var builder = WebApplication.CreateBuilder(args);

// Passwords are never stored by StrataTrace. Firebase verifies email identity;
// the verified identity is exchanged for an organisation-scoped API JWT.
// Provide Firebase__ServiceAccountJson through server-only environment variables.
var firebaseCredentials = builder.Configuration["Firebase:ServiceAccountJson"];
if (!string.IsNullOrWhiteSpace(firebaseCredentials) && FirebaseAdmin.FirebaseApp.DefaultInstance is null)
{
    FirebaseAdmin.FirebaseApp.Create(new FirebaseAdmin.AppOptions
    {
        Credential = Google.Apis.Auth.OAuth2.GoogleCredential.FromJson(firebaseCredentials)
    });
}


// -----------------------------------------------------------------------------
// FORWARDED HEADERS
// -----------------------------------------------------------------------------

builder.Services.Configure<ForwardedHeadersOptions>(options =>
{
    options.ForwardedHeaders =
        ForwardedHeaders.XForwardedFor |
        ForwardedHeaders.XForwardedProto;
});

// -----------------------------------------------------------------------------
// CONTROLLERS + OPENAPI / SWAGGER
// -----------------------------------------------------------------------------

builder.Services.AddControllers();
builder.Services.AddOpenApi();
builder.Services.AddEndpointsApiExplorer();

builder.Services.AddSwaggerGen(options =>
{
    options.SwaggerDoc("v1", new OpenApiInfo
    {
        Title = "StrataTrace API",
        Version = "v1",
        Description =
            "Custom REST API for the StrataTrace structural monitoring prototype."
    });

    options.AddSecurityDefinition("Bearer", new OpenApiSecurityScheme
    {
        Type = SecuritySchemeType.Http,
        Scheme = "bearer",
        BearerFormat = "JWT",
        Description = "StrataTrace API session token"
    });

    options.AddSecurityRequirement(document =>
        new OpenApiSecurityRequirement
        {
            [new OpenApiSecuritySchemeReference(
                "Bearer",
                document
            )] = []
        });
});

// -----------------------------------------------------------------------------
// DATABASE
// -----------------------------------------------------------------------------

var useInMemory =
    builder.Configuration.GetValue<bool>(
        "Database:UseInMemory"
    );

if (useInMemory)
{
    builder.Services.AddDbContext<StrataTraceDbContext>(
        options =>
            options.UseInMemoryDatabase(
                "StrataTraceDevelopment"
            )
    );
}
else
{
    builder.Services.AddDbContext<StrataTraceDbContext>(
        options =>
            options.UseNpgsql(
                builder.Configuration.GetConnectionString(
                    "StrataTrace"
                )
                ?? throw new InvalidOperationException(
                    "StrataTrace database connection string is missing."
                )
            )
    );
}

// -----------------------------------------------------------------------------
// APPLICATION SERVICES
// -----------------------------------------------------------------------------

builder.Services.AddSingleton<
    IOneTimeCodeStore,
    OneTimeCodeStore
>();

builder.Services.AddSingleton<
    ISessionTokenService,
    SessionTokenService
>();

builder.Services.AddScoped<
    IRiskAnalysisService,
    RiskAnalysisService
>();

// Render Free containers have no persistent local disk. Require a durable NoSQL
// database in production, rather than silently losing device tokens and events.
var mongoConnection = builder.Configuration["Storage:Mongo:ConnectionString"];
var mongoDatabase = builder.Configuration["Storage:Mongo:Database"]
    ?? builder.Configuration["Storage:Mongo:DatabaseName"]
    ?? "stratatrace";
if (!string.IsNullOrWhiteSpace(mongoConnection))
{
    builder.Services.AddSingleton<IOperationalDocumentStore>(_ =>
        new MongoOperationalDocumentStore(mongoConnection, mongoDatabase));
}
else if (builder.Environment.IsProduction() && !useInMemory)
{
    throw new InvalidOperationException(
        "Persistent MongoDB is required in Production. Configure Storage__Mongo__ConnectionString and Storage__Mongo__Database (or Storage__Mongo__DatabaseName).");
}
else
{
    // LiteDB remains available for local development and unit tests only.
    var noSqlPath = builder.Configuration["Storage:NoSqlPath"] ??
        Path.Combine(builder.Environment.ContentRootPath, "App_Data", "stratatrace-nosql.db");
    Directory.CreateDirectory(Path.GetDirectoryName(Path.GetFullPath(noSqlPath))!);
    builder.Services.AddSingleton<IOperationalDocumentStore>(_ =>
        new LiteDbOperationalDocumentStore(noSqlPath));
}
builder.Services.AddSingleton<PushAlertService>();
var s3Endpoint = builder.Configuration["Storage:S3:Endpoint"];
var s3Region = builder.Configuration["Storage:S3:Region"];
var s3Bucket = builder.Configuration["Storage:S3:Bucket"];
var s3AccessKey = builder.Configuration["Storage:S3:AccessKeyId"];
var s3SecretKey = builder.Configuration["Storage:S3:SecretAccessKey"];
var s3Configured = new[] { s3Endpoint, s3Region, s3Bucket, s3AccessKey, s3SecretKey }
    .All(x => !string.IsNullOrWhiteSpace(x));
var s3PartiallyConfigured = new[] { s3Endpoint, s3Region, s3Bucket, s3AccessKey, s3SecretKey }
    .Any(x => !string.IsNullOrWhiteSpace(x));
if (s3PartiallyConfigured && !s3Configured)
    throw new InvalidOperationException("Incomplete private evidence storage configuration.");
var blobConnection = builder.Configuration["Storage:AzureBlobConnectionString"];
var blobContainer = builder.Configuration["Storage:AzureBlobContainer"] ?? "stratatrace-evidence";
if (s3Configured)
    builder.Services.AddSingleton<IEvidenceBlobStore>(_ => new S3EvidenceBlobStore(s3Endpoint!, s3Region!, s3Bucket!, s3AccessKey!, s3SecretKey!));
else if (!string.IsNullOrWhiteSpace(blobConnection))
    builder.Services.AddSingleton<IEvidenceBlobStore>(_ => new AzureEvidenceBlobStore(blobConnection, blobContainer));
else if (builder.Environment.IsProduction() && !useInMemory)
    throw new InvalidOperationException("Persistent evidence storage is required in Production. Configure Storage__S3__* settings.");
else {
    var blobRoot = builder.Configuration["Storage:BlobRoot"] ?? Path.Combine(builder.Environment.ContentRootPath, "App_Data", "evidence-blobs");
    builder.Services.AddSingleton<IEvidenceBlobStore>(_ => new LocalEvidenceBlobStore(blobRoot));
}

// -----------------------------------------------------------------------------
// JWT CONFIGURATION
// -----------------------------------------------------------------------------

var issuer =
    builder.Configuration[
        "Authentication:SessionJwt:Issuer"
    ]
    ?? "StrataTrace.Api";

var audience =
    builder.Configuration[
        "Authentication:SessionJwt:Audience"
    ]
    ?? "StrataTrace.Android";

var signingKey =
    builder.Configuration[
        "Authentication:SessionJwt:SigningKey"
    ]
    ?? throw new InvalidOperationException(
        "Session JWT signing key is missing."
    );

if (!builder.Environment.IsDevelopment() &&
    signingKey.Length < 32)
{
    throw new InvalidOperationException(
        "Production Session JWT signing key must contain at least 32 characters."
    );
}

// -----------------------------------------------------------------------------
// AUTHENTICATION
// -----------------------------------------------------------------------------

var auth =
    builder.Services
        .AddAuthentication(options =>
        {
            options.DefaultAuthenticateScheme =
                JwtBearerDefaults.AuthenticationScheme;

            options.DefaultChallengeScheme =
                JwtBearerDefaults.AuthenticationScheme;
        })
        .AddJwtBearer(
            JwtBearerDefaults.AuthenticationScheme,
            options =>
            {
                options.TokenValidationParameters =
                    new TokenValidationParameters
                    {
                        ValidateIssuer = true,
                        ValidIssuer = issuer,

                        ValidateAudience = true,
                        ValidAudience = audience,

                        ValidateIssuerSigningKey = true,

                        IssuerSigningKey =
                            new SymmetricSecurityKey(
                                Encoding.UTF8.GetBytes(
                                    signingKey
                                )
                            ),

                        ValidateLifetime = true,

                        ClockSkew =
                            TimeSpan.FromSeconds(30)
                    };
            }
        )
        .AddCookie(
            "ExternalCookie",
            options =>
            {
                options.Cookie.Name =
                    "__Host-StrataTrace.External";

                options.Cookie.HttpOnly =
                    true;

                options.Cookie.SecurePolicy =
                    CookieSecurePolicy.Always;

                options.Cookie.SameSite =
                    SameSiteMode.Lax;

                options.ExpireTimeSpan =
                    TimeSpan.FromMinutes(10);
            }
        );

// -----------------------------------------------------------------------------
// GOOGLE SSO
//
// Google is registered only when valid credentials exist.
// -----------------------------------------------------------------------------

var googleClientId =
    builder.Configuration[
        "Authentication:Google:ClientId"
    ];

var googleClientSecret =
    builder.Configuration[
        "Authentication:Google:ClientSecret"
    ];

if (!string.IsNullOrWhiteSpace(
        googleClientId
    ) &&
    !string.IsNullOrWhiteSpace(
        googleClientSecret
    ))
{
    auth.AddGoogle(
        "Google",
        options =>
        {
            options.SignInScheme =
                "ExternalCookie";

            options.ClientId =
                googleClientId;

            options.ClientSecret =
                googleClientSecret;

            options.CorrelationCookie.SameSite =
                SameSiteMode.Lax;

            options.CorrelationCookie.SecurePolicy =
                CookieSecurePolicy.Always;
        }
    );
}

// -----------------------------------------------------------------------------
// MICROSOFT SSO
//
// Microsoft is registered only when valid credentials exist.
// -----------------------------------------------------------------------------

var microsoftTenantId =
    builder.Configuration[
        "Authentication:Microsoft:TenantId"
    ];

var microsoftClientId =
    builder.Configuration[
        "Authentication:Microsoft:ClientId"
    ];

var microsoftClientSecret =
    builder.Configuration[
        "Authentication:Microsoft:ClientSecret"
    ];

if (!string.IsNullOrWhiteSpace(
        microsoftClientId
    ) &&
    !string.IsNullOrWhiteSpace(
        microsoftClientSecret
    ))
{
    auth.AddOpenIdConnect(
        "Microsoft",
        options =>
        {
            options.SignInScheme =
                "ExternalCookie";

            var tenant =
                string.IsNullOrWhiteSpace(
                    microsoftTenantId
                )
                    ? "common"
                    : microsoftTenantId;

            options.Authority =
                $"https://login.microsoftonline.com/{tenant}/v2.0";

            options.ClientId =
                microsoftClientId;

            options.ClientSecret =
                microsoftClientSecret;

            options.ResponseType =
                "code";

            options.SaveTokens =
                false;

            options.GetClaimsFromUserInfoEndpoint =
                true;
        }
    );
}

// -----------------------------------------------------------------------------
// AUTHORIZATION
// -----------------------------------------------------------------------------

builder.Services.AddAuthorization(
    options =>
    {
        options.AddPolicy(
            "EngineerOnly",
            policy =>
                policy.RequireRole(
                    "Engineer",
                    "Administrator"
                )
        );
    }
);

// -----------------------------------------------------------------------------
// CORS
// -----------------------------------------------------------------------------

builder.Services.AddCors(
    options =>
    {
        options.AddPolicy(
            "Mobile",
            policy =>
                policy
                    .AllowAnyHeader()
                    .AllowAnyMethod()
                    .WithOrigins(
                        "http://localhost",
                        "https://localhost"
                    )
        );
    }
);

// -----------------------------------------------------------------------------
// BUILD APPLICATION
// -----------------------------------------------------------------------------

var app =
    builder.Build();

// -----------------------------------------------------------------------------
// HTTP PIPELINE
// -----------------------------------------------------------------------------

app.UseForwardedHeaders();

if (app.Environment.IsDevelopment())
{
    app.MapOpenApi();

    app.UseSwagger();

    app.UseSwaggerUI();
}

// IMPORTANT:
// Android emulator uses http://10.0.2.2:5050 during local development.
// Do not redirect that development request to the local HTTPS certificate.
//
// HTTPS redirection remains enabled automatically outside Development.

if (!app.Environment.IsDevelopment())
{
    app.UseHttpsRedirection();
}

app.UseCors("Mobile");

app.UseAuthentication();

app.UseAuthorization();

app.MapControllers();

// -----------------------------------------------------------------------------
// DATABASE INITIALISATION
// -----------------------------------------------------------------------------

using (var scope =
       app.Services.CreateScope())
{
    var db =
        scope.ServiceProvider
            .GetRequiredService<
                StrataTraceDbContext
            >();

    await db.Database
        .EnsureCreatedAsync();

    if (builder.Configuration
        .GetValue<bool>(
            "Database:SeedDemoData"
        ))
    {
        await DevelopmentSeeder
            .SeedAsync(db);
    }
}

// -----------------------------------------------------------------------------
// STARTUP LOGGING
// -----------------------------------------------------------------------------

app.Logger.LogInformation(
    "StrataTrace API started in {Environment}.",
    app.Environment.EnvironmentName
);

app.Run();

public partial class Program;