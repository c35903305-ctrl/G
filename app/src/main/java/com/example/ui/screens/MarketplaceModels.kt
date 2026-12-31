package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import android.util.Base64
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.remote.BackendApiClient
import com.example.ui.components.isAppDarkTheme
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
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.roundToLong

// Shared Reference UI Palette Tokens (emerald-forward matching reference mockup)
val MpDeepEmerald = Color(0xFF0D5C43)
val MpTealEmerald = Color(0xFF147463)
val MpMintPillBg = Color(0xFFDCFCE7)
val MpMintPillText = Color(0xFF0D5C43)

fun mpAccentText(dark: Boolean): Color = if (dark) Color(0xFF8CE0B2) else MpDeepEmerald

data class CountryOption(val code: String, val name: String)

val MARKETPLACE_COUNTRIES = listOf(
    CountryOption("BD", "Bangladesh"),
    CountryOption("IN", "India"),
    CountryOption("PK", "Pakistan"),
    CountryOption("NP", "Nepal"),
    CountryOption("LK", "Sri Lanka"),
    CountryOption("US", "United States"),
    CountryOption("GB", "United Kingdom"),
    CountryOption("CA", "Canada"),
    CountryOption("AU", "Australia"),
    CountryOption("SG", "Singapore"),
    CountryOption("MY", "Malaysia"),
    CountryOption("ID", "Indonesia"),
    CountryOption("PH", "Philippines"),
    CountryOption("VN", "Vietnam"),
    CountryOption("TH", "Thailand"),
    CountryOption("AE", "UAE"),
    CountryOption("SA", "Saudi Arabia"),
    CountryOption("QA", "Qatar"),
    CountryOption("KW", "Kuwait"),
    CountryOption("EG", "Egypt"),
    CountryOption("NG", "Nigeria"),
    CountryOption("KE", "Kenya"),
    CountryOption("ZA", "South Africa"),
    CountryOption("BR", "Brazil"),
    CountryOption("MX", "Mexico"),
    CountryOption("DE", "Germany"),
    CountryOption("FR", "France"),
    CountryOption("IT", "Italy"),
    CountryOption("ES", "Spain"),
    CountryOption("TR", "Turkey"),
    CountryOption("RU", "Russia"),
    CountryOption("JP", "Japan"),
    CountryOption("KR", "South Korea"),
)

val MARKETPLACE_DEVICE_OPTIONS = listOf(
    "ANDROID" to "Android",
    "IOS" to "iOS",
    "DESKTOP" to "Desktop",
)

