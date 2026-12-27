package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.LocalStrings
import com.example.data.remote.BackendApiClient
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SoftTextField
import com.example.ui.components.StatusChip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var overview by remember { mutableStateOf<MarketplaceOverview?>(null) }
    var loading by remember { mutableStateOf(true) }
    var submitting by remember { mutableStateOf(false) }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var selectedProvider by remember { mutableStateOf("EPS") }
    var amountText by remember { mutableStateOf("1.00") }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                SectionHeader(
                    title = if (isBn) "অ্যাডভার্টাইজার ওয়ালেট" else "Advertiser Wallet",
                    subtitle = if (isBn) "শুধু ক্যাম্পেইন ডিপোজিট ও এসক্রো (উইথড্র নেই)" else "USD escrow for campaigns only (No Leaves / No Withdraw)",
                )
            }
            IconButton(
                onClick = {
                    onRefreshRate()
                    loadOverview()
                },
                modifier = Modifier.testTag("adv_wallet_refresh_btn"),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = strings.refresh)
            }
        }

        // Strict USD Escrow Hero Card (Never mixes Leaves balance)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF0E3B2B), Color(0xFF155E75))))
                .padding(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isBn) "ব্যবহারযোগ্য ব্যালেন্স (USD)" else "Available Escrow Balance",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFD1FAE5),
                    )
                    Surface(shape = RoundedCornerShape(20.dp), color = Color.White.copy(alpha = 0.16f)) {
                        Text(
                            text = if (isBn) "ডিপোজিট ওনলি" else "Deposit Only",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }
                Text(
                    text = formatUsd(wallet.availableUsd, 2),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    text = "≈ ৳${String.format(Locale.US, "%.2f", wallet.availableUsd * usdRate)}  •  1 USD = ৳${String.format(Locale.US, "%.2f", usdRate)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE0F2FE),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WalletMiniStat(if (isBn) "সংরক্ষিত" else "Reserved", formatUsd(wallet.reservedUsd, 2), Modifier.weight(1f))
                    WalletMiniStat(if (isBn) "ফ্রোজেন (২৪ ঘ.)" else "Frozen (24h)", formatUsd(wallet.frozenUsd, 2), Modifier.weight(1f))
                    WalletMiniStat(if (isBn) "মোট খরচ" else "Spent", formatUsd(wallet.spentUsd, 2), Modifier.weight(1f))
                }
            }
        }

        // Security separation notice
        GlassCard(accentBorder = CyberCyan, elevation = 4.dp, contentPadding = PaddingValues(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(20.dp))
                Text(
                    text = if (isBn) {
                        "এই ওয়ালেট সম্পূর্ণ আলাদা। এখানে অর্জিত Leaves ব্যবহার করা যায় না এবং এখান থেকে উইথড্র করা যায় না।"
                    } else {
                        "Strictly separated from Leaves Wallet. Leaves cannot be spent here, and deposits cannot be withdrawn."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Deposit Card (EPS Pay & Binance Pay)
        GlassCard(elevation = 7.dp) {
            Text(
                text = if (isBn) "ডিপোজিট করুন (সর্বনিম্ন $0.10)" else "Deposit Funds (Min $0.10 USD)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GatewaySelectCard(
                    title = "EPS Pay",
                    subtitle = "BDT (বিকাশ/নগদ/কার্ড)",
                    icon = Icons.Filled.AccountBalance,
                    selected = isEps,
                    configured = gw.epsConfigured,
                    isBn = isBn,
                    onClick = { selectedProvider = "EPS" },
                    modifier = Modifier.weight(1f).testTag("adv_gw_eps"),
                )
                GatewaySelectCard(
                    title = "Binance Pay",
                    subtitle = "USDT Crypto",
                    icon = Icons.Filled.CurrencyBitcoin,
                    selected = !isEps,
                    configured = gw.binanceConfigured,
                    isBn = isBn,
                    onClick = { selectedProvider = "BINANCE_PAY" },
                    modifier = Modifier.weight(1f).testTag("adv_gw_binance"),
                )
            }

            if (!selectedConfigured) {
                Spacer(Modifier.height(10.dp))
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
                                "${if (isEps) "EPS Pay" else "Binance Pay"} এর লাইভ API Key এখনো সার্ভারে যোগ করা হয়নি। Key যোগ করলেই স্বয়ংক্রিয় যাচাই চালু হবে।"
                            } else {
                                "${if (isEps) "EPS Pay" else "Binance Pay"} live keys are not configured on the server yet. Live verification activates once added."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            SoftTextField(
                value = amountText,
                onValueChange = { raw ->
                    amountText = raw.filter { it.isDigit() || it == '.' }.take(8)
                },
                label = if (isBn) "ডিপোজিট পরিমাণ (USD)" else "Deposit Amount (USD)",
                placeholder = "1.00",
                singleLine = true,
                testTag = "adv_deposit_amount_input",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("0.10", "0.50", "1.00", "5.00", "10.00").forEach { preset ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (amountText == preset) ElectricEmerald else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { amountText = preset }
                            .testTag("adv_preset_$preset"),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text(
                                text = "$$preset",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (amountText == preset) Color.White else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (isBn) {
                    "পরিশোধযোগ্য আনুমানিক BDT: ৳${String.format(Locale.US, "%.2f", previewBdt)}  (রেট: ৳${String.format(Locale.US, "%.2f", usdRate)}/USD)"
                } else {
                    "Estimated BDT: ৳${String.format(Locale.US, "%.2f", previewBdt)}  (Rate: ৳${String.format(Locale.US, "%.2f", usdRate)}/USD)"
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )

            feedbackMsg?.let { msg ->
                Spacer(Modifier.height(8.dp))
                Text(msg, style = MaterialTheme.typography.bodySmall, color = ElectricEmerald, fontWeight = FontWeight.SemiBold)
            }
            errorMsg?.let { msg ->
                Spacer(Modifier.height(8.dp))
                Text(msg, style = MaterialTheme.typography.bodySmall, color = RoseError, fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(12.dp))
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
                            JSONObject()
                                .put("provider", selectedProvider)
                                .put("amountUsd", parsedAmount),
                        ).onSuccess { resp ->
                            if (!resp.optBoolean("ok", false)) {
                                errorMsg = resp.optString("error").ifBlank { "Gateway awaiting live API keys." }
                            } else {
                                val checkoutUrl = resp.optString("checkoutUrl").trim()
                                val orderId = resp.optString("orderId")
                                if (checkoutUrl.isNotBlank()) {
                                    openExternalUrl(context, checkoutUrl)
                                    feedbackMsg = if (isBn) "পেমেন্ট পেজ খোলা হয়েছে (অর্ডার: $orderId)" else "Checkout opened (Order: $orderId). Balance updates after server verification."
                                }
                                loadOverview()
                            }
                        }.onFailure {
                            errorMsg = it.message ?: "Deposit failed"
                        }
                        submitting = false
                    }
                },
                enabled = !submitting && parsedAmount >= gw.minDepositUsd,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("adv_deposit_submit_btn"),
            ) {
                if (submitting) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isBn) {
                            "${if (isEps) "EPS Pay" else "Binance Pay"} দিয়ে ডিপোজিট"
                        } else {
                            "Deposit via ${if (isEps) "EPS Pay" else "Binance Pay"}"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        if (loading && overview == null) {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ElectricEmerald)
            }
        }

        // Deposit History
        val deposits = overview?.deposits.orEmpty()
        if (deposits.isNotEmpty()) {
            SectionHeader(
                title = if (isBn) "ডিপোজিট ইতিহাস" else "Deposit History",
                subtitle = null,
            )
            deposits.take(10).forEach { dep ->
                GlassCard(elevation = 4.dp, contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${if (dep.provider == "EPS") "EPS Pay" else "Binance Pay"}  •  ${formatUsd(dep.amountUsd, 2)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "৳${String.format(Locale.US, "%.2f", dep.amountBdt)}  •  ${dep.id.takeLast(10)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        StatusChip(
                            text = marketplaceStatusLabel(dep.status, isBn),
                            color = marketplaceStatusColor(dep.status),
                        )
                    }
                }
            }
        }

        // Immutable Escrow Ledger
        SectionHeader(
            title = if (isBn) "এসক্রো লেনদেন লেজার" else "Advertiser Ledger",
            subtitle = if (isBn) "মোট ডিপোজিট: ${formatUsd(wallet.totalDepositedUsd, 2)}" else "Total Deposited: ${formatUsd(wallet.totalDepositedUsd, 2)}",
        )
        val ledger = overview?.ledger.orEmpty()
        if (ledger.isEmpty()) {
            GlassCard(elevation = 4.dp) {
                Text(
                    text = if (isBn) "এখনো কোনো লেনদেন নেই।" else "No advertiser transactions yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            ledger.forEach { item ->
                val isPositive = item.amountUsd >= 0.0
                GlassCard(elevation = 4.dp, contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.type.replace("_", " "),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            if (item.note.isNotBlank()) {
                                Text(
                                    text = item.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = (if (isPositive) "+" else "") + formatUsd(item.amountUsd, 2),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isPositive) ElectricEmerald else RoseError,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun WalletMiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.14f),
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFD1FAE5),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
            )
        }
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
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) ElectricEmerald.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) ElectricEmerald else Color.Transparent),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Icon(icon, contentDescription = title, tint = if (selected) ElectricEmerald else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                Text(
                    text = if (configured) (if (isBn) "চালু" else "Live") else (if (isBn) "কী বাকি" else "Setup"),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (configured) ElectricEmerald else AmberGold,
                )
            }
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
