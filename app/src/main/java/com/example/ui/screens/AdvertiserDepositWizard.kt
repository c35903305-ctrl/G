package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SupportAgent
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ProfitCalculator
import com.example.data.model.AppConfig
import com.example.data.remote.BackendApiClient
import com.example.ui.components.SoftTextField
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.RoseError
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale
import kotlin.math.max

private const val WIZARD_MIN_USD = 0.10
private val BinanceGold = Color(0xFFF0B90B)
private val BkashBrand = Color(0xFFE2136E)
private val NagadBrand = Color(0xFFF37021)
private val LtcBlue = Color(0xFF4B83C5)

private enum class DepositWizardStep {
    AMOUNT_USD,
    PAYMENT_SYSTEM,
    BINANCE_PAY,
    MFS_PROVIDER,
    MFS_INSTRUCTIONS,
    CRYPTO_COIN,
    CRYPTO_NETWORK,
    CRYPTO_PAYMENT,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvertiserDepositWizard(
    gateways: MarketplaceGateways,
    config: AppConfig,
    initialUsdToBdtRate: Double,
    isBn: Boolean,
    onExit: () -> Unit,
    onVerified: () -> Unit,
    onOpenSupport: () -> Unit,
) {
    val dark = isAppDarkTheme()
    val cardColor = if (dark) Color(0xFF1D2824) else Color.White
    val cardContentColor = MaterialTheme.colorScheme.onSurface
    val accentText = mpAccentText(dark)
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var step by remember { mutableStateOf(DepositWizardStep.AMOUNT_USD) }
    var amountText by remember { mutableStateOf("1.00") }
    var liveRateBdt by remember { mutableStateOf(if (initialUsdToBdtRate > 1.0) initialUsdToBdtRate else 120.0) }
    var rateSource by remember { mutableStateOf(gateways.usdToBdtSource) }

    var networks by remember { mutableStateOf(defaultCryptApiNetworks(gateways, config)) }
    var mfsMethods by remember { mutableStateOf(defaultMfsMethods(gateways, config, liveRateBdt)) }
    var binanceMinUsd by remember { mutableStateOf(max(WIZARD_MIN_USD, max(config.depositMinBinanceUsd, gateways.depositMinBinanceUsd))) }
    var binanceLogoUrl by remember { mutableStateOf(config.depositLogoBinanceUrl.ifBlank { gateways.depositLogoBinanceUrl }) }
    var binancePriority by remember { mutableStateOf(config.depositPriorityBinance || gateways.depositPriorityBinance) }
    var loadingMeta by remember { mutableStateOf(false) }

    var selectedCoin by remember { mutableStateOf("USDT") }
    var busyProvider by remember { mutableStateOf<String?>(null) }
    var activeMfsRequest by remember { mutableStateOf<MfsDepositRequest?>(null) }
    var activeCryptApiDeposit by remember { mutableStateOf<MarketplaceDeposit?>(null) }

    // Binance state
    var binanceOrderId by remember { mutableStateOf("") }
    var binanceIdCopied by remember { mutableStateOf(false) }
    var binanceAmtCopied by remember { mutableStateOf(false) }
    var binanceSubmitting by remember { mutableStateOf(false) }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun refreshLiveInfo() {
        loadingMeta = true
        scope.launch {
            // Load CryptAPI info (live LTC price, network minimums, ETAs)
            BackendApiClient.post("/api/marketplace/deposit/cryptapi-info", JSONObject())
                .onSuccess { res ->
                    val bMin = res.optDouble("binanceMinUsd", binanceMinUsd)
                    if (bMin > 0.0) binanceMinUsd = max(WIZARD_MIN_USD, bMin)
                    val bLogo = res.optString("binanceLogoUrl").trim()
                    if (bLogo.isNotBlank()) binanceLogoUrl = bLogo
                    if (res.has("binancePriority")) binancePriority = res.optBoolean("binancePriority", binancePriority)
                    val arr = res.optJSONArray("networks")
                    if (arr != null && arr.length() > 0) {
                        val parsed = mutableListOf<CryptApiNetworkInfo>()
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            val netKey = o.optString("network").uppercase(Locale.US)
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
                                else -> WIZARD_MIN_USD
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
                            val effMinUsd = max(WIZARD_MIN_USD, max(localMin, o.optDouble("minimumUsd", localMin)))
                            val cryptApiMinCoin = o.optDouble("cryptApiMinCoin", o.optDouble("minimumCoin", 0.0)).coerceAtLeast(0.0)
                            val effMinCoin = if (priceUsd > 0.0) max(cryptApiMinCoin, ProfitCalculator.ceilCoin(effMinUsd / priceUsd, decimals)) else cryptApiMinCoin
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
            // Load MFS info (live USD->BDT rate, source, adminEnabled, disabledReason, minimums, ETAs)
            BackendApiClient.post("/api/marketplace/deposit/mfs-info", JSONObject())
                .onSuccess { resp ->
                    if (resp.optBoolean("ok", false)) {
                        val srvRate = resp.optDouble("usdToBdtRate", liveRateBdt)
                        if (srvRate > 1.0) liveRateBdt = srvRate
                        val srvSrc = resp.optString("rateSource").trim()
                        if (srvSrc.isNotBlank()) rateSource = srvSrc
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
                            if (list.isNotEmpty()) mfsMethods = list
                        }
                    }
                }
            loadingMeta = false
        }
    }

    LaunchedEffect(Unit) { refreshLiveInfo() }

    fun goBack() {
        errorMsg = null
        feedbackMsg = null
        step = when (step) {
            DepositWizardStep.AMOUNT_USD -> { onExit(); return }
            DepositWizardStep.PAYMENT_SYSTEM -> DepositWizardStep.AMOUNT_USD
            DepositWizardStep.BINANCE_PAY -> DepositWizardStep.PAYMENT_SYSTEM
            DepositWizardStep.MFS_PROVIDER -> DepositWizardStep.PAYMENT_SYSTEM
            DepositWizardStep.MFS_INSTRUCTIONS -> { activeMfsRequest = null; DepositWizardStep.MFS_PROVIDER }
            DepositWizardStep.CRYPTO_COIN -> DepositWizardStep.PAYMENT_SYSTEM
            DepositWizardStep.CRYPTO_NETWORK -> DepositWizardStep.CRYPTO_COIN
            DepositWizardStep.CRYPTO_PAYMENT -> { activeCryptApiDeposit = null; DepositWizardStep.CRYPTO_NETWORK }
        }
    }

    BackHandler { goBack() }

    // Delegate Step 4 (MFS Instructions) to existing verified instruction + TrxID screen (NO timer)
    if (step == DepositWizardStep.MFS_INSTRUCTIONS && activeMfsRequest != null) {
        AdvertiserMfsDepositPage(
            gateways = gateways,
            config = config,
            usdToBdtRate = liveRateBdt,
            initialRequest = activeMfsRequest,
            isBn = isBn,
            onBack = { goBack() },
            onVerified = onVerified,
            onOpenSupport = onOpenSupport,
        )
        return
    }

    // Delegate Step 5 (Crypto Payment QR / Address / Timer) to existing verified session screen
    if (step == DepositWizardStep.CRYPTO_PAYMENT && activeCryptApiDeposit != null) {
        AdvertiserCryptoInstantPage(
            gateways = gateways,
            config = config,
            initialDeposit = activeCryptApiDeposit,
            initialAmountText = amountText,
            usdToBdtRate = liveRateBdt,
            isBn = isBn,
            onBack = { goBack() },
            onSelectBinance = { _, _, _ -> },
            onVerified = onVerified,
            onOpenSupport = onOpenSupport,
        )
        return
    }

    val enteredUsd = amountText.trim().toDoubleOrNull() ?: 0.0
    val exactBdtCeil = ProfitCalculator.ceilBdt(enteredUsd * liveRateBdt)
    val exactUsdtCeil = ProfitCalculator.ceil2(enteredUsd)

    val binanceAvailable = config.depositBinanceEnabled && gateways.binanceEnabled && gateways.binanceConfigured
    val mfsAnyAvailable = mfsMethods.any { it.enabled && it.configured }
    val mfsMinUsd = mfsMethods.filter { it.enabled && it.configured }.minOfOrNull { it.minAmountUsd }
        ?: mfsMethods.minOfOrNull { it.minAmountUsd } ?: 0.20
    val mfsMinBdt = mfsMethods.filter { it.enabled && it.configured }.minOfOrNull { it.minAmountBdt }
        ?: mfsMethods.minOfOrNull { it.minAmountBdt } ?: 20.0
    val mfsDisabledReason = when {
        mfsAnyAvailable -> ""
        mfsMethods.any { it.adminEnabled && !it.configured } -> "NUMBER_NOT_SET"
        else -> "ADMIN_DISABLED"
    }
    val cryptoAvailable = networks.any { it.enabled && it.configured }
    val cryptoMinUsd = networks.filter { it.enabled && it.configured }.minOfOrNull { it.minimumUsd }
        ?: networks.minOfOrNull { it.minimumUsd } ?: 0.25

    val (stepIndex, totalSteps, headerTitle, headerSub) = when (step) {
        DepositWizardStep.AMOUNT_USD -> WizardHeaderMeta(
            1, 3,
            if (isBn) "ইনস্ট্যান্ট ডিপোজিট" else "Instant Deposit",
            if (isBn) "ধাপ ১: USD পরিমাণ লিখুন" else "Step 1: Enter deposit amount in USD",
        )
        DepositWizardStep.PAYMENT_SYSTEM -> WizardHeaderMeta(
            2, 3,
            if (isBn) "পেমেন্ট সিস্টেম বাছুন" else "Choose Payment System",
            if (isBn) "ডিপোজিট: ${formatUsd(enteredUsd, 2)}" else "Depositing ${formatUsd(enteredUsd, 2)} USD",
        )
        DepositWizardStep.BINANCE_PAY -> WizardHeaderMeta(
            3, 3,
            "Binance Pay",
            if (isBn) "ইনস্ট্যান্ট • নো ফি • শুধুমাত্র USDT" else "Instant • No Fee • USDT ONLY",
        )
        DepositWizardStep.MFS_PROVIDER -> WizardHeaderMeta(
            3, 4,
            if (isBn) "মোবাইল ব্যাংকিং" else "Mobile Banking",
            if (isBn) "পাঠাতে হবে: ৳$exactBdtCeil (${formatUsd(enteredUsd, 2)})" else "Exact send: ৳$exactBdtCeil for ${formatUsd(enteredUsd, 2)}",
        )
        DepositWizardStep.CRYPTO_COIN -> WizardHeaderMeta(
            3, 5,
            if (isBn) "কয়েন নির্বাচন করুন" else "Select Coin",
            if (isBn) "ডিপোজিট: ${formatUsd(enteredUsd, 2)} USD" else "Depositing ${formatUsd(enteredUsd, 2)} USD",
        )
        DepositWizardStep.CRYPTO_NETWORK -> WizardHeaderMeta(
            4, 5,
            if (isBn) "$selectedCoin নেটওয়ার্ক" else "Select $selectedCoin Network",
            if (isBn) "ডিপোজিট: ${formatUsd(enteredUsd, 2)} USD" else "Depositing ${formatUsd(enteredUsd, 2)} USD",
        )
        else -> WizardHeaderMeta(1, 3, "Deposit", "")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header with back arrow + step indicator
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = { goBack() },
                modifier = Modifier.testTag("wizard_back_btn"),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(headerTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(headerSub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(
                onClick = { refreshLiveInfo() },
                enabled = !loadingMeta,
                modifier = Modifier.testTag("wizard_refresh_btn"),
            ) {
                if (loadingMeta) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = accentText)
                else Icon(Icons.Filled.Refresh, contentDescription = "Refresh rates", tint = accentText)
            }
        }

        // Progress bar dots
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 1..totalSteps) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(
                            if (i <= stepIndex) MpDeepEmerald
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        ),
                )
            }
        }

        when (step) {
            // STEP 1: Enter Amount in USD
            DepositWizardStep.AMOUNT_USD -> {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = cardColor,
                    contentColor = cardContentColor,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            text = if (isBn) "আপনি কত USD ডিপোজিট করতে চান?" else "How much USD do you want to deposit?",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        SoftTextField(
                            value = amountText,
                            onValueChange = { raw ->
                                amountText = raw.filter { it.isDigit() || it == '.' }.take(10)
                                errorMsg = null
                            },
                            label = if (isBn) "ডিপোজিট পরিমাণ (USD / $)" else "Deposit Amount (USD / $)",
                            placeholder = "1.00",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            testTag = "wizard_usd_amount_input",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("0.10", "0.50", "1", "5", "10", "25").forEach { preset ->
                                val active = amountText == preset || (preset == "1" && amountText == "1.00")
                                Surface(
                                    onClick = { amountText = preset; errorMsg = null },
                                    shape = CircleShape,
                                    color = if (active) MpDeepEmerald else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.height(48.dp).testTag("wizard_usd_preset_$preset"),
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                                        Text(
                                            text = "$$preset",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }

                        // Live market conversion preview (CEIL)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MpDeepEmerald.copy(alpha = if (dark) 0.22f else 0.08f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (isBn) "মোবাইল ব্যাংকিং এ পাঠাতে হবে" else "Mobile Banking (CEIL)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = if (enteredUsd > 0.0) "৳$exactBdtCeil" else "৳0",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = accentText,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (isBn) "Binance / USDT সমমান" else "USDT Equivalent",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "${String.format(Locale.US, "%.2f", exactUsdtCeil)} USDT",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = cardContentColor,
                                    )
                                }
                                Text(
                                    text = (if (isBn) "লাইভ রেট: $1 = ৳" else "Live rate: $1 = ৳") +
                                        String.format(Locale.US, "%.2f", liveRateBdt) +
                                        if (rateSource.isNotBlank()) " • $rateSource" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (enteredUsd in 0.0001..0.0999) {
                            Text(
                                text = if (isBn) "সর্বনিম্ন ডিপোজিট $0.10 USD" else "Minimum deposit is $0.10 USD",
                                style = MaterialTheme.typography.bodySmall,
                                color = RoseError,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        Button(
                            onClick = {
                                if (enteredUsd < WIZARD_MIN_USD) {
                                    errorMsg = if (isBn) "কমপক্ষে $0.10 USD লিখুন।" else "Please enter at least $0.10 USD."
                                    return@Button
                                }
                                errorMsg = null
                                step = DepositWizardStep.PAYMENT_SYSTEM
                            },
                            enabled = enteredUsd >= WIZARD_MIN_USD,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("wizard_amount_continue_btn"),
                        ) {
                            Text(
                                if (isBn) "পরবর্তী ধাপ: পেমেন্ট সিস্টেম" else "Continue to Payment System",
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // STEP 2: Payment System Selection (3 Matching Uniform Cards)
            DepositWizardStep.PAYMENT_SYSTEM -> {
                Text(
                    text = if (isBn) "আপনার সুবিধামতো পেমেন্ট সিস্টেম বেছে নিন:" else "Select a payment system for ${formatUsd(enteredUsd, 2)}:",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // 1) Binance Pay
                val binMeets = enteredUsd >= binanceMinUsd
                val binOk = binanceAvailable && binMeets
                WizardOptionCard(
                    title = "Binance Pay",
                    subtitle = if (isBn) "Pay ID ট্রান্সফার • অর্ডার আইডি যাচাই" else "Send via Pay ID & verify Order ID",
                    etaLabel = gateways.binanceEtaLabel.ifBlank { "Instant" },
                    tags = listOf(
                        WizardTag(if (isBn) "নো ফি" else "No Fee", MpDeepEmerald),
                        WizardTag("USDT ONLY", RoseError),
                    ),
                    minLabel = (if (isBn) "মিনিমাম: " else "Min: ") + formatUsd(binanceMinUsd, 2),
                    exactSendLabel = if (binMeets) "${if (isBn) "পাঠাতে হবে: " else "Send: "}${String.format(Locale.US, "%.2f", exactUsdtCeil)} USDT" else null,
                    unavailableText = if (!binanceAvailable) (if (isBn) "সাময়িকভাবে বন্ধ আছে" else "Temporarily unavailable")
                    else if (!binMeets) (if (isBn) "কমপক্ষে ${formatUsd(binanceMinUsd, 2)} প্রয়োজন" else "Need at least ${formatUsd(binanceMinUsd, 2)}")
                    else null,
                    recommended = binancePriority,
                    enabled = binOk,
                    accentColor = BinanceGold,
                    avatar = {
                        DepositMethodAvatar(
                            logoUrl = binanceLogoUrl,
                            fallbackText = "BNB",
                            badgeColor = BinanceGold,
                            sizeDp = 46.dp,
                        )
                    },
                    isBn = isBn,
                    dark = dark,
                    testTag = "wizard_system_binance",
                    onClick = {
                        errorMsg = null
                        feedbackMsg = null
                        step = DepositWizardStep.BINANCE_PAY
                    },
                )

                // 2) Mobile Banking (bKash / Nagad)
                val mfsMeets = enteredUsd >= mfsMinUsd
                val mfsOk = mfsAnyAvailable && mfsMeets
                WizardOptionCard(
                    title = if (isBn) "মোবাইল ব্যাংকিং" else "Mobile Banking",
                    subtitle = "bKash • Nagad",
                    etaLabel = gateways.mfsEtaLabel.ifBlank { "~1–3 min" },
                    tags = listOf(
                        WizardTag(if (isBn) "নো ফি" else "No Fee", MpDeepEmerald),
                        WizardTag(if (isBn) "সর্বনিম্ন ডিপোজিট" else "Lowest Deposit", LtcBlue),
                    ),
                    minLabel = (if (isBn) "মিনিমাম: " else "Min: ") + "৳${String.format(Locale.US, "%.0f", mfsMinBdt)} / ${formatUsd(mfsMinUsd, 2)}",
                    exactSendLabel = if (mfsMeets) "${if (isBn) "পাঠাতে হবে: " else "Send: "}৳$exactBdtCeil" else null,
                    unavailableText = when {
                        mfsDisabledReason == "NUMBER_NOT_SET" -> if (isBn) "অ্যাডমিন সেটিংসে রিসিভিং নাম্বার সেট করা নেই" else "Receiving number not set in Admin Settings"
                        mfsDisabledReason == "ADMIN_DISABLED" -> if (isBn) "অ্যাডমিন কর্তৃক সাময়িকভাবে বন্ধ আছে" else "Temporarily disabled by admin"
                        !mfsMeets -> if (isBn) "কমপক্ষে ৳${String.format(Locale.US, "%.0f", mfsMinBdt)} (${formatUsd(mfsMinUsd, 2)}) প্রয়োজন" else "Need at least ৳${String.format(Locale.US, "%.0f", mfsMinBdt)} (${formatUsd(mfsMinUsd, 2)})"
                        else -> null
                    },
                    recommended = mfsMethods.any { it.priority && it.enabled && it.configured },
                    enabled = mfsOk,
                    accentColor = BkashBrand,
                    avatar = {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(BkashBrand.copy(alpha = if (dark) 0.28f else 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.PhoneAndroid, contentDescription = "Mobile Banking", tint = if (dark) Color(0xFFFF88B9) else BkashBrand, modifier = Modifier.size(24.dp))
                        }
                    },
                    isBn = isBn,
                    dark = dark,
                    testTag = "wizard_system_mfs",
                    onClick = {
                        errorMsg = null
                        step = DepositWizardStep.MFS_PROVIDER
                    },
                )

                // 3) Crypto (USDT / LTC)
                val cryptoMeets = enteredUsd >= cryptoMinUsd
                val cryptoOk = cryptoAvailable && cryptoMeets
                WizardOptionCard(
                    title = "Crypto",
                    subtitle = "USDT (BEP20 / Polygon / ERC20) • Litecoin (LTC)",
                    etaLabel = "~1–15 min",
                    tags = listOf(
                        WizardTag(if (isBn) "অটো ভেরিফাই" else "Auto Verify", MpDeepEmerald),
                    ),
                    minLabel = (if (isBn) "মিনিমাম: " else "Min: ") + formatUsd(cryptoMinUsd, 2),
                    exactSendLabel = null,
                    unavailableText = if (!cryptoAvailable) (if (isBn) "সাময়িকভাবে বন্ধ আছে" else "Temporarily unavailable")
                    else if (!cryptoMeets) (if (isBn) "কমপক্ষে ${formatUsd(cryptoMinUsd, 2)} প্রয়োজন" else "Need at least ${formatUsd(cryptoMinUsd, 2)}")
                    else null,
                    recommended = false,
                    enabled = cryptoOk,
                    accentColor = MpDeepEmerald,
                    avatar = {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(MpDeepEmerald.copy(alpha = if (dark) 0.28f else 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.CurrencyBitcoin, contentDescription = "Crypto", tint = accentText, modifier = Modifier.size(24.dp))
                        }
                    },
                    isBn = isBn,
                    dark = dark,
                    testTag = "wizard_system_crypto",
                    onClick = {
                        errorMsg = null
                        step = DepositWizardStep.CRYPTO_COIN
                    },
                )
            }

            // STEP 3A: Binance Pay Instructions + Order ID Verify
            DepositWizardStep.BINANCE_PAY -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = RoseError.copy(alpha = if (dark) 0.18f else 0.10f),
                    border = BorderStroke(1.dp, RoseError.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = RoseError, modifier = Modifier.size(20.dp))
                        Text(
                            text = if (isBn) "শুধুমাত্র USDT পাঠান (USDT ONLY)! কোনো ফি কাটা হয় না।" else "Send USDT ONLY via Binance Pay! Zero processing fee ($0.00 fee).",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = cardContentColor,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardColor,
                    contentColor = cardContentColor,
                    border = BorderStroke(1.dp, BinanceGold.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        WizardCopyRow(
                            label = if (isBn) "Binance Pay ID" else "Binance Pay ID",
                            value = gateways.binancePayId,
                            copied = binanceIdCopied,
                            accent = MpDeepEmerald,
                            dark = dark,
                            testTag = "wizard_binance_copy_id",
                            onCopy = { clipboard.setText(AnnotatedString(gateways.binancePayId)); binanceIdCopied = true },
                        )
                        WizardCopyRow(
                            label = if (isBn) "পাঠানোর সঠিক পরিমাণ (USDT)" else "Exact Amount to Send (USDT)",
                            value = String.format(Locale.US, "%.2f", exactUsdtCeil),
                            displayValue = "${String.format(Locale.US, "%.2f", exactUsdtCeil)} USDT",
                            copied = binanceAmtCopied,
                            accent = MpDeepEmerald,
                            dark = dark,
                            testTag = "wizard_binance_copy_amt",
                            onCopy = { clipboard.setText(AnnotatedString(String.format(Locale.US, "%.2f", exactUsdtCeil))); binanceAmtCopied = true },
                        )
                        Text(
                            text = if (isBn) {
                                "১. উপরের Binance Pay ID তে ঠিক ${String.format(Locale.US, "%.2f", exactUsdtCeil)} USDT পাঠান।\n২. ট্রান্সফার হিস্টোরি থেকে Order ID কপি করে নিচে বসান।"
                            } else {
                                "1. Send exactly ${String.format(Locale.US, "%.2f", exactUsdtCeil)} USDT to the Binance Pay ID above.\n2. Copy the Order ID from Binance Pay history and paste it below."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardColor,
                    contentColor = cardContentColor,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SoftTextField(
                            value = binanceOrderId,
                            onValueChange = { binanceOrderId = it.trim().take(64); errorMsg = null },
                            label = if (isBn) "Binance Pay Order ID *" else "Binance Pay Order ID *",
                            placeholder = if (isBn) "অর্ডার আইডি পেস্ট করুন" else "Paste Order ID from Binance history",
                            singleLine = true,
                            testTag = "wizard_binance_order_input",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        feedbackMsg?.let { msg ->
                            Surface(shape = RoundedCornerShape(12.dp), color = MpDeepEmerald.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                                Text(msg, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall, color = accentText, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        errorMsg?.let { msg ->
                            Surface(shape = RoundedCornerShape(12.dp), color = RoseError.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                                Text(msg, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall, color = RoseError, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Button(
                            onClick = {
                                if (binanceOrderId.trim().length < 6) {
                                    errorMsg = if (isBn) "সঠিক Binance Pay Order ID দিন।" else "Enter a valid Binance Pay Order ID."
                                    return@Button
                                }
                                binanceSubmitting = true
                                errorMsg = null
                                feedbackMsg = null
                                scope.launch {
                                    BackendApiClient.post(
                                        "/api/marketplace/deposit/binance-verify",
                                        JSONObject()
                                            .put("amountUsd", exactUsdtCeil)
                                            .put("orderId", binanceOrderId.trim()),
                                    ).onSuccess { resp ->
                                        if (!resp.optBoolean("ok", false)) {
                                            errorMsg = resp.optString("error").ifBlank {
                                                if (isBn) "পেমেন্টটি এখন যাচাই করা যায়নি। আপনার Order ID ও পরিমাণ মিলিয়ে আবার চেষ্টা করুন।"
                                                else "Could not verify right now. Please check your Order ID and USDT amount and try again."
                                            }
                                        } else {
                                            val credited = resp.optDouble("amountUsd", exactUsdtCeil)
                                            feedbackMsg = if (isBn) {
                                                "পেমেন্ট যাচাই হয়েছে! ${formatUsd(credited, 2)} আপনার ওয়ালেটে যোগ হয়েছে।"
                                            } else {
                                                "Payment verified! ${formatUsd(credited, 2)} credited to your wallet."
                                            }
                                            binanceOrderId = ""
                                            onVerified()
                                        }
                                    }.onFailure { err ->
                                        errorMsg = err.message ?: if (isBn) "একটু পর আবার চেষ্টা করুন।" else "Please try again shortly."
                                    }
                                    binanceSubmitting = false
                                }
                            },
                            enabled = !binanceSubmitting && binanceAvailable && binanceOrderId.trim().length >= 6,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("wizard_binance_verify_btn"),
                        ) {
                            if (binanceSubmitting) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            else {
                                Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (isBn) "পেমেন্ট যাচাই করুন" else "Verify Binance Payment", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // STEP 3B: Mobile Banking Provider Selection (bKash / Nagad)
            DepositWizardStep.MFS_PROVIDER -> {
                errorMsg?.let { msg ->
                    Surface(shape = RoundedCornerShape(14.dp), color = RoseError.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                        Text(msg, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = RoseError, fontWeight = FontWeight.SemiBold)
                    }
                }

                mfsMethods.sortedWith(compareByDescending<MfsMethodInfo> { it.priority }.thenByDescending { it.enabled }).forEach { method ->
                    val isBkash = method.provider == "BKASH"
                    val accent = if (isBkash) BkashBrand else NagadBrand
                    val meetsMin = exactBdtCeil >= method.minAmountBdt
                    val clickable = method.enabled && method.configured && meetsMin && busyProvider == null
                    val unavailableMsg = when {
                        method.disabledReason == "NUMBER_NOT_SET" -> if (isBn) "অ্যাডমিন সেটিংসে ${method.label} নাম্বার সেট করা নেই" else "${method.label} receiving number not set in Admin Settings"
                        method.disabledReason == "ADMIN_DISABLED" -> if (isBn) "অ্যাডমিন কর্তৃক বন্ধ আছে" else "Disabled by admin"
                        !method.enabled || !method.configured -> if (isBn) "সাময়িকভাবে বন্ধ আছে" else "Temporarily unavailable"
                        !meetsMin -> if (isBn) "কমপক্ষে ৳${String.format(Locale.US, "%.0f", method.minAmountBdt)} প্রয়োজন" else "Need at least ৳${String.format(Locale.US, "%.0f", method.minAmountBdt)}"
                        else -> null
                    }
                    WizardOptionCard(
                        title = method.label,
                        subtitle = if (isBn) "কোনো সময়সীমা নেই • অটো SMS ভেরিফাই" else "No expiry • Auto SMS verify",
                        etaLabel = method.etaLabel,
                        tags = listOf(
                            WizardTag(if (isBn) "নো ফি" else "No Fee", MpDeepEmerald),
                            WizardTag(if (isBn) "সর্বনিম্ন ডিপোজিট" else "Lowest Deposit", LtcBlue),
                        ),
                        minLabel = (if (isBn) "মিনিমাম: " else "Min: ") + "৳${String.format(Locale.US, "%.0f", method.minAmountBdt)} / ${formatUsd(method.minAmountUsd, 2)}",
                        exactSendLabel = if (meetsMin) "${if (isBn) "পাঠাতে হবে: " else "Exact send: "}৳$exactBdtCeil" else null,
                        unavailableText = unavailableMsg,
                        recommended = method.priority,
                        enabled = clickable,
                        loading = busyProvider == method.provider,
                        accentColor = accent,
                        avatar = {
                            DepositMethodAvatar(
                                logoUrl = method.logoUrl,
                                fallbackText = if (isBkash) "bK" else "NG",
                                badgeColor = accent,
                                sizeDp = 46.dp,
                            )
                        },
                        isBn = isBn,
                        dark = dark,
                        testTag = "wizard_mfs_${method.provider.lowercase(Locale.US)}",
                        onClick = {
                            busyProvider = method.provider
                            errorMsg = null
                            scope.launch {
                                BackendApiClient.post(
                                    "/api/marketplace/deposit/mfs-init",
                                    JSONObject()
                                        .put("provider", method.provider)
                                        .put("amountUsd", enteredUsd),
                                ).onSuccess { resp ->
                                    val reqObj = resp.optJSONObject("request")
                                    if (resp.optBoolean("ok", false) && reqObj != null) {
                                        activeMfsRequest = parseMfsDepositRequest(reqObj)
                                        step = DepositWizardStep.MFS_INSTRUCTIONS
                                    } else {
                                        errorMsg = resp.optString("error").ifBlank {
                                            if (isBn) "অনুরোধ তৈরি করা যায়নি। আবার চেষ্টা করুন।" else "Could not create deposit request."
                                        }
                                    }
                                }.onFailure { err ->
                                    errorMsg = err.message ?: if (isBn) "সংযোগ সমস্যা হয়েছে।" else "Connection failed."
                                }
                                busyProvider = null
                            }
                        },
                    )
                }
            }

            // STEP 3C: Crypto Coin Selection (USDT / LTC)
            DepositWizardStep.CRYPTO_COIN -> {
                val usdtNets = networks.filter { it.isStablecoin }
                val ltcNet = networks.firstOrNull { it.network == "LTC" }
                val usdtAvail = usdtNets.any { it.enabled && it.configured }
                val usdtMinUsd = usdtNets.filter { it.enabled && it.configured }.minOfOrNull { it.minimumUsd }
                    ?: usdtNets.minOfOrNull { it.minimumUsd } ?: 0.50
                val ltcPrice = (ltcNet?.priceUsd ?: 0.0).let { if (it.isFinite() && it > 0.0) it else 0.0 }
                val ltcAvail = (ltcNet?.enabled == true && ltcNet.configured && ltcPrice > 0.0)
                val ltcMinUsd = ltcNet?.minimumUsd ?: 0.25
                val ltcExactCoin = if (ltcPrice > 0.0) ProfitCalculator.ceilCoin(enteredUsd / ltcPrice, 8) else 0.0

                WizardOptionCard(
                    title = "USDT",
                    subtitle = "Tether USD • BEP20, Polygon, ERC20",
                    etaLabel = "~1–10 min",
                    tags = listOf(
                        WizardTag(if (isBn) "স্টেবলকয়েন" else "Stablecoin", MpDeepEmerald),
                    ),
                    minLabel = (if (isBn) "মিনিমাম: " else "Min: ") + formatUsd(usdtMinUsd, 2),
                    exactSendLabel = if (enteredUsd >= usdtMinUsd) "${if (isBn) "প্রায়: " else "≈ "}${String.format(Locale.US, "%.2f", exactUsdtCeil)} USDT" else null,
                    unavailableText = if (!usdtAvail) (if (isBn) "সাময়িকভাবে বন্ধ আছে" else "Temporarily unavailable")
                    else if (enteredUsd < usdtMinUsd) (if (isBn) "কমপক্ষে ${formatUsd(usdtMinUsd, 2)} প্রয়োজন" else "Need at least ${formatUsd(usdtMinUsd, 2)}")
                    else null,
                    recommended = usdtNets.any { it.priority },
                    enabled = usdtAvail && enteredUsd >= usdtMinUsd,
                    accentColor = MpDeepEmerald,
                    avatar = {
                        DepositMethodAvatar(
                            logoUrl = usdtNets.firstOrNull { it.logoUrl.isNotBlank() }?.logoUrl.orEmpty(),
                            fallbackText = "USDT",
                            badgeColor = MpDeepEmerald,
                            sizeDp = 46.dp,
                        )
                    },
                    isBn = isBn,
                    dark = dark,
                    testTag = "wizard_coin_usdt",
                    onClick = {
                        selectedCoin = "USDT"
                        errorMsg = null
                        step = DepositWizardStep.CRYPTO_NETWORK
                    },
                )

                WizardOptionCard(
                    title = "Litecoin (LTC)",
                    subtitle = if (ltcPrice > 0.0) "1 LTC ≈ ${formatUsd(ltcPrice, 2)}" else if (isBn) "লাইভ রেট লোড হচ্ছে..." else "Loading live rate...",
                    etaLabel = ltcNet?.etaLabel?.ifBlank { "~5–15 min" } ?: "~5–15 min",
                    tags = listOf(
                        WizardTag(if (isBn) "কম ফি" else "Low Fee", LtcBlue),
                    ),
                    minLabel = (if (isBn) "মিনিমাম: " else "Min: ") + formatUsd(ltcMinUsd, 2),
                    exactSendLabel = if (ltcPrice > 0.0 && enteredUsd >= ltcMinUsd) "${if (isBn) "পাঠাতে হবে: " else "≈ "}${fmtCoinCompact(ltcExactCoin, 6)} LTC" else null,
                    unavailableText = if (ltcNet?.enabled == false || ltcNet?.configured == false) (if (isBn) "সাময়িকভাবে বন্ধ আছে" else "Temporarily unavailable")
                    else if (ltcPrice <= 0.0) (if (isBn) "লাইভ রেট লোড হচ্ছে..." else "Loading live rate...")
                    else if (enteredUsd < ltcMinUsd) (if (isBn) "কমপক্ষে ${formatUsd(ltcMinUsd, 2)} প্রয়োজন" else "Need at least ${formatUsd(ltcMinUsd, 2)}")
                    else null,
                    recommended = ltcNet?.priority == true,
                    enabled = ltcAvail && enteredUsd >= ltcMinUsd,
                    accentColor = LtcBlue,
                    avatar = {
                        DepositMethodAvatar(
                            logoUrl = ltcNet?.logoUrl.orEmpty(),
                            fallbackText = "LTC",
                            badgeColor = LtcBlue,
                            sizeDp = 46.dp,
                        )
                    },
                    isBn = isBn,
                    dark = dark,
                    testTag = "wizard_coin_ltc",
                    onClick = {
                        selectedCoin = "LTC"
                        errorMsg = null
                        step = DepositWizardStep.CRYPTO_NETWORK
                    },
                )
            }

            // STEP 4C: Crypto Network Selection (for chosen coin)
            DepositWizardStep.CRYPTO_NETWORK -> {
                errorMsg?.let { msg ->
                    Surface(shape = RoundedCornerShape(14.dp), color = RoseError.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                        Text(msg, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = RoseError, fontWeight = FontWeight.SemiBold)
                    }
                }

                val filtered = networks
                    .filter { if (selectedCoin == "LTC") it.network == "LTC" else it.isStablecoin }
                    .sortedWith(compareByDescending<CryptApiNetworkInfo> { it.priority }.thenByDescending { it.enabled && it.configured }.thenBy { it.estimatedFeeUsd })

                filtered.forEach { net ->
                    val price = if (net.isStablecoin) 1.0 else net.priceUsd
                    val sendCoin = if (price > 0.0) ProfitCalculator.ceilCoin(enteredUsd / price, net.decimals) else 0.0
                    val meetsUsd = enteredUsd >= net.minimumUsd && (price <= 0.0 || sendCoin >= net.cryptApiMinCoin)
                    val clickable = net.enabled && net.configured && price > 0.0 && meetsUsd && busyProvider == null
                    val estFee = enteredUsd * (net.serviceFeePercent / 100.0) + net.estimatedFeeUsd
                    val estNet = max(0.0, enteredUsd - estFee)
                    val accent = if (net.network == "LTC") LtcBlue else MpDeepEmerald

                    WizardOptionCard(
                        title = net.label,
                        subtitle = "${net.chainName} • ${if (isBn) "ফি ≈ " else "Fee ≈ "}${formatUsd(net.estimatedFeeUsd, 2)} + ${net.serviceFeePercent}%",
                        etaLabel = net.etaLabel.ifBlank { defaultCryptApiEta(net.network) },
                        tags = listOf(
                            WizardTag(if (isBn) "অটো ভেরিফাই" else "Auto Verify", accent),
                        ),
                        minLabel = (if (isBn) "মিনিমাম: " else "Min: ") +
                            "${formatUsd(net.minimumUsd, 2)} (${fmtCoinCompact(net.minimumCoin, if (net.isStablecoin) 2 else 6)} ${net.symbol})",
                        exactSendLabel = if (meetsUsd && sendCoin > 0.0) {
                            "${if (isBn) "পাঠান: " else "Send: "}${fmtCoin(sendCoin, net.decimals)} ${net.symbol} • ${if (isBn) "নেট ≈ " else "Net ≈ "}${formatUsd(estNet, 2)}"
                        } else null,
                        unavailableText = if (!net.enabled || !net.configured) (if (isBn) "সাময়িকভাবে বন্ধ আছে" else "Temporarily unavailable")
                        else if (price <= 0.0) (if (isBn) "লাইভ রেট লোড হচ্ছে..." else "Loading live rate...")
                        else if (!meetsUsd) (if (isBn) "কমপক্ষে ${formatUsd(net.minimumUsd, 2)} প্রয়োজন" else "Need at least ${formatUsd(net.minimumUsd, 2)}")
                        else null,
                        recommended = net.priority,
                        enabled = clickable,
                        loading = busyProvider == net.network,
                        accentColor = accent,
                        avatar = {
                            DepositMethodAvatar(
                                logoUrl = net.logoUrl,
                                fallbackText = if (net.network == "LTC") "LTC" else net.network.take(3),
                                badgeColor = accent,
                                sizeDp = 46.dp,
                            )
                        },
                        isBn = isBn,
                        dark = dark,
                        testTag = "wizard_net_${net.network.lowercase(Locale.US)}",
                        onClick = {
                            busyProvider = net.network
                            errorMsg = null
                            scope.launch {
                                BackendApiClient.post(
                                    "/api/marketplace/deposit/cryptapi-init",
                                    JSONObject()
                                        .put("network", net.network)
                                        .put("amountCoin", sendCoin)
                                        .put("amountUsd", enteredUsd),
                                ).onSuccess { res ->
                                    val depObj = res.optJSONObject("deposit")
                                    if (res.optBoolean("ok", false) && depObj != null) {
                                        activeCryptApiDeposit = parseMarketplaceDeposit(depObj)
                                        step = DepositWizardStep.CRYPTO_PAYMENT
                                    } else {
                                        errorMsg = res.optString("error").ifBlank {
                                            if (isBn) "পেমেন্ট অ্যাড্রেস তৈরি করা যায়নি।" else "Could not create payment address."
                                        }
                                    }
                                }.onFailure { err ->
                                    errorMsg = err.message ?: if (isBn) "নেটওয়ার্ক ত্রুটি হয়েছে।" else "Could not start deposit. Try again."
                                }
                                busyProvider = null
                            }
                        },
                    )
                }
            }

            else -> Unit
        }

        TextButton(
            onClick = onOpenSupport,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("wizard_support_btn"),
        ) {
            Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (isBn) "সমস্যা হলে সাপোর্টে যোগাযোগ করুন" else "Need help? Contact support for manual deposit.",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(14.dp))
    }
}

private data class WizardHeaderMeta(
    val stepIndex: Int,
    val totalSteps: Int,
    val title: String,
    val subtitle: String,
)

private data class WizardTag(val text: String, val color: Color)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WizardOptionCard(
    title: String,
    subtitle: String,
    etaLabel: String,
    tags: List<WizardTag>,
    minLabel: String,
    exactSendLabel: String?,
    unavailableText: String?,
    recommended: Boolean,
    enabled: Boolean,
    loading: Boolean = false,
    accentColor: Color,
    avatar: @Composable () -> Unit,
    isBn: Boolean,
    dark: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val cardColor = if (dark) Color(0xFF1D2824) else Color.White
    val contentColor = MaterialTheme.colorScheme.onSurface
    val accentText = mpAccentText(dark)

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(20.dp),
        color = cardColor,
        contentColor = contentColor,
        shadowElevation = if (enabled) 2.dp else 0.dp,
        border = BorderStroke(
            width = if (recommended && enabled) 1.5.dp else 1.dp,
            color = if (enabled) accentColor.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled || loading) 1f else 0.50f)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            avatar()
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (recommended) {
                        Surface(shape = RoundedCornerShape(6.dp), color = AmberGold.copy(alpha = 0.20f)) {
                            Row(modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(Icons.Filled.Star, contentDescription = null, tint = AmberGold, modifier = Modifier.size(11.dp))
                                Text(if (isBn) "টপ" else "Top", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (dark) AmberGold else Color(0xFF8A6500))
                            }
                        }
                    }
                }
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // ETA tag on EVERY method card
                    Surface(shape = RoundedCornerShape(6.dp), color = MpDeepEmerald.copy(alpha = if (dark) 0.28f else 0.12f)) {
                        Row(modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(if (etaLabel.equals("Instant", true)) Icons.Filled.Bolt else Icons.Filled.Schedule, contentDescription = null, tint = accentText, modifier = Modifier.size(11.dp))
                            Text(etaLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = accentText)
                        }
                    }
                    tags.forEach { t ->
                        Surface(shape = RoundedCornerShape(6.dp), color = t.color.copy(alpha = if (dark) 0.24f else 0.12f)) {
                            Text(t.text, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = t.color)
                        }
                    }
                }

                // Bold minimum deposit pill
                Text(
                    text = minLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (unavailableText != null && enabled.not()) RoseError else accentText,
                )

                if (!exactSendLabel.isNullOrBlank()) {
                    Text(
                        text = exactSendLabel,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                    )
                }
                if (!unavailableText.isNullOrBlank()) {
                    Text(
                        text = unavailableText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = RoseError,
                    )
                }
            }
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = accentColor)
            } else {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = title,
                    tint = if (enabled) accentText else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WizardCopyRow(
    label: String,
    value: String,
    displayValue: String = value,
    copied: Boolean,
    accent: Color,
    dark: Boolean,
    testTag: String,
    onCopy: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = displayValue,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace),
                fontWeight = FontWeight.ExtraBold,
                color = if (dark) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            onClick = onCopy,
            shape = CircleShape,
            color = if (copied) Color(0xFF229B62) else accent,
            modifier = Modifier.height(48.dp).testTag(testTag),
        ) {
            Row(modifier = Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy, contentDescription = "Copy $label", tint = Color.White, modifier = Modifier.size(16.dp))
                Text(if (copied) "Copied" else "Copy", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}
