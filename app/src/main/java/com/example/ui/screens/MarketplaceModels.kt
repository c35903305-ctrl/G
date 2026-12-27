package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.remote.BackendApiClient
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong

val MARKETPLACE_TAGS = listOf(
    "SIGNUP", "APP INSTALL", "KYC", "EMAIL VERIFY", "PHONE VERIFY",
    "BONUS CLAIM", "DEPOSIT", "PURCHASE", "SUBSCRIPTION", "TASK COMPLETE",
    "SOCIAL", "OTHER",
)

val MARKETPLACE_REJECT_REASONS = listOf(
    "Proof invalid or unreadable",
    "Referral not tracked in my account",
    "Duplicate or edited screenshot",
    "Instructions not completed",
    "Wrong country or device",
    "Other",
)

data class MarketplaceGateways(
    val epsConfigured: Boolean = false,
    val binanceConfigured: Boolean = false,
    val imgbbConfigured: Boolean = false,
    val minDepositUsd: Double = 0.10,
    val minBudgetUsd: Double = 0.10,
    val minRewardUsd: Double = 0.01,
    val commissionPercent: Int = 10,
    val coinsPerUsd: Long = 1000L,
    val usdToBdtRate: Double = 120.0,
)

data class MarketplaceWallet(
    val availableUsd: Double = 0.0,
    val reservedUsd: Double = 0.0,
    val frozenUsd: Double = 0.0,
    val spentUsd: Double = 0.0,
    val totalDepositedUsd: Double = 0.0,
    val totalPurchasedReferrals: Int = 0,
)

data class MarketplaceWorkerStats(
    val completed: Int = 0,
    val pending: Int = 0,
    val pendingLeaves: Long = 0L,
    val approved: Int = 0,
    val rejected: Int = 0,
    val rejectedOpen: Int = 0,
    val recheckCount: Int = 0,
    val appealCount: Int = 0,
)

data class MarketplaceAdvStats(
    val activeCampaigns: Int = 0,
    val completedCampaigns: Int = 0,
    val totalPurchased: Int = 0,
    val approved: Int = 0,
    val pending: Int = 0,
    val rejected: Int = 0,
)

data class MarketplaceCampaign(
    val id: String,
    val advertiserId: String,
    val name: String,
    val description: String,
    val instructions: String,
    val logoUrl: String,
    val videoUrl: String,
    val mediaUrls: List<String>,
    val tags: List<String>,
    val rewardUsd: Double,
    val commissionUsd: Double,
    val workerNetUsd: Double,
    val totalSlots: Int,
    val usedSlots: Int,
    val activeReservations: Int,
    val completedCount: Int,
    val approvedCount: Int,
    val finalRejectedCount: Int,
    val avgApprovalSec: Long,
    val budgetUsd: Double,
    val dailyLimit: Int,
    val allowedCountries: String,
    val allowedDevices: String,
    val allowRepeat: Boolean,
    val allowRecheck: Boolean,
    val proofType: String,
    val durationDays: Int,
    val expiresAtMs: Long,
    val status: String,
    val createdAt: String,
) {
    val availableSlots: Int
        get() = (totalSlots - usedSlots - activeReservations).coerceAtLeast(0)

    val approvalPercent: Int?
        get() {
            val decided = approvedCount + finalRejectedCount
            if (decided <= 0) return null
            return ((approvedCount.toDouble() / decided.toDouble()) * 100.0).roundToLong().toInt()
        }

    fun netLeaves(coinsPerUsd: Long): Long =
        max(1L, (workerNetUsd * coinsPerUsd.coerceAtLeast(10L)).roundToLong())
}

data class MarketplaceSubmission(
    val id: String,
    val campaignId: String,
    val campaignName: String,
    val campaignLogoUrl: String,
    val advertiserId: String,
    val workerId: String,
    val workerName: String,
    val workerEmail: String,
    val status: String,
    val proofType: String,
    val allowRecheck: Boolean,
    val proofText: String,
    val proofImageUrls: List<String>,
    val rewardUsd: Double,
    val workerNetUsd: Double,
    val workerLeaves: Long,
    val rejectReason: String,
    val rejectNote: String,
    val recheckUsed: Boolean,
    val reservedUntilMs: Long,
    val reviewDeadlineMs: Long,
    val disputeDeadlineMs: Long,
    val submittedAtMs: Long,
    val createdAt: String,
) {
    fun estimatedLeaves(coinsPerUsd: Long): Long =
        if (workerLeaves > 0L) workerLeaves else max(1L, (workerNetUsd * coinsPerUsd.coerceAtLeast(10L)).roundToLong())
}

data class MarketplaceLedgerItem(
    val id: String,
    val type: String,
    val amountUsd: Double,
    val note: String,
    val balanceAfterUsd: Double,
    val createdAt: String,
)

