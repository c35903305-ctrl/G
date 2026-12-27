package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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

@Composable
fun AdvertiserWalletScreen(
    state: MainUiState,
    onRefreshRate: () -> Unit,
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

    var selectedProvider by remember { mutableStateOf("BINANCE_PAY") }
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

    LaunchedEffect(Unit) { loadOverview() }

    val wallet = overview?.wallet ?: MarketplaceWallet()
    val gw = overview?.gateways ?: MarketplaceGateways(usdToBdtRate = state.usdtToBdtRate)
    val usdRate = if (gw.usdToBdtRate > 1.0) gw.usdToBdtRate else state.usdtToBdtRate
    val parsedAmount = amountText.trim().toDoubleOrNull() ?: 0.0
    val previewBdt = parsedAmount * usdRate
    val isEps = selectedProvider == "EPS"
    val selectedConfigured = if (isEps) gw.epsConfigured else gw.binanceConfigured
    val cardColor = if (dark) Color(0xFF1D2824) else Color.White

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header matching Panel 6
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
                    text = if (isBn) "আপনার ক্যাম্পেইন ফান্ড পরিচালনা করুন" else "Manage your campaign funds",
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
                Icon(Icons.Filled.Refresh, contentDescription = strings.refresh, tint = MpDeepEmerald)
            }
        }

        // Exact matching Deep Emerald Hero Card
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
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier.size(36.dp).clip(CircleShape).background(MpDeepEmerald.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = MpDeepEmerald, modifier = Modifier.size(20.dp))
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

        // Deposit Funds Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = cardColor,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isBn) "ডিপোজিট করুন (সর্বনিম্ন $0.10)" else "Deposit Funds (Min $0.10)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GatewaySelectCard(
                        title = "EPS Pay",
                        subtitle = if (isBn) "BDT পেমেন্ট" else "BDT Payment",
                        icon = Icons.Filled.AccountBalance,
                        selected = isEps,
                        configured = gw.epsConfigured,
                        isBn = isBn,
                        onClick = {
                            selectedProvider = "EPS"
                            errorMsg = null
                            feedbackMsg = null
                        },
                        modifier = Modifier.weight(1f).testTag("adv_gw_eps"),
                    )
                    GatewaySelectCard(
                        title = "Binance Pay",
                        subtitle = if (isBn) "Pay ID ট্রান্সফার" else "Manual ID Transfer",
                        icon = Icons.Filled.CurrencyBitcoin,
                        selected = !isEps,
                        configured = gw.binanceConfigured,
                        isBn = isBn,
                        onClick = {
                            selectedProvider = "BINANCE_PAY"
                            errorMsg = null
                            feedbackMsg = null
                        },
                        modifier = Modifier.weight(1f).testTag("adv_gw_binance"),
                    )
                }

                if (!selectedConfigured) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AmberGold.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (isBn) {
                                    "${if (isEps) "EPS Pay" else "Binance Pay"} এর API Key এখনো সার্ভারে যোগ করা হয়নি।"
                                } else {
                                    "${if (isEps) "EPS Pay" else "Binance Pay"} API keys are not configured on the Worker yet."
                                },
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }

                // Manual Binance Personal Pay ID Card
                if (!isEps) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MpDeepEmerald.copy(alpha = if (dark) 0.24f else 0.08f),
                        border = BorderStroke(1.dp, MpDeepEmerald.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                        modifier = Modifier.padding(horizontal = 14.dp),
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
                                    "১. উপরের Binance Pay ID তে ঠিক যত USD/USDT পাঠাতে চান সেন্ড করুন।\n২. নিচে সঠিক পরিমাণ ও Binance Pay Order ID দিন।\n৩. 'যাচাই করুন' চাপলে সার্ভার সরাসরি Binance থেকে Read-Only যাচাই করবে (একই Order ID বারবার ব্যবহার হবে না)।"
                                } else {
                                    "1. Send exact USDT to the Binance Pay ID above.\n2. Enter the exact amount and paste your Binance Pay Order ID below.\n3. Tap Verify — server checks Binance read-only & blocks duplicate Order IDs."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                SoftTextField(
                    value = amountText,
                    onValueChange = { raw -> amountText = raw.filter { it.isDigit() || it == '.' }.take(8) },
                    label = if (isEps) (if (isBn) "ডিপোজিট পরিমাণ (USD)" else "Deposit Amount (USD)") else (if (isBn) "পাঠানো সঠিক পরিমাণ (USDT)" else "Exact Amount Sent (USDT)"),
                    placeholder = "1.00",
                    singleLine = true,
                    testTag = "adv_deposit_amount_input",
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
                            modifier = Modifier.height(48.dp).testTag("adv_preset_$preset"),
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

                if (!isEps) {
                    SoftTextField(
                        value = binanceOrderId,
                        onValueChange = { binanceOrderId = it.trim().take(64) },
                        label = if (isBn) "Binance Pay Order ID *" else "Binance Pay Order ID *",
                        placeholder = if (isBn) "ট্রান্সফার হিস্টোরি থেকে কপি করুন" else "Paste Order ID from Binance history",
                        singleLine = true,
                        testTag = "adv_binance_order_id_input",
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text(
                        text = if (isBn) {
                            "পরিশোধযোগ্য আনুমানিক BDT: ৳${String.format(Locale.US, "%.2f", previewBdt)} (রেট: ৳${String.format(Locale.US, "%.2f", usdRate)}/USD)"
                        } else {
                            "Estimated BDT: ৳${String.format(Locale.US, "%.2f", previewBdt)} (Rate: ৳${String.format(Locale.US, "%.2f", usdRate)}/USD)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald,
                    )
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
                        if (!isEps && binanceOrderId.trim().length < 6) {
                            errorMsg = if (isBn) "সঠিক Binance Pay Order ID দিন।" else "Enter a valid Binance Pay Order ID."
                            return@Button
                        }
                        submitting = true
                        errorMsg = null
                        feedbackMsg = null
                        scope.launch {
                            if (isEps) {
                                BackendApiClient.post(
                                    "/api/marketplace/deposit/init",
                                    JSONObject().put("provider", "EPS").put("amountUsd", parsedAmount),
                                ).onSuccess { resp ->
                                    if (!resp.optBoolean("ok", false)) {
                                        errorMsg = resp.optString("error").ifBlank { "EPS gateway awaiting live keys." }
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
                            } else {
                                BackendApiClient.post(
                                    "/api/marketplace/deposit/binance-verify",
                                    JSONObject()
                                        .put("amountUsd", parsedAmount)
                                        .put("orderId", binanceOrderId.trim()),
                                ).onSuccess { resp ->
                                    if (!resp.optBoolean("ok", false)) {
                                        errorMsg = resp.optString("error").ifBlank { "Could not verify Binance payment." }
                                    } else {
                                        val credited = resp.optDouble("amountUsd", parsedAmount)
                                        feedbackMsg = if (isBn) {
                                            "যাচাই সফল! ${formatUsd(credited, 2)} আপনার অ্যাডভার্টাইজার ওয়ালেটে যোগ হয়েছে।"
                                        } else {
                                            "Verified! ${formatUsd(credited, 2)} credited to your Advertiser Wallet."
                                        }
                                        binanceOrderId = ""
                                        loadOverview()
                                    }
                                }.onFailure { errorMsg = it.message ?: "Binance verification failed" }
                            }
                            submitting = false
                        }
                    },
                    enabled = !submitting && parsedAmount >= gw.minDepositUsd,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("adv_deposit_submit_btn"),
                ) {
                    if (submitting) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(if (isEps) Icons.Filled.Payments else Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isEps) {
                                if (isBn) "EPS Pay দিয়ে ডিপোজিট" else "Continue to Deposit"
                            } else {
                                if (isBn) "Binance পেমেন্ট যাচাই করুন" else "Verify Binance Payment"
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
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
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardColor,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${if (dep.provider == "EPS") "EPS Pay" else "Binance Pay"} • ${formatUsd(dep.amountUsd, 2)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (dep.provider == "EPS") {
                                    "৳${String.format(Locale.US, "%.2f", dep.amountBdt)} • ${dep.id.takeLast(10)}"
                                } else {
                                    "${dep.currency} • Order: ${dep.gatewayTxId.ifBlank { dep.id.takeLast(10) }}"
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
            Surface(shape = RoundedCornerShape(16.dp), color = cardColor, modifier = Modifier.fillMaxWidth()) {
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
private fun GatewaySelectCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    configured: Boolean,
    isBn: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isAppDarkTheme()
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MpDeepEmerald.copy(alpha = if (dark) 0.25f else 0.10f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(if (selected) 1.8.dp else 1.dp, if (selected) MpDeepEmerald else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Icon(icon, contentDescription = title, tint = if (selected) (if (dark) Color(0xFF86EFAC) else MpDeepEmerald) else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                Text(
                    text = if (configured) (if (isBn) "চালু" else "Live") else (if (isBn) "কী বাকি" else "Setup"),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (configured) (if (dark) Color(0xFF86EFAC) else MpDeepEmerald) else AmberGold,
                )
            }
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
