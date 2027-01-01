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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class MfsSmsSyncResult(
    val ok: Boolean,
    val errorMessage: String = "",
    val hasReadSmsPermission: Boolean = true,
    val trustedSenderCount: Int = 0,
    val scannedInboxCount: Int = 0,
    val matchedTrustedSmsCount: Int = 0,
    val parsedSmsCount: Int = 0,
    val unparsedTrustedCount: Int = 0,
    val newlyQueuedCount: Int = 0,
    val uploadedCount: Int = 0,
    val autoMatchedCount: Int = 0,
    val duplicateCount: Int = 0,
    val ignoredUntrustedCount: Int = 0,
    val failedLocalCount: Int = 0,
) {
    fun summaryMessage(): String {
        if (!ok) return errorMessage.ifBlank { "SMS sync failed. Please try again." }
        if (!hasReadSmsPermission) {
            return "READ_SMS permission missing — allow SMS permission to scan missed trusted messages."
        }
        if (trustedSenderCount == 0) {
            return "Trusted Sender List is empty. Add your real bKash/Nagad Sender IDs in Senders tab first."
        }
        val parts = mutableListOf<String>()
        if (uploadedCount > 0) {
            parts += if (autoMatchedCount > 0) {
                "Synced $uploadedCount SMS ($autoMatchedCount auto-verified)"
            } else {
                "Synced $uploadedCount new SMS to server"
            }
        }
        if (duplicateCount > 0) {
            parts += "$duplicateCount already on server"
        }
        if (ignoredUntrustedCount > 0) {
            parts += "$ignoredUntrustedCount rejected by server sender check"
        }
        if (parts.isEmpty()) {
            return when {
                matchedTrustedSmsCount == 0 ->
                    "Checked $scannedInboxCount SMS — no messages found from your $trustedSenderCount trusted sender(s)."
                parsedSmsCount == 0 && unparsedTrustedCount > 0 ->
                    "Found $unparsedTrustedCount trusted SMS, but none matched incoming payment format (check SMS Inbox tab)."
                else ->
                    "Up to date — $parsedSmsCount trusted payment SMS already synced."
            }
        }
        if (unparsedTrustedCount > 0) {
            parts += "$unparsedTrustedCount non-payment/unparsed skipped"
        }
        return parts.joinToString(" • ") + "."
    }
}

/**
 * Shared trusted-SMS sync engine used by both foreground Manual Sync button
 * and background WorkManager / FCM ping worker.
 * Untrusted or personal SMS are ALWAYS ignored in-memory and never queued or uploaded.
 */
object MfsSmsSyncEngine {
    private const val MANUAL_LOOKBACK_MS = 30L * 24L * 60L * 60L * 1000L // 30 days
    private const val AUTO_LOOKBACK_MS = 48L * 60L * 60L * 1000L // 48 hours
    private const val MANUAL_MAX_SCAN = 500
    private const val AUTO_MAX_SCAN = 250

    private data class InboxScanStats(
        val scannedCount: Int = 0,
        val matchedTrustedCount: Int = 0,
        val parsedCount: Int = 0,
        val unparsedTrustedCount: Int = 0,
        val newlyQueuedCount: Int = 0,
    )

