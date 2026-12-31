package com.example.admin

import org.json.JSONObject

data class AdminWalletTotals(
    val advertiserCount: Int = 0,
    val totalAvailableUsd: Double = 0.0,
    val totalReservedUsd: Double = 0.0,
    val totalFrozenUsd: Double = 0.0,
    val totalSpentUsd: Double = 0.0,
    val totalDepositedUsd: Double = 0.0,
    val totalCommissionUsd: Double = 0.0,
    val totalPurchasedReferrals: Int = 0,
) {
    val totalEscrowUsd: Double get() = totalReservedUsd + totalFrozenUsd
    val totalManagedUsd: Double get() = totalAvailableUsd + totalReservedUsd + totalFrozenUsd + totalSpentUsd
}

data class AdminCampaignCounts(
    val active: Int = 0,
    val paused: Int = 0,
    val completed: Int = 0,
    val cancelled: Int = 0,
    val total: Int = 0,
)

data class AdminSubmissionCounts(
    val approved: Int = 0,
    val autoApproved: Int = 0,
    val pending: Int = 0,
    val recheckPending: Int = 0,
    val rejectedOpen: Int = 0,
    val appealed: Int = 0,
    val finalRejected: Int = 0,
    val chargebackApproved: Int = 0,
    val total: Int = 0,
)

data class AdminDisputeCounts(
    val openAppeals: Int = 0,
    val openChargebacks: Int = 0,
    val openRechecks: Int = 0,
    val resolved: Int = 0,
    val totalOpen: Int = 0,
)

data class AdminDepositCounts(
    val paidCount: Int = 0,
    val paidUsd: Double = 0.0,
    val epsUsd: Double = 0.0,
    val binanceUsd: Double = 0.0,
    val cryptApiUsd: Double = 0.0,
    val cryptApiBep20Usd: Double = 0.0,
    val cryptApiPolygonUsd: Double = 0.0,
    val cryptApiErc20Usd: Double = 0.0,
    val cryptApiLtcUsd: Double = 0.0,
    val pendingCount: Int = 0,
)

data class AdminReportCounts(
    val open: Int = 0,
    val resolved: Int = 0,
)

data class AdminDailyPoint(
    val dateKey: String,
    val label: String,
    val submissions: Int,
    val approvals: Int,
    val depositsUsd: Double,
)

data class AdminDisputeItem(
    val id: String,
    val submissionId: String,
    val campaignId: String,
    val campaignName: String,
    val workerId: String,
    val workerName: String,
    val advertiserId: String,
    val advertiserName: String,
    val type: String, // APPEAL | CHARGEBACK | RECHECK
    val status: String, // OPEN | RESOLVED
    val resolution: String,
    val reason: String,
    val adminNote: String,
    val proofText: String,
    val proofImageUrls: List<String>,
    val videoProofUrl: String = "",
    val submissionStatus: String,
    val rewardUsd: Double,
    val workerLeaves: Double,
    val createdAt: String,
)

data class AdminCampaignItem(
    val id: String,
    val name: String,
    val taskType: String,
    val advertiserId: String,
    val advertiserName: String,
    val status: String,
    val rewardUsd: Double,
    val totalSlots: Int,
    val usedSlots: Int,
    val remainingSlots: Int,
    val approvedCount: Int,
    val completedCount: Int,
    val pendingReviewCount: Int,
    val maxPerUser: Int,
    val minSubmitMinutes: Int,
    val taskUrl: String = "",
    val textProofLabel: String = "",
    val imageProofLabel: String = "",
    val description: String = "",
    val instructions: String = "",
    val submittedCount: Int = 0,
    val createdAt: String,
)

data class AdminDepositItem(
    val id: String,
    val userId: String,
    val gateway: String,
    val status: String,
    val usdAmount: Double,
    val bdtAmount: Double,
    val gatewayTxId: String,
    val createdAt: String,
)

data class AdminReportItem(
    val id: String,
    val reporterId: String,
    val targetType: String,
    val targetId: String,
    val reason: String,
    val status: String,
    val adminNote: String,
    val createdAt: String,
)

