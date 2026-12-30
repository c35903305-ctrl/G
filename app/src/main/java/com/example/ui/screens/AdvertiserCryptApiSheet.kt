package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppConfig
import com.example.data.remote.BackendApiClient
import com.example.ui.components.SoftTextField
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.RoseError
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.pow

private const val HARD_MIN_DEPOSIT_USD = 0.10

@Composable
fun AdvertiserCryptoInstantPage(
    gateways: MarketplaceGateways,
    config: AppConfig,
    initialDeposit: MarketplaceDeposit?,
    initialAmountText: String = "1.00",
    isBn: Boolean,
    onBack: () -> Unit,
    onSelectBinance: (amountText: String, minUsd: Double) -> Unit,
    onVerified: () -> Unit,
    onOpenSupport: () -> Unit,
) {
    val dark = isAppDarkTheme()
    val cardColor = if (dark) Color(0xFF1D2824) else Color.White
    val cardContentColor = MaterialTheme.colorScheme.onSurface
    val accentText = mpAccentText(dark)
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var networks by remember { mutableStateOf(defaultCryptApiNetworks(gateways, config)) }
    var binanceMinUsd by remember { mutableStateOf(max(HARD_MIN_DEPOSIT_USD, max(config.depositMinBinanceUsd, gateways.depositMinBinanceUsd))) }
    var loadingInfo by remember { mutableStateOf(false) }
    var amountText by remember { mutableStateOf(initialAmountText.ifBlank { "1.00" }) }
    var selectedKey by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var activeDeposit by remember(initialDeposit?.id) { mutableStateOf(initialDeposit) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var copiedAddr by remember { mutableStateOf(false) }
    var copiedAmount by remember { mutableStateOf(false) }
    var verifiedNotified by remember { mutableStateOf(false) }

    fun loadInfos() {
        loadingInfo = true
        scope.launch {
            BackendApiClient.post("/api/marketplace/deposit/cryptapi-info", JSONObject())
                .onSuccess { res ->
                    val bMin = res.optDouble("binanceMinUsd", binanceMinUsd)
                    if (bMin > 0.0) binanceMinUsd = max(HARD_MIN_DEPOSIT_USD, bMin)
                    val arr = res.optJSONArray("networks")
                    if (arr != null && arr.length() > 0) {
                        val parsed = mutableListOf<CryptApiNetworkInfo>()
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            val netKey = o.optString("network").uppercase()
                            val localFlag = when (netKey) {
                                "BEP20" -> config.depositCryptApiBep20Enabled
                                "POLYGON" -> config.depositCryptApiPolygonEnabled
                                "ERC20" -> config.depositCryptApiErc20Enabled
                                "LTC" -> config.depositCryptApiLtcEnabled
                                else -> true
                            }
                            val localMin = when (netKey) {
                                "BEP20" -> config.depositMinBep20Usd
                                "POLYGON" -> config.depositMinPolygonUsd
                                "ERC20" -> config.depositMinErc20Usd
                                "LTC" -> config.depositMinLtcUsd
                                else -> HARD_MIN_DEPOSIT_USD
                            }
                            val isStable = o.optBoolean("isStablecoin", netKey != "LTC")
                            val serverMinUsd = o.optDouble("minimumUsd", localMin)
                            val effMinUsd = max(HARD_MIN_DEPOSIT_USD, max(localMin, serverMinUsd))
                            parsed += CryptApiNetworkInfo(
                                network = netKey,
                                ticker = o.optString("ticker"),
                                provider = o.optString("provider"),
                                symbol = o.optString("symbol", if (isStable) "USDT" else netKey),
                                label = o.optString("label", if (netKey == "LTC") "Litecoin (LTC)" else "USDT ($netKey)"),
                                chainName = o.optString("chainName", netKey),
                                isStablecoin = isStable,
                                decimals = o.optInt("decimals", if (isStable) 4 else 8),
                                enabled = localFlag && o.optBoolean("enabled", true),
                                configured = o.optBoolean("configured", false),
                                priceUsd = o.optDouble("priceUsd", if (isStable) 1.0 else 80.0).coerceAtLeast(0.01),
                                minimumCoin = o.optDouble("minimumCoin", 0.0).coerceAtLeast(0.0),
                                minimumUsd = effMinUsd,
                                estimatedFeeUsd = o.optDouble("estimatedFeeUsd", 0.05).coerceAtLeast(0.0),
                                serviceFeePercent = o.optDouble("serviceFeePercent", 1.0).coerceIn(0.0, 5.0),
                                live = o.optBoolean("live", false),
                            )
                        }
                        if (parsed.isNotEmpty()) networks = parsed
                    }
                }
            loadingInfo = false
        }
    }

    fun checkDepositStatus(orderId: String, silent: Boolean = false) {
        if (!silent) checking = true
        scope.launch {
            BackendApiClient.post(
                "/api/marketplace/deposit/cryptapi-status",
                JSONObject().put("orderId", orderId),
            ).onSuccess { res ->
                val depObj = res.optJSONObject("deposit")
                if (depObj != null) {
                    val fresh = parseMarketplaceDeposit(depObj)
                    activeDeposit = fresh
                    if (fresh.status == "VERIFIED" && !verifiedNotified) {
                        verifiedNotified = true
                        onVerified()
                    }
                }
            }.onFailure {
                if (!silent) errorMsg = it.message ?: (if (isBn) "স্ট্যাটাস চেক করা যায়নি" else "Could not check status")
            }
            if (!silent) checking = false
        }
    }

    LaunchedEffect(Unit) {
        if (activeDeposit == null) loadInfos()
        else if (activeDeposit?.status != "VERIFIED") activeDeposit?.id?.let { checkDepositStatus(it, silent = true) }
    }

    val activeId = activeDeposit?.id
    val activeStatus = activeDeposit?.status
    LaunchedEffect(activeId, activeStatus) {
        if (!activeId.isNullOrBlank() && (activeStatus == "PENDING" || activeStatus == "DETECTED")) {
            while (true) {
                delay(12_000L)
                checkDepositStatus(activeId, silent = true)
            }
        }
    }

    BackHandler {
        if (activeDeposit != null && initialDeposit == null) {
            activeDeposit = null
            errorMsg = null
            copiedAddr = false
            copiedAmount = false
        } else {
            onBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = {
                    if (activeDeposit != null && initialDeposit == null) {
                        activeDeposit = null
                        errorMsg = null
                        copiedAddr = false
                        copiedAmount = false
                    } else {
                        onBack()
                    }
                },
                modifier = Modifier.testTag("adv_cryptapi_back_btn"),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isBn) "Crypto (Instant)" else "Crypto (Instant)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (activeDeposit != null) {
                        if (isBn) "ঠিক দেখানো পরিমাণটিই পাঠান" else "Send the exact amount shown below"
                    } else {
                        if (isBn) "পরিমাণ বসিয়ে উপযুক্ত মেথড বাছাই করুন" else "Enter amount & pick a suggested method"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MpSoftTagChip(
                text = if (activeDeposit != null) marketplaceStatusLabel(activeDeposit?.status.orEmpty(), isBn) else if (isBn) "ইনস্ট্যান্ট" else "Instant",
                color = if (activeDeposit != null) marketplaceStatusColor(activeDeposit?.status.orEmpty()) else MpDeepEmerald,
            )
        }

        // ACTIVE PAYMENT SCREEN (Exact Coin Amount + Copy Amount + QR + Address + Copy Address)
        val currentDep = activeDeposit
        if (currentDep != null) {
            val netLabel = currentDep.displayProvider()
            val coinSymbol = currentDep.currency.ifBlank { if (currentDep.provider.contains("LTC")) "LTC" else "USDT" }
            val coinDecimals = if (coinSymbol.equals("LTC", true)) 8 else 4
            val exactCoinStr = currentDep.expectedCoinStr.ifBlank {
                if (currentDep.expectedCoin > 0.0) String.format(Locale.US, "%.${coinDecimals}f", currentDep.expectedCoin)
                else String.format(Locale.US, "%.${coinDecimals}f", currentDep.requestedUsd)
            }
            val qrBitmap = remember(currentDep.qrCodeBase64) { decodeBase64Bitmap(currentDep.qrCodeBase64) }

            val (bannerColor, bannerIcon, bannerTitle, bannerBody) = when (currentDep.status) {
                "VERIFIED" -> StatusBannerSpec(
                    MpDeepEmerald,
                    Icons.Filled.CheckCircle,
                    if (isBn) "ডিপোজিট সফল ও ক্রেডিটেড!" else "Deposit Verified & Credited!",
                    if (isBn) "${formatUsd(currentDep.amountUsd, 2)} নেট আপনার অ্যাডভার্টাইজার ওয়ালেটে যোগ হয়েছে।" else "${formatUsd(currentDep.amountUsd, 2)} net has been added to your Advertiser Wallet.",
                )
                "DETECTED" -> StatusBannerSpec(
                    CyberCyan,
                    Icons.Filled.CurrencyExchange,
                    if (isBn) "পেমেন্ট শনাক্ত হয়েছে!" else "Payment Detected!",
                    if (isBn) "ব্লকচেইন কনফার্মেশন চলছে (${currentDep.confirmations}). কনফার্ম হলেই ব্যালেন্স যোগ হবে।" else "Waiting for blockchain confirmations (${currentDep.confirmations}). Funds will credit automatically.",
                )
                else -> StatusBannerSpec(
                    AmberGold,
                    Icons.Filled.Info,
                    if (isBn) "পেমেন্টের অপেক্ষায়" else "Awaiting Exact Payment",
                    if (isBn) "নিচের ঠিক পরিমাণ ও অ্যাড্রেসে পাঠান। অ্যাপ বন্ধ রাখলেও কনফার্ম হলেই অটো যোগ হবে।" else "Send the exact amount to the address below. Credits automatically after confirmation.",
                )
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = bannerColor.copy(alpha = if (dark) 0.18f else 0.11f),
                border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().testTag("adv_cryptapi_status_banner"),
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(bannerIcon, contentDescription = null, tint = bannerColor, modifier = Modifier.size(26.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(bannerTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cardContentColor)
                        Text(bannerBody, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (currentDep.status != "VERIFIED") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = RoseError.copy(alpha = if (dark) 0.18f else 0.10f),
                    border = BorderStroke(1.dp, RoseError.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = RoseError, modifier = Modifier.size(20.dp))
                        Text(
                            text = if (isBn) {
                                "শুধুমাত্র $netLabel নেটওয়ার্কে ঠিক $exactCoinStr $coinSymbol পাঠান! ভুল নেটওয়ার্ক বা কম পরিমাণ পাঠালে সমস্যা হতে পারে।"
                            } else {
                                "Send ONLY $netLabel and send EXACTLY $exactCoinStr $coinSymbol! Wrong network funds may be lost."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cardContentColor,
                        )
                    }
                }

                // Exact Amount to Send Card + Copy Amount button
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MpDeepEmerald.copy(alpha = if (dark) 0.24f else 0.08f),
                    border = BorderStroke(1.4.dp, MpDeepEmerald.copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "ঠিক এই পরিমাণ পাঠান" else "Exact Amount to Send",
                                style = MaterialTheme.typography.labelSmall,
                                color = accentText,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "$exactCoinStr $coinSymbol",
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace),
                                fontWeight = FontWeight.ExtraBold,
                                color = cardContentColor,
                            )
                            Text(
                                text = "≈ ${formatUsd(currentDep.requestedUsd, 2)}" + if (!coinSymbol.equals("USDT", true) && currentDep.priceUsdAtCreate > 0.0) {
                                    "  (1 $coinSymbol ≈ ${formatUsd(currentDep.priceUsdAtCreate, 2)})"
                                } else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            onClick = {
                                clipboard.setText(AnnotatedString(exactCoinStr))
                                copiedAmount = true
                            },
                            shape = CircleShape,
                            color = if (copiedAmount) Color(0xFF229B62) else MpDeepEmerald,
                            modifier = Modifier.height(48.dp).testTag("adv_cryptapi_copy_amount_btn"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    if (copiedAmount) Icons.Filled.CheckCircle else Icons.Filled.ContentCopy,
                                    contentDescription = "Copy Amount",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (copiedAmount) (if (isBn) "কপি হয়েছে" else "Copied") else (if (isBn) "কপি" else "Copy"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }

                // QR Code + Deposit Address Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = cardColor,
                    contentColor = cardContentColor,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text("$netLabel • ${if (isBn) "QR স্ক্যান করুন" else "Scan QR Code"}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Surface(shape = RoundedCornerShape(18.dp), color = Color.White, border = BorderStroke(1.dp, Color(0xFFE1ECE4)), shadowElevation = 1.dp) {
                            Box(modifier = Modifier.size(220.dp).padding(12.dp), contentAlignment = Alignment.Center) {
                                if (qrBitmap != null) {
                                    Image(bitmap = qrBitmap, contentDescription = "$netLabel Deposit QR Code", modifier = Modifier.fillMaxSize())
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(color = MpDeepEmerald, modifier = Modifier.size(28.dp))
                                        Spacer(Modifier.height(8.dp))
                                        Text(if (isBn) "অ্যাড্রেস কপি করে পাঠান" else "Copy address below to send", style = MaterialTheme.typography.bodySmall, color = Color(0xFF42574A), textAlign = TextAlign.Center)
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MpDeepEmerald.copy(alpha = if (dark) 0.22f else 0.08f),
                            border = BorderStroke(1.dp, MpDeepEmerald.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(if (isBn) "ডিপোজিট অ্যাড্রেস ($netLabel)" else "Deposit Address ($netLabel)", style = MaterialTheme.typography.labelSmall, color = accentText, fontWeight = FontWeight.Bold)
                                Text(currentDep.addressIn, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace), fontWeight = FontWeight.SemiBold, color = cardContentColor)
                            }
                        }

                        Button(
                            onClick = {
                                if (currentDep.addressIn.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(currentDep.addressIn))
                                    copiedAddr = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (copiedAddr) Color(0xFF229B62) else MpDeepEmerald, contentColor = Color.White),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("adv_cryptapi_copy_addr_btn"),
                        ) {
                            Icon(if (copiedAddr) Icons.Filled.CheckCircle else Icons.Filled.ContentCopy, contentDescription = "Copy Address", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (copiedAddr) (if (isBn) "অ্যাড্রেস কপি হয়েছে!" else "Address Copied!") else (if (isBn) "অ্যাড্রেস কপি করুন" else "Copy Deposit Address"), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Summary Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = cardColor,
                contentColor = cardContentColor,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isBn) "লেনদেনের বিবরণ" else "Order Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    SummaryRow(if (isBn) "নেটওয়ার্ক" else "Network", netLabel)
                    SummaryRow(if (isBn) "পাঠানোর পরিমাণ" else "Exact Send Amount", "$exactCoinStr $coinSymbol")
                    SummaryRow(if (isBn) "USD মান" else "Order Value", formatUsd(currentDep.requestedUsd, 2))
                    if (currentDep.status == "VERIFIED") {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        if (currentDep.receivedCoin > 0.0) {
                            SummaryRow(if (isBn) "প্রাপ্ত $coinSymbol" else "Received on Chain", "${fmtCoin(currentDep.receivedCoin, coinDecimals)} $coinSymbol")
                        }
                        if (currentDep.feeCoin > 0.0) {
                            SummaryRow(if (isBn) "সার্ভিস ও নেটওয়ার্ক ফি" else "Network & Processing Fee", "-${fmtCoin(currentDep.feeCoin, coinDecimals)} $coinSymbol")
                        }
                        SummaryRow(
                            label = if (isBn) "ওয়ালেটে যোগ হয়েছে (নেট)" else "Net Credited to Wallet",
                            value = formatUsd(currentDep.amountUsd, 2),
                            valueColor = accentText,
                            bold = true,
                        )
                    } else if (currentDep.receivedCoin > 0.0) {
                        SummaryRow(if (isBn) "শনাক্ত হওয়া পরিমাণ" else "Detected Amount", "${fmtCoin(currentDep.receivedCoin, coinDecimals)} $coinSymbol")
                    }
                    if (currentDep.txidIn.isNotBlank()) {
                        SummaryRow("TxID", currentDep.txidIn.take(10) + "…" + currentDep.txidIn.takeLast(6))
                    }
                }
            }

            errorMsg?.let { Text(it, color = RoseError, style = MaterialTheme.typography.bodySmall) }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { checkDepositStatus(currentDep.id) },
                    enabled = !checking,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("adv_cryptapi_check_status_btn"),
                ) {
                    if (checking) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    else {
                        Icon(Icons.Filled.Refresh, contentDescription = "Check Status", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "স্ট্যাটাস" else "Check Status", maxLines = 1)
                    }
                }
                Button(
                    onClick = {
                        if (currentDep.status == "VERIFIED") onBack()
                        else {
                            activeDeposit = null
                            copiedAddr = false
                            copiedAmount = false
                            errorMsg = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("adv_cryptapi_done_btn"),
                ) {
                    Text(if (currentDep.status == "VERIFIED") (if (isBn) "ওয়ালেটে ফিরুন" else "Back to Wallet") else (if (isBn) "নতুন ডিপোজিট" else "New Deposit"), fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            TextButton(onClick = onOpenSupport, modifier = Modifier.fillMaxWidth().height(48.dp).testTag("adv_cryptapi_support_btn")) {
                Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isBn) "সমস্যা হচ্ছে? সাপোর্টে যোগাযোগ করুন" else "Need help with your transfer? Contact support.", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(14.dp))
            return@Column
        }

        // PHASE 1: AMOUNT INPUT -> SUGGESTED CRYPTO METHODS (DIMMED IF BELOW MIN)
        val parsedAmount = amountText.trim().toDoubleOrNull() ?: 0.0
        val meetsGlobalFloor = parsedAmount + 0.0001 >= HARD_MIN_DEPOSIT_USD && parsedAmount <= 5000.0
        val binanceAvailable = config.depositBinanceEnabled && gateways.binanceEnabled && gateways.binanceConfigured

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
                    text = if (isBn) "১. ডিপোজিট পরিমাণ লিখুন (USD)" else "1. Enter Deposit Amount (USD)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                SoftTextField(
                    value = amountText,
                    onValueChange = { raw ->
                        amountText = raw.filter { it.isDigit() || it == '.' }.take(8)
                        errorMsg = null
                    },
                    label = if (isBn) "পরিমাণ (সর্বনিম্ন $0.10)" else "Amount in USD (Min $0.10)",
                    placeholder = "1.00",
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    testTag = "adv_crypto_amount_input",
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("0.10", "0.25", "0.50", "1", "5", "10", "25").forEach { preset ->
                        val active = amountText == preset || (preset == "1" && amountText == "1.00")
                        Surface(
                            onClick = { amountText = preset; errorMsg = null },
                            shape = CircleShape,
                            color = if (active) MpDeepEmerald else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.height(48.dp).testTag("adv_crypto_preset_$preset"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text("$$preset", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (active) Color.White else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
                if (parsedAmount > 0.0 && !meetsGlobalFloor) {
                    Surface(shape = RoundedCornerShape(12.dp), color = RoseError.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (isBn) "সর্বনিম্ন ডিপোজিট সীমা $0.10 USD (এর নিচে কোনো মেথড প্রযোজ্য নয়)।" else "Minimum allowed deposit is $0.10 USD across all methods.",
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = RoseError,
                        )
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Bolt, contentDescription = null, tint = accentText, modifier = Modifier.size(18.dp))
                Text(
                    text = if (isBn) "২. Crypto (Instant) — সাজেস্টেড মেথড" else "2. Crypto (Instant) — Suggested Methods",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (loadingInfo) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MpDeepEmerald)
        }

        // Build unified list (CryptAPI networks + Binance Pay if enabled) sorted: eligible first, then lowest min
        data class SuggestedRow(
            val key: String,
            val title: String,
            val chainLabel: String,
            val badgeShort: String,
            val badgeColor: Color,
            val minUsd: Double,
            val available: Boolean,
            val isBinance: Boolean,
            val networkInfo: CryptApiNetworkInfo? = null,
        )

        val rows = buildList {
            networks.filter { it.enabled }.forEach { net ->
                val color = when (net.network) {
                    "LTC" -> Color(0xFF4B83C5)
                    "BEP20" -> MpDeepEmerald
                    "POLYGON" -> CyberCyan
                    else -> AmberGold
                }
                val code = when (net.network) {
                    "LTC" -> "LTC"
                    "BEP20" -> "BSC"
                    "POLYGON" -> "POL"
                    else -> "ETH"
                }
                add(
                    SuggestedRow(
                        key = net.network,
                        title = net.label,
                        chainLabel = net.chainName,
                        badgeShort = code,
                        badgeColor = color,
                        minUsd = max(HARD_MIN_DEPOSIT_USD, net.minimumUsd),
                        available = net.enabled && net.configured,
                        isBinance = false,
                        networkInfo = net,
                    )
                )
            }
            if (config.depositBinanceEnabled && gateways.binanceEnabled) {
                add(
                    SuggestedRow(
                        key = "BINANCE",
                        title = "Binance Pay (USDT)",
                        chainLabel = if (isBn) "Pay ID ট্রান্সফার • তাৎক্ষণিক যাচাই" else "Instant Pay ID Verify",
                        badgeShort = "BNB",
                        badgeColor = AmberGold,
                        minUsd = max(HARD_MIN_DEPOSIT_USD, binanceMinUsd),
                        available = binanceAvailable,
                        isBinance = true,
                    )
                )
            }
        }.sortedWith(
            compareByDescending<SuggestedRow> { it.available && meetsGlobalFloor && parsedAmount + 0.0001 >= it.minUsd }
                .thenBy { it.minUsd }
        )

        // Ensure selectedKey stays eligible
        val selectedNet = rows.firstOrNull {
            !it.isBinance && it.key == selectedKey && it.available && meetsGlobalFloor && parsedAmount + 0.0001 >= it.minUsd
        }?.networkInfo

        if (rows.isEmpty()) {
            Surface(shape = RoundedCornerShape(16.dp), color = cardColor, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isBn) "ডিপোজিট মেথড পাওয়া যাচ্ছে না? ম্যানুয়াল ডিপোজিটের জন্য সাপোর্টে যোগাযোগ করুন।" else "Deposit method unavailable? Contact support for manual.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        rows.forEach { row ->
            val eligible = row.available && meetsGlobalFloor && parsedAmount + 0.0001 >= row.minUsd
            val isSelected = eligible && !row.isBinance && selectedKey == row.key
            val net = row.networkInfo
            val livePreviewCoin = if (net != null && parsedAmount > 0.0) {
                val raw = parsedAmount / max(0.01, net.priceUsd)
                val f = 10.0.pow(net.decimals)
                val rounded = ceil(raw * f - 1e-9) / f
                "${fmtCoin(rounded, net.decimals)} ${net.symbol}"
            } else ""

            Surface(
                onClick = {
                    if (!eligible) return@Surface
                    errorMsg = null
                    if (row.isBinance) {
                        onSelectBinance(amountText, row.minUsd)
                    } else {
                        selectedKey = row.key
                    }
                },
                enabled = eligible,
                shape = RoundedCornerShape(18.dp),
                color = when {
                    isSelected -> MpDeepEmerald.copy(alpha = if (dark) 0.24f else 0.08f)
                    else -> cardColor
                },
                border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = when {
                        isSelected -> MpDeepEmerald
                        eligible -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (eligible) 1f else 0.46f)
                    .testTag("adv_crypto_method_${row.key.lowercase()}"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(row.badgeColor.copy(alpha = if (dark) 0.28f else 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = row.badgeShort,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (dark) Color(0xFFDDF8E9) else row.badgeColor,
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = row.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = cardContentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        // Highlighted BOLD minimum deposit pill
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = (if (eligible) MpDeepEmerald else AmberGold).copy(alpha = if (dark) 0.28f else 0.14f),
                            ) {
                                Text(
                                    text = "Min $${fmtUsdt(row.minUsd)}",
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (eligible) accentText else AmberGold,
                                )
                            }
                            if (!row.available) {
                                Text(
                                    text = if (isBn) "সাময়িক বন্ধ" else "Unavailable",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberGold,
                                )
                            } else if (!eligible) {
                                Text(
                                    text = if (isBn) "≥ $${fmtUsdt(row.minUsd)} লিখুন" else "Need ≥ $${fmtUsdt(row.minUsd)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else if (net != null && !net.isStablecoin) {
                                Text(
                                    text = "1 ${net.symbol} ≈ $${fmtUsdt(net.priceUsd)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                Text(
                                    text = row.chainLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (eligible && livePreviewCoin.isNotBlank()) {
                            Text(
                                text = (if (isBn) "পাঠাতে হবে: " else "Est. send: ") + livePreviewCoin,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = accentText,
                            )
                        }
                    }
                    if (isSelected) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = accentText, modifier = Modifier.size(22.dp))
                    } else if (eligible && row.isBinance) {
                        MpSoftTagChip(if (isBn) "Pay ID" else "Open", AmberGold)
                    }
                }
            }
        }

        // Action Breakdown & Create Button when a CryptAPI network is selected
        if (selectedNet != null) {
            val sendCoin = if (parsedAmount > 0.0) {
                val raw = parsedAmount / max(0.01, selectedNet.priceUsd)
                val f = 10.0.pow(selectedNet.decimals)
                ceil(raw * f - 1e-9) / f
            } else 0.0
            val estServiceFeeUsd = parsedAmount * (selectedNet.serviceFeePercent / 100.0)
            val estNetUsd = max(0.0, parsedAmount - estServiceFeeUsd - selectedNet.estimatedFeeUsd)

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = cardColor,
                contentColor = cardContentColor,
                border = BorderStroke(1.2.dp, MpDeepEmerald.copy(alpha = 0.4f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${selectedNet.label} • ${if (isBn) "লাইভ হিসাব" else "Live Summary"}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    SummaryRow(if (isBn) "পাঠাতে হবে (সঠিক)" else "Send exactly", "${fmtCoin(sendCoin, selectedNet.decimals)} ${selectedNet.symbol}", bold = true, valueColor = accentText)
                    if (!selectedNet.isStablecoin) {
                        SummaryRow(if (isBn) "লাইভ রেট" else "Live Rate", "1 ${selectedNet.symbol} ≈ ${formatUsd(selectedNet.priceUsd, 2)}")
                    }
                    SummaryRow(if (isBn) "প্রসেসিং ফি (~${selectedNet.serviceFeePercent}%)" else "Processing fee (~${selectedNet.serviceFeePercent}%)", "-${formatUsd(estServiceFeeUsd, 2)}")
                    SummaryRow(if (isBn) "আনুমানিক নেটওয়ার্ক ফি" else "Est. network fee", "-${formatUsd(selectedNet.estimatedFeeUsd, 2)}")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    SummaryRow(if (isBn) "আনুমানিক নেট ক্রেডিট" else "Est. net credit", "≈ ${formatUsd(estNetUsd, 2)}", valueColor = accentText, bold = true)
                    Text(
                        text = if (isBn) "ফি বাদে ব্লকচেইনে প্রাপ্ত সঠিক নেট পরিমাণ স্বয়ংক্রিয়ভাবে আপনার ওয়ালেটে যোগ হবে।" else "The exact net value confirmed on-chain after fees is credited automatically.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    errorMsg?.let { Text(it, color = RoseError, style = MaterialTheme.typography.bodySmall) }

                    Button(
                        onClick = {
                            creating = true
                            errorMsg = null
                            scope.launch {
                                BackendApiClient.post(
                                    "/api/marketplace/deposit/cryptapi-init",
                                    JSONObject().put("network", selectedNet.network).put("amountUsd", parsedAmount),
                                ).onSuccess { res ->
                                    if (res.optBoolean("ok", false)) {
                                        val depObj = res.optJSONObject("deposit")
                                        if (depObj != null) {
                                            activeDeposit = parseMarketplaceDeposit(depObj)
                                            copiedAddr = false
                                            copiedAmount = false
                                            verifiedNotified = false
                                        } else {
                                            errorMsg = if (isBn) "পেমেন্ট অ্যাড্রেস তৈরি হয়নি।" else "Could not create payment address."
                                        }
                                    } else {
                                        errorMsg = res.optString("error").ifBlank { if (isBn) "ডিপোজিট মেথড বন্ধ আছে।" else "Deposit method unavailable? Contact support for manual." }
                                    }
                                }.onFailure {
                                    errorMsg = it.message ?: (if (isBn) "নেটওয়ার্ক ত্রুটি হয়েছে" else "Could not start deposit. Try again.")
                                }
                                creating = false
                            }
                        },
                        enabled = !creating,
                        colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("adv_cryptapi_create_btn"),
                    ) {
                        if (creating) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Text(if (isBn) "অ্যাড্রেস ও QR কোড নিন" else "Get Payment Address & QR", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            errorMsg?.let { Text(it, color = RoseError, style = MaterialTheme.typography.bodySmall) }
        }

        TextButton(onClick = onOpenSupport, modifier = Modifier.fillMaxWidth().height(48.dp).testTag("adv_crypto_support_btn")) {
            Text(
                text = if (isBn) "ডিপোজিট মেথড পাওয়া যাচ্ছে না? ম্যানুয়াল ডিপোজিটের জন্য সাপোর্টে যোগাযোগ করুন।" else "Deposit method unavailable? Contact support for manual.",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.height(14.dp))
    }
}

private data class StatusBannerSpec(
    val color: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val body: String,
)

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold, color = valueColor)
    }
}

private fun defaultCryptApiNetworks(gw: MarketplaceGateways, config: AppConfig): List<CryptApiNetworkInfo> = listOf(
    CryptApiNetworkInfo(
        network = "LTC",
        ticker = "ltc",
        provider = "CRYPTAPI_LTC",
        symbol = "LTC",
        label = "Litecoin (LTC)",
        chainName = "Litecoin Network",
        isStablecoin = false,
        decimals = 8,
        enabled = config.depositCryptApiLtcEnabled && gw.cryptApiLtcEnabled,
        configured = gw.cryptApiLtcConfigured,
        priceUsd = 80.0,
        minimumCoin = 0.002,
        minimumUsd = max(HARD_MIN_DEPOSIT_USD, max(config.depositMinLtcUsd, gw.depositMinLtcUsd)),
        estimatedFeeUsd = 0.02,
        serviceFeePercent = 1.0,
    ),
    CryptApiNetworkInfo(
        network = "POLYGON",
        ticker = "polygon/usdt",
        provider = "CRYPTAPI_POLYGON",
        symbol = "USDT",
        label = "USDT (Polygon)",
        chainName = "Polygon PoS",
        isStablecoin = true,
        decimals = 4,
        enabled = config.depositCryptApiPolygonEnabled && gw.cryptApiPolygonEnabled,
        configured = gw.cryptApiPolygonConfigured,
        priceUsd = 1.0,
        minimumCoin = 0.5,
        minimumUsd = max(HARD_MIN_DEPOSIT_USD, max(config.depositMinPolygonUsd, gw.depositMinPolygonUsd)),
        estimatedFeeUsd = 0.03,
        serviceFeePercent = 1.0,
    ),
    CryptApiNetworkInfo(
        network = "BEP20",
        ticker = "bep20/usdt",
        provider = "CRYPTAPI_BEP20",
        symbol = "USDT",
        label = "USDT (BEP20)",
        chainName = "BNB Smart Chain",
        isStablecoin = true,
        decimals = 4,
        enabled = config.depositCryptApiBep20Enabled && gw.cryptApiBep20Enabled,
        configured = gw.cryptApiBep20Configured,
        priceUsd = 1.0,
        minimumCoin = 1.0,
        minimumUsd = max(HARD_MIN_DEPOSIT_USD, max(config.depositMinBep20Usd, gw.depositMinBep20Usd)),
        estimatedFeeUsd = 0.05,
        serviceFeePercent = 1.0,
    ),
    CryptApiNetworkInfo(
        network = "ERC20",
        ticker = "erc20/usdt",
        provider = "CRYPTAPI_ERC20",
        symbol = "USDT",
        label = "USDT (ERC20)",
        chainName = "Ethereum Mainnet",
        isStablecoin = true,
        decimals = 4,
        enabled = config.depositCryptApiErc20Enabled && gw.cryptApiErc20Enabled,
        configured = gw.cryptApiErc20Configured,
        priceUsd = 1.0,
        minimumCoin = 2.0,
        minimumUsd = max(HARD_MIN_DEPOSIT_USD, max(config.depositMinErc20Usd, gw.depositMinErc20Usd)),
        estimatedFeeUsd = 1.25,
        serviceFeePercent = 1.0,
    ),
)

private fun fmtUsdt(amount: Double, decimals: Int = 2): String =
    String.format(Locale.US, "%.${decimals}f", amount.coerceAtLeast(0.0))

private fun fmtCoin(amount: Double, decimals: Int): String =
    String.format(Locale.US, "%.${decimals}f", amount.coerceAtLeast(0.0))

private fun decodeBase64Bitmap(raw: String) = runCatching {
    val clean = raw.substringAfter("base64,", raw).trim()
    if (clean.isBlank()) return@runCatching null
    val bytes = Base64.decode(clean, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
}.getOrNull()
