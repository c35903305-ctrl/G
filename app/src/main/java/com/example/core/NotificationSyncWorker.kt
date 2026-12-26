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
        val uid = Firebase.auth.currentUser?.uid ?: return Result.success()
        val db = try {
            FirebaseFirestore.getInstance(applicationContext.getString(R.string.firestore_database_id))
        } catch (_: Exception) {
            return Result.retry()
        }

        return try {
            val globalSeeded = prefs.isPushBaselineSeeded("global")
            val userSeeded = prefs.isPushBaselineSeeded("user_$uid")
            data class PendingAlert(
                val key: String,
                val title: String,
                val body: String,
                val important: Boolean,
                val targetScreen: String,
                val targetId: String,
                val category: String,
            )
            val pendingAlerts = mutableListOf<PendingAlert>()

            val globalSnap = db.collection(AppConstants.GLOBAL_NOTIF_COLLECTION)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(10)
                .get()
                .await()

            val readGlobal = prefs.getReadGlobalNotifIds()
            if (!globalSeeded) {
                prefs.addShownPushIds(globalSnap.documents.map { it.id })
                prefs.setPushBaselineSeeded("global", true)
            } else {
                globalSnap.documents.forEach { doc ->
                    val key = NotificationHelper.normalizeKey(doc.id)
                    if (!readGlobal.contains(doc.id) && prefs.tryMarkPushShown(key)) {
                        val title = doc.getString("title").orEmpty()
                        val body = doc.getString("body").orEmpty()
                        val cat = doc.getString("category").orEmpty()
                        val targetScreen = doc.getString("targetScreen").orEmpty()
                        val targetId = doc.getString("targetId").orEmpty()
                        if (title.isNotBlank() || body.isNotBlank()) {
                            pendingAlerts.add(PendingAlert(key, title, body, cat != "GENERAL", targetScreen, targetId, cat))
                        }
                    }
                }
            }

            val userSnap = db.collection(AppConstants.USERS_COLLECTION)
                .document(uid)
                .collection(AppConstants.NOTIFICATIONS_SUBCOLLECTION)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(10)
                .get()
                .await()

            if (!userSeeded) {
                prefs.addShownPushIds(userSnap.documents.map { it.id })
                prefs.setPushBaselineSeeded("user_$uid", true)
            } else {
                userSnap.documents.forEach { doc ->
                    val key = NotificationHelper.normalizeKey(doc.id)
                    val read = doc.getBoolean("read") ?: false
                    if (!read && prefs.tryMarkPushShown(key)) {
                        val title = doc.getString("title").orEmpty()
                        val body = doc.getString("body").orEmpty()
                        val cat = doc.getString("category").orEmpty()
                        val targetScreen = doc.getString("targetScreen").orEmpty()
                        val targetId = doc.getString("targetId").orEmpty()
                        if (title.isNotBlank() || body.isNotBlank()) {
                            pendingAlerts.add(PendingAlert(key, title, body, cat != "GENERAL", targetScreen, targetId, cat))
                        }
                    }
                }
            }

            pendingAlerts.take(3).forEach { alert ->
                NotificationHelper.showPushNotification(
                    context = applicationContext,
                    notificationKey = alert.key,
                    title = alert.title,
                    body = alert.body,
                    targetActivityClass = MainActivity::class.java,
                    important = alert.important,
                    targetScreen = alert.targetScreen,
                    targetId = alert.targetId,
                    category = alert.category,
                )
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "coinmint_user_notif_sync"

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