data class MarketplaceDeposit(
    val id: String,
    val provider: String,
    val amountUsd: Double,
    val amountBdt: Double,
    val status: String,
    val gatewayTxId: String,
    val checkoutUrl: String,
    val createdAt: String,
)

data class MarketplaceOverview(
    val gateways: MarketplaceGateways = MarketplaceGateways(),
    val wallet: MarketplaceWallet = MarketplaceWallet(),
    val workerStats: MarketplaceWorkerStats = MarketplaceWorkerStats(),
    val advStats: MarketplaceAdvStats = MarketplaceAdvStats(),
    val activeCampaigns: List<MarketplaceCampaign> = emptyList(),
    val myCampaigns: List<MarketplaceCampaign> = emptyList(),
    val mySubmissions: List<MarketplaceSubmission> = emptyList(),
    val advSubmissions: List<MarketplaceSubmission> = emptyList(),
    val ledger: List<MarketplaceLedgerItem> = emptyList(),
    val deposits: List<MarketplaceDeposit> = emptyList(),
)

private fun JSONArray?.toStringList(): List<String> {
    if (this == null) return emptyList()
    val out = ArrayList<String>(length())
    for (i in 0 until length()) {
        val v = optString(i).trim()
        if (v.isNotBlank()) out.add(v)
    }
    return out
}

