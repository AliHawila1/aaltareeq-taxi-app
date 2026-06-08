using Aaltareeq.Domain.Entities;
using FirebaseAdmin;
using FirebaseAdmin.Messaging;
using Google.Apis.Auth.OAuth2;
using Microsoft.Extensions.Options;

namespace Aaltareeq.Api.Services;

public sealed class PushNotificationService(
    IOptions<FirebaseOptions> options,
    ILogger<PushNotificationService> logger)
{
    private readonly object appLock = new();
    private bool initialized;

    public async Task SendAsync(User? user, string title, string body, IReadOnlyDictionary<string, string>? data = null)
    {
        if (user is null || string.IsNullOrWhiteSpace(user.FirebaseDeviceToken))
        {
            return;
        }

        var messaging = TryGetMessaging();
        if (messaging is null)
        {
            logger.LogWarning("Firebase notification skipped because Firebase service account is not configured.");
            return;
        }

        var message = new Message
        {
            Token = user.FirebaseDeviceToken,
            Notification = new FirebaseAdmin.Messaging.Notification
            {
                Title = title,
                Body = body
            },
            Data = data is null ? null : new Dictionary<string, string>(data)
        };

        try
        {
            await messaging.SendAsync(message);
        }
        catch (Exception error)
        {
            logger.LogWarning(error, "Firebase notification failed for user {UserId}.", user.Id);
        }
    }

    private FirebaseMessaging? TryGetMessaging()
    {
        try
        {
            EnsureFirebaseApp();
            return initialized ? FirebaseMessaging.DefaultInstance : null;
        }
        catch (Exception error)
        {
            logger.LogWarning(error, "Firebase could not be initialized.");
            return null;
        }
    }

    private void EnsureFirebaseApp()
    {
        if (initialized)
        {
            return;
        }

        lock (appLock)
        {
            if (initialized)
            {
                return;
            }

            var serviceAccountPath = options.Value.ServiceAccountPath;
            if (string.IsNullOrWhiteSpace(serviceAccountPath))
            {
                serviceAccountPath = Environment.GetEnvironmentVariable("GOOGLE_APPLICATION_CREDENTIALS");
            }

            if (string.IsNullOrWhiteSpace(serviceAccountPath) || !File.Exists(serviceAccountPath))
            {
                return;
            }

            if (FirebaseApp.DefaultInstance is null)
            {
                FirebaseApp.Create(new AppOptions
                {
                    Credential = GoogleCredential.FromFile(serviceAccountPath)
                });
            }

            initialized = true;
        }
    }
}
