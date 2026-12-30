package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppConfig
import com.example.data.remote.BackendApiClient
import com.example.ui.components.SoftTextField
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.RoseError
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale

private val BkashPink = Color(0xFFE2136E)
private val NagadOrange = Color(0xFFF37021)
private const val MFS_OFFLINE_MSG_BN =
    "bKash বা নগদের সার্ভার সাময়িক সময়ের জন্য ব্যস্ত আছে। কিছু সময়ের মধ্যে ব্যালেন্স অ্যাড না হলে আবার ভেরিফাই করুন অথবা সাপোর্টে যোগাযোগ করুন।"

data class MfsMethodInfo(
    val provider: String,
    val label: String,
    val enabled: Boolean,
    val configured: Boolean,
    val adminEnabled: Boolean = true,
    val disabledReason: String = "",
    val receiveNumber: String,
    val minAmountBdt: Double,
    val minAmountUsd: Double,
    val logoUrl: String,
    val priority: Boolean,
    val etaLabel: String = "~1–3 min",
)

data class MfsDepositRequest(
    val id: String,
    val provider: String,
    val amountBdt: Double,
    val amountUsd: Double,
    val usdToBdtRate: Double,
    val receiveNumber: String,
    val referenceCode: String,
    val status: String,
    val trxId: String = "",
    val note: String = "",
    val createdAt: String = "",
    val createdAtMs: Long = 0L,
    val rateSource: String = "",
    val etaLabel: String = "~1–3 min",
)

fun parseMfsDepositRequest(obj: JSONObject): MfsDepositRequest = MfsDepositRequest(
    id = obj.optString("id"),
    provider = obj.optString("provider", "BKASH").uppercase(Locale.US),
    amountBdt = obj.optDouble("amountBdt", 0.0),
    amountUsd = obj.optDouble("amountUsd", 0.0),
    usdToBdtRate = obj.optDouble("usdToBdtRate", 120.0),
    receiveNumber = obj.optString("receiveNumber"),
    referenceCode = obj.optString("referenceCode"),
    status = obj.optString("status", "WAITING_PAYMENT").uppercase(Locale.US),
    trxId = obj.optString("trxId"),
    note = obj.optString("note"),
    createdAt = obj.optString("createdAt"),
    createdAtMs = obj.optLong("createdAtMs", 0L),
    rateSource = obj.optString("rateSource"),
    etaLabel = obj.optString("etaLabel", "~1–3 min").ifBlank { "~1–3 min" },
)