val MARKETPLACE_TAGS = listOf(
    "REFERRAL", "FOLLOW", "LIKE", "VIEW", "SUBSCRIBE", "COMMENT", "SHARE",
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

val MARKETPLACE_PROOF_OPTIONS = listOf(
    "TEXT" to ("Text" to "টেক্সট"),
    "SINGLE_IMAGE" to ("1 Screenshot" to "১টি স্ক্রিনশট"),
    "MULTI_IMAGE" to ("Multi Screenshots" to "একাধিক স্ক্রিনশট"),
    "VIDEO_LINK" to ("Video Link Proof" to "ভিডিও লিংক প্রুফ"),
)

data class MarketplaceGateways(
    val epsConfigured: Boolean = false,
    val binanceConfigured: Boolean = false,
    val epsEnabled: Boolean = false,
    val binanceEnabled: Boolean = true,
    val cryptApiBep20Configured: Boolean = false,
    val cryptApiPolygonConfigured: Boolean = false,
    val cryptApiErc20Configured: Boolean = false,
    val cryptApiLtcConfigured: Boolean = false,
    val cryptApiBep20Enabled: Boolean = true,
    val cryptApiPolygonEnabled: Boolean = true,
    val cryptApiErc20Enabled: Boolean = true,
    val cryptApiLtcEnabled: Boolean = true,
    val cryptApiEnabled: Boolean = true,
    val cryptApiConfigured: Boolean = false,
    val depositMinBep20Usd: Double = 1.0,
    val depositMinPolygonUsd: Double = 0.5,
    val depositMinErc20Usd: Double = 2.0,
    val depositMinLtcUsd: Double = 0.25,
    val depositMinBinanceUsd: Double = 0.10,
    val depositLogoBep20Url: String = "",
    val depositLogoPolygonUrl: String = "",
    val depositLogoErc20Url: String = "",
    val depositLogoLtcUrl: String = "",
    val depositLogoBinanceUrl: String = "",
    val depositPriorityBep20: Boolean = false,
    val depositPriorityPolygon: Boolean = false,
    val depositPriorityErc20: Boolean = false,
    val depositPriorityLtc: Boolean = false,
    val depositPriorityBinance: Boolean = true,
    val depositBkashEnabled: Boolean = true,
    val depositNagadEnabled: Boolean = true,
    val depositBkashNumber: String = "",
    val depositNagadNumber: String = "",
    val depositMinBkashBdt: Double = 20.0,
    val depositMinNagadBdt: Double = 20.0,
    val depositLogoBkashUrl: String = "",
    val depositLogoNagadUrl: String = "",
    val depositPriorityBkash: Boolean = false,
    val depositPriorityNagad: Boolean = false,
    val binanceMode: String = "PERSONAL_ID",
    val binancePayId: String = "886757149",
    val imgbbConfigured: Boolean = false,
    val minDepositUsd: Double = 0.10,
    val minBudgetUsd: Double = 0.10,
    val minRewardUsd: Double = 0.01,
    val commissionPercent: Int = 10,
    val coinsPerUsd: Long = 1000L,
    val usdToBdtRate: Double = 120.0,
    val usdToBdtSource: String = "",
    val binanceEtaLabel: String = "Instant",
    val mfsEtaLabel: String = "~1–3 min",
)

data class CryptApiNetworkInfo(
    val network: String,
    val ticker: String,
    val provider: String,
    val symbol: String = "USDT",
    val label: String,
    val chainName: String,
    val isStablecoin: Boolean = true,
    val decimals: Int = 4,
    val enabled: Boolean,
    val configured: Boolean,
    val logoUrl: String = "",
    val priority: Boolean = false,
    val priceUsd: Double = 1.0,
    val cryptApiMinCoin: Double = 0.0,
    val minimumCoin: Double,
    val minimumUsd: Double = 0.10,
    val estimatedFeeUsd: Double,
    val serviceFeePercent: Double,
    val live: Boolean = false,
    val etaLabel: String = "",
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
    val pendingLeaves: Double = 0.0,
    val approved: Int = 0,
    val rejected: Int = 0,
    val rejectedOpen: Int = 0,
    val recheckCount: Int = 0,
    val appealCount: Int = 0,
    val earnedLeaves: Double = 0.0,
)

data class MarketplaceAdvStats(
    val activeCampaigns: Int = 0,
    val completedCampaigns: Int = 0,
    val totalPurchased: Int = 0,
    val approved: Int = 0,
    val pending: Int = 0,
    val rejected: Int = 0,
) {
    val approvalRatePercent: Int?
        get() {
            val decided = approved + rejected
            if (decided <= 0) return null
            return ((approved.toDouble() / decided.toDouble()) * 100.0).roundToLong().toInt()
        }
}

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
    val countryMode: String,
    val countries: List<String>,
    val allowedCountries: String,
    val devices: List<String>,
    val allowedDevices: String,
    val allowRepeat: Boolean,
    val allowRecheck: Boolean,
    val maxPerUser: Int = 1,
    val minSubmitMinutes: Int = 0,
    val pendingReviewCount: Int = 0,
    val myAttemptCount: Int = 0,
    val proofType: String,
    val proofTypes: List<String> = emptyList(),
    val textProofLabel: String = "",
    val imageProofLabel: String = "",
    val taskUrl: String = "",
    val durationDays: Int,
    val expiresAtMs: Long,
    val status: String,
    val createdAt: String,
) {
    val availableSlots: Int
        get() = (totalSlots - usedSlots - activeReservations).coerceAtLeast(0)

    val usedRatio: Float
        get() = if (totalSlots <= 0) 0f else ((totalSlots - availableSlots).toFloat() / totalSlots.toFloat()).coerceIn(0f, 1f)

    val approvalPercent: Int?
        get() {
            val decided = approvedCount + finalRejectedCount
            if (decided <= 0) return null
            return ((approvedCount.toDouble() / decided.toDouble()) * 100.0).roundToLong().toInt()
        }

    fun effectiveProofTypes(): List<String> =
        if (proofTypes.isNotEmpty()) proofTypes else listOf(proofType.ifBlank { "SINGLE_IMAGE" })

    fun displayProofTypes(isBn: Boolean): String = effectiveProofTypes().joinToString(" + ") { code ->
        when (code.uppercase()) {
            "TEXT" -> if (isBn) "টেক্সট" else "Text"
            "SINGLE_IMAGE" -> if (isBn) "১ ছবি" else "1 Photo"
            "MULTI_IMAGE" -> if (isBn) "একাধিক ছবি" else "Multi Photo"
            "VIDEO_LINK" -> if (isBn) "ভিডিও লিংক" else "Video Link"
            else -> code.replace("_", " ")
        }
    }

    fun netLeaves(coinsPerUsd: Long): Double =
        (workerNetUsd * coinsPerUsd.coerceAtLeast(10L)).coerceAtLeast(0.0)

    fun displayCountries(isBn: Boolean): String = when (countryMode.uppercase()) {
        "INCLUDE" -> if (countries.isEmpty()) (if (isBn) "সব দেশ" else "Global") else "${if (isBn) "শুধু" else "Only"}: ${countries.take(3).joinToString(",")}${if (countries.size > 3) "+${countries.size - 3}" else ""}"
        "EXCLUDE" -> if (countries.isEmpty()) (if (isBn) "সব দেশ" else "Global") else "${if (isBn) "বাদে" else "Except"}: ${countries.take(3).joinToString(",")}${if (countries.size > 3) "+${countries.size - 3}" else ""}"
        else -> if (allowedCountries.equals("ALL", true) || allowedCountries.isBlank()) (if (isBn) "সব দেশ" else "Global") else allowedCountries
    }

    fun displayDevices(isBn: Boolean): String {
        val list = devices.filter { it.isNotBlank() && !it.equals("ALL", true) }
        if (list.isEmpty()) return if (isBn) "সব ডিভাইস" else "All Devices"
        return list.joinToString(", ") { d ->
            when (d.uppercase()) {
                "ANDROID" -> "Android"
                "IOS" -> "iOS"
                "DESKTOP" -> "Desktop"
                else -> d
            }
        }
    }
}