data class AdminPendingSubmission(
    val id: String,
    val campaignId: String,
    val campaignName: String,
    val workerId: String,
    val workerName: String,
    val advertiserId: String,
    val advertiserName: String,
    val status: String,
    val proofText: String,
    val proofImageUrls: List<String>,
    val videoProofUrl: String = "",
    val textProofLabel: String = "",
    val imageProofLabel: String = "",
    val recheckUsed: Boolean = false,
    val reviewDeadlineMs: Long = 0L,
    val rewardUsd: Double = 0.0,
    val workerLeaves: Double = 0.0,
    val submittedAt: String = "",
)

data class AdminCampaignSubmissionItem(
    val id: String,
    val campaignId: String,
    val campaignName: String,
    val workerId: String,
    val workerName: String,
    val workerEmail: String,
    val status: String,
    val proofText: String,
    val proofImageUrls: List<String>,
    val videoProofUrl: String = "",
    val textProofLabel: String = "",
    val imageProofLabel: String = "",
    val recheckUsed: Boolean = false,
    val allowRecheckOnReject: Boolean = false,
    val finalizedByAdmin: Boolean = false,
    val rejectReason: String = "",
    val rejectNote: String = "",
    val adminNote: String = "",
    val chargebackRequested: Boolean = false,
    val chargebackStatus: String = "",
    val chargebackReason: String = "",
    val openDisputeId: String = "",
    val openDisputeType: String = "",
    val openDisputeReason: String = "",
    val rewardUsd: Double = 0.0,
    val workerLeaves: Double = 0.0,
    val submittedAtMs: Long = 0L,
    val decidedAtMs: Long = 0L,
    val reviewDeadlineMs: Long = 0L,
    val disputeDeadlineMs: Long = 0L,
    val chargebackDeadlineMs: Long = 0L,
    val submittedAt: String = "",
)

data class AdminRoadmapItem(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val status: String = "UPCOMING", // LIVE | UPCOMING | PLANNED | UNDER_DEVELOPMENT
    val launchDate: String = "",
    val imageUrl: String = "",
    val order: Int = 0,
)

data class AdminMarketplaceState(
    val isLoading: Boolean = false,
    val isActionBusy: Boolean = false,
    val loadedOnce: Boolean = false,
    val error: String? = null,
    val walletTotals: AdminWalletTotals = AdminWalletTotals(),
    val campaignCounts: AdminCampaignCounts = AdminCampaignCounts(),
    val submissionCounts: AdminSubmissionCounts = AdminSubmissionCounts(),
    val disputeCounts: AdminDisputeCounts = AdminDisputeCounts(),
    val depositCounts: AdminDepositCounts = AdminDepositCounts(),
    val reportCounts: AdminReportCounts = AdminReportCounts(),
    val dailySeries: List<AdminDailyPoint> = emptyList(),
    val disputes: List<AdminDisputeItem> = emptyList(),
    val pendingSubmissions: List<AdminPendingSubmission> = emptyList(),
    val campaigns: List<AdminCampaignItem> = emptyList(),
    val deposits: List<AdminDepositItem> = emptyList(),
    val reports: List<AdminReportItem> = emptyList(),
    val activeCampaignDetailId: String? = null,
    val campaignSubmissions: List<AdminCampaignSubmissionItem> = emptyList(),
    val campaignSubmissionsLoading: Boolean = false,
    val campaignSubmissionsError: String? = null,
)

