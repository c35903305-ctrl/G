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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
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
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale

private enum class DepositSubPage {
    NONE,
    EPS,
    BINANCE,
    CRYPTAPI,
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
    var amountText by remember { mutableStateOf("1.00") }
    var binanceOrderId by remember { mutableStateOf("") }

    fun loadOverview() {
        loading = true
        errorMsg = null
        scope.launch {
            fetchMarketplaceOverview()
                .onSuccess { overview = it }
                .onFailure { errorMsg = it.message ?: "Failed to load wallet" }
            loading = false
        }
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
        errorMsg = null
        feedbackMsg = null
    }

    val wallet = overview?.wallet ?: MarketplaceWallet()
    val gw = overview?.gateways ?: MarketplaceGateways(usdToBdtRate = state.usdtToBdtRate)
    val epsEnabled = state.config.depositEpsEnabled && gw.epsEnabled
    val binanceEnabled = state.config.depositBinanceEnabled && gw.binanceEnabled
    val bep20Enabled = state.config.depositCryptApiBep20Enabled && gw.cryptApiBep20Enabled
    val polygonEnabled = state.config.depositCryptApiPolygonEnabled && gw.cryptApiPolygonEnabled
    val erc20Enabled = state.config.depositCryptApiErc20Enabled && gw.cryptApiErc20Enabled
    val cryptApiAnyEnabled = bep20Enabled || polygonEnabled || erc20Enabled
    val cryptApiAnyConfigured = (bep20Enabled && gw.cryptApiBep20Configured) ||
        (polygonEnabled && gw.cryptApiPolygonConfigured) ||
        (erc20Enabled && gw.cryptApiErc20Configured)
    val usdRate = if (gw.usdToBdtRate > 1.0) gw.usdToBdtRate else state.usdtToBdtRate
    val parsedAmount = amountText.trim().toDoubleOrNull() ?: 0.0
    val previewBdt = parsedAmount * usdRate
    val cardColor = if (dark) Color(0xFF1D2824) else Color.White

    // Dedicated CryptAPI USDT Auto Deposit Sub-Page
    if (depositPage == DepositSubPage.CRYPTAPI) {
        AdvertiserCryptApiPage(
            gateways = gw,
            bep20FlagEnabled = state.config.depositCryptApiBep20Enabled,
            polygonFlagEnabled = state.config.depositCryptApiPolygonEnabled,
            erc20FlagEnabled = state.config.depositCryptApiErc20Enabled,
            initialDeposit = activeCryptApiDeposit,
            isBn = isBn,
            onBack = {
                depositPage = DepositSubPage.NONE
                activeCryptApiDeposit = null
                loadOverview()
            },
            onVerified = { loadOverview() },
            onOpenSupport = onOpenSupport,
        )
        return
    }