data class MarketplaceSubmission(
    val id: String,
    val campaignId: String,
    val campaignName: String,
    val campaignLogoUrl: String,
    val campaignStatus: String = "ACTIVE",
    val advertiserId: String,
    val workerId: String,
    val workerName: String,
    val workerEmail: String,
    val status: String,
    val proofType: String,
    val proofTypes: List<String> = emptyList(),
    val textProofLabel: String = "",
    val imageProofLabel: String = "",
    val taskUrl: String = "",
    val description: String = "",
    val instructions: String = "",
    val videoUrl: String = "",
    val mediaUrls: List<String> = emptyList(),
    val allowRecheck: Boolean,
    val allowRecheckOnReject: Boolean = false,
    val finalizedByAdmin: Boolean = false,
    val proofText: String,
    val proofImageUrls: List<String>,
    val videoProofUrl: String = "",
    val rewardUsd: Double,
    val workerNetUsd: Double,
    val workerLeaves: Double,
    val rejectReason: String,
    val rejectNote: String,
    val recheckUsed: Boolean,
    val minSubmitMinutes: Int = 0,
    val startedAtMs: Long = 0L,
    val submitUnlockAtMs: Long = 0L,
    val reservedUntilMs: Long,
    val reviewDeadlineMs: Long,
    val disputeDeadlineMs: Long,
    val chargebackDeadlineMs: Long = 0L,
    val chargebackRequested: Boolean = false,
    val chargebackStatus: String = "",
    val chargebackReason: String = "",
    val submittedAtMs: Long,
    val decidedAtMs: Long = 0L,
    val createdAt: String,
) {
    val isCampaignActive: Boolean
        get() = campaignStatus.equals("ACTIVE", ignoreCase = true)

    fun effectiveProofTypes(): List<String> =
        if (proofTypes.isNotEmpty()) proofTypes else listOf(proofType.ifBlank { "SINGLE_IMAGE" })

    val canRequestRecheck: Boolean
        get() = status == "REJECTED_OPEN" && allowRecheckOnReject && !recheckUsed

    val canRequestAppeal: Boolean
        get() = status == "REJECTED_OPEN" && !canRequestRecheck

    fun effectiveChargebackDeadlineMs(): Long {
        if (finalizedByAdmin) return 0L
        return if (chargebackDeadlineMs > 0L) chargebackDeadlineMs
        else if (decidedAtMs > 0L) decidedAtMs + 86_400_000L
        else 0L
    }

    fun estimatedLeaves(coinsPerUsd: Long): Double =
        if (workerLeaves > 0.0) workerLeaves else (workerNetUsd * coinsPerUsd.coerceAtLeast(10L)).coerceAtLeast(0.0)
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
    val currency: String,
    val amountUsd: Double,
    val amountBdt: Double,
    val status: String,
    val gatewayTxId: String,
    val checkoutUrl: String,
    val createdAt: String,
    val network: String = "",
    val addressIn: String = "",
    val qrCodeBase64: String = "",
    val requestedUsd: Double = 0.0,
    val expectedCoin: Double = 0.0,
    val expectedCoinStr: String = "",
    val priceUsdAtCreate: Double = 1.0,
    val minimumUsd: Double = 0.10,
    val minimumCoin: Double = 0.0,
    val estimatedFeeUsd: Double = 0.0,
    val serviceFeePercent: Double = 1.0,
    val receivedCoin: Double = 0.0,
    val feeCoin: Double = 0.0,
    val forwardedCoin: Double = 0.0,
    val confirmations: Int = 0,
    val txidIn: String = "",
    val txidOut: String = "",
    val expiresAtMs: Long = 0L,
) {
    val isCryptApi: Boolean
        get() = provider.uppercase().startsWith("CRYPTAPI_")

    fun effectiveExpiresAtMs(): Long {
        if (expiresAtMs > 0L) return expiresAtMs
        if (!isCryptApi || createdAt.isBlank()) return 0L
        val createdMs = runCatching {
            val clean = createdAt.replace(Regex("\\.\\d+Z$"), "Z")
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            sdf.parse(clean)?.time ?: 0L
        }.getOrDefault(0L)
        return if (createdMs > 0L) createdMs + 30L * 60L * 1000L else 0L
    }

    fun isSessionExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (status == "EXPIRED") return true
        if (!isCryptApi || status != "PENDING") return false
        val exp = effectiveExpiresAtMs()
        return exp > 0L && nowMs >= exp
    }

    fun effectiveStatus(nowMs: Long = System.currentTimeMillis()): String =
        if (isSessionExpired(nowMs)) "EXPIRED" else status

    fun displayProvider(): String {
        val p = provider.uppercase()
        val n = network.uppercase()
        return when {
            p == "BKASH" || p == "MFS_BKASH" -> "bKash"
            p == "NAGAD" || p == "MFS_NAGAD" -> "Nagad"
            p == "BINANCE" || p == "BINANCE_PAY" -> "Binance Pay"
            p == "EPS" -> "EPS Pay"
            p == "CRYPTAPI_BEP20" || (p.startsWith("CRYPTAPI") && n == "BEP20") -> "USDT BEP20"
            p == "CRYPTAPI_POLYGON" || (p.startsWith("CRYPTAPI") && n == "POLYGON") -> "USDT Polygon"
            p == "CRYPTAPI_ERC20" || (p.startsWith("CRYPTAPI") && n == "ERC20") -> "USDT ERC20"
            p == "CRYPTAPI_LTC" || (p.startsWith("CRYPTAPI") && n == "LTC") -> "Litecoin (LTC)"
            n.isNotBlank() -> n
            p.isNotBlank() -> p.replace("_", " ")
            else -> "Deposit"
        }
    }
}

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
        countryMode = c.optString("countryMode", "ALL").ifBlank { "ALL" },
        countries = c.optJSONArray("countries").toStringList(),
        allowedCountries = c.optString("allowedCountries", "ALL").ifBlank { "ALL" },
        devices = c.optJSONArray("devices").toStringList(),
        allowedDevices = c.optString("allowedDevices", "ALL").ifBlank { "ALL" },
        allowRepeat = c.optBoolean("allowRepeat", false),
        allowRecheck = c.optBoolean("allowRecheck", true),
        maxPerUser = c.optInt("maxPerUser", if (c.optBoolean("allowRepeat", false)) 99 else 1).coerceAtLeast(1),
        minSubmitMinutes = c.optInt("minSubmitMinutes", 0).coerceAtLeast(0),
        pendingReviewCount = c.optInt("pendingReviewCount", 0).coerceAtLeast(0),
        myAttemptCount = c.optInt("myAttemptCount", 0).coerceAtLeast(0),
        proofType = c.optString("proofType", "SINGLE_IMAGE"),
        proofTypes = c.optJSONArray("proofTypes").toStringList(),
        textProofLabel = c.optString("textProofLabel"),
        imageProofLabel = c.optString("imageProofLabel"),
        taskUrl = c.optString("taskUrl"),
        durationDays = c.optInt("durationDays", 0),
        expiresAtMs = c.optLong("expiresAtMs", 0L),
        status = c.optString("status", "ACTIVE"),
        createdAt = c.optString("createdAt"),
    )

    return MarketplaceOverview(
        gateways = MarketplaceGateways(
            epsConfigured = false,
            binanceConfigured = g.optBoolean("binanceConfigured", false),
            epsEnabled = false,
            binanceEnabled = g.optBoolean("binanceEnabled", true),
            cryptApiBep20Configured = g.optBoolean("cryptApiBep20Configured", false),
            cryptApiPolygonConfigured = g.optBoolean("cryptApiPolygonConfigured", false),
            cryptApiErc20Configured = g.optBoolean("cryptApiErc20Configured", false),
            cryptApiLtcConfigured = g.optBoolean("cryptApiLtcConfigured", false),
            cryptApiBep20Enabled = g.optBoolean("cryptApiBep20Enabled", true),
            cryptApiPolygonEnabled = g.optBoolean("cryptApiPolygonEnabled", true),
            cryptApiErc20Enabled = g.optBoolean("cryptApiErc20Enabled", true),
            cryptApiLtcEnabled = g.optBoolean("cryptApiLtcEnabled", true),
            cryptApiEnabled = g.optBoolean("cryptApiEnabled", true),
            cryptApiConfigured = g.optBoolean("cryptApiConfigured", false),
            depositMinBep20Usd = g.optDouble("depositMinBep20Usd", 1.0).coerceAtLeast(0.10),
            depositMinPolygonUsd = g.optDouble("depositMinPolygonUsd", 0.5).coerceAtLeast(0.10),
            depositMinErc20Usd = g.optDouble("depositMinErc20Usd", 2.0).coerceAtLeast(0.10),
            depositMinLtcUsd = g.optDouble("depositMinLtcUsd", 0.25).coerceAtLeast(0.10),
            depositMinBinanceUsd = g.optDouble("depositMinBinanceUsd", 0.10).coerceAtLeast(0.10),
            depositLogoBep20Url = g.optString("depositLogoBep20Url").trim(),
            depositLogoPolygonUrl = g.optString("depositLogoPolygonUrl").trim(),
            depositLogoErc20Url = g.optString("depositLogoErc20Url").trim(),
            depositLogoLtcUrl = g.optString("depositLogoLtcUrl").trim(),
            depositLogoBinanceUrl = g.optString("depositLogoBinanceUrl").trim(),
            depositPriorityBep20 = g.optBoolean("depositPriorityBep20", false),
            depositPriorityPolygon = g.optBoolean("depositPriorityPolygon", false),
            depositPriorityErc20 = g.optBoolean("depositPriorityErc20", false),
            depositPriorityLtc = g.optBoolean("depositPriorityLtc", false),
            depositPriorityBinance = g.optBoolean("depositPriorityBinance", true),
            depositBkashEnabled = g.optBoolean("depositBkashEnabled", true),
            depositNagadEnabled = g.optBoolean("depositNagadEnabled", true),
            depositBkashNumber = g.optString("depositBkashNumber").trim(),
            depositNagadNumber = g.optString("depositNagadNumber").trim(),
            depositMinBkashBdt = g.optDouble("depositMinBkashBdt", 20.0).coerceAtLeast(10.0),
            depositMinNagadBdt = g.optDouble("depositMinNagadBdt", 20.0).coerceAtLeast(10.0),
            depositLogoBkashUrl = g.optString("depositLogoBkashUrl").trim(),
            depositLogoNagadUrl = g.optString("depositLogoNagadUrl").trim(),
            depositPriorityBkash = g.optBoolean("depositPriorityBkash", false),
            depositPriorityNagad = g.optBoolean("depositPriorityNagad", false),
            binanceMode = g.optString("binanceMode", "PERSONAL_ID"),
            binancePayId = g.optString("binancePayId", "886757149").ifBlank { "886757149" },
            imgbbConfigured = g.optBoolean("imgbbConfigured", false),
            minDepositUsd = g.optDouble("minDepositUsd", 0.10).coerceAtLeast(0.10),
            minBudgetUsd = g.optDouble("minBudgetUsd", 0.10),
            minRewardUsd = g.optDouble("minRewardUsd", 0.01),
            commissionPercent = g.optInt("commissionPercent", 10),
            coinsPerUsd = g.optLong("coinsPerUsd", 1000L),
            usdToBdtRate = g.optDouble("usdToBdtRate", 120.0),
            usdToBdtSource = g.optString("usdToBdtSource").trim(),
            binanceEtaLabel = g.optString("binanceEtaLabel", "Instant").ifBlank { "Instant" },
            mfsEtaLabel = g.optString("mfsEtaLabel", "~1–3 min").ifBlank { "~1–3 min" },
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
            pendingLeaves = ws.optDouble("pendingLeaves", 0.0),
            approved = ws.optInt("approved", 0),
            rejected = ws.optInt("rejected", 0),
            rejectedOpen = ws.optInt("rejectedOpen", 0),
            recheckCount = ws.optInt("recheckCount", 0),
            appealCount = ws.optInt("appealCount", 0),
            earnedLeaves = ws.optDouble("earnedLeaves", 0.0),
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
        mySubmissions = json.optJSONArray("mySubmissions").mapObjects(::parseMarketplaceSubmission),
        advSubmissions = json.optJSONArray("advSubmissions").mapObjects(::parseMarketplaceSubmission),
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
        deposits = json.optJSONArray("deposits").mapObjects(::parseMarketplaceDeposit),
    )
}