fun parseMarketplaceOverview(json: JSONObject): MarketplaceOverview {
    val g = json.optJSONObject("gateways") ?: JSONObject()
    val w = json.optJSONObject("wallet") ?: JSONObject()
    val ws = json.optJSONObject("workerStats") ?: JSONObject()
    val ads = json.optJSONObject("advStats") ?: JSONObject()

    fun parseCampaign(c: JSONObject) = MarketplaceCampaign(
        id = c.optString("id"),
        advertiserId = c.optString("advertiserId"),
        name = c.optString("name"),
        description = c.optString("description"),
        instructions = c.optString("instructions"),
        logoUrl = c.optString("logoUrl"),
        videoUrl = c.optString("videoUrl"),
        mediaUrls = c.optJSONArray("mediaUrls").toStringList(),
        tags = c.optJSONArray("tags").toStringList(),
        rewardUsd = c.optDouble("rewardUsd", 0.0),
        commissionUsd = c.optDouble("commissionUsd", 0.0),
        workerNetUsd = c.optDouble("workerNetUsd", 0.0),
        totalSlots = c.optInt("totalSlots", 0),
        usedSlots = c.optInt("usedSlots", 0),
        activeReservations = c.optInt("activeReservations", 0),
        completedCount = c.optInt("completedCount", 0),
        approvedCount = c.optInt("approvedCount", 0),
        finalRejectedCount = c.optInt("finalRejectedCount", 0),
        avgApprovalSec = c.optLong("avgApprovalSec", 0L),
        budgetUsd = c.optDouble("budgetUsd", 0.0),
        dailyLimit = c.optInt("dailyLimit", 0),
        allowedCountries = c.optString("allowedCountries", "ALL").ifBlank { "ALL" },
        allowedDevices = c.optString("allowedDevices", "ALL").ifBlank { "ALL" },
        allowRepeat = c.optBoolean("allowRepeat", false),
        allowRecheck = c.optBoolean("allowRecheck", true),
        proofType = c.optString("proofType", "SINGLE_IMAGE"),
        durationDays = c.optInt("durationDays", 0),
        expiresAtMs = c.optLong("expiresAtMs", 0L),
        status = c.optString("status", "ACTIVE"),
        createdAt = c.optString("createdAt"),
    )

    fun parseSubmission(s: JSONObject) = MarketplaceSubmission(
        id = s.optString("id"),
        campaignId = s.optString("campaignId"),
        campaignName = s.optString("campaignName"),
        campaignLogoUrl = s.optString("campaignLogoUrl"),
        advertiserId = s.optString("advertiserId"),
        workerId = s.optString("workerId"),
        workerName = s.optString("workerName").ifBlank { "Worker" },
        workerEmail = s.optString("workerEmail"),
        status = s.optString("status"),
        proofType = s.optString("proofType", "SINGLE_IMAGE"),
        allowRecheck = s.optBoolean("allowRecheck", true),
        proofText = s.optString("proofText"),
        proofImageUrls = s.optJSONArray("proofImageUrls").toStringList(),
        rewardUsd = s.optDouble("rewardUsd", 0.0),
        workerNetUsd = s.optDouble("workerNetUsd", 0.0),
        workerLeaves = s.optLong("workerLeaves", 0L),
        rejectReason = s.optString("rejectReason"),
        rejectNote = s.optString("rejectNote"),
        recheckUsed = s.optBoolean("recheckUsed", false),
        reservedUntilMs = s.optLong("reservedUntilMs", 0L),
        reviewDeadlineMs = s.optLong("reviewDeadlineMs", 0L),
        disputeDeadlineMs = s.optLong("disputeDeadlineMs", 0L),
        submittedAtMs = s.optLong("submittedAtMs", 0L),
        createdAt = s.optString("createdAt"),
    )

    fun <T> JSONArray?.mapObjects(fn: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        val list = ArrayList<T>(length())
        for (i in 0 until length()) {
            optJSONObject(i)?.let { list.add(fn(it)) }
        }
        return list
    }

    return MarketplaceOverview(
        gateways = MarketplaceGateways(
            epsConfigured = g.optBoolean("epsConfigured", false),
            binanceConfigured = g.optBoolean("binanceConfigured", false),
            imgbbConfigured = g.optBoolean("imgbbConfigured", false),
            minDepositUsd = g.optDouble("minDepositUsd", 0.10),
            minBudgetUsd = g.optDouble("minBudgetUsd", 0.10),
            minRewardUsd = g.optDouble("minRewardUsd", 0.01),
            commissionPercent = g.optInt("commissionPercent", 10),
            coinsPerUsd = g.optLong("coinsPerUsd", 1000L),
            usdToBdtRate = g.optDouble("usdToBdtRate", 120.0),
        ),
        wallet = MarketplaceWallet(
            availableUsd = w.optDouble("availableUsd", 0.0),
            reservedUsd = w.optDouble("reservedUsd", 0.0),
            frozenUsd = w.optDouble("frozenUsd", 0.0),
            spentUsd = w.optDouble("spentUsd", 0.0),
            totalDepositedUsd = w.optDouble("totalDepositedUsd", 0.0),
            totalPurchasedReferrals = w.optInt("totalPurchasedReferrals", 0),
        ),
        workerStats = MarketplaceWorkerStats(
            completed = ws.optInt("completed", 0),
            pending = ws.optInt("pending", 0),
            pendingLeaves = ws.optLong("pendingLeaves", 0L),
            approved = ws.optInt("approved", 0),
            rejected = ws.optInt("rejected", 0),
            rejectedOpen = ws.optInt("rejectedOpen", 0),
            recheckCount = ws.optInt("recheckCount", 0),
            appealCount = ws.optInt("appealCount", 0),
        ),
        advStats = MarketplaceAdvStats(
            activeCampaigns = ads.optInt("activeCampaigns", 0),
            completedCampaigns = ads.optInt("completedCampaigns", 0),
            totalPurchased = ads.optInt("totalPurchased", 0),
            approved = ads.optInt("approved", 0),
            pending = ads.optInt("pending", 0),
            rejected = ads.optInt("rejected", 0),
        ),
        activeCampaigns = json.optJSONArray("activeCampaigns").mapObjects(::parseCampaign),
        myCampaigns = json.optJSONArray("myCampaigns").mapObjects(::parseCampaign),
        mySubmissions = json.optJSONArray("mySubmissions").mapObjects(::parseSubmission),
        advSubmissions = json.optJSONArray("advSubmissions").mapObjects(::parseSubmission),
        ledger = json.optJSONArray("ledger").mapObjects { l ->
            MarketplaceLedgerItem(
                id = l.optString("id"),
                type = l.optString("type"),
                amountUsd = l.optDouble("amountUsd", 0.0),
                note = l.optString("note"),
                balanceAfterUsd = l.optDouble("balanceAfterUsd", 0.0),
                createdAt = l.optString("createdAt"),
            )
        },
        deposits = json.optJSONArray("deposits").mapObjects { d ->
            MarketplaceDeposit(
                id = d.optString("id"),
                provider = d.optString("provider"),
                amountUsd = d.optDouble("amountUsd", 0.0),
                amountBdt = d.optDouble("amountBdt", 0.0),
                status = d.optString("status"),
                gatewayTxId = d.optString("gatewayTxId"),
                checkoutUrl = d.optString("checkoutUrl"),
                createdAt = d.optString("createdAt"),
            )
        },
    )
}

suspend fun fetchMarketplaceOverview(): Result<MarketplaceOverview> {
    return BackendApiClient.post("/api/marketplace/overview", JSONObject()).map { parseMarketplaceOverview(it) }
}

fun formatUsd(amount: Double, decimals: Int = 2): String {
    val fmt = if (amount > 0 && amount < 0.01) "%.4f" else "%.${decimals}f"
    return "$" + String.format(Locale.US, fmt, amount)
}