    // Dedicated EPS Pay Deposit Sub-Page
    if (depositPage == DepositSubPage.EPS) {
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
            ) {
                IconButton(
                    onClick = {
                        depositPage = DepositSubPage.NONE
                        errorMsg = null
                        feedbackMsg = null
                    },
                    modifier = Modifier.testTag("adv_eps_back_btn"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "EPS Pay ডিপোজিট" else "EPS Pay Deposit",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isBn) "BDT পেমেন্ট গেটওয়ে" else "Pay securely in BDT",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MpSoftTagChip(
                    if (epsEnabled && gw.epsConfigured) (if (isBn) "চালু" else "Available") else (if (isBn) "বন্ধ" else "Unavailable"),
                    if (epsEnabled && gw.epsConfigured) MpDeepEmerald else AmberGold,
                )
            }

            if (!epsEnabled || !gw.epsConfigured) {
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
                            text = if (isBn) "EPS Pay এখন সাময়িকভাবে বন্ধ আছে। ম্যানুয়াল ডিপোজিটের জন্য সাপোর্টে যোগাযোগ করুন।" else "EPS Pay is temporarily unavailable. Contact support for manual deposit.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cardContentColor,
                        )
                    }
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
                    Text(
                        text = if (isBn) "ডিপোজিট পরিমাণ (সর্বনিম্ন $${String.format(Locale.US, "%.2f", gw.minDepositUsd)})" else "Deposit Amount (Min $${String.format(Locale.US, "%.2f", gw.minDepositUsd)})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    SoftTextField(
                        value = amountText,
                        onValueChange = { raw -> amountText = raw.filter { it.isDigit() || it == '.' }.take(8) },
                        label = if (isBn) "পরিমাণ (USD)" else "Amount (USD)",
                        placeholder = "1.00",
                        singleLine = true,
                        testTag = "adv_eps_amount_input",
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
                                modifier = Modifier.height(48.dp).testTag("adv_eps_preset_$preset"),
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                                    Text(
                                        text = "$$preset",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MpDeepEmerald.copy(alpha = if (dark) 0.22f else 0.08f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (isBn) "পরিশোধযোগ্য আনুমানিক BDT" else "Estimated Payable BDT",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "৳${String.format(Locale.US, "%.2f", previewBdt)}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald,
                            )
                            Text(
                                text = "1 USD = ৳${String.format(Locale.US, "%.2f", usdRate)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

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
                            if (parsedAmount < gw.minDepositUsd) {
                                errorMsg = if (isBn) "সর্বনিম্ন ডিপোজিট $${String.format(Locale.US, "%.2f", gw.minDepositUsd)} USD" else "Minimum deposit is $${String.format(Locale.US, "%.2f", gw.minDepositUsd)} USD"
                                return@Button
                            }
                            submitting = true
                            errorMsg = null
                            feedbackMsg = null
                            scope.launch {
                                BackendApiClient.post(
                                    "/api/marketplace/deposit/init",
                                    JSONObject().put("provider", "EPS").put("amountUsd", parsedAmount),
                                ).onSuccess { resp ->
                                    if (!resp.optBoolean("ok", false)) {
                                        errorMsg = resp.optString("error").ifBlank { "EPS Pay is currently unavailable." }
                                    } else {
                                        val checkoutUrl = resp.optString("checkoutUrl").trim()
                                        val orderId = resp.optString("orderId")
                                        if (checkoutUrl.isNotBlank()) {
                                            openExternalUrl(context, checkoutUrl)
                                            feedbackMsg = if (isBn) "পেমেন্ট পেজ খোলা হয়েছে (অর্ডার: $orderId)" else "Checkout opened (Order: $orderId). Balance updates after verification."
                                        }
                                        loadOverview()
                                    }
                                }.onFailure { errorMsg = it.message ?: "Deposit init failed" }
                                submitting = false
                            }
                        },
                        enabled = !submitting && epsEnabled && gw.epsConfigured && parsedAmount >= gw.minDepositUsd,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("adv_eps_submit_btn"),
                    ) {
                        if (submitting) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBn) "EPS Pay দিয়ে এগিয়ে যান" else "Continue to EPS Pay", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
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
            ) {
                IconButton(
                    onClick = {
                        depositPage = DepositSubPage.NONE
                        errorMsg = null
                        feedbackMsg = null
                    },
                    modifier = Modifier.testTag("adv_binance_back_btn"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "Binance Pay ডিপোজিট" else "Binance Pay Deposit",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isBn) "Pay ID তে USDT সেন্ড করে যাচাই করুন" else "Send USDT to Pay ID & verify",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MpSoftTagChip(
                    if (binanceEnabled && gw.binanceConfigured) (if (isBn) "চালু" else "Available") else (if (isBn) "বন্ধ" else "Unavailable"),
                    if (binanceEnabled && gw.binanceConfigured) MpDeepEmerald else AmberGold,
                )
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

            // Personal Pay ID Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MpDeepEmerald.copy(alpha = if (dark) 0.24f else 0.08f),
                border = BorderStroke(1.2.dp, MpDeepEmerald.copy(alpha = 0.45f)),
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
                                        text = "$$preset",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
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
                            if (parsedAmount < gw.minDepositUsd) {
                                errorMsg = if (isBn) "সর্বনিম্ন ডিপোজিট $${String.format(Locale.US, "%.2f", gw.minDepositUsd)} USD" else "Minimum deposit is $${String.format(Locale.US, "%.2f", gw.minDepositUsd)} USD"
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
                                        errorMsg = "could not verify please contact support"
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
                                }.onFailure { errorMsg = "could not verify please contact support" }
                                submitting = false
                            }
                        },
                        enabled = !submitting && binanceEnabled && gw.binanceConfigured && parsedAmount >= gw.minDepositUsd && binanceOrderId.trim().length >= 6,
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

        // Two Dedicated Deposit Method Cards (each opens its own Deposit Page)
        Text(
            text = if (isBn) "ডিপোজিট মাধ্যম নির্বাচন করুন" else "Choose Deposit Method",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )

        if (epsEnabled) {
            DepositMethodCard(
                title = "EPS Pay",
                subtitle = if (isBn) "BDT পেমেন্ট গেটওয়ে • সর্বনিম্ন $${String.format(Locale.US, "%.2f", gw.minDepositUsd)}" else "BDT Payment Gateway • Min $${String.format(Locale.US, "%.2f", gw.minDepositUsd)}",
                icon = Icons.Filled.AccountBalance,
                configured = gw.epsConfigured,
                isBn = isBn,
                onClick = {
                    errorMsg = null
                    feedbackMsg = null
                    depositPage = DepositSubPage.EPS
                },
                testTag = "adv_open_eps_page_card",
            )
        }

