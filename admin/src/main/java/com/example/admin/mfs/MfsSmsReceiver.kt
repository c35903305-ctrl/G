package com.example.admin.mfs

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Native SMS BroadcastReceiver inside Admin App.
 * Strictly ignores ALL SMS when disabled, from untrusted senders, or non-payment SMS —
 * ZERO untrusted or personal SMS details are ever stored.
 */
class MfsSmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (!MfsSmsPreferences.isMonitoringEnabled(context)) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        // Group multipart SMS fragments by sender address
        val grouped = linkedMapOf<String, Pair<StringBuilder, Long>>()
        for (sms in messages) {
            val sender = sms.originatingAddress?.trim().orEmpty()
            if (sender.isBlank()) continue
            val ts = sms.timestampMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
            val entry = grouped.getOrPut(sender) { StringBuilder() to ts }
            entry.first.append(sms.messageBody.orEmpty())
        }
        if (grouped.isEmpty()) return

        val pendingResult = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                var insertedAny = false
                val dao = MfsSmsDatabase.getInstance(appCtx).smsDao()
                for ((sender, bodyAndTs) in grouped) {
                    // 1. Strict match against Admin-configured Trusted Sender List (empty initially -> ignore all!)
                    val matchedSender = MfsSmsPreferences.matchTrustedSender(
                        MfsSmsPreferences.getTrustedSenders(appCtx),
                        sender,
                    ) ?: continue

                    // 2. Parse only official receive-money bKash/Nagad SMS metadata
                    val parsed = MfsSmsParser.parse(
                        expectedProvider = matchedSender.provider,
                        senderAddress = matchedSender.senderId,
                        body = bodyAndTs.first.toString(),
                        receivedAtMs = bodyAndTs.second,
                    ) ?: continue

                    val entity = QueuedMfsSmsEntity(
                        dedupeKey = "${parsed.provider}_${parsed.trxId}",
                        provider = parsed.provider,
                        senderAddress = parsed.senderAddress,
                        trxId = parsed.trxId,
                        amountBdt = parsed.amountBdt,
                        referenceCode = parsed.referenceCode,
                        receivedAtMs = parsed.receivedAtMs,
                        syncStatus = MfsSmsSyncStatus.PENDING,
                    )
                    val rowId = dao.insertIgnore(entity)
                    if (rowId > 0L) insertedAny = true
                }
                if (insertedAny) {
                    MfsSmsSyncWorker.enqueueNow(appCtx, pingId = "")
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
