package dev.antisnorr.alert

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dev.antisnorr.R

/**
 * Local notification plumbing.
 *
 * Two channels:
 *  - MONITOR: the persistent foreground-service notification.
 *  - ALERT: the short-lived "you are snoring" notification. A companion app
 *    (Gadgetbridge or Zepp) picks it up through its notification listener and
 *    forwards it to the band.
 */
object AlertNotifier {
    const val CHANNEL_MONITOR = "monitor"
    const val CHANNEL_ALERT = "snore_alerts"

    private const val ALERT_LIFETIME_MS = 20_000L
    private const val ALERT_ID_BASE = 1_000

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val monitor = NotificationChannel(
            CHANNEL_MONITOR,
            context.getString(R.string.notification_channel_monitor),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_monitor_text)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        val alerts = NotificationChannel(
            CHANNEL_ALERT,
            context.getString(R.string.notification_channel_alert),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.alert_title)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannel(monitor)
        manager.createNotificationChannel(alerts)
    }

    fun postAlert(context: Context, title: String, text: String) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        // Time-based id: ids never repeat across process restarts. A reused id
        // would make Android treat a fresh alert as an update of an old one,
        // and companion apps may skip forwarding such updates.
        val id = ALERT_ID_BASE + ((System.currentTimeMillis() / 1_000L).toInt() and 0x3FFF_FFFF)
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERT)
            .setSmallIcon(R.drawable.ic_stat_snore)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            // System-side timeout: survives process death, unlike a Handler.
            .setTimeoutAfter(ALERT_LIFETIME_MS)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Notifications blocked for the app — nothing to forward anyway.
        }
    }
}