internal fun defaultMfsMethods(gw: MarketplaceGateways, config: AppConfig, rate: Double): List<MfsMethodInfo> {
    val safeRate = if (rate > 1.0) rate else 120.0
    val bkNum = gw.depositBkashNumber.ifBlank { config.depositBkashNumber }
    val bkAdminOn = gw.depositBkashEnabled && config.depositBkashEnabled
    val bkMin = maxOf(10.0, if (gw.depositMinBkashBdt > 0.0) gw.depositMinBkashBdt else config.depositMinBkashBdt)
    val ngNum = gw.depositNagadNumber.ifBlank { config.depositNagadNumber }
    val ngAdminOn = gw.depositNagadEnabled && config.depositNagadEnabled
    val ngMin = maxOf(10.0, if (gw.depositMinNagadBdt > 0.0) gw.depositMinNagadBdt else config.depositMinNagadBdt)
    val eta = gw.mfsEtaLabel.ifBlank { "~1–3 min" }
    return listOf(
        MfsMethodInfo(
            provider = "BKASH",
            label = "bKash",
            enabled = bkAdminOn && bkNum.isNotBlank(),
            configured = bkNum.isNotBlank(),
            adminEnabled = bkAdminOn,
            disabledReason = when {
                !bkAdminOn -> "ADMIN_DISABLED"
                bkNum.isBlank() -> "NUMBER_NOT_SET"
                else -> ""
            },
            receiveNumber = bkNum,
            minAmountBdt = bkMin,
            minAmountUsd = kotlin.math.ceil((bkMin / safeRate) * 100.0 - 1e-9) / 100.0,
            logoUrl = config.depositLogoBkashUrl.ifBlank { gw.depositLogoBkashUrl },
            priority = config.depositPriorityBkash || gw.depositPriorityBkash,
            etaLabel = eta,
        ),
        MfsMethodInfo(
            provider = "NAGAD",
            label = "Nagad",
            enabled = ngAdminOn && ngNum.isNotBlank(),
            configured = ngNum.isNotBlank(),
            adminEnabled = ngAdminOn,
            disabledReason = when {
                !ngAdminOn -> "ADMIN_DISABLED"
                ngNum.isBlank() -> "NUMBER_NOT_SET"
                else -> ""
            },
            receiveNumber = ngNum,
            minAmountBdt = ngMin,
            minAmountUsd = kotlin.math.ceil((ngMin / safeRate) * 100.0 - 1e-9) / 100.0,
            logoUrl = config.depositLogoNagadUrl.ifBlank { gw.depositLogoNagadUrl },
            priority = config.depositPriorityNagad || gw.depositPriorityNagad,
            etaLabel = eta,
        ),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvertiserMfsDepositPage(
    gateways: MarketplaceGateways,
    config: AppConfig,
    usdToBdtRate: Double,
    initialRequest: MfsDepositRequest? = null,
    isBn: Boolean,
    onBack: () -> Unit,
    onVerified: () -> Unit,
    onOpenSupport: () -> Unit,
) {
    val dark = isAppDarkTheme()
    val cardColor = if (dark) Color(0xFF1D2824) else Color.White
    val cardContentColor = MaterialTheme.colorScheme.onSurface
    val accentText = mpAccentText(dark)
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var rate by remember { mutableStateOf(if (usdToBdtRate > 1.0) usdToBdtRate else 120.0) }
    var methods by remember { mutableStateOf(defaultMfsMethods(gateways, config, rate)) }
    var loadingInfo by remember { mutableStateOf(false) }

    var amountText by remember { mutableStateOf(if (initialRequest != null) initialRequest.amountBdt.toInt().toString() else "100") }
    var activeRequest by remember { mutableStateOf(initialRequest) }
    var creating by remember { mutableStateOf(false) }
    var checkingStatus by remember { mutableStateOf(false) }
    var showTrxBox by remember { mutableStateOf(initialRequest?.trxId?.isNotBlank() == true) }
    var trxInput by remember { mutableStateOf(initialRequest?.trxId.orEmpty()) }
    var verifyingTrx by remember { mutableStateOf(false) }

    var feedbackMsg by remember { mutableStateOf<String?>(null) }
    var feedbackIsWarning by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var copiedField by remember { mutableStateOf<String?>(null) }

    fun loadInfo() {
        loadingInfo = true
        scope.launch {
            BackendApiClient.post("/api/marketplace/deposit/mfs-info", JSONObject())
                .onSuccess { resp ->
                    if (resp.optBoolean("ok", false)) {
                        val srvRate = resp.optDouble("usdToBdtRate", rate)
                        if (srvRate > 1.0) rate = srvRate
                        val arr = resp.optJSONArray("methods")
                        if (arr != null && arr.length() > 0) {
                            val list = mutableListOf<MfsMethodInfo>()
                            for (i in 0 until arr.length()) {
                                val o = arr.optJSONObject(i) ?: continue
                                list.add(
                                    MfsMethodInfo(
                                        provider = o.optString("provider").uppercase(Locale.US),
                                        label = o.optString("label"),
                                        enabled = o.optBoolean("enabled", false),
                                        configured = o.optBoolean("configured", false),
                                        adminEnabled = o.optBoolean("adminEnabled", true),
                                        disabledReason = o.optString("disabledReason"),
                                        receiveNumber = o.optString("receiveNumber"),
                                        minAmountBdt = o.optDouble("minAmountBdt", 20.0).coerceAtLeast(10.0),
                                        minAmountUsd = o.optDouble("minAmountUsd", 0.0),
                                        logoUrl = o.optString("logoUrl").trim(),
                                        priority = o.optBoolean("priority", false),
                                        etaLabel = o.optString("etaLabel", "~1–3 min").ifBlank { "~1–3 min" },
                                    ),
                                )
                            }
                            if (list.isNotEmpty()) methods = list
                        }
                    }
                }
            loadingInfo = false
        }
    }

    fun refreshRequestStatus(reqId: String) {
        checkingStatus = true
        errorMsg = null
        scope.launch {
            BackendApiClient.post("/api/marketplace/deposit/mfs-status", JSONObject().put("requestId", reqId))
                .onSuccess { resp ->
                    val o = resp.optJSONObject("request")
                    if (resp.optBoolean("ok", false) && o != null) {
                        val updated = parseMfsDepositRequest(o)
                        activeRequest = updated
                        if (updated.status == "VERIFIED") {
                            feedbackIsWarning = false
                            feedbackMsg = if (isBn) {
                                "পেমেন্ট সফলভাবে ভেরিফাই হয়েছে! ${formatUsd(updated.amountUsd, 2)} আপনার ওয়ালেটে যোগ হয়েছে।"
                            } else {
                                "Payment verified! ${formatUsd(updated.amountUsd, 2)} credited to your wallet."
                            }
                            onVerified()
                        } else if (updated.status == "REJECTED") {
                            errorMsg = if (isBn) {
                                "এই ডিপোজিট অনুরোধটি রিজেক্ট করা হয়েছে। অনুগ্রহ করে সাপোর্টে যোগাযোগ করুন।"
                            } else {
                                "This deposit request was rejected. Please contact support."
                            }
                        }
                    }
                }
                .onFailure { err ->
                    errorMsg = err.message ?: if (isBn) "স্ট্যাটাস যাচাই করা যায়নি।" else "Could not refresh status."
                }
            checkingStatus = false
        }
    }

    LaunchedEffect(Unit) {
        loadInfo()
        initialRequest?.id?.takeIf { it.isNotBlank() }?.let { refreshRequestStatus(it) }
    }

    BackHandler {
        if (activeRequest != null && initialRequest == null) {
            activeRequest = null
            feedbackMsg = null
            errorMsg = null
            showTrxBox = false
        } else {
            onBack()
        }
    }

    val currentReq = activeRequest
    if (currentReq != null) {
        val isBkash = currentReq.provider == "BKASH"
        val brandColor = if (isBkash) BkashPink else NagadOrange
        val brandName = if (isBkash) "bKash" else "Nagad"
        val logoUrl = methods.firstOrNull { it.provider == currentReq.provider }?.logoUrl
            ?: if (isBkash) config.depositLogoBkashUrl else config.depositLogoNagadUrl
        val statusColor = when (currentReq.status) {
            "VERIFIED" -> MpDeepEmerald
            "PENDING" -> AmberGold
            "REJECTED", "SUSPICIOUS" -> RoseError
            else -> brandColor
        }
        val statusLabel = when (currentReq.status) {
            "VERIFIED" -> if (isBn) "ভেরিফাইড" else "Verified"
            "PENDING" -> if (isBn) "পেন্ডিং" else "Pending"
            "REJECTED" -> if (isBn) "রিজেক্টেড" else "Rejected"
            "SUSPICIOUS" -> if (isBn) "পর্যালোচনাধীন" else "Under Review"
            else -> if (isBn) "পেমেন্টের অপেক্ষায়" else "Waiting Payment"
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = {
                        if (initialRequest == null) {
                            activeRequest = null
                            feedbackMsg = null
                            errorMsg = null
                            showTrxBox = false
                        } else {
                            onBack()
                        }
                    },
                    modifier = Modifier.testTag("adv_mfs_instruction_back_btn"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                DepositMethodAvatar(
                    logoUrl = logoUrl,
                    fallbackText = if (isBkash) "bK" else "NG",
                    badgeColor = brandColor,
                    sizeDp = 40.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "$brandName ডিপোজিট নির্দেশনা" else "$brandName Deposit Instructions",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isBn) "${currentReq.etaLabel} • নো ফি • কোনো সময়সীমা নেই" else "${currentReq.etaLabel} • No Fee • No Expiry",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MpSoftTagChip(statusLabel, statusColor)
            }

            // Copyable payment details card (NO expiry timer!)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = cardColor,
                contentColor = cardContentColor,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, brandColor.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (isBn) {
                            "নিচের তথ্যে ঠিক পরিমাণ টাকা ও রেফারেন্স কোডসহ $brandName সেন্ড মানি করুন:"
                        } else {
                            "Send the exact amount with the Reference Code below via $brandName:"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )

                    MfsCopyRow(
                        label = if (isBn) "$brandName নাম্বার (Receive Number)" else "$brandName Receive Number",
                        value = currentReq.receiveNumber,
                        copied = copiedField == "NUMBER",
                        accent = brandColor,
                        dark = dark,
                        testTag = "adv_mfs_copy_number_btn",
                        onCopy = {
                            clipboard.setText(AnnotatedString(currentReq.receiveNumber))
                            copiedField = "NUMBER"
                        },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    MfsCopyRow(
                        label = if (isBn) "পাঠানোর সঠিক পরিমাণ (৳)" else "Exact Amount to Send (BDT)",
                        value = String.format(Locale.US, "%.2f", currentReq.amountBdt),
                        displayValue = "৳${String.format(Locale.US, "%.2f", currentReq.amountBdt)}",
                        subNote = "≈ ${formatUsd(currentReq.amountUsd, 2)} USD (${if (isBn) "কোনো ফি নেই" else "$0.00 fee"})",
                        copied = copiedField == "AMOUNT",
                        accent = accentText,
                        dark = dark,
                        testTag = "adv_mfs_copy_amount_btn",
                        onCopy = {
                            clipboard.setText(AnnotatedString(String.format(Locale.US, "%.2f", currentReq.amountBdt)))
                            copiedField = "AMOUNT"
                        },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    MfsCopyRow(
                        label = if (isBn) "রেফারেন্স কোড (অবশ্যই দিন!)" else "Reference Code (REQUIRED!)",
                        value = currentReq.referenceCode,
                        copied = copiedField == "REF",
                        accent = brandColor,
                        dark = dark,
                        monospace = true,
                        testTag = "adv_mfs_copy_ref_btn",
                        onCopy = {
                            clipboard.setText(AnnotatedString(currentReq.referenceCode))
                            copiedField = "REF"
                        },
                    )
                }
            }

            // Friendly instructions box (explicitly no expiry)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = brandColor.copy(alpha = if (dark) 0.14f else 0.07f),
                border = BorderStroke(1.dp, brandColor.copy(alpha = 0.25f)),
                contentColor = cardContentColor,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = brandColor, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (isBn) "গুরুত্বপূর্ণ নির্দেশনা" else "Important Instructions",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = if (isBn) {
                            "১. উপরের $brandName নাম্বারে ঠিক ৳${String.format(Locale.US, "%.2f", currentReq.amountBdt)} পাঠান।\n" +
                                "২. Reference বক্সে অবশ্যই ${currentReq.referenceCode} লিখুন।\n" +
                                "৩. পেমেন্ট সম্পন্ন হলে অটোমেটিক ভেরিফাই হয়ে ব্যালেন্স যোগ হবে।\n" +
                                "৪. এই অনুরোধটির কোনো সময়সীমা নেই — নিশ্চিন্তে পেমেন্ট করুন।"
                        } else {
                            "1. Send exactly ৳${String.format(Locale.US, "%.2f", currentReq.amountBdt)} to the $brandName number above.\n" +
                                "2. Enter ${currentReq.referenceCode} in the Reference field.\n" +
                                "3. Once received, your balance is credited automatically.\n" +
                                "4. No expiry window applies to this deposit request."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Feedback / Error banners
            feedbackMsg?.let { msg ->
                val bannerColor = if (feedbackIsWarning) AmberGold else MpDeepEmerald
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = bannerColor.copy(alpha = if (dark) 0.20f else 0.11f),
                    border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.45f)),
                    contentColor = cardContentColor,
                    modifier = Modifier.fillMaxWidth().testTag("adv_mfs_feedback_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            if (feedbackIsWarning) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = bannerColor,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(msg, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            errorMsg?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = RoseError.copy(alpha = if (dark) 0.20f else 0.11f),
                    border = BorderStroke(1.dp, RoseError.copy(alpha = 0.45f)),
                    contentColor = cardContentColor,
                    modifier = Modifier.fillMaxWidth().testTag("adv_mfs_error_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = RoseError, modifier = Modifier.size(20.dp))
                        Text(msg, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Refresh Status button
            OutlinedButton(
                onClick = { refreshRequestStatus(currentReq.id) },
                enabled = !checkingStatus,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("adv_mfs_refresh_status_btn"),
            ) {
                if (checkingStatus) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(if (isBn) "পেমেন্ট স্ট্যাটাস রিফ্রেশ করুন" else "Check Payment Status", fontWeight = FontWeight.SemiBold)
            }

            // Manual TrxID fallback section ("অটো ভেরিফাই হয়নি?")
            if (currentReq.status != "VERIFIED") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cardColor,
                    contentColor = cardContentColor,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            onClick = { showTrxBox = !showTrxBox },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("adv_mfs_toggle_trxid_btn"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (isBn) "অটো ভেরিফাই হয়নি?" else "Not auto-verified?",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Icon(
                                    if (showTrxBox) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = if (showTrxBox) "Collapse" else "Expand",
                                )
                            }
                        }

                        AnimatedVisibility(visible = showTrxBox) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = if (isBn) {
                                        "আপনার $brandName SMS বা অ্যাপ থেকে Transaction ID (TrxID) কপি করে নিচে বসান:"
                                    } else {
                                        "Paste the Transaction ID (TrxID) from your $brandName SMS or app below:"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                SoftTextField(
                                    value = trxInput,
                                    onValueChange = { trxInput = it.uppercase(Locale.US).filter { c -> c.isLetterOrDigit() }.take(24) },
                                    label = "Transaction ID (TrxID)",
                                    placeholder = if (isBkash) "e.g. BL72K8M9PQ" else "e.g. 72K8M9PQ",
                                    singleLine = true,
                                    testTag = "adv_mfs_trxid_input",
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Button(
                                    onClick = {
                                        val clean = trxInput.trim().uppercase(Locale.US)
                                        if (clean.length < 5) {
                                            errorMsg = if (isBn) "সঠিক Transaction ID (TrxID) লিখুন।" else "Enter a valid Transaction ID (TrxID)."
                                            return@Button
                                        }
                                        verifyingTrx = true
                                        errorMsg = null
                                        feedbackMsg = null
                                        scope.launch {
                                            BackendApiClient.post(
                                                "/api/marketplace/deposit/mfs-verify-trxid",
                                                JSONObject()
                                                    .put("requestId", currentReq.id)
                                                    .put("trxId", clean),
                                            ).onSuccess { resp ->
                                                val ok = resp.optBoolean("ok", false)
                                                val st = resp.optString("status").uppercase(Locale.US)
                                                val msg = resp.optString("message").ifBlank { resp.optString("error") }
                                                if (!ok) {
                                                    if (st == "SUSPICIOUS" || st == "REJECTED") {
                                                        activeRequest = currentReq.copy(status = st, trxId = clean)
                                                    }
                                                    errorMsg = msg.ifBlank {
                                                        if (isBn) "TrxID যাচাই করা যায়নি। আবার চেষ্টা করুন বা সাপোর্টে যোগাযোগ করুন।"
                                                        else "Could not verify TrxID. Please try again or contact support."
                                                    }
                                                } else if (st == "VERIFIED") {
                                                    val creditedUsd = resp.optDouble("amountUsd", currentReq.amountUsd)
                                                    activeRequest = currentReq.copy(status = "VERIFIED", trxId = clean, amountUsd = creditedUsd)
                                                    feedbackIsWarning = false
                                                    feedbackMsg = msg.ifBlank {
                                                        if (isBn) "পেমেন্ট সফলভাবে ভেরিফাই হয়েছে এবং ব্যালেন্স যোগ করা হয়েছে!"
                                                        else "Payment verified and credited to your wallet!"
                                                    }
                                                    onVerified()
                                                } else {
                                                    // PENDING (either phone online awaiting SMS or offline exact Bengali message)
                                                    val phoneOnline = resp.optBoolean("phoneOnline", true)
                                                    activeRequest = currentReq.copy(status = "PENDING", trxId = clean)
                                                    feedbackIsWarning = true
                                                    feedbackMsg = if (!phoneOnline) {
                                                        MFS_OFFLINE_MSG_BN
                                                    } else {
                                                        msg.ifBlank { MFS_OFFLINE_MSG_BN }
                                                    }
                                                }
                                            }.onFailure { err ->
                                                // Network/server issue — keep calm and show friendly retry message
                                                errorMsg = err.message ?: MFS_OFFLINE_MSG_BN
                                            }
                                            verifyingTrx = false
                                        }
                                    },
                                    enabled = !verifyingTrx && trxInput.trim().length >= 5,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = brandColor, contentColor = Color.White),
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("adv_mfs_verify_trxid_btn"),
                                ) {
                                    if (verifyingTrx) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (isBn) "TrxID ভেরিফাই করুন" else "Verify TrxID", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            TextButton(
                onClick = onOpenSupport,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("adv_mfs_support_btn"),
            ) {
                Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isBn) "সমস্যা হলে সাপোর্টে যোগাযোগ করুন" else "Need help? Contact Support")
            }
            Spacer(Modifier.height(14.dp))
        }
        return
    }

    // Phase 1: Amount Input + bKash / Nagad Method Cards
    val enteredBdt = amountText.trim().toDoubleOrNull() ?: 0.0
    val estUsd = if (rate > 1.0 && enteredBdt > 0.0) enteredBdt / rate else 0.0
    val sortedMethods = remember(methods) {
        methods.sortedWith(compareByDescending<MfsMethodInfo> { it.priority }.thenByDescending { it.enabled })
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("adv_mfs_back_btn")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isBn) "মোবাইল ব্যাংকিং ডিপোজিট" else "Mobile Banking Deposit",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (isBn) "bKash ও Nagad • নো ফি • ইনস্ট্যান্ট" else "bKash & Nagad • No Fee • Instant",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { loadInfo() }, enabled = !loadingInfo, modifier = Modifier.testTag("adv_mfs_refresh_info_btn")) {
                if (loadingInfo) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = accentText)
                }
            }
        }

        // Amount Input Card (BDT -> live USD estimate)
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = cardColor,
            contentColor = cardContentColor,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SoftTextField(
                    value = amountText,
                    onValueChange = { raw -> amountText = raw.filter { it.isDigit() || it == '.' }.take(8) },
                    label = if (isBn) "ডিপোজিট পরিমাণ (BDT / ৳)" else "Deposit Amount (BDT / ৳)",
                    placeholder = "100",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    testTag = "adv_mfs_amount_input",
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("20", "50", "100", "500", "1000").forEach { preset ->
                        val active = amountText == preset
                        Surface(
                            onClick = { amountText = preset },
                            shape = CircleShape,
                            color = if (active) MpDeepEmerald else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.height(48.dp).testTag("adv_mfs_preset_$preset"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                                Text(
                                    text = "৳$preset",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MpDeepEmerald.copy(alpha = if (dark) 0.22f else 0.08f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isBn) "আনুমানিক পাবেন (নো ফি)" else "Est. You Receive ($0 Fee)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${formatUsd(estUsd, 2)} USD",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentText,
                        )
                    }
                }
                Text(
                    text = if (isBn) {
                        "রেট: $1 = ৳${String.format(Locale.US, "%.2f", rate)} • কোনো সময়সীমা নেই"
                    } else {
                        "Rate: $1 = ৳${String.format(Locale.US, "%.2f", rate)} • No expiry window"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        errorMsg?.let { msg ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = RoseError.copy(alpha = 0.14f),
                contentColor = cardContentColor,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(msg, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = RoseError, fontWeight = FontWeight.SemiBold)
            }
        }

        Text(
            text = if (isBn) "পেমেন্ট মেথড নির্বাচন করুন" else "Suggested Methods",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )

        sortedMethods.forEach { method ->
            val isBkash = method.provider == "BKASH"
            val accent = if (isBkash) BkashPink else NagadOrange
            val meetsMin = enteredBdt >= method.minAmountBdt
            val clickable = method.enabled && method.configured && meetsMin && !creating
            val cardAlpha = if (clickable || creating) 1f else 0.50f

            Surface(
                onClick = {
                    if (!clickable) return@Surface
                    creating = true
                    errorMsg = null
                    scope.launch {
                        BackendApiClient.post(
                            "/api/marketplace/deposit/mfs-init",
                            JSONObject()
                                .put("provider", method.provider)
                                .put("amountBdt", enteredBdt),
                        ).onSuccess { resp ->
                            val reqObj = resp.optJSONObject("request")
                            if (resp.optBoolean("ok", false) && reqObj != null) {
                                activeRequest = parseMfsDepositRequest(reqObj)
                            } else {
                                errorMsg = resp.optString("error").ifBlank {
                                    if (isBn) "অনুরোধ তৈরি করা যায়নি। আবার চেষ্টা করুন।" else "Could not create deposit request."
                                }
                            }
                        }.onFailure { err ->
                            errorMsg = err.message ?: if (isBn) "সংযোগ সমস্যা হয়েছে।" else "Connection failed."
                        }
                        creating = false
                    }
                },
                enabled = clickable,
                shape = RoundedCornerShape(20.dp),
                color = cardColor,
                contentColor = cardContentColor,
                shadowElevation = if (clickable) 2.dp else 0.dp,
                border = BorderStroke(
                    width = if (method.priority && clickable) 1.5.dp else 1.dp,
                    color = if (clickable) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(cardAlpha)
                    .testTag("adv_mfs_method_${method.provider.lowercase(Locale.US)}"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DepositMethodAvatar(
                        logoUrl = method.logoUrl,
                        fallbackText = if (isBkash) "bK" else "NG",
                        badgeColor = accent,
                        sizeDp = 46.dp,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(method.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (method.priority) {
                                Surface(shape = RoundedCornerShape(6.dp), color = AmberGold.copy(alpha = 0.18f)) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Icon(Icons.Filled.Star, contentDescription = null, tint = AmberGold, modifier = Modifier.size(11.dp))
                                        Text(
                                            if (isBn) "রিকমেন্ডেড" else "Recommended",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (dark) AmberGold else Color(0xFF8A6500),
                                        )
                                    }
                                }
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            MfsTagPill(if (isBn) "ইনস্ট্যান্ট" else "Instant", accent, dark)
                            MfsTagPill(if (isBn) "নো ফি" else "No Fee", MpDeepEmerald, dark)
                            MfsTagPill(if (isBn) "সর্বনিম্ন ডিপোজিট" else "Lowest Deposit", Color(0xFF4B83C5), dark)
                        }
                        Text(
                            text = (if (isBn) "মিনিমাম ডিপোজিট: " else "Min Deposit: ") +
                                "৳${String.format(Locale.US, "%.0f", method.minAmountBdt)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (!meetsMin) RoseError else accentText,
                        )
                        if (!method.enabled || !method.configured) {
                            Text(
                                text = when (method.disabledReason) {
                                    "NUMBER_NOT_SET" -> if (isBn) "রিসিভিং নাম্বার এখনো সেট করা হয়নি (Admin Settings)" else "Receiving number not configured in Admin Settings"
                                    "ADMIN_DISABLED" -> if (isBn) "অ্যাডমিন কর্তৃক সাময়িকভাবে বন্ধ আছে" else "Temporarily disabled by admin"
                                    else -> if (isBn) "সাময়িকভাবে বন্ধ আছে" else "Temporarily unavailable"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = RoseError,
                            )
                        } else if (!meetsMin) {
                            Text(
                                text = if (isBn) "কমপক্ষে ৳${String.format(Locale.US, "%.0f", method.minAmountBdt)} লিখুন" else "Enter at least ৳${String.format(Locale.US, "%.0f", method.minAmountBdt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (creating) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = accent)
                    } else {
                        Icon(
                            Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = if (clickable) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        TextButton(
            onClick = onOpenSupport,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text(
                text = if (isBn) "সহায়তা প্রয়োজন? সাপোর্টে যোগাযোগ করুন" else "Need help with mobile banking deposit?",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun MfsTagPill(text: String, color: Color, dark: Boolean) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = if (dark) 0.22f else 0.12f),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (dark) color.copy(alpha = 0.95f) else color,
            maxLines = 1,
        )
    }
}

@Composable
private fun MfsCopyRow(
    label: String,
    value: String,
    displayValue: String = value,
    subNote: String? = null,
    copied: Boolean,
    accent: Color,
    dark: Boolean,
    monospace: Boolean = false,
    testTag: String,
    onCopy: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = displayValue,
                style = MaterialTheme.typography.titleLarge.let { if (monospace) it.copy(fontFamily = FontFamily.Monospace) else it },
                fontWeight = FontWeight.ExtraBold,
                color = if (dark) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subNote.isNullOrBlank()) {
                Text(subNote, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            onClick = onCopy,
            shape = CircleShape,
            color = if (copied) MpDeepEmerald else accent,
            modifier = Modifier.height(48.dp).testTag(testTag),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                    contentDescription = "Copy $label",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    if (copied) "Copied" else "Copy",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        }
    }
}
