package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.LocalStrings
import com.example.data.remote.BackendApiClient
import com.example.ui.components.SoftTextField
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.RoseError
import com.example.ui.viewmodel.MainUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale

private enum class DepositSubPage {
    NONE,
    CRYPTO_INSTANT,
    BINANCE,
    MOBILE_BANKING,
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
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var overview by remember { mutableStateOf<MarketplaceOverview?>(null) }
    var loading by remember { mutableStateOf(true) }
    var submitting by remember { mutableStateOf(false) }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var idCopied by remember { mutableStateOf(false) }

    var depositPage by remember { mutableStateOf(DepositSubPage.NONE) }
    var activeCryptApiDeposit by remember { mutableStateOf<MarketplaceDeposit?>(null) }
    var activeMfsRequest by remember { mutableStateOf<MfsDepositRequest?>(null) }
    var mfsRequests by remember { mutableStateOf<List<MfsDepositRequest>>(emptyList()) }
    var amountText by remember { mutableStateOf("1.00") }
    var binanceMinUsd by remember { mutableStateOf(0.10) }
    var binanceLogoUrl by remember { mutableStateOf("") }
    var binanceOrderId by remember { mutableStateOf("") }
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
        errorMsg = null
        feedbackMsg = null
    }

    val wallet = overview?.wallet ?: MarketplaceWallet()
    val gw = overview?.gateways ?: MarketplaceGateways(usdToBdtRate = state.usdtToBdtRate)
    val binanceEnabled = state.config.depositBinanceEnabled && gw.binanceEnabled
    val effBinanceMinUsd = maxOf(0.10, binanceMinUsd, state.config.depositMinBinanceUsd, gw.depositMinBinanceUsd)
    val usdRate = if (gw.usdToBdtRate > 1.0) gw.usdToBdtRate else state.usdtToBdtRate
    val parsedAmount = amountText.trim().toDoubleOrNull() ?: 0.0
    val cardColor = if (dark) Color(0xFF1D2824) else Color.White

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

    // Unified Crypto (Instant) Deposit Sub-Page (Coin Amount -> Est. Receive -> Suggested Methods -> Exact Payment)
    if (depositPage == DepositSubPage.CRYPTO_INSTANT) {
        AdvertiserCryptoInstantPage(
            gateways = gw,
            config = state.config,
            initialDeposit = activeCryptApiDeposit,
            initialAmountText = amountText,
            usdToBdtRate = usdRate,
            isBn = isBn,
            onBack = {
                depositPage = DepositSubPage.NONE
                activeCryptApiDeposit = null
                loadOverview()
            },
            onSelectBinance = { enteredAmount, minUsd, logoUrl ->
                amountText = enteredAmount.ifBlank { amountText }
                binanceMinUsd = maxOf(0.10, minUsd)
                if (logoUrl.isNotBlank()) binanceLogoUrl = logoUrl
                errorMsg = null
                feedbackMsg = null
                depositPage = DepositSubPage.BINANCE
            },
            onVerified = { loadOverview() },
            onOpenSupport = onOpenSupport,
        )
        return
    }

    // Separate Mobile Banking (bKash & Nagad) Deposit Sub-Page (no expiry window)
    if (depositPage == DepositSubPage.MOBILE_BANKING) {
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

    // Dedicated Binance Pay Deposit Sub-Page
    if (depositPage == DepositSubPage.BINANCE) {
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
                        depositPage = DepositSubPage.CRYPTO_INSTANT
                        errorMsg = null
                        feedbackMsg = null
                    },
                    modifier = Modifier.testTag("adv_binance_back_btn"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                DepositMethodAvatar(
                    logoUrl = binanceLogoUrl.ifBlank { state.config.depositLogoBinanceUrl.ifBlank { gw.depositLogoBinanceUrl } },
                    fallbackText = "BNB",
                    badgeColor = Color(0xFFF0B90B),
                    sizeDp = 38.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "Binance Pay" else "Binance Pay",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isBn) "ইনস্ট্যান্ট + নো ফি • শুধুমাত্র USDT" else "Instant • No Fee • USDT ONLY",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (dark) Color(0xFFF0B90B) else Color(0xFF8A6500),
                    )
                }
                MpSoftTagChip(
                    if (binanceEnabled && gw.binanceConfigured) (if (isBn) "চালু" else "Available") else (if (isBn) "বন্ধ" else "Unavailable"),
                    if (binanceEnabled && gw.binanceConfigured) MpDeepEmerald else AmberGold,
                )
            }

            // Explicit USDT ONLY warning banner
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = RoseError.copy(alpha = if (dark) 0.18f else 0.10f),
                border = BorderStroke(1.dp, RoseError.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = RoseError, modifier = Modifier.size(20.dp))
                    Text(
                        text = if (isBn) {
                            "শুধুমাত্র USDT পাঠান (USDT ONLY)! অন্য কোনো কয়েন পাঠালে ভেরিফাই করা যাবে না। Binance Pay তে কোনো ফি কাটা হয় না।"
                        } else {
                            "Send USDT ONLY via Binance Pay! Other coins cannot be verified. Zero processing fee ($0.00 fee)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = cardContentColor,
                    )
                }
            }

            if (!binanceEnabled || !gw.binanceConfigured) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AmberGold.copy(alpha = 0.14f),
                    contentColor = cardContentColor,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (isBn) "Binance Pay এখন সাময়িকভাবে বন্ধ আছে। ম্যানুয়াল ডিপোজিটের জন্য সাপোর্টে যোগাযোগ করুন।" else "Binance Pay is temporarily unavailable. Contact support for manual deposit.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cardContentColor,
                        )
                    }
                }
            }

            // Personal Pay ID Card (clean standard style)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardColor,
                contentColor = cardContentColor,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (isBn) "Binance Pay ID (ম্যানুয়াল ট্রান্সফার)" else "Binance Pay ID (Send USDT here)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = gw.binancePayId,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald,
                            )
                        }
                        Surface(
                            onClick = {
                                clipboard.setText(AnnotatedString(gw.binancePayId))
                                idCopied = true
                            },
                            shape = CircleShape,
                            color = MpDeepEmerald,
                            modifier = Modifier.height(48.dp).testTag("adv_copy_binance_id_btn"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    if (idCopied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                    contentDescription = "Copy Binance Pay ID",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    if (idCopied) (if (isBn) "কপি হয়েছে" else "Copied") else (if (isBn) "কপি" else "Copy"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                    Text(
                        text = if (isBn) {
                            "১. উপরের Binance Pay ID তে ঠিক যত USDT পাঠাতে চান সেন্ড করুন।\n২. নিচে সঠিক পরিমাণ ও Binance Pay Order ID দিন।\n৩. 'যাচাই করুন' চাপলে পেমেন্ট যাচাই হয়ে ব্যালেন্স যোগ হবে।"
                        } else {
                            "1. Send exact USDT to the Binance Pay ID above.\n2. Enter the exact amount and paste your Binance Pay Order ID below.\n3. Tap Verify — duplicate Order IDs are blocked automatically."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = cardColor,
                contentColor = cardContentColor,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SoftTextField(
                        value = amountText,
                        onValueChange = { raw -> amountText = raw.filter { it.isDigit() || it == '.' }.take(8) },
                        label = if (isBn) "পাঠানো সঠিক পরিমাণ (USDT)" else "Exact Amount Sent (USDT)",
                        placeholder = "1.00",
                        singleLine = true,
                        testTag = "adv_binance_amount_input",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("0.10", "1", "5", "10").forEach { preset ->
                            val active = amountText == preset || (preset == "1" && amountText == "1.00")
                            Surface(
                                onClick = { amountText = preset },
                                shape = CircleShape,
                                color = if (active) MpDeepEmerald else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.height(48.dp).testTag("adv_binance_preset_$preset"),
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                                    Text(
                                        text = "$preset USDT",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    // Estimated Receive preview (Zero fee)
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
                                text = if (isBn) "আপনি পাবেন (কোনো ফি নেই)" else "Est. You Receive ($0 Fee)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "$${String.format(Locale.US, "%.2f", parsedAmount)} USD",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald,
                            )
                        }
                    }

                    SoftTextField(
                        value = binanceOrderId,
                        onValueChange = { binanceOrderId = it.trim().take(64) },
                        label = if (isBn) "Binance Pay Order ID *" else "Binance Pay Order ID *",
                        placeholder = if (isBn) "ট্রান্সফার হিস্টোরি থেকে কপি করুন" else "Paste Order ID from Binance history",
                        singleLine = true,
                        testTag = "adv_binance_order_id_input",
                        modifier = Modifier.fillMaxWidth(),
                    )

                    feedbackMsg?.let { msg ->
                        Surface(shape = RoundedCornerShape(12.dp), color = MpDeepEmerald.copy(alpha = 0.13f), modifier = Modifier.fillMaxWidth()) {
                            Text(msg, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall, color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    errorMsg?.let { msg ->
                        Surface(shape = RoundedCornerShape(12.dp), color = RoseError.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                            Text(msg, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall, color = RoseError, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Button(
                        onClick = {
                            if (parsedAmount < effBinanceMinUsd) {
                                errorMsg = if (isBn) "সর্বনিম্ন ডিপোজিট $${String.format(Locale.US, "%.2f", effBinanceMinUsd)} USD" else "Minimum deposit is $${String.format(Locale.US, "%.2f", effBinanceMinUsd)} USD"
                                return@Button
                            }
                            if (binanceOrderId.trim().length < 6) {
                                errorMsg = if (isBn) "সঠিক Binance Pay Order ID দিন।" else "Enter a valid Binance Pay Order ID."
                                return@Button
                            }
                            submitting = true
                            errorMsg = null
                            feedbackMsg = null
                            scope.launch {
                                BackendApiClient.post(
                                    "/api/marketplace/deposit/binance-verify",
                                    JSONObject()
                                        .put("amountUsd", parsedAmount)
                                        .put("orderId", binanceOrderId.trim()),
                                ).onSuccess { resp ->
                                    if (!resp.optBoolean("ok", false)) {
                                        errorMsg = resp.optString("error").ifBlank {
                                            if (isBn) "পেমেন্টটি এখন যাচাই করা যায়নি। আপনার Order ID ও পরিমাণ মিলিয়ে আবার চেষ্টা করুন।"
                                            else "Could not verify right now. Please check your Order ID and USDT amount and try again."
                                        }
                                    } else {
                                        val credited = resp.optDouble("amountUsd", parsedAmount)
                                        feedbackMsg = if (isBn) {
                                            "পেমেন্ট যাচাই হয়েছে! ${formatUsd(credited, 2)} আপনার ওয়ালেটে যোগ হয়েছে।"
                                        } else {
                                            "Payment verified! ${formatUsd(credited, 2)} credited to your wallet."
                                        }
                                        binanceOrderId = ""
                                        loadOverview()
                                    }
                                }.onFailure {
                                    errorMsg = it.message ?: if (isBn) {
                                        "পেমেন্টটি এখন যাচাই করা যায়নি। অনুগ্রহ করে একটু পর আবার চেষ্টা করুন।"
                                    } else {
                                        "Could not verify right now. Please try again shortly."
                                    }
                                }
                                submitting = false
                            }
                        },
                        enabled = !submitting && binanceEnabled && gw.binanceConfigured && parsedAmount >= effBinanceMinUsd && binanceOrderId.trim().length >= 6,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("adv_binance_submit_btn"),
                    ) {
                        if (submitting) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBn) "Binance পেমেন্ট যাচাই করুন" else "Verify Binance Payment", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        return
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
                    text = if (isBn) "অ্যাডভার্টাইজার ওয়ালেট" else "Advertiser Wallet",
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

        // Shield Separation Notice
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
                        if (isBn) "Leaves ওয়ালেট থেকে আলাদা" else "Separate from Leaves Wallet",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        if (isBn) "ডিপোজিট করা অর্থ উইথড্র করা যায় না ও Leaves এখানে ব্যবহার করা যায় না।" else "Deposited funds cannot be withdrawn and Leaves cannot be used here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Single unified Deposit button -> Crypto (Instant) flow (Amount -> Suggested Methods)
        Button(
            onClick = {
                errorMsg = null
                feedbackMsg = null
                activeCryptApiDeposit = null
                depositPage = DepositSubPage.CRYPTO_INSTANT
            },
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald, contentColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("adv_open_deposit_btn"),
        ) {
            Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isBn) "ডিপোজিট করুন • Crypto (Instant)" else "Deposit • Crypto (Instant)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }

        // Separate Mobile Banking (bKash / Nagad) Deposit Card
        val bkashOn = state.config.depositBkashEnabled && gw.depositBkashEnabled
        val nagadOn = state.config.depositNagadEnabled && gw.depositNagadEnabled
        if (bkashOn || nagadOn) {
            Surface(
                onClick = {
                    errorMsg = null
                    feedbackMsg = null
                    activeMfsRequest = null
                    depositPage = DepositSubPage.MOBILE_BANKING
                },
                shape = RoundedCornerShape(18.dp),
                color = cardColor,
                contentColor = cardContentColor,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, Color(0xFFE2136E).copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().testTag("adv_open_mfs_deposit_btn"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFE2136E).copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.PhoneAndroid, contentDescription = "Mobile Banking", tint = Color(0xFFE2136E), modifier = Modifier.size(22.dp))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = if (isBn) "মোবাইল ব্যাংকিং (bKash / Nagad)" else "Mobile Banking (bKash / Nagad)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (isBn) "নো ফি • সর্বনিম্ন ডিপোজিট • ইনস্ট্যান্ট" else "No Fee • Lowest Deposit • Instant",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (dark) Color(0xFFFF6CA8) else Color(0xFFE2136E),
                        )
                    }
                    MpSoftTagChip(if (isBn) "BDT" else "BDT", Color(0xFFE2136E))
                }
            }
        }

        androidx.compose.material3.TextButton(
            onClick = onOpenSupport,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("deposit_manual_support_btn"),
        ) {
            Text(
                text = if (isBn) {
                    "ডিপোজিট মেথড পাওয়া যাচ্ছে না? ম্যানুয়াল ডিপোজিটের জন্য সাপোর্টে যোগাযোগ করুন।"
                } else {
                    "Deposit method unavailable? Contact support for manual."
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        if (loading && overview == null) {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MpDeepEmerald)
            }
        }

        // Mobile Banking (bKash / Nagad) Deposit Requests — NO expiry timer!
        if (mfsRequests.isNotEmpty()) {
            Text(
                if (isBn) "bKash / Nagad ডিপোজিট অনুরোধ" else "bKash / Nagad Requests",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            mfsRequests.take(10).forEach { req ->
                val isBkash = req.provider == "BKASH"
                val brand = if (isBkash) "bKash" else "Nagad"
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
                        depositPage = DepositSubPage.MOBILE_BANKING
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = cardColor,
                    contentColor = cardContentColor,
                    border = BorderStroke(1.dp, stColor.copy(alpha = 0.40f)),
                    modifier = Modifier.fillMaxWidth().testTag("adv_mfs_request_${req.id}"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "$brand • ৳${String.format(Locale.US, "%.2f", req.amountBdt)} (${formatUsd(req.amountUsd, 2)})",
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
        }

        // Deposit History (User App shows pending crypto sessions with live countdown timer)
        val deposits = overview?.deposits.orEmpty()
        if (deposits.isNotEmpty()) {
            Text(if (isBn) "ডিপোজিট ইতিহাস" else "Deposit History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            deposits.take(10).forEach { dep ->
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
                            depositPage = DepositSubPage.CRYPTO_INSTANT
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
                                    dep.provider == "EPS" -> "৳${String.format(Locale.US, "%.2f", dep.amountBdt)} • ${dep.id.takeLast(10)}"
                                    dep.isCryptApi && reopenable -> if (isBn) "ট্যাপ করে QR দেখুন • ${dep.id.takeLast(8)}" else "Tap to view QR • ${dep.id.takeLast(8)}"
                                    dep.isCryptApi && isExpired -> if (isBn) "সেশনের সময় শেষ • ${dep.id.takeLast(8)}" else "Session expired • ${dep.id.takeLast(8)}"
                                    dep.isCryptApi -> "${if (dep.provider == "CRYPTAPI_LTC") "LTC" else "USDT"} • ${dep.gatewayTxId.ifBlank { dep.id }.take(12)}"
                                    else -> "${dep.currency} • Order: ${dep.gatewayTxId.ifBlank { dep.id.takeLast(10) }}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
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
                                            text = (if (isBn) "সময় বাকি " else "Expires in ") + formatCountdownMmSs(expMs, nowMs),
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
