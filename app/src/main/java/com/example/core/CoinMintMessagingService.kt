package com.example.core

import com.example.MainActivity
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Receives instant high-priority Firebase Cloud Messaging (FCM) pushes
 * even when the app is killed or in the background (as long as internet is on).
 */
class CoinMintMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: return
        val clean = token.trim().take(512)
        if (clean.isBlank()) return
        runCatching {
            val dbId = applicationContext.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(Firebase.auth.app, dbId)
                .collection(AppConstants.USERS_COLLECTION)
                .document(uid)
                .update(
                    mapOf(
                        "fcmToken" to clean,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val prefs = AppPreferences(applicationContext)
        if (!prefs.isPushEnabled()) return

        val title = message.notification?.title ?: message.data["title"].orEmpty()
        val body = message.notification?.body ?: message.data["body"].orEmpty()
        if (title.isBlank() && body.isBlank()) return

        val category = message.data["category"].orEmpty().uppercase()
        val targetScreen = message.data["targetScreen"].orEmpty()
        val targetId = message.data["targetId"].orEmpty()
        val rawKey = message.data["notifId"]?.takeIf { it.isNotBlank() }
            ?: message.messageId
            ?: System.currentTimeMillis().toString()
        val key = NotificationHelper.normalizeKey(rawKey)
        if (!prefs.tryMarkPushShown(key)) return

        val important = category != "GENERAL"

        NotificationHelper.showPushNotification(
            context = applicationContext,
            notificationKey = key,
            title = title.ifBlank { "Leaf Rewards" },
            body = body,
            targetActivityClass = MainActivity::class.java,
            important = important,
            targetScreen = targetScreen,
            targetId = targetId,
            category = category,
        )
    }
}
