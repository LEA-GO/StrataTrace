package za.co.stratatrace.mobile.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import za.co.stratatrace.mobile.R
import za.co.stratatrace.mobile.StrataTraceApplication

// This receives Firebase messages and shows them as phone notifications.
class StrataTraceMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        Log.i(TAG, "FCM token refreshed")
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { (application as StrataTraceApplication).container.repository.registerPushToken(token) }
                .onFailure { Log.w(TAG, "Push token registration deferred", it) }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val container = (application as StrataTraceApplication).container
        val settings = runBlocking { container.settingsStore.settings.first() }
        val category = message.data["category"]?.lowercase()
            ?: message.data["type"]?.lowercase().orEmpty()
        val enabled = when {
            category.contains("review") -> settings.reviewNotifications
            category.contains("sync") -> settings.syncNotifications
            else -> settings.criticalRiskNotifications
        }
        if (!enabled) return
        createChannels()
        val title = message.data["title"] ?: message.notification?.title ?: getString(R.string.notification_default_title)
        val body = message.notification?.body ?: message.data["body"] ?: getString(R.string.notification_default_body)
        val intent = android.content.Intent(this, za.co.stratatrace.mobile.MainActivity::class.java)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pending = android.app.PendingIntent.getActivity(this, 0, intent,
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(this, CHANNEL_ALERTS)
            .setContentIntent(pending)
            .setSmallIcon(R.drawable.stratatrace_logo).setContentTitle(title).setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).build()
        if (Build.VERSION.SDK_INT < 33 || ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            NotificationManagerCompat.from(this).notify(message.messageId?.hashCode() ?: body.hashCode(), notification)
        }
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ALERTS, getString(R.string.notification_channel_alerts), NotificationManager.IMPORTANCE_HIGH)
            )
        }
    }

    companion object { const val CHANNEL_ALERTS = "stratatrace_alerts"; private const val TAG = "StrataTracePush" }
}
