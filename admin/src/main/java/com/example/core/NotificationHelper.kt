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

    fun showPushNotification(
        context: Context,
        notificationKey: String,
        title: String,
        body: String,
        targetActivityClass: Class<*>,
        important: Boolean = true,
    ) {
        if (!hasPermission(context)) return
        ensureChannels(context)

        val intent = Intent(context, targetActivityClass).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationKey.hashCode(),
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
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        try {
            NotificationManagerCompat.from(context).notify(notificationKey.hashCode(), builder.build())
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }
}