fun formatApprovalTime(sec: Long): String {
    if (sec <= 0L) return "—"
    return when {
        sec < 60L -> "${sec}s"
        sec < 3600L -> "${sec / 60L}m"
        else -> "${sec / 3600L}h"
    }
}

fun formatRemainingMs(deadlineMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val rem = (deadlineMs - nowMs).coerceAtLeast(0L)
    if (rem <= 0L) return "0m"
    val totalMin = rem / 60_000L
    val h = totalMin / 60L
    val m = totalMin % 60L
    return if (h > 0L) "${h}h ${m}m" else "${m}m"
}

fun marketplaceStatusColor(status: String): Color = when (status.uppercase()) {
    "ACTIVE", "APPROVED", "AUTO_APPROVED", "VERIFIED", "COMPLETED" -> ElectricEmerald
    "PENDING", "RESERVED", "RECHECK_PENDING", "PAUSED" -> AmberGold
    "REJECTED_OPEN", "APPEALED" -> CyberCyan
    "FINAL_REJECTED", "CANCELLED", "EXPIRED" -> RoseError
    else -> CyberCyan
}

fun marketplaceStatusLabel(status: String, isBn: Boolean): String = when (status.uppercase()) {
    "RESERVED" -> if (isBn) "সংরক্ষিত (৩ ঘন্টা)" else "Reserved"
    "PENDING" -> if (isBn) "যাচাইয়ের অপেক্ষায়" else "Pending"
    "RECHECK_PENDING" -> if (isBn) "রিচেক পেন্ডিং" else "Recheck"
    "APPROVED" -> if (isBn) "অনুমোদিত" else "Approved"
    "AUTO_APPROVED" -> if (isBn) "অটো অনুমোদিত" else "Auto Approved"
    "REJECTED_OPEN" -> if (isBn) "বাতিল (২৪ ঘন্টা)" else "Rejected (24h)"
    "FINAL_REJECTED" -> if (isBn) "চূড়ান্ত বাতিল" else "Final Rejected"
    "APPEALED" -> if (isBn) "অ্যাডমিন আপিল" else "Appealed"
    "ACTIVE" -> if (isBn) "চালু" else "Active"
    "PAUSED" -> if (isBn) "বিরতি" else "Paused"
    "COMPLETED" -> if (isBn) "সম্পন্ন" else "Completed"
    "CANCELLED" -> if (isBn) "বাতিল" else "Cancelled"
    "EXPIRED" -> if (isBn) "মেয়াদোত্তীর্ণ" else "Expired"
    "VERIFIED" -> if (isBn) "যাচাইকৃত" else "Verified"
    else -> status
}

fun marketplaceDeviceFingerprint(context: Context): String {
    val raw = runCatching {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
    }.getOrNull().orEmpty()
    if (raw.isBlank()) return ""
    val digest = MessageDigest.getInstance("SHA-256").digest("leaf_mp_$raw".toByteArray())
    return digest.joinToString("") { "%02x".format(it) }.take(32)
}

fun openExternalUrl(context: Context, rawUrl: String) {
    val clean = rawUrl.trim()
    if (!clean.startsWith("https://") && !clean.startsWith("http://")) return
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(clean)))
    }
}

/**
 * Compresses an Android Photo Picker URI to a compact JPEG Base64 string and uploads
 * it through the Cloudflare Worker proxy to ImgBB (no storage permissions required).
 */
suspend fun uploadPickedImageToWorker(
    context: Context,
    uri: Uri,
    purpose: String = "proof",
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Could not read selected image.")
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            ?: error("Unsupported image format.")
        val maxSide = 1280
        val scale = minOf(1f, maxSide.toFloat() / max(decoded.width, decoded.height).toFloat())
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                max(1, (decoded.width * scale).toInt()),
                max(1, (decoded.height * scale).toInt()),
                true,
            )
        } else {
            decoded
        }
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 78, baos)
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        val resp = BackendApiClient.post(
            "/api/marketplace/upload-image",
            JSONObject()
                .put("base64Image", b64)
                .put("purpose", purpose),
        ).getOrThrow()
        if (!resp.optBoolean("ok", false)) {
            error(resp.optString("error").ifBlank { "Image upload unavailable." })
        }
        val outUrl = resp.optString("url").trim()
        if (outUrl.isBlank()) error("No image URL returned.")
        outUrl
    }
}

@Composable
fun MarketplaceLogo(
    logoUrl: String,
    contentDescription: String,
    size: Dp = 44.dp,
    tint: Color = ElectricEmerald,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Campaign,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(size * 0.5f),
        )
        if (logoUrl.startsWith("https://") || logoUrl.startsWith("http://")) {
            AsyncImage(
                model = logoUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(RoundedCornerShape(12.dp)),
            )
        }
    }
}

@Composable
fun MarketplaceKpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.11f),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