fun parseMarketplaceDeposit(d: JSONObject): MarketplaceDeposit = MarketplaceDeposit(
    id = d.optString("id").ifBlank { d.optString("orderId") },
    provider = d.optString("provider"),
    currency = d.optString("currency", "USDT").ifBlank { "USDT" },
    amountUsd = d.optDouble("amountUsd", d.optDouble("usdAmount", 0.0)),
    amountBdt = d.optDouble("amountBdt", 0.0),
    status = d.optString("status", "PENDING").uppercase(),
    gatewayTxId = d.optString("gatewayTxId"),
    checkoutUrl = d.optString("checkoutUrl"),
    createdAt = d.optString("createdAt"),
    network = d.optString("network"),
    addressIn = d.optString("addressIn"),
    qrCodeBase64 = d.optString("qrCodeBase64"),
    requestedUsd = d.optDouble("requestedUsd", d.optDouble("amountUsd", 0.0)),
    expectedCoin = d.optDouble("expectedCoin", 0.0),
    expectedCoinStr = d.optString("expectedCoinStr"),
    priceUsdAtCreate = d.optDouble("priceUsdAtCreate", 1.0),
    minimumUsd = d.optDouble("minimumUsd", 0.10).coerceAtLeast(0.10),
    minimumCoin = d.optDouble("minimumCoin", 0.0),
    estimatedFeeUsd = d.optDouble("estimatedFeeUsd", 0.0),
    serviceFeePercent = d.optDouble("serviceFeePercent", 1.0),
    receivedCoin = d.optDouble("receivedCoin", 0.0),
    feeCoin = d.optDouble("feeCoin", 0.0),
    forwardedCoin = d.optDouble("forwardedCoin", 0.0),
    confirmations = d.optInt("confirmations", 0),
    txidIn = d.optString("txidIn"),
    txidOut = d.optString("txidOut"),
    expiresAtMs = d.optLong("expiresAtMs", 0L),
)

