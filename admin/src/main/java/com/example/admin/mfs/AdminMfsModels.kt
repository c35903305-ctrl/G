package com.example.admin.mfs

import org.json.JSONArray
import org.json.JSONObject

data class MfsVerificationStats(
    val totalTransactions: Int = 0,
    val verified: Int = 0,
    val pending: Int = 0,
    val autoVerified: Int = 0,
    val manualRequests: Int = 0,
    val rejected: Int = 0,
    val suspicious: Int = 0,
    val waitingForSync: Int = 0,
    val totalDepositAmountBdt: Double = 0.0,
    val totalDepositAmountUsd: Double = 0.0,
)

data class MfsDeviceHealth(
    val lastHeartbeatMs: Long = 0L,
    val pendingQueueCount: Int = 0,
    val syncedQueueCount: Int = 0,
    val failedQueueCount: Int = 0,
    val monitoringEnabled: Boolean = false,
)

data class MfsTrustedSenderItem(
    val id: String,
    val provider: String,
    val senderId: String,
    val label: String,
    val enabled: Boolean,
)

data class MfsUnifiedRecord(
    val id: String,
    val isDepositRequest: Boolean,
    val depositRequestId: String,
    val userId: String,
    val userName: String,
    val provider: String,
    val amountBdt: Double,
    val amountUsd: Double,
    val trxId: String,
    val referenceCode: String,
    val senderAddress: String,
    val verificationMethod: String,
    val status: String,
    val note: String,
    val timeMs: Long,
)

data class MfsUserPickItem(
    val userId: String,
    val displayName: String,
    val email: String,
)

data class MfsOverviewData(
    val stats: MfsVerificationStats = MfsVerificationStats(),
    val deviceHealth: MfsDeviceHealth = MfsDeviceHealth(),
    val trustedSenders: List<MfsTrustedSenderItem> = emptyList(),
    val records: List<MfsUnifiedRecord> = emptyList(),
    val syncLogsCount: Int = 0,
)

internal fun parseMfsOverview(json: JSONObject): MfsOverviewData {
    val st = json.optJSONObject("stats")
    val stats = MfsVerificationStats(
        totalTransactions = st?.optInt("totalTransactions", 0) ?: 0,
        verified = st?.optInt("verified", 0) ?: 0,
        pending = st?.optInt("pending", 0) ?: 0,
        autoVerified = st?.optInt("autoVerified", 0) ?: 0,
        manualRequests = st?.optInt("manualRequests", 0) ?: 0,
        rejected = st?.optInt("rejected", 0) ?: 0,
        suspicious = st?.optInt("suspicious", 0) ?: 0,
        waitingForSync = st?.optInt("waitingForSync", 0) ?: 0,
        totalDepositAmountBdt = st?.optDouble("totalDepositAmountBdt", 0.0) ?: 0.0,
        totalDepositAmountUsd = st?.optDouble("totalDepositAmountUsd", 0.0) ?: 0.0,
    )
    val dh = json.optJSONObject("deviceHealth")
    val health = MfsDeviceHealth(
        lastHeartbeatMs = dh?.optLong("lastHeartbeatMs", 0L) ?: 0L,
        pendingQueueCount = dh?.optInt("pendingQueueCount", 0) ?: 0,
        syncedQueueCount = dh?.optInt("syncedQueueCount", 0) ?: 0,
        failedQueueCount = dh?.optInt("failedQueueCount", 0) ?: 0,
        monitoringEnabled = dh?.optBoolean("monitoringEnabled", false) ?: false,
    )

    val senders = mutableListOf<MfsTrustedSenderItem>()
    val sArr: JSONArray? = json.optJSONArray("trustedSenders")
    if (sArr != null) {
        for (i in 0 until sArr.length()) {
            val o = sArr.optJSONObject(i) ?: continue
            senders += MfsTrustedSenderItem(
                id = o.optString("id"),
                provider = o.optString("provider").uppercase(),
                senderId = o.optString("senderId"),
                label = o.optString("label"),
                enabled = o.optBoolean("enabled", true),
            )
        }
    }

    val seenReqIds = hashSetOf<String>()
    val records = mutableListOf<MfsUnifiedRecord>()
    val txArr = json.optJSONArray("transactions")
    if (txArr != null) {
        for (i in 0 until txArr.length()) {
            val o = txArr.optJSONObject(i) ?: continue
            val reqId = o.optString("depositRequestId").trim()
            if (reqId.isNotBlank()) seenReqIds += reqId
            records += MfsUnifiedRecord(
                id = o.optString("id"),
                isDepositRequest = false,
                depositRequestId = reqId,
                userId = o.optString("userId"),
                userName = o.optString("userName").ifBlank { if (o.optString("userId").isBlank()) "Unclaimed SMS" else "User" },
                provider = o.optString("provider").uppercase(),
                amountBdt = o.optDouble("amountBdt", 0.0),
                amountUsd = o.optDouble("amountUsd", 0.0),
                trxId = o.optString("trxId"),
                referenceCode = o.optString("referenceCode"),
                senderAddress = o.optString("senderAddress"),
                verificationMethod = o.optString("verificationMethod").ifBlank { "AUTO_SMS" },
                status = o.optString("status").uppercase().ifBlank { "WAITING_SYNC" },
                note = o.optString("notes"),
                timeMs = o.optLong("transactionTimeMs", o.optLong("receivedAtMs", 0L)),
            )
        }
    }

    val reqArr = json.optJSONArray("depositRequests")
    if (reqArr != null) {
        for (i in 0 until reqArr.length()) {
            val o = reqArr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            val status = o.optString("status").uppercase()
            if (id in seenReqIds && status == "VERIFIED") continue
            records += MfsUnifiedRecord(
                id = id,
                isDepositRequest = true,
                depositRequestId = id,
                userId = o.optString("userId"),
                userName = o.optString("userName").ifBlank { "User" },
                provider = o.optString("provider").uppercase(),
                amountBdt = o.optDouble("amountBdt", 0.0),
                amountUsd = o.optDouble("amountUsd", 0.0),
                trxId = o.optString("trxId"),
                referenceCode = o.optString("referenceCode"),
                senderAddress = o.optString("senderAddress"),
                verificationMethod = o.optString("verificationMethod").ifBlank { "WAITING_PAYMENT" },
                status = status.ifBlank { "PENDING" },
                note = o.optString("note"),
                timeMs = 0L,
            )
        }
    }

    val syncArr = json.optJSONArray("syncLogs")
    return MfsOverviewData(
        stats = stats,
        deviceHealth = health,
        trustedSenders = senders,
        records = records.sortedWith(
            compareByDescending<MfsUnifiedRecord> {
                when (it.status) {
                    "PENDING" -> 5
                    "SUSPICIOUS" -> 4
                    "WAITING_SYNC" -> 3
                    "WAITING_PAYMENT" -> 2
                    else -> 1
                }
            }.thenByDescending { it.timeMs },
        ),
        syncLogsCount = syncArr?.length() ?: 0,
    )
}
