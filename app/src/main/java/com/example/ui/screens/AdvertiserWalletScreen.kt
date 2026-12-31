package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.LocalStrings
import com.example.data.remote.BackendApiClient
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.RoseError
import com.example.ui.viewmodel.MainUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private enum class DepositSubPage {
    NONE,
    WIZARD,
    CRYPTO_SESSION,
    MFS_SESSION,
}

private sealed class UnifiedDepositHistoryItem(val sortMs: Long) {
    data class GatewayDeposit(val dep: MarketplaceDeposit, val tsMs: Long) : UnifiedDepositHistoryItem(tsMs)
    data class MfsRequest(val req: MfsDepositRequest, val tsMs: Long) : UnifiedDepositHistoryItem(tsMs)
}

private fun parseIsoToMs(raw: String, fallbackMs: Long = 0L): Long {
    if (fallbackMs > 0L) return fallbackMs
    if (raw.isBlank()) return 0L
    return runCatching {
        val clean = raw.replace(Regex("\\.\\d+Z$"), "Z")
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        sdf.parse(clean)?.time ?: 0L
    }.getOrDefault(0L)
}

@Composable
fun AdvertiserWalletScreen(
    state: MainUiState,
    onRefreshRate: () -> Unit,
    onOpenSupport: () -> Unit = {},
) {
    val strings = LocalStrings.current
    val isBn = strings.isBengali
    val dark = isAppDarkTheme()
    val scope = rememberCoroutineScope()

    var overview by remember { mutableStateOf<MarketplaceOverview?>(null) }
    var loading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var depositPage by remember { mutableStateOf(DepositSubPage.NONE) }
    var activeCryptApiDeposit by remember { mutableStateOf<MarketplaceDeposit?>(null) }
    var activeMfsRequest by remember { mutableStateOf<MfsDepositRequest?>(null) }
    var mfsRequests by remember { mutableStateOf<List<MfsDepositRequest>>(emptyList()) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    fun loadMfsRequests() {
        scope.launch {
            BackendApiClient.post("/api/marketplace/deposit/mfs-status", JSONObject())
                .onSuccess { resp ->
                    val arr = resp.optJSONArray("requests")
                    if (resp.optBoolean("ok", false) && arr != null) {
                        val list = mutableListOf<MfsDepositRequest>()
                        for (i in 0 until arr.length()) {
                            arr.optJSONObject(i)?.let { list.add(parseMfsDepositRequest(it)) }
                        }
                        mfsRequests = list
                    }
                }
        }
    }

    fun loadOverview() {
        loading = true
        errorMsg = null
        scope.launch {
            fetchMarketplaceOverview()
                .onSuccess { overview = it }
                .onFailure { errorMsg = it.message ?: "Failed to load wallet" }
            loading = false
        }
        loadMfsRequests()
    }

    val cardColor = if (dark) Color(0xFF1D2824) else Color.White
    val cardContentColor = MaterialTheme.colorScheme.onSurface
    val accentText = mpAccentText(dark)

    LaunchedEffect(state.config.workerUrl) {
        if (state.config.workerUrl.isNotBlank()) {
            BackendApiClient.workerUrl = state.config.workerUrl
        }
        if (overview == null) loadOverview()
    }

    BackHandler(enabled = depositPage != DepositSubPage.NONE) {
        depositPage = DepositSubPage.NONE
        activeCryptApiDeposit = null
        activeMfsRequest = null
        loadOverview()
    }

    val wallet = overview?.wallet ?: MarketplaceWallet()
    val gw = overview?.gateways ?: MarketplaceGateways(usdToBdtRate = state.usdtToBdtRate)
    val usdRate = if (gw.usdToBdtRate > 1.0) gw.usdToBdtRate else state.usdtToBdtRate

    // Tick 1s ONLY while on Wallet main screen and a pending CryptAPI session is active
    val hasActivePendingCrypto = remember(overview?.deposits, nowMs) {
        overview?.deposits.orEmpty().any { dep ->
            dep.isCryptApi && dep.status == "PENDING" && !dep.isSessionExpired(nowMs)
        }
    }
    LaunchedEffect(hasActivePendingCrypto, depositPage) {
        if (depositPage == DepositSubPage.NONE && hasActivePendingCrypto) {
            while (true) {
                nowMs = System.currentTimeMillis()
                delay(1_000L)
            }
        }
    }

    // Unified Step-by-Step Instant Deposit Wizard
    if (depositPage == DepositSubPage.WIZARD) {
        AdvertiserDepositWizard(
            gateways = gw,
            config = state.config,
            initialUsdToBdtRate = usdRate,
            isBn = isBn,
            onExit = {
                depositPage = DepositSubPage.NONE
                loadOverview()
            },
            onVerified = { loadOverview() },
            onOpenSupport = onOpenSupport,
        )
        return
    }

    // Reopened Crypto (CryptAPI) Payment Session View (with live countdown timer)
    if (depositPage == DepositSubPage.CRYPTO_SESSION && activeCryptApiDeposit != null) {
        AdvertiserCryptoInstantPage(
            gateways = gw,
            config = state.config,
            initialDeposit = activeCryptApiDeposit,
            initialAmountText = "",
            usdToBdtRate = usdRate,
            isBn = isBn,
            onBack = {
                depositPage = DepositSubPage.NONE
                activeCryptApiDeposit = null
                loadOverview()
            },
            onSelectBinance = { _, _, _ -> },
            onVerified = { loadOverview() },
            onOpenSupport = onOpenSupport,
        )
        return
    }

    // Reopened Mobile Banking (bKash / Nagad) Instruction View (NO expiry timer)
    if (depositPage == DepositSubPage.MFS_SESSION && activeMfsRequest != null) {
        AdvertiserMfsDepositPage(
            gateways = gw,
            config = state.config,
            usdToBdtRate = usdRate,
            initialRequest = activeMfsRequest,
            isBn = isBn,
            onBack = {
                depositPage = DepositSubPage.NONE
                activeMfsRequest = null
                loadOverview()
            },
            onVerified = { loadOverview() },
            onOpenSupport = onOpenSupport,
        )
        return
    }

    // Merge all deposit methods (bKash, Nagad, Binance Pay, USDT networks, LTC) into ONE unified newest-first list
    val unifiedHistory = remember(overview?.deposits, mfsRequests) {
        val list = mutableListOf<UnifiedDepositHistoryItem>()
        overview?.deposits.orEmpty().forEach { dep ->
            list.add(UnifiedDepositHistoryItem.GatewayDeposit(dep, parseIsoToMs(dep.createdAt)))
        }
        mfsRequests.forEach { req ->
            list.add(UnifiedDepositHistoryItem.MfsRequest(req, parseIsoToMs(req.createdAt, req.createdAtMs)))
        }
        list.sortedByDescending { it.sortMs }
    }

    // Main Advertiser Wallet View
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
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isBn) "অ্যাডভার্টাইজার ওয়ালেট" else "Advertiser Wallet",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (isBn) "আপনার টাস্ক ফান্ড পরিচালনা করুন" else "Manage your task budget & deposits",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = {
                    onRefreshRate()
                    loadOverview()
                },
                modifier = Modifier.testTag("adv_wallet_refresh_btn"),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = strings.refresh, tint = accentText)
            }
        }

        MpEmeraldHeroCard(
            title = if (isBn) "ব্যবহারযোগ্য ব্যালেন্স" else "Available Balance",
            balanceUsd = wallet.availableUsd,
            bdtRate = usdRate,
            reservedUsd = wallet.reservedUsd,
            frozenUsd = wallet.frozenUsd,
            spentUsd = wallet.spentUsd,
            isBn = isBn,
            trailingBadge = if (isBn) "ডিপোজিট ওনলি" else "Deposit Only",
        )

        // Wallet Separation Notice
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = if (dark) Color(0xFF1D2824) else Color(0xFFEEF3F0),
            contentColor = cardContentColor,
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier.size(36.dp).clip(CircleShape).background(MpDeepEmerald.copy(alpha = if (dark) 0.30f else 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = accentText, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (isBn) "আর্নিং ওয়ালেট থেকে আলাদা" else "Separate from Earning Wallet",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        if (isBn) "ডিপোজিট করা অর্থ উইথড্র করা যায় না ও আর্নিং ব্যালেন্স এখানে ব্যবহার করা যায় না।" else "Deposited funds cannot be withdrawn and Earning Balance cannot be used here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // ONE unified Instant Deposit button launching the step-by-step wizard
        Button(
            onClick = {
                errorMsg = null
                activeCryptApiDeposit = null
                activeMfsRequest = null
                depositPage = DepositSubPage.WIZARD
            },
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald, contentColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("adv_open_deposit_btn"),
        ) {
            Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isBn) "ইনস্ট্যান্ট ডিপোজিট" else "Instant Deposit",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }

        TextButton(
            onClick = onOpenSupport,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("deposit_manual_support_btn"),
        ) {
            Text(
                text = if (isBn) {
                    "ডিপোজিট মেথড পাওয়া যাচ্ছে না? ম্যানুয়াল ডিপোজিটের জন্য সাপোর্টে যোগাযোগ করুন।"
                } else {
                    "Deposit method unavailable? Contact support for manual."
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        errorMsg?.let { msg ->
            Surface(shape = RoundedCornerShape(14.dp), color = RoseError.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                Text(msg, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = RoseError, fontWeight = FontWeight.SemiBold)
            }
        }

        if (loading && overview == null) {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MpDeepEmerald)
            }
        }

        // SINGLE UNIFIED DEPOSIT HISTORY (newest-first, exact names, timer ONLY on pending CryptAPI sessions)
        if (unifiedHistory.isNotEmpty()) {
            Text(
                text = if (isBn) "ডিপোজিট ইতিহাস" else "Deposit History",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            unifiedHistory.take(20).forEach { entry ->
                when (entry) {
                    is UnifiedDepositHistoryItem.MfsRequest -> {
                        val req = entry.req
                        val isBkash = req.provider.equals("BKASH", true)
                        val brandName = if (isBkash) "bKash" else "Nagad"
                        val stColor = when (req.status) {
                            "VERIFIED" -> MpDeepEmerald
                            "PENDING" -> AmberGold
                            "REJECTED", "SUSPICIOUS" -> RoseError
                            else -> if (isBkash) Color(0xFFE2136E) else Color(0xFFF37021)
                        }
                        val stLabel = when (req.status) {
                            "VERIFIED" -> if (isBn) "ভেরিফাইড" else "Verified"
                            "PENDING" -> if (isBn) "পেন্ডিং" else "Pending"
                            "REJECTED" -> if (isBn) "রিজেক্টেড" else "Rejected"
                            "SUSPICIOUS" -> if (isBn) "পর্যালোচনাধীন" else "Review"
                            else -> if (isBn) "অপেক্ষায়" else "Waiting"
                        }
                        Surface(
                            onClick = {
                                activeMfsRequest = req
                                depositPage = DepositSubPage.MFS_SESSION
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = cardColor,
                            contentColor = cardContentColor,
                            border = BorderStroke(1.dp, stColor.copy(alpha = 0.40f)),
                            modifier = Modifier.fillMaxWidth().testTag("adv_deposit_mfs_${req.id}"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "$brandName • ৳${String.format(Locale.US, "%.2f", req.amountBdt)} (${formatUsd(req.amountUsd, 2)})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Ref: ${req.referenceCode}" + if (req.trxId.isNotBlank()) " • TrxID: ${req.trxId}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                MpSoftTagChip(stLabel, stColor)
                            }
                        }
                    }

                    is UnifiedDepositHistoryItem.GatewayDeposit -> {
                        val dep = entry.dep
                        val effStatus = dep.effectiveStatus(nowMs)
                        val isPendingSession = dep.isCryptApi && effStatus == "PENDING"
                        val isDetected = dep.isCryptApi && effStatus == "DETECTED"
                        val isExpired = dep.isCryptApi && effStatus == "EXPIRED"
                        val reopenable = dep.isCryptApi && dep.addressIn.isNotBlank() && (isPendingSession || isDetected)
                        val expMs = dep.effectiveExpiresAtMs()
                        val remMs = (expMs - nowMs).coerceAtLeast(0L)
                        val timerLow = isPendingSession && remMs in 1L..(5L * 60L * 1000L)

                        Surface(
                            onClick = {
                                if (reopenable) {
                                    activeCryptApiDeposit = dep
                                    depositPage = DepositSubPage.CRYPTO_SESSION
                                }
                            },
                            enabled = reopenable,
                            shape = RoundedCornerShape(16.dp),
                            color = cardColor,
                            contentColor = cardContentColor,
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isPendingSession && timerLow -> RoseError.copy(alpha = 0.55f)
                                    reopenable -> MpDeepEmerald.copy(alpha = 0.5f)
                                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                },
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("adv_deposit_item_${dep.id}"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "${dep.displayProvider()} • ${formatUsd(dep.amountUsd, 2)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = when {
                                            dep.provider.equals("EPS", true) -> "৳${String.format(Locale.US, "%.2f", dep.amountBdt)} • ${dep.id.takeLast(10)}"
                                            dep.isCryptApi && reopenable -> if (isBn) "ট্যাপ করে QR দেখুন • ${dep.id.takeLast(8)}" else "Tap to view QR • ${dep.id.takeLast(8)}"
                                            dep.isCryptApi && isExpired -> if (isBn) "সেশনের সময় শেষ • ${dep.id.takeLast(8)}" else "Session expired • ${dep.id.takeLast(8)}"
                                            dep.isCryptApi -> "${dep.currency.ifBlank { if (dep.provider.contains("LTC", true)) "LTC" else "USDT" }} • ${dep.gatewayTxId.ifBlank { dep.id }.take(12)}"
                                            else -> "${dep.currency} • Order: ${dep.gatewayTxId.ifBlank { dep.id.takeLast(10) }}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    // Countdown timer ONLY on pending CryptAPI sessions (never on bKash/Nagad)
                                    if (isPendingSession && expMs > 0L) {
                                        val tColor = if (timerLow) RoseError else AmberGold
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = tColor.copy(alpha = if (dark) 0.24f else 0.14f),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(Icons.Filled.Timer, contentDescription = null, tint = tColor, modifier = Modifier.size(12.dp))
                                                Text(
                                                    text = (if (isBn) "সময় বাকি " else "Expires in ") + formatCountdownMmSs(expMs, nowMs),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = tColor,
                                                )
                                            }
                                        }
                                    }
                                }
                                MpSoftTagChip(marketplaceStatusLabel(effStatus, isBn), marketplaceStatusColor(effStatus))
                            }
                        }
                    }
                }
            }
        }

        // Immutable Ledger
        Text(
            if (isBn) "এসক্রো লেনদেন লেজার" else "Advertiser Ledger",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            if (isBn) "মোট ডিপোজিট: ${formatUsd(wallet.totalDepositedUsd, 2)}" else "Total Deposited: ${formatUsd(wallet.totalDepositedUsd, 2)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val ledger = overview?.ledger.orEmpty()
        if (ledger.isEmpty()) {
            Surface(shape = RoundedCornerShape(16.dp), color = cardColor, contentColor = cardContentColor, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isBn) "এখনো কোনো লেনদেন নেই।" else "No advertiser transactions yet.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            ledger.forEach { item ->
                val isPositive = item.amountUsd >= 0.0
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardColor,
                    contentColor = cardContentColor,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.type.replace("_", " "), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            if (item.note.isNotBlank()) {
                                Text(item.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = (if (isPositive) "+" else "") + formatUsd(item.amountUsd, 2),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isPositive) (if (dark) Color(0xFF86EFAC) else MpDeepEmerald) else RoseError,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}