fun parseMarketplaceSubmission(s: JSONObject) = MarketplaceSubmission(
    id = s.optString("id"),
    campaignId = s.optString("campaignId"),
    campaignName = s.optString("campaignName"),
    campaignLogoUrl = s.optString("campaignLogoUrl"),
    campaignStatus = s.optString("campaignStatus", "ACTIVE").ifBlank { "ACTIVE" },
    advertiserId = s.optString("advertiserId"),
    workerId = s.optString("workerId"),
    workerName = s.optString("workerName").ifBlank { "Worker" },
    workerEmail = s.optString("workerEmail"),
    status = s.optString("status"),
    proofType = s.optString("proofType", "SINGLE_IMAGE"),
    proofTypes = s.optJSONArray("proofTypes").toStringList(),
    textProofLabel = s.optString("textProofLabel"),
    imageProofLabel = s.optString("imageProofLabel"),
    taskUrl = s.optString("taskUrl"),
    description = s.optString("description"),
    instructions = s.optString("instructions"),
    videoUrl = s.optString("videoUrl"),
    mediaUrls = s.optJSONArray("mediaUrls").toStringList(),
    allowRecheck = s.optBoolean("allowRecheck", false),
    allowRecheckOnReject = s.optBoolean("allowRecheckOnReject", false),
    finalizedByAdmin = s.optBoolean("finalizedByAdmin", false),
    proofText = s.optString("proofText"),
    proofImageUrls = s.optJSONArray("proofImageUrls").toStringList(),
    videoProofUrl = s.optString("videoProofUrl"),
    rewardUsd = s.optDouble("rewardUsd", 0.0),
    workerNetUsd = s.optDouble("workerNetUsd", 0.0),
    workerLeaves = s.optDouble("workerLeaves", 0.0),
    rejectReason = s.optString("rejectReason"),
    rejectNote = s.optString("rejectNote"),
    recheckUsed = s.optBoolean("recheckUsed", false),
    minSubmitMinutes = s.optInt("minSubmitMinutes", 0).coerceAtLeast(0),
    startedAtMs = s.optLong("startedAtMs", 0L),
    submitUnlockAtMs = s.optLong("submitUnlockAtMs", 0L),
    reservedUntilMs = s.optLong("reservedUntilMs", 0L),
    reviewDeadlineMs = s.optLong("reviewDeadlineMs", 0L),
    disputeDeadlineMs = s.optLong("disputeDeadlineMs", 0L),
    chargebackDeadlineMs = s.optLong("chargebackDeadlineMs", 0L),
    chargebackRequested = s.optBoolean("chargebackRequested", false),
    chargebackStatus = s.optString("chargebackStatus"),
    chargebackReason = s.optString("chargebackReason"),
    submittedAtMs = s.optLong("submittedAtMs", 0L),
    decidedAtMs = s.optLong("decidedAtMs", 0L),
    createdAt = s.optString("createdAt"),
)

