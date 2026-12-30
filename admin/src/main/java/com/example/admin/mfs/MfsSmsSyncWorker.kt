package com.example.admin.mfs

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.remote.BackendApiClient
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * WorkManager background sync worker for bKash/Nagad SMS verification.
 * Handles offline retry, deduplication, optional recent-inbox recovery on FCM ping,
 * and Admin device heartbeat acknowledgements.
 */
class MfsSmsSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val workerUrl = BackendApiClient.workerUrl.ifBlank { MfsSmsPreferences.getWorkerUrl(ctx) }
        if (workerUrl.startsWith("http") && BackendApiClient.workerUrl.isBlank()) {
            BackendApiClient.workerUrl = workerUrl
        }
        if (!BackendApiClient.isConfigured()) {
            return Result.retry()
        }

        val pingId = inputData.getString(KEY_PING_ID).orEmpty().trim()
        val dao = MfsSmsDatabase.getInstance(ctx).smsDao()

        // Optional inbox recovery when triggered manually or via on-demand FCM active-phone ping
        if (MfsSmsPreferences.isMonitoringEnabled(ctx) &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
        ) {
            scanRecentInboxTrustedOnly(ctx, dao)
        }

        val batch = dao.getRetryableBatch()
        val pendingCountBefore = dao.countPending()
        val syncedCountBefore = dao.countSynced()
        val failedCountBefore = dao.countFailed()

        if (batch.isEmpty()) {
            // Still send device heartbeat + ping ack so User App knows Admin phone is ONLINE!
            val hbPayload = JSONObject()
                .put("fcmToken", MfsSmsPreferences.getFcmToken(ctx))
                .put("pingId", pingId)
                .put("pendingQueueCount", pendingCountBefore)
                .put("syncedQueueCount", syncedCountBefore)
                .put("failedQueueCount", failedCountBefore)
                .put("monitoringEnabled", MfsSmsPreferences.isMonitoringEnabled(ctx))
            BackendApiClient.post("/api/admin/mfs/heartbeat", hbPayload)
            MfsSmsPreferences.setLastSyncMs(ctx, System.currentTimeMillis())
            return Result.success()
        }

        val eventsArr = JSONArray()
        val ids = batch.map { it.localId }
        batch.forEach { item ->
            eventsArr.put(
                JSONObject()
                    .put("provider", item.provider)
                    .put("senderAddress", item.senderAddress)
                    .put("trxId", item.trxId)
                    .put("amountBdt", item.amountBdt)
                    .put("referenceCode", item.referenceCode)
                    .put("receivedAtMs", item.receivedAtMs)
                    .put("clientEventId", item.dedupeKey),
            )
        }

        val payload = JSONObject()
            .put("events", eventsArr)
            .put("pingId", pingId)
            .put("pendingQueueCount", pendingCountBefore)
            .put("syncedQueueCount", syncedCountBefore)
            .put("failedQueueCount", failedCountBefore)

        val res = BackendApiClient.post("/api/admin/mfs/sms-ingest", payload)
        return if (res.isSuccess) {
            dao.markSynced(ids)
            dao.pruneOldSynced(System.currentTimeMillis() - 14L * 24L * 60L * 60L * 1000L)
            MfsSmsPreferences.setLastSyncMs(ctx, System.currentTimeMillis())
            // Send refreshed heartbeat counters
            BackendApiClient.post(
                "/api/admin/mfs/heartbeat",
                JSONObject()
                    .put("fcmToken", MfsSmsPreferences.getFcmToken(ctx))
                    .put("pingId", pingId)
                    .put("pendingQueueCount", dao.countPending())
                    .put("syncedQueueCount", dao.countSynced())
                    .put("failedQueueCount", dao.countFailed())
                    .put("monitoringEnabled", MfsSmsPreferences.isMonitoringEnabled(ctx)),
            )
            Result.success()
        } else {
            dao.markFailedIncrement(ids, res.exceptionOrNull()?.message.orEmpty().take(120))
            if (runAttemptCount < 4) Result.retry() else Result.failure()
        }
    }

    /**
     * Scans only the last 3 hours of SMS inbox strictly filtering by Trusted Sender List.
     * Untrusted / personal SMS are skipped immediately in-memory and never persisted.
     */
    private suspend fun scanRecentInboxTrustedOnly(ctx: Context, dao: MfsSmsDao) {
        val trustedSenders = MfsSmsPreferences.getTrustedSenders(ctx).filter { it.enabled }
        if (trustedSenders.isEmpty()) return
        val cutoffMs = System.currentTimeMillis() - 3L * 60L * 60L * 1000L
        runCatching {
            val cursor = ctx.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                arrayOf(
                    Telephony.Sms.Inbox.ADDRESS,
                    Telephony.Sms.Inbox.BODY,
                    Telephony.Sms.Inbox.DATE,
                ),
                "${Telephony.Sms.Inbox.DATE} >= ?",
                arrayOf(cutoffMs.toString()),
                "${Telephony.Sms.Inbox.DATE} DESC",
            )
            cursor?.use { c ->
                val idxAddr = c.getColumnIndex(Telephony.Sms.Inbox.ADDRESS)
                val idxBody = c.getColumnIndex(Telephony.Sms.Inbox.BODY)
                val idxDate = c.getColumnIndex(Telephony.Sms.Inbox.DATE)
                while (c.moveToNext()) {
                    val sender = if (idxAddr >= 0) c.getString(idxAddr).orEmpty().trim() else continue
                    val matchedProv = trustedSenders.firstOrNull {
                        it.senderId.equals(sender, ignoreCase = true)
                    }?.provider ?: continue
                    val body = if (idxBody >= 0) c.getString(idxBody).orEmpty() else continue
                    val dateMs = if (idxDate >= 0) c.getLong(idxDate) else System.currentTimeMillis()
                    val parsed = MfsSmsParser.parse(matchedProv, sender, body, dateMs) ?: continue
                    dao.insertIgnore(
                        QueuedMfsSmsEntity(
                            dedupeKey = "${parsed.provider}_${parsed.trxId}",
                            provider = parsed.provider,
                            senderAddress = parsed.senderAddress,
                            trxId = parsed.trxId,
                            amountBdt = parsed.amountBdt,
                            referenceCode = parsed.referenceCode,
                            receivedAtMs = parsed.receivedAtMs,
                            syncStatus = MfsSmsSyncStatus.PENDING,
                        ),
                    )
                }
            }
        }
    }

    companion object {
        private const val UNIQUE_WORK = "mfs_sms_sync_work"
        private const val KEY_PING_ID = "ping_id"

        fun enqueueNow(context: Context, pingId: String = "") {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val input = Data.Builder()
                .putString(KEY_PING_ID, pingId)
                .build()
            val req = OneTimeWorkRequestBuilder<MfsSmsSyncWorker>()
                .setConstraints(constraints)
                .setInputData(input)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_WORK, ExistingWorkPolicy.REPLACE, req)
        }
    }
}