    suspend fun syncNow(
        context: Context,
        manual: Boolean,
        pingId: String = "",
        workerUrlOverride: String = "",
    ): MfsSmsSyncResult = withContext(Dispatchers.IO) {
        val ctx = context.applicationContext
        val resolvedUrl = workerUrlOverride.trim().trimEnd('/')
            .ifBlank { BackendApiClient.workerUrl }
            .ifBlank { MfsSmsPreferences.getWorkerUrl(ctx) }
        if (resolvedUrl.startsWith("http")) {
            BackendApiClient.workerUrl = resolvedUrl
            MfsSmsPreferences.saveWorkerUrl(ctx, resolvedUrl)
        }
        if (!BackendApiClient.isConfigured()) {
            return@withContext MfsSmsSyncResult(
                ok = false,
                errorMessage = "Server URL not configured yet. Open Settings first.",
            )
        }

        // On manual sync OR device online status check ping with empty local cache,
        // refresh the latest Trusted Sender List directly from server first.
        val isStatusPing = pingId.isNotBlank()
        val shouldRefreshSenders = manual || (isStatusPing && MfsSmsPreferences.getTrustedSenders(ctx).none { it.enabled })
        if (shouldRefreshSenders) {
            BackendApiClient.post("/api/admin/mfs/overview", JSONObject())
                .onSuccess { res ->
                    if (res.optBoolean("ok", false)) {
                        val parsed = parseMfsOverview(res)
                        MfsSmsPreferences.saveTrustedSenders(
                            ctx,
                            parsed.trustedSenders.map {
                                CachedTrustedSender(it.id, it.provider, it.senderId, it.label, it.enabled)
                            },
                        )
                    }
                }
        }

        val dao = MfsSmsDatabase.getInstance(ctx).smsDao()
        val hasReadPerm = ContextCompat.checkSelfPermission(
            ctx,
            Manifest.permission.READ_SMS,
        ) == PackageManager.PERMISSION_GRANTED
        val trustedSenders = MfsSmsPreferences.getTrustedSenders(ctx).filter { it.enabled }

        // On manual sync: ALWAYS reset stuck FAILED queue items and ALWAYS scan inbox (even if auto-monitor switch is OFF).
        if (manual) {
            dao.resetFailedToPending()
        }

        // Automatically scan missed trusted SMS whenever the server checks device online status (pingId present)
        // as well as during manual sync or active monitoring.
        val shouldScanInbox = hasReadPerm && (manual || isStatusPing || MfsSmsPreferences.isMonitoringEnabled(ctx))
        val scanStats = if (shouldScanInbox && trustedSenders.isNotEmpty()) {
            scanInboxTrustedOnly(
                ctx = ctx,
                dao = dao,
                trustedSenders = trustedSenders,
                lookbackMs = if (manual) MANUAL_LOOKBACK_MS else AUTO_LOOKBACK_MS,
                maxMessages = if (manual) MANUAL_MAX_SCAN else AUTO_MAX_SCAN,
            )
        } else {
            InboxScanStats()
        }

        var totalUploaded = 0
        var totalAutoMatched = 0
        var totalDuplicates = 0
        var totalIgnored = 0
        var lastError = ""
        var anyUploadFailed = false

        // Drain pending queue in batches of 50 (up to 5 batches per sync call)
        for (attempt in 0 until 5) {
            val batch = dao.getRetryableBatch()
            if (batch.isEmpty()) break

            val pendingBefore = dao.countPending()
            val syncedBefore = dao.countSynced()
            val failedBefore = dao.countFailed()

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
                .put("pendingQueueCount", pendingBefore)
                .put("syncedQueueCount", syncedBefore)
                .put("failedQueueCount", failedBefore)

            val res = BackendApiClient.post("/api/admin/mfs/sms-ingest", payload)
            if (res.isSuccess) {
                val json = res.getOrThrow()
                if (!json.optBoolean("ok", false)) {
                    val err = json.optString("error").ifBlank { "Server rejected SMS sync." }
                    dao.markFailedIncrement(ids, err.take(120))
                    lastError = err
                    anyUploadFailed = true
                    break
                }
                totalUploaded += json.optInt("syncedCount", 0)
                totalAutoMatched += json.optInt("autoMatchedCount", 0)
                totalDuplicates += json.optInt("duplicateCount", 0)
                totalIgnored += json.optInt("ignoredUntrustedCount", 0)
                dao.markSynced(ids)
                if (batch.size < 50) break
            } else {
                val err = res.exceptionOrNull()?.message.orEmpty().ifBlank { "Network error uploading SMS." }
                dao.markFailedIncrement(ids, err.take(120))
                lastError = err
                anyUploadFailed = true
                break
            }
        }

        if (!anyUploadFailed) {
            dao.pruneOldSynced(System.currentTimeMillis() - 14L * 24L * 60L * 60L * 1000L)
        }

        val pendingAfter = dao.countPending()
        val syncedAfter = dao.countSynced()
        val failedAfter = dao.countFailed()

        val hbRes = BackendApiClient.post(
            "/api/admin/mfs/heartbeat",
            JSONObject()
                .put("fcmToken", MfsSmsPreferences.getFcmToken(ctx))
                .put("pingId", pingId)
                .put("pendingQueueCount", pendingAfter)
                .put("syncedQueueCount", syncedAfter)
                .put("failedQueueCount", failedAfter)
                .put("monitoringEnabled", MfsSmsPreferences.isMonitoringEnabled(ctx)),
        )
        if (!anyUploadFailed && hbRes.isFailure) {
            lastError = hbRes.exceptionOrNull()?.message.orEmpty().ifBlank { "Heartbeat failed." }
        }
        if (!anyUploadFailed) {
            MfsSmsPreferences.setLastSyncMs(ctx, System.currentTimeMillis())
        }

        MfsSmsSyncResult(
            ok = !anyUploadFailed && hbRes.isSuccess,
            errorMessage = lastError,
            hasReadSmsPermission = hasReadPerm,
            trustedSenderCount = trustedSenders.size,
            scannedInboxCount = scanStats.scannedCount,
            matchedTrustedSmsCount = scanStats.matchedTrustedCount,
            parsedSmsCount = scanStats.parsedCount,
            unparsedTrustedCount = scanStats.unparsedTrustedCount,
            newlyQueuedCount = scanStats.newlyQueuedCount,
            uploadedCount = totalUploaded,
            autoMatchedCount = totalAutoMatched,
            duplicateCount = totalDuplicates,
            ignoredUntrustedCount = totalIgnored,
            failedLocalCount = failedAfter,
        )
    }