private fun <T> JSONArray?.mapObjects(fn: (JSONObject) -> T): List<T> {
    if (this == null) return emptyList()
    val list = ArrayList<T>(length())
    for (i in 0 until length()) {
        optJSONObject(i)?.let { list.add(fn(it)) }
    }
    return list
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

fun formatCountdownMmSs(targetMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val remSec = ((targetMs - nowMs) / 1000L).coerceAtLeast(0L)
    val m = remSec / 60L
    val s = remSec % 60L
    return String.format(Locale.US, "%02d:%02d", m, s)
}

fun formatRelativeIsoTime(rawIso: String, submittedAtMs: Long = 0L): String {
    val ts = if (submittedAtMs > 0L) {
        submittedAtMs
    } else if (rawIso.isNotBlank()) {
        runCatching {
            val clean = rawIso.replace(Regex("\\.\\d+Z$"), "Z")
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            sdf.parse(clean)?.time ?: 0L
        }.getOrDefault(0L)
    } else 0L
    if (ts <= 0L) return ""
    val diffSec = ((System.currentTimeMillis() - ts) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "just now"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        diffSec < 86_400L -> "${diffSec / 3600L}h ago"
        else -> "${diffSec / 86_400L}d ago"
    }
}

fun marketplaceStatusColor(status: String): Color = when (status.uppercase()) {
    "ACTIVE", "APPROVED", "AUTO_APPROVED", "VERIFIED", "COMPLETED", "CHARGEBACK_REJECTED" -> MpDeepEmerald
    "PENDING", "RESERVED", "RECHECK_PENDING", "PAUSED", "CHARGEBACK_OPEN" -> AmberGold
    "DETECTED", "REJECTED_OPEN", "APPEALED" -> CyberCyan
    "FINAL_REJECTED", "CANCELLED", "EXPIRED", "CHARGEBACK_APPROVED" -> RoseError
    else -> CyberCyan
}

fun marketplaceStatusLabel(status: String, isBn: Boolean): String = when (status.uppercase()) {
    "RESERVED" -> if (isBn) "সংরক্ষিত" else "Started"
    "PENDING" -> if (isBn) "পেন্ডিং" else "Pending"
    "DETECTED" -> if (isBn) "শনাক্ত হয়েছে" else "Detected"
    "RECHECK_PENDING" -> if (isBn) "রিচেক" else "Recheck"
    "APPROVED" -> if (isBn) "অনুমোদিত" else "Approved"
    "AUTO_APPROVED" -> if (isBn) "অটো অনুমোদিত" else "Auto Approved"
    "REJECTED_OPEN" -> if (isBn) "বাতিল (২৪ ঘ.)" else "Rejected (24h)"
    "FINAL_REJECTED" -> if (isBn) "চূড়ান্ত বাতিল" else "Final Rej."
    "APPEALED" -> if (isBn) "আপিল" else "Appealed"
    "CHARGEBACK_OPEN" -> if (isBn) "চার্জব্যাক ওপেন" else "Chargeback Open"
    "CHARGEBACK_APPROVED" -> if (isBn) "চার্জব্যাক অনুমোদিত" else "Chargeback Approved"
    "CHARGEBACK_REJECTED" -> if (isBn) "চার্জব্যাক বাতিল" else "Chargeback Declined"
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

// ============================================================
// Shared Polished Reference UI Building Blocks
// ============================================================

@Composable
fun MpSegmentedTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "mp_seg",
) {
    val dark = isAppDarkTheme()
    val trackColor = if (dark) Color(0xFF1F2B26) else Color(0xFFE9EEEB)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = trackColor,
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { idx, label ->
                val active = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(if (active) MpDeepEmerald else Color.Transparent)
                        .clickable { onSelect(idx) }
                        .testTag("${testTagPrefix}_$idx"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun MpEmeraldHeroCard(
    title: String,
    balanceUsd: Double,
    bdtRate: Double,
    reservedUsd: Double,
    frozenUsd: Double,
    spentUsd: Double,
    isBn: Boolean,
    trailingBadge: String? = null,
    actionButtonLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    actionTestTag: String = "mp_hero_action",
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF0A4D38), Color(0xFF0D5C43), Color(0xFF147463))
                )
            )
            .padding(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFD1FAE5),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = formatUsd(balanceUsd, 2),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Text(
                        text = "≈ ৳${String.format(Locale.US, "%.2f", balanceUsd * bdtRate)}  •  1 USD = ৳${String.format(Locale.US, "%.2f", bdtRate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD1FAE5),
                    )
                }
                if (actionButtonLabel != null && onActionClick != null) {
                    Surface(
                        onClick = onActionClick,
                        shape = CircleShape,
                        color = Color.White,
                        modifier = Modifier.height(48.dp).testTag(actionTestTag),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 20.dp)) {
                            Text(
                                text = actionButtonLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MpDeepEmerald,
                            )
                        }
                    }
                } else if (!trailingBadge.isNullOrBlank()) {
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.16f)) {
                        Text(
                            text = trailingBadge,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MpHeroStatBox(if (isBn) "সংরক্ষিত" else "Reserved", formatUsd(reservedUsd, 2), Modifier.weight(1f))
                MpHeroStatBox(if (isBn) "ফ্রোজেন" else "Frozen", formatUsd(frozenUsd, 2), Modifier.weight(1f))
                MpHeroStatBox(if (isBn) "খরচ" else "Spent", formatUsd(spentUsd, 2), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MpHeroStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.12f),
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFD1FAE5),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun MpMiniProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MpDeepEmerald,
) {
    val dark = isAppDarkTheme()
    val track = if (dark) Color(0xFF283630) else Color(0xFFE5ECE8)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(7.dp)
            .clip(CircleShape)
            .background(track),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(7.dp)
                .clip(CircleShape)
                .background(color),
        )
    }
}