fun parseAdminMarketplaceOverview(json: JSONObject): AdminMarketplaceState {
    val wt = json.optJSONObject("walletTotals") ?: JSONObject()
    val cc = json.optJSONObject("campaignCounts") ?: JSONObject()
    val sc = json.optJSONObject("submissionCounts") ?: JSONObject()
    val dc = json.optJSONObject("disputeCounts") ?: JSONObject()
    val depc = json.optJSONObject("depositCounts") ?: JSONObject()
    val rc = json.optJSONObject("reportCounts") ?: JSONObject()

    val dailyList = mutableListOf<AdminDailyPoint>()
    val dailyArr = json.optJSONArray("dailySeries")
    if (dailyArr != null) {
        for (i in 0 until dailyArr.length()) {
            val o = dailyArr.optJSONObject(i) ?: continue
            dailyList += AdminDailyPoint(
                dateKey = o.optString("dateKey"),
                label = o.optString("label"),
                submissions = o.optInt("submissions", 0),
                approvals = o.optInt("approvals", 0),
                depositsUsd = o.optDouble("depositsUsd", 0.0),
            )
        }
    }

    val disputeList = mutableListOf<AdminDisputeItem>()
    val dispArr = json.optJSONArray("disputes")
    if (dispArr != null) {
        for (i in 0 until dispArr.length()) {
            val o = dispArr.optJSONObject(i) ?: continue
            val urls = mutableListOf<String>()
            val uArr = o.optJSONArray("newProofUrls") ?: o.optJSONArray("proofImageUrls")
            if (uArr != null) {
                for (j in 0 until uArr.length()) {
                    val s = uArr.optString(j).trim()
                    if (s.startsWith("http")) urls += s
                }
            }
            val origArr = o.optJSONArray("proofImageUrls")
            if (origArr != null && origArr !== uArr) {
                for (j in 0 until origArr.length()) {
                    val s = origArr.optString(j).trim()
                    if (s.startsWith("http") && !urls.contains(s)) urls += s
                }
            }
            val reason = listOf(
                o.optString("advertiserReason"),
                o.optString("workerNote"),
                o.optString("reason"),
            ).firstOrNull { it.isNotBlank() }.orEmpty()

            disputeList += AdminDisputeItem(
                id = o.optString("id"),
                submissionId = o.optString("submissionId"),
                campaignId = o.optString("campaignId"),
                campaignName = o.optString("campaignName", "Task"),
                workerId = o.optString("workerId"),
                workerName = o.optString("workerName", "Worker"),
                advertiserId = o.optString("advertiserId"),
                advertiserName = o.optString("advertiserName"),
                type = o.optString("type", "APPEAL").uppercase(),
                status = o.optString("status", "OPEN").uppercase(),
                resolution = o.optString("resolution"),
                reason = reason,
                adminNote = o.optString("adminNote"),
                proofText = o.optString("proofText"),
                proofImageUrls = urls,
                videoProofUrl = o.optString("videoProofUrl"),
                submissionStatus = o.optString("submissionStatus"),
                rewardUsd = o.optDouble("rewardUsd", 0.0),
                workerLeaves = o.optDouble("workerLeaves", 0.0),
                createdAt = o.optString("createdAt"),
            )
        }
    }

    val campList = mutableListOf<AdminCampaignItem>()
    val campArr = json.optJSONArray("campaigns")
    if (campArr != null) {
        for (i in 0 until campArr.length()) {
            val o = campArr.optJSONObject(i) ?: continue
            val totalSlots = o.optInt("totalSlots", 0)
            val usedSlots = o.optInt("usedSlots", 0)
            campList += AdminCampaignItem(
                id = o.optString("id"),
                name = o.optString("name", "Task"),
                taskType = o.optString("taskType", "REFERRAL").ifBlank { "REFERRAL" },
                advertiserId = o.optString("advertiserId"),
                advertiserName = o.optString("advertiserName"),
                status = o.optString("status", "ACTIVE").uppercase(),
                rewardUsd = o.optDouble("rewardUsd", 0.0),
                totalSlots = totalSlots,
                usedSlots = usedSlots,
                remainingSlots = o.optInt("remainingSlots", (totalSlots - usedSlots).coerceAtLeast(0)),
                approvedCount = o.optInt("approvedCount", 0),
                completedCount = o.optInt("completedCount", 0),
                pendingReviewCount = o.optInt("pendingReviewCount", 0),
                maxPerUser = o.optInt("maxPerUser", 1),
                minSubmitMinutes = o.optInt("minSubmitMinutes", 0),
                taskUrl = o.optString("taskUrl"),
                textProofLabel = o.optString("textProofLabel"),
                imageProofLabel = o.optString("imageProofLabel"),
                description = o.optString("description"),
                instructions = o.optString("instructions"),
                submittedCount = o.optInt("submittedCount", 0),
                createdAt = o.optString("createdAt"),
            )
        }
    }

    val depList = mutableListOf<AdminDepositItem>()
    val depArr = json.optJSONArray("deposits")
    if (depArr != null) {
        for (i in 0 until depArr.length()) {
            val o = depArr.optJSONObject(i) ?: continue
            depList += AdminDepositItem(
                id = o.optString("id"),
                userId = o.optString("userId"),
                gateway = o.optString("provider").ifBlank { o.optString("gateway") }.ifBlank { o.optString("method", "EPS") }.uppercase(),
                status = o.optString("status", "PENDING").uppercase(),
                usdAmount = o.optDouble("usdAmount", o.optDouble("amountUsd", 0.0)),
                bdtAmount = o.optDouble("bdtAmount", o.optDouble("amountBdt", 0.0)),
                gatewayTxId = o.optString("gatewayTxId", o.optString("orderId")),
                createdAt = o.optString("createdAt"),
            )
        }
    }

    val repList = mutableListOf<AdminReportItem>()
    val repArr = json.optJSONArray("reports")
    if (repArr != null) {
        for (i in 0 until repArr.length()) {
            val o = repArr.optJSONObject(i) ?: continue
            repList += AdminReportItem(
                id = o.optString("id"),
                reporterId = o.optString("reporterId"),
                targetType = o.optString("targetType", "CAMPAIGN").uppercase(),
                targetId = o.optString("targetId"),
                reason = o.optString("reason"),
                status = o.optString("status", "OPEN").uppercase(),
                adminNote = o.optString("adminNote"),
                createdAt = o.optString("createdAt"),
            )
        }
    }

    val pendingList = mutableListOf<AdminPendingSubmission>()
    val pendingArr = json.optJSONArray("pendingSubmissions")
    if (pendingArr != null) {
        for (i in 0 until pendingArr.length()) {
            val o = pendingArr.optJSONObject(i) ?: continue
            val urls = mutableListOf<String>()
            val uArr = o.optJSONArray("proofImageUrls")
            if (uArr != null) {
                for (j in 0 until uArr.length()) {
                    val s = uArr.optString(j).trim()
                    if (s.startsWith("http")) urls += s
                }
            }
            pendingList += AdminPendingSubmission(
                id = o.optString("id"),
                campaignId = o.optString("campaignId"),
                campaignName = o.optString("campaignName", "Task"),
                workerId = o.optString("workerId"),
                workerName = o.optString("workerName", "Worker"),
                advertiserId = o.optString("advertiserId"),
                advertiserName = o.optString("advertiserName"),
                status = o.optString("status", "PENDING").uppercase(),
                proofText = o.optString("proofText"),
                proofImageUrls = urls,
                videoProofUrl = o.optString("videoProofUrl"),
                textProofLabel = o.optString("textProofLabel"),
                imageProofLabel = o.optString("imageProofLabel"),
                recheckUsed = o.optBoolean("recheckUsed", false),
                reviewDeadlineMs = o.optLong("reviewDeadlineMs", 0L),
                rewardUsd = o.optDouble("rewardUsd", 0.0),
                workerLeaves = o.optDouble("workerLeaves", 0.0),
                submittedAt = o.optString("submittedAt"),
            )
        }
    }

    return AdminMarketplaceState(
        isLoading = false,
        isActionBusy = false,
        loadedOnce = true,
        error = null,
        walletTotals = AdminWalletTotals(
            advertiserCount = wt.optInt("advertiserCount", 0),
            totalAvailableUsd = wt.optDouble("totalAvailableUsd", 0.0),
            totalReservedUsd = wt.optDouble("totalReservedUsd", 0.0),
            totalFrozenUsd = wt.optDouble("totalFrozenUsd", 0.0),
            totalSpentUsd = wt.optDouble("totalSpentUsd", 0.0),
            totalDepositedUsd = wt.optDouble("totalDepositedUsd", 0.0),
            totalCommissionUsd = wt.optDouble("totalCommissionUsd", 0.0),
            totalPurchasedReferrals = wt.optInt("totalPurchasedReferrals", 0),
        ),
        campaignCounts = AdminCampaignCounts(
            active = cc.optInt("active", 0),
            paused = cc.optInt("paused", 0),
            completed = cc.optInt("completed", 0),
            cancelled = cc.optInt("cancelled", 0),
            total = cc.optInt("total", 0),
        ),
        submissionCounts = AdminSubmissionCounts(
            approved = sc.optInt("approved", 0),
            autoApproved = sc.optInt("autoApproved", 0),
            pending = sc.optInt("pending", 0),
            recheckPending = sc.optInt("recheckPending", 0),
            rejectedOpen = sc.optInt("rejectedOpen", 0),
            appealed = sc.optInt("appealed", 0),
            finalRejected = sc.optInt("finalRejected", 0),
            chargebackApproved = sc.optInt("chargebackApproved", 0),
            total = sc.optInt("total", 0),
        ),
        disputeCounts = AdminDisputeCounts(
            openAppeals = dc.optInt("openAppeals", 0),
            openChargebacks = dc.optInt("openChargebacks", 0),
            openRechecks = dc.optInt("openRechecks", 0),
            resolved = dc.optInt("resolved", 0),
            totalOpen = dc.optInt("totalOpen", 0),
        ),
        depositCounts = AdminDepositCounts(
            paidCount = depc.optInt("paidCount", 0),
            paidUsd = depc.optDouble("paidUsd", 0.0),
            epsUsd = depc.optDouble("epsUsd", 0.0),
            binanceUsd = depc.optDouble("binanceUsd", 0.0),
            cryptApiUsd = depc.optDouble("cryptApiUsd", 0.0),
            cryptApiBep20Usd = depc.optDouble("cryptApiBep20Usd", 0.0),
            cryptApiPolygonUsd = depc.optDouble("cryptApiPolygonUsd", 0.0),
            cryptApiErc20Usd = depc.optDouble("cryptApiErc20Usd", 0.0),
            cryptApiLtcUsd = depc.optDouble("cryptApiLtcUsd", 0.0),
            pendingCount = depc.optInt("pendingCount", 0),
        ),
        reportCounts = AdminReportCounts(
            open = rc.optInt("open", 0),
            resolved = rc.optInt("resolved", 0),
        ),
        dailySeries = dailyList,
        disputes = disputeList,
        pendingSubmissions = pendingList,
        campaigns = campList,
        deposits = depList,
        reports = repList,
    )
}

