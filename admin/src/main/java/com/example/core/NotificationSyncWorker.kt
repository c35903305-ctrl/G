package com.example.core

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.model.NotificationCategory
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

class NotificationSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = AppPreferences(applicationContext)
        if (!prefs.isPushEnabled() || !NotificationHelper.hasPermission(applicationContext)) {
            return Result.success()
        }
        val user = Firebase.auth.currentUser ?: return Result.success()
        if (!user.email.equals(AppConstants.OWNER_EMAIL, ignoreCase = true) || !user.isEmailVerified) {
            return Result.success()
        }
        val db = try {
            FirebaseFirestore.getInstance(applicationContext.getString(R.string.firestore_database_id))
        } catch (_: Exception) {
            return Result.retry()
        }

        return try {
            val shown = prefs.getShownPushIds().toMutableSet()
            val newIds = mutableListOf<String>()
            val pendingAlerts = mutableListOf<Triple<String, String, String>>()

            val snap = db.collection(AppConstants.OWNER_NOTIF_COLLECTION)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(15)
                .get()
                .await()

            snap.documents.forEach { doc ->
                val key = "oa_${doc.id}"
                val read = doc.getBoolean("read") ?: false
                val cat = doc.getString("category").orEmpty()
                if (!shown.contains(key)) {
                    newIds.add(key)
                    // Never push SECURITY/risk alerts to Admin
                    if (!read && cat != NotificationCategory.SECURITY.name) {
                        val title = doc.getString("title").orEmpty()
                        val body = doc.getString("body").orEmpty()
                        if (title.isNotBlank() || body.isNotBlank()) {
                            pendingAlerts.add(Triple(key, title, body))
                        }
                    }
                }
            }

            if (shown.isEmpty()) {
                prefs.addShownPushIds(newIds)
            } else if (newIds.isNotEmpty()) {
                prefs.addShownPushIds(newIds)
                pendingAlerts.take(3).forEach { (key, title, body) ->
                    NotificationHelper.showPushNotification(
                        context = applicationContext,
                        notificationKey = key,
                        title = title,
                        body = body,
                        targetActivityClass = MainActivity::class.java,
                        important = true,
                    )
                }
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "coinmint_admin_notif_sync"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<NotificationSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(UNIQUE_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