@Composable
fun MpMiniPerformanceBars(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val heights = listOf(0.26f, 0.42f, 0.36f, 0.58f, 0.72f, 0.92f)
        val gap = size.width * 0.06f
        val barW = (size.width - gap * (heights.size - 1)) / heights.size
        heights.forEachIndexed { idx, hRatio ->
            val bh = size.height * hRatio
            val x = idx * (barW + gap)
            drawRoundRect(
                color = if (idx >= 4) MpDeepEmerald else MpTealEmerald.copy(alpha = 0.65f),
                topLeft = Offset(x, size.height - bh),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}

@Composable
fun MpTintedKpiCard(
    icon: ImageVector,
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
) {
    val dark = isAppDarkTheme()
    val cardModifier = if (testTag != null) modifier.testTag(testTag) else modifier
    val bgAlpha = when {
        selected && dark -> 0.28f
        selected -> 0.20f
        dark -> 0.16f
        else -> 0.11f
    }
    val borderStroke = if (selected) androidx.compose.foundation.BorderStroke(2.dp, tint) else null
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = if (dark) 0.26f else 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = tint,
                    maxLines = 1,
                )
            }
        }
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = cardModifier,
            shape = RoundedCornerShape(18.dp),
            color = tint.copy(alpha = bgAlpha),
            border = borderStroke,
            content = content,
        )
    } else {
        Surface(
            modifier = cardModifier,
            shape = RoundedCornerShape(18.dp),
            color = tint.copy(alpha = bgAlpha),
            border = borderStroke,
            content = content,
        )
    }
}

@Composable
fun MpSoftTagChip(
    text: String,
    color: Color = MpDeepEmerald,
) {
    val dark = isAppDarkTheme()
    val effectiveFg = if (dark && (color == MpDeepEmerald || color == MpTealEmerald)) Color(0xFF8CE0B2) else color
    Surface(
        shape = CircleShape,
        color = effectiveFg.copy(alpha = if (dark) 0.20f else 0.12f),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (dark) effectiveFg.copy(alpha = 0.96f) else effectiveFg,
            maxLines = 1,
        )
    }
}