fun parseAdminCampaignSubmissions(json: JSONObject): List<AdminCampaignSubmissionItem> {
    val out = mutableListOf<AdminCampaignSubmissionItem>()
    val arr = json.optJSONArray("submissions") ?: return out
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val urls = mutableListOf<String>()
        val uArr = o.optJSONArray("proofImageUrls")
        if (uArr != null) {
            for (j in 0 until uArr.length()) {
                val s = uArr.optString(j).trim()
                if (s.startsWith("http")) urls += s
            }
        }
        out += AdminCampaignSubmissionItem(
            id = o.optString("id"),
            campaignId = o.optString("campaignId"),
            campaignName = o.optString("campaignName", "Task"),
            workerId = o.optString("workerId"),
            workerName = o.optString("workerName", "Worker"),
            workerEmail = o.optString("workerEmail"),
            status = o.optString("status", "PENDING").uppercase(),
            proofText = o.optString("proofText"),
            proofImageUrls = urls,
            videoProofUrl = o.optString("videoProofUrl"),
            textProofLabel = o.optString("textProofLabel"),
            imageProofLabel = o.optString("imageProofLabel"),
            recheckUsed = o.optBoolean("recheckUsed", false),
            allowRecheckOnReject = o.optBoolean("allowRecheckOnReject", false),
            finalizedByAdmin = o.optBoolean("finalizedByAdmin", false),
            rejectReason = o.optString("rejectReason"),
            rejectNote = o.optString("rejectNote"),
            adminNote = o.optString("adminNote"),
            chargebackRequested = o.optBoolean("chargebackRequested", false),
            chargebackStatus = o.optString("chargebackStatus"),
            chargebackReason = o.optString("chargebackReason"),
            openDisputeId = o.optString("openDisputeId"),
            openDisputeType = o.optString("openDisputeType").uppercase(),
            openDisputeReason = o.optString("openDisputeReason"),
            rewardUsd = o.optDouble("rewardUsd", 0.0),
            workerLeaves = o.optDouble("workerLeaves", 0.0),
            submittedAtMs = o.optLong("submittedAtMs", 0L),
            decidedAtMs = o.optLong("decidedAtMs", 0L),
            reviewDeadlineMs = o.optLong("reviewDeadlineMs", 0L),
            disputeDeadlineMs = o.optLong("disputeDeadlineMs", 0L),
            chargebackDeadlineMs = o.optLong("chargebackDeadlineMs", 0L),
            submittedAt = o.optString("submittedAt"),
        )
    }
    return out
}
