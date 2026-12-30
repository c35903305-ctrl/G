package com.example.core

import com.example.MainActivity
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Receives instant high-priority FCM push notifications for CoinMint Admin.
 * SECURITY / risk alerts are intentionally filtered out.
 */
class CoinMintMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val type = message.data["type"].orEmpty().uppercase()
        if (type == "MFS_SMS_CHECK") {
            val pingId = message.data["pingId"].orEmpty()
            com.example.admin.mfs.MfsSmsSyncWorker.enqueueNow(applicationContext, pingId = pingId)
            return
        }
        val category = message.data["category"].orEmpty().uppercase()
        if (category == "SECURITY") return

        val title = message.notification?.title ?: message.data["title"].orEmpty()
        val body = message.notification?.body ?: message.data["body"].orEmpty()
        if (title.isBlank() && body.isBlank()) return

        val key = message.data["notifId"] ?: message.messageId ?: System.currentTimeMillis().toString()
        NotificationHelper.showPushNotification(
            context = applicationContext,
            notificationKey = "admin_fcm_$key",
            title = title.ifBlank { "Leaf Rewards Admin" },
            body = body,
            targetActivityClass = MainActivity::class.java,
            important = true,
        )
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (token.isNotBlank()) {
            com.example.admin.mfs.MfsSmsPreferences.saveFcmToken(applicationContext, token)
            com.example.admin.mfs.MfsSmsSyncWorker.enqueueNow(applicationContext, pingId = "")
        }
    }
}