@Composable
fun MarketplaceLogo(
    logoUrl: String,
    contentDescription: String,
    size: Dp = 48.dp,
    tint: Color = MpDeepEmerald,
) {
    val dark = isAppDarkTheme()
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(tint.copy(alpha = if (dark) 0.22f else 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Campaign,
            contentDescription = contentDescription,
            tint = if (dark) ElectricEmerald else tint,
            modifier = Modifier.size(size * 0.52f),
        )
        if (logoUrl.startsWith("https://") || logoUrl.startsWith("http://")) {
            AsyncImage(
                model = logoUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(RoundedCornerShape(14.dp)),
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
    val dark = isAppDarkTheme()
    val effectiveAccent = if (dark && (accent == MpDeepEmerald || accent == MpTealEmerald)) Color(0xFF8CE0B2) else accent
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = effectiveAccent.copy(alpha = if (dark) 0.18f else 0.11f),
        contentColor = MaterialTheme.colorScheme.onSurface,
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
                color = effectiveAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun MpAdvertiserPolicyCard(isBn: Boolean, commissionPercent: Int = 10) {
    val dark = isAppDarkTheme()
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (dark) Color(0xFF1A2521) else Color(0xFFF3F7F5),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MpDeepEmerald.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth().testTag("mp_advertiser_policy_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = if (isBn) "অ্যাডভার্টাইজার নীতিমালা ও শর্তাবলী" else "Advertiser Policies & Terms",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald,
            )
            val lines = if (isBn) {
                listOf(
                    "টাস্ক পোস্ট করার পর তা আর এডিট করা যাবে না (তবে Pause/Resume/Cancel ও Relaunch করা যাবে)।",
                    "ইউজার প্রুফ সাবমিট করার পর Pause বা Cancel করলে তা জমা হওয়া সাবমিশনের ওপর প্রযোজ্য হবে না।",
                    "Cancel করলে কেবল অব্যবহৃত স্লটের ব্যালেন্স সাথে সাথে রিফান্ড হবে; সাবমিট করা কাজের অর্থ চূড়ান্ত নিষ্পত্তি পর্যন্ত এসক্রোতে থাকবে।",
                    "সাবমিট হওয়া কাজ অবশ্যই ৪৮ ঘন্টার মধ্যে রিভিউ করতে হবে, অন্যথায় স্বয়ংক্রিয়ভাবে অনুমোদিত হবে।",
                    "রিজেক্ট করার সময় আপনি চাইলে ওয়ার্কারকে ১ বার রিচেকের সুযোগ দিতে পারেন; না দিলে ওয়ার্কার সরাসরি অ্যাডমিন আপিল করতে পারবে।",
                    "অনুমোদনের ২৪ ঘন্টার মধ্যে চার্জব্যাক রিকোয়েস্ট পাঠানো যাবে; অ্যাডমিনের চূড়ান্ত সিদ্ধান্তেই এটি নিষ্পত্তি হবে।",
                    "অ্যাডমিন যদি কোনো আপিল অনুমোদন করেন, তবে সেটি চূড়ান্ত (কোনো চার্জব্যাক করা যাবে না)।",
                    "রেফারেল বোনাস কেবল ২৪ ঘন্টার চার্জব্যাক সময় শেষ হলে (অথবা অ্যাডমিন চূড়ান্ত অনুমোদন দিলে) প্রদান করা হয়।",
                    "প্রতারণামূলক, অবৈধ বা ক্ষতিকর লিংক পোস্ট করলে ক্যাম্পেইন বাতিল ও অ্যাকাউন্ট সীমাবদ্ধ হতে পারে।",
                )
            } else {
                listOf(
                    "Tasks cannot be edited after posting (you may Pause, Resume, Cancel, or Relaunch them).",
                    "Pausing or cancelling does NOT affect already-submitted proofs.",
                    "On Cancel, only unused slot funds refund immediately; submitted task funds remain locked until final settlement.",
                    "Submitted proofs must be reviewed within 48 hours or they auto-approve.",
                    "When rejecting, you choose whether to allow 1x worker recheck; otherwise the worker may appeal to Admin.",
                    "Chargeback requests are open for 24 hours after normal approval and decided solely by Admin.",
                    "Admin appeal approvals are final with no chargeback window.",
                    "Referral bonuses are credited only after the 24-hour chargeback window clears (or on final Admin approval).",
                    "Fraudulent, illegal, or misleading links may result in campaign removal.",
                )
            }
            lines.forEach { line ->
                Text(
                    text = "• $line",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun MpWorkerPolicyCard(isBn: Boolean, commissionPercent: Int = 10) {
    val dark = isAppDarkTheme()
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (dark) Color(0xFF1A2521) else Color(0xFFF3F7F5),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MpDeepEmerald.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth().testTag("mp_worker_policy_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = if (isBn) "ওয়ার্কার নীতিমালা ও শর্তাবলী" else "Worker Policies & Guidelines",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = mpAccentText(dark),
            )
            val lines = if (isBn) {
                listOf(
                    "একসাথে কেবল ১টি টাস্ক চালু রাখা যাবে। নতুন টাস্ক নিতে আগে আগেরটি সাবমিট বা বাতিল করুন।",
                    "ক্যাম্পেইন Pause বা Cancel হয়ে গেলে সাবমিটের আগেই সেটি বাতিল করে দিন।",
                    "ভুয়া, এডিট করা বা ডুপ্লিকেট প্রুফ দিলে কাজ বাতিল ও ব্যালেন্স কর্তন হতে পারে।",
                    "সাবমিট করার ৪৮ ঘন্টার মধ্যে রিভিউ না হলে স্বয়ংক্রিয়ভাবে অনুমোদিত হবে।",
                    "রিজেক্ট হলে ২৪ ঘন্টার মধ্যে রিচেক (অ্যাডভার্টাইজার অনুমতি দিলে) অথবা অ্যাডমিন আপিল করা যাবে।",
                    "অ্যাডমিনের আপিল সিদ্ধান্ত চূড়ান্ত হিসেবে গণ্য হবে।",
                    "টাস্ক অ্যাপ্রুভ হওয়ার পর যদি ওয়ার্কার সেটি আনডু বা বাতিল করেন, তাহলে তার রিওয়ার্ড চার্জব্যাক করা হবে।",
                )
            } else {
                listOf(
                    "Only 1 started task is allowed at a time. Submit or cancel it before starting another.",
                    "If a campaign is paused or cancelled before you submit, please cancel the started task.",
                    "Fake, edited, or duplicate proofs may result in rejection or balance reversal.",
                    "Unreviewed submissions auto-approve after 48 hours.",
                    "If rejected, you have 24 hours to request 1x Recheck (if enabled by Advertiser) or Appeal to Admin.",
                    "Admin appeal decisions are final.",
                    "If a worker undoes or cancels a task after approval, the reward will be charged back.",
                )
            }
            lines.forEach { line ->
                Text(
                    text = "• $line",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