    /**
     * Scans SMS inbox strictly filtering by active Trusted Sender List.
     * Untrusted / personal SMS are skipped immediately in-memory and never persisted.
     */
    private suspend fun scanInboxTrustedOnly(
        ctx: Context,
        dao: MfsSmsDao,
        trustedSenders: List<CachedTrustedSender>,
        lookbackMs: Long,
        maxMessages: Int,
    ): InboxScanStats {
        val cutoffMs = System.currentTimeMillis() - lookbackMs
        var scanned = 0
        var matchedTrusted = 0
        var parsedCount = 0
        var unparsedTrusted = 0
        var newlyQueued = 0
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
                while (c.moveToNext() && scanned < maxMessages) {
                    scanned++
                    val sender = if (idxAddr >= 0) c.getString(idxAddr).orEmpty().trim() else continue
                    val matchedSender = MfsSmsPreferences.matchTrustedSender(trustedSenders, sender)
                        ?: continue
                    matchedTrusted++
                    val body = if (idxBody >= 0) c.getString(idxBody).orEmpty() else continue
                    val dateMs = if (idxDate >= 0) c.getLong(idxDate) else System.currentTimeMillis()
                    // Use canonical trusted senderId so server-side strict allowlist matches cleanly
                    val parsed = MfsSmsParser.parse(
                        expectedProvider = matchedSender.provider,
                        senderAddress = matchedSender.senderId,
                        body = body,
                        receivedAtMs = dateMs,
                    )
                    if (parsed == null) {
                        unparsedTrusted++
                        continue
                    }
                    parsedCount++
                    val rowId = dao.insertIgnore(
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
                    if (rowId > 0L) newlyQueued++
                }
            }
        }
        return InboxScanStats(
            scannedCount = scanned,
            matchedTrustedCount = matchedTrusted,
            parsedCount = parsedCount,
            unparsedTrustedCount = unparsedTrusted,
            newlyQueuedCount = newlyQueued,
        )
    }
}

/**
 * WorkManager background sync worker for bKash/Nagad SMS verification.
 * Handles offline retry, deduplication, recent-inbox recovery on FCM ping,
 * and Admin device heartbeat acknowledgements.
 */
class MfsSmsSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val pingId = inputData.getString(KEY_PING_ID).orEmpty().trim()
        val isManual = inputData.getBoolean(KEY_MANUAL, false)
        val result = MfsSmsSyncEngine.syncNow(
            context = applicationContext,
            manual = isManual,
            pingId = pingId,
        )
        return when {
            result.ok -> Result.success()
            runAttemptCount < 4 -> Result.retry()
            else -> Result.failure()
        }
    }

    companion object {
        private const val UNIQUE_WORK = "mfs_sms_sync_work"
        private const val KEY_PING_ID = "ping_id"
        private const val KEY_MANUAL = "is_manual"

        fun enqueueNow(context: Context, pingId: String = "", manual: Boolean = false) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val input = Data.Builder()
                .putString(KEY_PING_ID, pingId)
                .putBoolean(KEY_MANUAL, manual)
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
