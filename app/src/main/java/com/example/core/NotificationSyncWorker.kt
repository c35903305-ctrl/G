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
            val shown = prefs.getShownPushIds().toMutableSet()
            val newIds = mutableListOf<String>()
            val pendingAlerts = mutableListOf<Triple<String, String, Pair<String, Boolean>>>()

            val globalSnap = db.collection(AppConstants.GLOBAL_NOTIF_COLLECTION)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(10)
                .get()
                .await()

            val readGlobal = prefs.getReadGlobalNotifIds()
            globalSnap.documents.forEach { doc ->
                val key = "g_${doc.id}"
                if (!shown.contains(key) && !readGlobal.contains(doc.id)) {
                    val title = doc.getString("title").orEmpty()
                    val body = doc.getString("body").orEmpty()
                    val cat = doc.getString("category").orEmpty()
                    newIds.add(key)
                    if (title.isNotBlank() || body.isNotBlank()) {
                        pendingAlerts.add(Triple(key, title, body to (cat != "GENERAL")))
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

            userSnap.documents.forEach { doc ->
                val key = "u_${doc.id}"
                val read = doc.getBoolean("read") ?: false
                if (!shown.contains(key) && !read) {
                    val title = doc.getString("title").orEmpty()
                    val body = doc.getString("body").orEmpty()
                    val cat = doc.getString("category").orEmpty()
                    newIds.add(key)
                    if (title.isNotBlank() || body.isNotBlank()) {
                        pendingAlerts.add(Triple(key, title, body to (cat != "GENERAL")))
                    }
                }
            }

            if (shown.isEmpty()) {
                // First run baseline seed so old notifications aren't spammed
                prefs.addShownPushIds(newIds)
            } else if (newIds.isNotEmpty()) {
                prefs.addShownPushIds(newIds)
                pendingAlerts.take(3).forEach { (key, title, bodyAndImp) ->
                    NotificationHelper.showPushNotification(
                        context = applicationContext,
                        notificationKey = key,
                        title = title,
                        body = bodyAndImp.first,
                        targetActivityClass = MainActivity::class.java,
                        important = bodyAndImp.second,
                    )
                }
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
