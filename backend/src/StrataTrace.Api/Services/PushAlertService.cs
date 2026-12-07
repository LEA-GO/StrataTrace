using FirebaseAdmin;
using FirebaseAdmin.Messaging;
using Google.Apis.Auth.OAuth2;
using StrataTrace.Application.Abstractions;

namespace StrataTrace.Api.Services;

/// <summary>Sends user-scoped FCM alerts only when an administrator configured the backend key.</summary>
public sealed class PushAlertService(IOperationalDocumentStore documents, IConfiguration config, ILogger<PushAlertService> logger)
{
    private static readonly object Sync = new();

    public async Task SendAsync(string userId, string title, string body, CancellationToken ct, string category = "critical")
    {
        var json = config["Firebase:ServiceAccountJson"];
        if (string.IsNullOrWhiteSpace(json)) {
            logger.LogWarning("FCM delivery not configured; activity is still persisted");
            return;
        }
        try {
            lock (Sync) {
                if (FirebaseApp.DefaultInstance is null)
                    FirebaseApp.Create(new AppOptions { Credential = GoogleCredential.FromJson(json) });
            }
            var devices = await documents.GetPushDevicesAsync(userId, ct);
            foreach (var device in devices.Where(d => d.Platform == "android" && !string.IsNullOrWhiteSpace(d.Token))) {
                try {
                    await FirebaseMessaging.DefaultInstance.SendAsync(new Message {
                        Token = device.Token,
                        // Data-only FCM prevents Android from bypassing the user's category
                        // preferences when the app is in the background.
                        Data = new Dictionary<string, string> {
                            ["type"] = "stratatrace_activity", ["category"] = category,
                            ["title"] = title, ["body"] = body
                        },
                        Android = new AndroidConfig { Priority = Priority.High }
                    }, ct);
                } catch (Exception e) {
                    logger.LogWarning(e, "FCM delivery failed for registered device");
                }
            }
        } catch (Exception ex) { logger.LogError(ex, "Unable to initialize push notifications"); }
    }
}