        if (binanceEnabled) {
            DepositMethodCard(
                title = "Binance Pay",
                subtitle = if (isBn) "Pay ID ট্রান্সফার (USDT) • সর্বনিম্ন $${String.format(Locale.US, "%.2f", gw.minDepositUsd)}" else "Manual Pay ID Transfer (USDT) • Min $${String.format(Locale.US, "%.2f", gw.minDepositUsd)}",
                icon = Icons.Filled.CurrencyBitcoin,
                configured = gw.binanceConfigured,
                isBn = isBn,
                onClick = {
                    errorMsg = null
                    feedbackMsg = null
                    idCopied = false
                    depositPage = DepositSubPage.BINANCE
                },
                testTag = "adv_open_binance_page_card",
            )
        }

        if (cryptApiAnyEnabled) {
            DepositMethodCard(
                title = if (isBn) "Crypto USDT (অটো)" else "Crypto USDT (Auto)",
                subtitle = if (isBn) "BEP20 • Polygon • ERC20 • তাৎক্ষণিক অটো ভেরিফাই" else "BEP20 • Polygon • ERC20 • Auto Verify",
                icon = Icons.Filled.CurrencyBitcoin,
                configured = cryptApiAnyConfigured,
                isBn = isBn,
                onClick = {
                    errorMsg = null
                    feedbackMsg = null
                    activeCryptApiDeposit = null
                    depositPage = DepositSubPage.CRYPTAPI
                },
                testTag = "adv_open_cryptapi_page_card",
            )
        }

        if (!epsEnabled && !binanceEnabled && !cryptApiAnyEnabled) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cardColor,
                contentColor = cardContentColor,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth().testTag("deposit_all_disabled_card"),
            ) {
                Text(
                    text = if (isBn) {
                        "এই মুহূর্তে কোনো অনলাইন ডিপোজিট মাধ্যম চালু নেই। ম্যানুয়াল ডিপোজিটের জন্য সাপোর্টে যোগাযোগ করুন।"
                    } else {
                        "No online deposit methods are currently enabled. Contact support for manual deposit."
                    },
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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

        // Deposit History
        val deposits = overview?.deposits.orEmpty()
        if (deposits.isNotEmpty()) {
            Text(if (isBn) "ডিপোজিট ইতিহাস" else "Deposit History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            deposits.take(10).forEach { dep ->
                val reopenable = dep.isCryptApi && dep.addressIn.isNotBlank() && dep.status != "VERIFIED"
                Surface(
                    onClick = {
                        if (reopenable) {
                            activeCryptApiDeposit = dep
                            depositPage = DepositSubPage.CRYPTAPI
                        }
                    },
                    enabled = reopenable,
                    shape = RoundedCornerShape(16.dp),
                    color = cardColor,
                    contentColor = cardContentColor,
                    border = BorderStroke(
                        1.dp,
                        if (reopenable) MpDeepEmerald.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("adv_deposit_item_${dep.id}"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${dep.displayProvider()} • ${formatUsd(dep.amountUsd, 2)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = when {
                                    dep.provider == "EPS" -> "৳${String.format(Locale.US, "%.2f", dep.amountBdt)} • ${dep.id.takeLast(10)}"
                                    dep.isCryptApi && reopenable -> if (isBn) "ট্যাপ করে QR দেখুন • ${dep.id.takeLast(8)}" else "Tap to view QR • ${dep.id.takeLast(8)}"
                                    dep.isCryptApi -> "USDT • ${dep.gatewayTxId.ifBlank { dep.id }.take(12)}"
                                    else -> "${dep.currency} • Order: ${dep.gatewayTxId.ifBlank { dep.id.takeLast(10) }}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        MpSoftTagChip(marketplaceStatusLabel(dep.status, isBn), marketplaceStatusColor(dep.status))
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

@Composable
private fun DepositMethodCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    configured: Boolean,
    isBn: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val dark = isAppDarkTheme()
    val accent = mpAccentText(dark)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        color = if (dark) Color(0xFF1D2824) else Color.White,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MpDeepEmerald.copy(alpha = if (dark) 0.25f else 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(24.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    MpSoftTagChip(
                        if (configured) (if (isBn) "চালু" else "Available") else (if (isBn) "বন্ধ" else "Unavailable"),
                        if (configured) MpDeepEmerald else AmberGold,
                    )
                }
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Open", tint = accent)
        }
    }
}
