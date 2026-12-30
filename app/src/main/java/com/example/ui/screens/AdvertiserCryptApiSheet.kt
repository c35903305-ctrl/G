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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Timer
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
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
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
private val BinanceHighlightGold = Color(0xFFF0B90B)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvertiserCryptoInstantPage(
    gateways: MarketplaceGateways,
    config: AppConfig,
    initialDeposit: MarketplaceDeposit?,
    initialAmountText: String = "1.00",
    usdToBdtRate: Double = 120.0,
    isBn: Boolean,
    onBack: () -> Unit,
    onSelectBinance: (amountText: String, minUsd: Double, logoUrl: String) -> Unit,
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
    var binanceLogoUrl by remember { mutableStateOf(config.depositLogoBinanceUrl.ifBlank { gateways.depositLogoBinanceUrl }) }
    var binancePriority by remember { mutableStateOf(config.depositPriorityBinance || gateways.depositPriorityBinance) }
    var loadingInfo by remember { mutableStateOf(false) }

    var selectedCoin by remember { mutableStateOf("USDT") } // "USDT" or "LTC"
    var coinAmountText by remember { mutableStateOf(initialAmountText.ifBlank { "1.00" }) }
    var selectedKey by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var activeDeposit by remember(initialDeposit?.id) { mutableStateOf(initialDeposit) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var copiedAddr by remember { mutableStateOf(false) }
    var copiedAmount by remember { mutableStateOf(false) }
    var verifiedNotified by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    fun loadInfos() {
        loadingInfo = true
        scope.launch {
            BackendApiClient.post("/api/marketplace/deposit/cryptapi-info", JSONObject())
                .onSuccess { res ->
                    val bMin = res.optDouble("binanceMinUsd", binanceMinUsd)
                    if (bMin > 0.0) binanceMinUsd = max(HARD_MIN_DEPOSIT_USD, bMin)
                    val bLogo = res.optString("binanceLogoUrl").trim()
                    if (bLogo.isNotBlank()) binanceLogoUrl = bLogo
                    if (res.has("binancePriority")) {
                        binancePriority = res.optBoolean("binancePriority", binancePriority)
                    }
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
                            val localLogo = when (netKey) {
                                "BEP20" -> config.depositLogoBep20Url.ifBlank { gateways.depositLogoBep20Url }
                                "POLYGON" -> config.depositLogoPolygonUrl.ifBlank { gateways.depositLogoPolygonUrl }
                                "ERC20" -> config.depositLogoErc20Url.ifBlank { gateways.depositLogoErc20Url }
                                "LTC" -> config.depositLogoLtcUrl.ifBlank { gateways.depositLogoLtcUrl }
                                else -> ""
                            }
                            val localPriority = when (netKey) {
                                "BEP20" -> config.depositPriorityBep20
                                "POLYGON" -> config.depositPriorityPolygon
                                "ERC20" -> config.depositPriorityErc20
                                "LTC" -> config.depositPriorityLtc
                                else -> false
                            }
                            val isStable = o.optBoolean("isStablecoin", netKey != "LTC")
                            val decimals = o.optInt("decimals", if (isStable) 4 else 8)
                            val rawPrice = o.optDouble("priceUsd", if (isStable) 1.0 else 0.0)
                            val priceUsd = if (isStable) 1.0 else if (rawPrice.isFinite() && rawPrice > 0.0) rawPrice else 0.0
                            val serverMinUsd = o.optDouble("minimumUsd", localMin)
                            val effMinUsd = max(HARD_MIN_DEPOSIT_USD, max(localMin, serverMinUsd))
                            val cryptApiMinCoin = o.optDouble("cryptApiMinCoin", o.optDouble("minimumCoin", 0.0)).coerceAtLeast(0.0)
                            val effMinCoin = if (priceUsd > 0.0) {
                                max(cryptApiMinCoin, ceilCoin(effMinUsd / priceUsd, decimals))
                            } else {
                                cryptApiMinCoin
                            }
                            parsed += CryptApiNetworkInfo(
                                network = netKey,
                                ticker = o.optString("ticker"),
                                provider = o.optString("provider"),
                                symbol = o.optString("symbol", if (isStable) "USDT" else netKey),
                                label = o.optString("label", if (netKey == "LTC") "Litecoin (LTC)" else "USDT ($netKey)"),
                                chainName = o.optString("chainName", netKey),
                                isStablecoin = isStable,
                                decimals = decimals,
                                enabled = localFlag && o.optBoolean("enabled", true),
                                configured = o.optBoolean("configured", false),
                                logoUrl = o.optString("logoUrl").trim().ifBlank { localLogo },
                                priority = if (o.has("priority")) o.optBoolean("priority", localPriority) else localPriority,
                                priceUsd = priceUsd,
                                cryptApiMinCoin = cryptApiMinCoin,
                                minimumCoin = effMinCoin,
                                minimumUsd = effMinUsd,
                                estimatedFeeUsd = o.optDouble("estimatedFeeUsd", 0.05).coerceAtLeast(0.0),
                                serviceFeePercent = o.optDouble("serviceFeePercent", 1.0).coerceIn(0.0, 5.0),
                                live = o.optBoolean("live", false),
                                etaLabel = o.optString("etaLabel").ifBlank { defaultCryptApiEta(netKey) },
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
    val activeEffStatus = activeDeposit?.effectiveStatus(nowMs)
    val activeExpiresMs = activeDeposit?.effectiveExpiresAtMs() ?: 0L

    // Live 1-second session countdown ticker ONLY while viewing an active pending/detected session
    LaunchedEffect(activeId, activeEffStatus, activeExpiresMs) {
        if (!activeId.isNullOrBlank() && (activeEffStatus == "PENDING" || activeEffStatus == "DETECTED")) {
            while (true) {
                nowMs = System.currentTimeMillis()
                if (activeEffStatus == "PENDING" && activeExpiresMs > 0L && nowMs >= activeExpiresMs) break
                delay(1_000L)
            }
        }
    }

    // Auto-poll backend while active (stops when expired or verified)
    LaunchedEffect(activeId, activeEffStatus) {
        if (!activeId.isNullOrBlank() && (activeEffStatus == "PENDING" || activeEffStatus == "DETECTED")) {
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
                    text = "Crypto (Instant)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (activeDeposit != null) {
                        if (isBn) "ঠিক দেখানো পরিমাণটিই পাঠান" else "Send the exact coin amount shown below"
                    } else {
                        if (isBn) "কয়েনের পরিমাণ বসান, সম্ভাব্য USD দেখুন" else "Enter coin amount & see estimated receive"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MpSoftTagChip(
                text = if (activeDeposit != null) {
                    marketplaceStatusLabel(activeDeposit?.effectiveStatus(nowMs).orEmpty(), isBn)
                } else {
                    if (isBn) "ইনস্ট্যান্ট" else "Instant"
                },
                color = if (activeDeposit != null) {
                    marketplaceStatusColor(activeDeposit?.effectiveStatus(nowMs).orEmpty())
                } else {
                    MpDeepEmerald
                },
            )
        }

        // ACTIVE PAYMENT SCREEN (Session Timer + Exact Coin Amount + Copy Amount + QR + Address)
        val currentDep = activeDeposit
        if (currentDep != null) {
            val effStatus = currentDep.effectiveStatus(nowMs)
            val isExpired = effStatus == "EXPIRED"
            val netLabel = currentDep.displayProvider()
            val coinSymbol = currentDep.currency.ifBlank { if (currentDep.provider.contains("LTC")) "LTC" else "USDT" }
            val coinDecimals = if (coinSymbol.equals("LTC", true)) 8 else 4
            val exactCoinStr = currentDep.expectedCoinStr.ifBlank {
                if (currentDep.expectedCoin > 0.0) String.format(Locale.US, "%.${coinDecimals}f", currentDep.expectedCoin)
                else String.format(Locale.US, "%.${coinDecimals}f", currentDep.requestedUsd)
            }
            val qrBitmap = remember(currentDep.qrCodeBase64) { decodeBase64Bitmap(currentDep.qrCodeBase64) }
            val depLogo = remember(currentDep.provider, networks, config, gateways) {
                when (currentDep.provider.uppercase()) {
                    "CRYPTAPI_BEP20" -> networks.firstOrNull { it.network == "BEP20" }?.logoUrl ?: config.depositLogoBep20Url
                    "CRYPTAPI_POLYGON" -> networks.firstOrNull { it.network == "POLYGON" }?.logoUrl ?: config.depositLogoPolygonUrl
                    "CRYPTAPI_ERC20" -> networks.firstOrNull { it.network == "ERC20" }?.logoUrl ?: config.depositLogoErc20Url
                    "CRYPTAPI_LTC" -> networks.firstOrNull { it.network == "LTC" }?.logoUrl ?: config.depositLogoLtcUrl
                    else -> binanceLogoUrl
                }
            }
            val remainingMs = (currentDep.effectiveExpiresAtMs() - nowMs).coerceAtLeast(0L)
            val timerLow = remainingMs in 1L..(5L * 60L * 1000L)

            val (bannerColor, bannerIcon, bannerTitle, bannerBody) = when (effStatus) {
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
                "EXPIRED" -> StatusBannerSpec(
                    RoseError,
                    Icons.Filled.Timer,
                    if (isBn) "সেশনের মেয়াদ শেষ হয়েছে" else "Deposit Session Expired",
                    if (isBn) "এই সেশনে আর পেমেন্ট করবেন না, নতুন সেশন তৈরি করুন। ইতোমধ্যে পাঠিয়ে থাকলে স্ট্যাটাস চেক করুন।" else "Do not send new funds to this expired session—start a new deposit. Already sent? Tap Check Status.",
                )
                else -> StatusBannerSpec(
                    AmberGold,
                    Icons.Filled.Info,
                    if (isBn) "পেমেন্টের অপেক্ষায়" else "Awaiting Exact Payment",
                    if (isBn) "নিচের সময়ের মধ্যে ঠিক পরিমাণ ও অ্যাড্রেসে পাঠান। কনফার্ম হলেই অটো যোগ হবে।" else "Send the exact amount before the timer expires. Credits automatically after confirmation.",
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

            // Live Session Countdown Timer Bar
            if (effStatus == "PENDING" && currentDep.effectiveExpiresAtMs() > 0L) {
                val tColor = if (timerLow) RoseError else AmberGold
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = tColor.copy(alpha = if (dark) 0.20f else 0.12f),
                    border = BorderStroke(1.dp, tColor.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().testTag("adv_cryptapi_session_timer"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Timer, contentDescription = null, tint = tColor, modifier = Modifier.size(20.dp))
                            Text(
                                text = if (isBn) "সেশনের সময় বাকি" else "Session expires in",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = cardContentColor,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = tColor.copy(alpha = if (dark) 0.30f else 0.20f),
                        ) {
                            Text(
                                text = formatCountdownMmSs(currentDep.effectiveExpiresAtMs(), nowMs),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                                fontWeight = FontWeight.ExtraBold,
                                color = if (dark) Color.White else tColor,
                            )
                        }
                    }
                }
            }

            if (effStatus != "VERIFIED" && !isExpired) {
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DepositMethodAvatar(
                                logoUrl = depLogo,
                                fallbackText = if (coinSymbol.equals("LTC", true)) "LTC" else currentDep.network.take(3).ifBlank { "USD" },
                                badgeColor = if (coinSymbol.equals("LTC", true)) Color(0xFF4B83C5) else MpDeepEmerald,
                                sizeDp = 30.dp,
                            )
                            Text("$netLabel • ${if (isBn) "QR স্ক্যান করুন" else "Scan QR Code"}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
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
                    SummaryRow(if (isBn) "আনুমানিক USD মান" else "Estimated Value", formatUsd(currentDep.requestedUsd, 2))
                    if (effStatus == "VERIFIED") {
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
                        if (effStatus == "VERIFIED") onBack()
                        else {
                            activeDeposit = null
                            copiedAddr = false
                            copiedAmount = false
                            errorMsg = null
                            loadInfos()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("adv_cryptapi_done_btn"),
                ) {
                    Text(if (effStatus == "VERIFIED") (if (isBn) "ওয়ালেটে ফিরুন" else "Back to Wallet") else (if (isBn) "নতুন ডিপোজিট" else "New Deposit"), fontWeight = FontWeight.Bold, maxLines = 1)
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

        // PHASE 1: UNIFIED AMOUNT INPUT (COIN) -> ESTIMATED RECEIVE -> ALL CRYPTO (INSTANT) METHODS
        val ltcNet = networks.firstOrNull { it.network == "LTC" }
        val ltcPriceUsd = (ltcNet?.priceUsd ?: 0.0).let { if (it.isFinite() && it > 0.0) it else 0.0 }
        val activeCoinPriceUsd = if (selectedCoin == "LTC") ltcPriceUsd else 1.0
        val parsedCoinAmount = coinAmountText.trim().toDoubleOrNull() ?: 0.0
        val estimatedGrossUsd = if (activeCoinPriceUsd > 0.0) parsedCoinAmount * activeCoinPriceUsd else 0.0
        val effectiveRateBdt = if (usdToBdtRate > 1.0) usdToBdtRate else 120.0
        val estimatedGrossBdt = estimatedGrossUsd * effectiveRateBdt
        val binanceAvailable = config.depositBinanceEnabled && gateways.binanceEnabled && gateways.binanceConfigured

        // Step 1: Enter COIN amount (compact inline unit toggle — no separate LTC section) + Live Estimated Receive
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = cardColor,
            contentColor = cardContentColor,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (isBn) "১. কয়েনের পরিমাণ লিখুন" else "1. Enter Coin Amount",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cardContentColor,
                        modifier = Modifier.weight(1f),
                    )
                    // Compact inline coin unit toggle inside the input card
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Row(modifier = Modifier.padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf("USDT", "LTC").forEach { code ->
                                val activeUnit = selectedCoin == code
                                Surface(
                                    onClick = {
                                        if (selectedCoin != code) {
                                            selectedCoin = code
                                            selectedKey = null
                                            errorMsg = null
                                            coinAmountText = if (code == "LTC") {
                                                val minLtc = ltcNet?.minimumCoin ?: 0.002
                                                fmtCoinCompact(max(minLtc, 0.01), 6)
                                            } else {
                                                "1.00"
                                            }
                                        }
                                    },
                                    shape = CircleShape,
                                    color = if (activeUnit) MpDeepEmerald else Color.Transparent,
                                    modifier = Modifier.height(48.dp).testTag("adv_coin_unit_${code.lowercase()}"),
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                        Text(
                                            text = code,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (activeUnit) Color.White else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                SoftTextField(
                    value = coinAmountText,
                    onValueChange = { raw ->
                        coinAmountText = raw.filter { it.isDigit() || it == '.' }.take(12)
                        errorMsg = null
                    },
                    label = if (isBn) "পরিমাণ ($selectedCoin)" else "Amount in $selectedCoin",
                    placeholder = if (selectedCoin == "LTC") "0.01" else "1.00",
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    testTag = "adv_crypto_amount_input",
                    modifier = Modifier.fillMaxWidth(),
                )
                val presets = if (selectedCoin == "LTC") {
                    listOf("0.002", "0.005", "0.01", "0.05", "0.1", "0.5")
                } else {
                    listOf("0.10", "0.50", "1", "5", "10", "25")
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEach { preset ->
                        val active = coinAmountText == preset || (selectedCoin == "USDT" && preset == "1" && coinAmountText == "1.00")
                        Surface(
                            onClick = { coinAmountText = preset; errorMsg = null },
                            shape = CircleShape,
                            color = if (active) MpDeepEmerald else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.height(48.dp).testTag("adv_crypto_preset_$preset"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text(
                                    text = "$preset $selectedCoin",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                // Live Estimated Receive Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MpDeepEmerald.copy(alpha = if (dark) 0.22f else 0.08f),
                    border = BorderStroke(1.dp, MpDeepEmerald.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth().testTag("adv_crypto_est_receive_card"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isBn) "আনুমানিক পাবেন (ফি-র আগে)" else "Estimated Receive (before fees)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = if (selectedCoin == "LTC" && ltcPriceUsd <= 0.0) {
                                    if (isBn) "লাইভ প্রাইস লোড হচ্ছে..." else "Loading live price..."
                                } else {
                                    "≈ $${fmtUsdt(estimatedGrossUsd, 2)} USD"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald,
                            )
                            if (selectedCoin == "LTC") {
                                Text(
                                    text = if (ltcPriceUsd > 0.0) {
                                        "1 LTC ≈ $${fmtUsdt(ltcPriceUsd, 2)} • ≈ ৳${fmtUsdt(estimatedGrossBdt, 0)}"
                                    } else {
                                        if (isBn) "লাইভ LTC রেট আনা হচ্ছে..." else "Fetching live LTC rate..."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                Text(
                                    text = "1 USDT = $1.00 USD • ≈ ৳${fmtUsdt(estimatedGrossBdt, 0)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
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

        // Build unified list for the selected coin
        data class SuggestedRow(
            val key: String,
            val title: String,
            val chainLabel: String,
            val badgeShort: String,
            val badgeColor: Color,
            val logoUrl: String,
            val priority: Boolean,
            val minUsd: Double,
            val minCoin: Double,
            val coinSymbol: String,
            val coinDecimals: Int,
            val available: Boolean,
            val isBinance: Boolean,
            val networkInfo: CryptApiNetworkInfo? = null,
        )

        val rows = buildList {
            if (config.depositBinanceEnabled && gateways.binanceEnabled) {
                val effBinMinUsd = max(HARD_MIN_DEPOSIT_USD, binanceMinUsd)
                add(
                    SuggestedRow(
                        key = "BINANCE",
                        title = "Binance Pay",
                        chainLabel = if (isBn) "Pay ID ট্রান্সফার • তাৎক্ষণিক যাচাই" else "Instant Pay ID Verify",
                        badgeShort = "BNB",
                        badgeColor = BinanceHighlightGold,
                        logoUrl = binanceLogoUrl,
                        priority = binancePriority,
                        minUsd = effBinMinUsd,
                        minCoin = effBinMinUsd, // 1 USDT = 1 USD
                        coinSymbol = "USDT",
                        coinDecimals = 2,
                        available = binanceAvailable,
                        isBinance = true,
                    )
                )
            }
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
                val effMinUsd = max(HARD_MIN_DEPOSIT_USD, net.minimumUsd)
                val hasLivePrice = net.isStablecoin || net.priceUsd > 0.0
                val effMinCoin = if (hasLivePrice) {
                    max(net.cryptApiMinCoin, max(net.minimumCoin, ceilCoin(effMinUsd / max(0.01, if (net.isStablecoin) 1.0 else net.priceUsd), net.decimals)))
                } else {
                    max(net.cryptApiMinCoin, net.minimumCoin)
                }
                add(
                    SuggestedRow(
                        key = net.network,
                        title = net.label,
                        chainLabel = if (!net.isStablecoin && net.priceUsd > 0.0) {
                            "1 LTC ≈ $${fmtUsdt(net.priceUsd, 2)} • ${net.chainName}"
                        } else if (!net.isStablecoin) {
                            if (isBn) "লাইভ রেট লোড হচ্ছে... • ${net.chainName}" else "Loading live rate... • ${net.chainName}"
                        } else net.chainName,
                        badgeShort = code,
                        badgeColor = color,
                        logoUrl = net.logoUrl,
                        priority = net.priority,
                        minUsd = effMinUsd,
                        minCoin = effMinCoin,
                        coinSymbol = net.symbol,
                        coinDecimals = net.decimals,
                        available = net.enabled && net.configured && hasLivePrice,
                        isBinance = false,
                        networkInfo = net,
                    )
                )
            }
        }.sortedWith(
            compareByDescending<SuggestedRow> { row ->
                val rowAmtUsd = estimatedGrossUsd
                val matchesCoin = row.coinSymbol.equals(selectedCoin, ignoreCase = true)
                val okAmt = if (matchesCoin) {
                    parsedCoinAmount + 1e-12 >= row.minCoin && rowAmtUsd + 0.005 >= row.minUsd
                } else {
                    rowAmtUsd + 0.005 >= row.minUsd
                }
                row.available && okAmt
            }
                .thenByDescending { it.priority }
                .thenByDescending { it.coinSymbol.equals(selectedCoin, ignoreCase = true) }
                .thenBy { it.minUsd }
        )

        val selectedNet = rows.firstOrNull { row ->
            !row.isBinance && row.key == selectedKey && row.available &&
                row.coinSymbol.equals(selectedCoin, ignoreCase = true) &&
                parsedCoinAmount + 1e-12 >= row.minCoin && estimatedGrossUsd + 0.005 >= row.minUsd
        }?.networkInfo

        if (rows.isEmpty()) {
            Surface(shape = RoundedCornerShape(16.dp), color = cardColor, contentColor = cardContentColor, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isBn) "ডিপোজিট মেথড পাওয়া যাচ্ছে না? ম্যানুয়াল ডিপোজিটের জন্য সাপোর্টে যোগাযোগ করুন।" else "Deposit method unavailable? Contact support for manual.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        rows.forEach { row ->
            val matchesCoin = row.coinSymbol.equals(selectedCoin, ignoreCase = true)
            val eligible = row.available && if (matchesCoin) {
                parsedCoinAmount + 1e-12 >= row.minCoin && estimatedGrossUsd + 0.005 >= row.minUsd
            } else {
                estimatedGrossUsd + 0.005 >= row.minUsd
            }
            val isSelected = eligible && !row.isBinance && selectedKey == row.key
            val isBinTag = row.isBinance
            val net = row.networkInfo

            val estReceiveNetUsd = if (row.isBinance) {
                estimatedGrossUsd // Zero fee!
            } else if (net != null && estimatedGrossUsd > 0.0) {
                max(0.0, estimatedGrossUsd - (estimatedGrossUsd * (net.serviceFeePercent / 100.0)) - net.estimatedFeeUsd)
            } else 0.0

            val cardBg = if (isSelected) MpDeepEmerald.copy(alpha = if (dark) 0.24f else 0.08f) else cardColor
            val borderStrokeColor = when {
                isSelected -> MpDeepEmerald
                eligible -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)
            }
            val minLabel = if (row.coinSymbol.equals("USDT", true)) {
                "Min ${fmtCoinCompact(row.minCoin, 2)} USDT"
            } else if (net != null && net.priceUsd > 0.0) {
                "Min ${fmtCoinCompact(row.minCoin, 6)} LTC (≈ $${fmtUsdt(row.minUsd)})"
            } else {
                "Min ≈ $${fmtUsdt(row.minUsd)} LTC"
            }

            Surface(
                onClick = {
                    if (!row.available) return@Surface
                    errorMsg = null
                    if (row.isBinance) {
                        if (!eligible) return@Surface
                        onSelectBinance(if (selectedCoin == "USDT") coinAmountText else fmtUsdt(estimatedGrossUsd, 2), row.minUsd, row.logoUrl)
                    } else if (!matchesCoin) {
                        // Switch unit smoothly to the tapped coin and prefill converted or minimum amount
                        selectedCoin = row.coinSymbol
                        selectedKey = row.key
                        coinAmountText = if (row.coinSymbol == "LTC" && net != null && net.priceUsd > 0.0) {
                            val converted = max(row.minCoin, estimatedGrossUsd / net.priceUsd)
                            fmtCoinCompact(converted, 6)
                        } else if (row.coinSymbol == "USDT") {
                            fmtUsdt(max(row.minUsd, estimatedGrossUsd), 2)
                        } else {
                            fmtCoinCompact(row.minCoin, 6)
                        }
                    } else {
                        if (!eligible) return@Surface
                        selectedKey = row.key
                    }
                },
                enabled = if (matchesCoin) eligible else row.available,
                shape = RoundedCornerShape(18.dp),
                color = cardBg,
                contentColor = cardContentColor,
                border = BorderStroke(
                    width = if (isSelected) 1.8.dp else 1.dp,
                    color = borderStrokeColor,
                ),
                shadowElevation = 1.dp,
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
                    DepositMethodAvatar(
                        logoUrl = row.logoUrl,
                        fallbackText = row.badgeShort,
                        badgeColor = row.badgeColor,
                        sizeDp = 46.dp,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = row.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = cardContentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (row.priority) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = BinanceHighlightGold.copy(alpha = if (dark) 0.28f else 0.22f),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Icon(Icons.Filled.Star, contentDescription = null, tint = if (dark) BinanceHighlightGold else Color(0xFF9A6700), modifier = Modifier.size(11.dp))
                                        Text(
                                            text = if (isBn) "রেকমেন্ডেড" else "Recommended",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (dark) BinanceHighlightGold else Color(0xFF7D5200),
                                        )
                                    }
                                }
                            }
                        }

                        // Tags for Binance Pay (Instant • No Fee • USDT ONLY) & Min deposit pill
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (isBinTag) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (dark) BinanceHighlightGold else Color(0xFF1E2329),
                                ) {
                                    Text(
                                        text = if (isBn) "ইনস্ট্যান্ট + নো ফি" else "Instant • No Fee",
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (dark) Color(0xFF1E2329) else BinanceHighlightGold,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = RoseError.copy(alpha = if (dark) 0.28f else 0.14f),
                                    border = BorderStroke(0.6.dp, RoseError.copy(alpha = 0.6f)),
                                ) {
                                    Text(
                                        text = "USDT ONLY",
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = RoseError,
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = (if (eligible) MpDeepEmerald else AmberGold).copy(alpha = if (dark) 0.28f else 0.14f),
                            ) {
                                Text(
                                    text = minLabel,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (eligible) accentText else AmberGold,
                                )
                            }
                        }

                        if (!row.available) {
                            Text(
                                text = if (!row.isBinance && net != null && !net.isStablecoin && net.priceUsd <= 0.0) {
                                    if (isBn) "লাইভ রেট লোড হচ্ছে..." else "Loading live rate..."
                                } else {
                                    if (isBn) "সাময়িক বন্ধ" else "Temporarily unavailable"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = AmberGold,
                            )
                        } else if (!eligible) {
                            Text(
                                text = if (isBn) "কমপক্ষে ${fmtCoinCompact(row.minCoin, if (row.coinSymbol == "USDT") 2 else 6)} ${row.coinSymbol} লিখুন" else "Need ≥ ${fmtCoinCompact(row.minCoin, if (row.coinSymbol == "USDT") 2 else 6)} ${row.coinSymbol}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else if (parsedCoinAmount > 0.0) {
                            Text(
                                text = if (row.isBinance) {
                                    (if (isBn) "পাবেন: $${fmtUsdt(estReceiveNetUsd, 2)} (কোনো ফি নেই)" else "Est. receive: $${fmtUsdt(estReceiveNetUsd, 2)} • $0 Fee")
                                } else {
                                    (if (isBn) "আনুমানিক নেট পাবেন: ≈ $${fmtUsdt(estReceiveNetUsd, 2)}" else "Est. net receive: ≈ $${fmtUsdt(estReceiveNetUsd, 2)}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = accentText,
                            )
                        } else {
                            Text(
                                text = row.chainLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (isSelected) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = accentText, modifier = Modifier.size(22.dp))
                    } else if (eligible && isBinTag) {
                        MpSoftTagChip(if (isBn) "খুলুন" else "Pay ID", accentText)
                    }
                }
            }
        }

        // Action Breakdown & Create Button when a CryptAPI network is selected
        if (selectedNet != null) {
            val sendCoin = ceilCoin(parsedCoinAmount, selectedNet.decimals)
            val estServiceFeeUsd = estimatedGrossUsd * (selectedNet.serviceFeePercent / 100.0)
            val estNetUsd = max(0.0, estimatedGrossUsd - estServiceFeeUsd - selectedNet.estimatedFeeUsd)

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
                    SummaryRow(if (isBn) "আনুমানিক নেট পাবেন" else "Est. net receive", "≈ ${formatUsd(estNetUsd, 2)}", valueColor = accentText, bold = true)
                    Text(
                        text = if (isBn) "সেশনটি ৩০ মিনিটের জন্য চালু থাকবে। ফি বাদে প্রাপ্ত নেট পরিমাণ স্বয়ংক্রিয়ভাবে যোগ হবে।" else "Session stays active for 30 minutes. Net confirmed on-chain value credits automatically.",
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
                                    JSONObject()
                                        .put("network", selectedNet.network)
                                        .put("amountCoin", sendCoin)
                                        .put("amountUsd", estimatedGrossUsd),
                                ).onSuccess { res ->
                                    if (res.optBoolean("ok", false)) {
                                        val depObj = res.optJSONObject("deposit")
                                        if (depObj != null) {
                                            activeDeposit = parseMarketplaceDeposit(depObj)
                                            nowMs = System.currentTimeMillis()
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

@Composable
internal fun DepositMethodAvatar(
    logoUrl: String,
    fallbackText: String,
    badgeColor: Color,
    sizeDp: androidx.compose.ui.unit.Dp,
) {
    val dark = isAppDarkTheme()
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(badgeColor.copy(alpha = if (dark) 0.28f else 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        if (logoUrl.startsWith("http")) {
            AsyncImage(
                model = logoUrl,
                contentDescription = fallbackText,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
        } else {
            Text(
                text = fallbackText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (dark) Color(0xFFDDF8E9) else badgeColor,
            )
        }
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

internal fun defaultCryptApiEta(network: String): String = when (network.uppercase(Locale.US)) {
    "POLYGON" -> "~1–2 min"
    "BEP20" -> "~1–3 min"
    "ERC20" -> "~5–10 min"
    "LTC" -> "~5–15 min"
    else -> "~2–5 min"
}

internal fun defaultCryptApiNetworks(gw: MarketplaceGateways, config: AppConfig): List<CryptApiNetworkInfo> {
    val ltcMinUsd = max(HARD_MIN_DEPOSIT_USD, max(config.depositMinLtcUsd, gw.depositMinLtcUsd))
    val polyMinUsd = max(HARD_MIN_DEPOSIT_USD, max(config.depositMinPolygonUsd, gw.depositMinPolygonUsd))
    val bepMinUsd = max(HARD_MIN_DEPOSIT_USD, max(config.depositMinBep20Usd, gw.depositMinBep20Usd))
    val ercMinUsd = max(HARD_MIN_DEPOSIT_USD, max(config.depositMinErc20Usd, gw.depositMinErc20Usd))
    return listOf(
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
            logoUrl = config.depositLogoLtcUrl.ifBlank { gw.depositLogoLtcUrl },
            priority = config.depositPriorityLtc || gw.depositPriorityLtc,
            priceUsd = 0.0,
            cryptApiMinCoin = 0.002,
            minimumCoin = 0.002,
            minimumUsd = ltcMinUsd,
            estimatedFeeUsd = 0.02,
            serviceFeePercent = 1.0,
            etaLabel = "~5–15 min",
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
            logoUrl = config.depositLogoPolygonUrl.ifBlank { gw.depositLogoPolygonUrl },
            priority = config.depositPriorityPolygon || gw.depositPriorityPolygon,
            priceUsd = 1.0,
            cryptApiMinCoin = 0.5,
            minimumCoin = max(0.5, polyMinUsd),
            minimumUsd = polyMinUsd,
            estimatedFeeUsd = 0.03,
            serviceFeePercent = 1.0,
            etaLabel = "~1–2 min",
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
            logoUrl = config.depositLogoBep20Url.ifBlank { gw.depositLogoBep20Url },
            priority = config.depositPriorityBep20 || gw.depositPriorityBep20,
            priceUsd = 1.0,
            cryptApiMinCoin = 1.0,
            minimumCoin = max(1.0, bepMinUsd),
            minimumUsd = bepMinUsd,
            estimatedFeeUsd = 0.05,
            serviceFeePercent = 1.0,
            etaLabel = "~1–3 min",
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
            logoUrl = config.depositLogoErc20Url.ifBlank { gw.depositLogoErc20Url },
            priority = config.depositPriorityErc20 || gw.depositPriorityErc20,
            priceUsd = 1.0,
            cryptApiMinCoin = 2.0,
            minimumCoin = max(2.0, ercMinUsd),
            minimumUsd = ercMinUsd,
            estimatedFeeUsd = 1.25,
            serviceFeePercent = 1.0,
            etaLabel = "~5–10 min",
        ),
    )
}

private fun ceilCoin(value: Double, decimals: Int): Double {
    if (!value.isFinite() || value <= 0.0) return 0.0
    val f = 10.0.pow(decimals)
    return ceil(value * f - 1e-9) / f
}

private fun fmtUsdt(amount: Double, decimals: Int = 2): String =
    String.format(Locale.US, "%.${decimals}f", amount.coerceAtLeast(0.0))

internal fun fmtCoin(amount: Double, decimals: Int): String =
    String.format(Locale.US, "%.${decimals}f", amount.coerceAtLeast(0.0))

internal fun fmtCoinCompact(amount: Double, maxDecimals: Int): String {
    val s = String.format(Locale.US, "%.${maxDecimals}f", amount.coerceAtLeast(0.0))
    return if (s.contains(".")) s.trimEnd('0').let { if (it.endsWith(".")) "${it}00" else it } else s
}

private fun decodeBase64Bitmap(raw: String) = runCatching {
    val clean = raw.substringAfter("base64,", raw).trim()
    if (clean.isBlank()) return@runCatching null
    val bytes = Base64.decode(clean, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
}.getOrNull()
