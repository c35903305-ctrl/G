package com.example.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R

object NotificationHelper {
    const val CHANNEL_IMPORTANT = "coinmint_important"
    const val CHANNEL_GENERAL = "coinmint_general"
    const val EXTRA_TARGET_SCREEN = "extra_target_screen"
    const val EXTRA_TARGET_ID = "extra_target_id"
    const val EXTRA_NOTIF_CATEGORY = "extra_notif_category"
    const val EXTRA_NOTIF_TITLE = "extra_notif_title"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val important = NotificationChannel(
                CHANNEL_IMPORTANT,
                "Important Alerts",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Withdrawals, support replies, updates, and security alerts"
                enableVibration(true)
            }
            val general = NotificationChannel(
                CHANNEL_GENERAL,
                "Announcements",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "General Leaf Rewards updates and announcements"
            }
            nm.createNotificationChannel(important)
            nm.createNotificationChannel(general)
        }
    }

    fun hasPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    /**
     * Strips delivery-channel prefixes so FCM, Firestore listener, and WorkManager
     * all collapse onto the exact same canonical notification ID.
     */
    fun normalizeKey(rawKey: String): String {
        var key = rawKey.trim()
        val prefixes = listOf("admin_fcm_", "fcm_", "oa_", "u_", "g_")
        var stripped = true
        while (stripped) {
            stripped = false
            for (p in prefixes) {
                if (key.startsWith(p) && key.length > p.length) {
                    key = key.removePrefix(p)
                    stripped = true
                    break
                }
            }
        }
        return key.ifBlank { "default" }.take(120)
    }

    fun showPushNotification(
        context: Context,
        notificationKey: String,
        title: String,
        body: String,
        targetActivityClass: Class<*>,
        important: Boolean = true,
        targetScreen: String = "",
        targetId: String = "",
        category: String = "",
    ) {
        if (!hasPermission(context)) return
        ensureChannels(context)

        val canonicalTag = normalizeKey(notificationKey)
        val intent = Intent(context, targetActivityClass).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_TARGET_SCREEN, targetScreen)
            putExtra(EXTRA_TARGET_ID, targetId)
            putExtra(EXTRA_NOTIF_CATEGORY, category)
            putExtra(EXTRA_NOTIF_TITLE, title)
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getActivity(
            context,
            canonicalTag.hashCode(),
            intent,
            pendingFlags,
        )

        val channelId = if (important) CHANNEL_IMPORTANT else CHANNEL_GENERAL
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title.ifBlank { "Leaf Rewards" })
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (important) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        try {
            // Using canonical tag + fixed ID 0 ensures OS-delivered FCM and local fallback
            // with the same notifId replace each other instead of duplicating.
            NotificationManagerCompat.from(context).notify(canonicalTag, 0, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }
}
