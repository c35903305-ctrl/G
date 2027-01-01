package com.example.admin

import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.AppConstants
import com.example.data.model.AdNetworkType
import com.example.data.model.AppConfig
import com.example.data.model.WithdrawOption
import com.example.data.remote.BackendApiClient
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShadowDropdownSelector
import com.example.ui.components.SoftTextField
import com.example.ui.components.StatusChip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToLong

private enum class SettingsSection(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tag: String,
) {
    NONE("", "", Icons.Filled.Settings, "none"),
    GENERAL("General & Maintenance", "Maintenance mode & notice banner", Icons.Filled.Settings, "general"),
    VERSION("Version Control", "App version codes & force update", Icons.Filled.SystemUpdate, "version"),
    EXCHANGE("Exchange Rate", "Leaves per $1 & fallback BDT rate", Icons.Filled.CurrencyExchange, "exchange"),
    REFERRAL("Referral Rewards", "Signup bonus & commission %", Icons.Filled.GroupAdd, "referral"),
    WITHDRAW_LIMITS("Withdraw Limits", "Per-method 1st/next mins & payout networks", Icons.Filled.AccountBalanceWallet, "withdraw_limits"),
    DEPOSIT_METHODS("Deposit Methods", "Crypto & bKash/Nagad logos, numbers & mins", Icons.Filled.AccountBalance, "deposit_methods"),
    WATCH_ADS("Watch & Earn Video", "Daily limit, cooldown, reset & reward %", Icons.Filled.PlayCircle, "watch_ads"),
    AD_NETWORK("Ad Network", "Start.io Rewarded Video config (211422730)", Icons.Filled.Tv, "ad_network"),
    OFFERWALL("Offerwall.gg", "Enable offerwall (1:1 exact points)", Icons.Filled.MonetizationOn, "offerwall"),
    SOCIAL("PR.Social (Instagram)", "Likes, follows & reward multiplier", Icons.Filled.Share, "social"),
    SECURITY("Security Enforcement", "VPN, adblock, root & mod rules", Icons.Filled.Security, "security"),
}

@Composable
fun AdminSettingsTab(
    config: AppConfig,
    isBusy: Boolean,
    onSave: (AppConfig) -> Unit,
) {
    var activeSection by remember { mutableStateOf(SettingsSection.NONE) }

    var notice by remember(config.notice) { mutableStateOf(config.notice) }
    var maintenance by remember(config.maintenance) { mutableStateOf(config.maintenance) }
    var maintMsg by remember(config.maintenanceMessage) { mutableStateOf(config.maintenanceMessage) }

    var minVer by remember(config.minRequiredVersionCode) { mutableStateOf(config.minRequiredVersionCode.toString()) }
    var latestVer by remember(config.latestVersionCode) { mutableStateOf(config.latestVersionCode.toString()) }
    var latestVerName by remember(config.latestVersionName) { mutableStateOf(config.latestVersionName) }
    var updateUrl by remember(config.updateUrl) { mutableStateOf(config.updateUrl) }
    var updateMsg by remember(config.updateMessage) { mutableStateOf(config.updateMessage) }

    var coinsPerUsd by remember(config.coinsPerUsd) { mutableStateOf(config.coinsPerUsd.toString()) }
    var fallbackBdt by remember(config.usdToBdtRate) { mutableStateOf(config.usdToBdtRate.toString()) }

    var adNetwork by remember(config.adNetwork) { mutableStateOf(config.adNetwork) }
    var adAppId by remember(config.adAppId) { mutableStateOf(config.adAppId) }
    var adUnitId by remember(config.adRewardedUnitId) { mutableStateOf(config.adRewardedUnitId) }

    var depositBinanceEnabled by remember(config.depositBinanceEnabled) { mutableStateOf(config.depositBinanceEnabled) }
    var depositBep20Enabled by remember(config.depositCryptApiBep20Enabled) { mutableStateOf(config.depositCryptApiBep20Enabled) }
    var depositPolygonEnabled by remember(config.depositCryptApiPolygonEnabled) { mutableStateOf(config.depositCryptApiPolygonEnabled) }
    var depositErc20Enabled by remember(config.depositCryptApiErc20Enabled) { mutableStateOf(config.depositCryptApiErc20Enabled) }
    var depositLtcEnabled by remember(config.depositCryptApiLtcEnabled) { mutableStateOf(config.depositCryptApiLtcEnabled) }
    var depositMinBep20 by remember(config.depositMinBep20Usd) { mutableStateOf(config.depositMinBep20Usd.toString()) }
    var depositMinPolygon by remember(config.depositMinPolygonUsd) { mutableStateOf(config.depositMinPolygonUsd.toString()) }
    var depositMinErc20 by remember(config.depositMinErc20Usd) { mutableStateOf(config.depositMinErc20Usd.toString()) }
    var depositMinLtc by remember(config.depositMinLtcUsd) { mutableStateOf(config.depositMinLtcUsd.toString()) }
    var depositMinBinance by remember(config.depositMinBinanceUsd) { mutableStateOf(config.depositMinBinanceUsd.toString()) }

    var depositLogoBep20 by remember(config.depositLogoBep20Url) { mutableStateOf(config.depositLogoBep20Url) }
    var depositLogoPolygon by remember(config.depositLogoPolygonUrl) { mutableStateOf(config.depositLogoPolygonUrl) }
    var depositLogoErc20 by remember(config.depositLogoErc20Url) { mutableStateOf(config.depositLogoErc20Url) }
    var depositLogoLtc by remember(config.depositLogoLtcUrl) { mutableStateOf(config.depositLogoLtcUrl) }
    var depositLogoBinance by remember(config.depositLogoBinanceUrl) { mutableStateOf(config.depositLogoBinanceUrl) }

    var depositPriorityBep20 by remember(config.depositPriorityBep20) { mutableStateOf(config.depositPriorityBep20) }
    var depositPriorityPolygon by remember(config.depositPriorityPolygon) { mutableStateOf(config.depositPriorityPolygon) }
    var depositPriorityErc20 by remember(config.depositPriorityErc20) { mutableStateOf(config.depositPriorityErc20) }
    var depositPriorityLtc by remember(config.depositPriorityLtc) { mutableStateOf(config.depositPriorityLtc) }
    var depositPriorityBinance by remember(config.depositPriorityBinance) { mutableStateOf(config.depositPriorityBinance) }

    var depositBkashEnabled by remember(config.depositBkashEnabled) { mutableStateOf(config.depositBkashEnabled) }
    var depositNagadEnabled by remember(config.depositNagadEnabled) { mutableStateOf(config.depositNagadEnabled) }
    var depositBkashNumber by remember(config.depositBkashNumber) { mutableStateOf(config.depositBkashNumber) }
    var depositNagadNumber by remember(config.depositNagadNumber) { mutableStateOf(config.depositNagadNumber) }
    var depositMinBkashBdt by remember(config.depositMinBkashBdt) { mutableStateOf(config.depositMinBkashBdt.toString()) }
    var depositMinNagadBdt by remember(config.depositMinNagadBdt) { mutableStateOf(config.depositMinNagadBdt.toString()) }
    var depositLogoBkash by remember(config.depositLogoBkashUrl) { mutableStateOf(config.depositLogoBkashUrl) }
    var depositLogoNagad by remember(config.depositLogoNagadUrl) { mutableStateOf(config.depositLogoNagadUrl) }
    var depositPriorityBkash by remember(config.depositPriorityBkash) { mutableStateOf(config.depositPriorityBkash) }
    var depositPriorityNagad by remember(config.depositPriorityNagad) { mutableStateOf(config.depositPriorityNagad) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uploadingDepositKey by remember { mutableStateOf<String?>(null) }
    var depositUploadMsg by remember { mutableStateOf<String?>(null) }
    var depositUploadIsError by remember { mutableStateOf(false) }

    val depositLogoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val target = uploadingDepositKey
        if (uri == null || target == null) {
            uploadingDepositKey = null
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            depositUploadMsg = "Uploading logo..."
            depositUploadIsError = false
            val base64 = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val bytes = stream.readBytes()
                        if (bytes.size > 4 * 1024 * 1024) return@use null
                        Base64.encodeToString(bytes, Base64.NO_WRAP)
                    }
                }.getOrNull()
            }
            if (base64.isNullOrBlank()) {
                depositUploadMsg = "Could not read image (max 4 MB)."
                depositUploadIsError = true
                uploadingDepositKey = null
                return@launch
            }
            BackendApiClient.post(
                "/api/marketplace/upload-image",
                JSONObject().put("imageBase64", base64),
            ).onSuccess { resp ->
                val url = resp.optString("url").ifBlank { resp.optString("imageUrl") }
                if (url.startsWith("http")) {
                    when (target) {
                        "BEP20" -> depositLogoBep20 = url
                        "POLYGON" -> depositLogoPolygon = url
                        "ERC20" -> depositLogoErc20 = url
                        "LTC" -> depositLogoLtc = url
                        "BINANCE" -> depositLogoBinance = url
                        "BKASH" -> depositLogoBkash = url
                        "NAGAD" -> depositLogoNagad = url
                    }
                    depositUploadMsg = "Logo uploaded! Tap Save below."
                    depositUploadIsError = false
                } else {
                    depositUploadMsg = resp.optString("error").ifBlank { "Upload failed. Paste URL instead." }
                    depositUploadIsError = true
                }
            }.onFailure { err ->
                depositUploadMsg = err.message ?: "Upload failed. Paste URL instead."
                depositUploadIsError = true
            }
            uploadingDepositKey = null
        }
    }

    fun pickDepositLogo(key: String) {
        uploadingDepositKey = key
        depositLogoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    var watchAdDailyLimit by remember(config.watchAdDailyLimit) { mutableStateOf(config.watchAdDailyLimit.toString()) }
    var watchAdCooldownSec by remember(config.watchAdCooldownSeconds) { mutableStateOf(config.watchAdCooldownSeconds.toString()) }
    var watchAdResetHours by remember(config.watchAdResetHours) { mutableStateOf(config.watchAdResetHours.toString()) }
    var watchAdBaseCoins by remember(config.watchAdBaseCoins) { mutableStateOf(config.watchAdBaseCoins.toString()) }
    var watchAdRewardPercent by remember(config.watchAdRewardPercent) { mutableStateOf(config.watchAdRewardPercent.toString()) }

    var refBonusCoins by remember(config.referralBonusCoins) { mutableStateOf(config.referralBonusCoins.toString()) }
    var refCommissionPct by remember(config.referralCommissionPercent) { mutableStateOf(config.referralCommissionPercent.toFloat()) }
    var firstWithdrawMin by remember(config.firstWithdrawMinCoins) { mutableStateOf(config.firstWithdrawMinCoins.toString()) }
    var subsequentWithdrawMin by remember(config.subsequentWithdrawMinCoins) { mutableStateOf(config.subsequentWithdrawMinCoins.toString()) }

    var enforceVpn by remember(config.securityEnforceVpn) { mutableStateOf(config.securityEnforceVpn) }
    var enforceAdBlock by remember(config.securityEnforceAdBlock) { mutableStateOf(config.securityEnforceAdBlock) }
    var enforceRoot by remember(config.securityEnforceRoot) { mutableStateOf(config.securityEnforceRoot) }
    var enforceMod by remember(config.securityEnforceMod) { mutableStateOf(config.securityEnforceMod) }
    var blockedWhatsAppNumber by remember(config.blockedWhatsAppNumber) { mutableStateOf(config.blockedWhatsAppNumber) }
    var offerwallEnabled by remember(config.offerwallEnabled) { mutableStateOf(config.offerwallEnabled) }
    var socialEnabled by remember(config.socialEnabled) { mutableStateOf(config.socialEnabled) }
    var prSocialMultiplier by remember(config.prSocialCoinsMultiplier) { mutableStateOf(config.prSocialCoinsMultiplier.toString()) }
    var socialAllowLikes by remember(config.socialAllowLikes) { mutableStateOf(config.socialAllowLikes) }
    var socialAllowFollows by remember(config.socialAllowFollows) { mutableStateOf(config.socialAllowFollows) }

    val withdrawList = remember(config.withdrawOptions) {
        mutableStateListOf<WithdrawOption>().apply { addAll(config.withdrawOptions) }
    }
    var newLabel by remember { mutableStateOf("") }
    var newNetwork by remember { mutableStateOf("") }
    var newCurrency by remember { mutableStateOf("USDT") }
    var newMinCoins by remember { mutableStateOf("2000") }

    val selectedAdEnum = AdNetworkType.entries.firstOrNull { it.name == adNetwork } ?: AdNetworkType.STARTIO

    fun saveConfig() {
        onSave(
            config.copy(
                notice = notice.trim(),
                maintenance = maintenance,
                maintenanceMessage = maintMsg.trim(),
                minRequiredVersionCode = (minVer.toLongOrNull() ?: 1L).coerceAtLeast(1L),
                latestVersionCode = (latestVer.toLongOrNull() ?: 1L).coerceAtLeast(1L),
                latestVersionName = latestVerName.trim().ifBlank { "2.6" },
                updateUrl = updateUrl.trim(),
                updateMessage = updateMsg.trim(),
                ownerMarginPercent = 0L,
                coinsPerUsd = (coinsPerUsd.toLongOrNull() ?: 1000L).coerceAtLeast(10L),
                usdToBdtRate = (fallbackBdt.toLongOrNull() ?: 120L).coerceIn(10L, 500L),
                referralBonusCoins = (refBonusCoins.toLongOrNull() ?: 100L).coerceIn(1L, 5000L),
                referralCommissionPercent = refCommissionPct.roundToLong().coerceIn(0L, 50L),
                firstWithdrawMinCoins = (firstWithdrawMin.toLongOrNull() ?: 500L).coerceIn(10L, 1_000_000L),
                subsequentWithdrawMinCoins = (subsequentWithdrawMin.toLongOrNull() ?: 1000L).coerceIn(10L, 1_000_000L),
                maxWithdrawPerDay = 0L,
                withdrawOptions = withdrawList.toList().ifEmpty { WithdrawOption.defaults() },
                depositEpsEnabled = false,
                depositBinanceEnabled = depositBinanceEnabled,
                depositCryptApiBep20Enabled = depositBep20Enabled,
                depositCryptApiPolygonEnabled = depositPolygonEnabled,
                depositCryptApiErc20Enabled = depositErc20Enabled,
                depositCryptApiLtcEnabled = depositLtcEnabled,
                depositMinBep20Usd = (depositMinBep20.toDoubleOrNull() ?: 1.0).coerceIn(0.10, 5000.0),
                depositMinPolygonUsd = (depositMinPolygon.toDoubleOrNull() ?: 0.5).coerceIn(0.10, 5000.0),
                depositMinErc20Usd = (depositMinErc20.toDoubleOrNull() ?: 2.0).coerceIn(0.10, 5000.0),
                depositMinLtcUsd = (depositMinLtc.toDoubleOrNull() ?: 0.25).coerceIn(0.10, 5000.0),
                depositMinBinanceUsd = (depositMinBinance.toDoubleOrNull() ?: 0.10).coerceIn(0.10, 5000.0),
                depositLogoBep20Url = depositLogoBep20.trim().take(600),
                depositLogoPolygonUrl = depositLogoPolygon.trim().take(600),
                depositLogoErc20Url = depositLogoErc20.trim().take(600),
                depositLogoLtcUrl = depositLogoLtc.trim().take(600),
                depositLogoBinanceUrl = depositLogoBinance.trim().take(600),
                depositPriorityBep20 = depositPriorityBep20,
                depositPriorityPolygon = depositPriorityPolygon,
                depositPriorityErc20 = depositPriorityErc20,
                depositPriorityLtc = depositPriorityLtc,
                depositPriorityBinance = depositPriorityBinance,
                depositBkashEnabled = depositBkashEnabled,
                depositNagadEnabled = depositNagadEnabled,
                depositBkashNumber = depositBkashNumber.trim().take(24),
                depositNagadNumber = depositNagadNumber.trim().take(24),
                depositMinBkashBdt = (depositMinBkashBdt.toDoubleOrNull() ?: 20.0).coerceIn(10.0, 200000.0),
                depositMinNagadBdt = (depositMinNagadBdt.toDoubleOrNull() ?: 20.0).coerceIn(10.0, 200000.0),
                depositLogoBkashUrl = depositLogoBkash.trim().take(600),
                depositLogoNagadUrl = depositLogoNagad.trim().take(600),
                depositPriorityBkash = depositPriorityBkash,
                depositPriorityNagad = depositPriorityNagad,
                watchAdDailyLimit = (watchAdDailyLimit.toLongOrNull() ?: 10L).coerceIn(1L, 50L),
                watchAdCooldownSeconds = (watchAdCooldownSec.toLongOrNull() ?: 30L).coerceIn(0L, 600L),
                watchAdResetHours = (watchAdResetHours.toLongOrNull() ?: 24L).coerceIn(1L, 168L),
                watchAdBaseCoins = (watchAdBaseCoins.toLongOrNull() ?: 15L).coerceAtLeast(1L),
                watchAdRewardPercent = (watchAdRewardPercent.toLongOrNull() ?: 100L).coerceIn(1L, 200L),
                adNetwork = adNetwork,
                adAppId = adAppId.trim(),
                adRewardedUnitId = adUnitId.trim(),
                securityEnforceVpn = enforceVpn,
                securityEnforceAdBlock = enforceAdBlock,
                securityEnforceRoot = enforceRoot,
                securityEnforceMod = enforceMod,
                blockedWhatsAppNumber = blockedWhatsAppNumber.trim().take(24),
                offerwallEnabled = offerwallEnabled,
                offerwallCoinsMultiplier = 1L, // Exact 1:1 raw Offerwall points
                socialEnabled = socialEnabled,
                prSocialCoinsMultiplier = (prSocialMultiplier.toLongOrNull() ?: 1000L).coerceIn(1L, 100000L),
                socialAllowLikes = socialAllowLikes,
                socialAllowFollows = socialAllowFollows,
                workerUrl = config.workerUrl.trim().trimEnd('/'),
            )
        )
    }

    if (activeSection == SettingsSection.NONE) {
        val sections = SettingsSection.entries.filter { it != SettingsSection.NONE }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                SectionHeader(
                    title = "System Settings",
                    subtitle = "Select a category to configure live app rules",
                )
            }
            items(sections, key = { it.name }) { sec ->
                val accent = when (sec) {
                    SettingsSection.GENERAL -> if (maintenance) RoseError else MaterialTheme.colorScheme.primary
                    SettingsSection.DEPOSIT_METHODS -> AmberGold
                    SettingsSection.WATCH_ADS -> CyberCyan
                    SettingsSection.SECURITY -> RoseError
                    SettingsSection.EXCHANGE, SettingsSection.SOCIAL -> AmberGold
                    else -> MaterialTheme.colorScheme.primary
                }
                val statusLabel = when (sec) {
                    SettingsSection.GENERAL -> if (maintenance) "Maintenance" else "Live"
                    SettingsSection.VERSION -> "v$latestVerName"
                    SettingsSection.EXCHANGE -> "${coinsPerUsd.ifBlank { "1000" }} / $1"
                    SettingsSection.REFERRAL -> "${refCommissionPct.roundToLong()}%"
                    SettingsSection.WITHDRAW_LIMITS -> "${withdrawList.count { it.enabled }} active"
                    SettingsSection.DEPOSIT_METHODS -> {
                        val cnt = listOf(depositBep20Enabled, depositPolygonEnabled, depositErc20Enabled, depositLtcEnabled, depositBinanceEnabled, depositBkashEnabled, depositNagadEnabled).count { it }
                        "$cnt/7 on"
                    }
                    SettingsSection.WATCH_ADS -> "${watchAdDailyLimit.ifBlank { "10" }}/day"
                    SettingsSection.OFFERWALL -> if (offerwallEnabled) "1:1 On" else "Off"
                    SettingsSection.SOCIAL -> if (socialEnabled) "On" else "Off"
                    SettingsSection.SECURITY -> {
                        val cnt = listOf(enforceVpn, enforceAdBlock, enforceRoot, enforceMod).count { it }
                        "$cnt rules"
                    }
                    else -> selectedAdEnum.label
                }
                SettingsHubCard(
                    title = sec.title,
                    subtitle = sec.subtitle,
                    badge = statusLabel,
                    icon = sec.icon,
                    accent = accent,
                    testTag = "admin_settings_card_${sec.tag}",
                    onClick = { activeSection = sec },
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
        return
    }

    BackHandler { activeSection = SettingsSection.NONE }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { activeSection = SettingsSection.NONE },
                modifier = Modifier.testTag("admin_settings_back_btn"),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Settings")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(activeSection.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(activeSection.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                when (activeSection) {
                    SettingsSection.GENERAL -> {
                        GlassCard(accentBorder = if (maintenance) RoseError else MaterialTheme.colorScheme.primary, elevation = 6.dp) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Maintenance Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Immediately blocks all users", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = maintenance, onCheckedChange = { maintenance = it }, modifier = Modifier.testTag("admin_maint_switch"))
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(value = maintMsg, onValueChange = { maintMsg = it.take(400) }, label = { Text("Maintenance Message") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(value = notice, onValueChange = { notice = it.take(400) }, label = { Text("Home Notice Banner") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        }
                    }

                    SettingsSection.VERSION -> {
                        GlassCard(elevation = 6.dp) {
                            SectionHeader(title = "Version Control", subtitle = "Force update blocks outdated APKs")
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = minVer, onValueChange = { minVer = it.filter(Char::isDigit) }, label = { Text("Min Code") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                                OutlinedTextField(value = latestVer, onValueChange = { latestVer = it.filter(Char::isDigit) }, label = { Text("Latest Code") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                                OutlinedTextField(value = latestVerName, onValueChange = { latestVerName = it.take(20) }, label = { Text("Ver Name") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(value = updateUrl, onValueChange = { updateUrl = it.take(500) }, label = { Text("Update Download URL") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(value = updateMsg, onValueChange = { updateMsg = it.take(400) }, label = { Text("Update Message") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        }
                    }

                    SettingsSection.EXCHANGE -> {
                        GlassCard(accentBorder = AmberGold, elevation = 6.dp) {
                            SectionHeader(title = "Exchange Rate & Valuation", subtitle = "Rewards credit 100% of manual amounts")
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = coinsPerUsd, onValueChange = { coinsPerUsd = it.filter(Char::isDigit) }, label = { Text("Internal Units / $1 USD") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                                OutlinedTextField(value = fallbackBdt, onValueChange = { fallbackBdt = it.filter(Char::isDigit) }, label = { Text("Fallback BDT") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    SettingsSection.REFERRAL -> {
                        GlassCard(accentBorder = MaterialTheme.colorScheme.primary, elevation = 6.dp) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                SectionHeader(title = "Referral Rewards & Commission", subtitle = "Paid automatically to referrers")
                                StatusChip(text = "${refCommissionPct.roundToLong()}%", color = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.height(10.dp))
                            SoftTextField(
                                value = refBonusCoins,
                                onValueChange = { refBonusCoins = it.filter(Char::isDigit).take(4) },
                                label = "Signup Bonus (Leaves)",
                                placeholder = "100",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                testTag = "admin_ref_bonus_input",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Earning Commission: ${refCommissionPct.roundToLong()}% of eligible earnings by referred friends",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Slider(value = refCommissionPct, onValueChange = { refCommissionPct = it }, valueRange = 0f..50f)
                        }
                    }

                    SettingsSection.WITHDRAW_LIMITS -> {
                        GlassCard(elevation = 6.dp) {
                            SectionHeader(
                                title = "Withdraw Limits & Networks",
                                subtitle = "No daily limit. Set exact 1st/next mins per method in More → Withdraw Methods",
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SoftTextField(
                                    value = firstWithdrawMin,
                                    onValueChange = { firstWithdrawMin = it.filter(Char::isDigit).take(7) },
                                    label = "Global Fallback 1st Min",
                                    placeholder = "500",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    testTag = "admin_first_withdraw_min_input",
                                    modifier = Modifier.weight(1f),
                                )
                                SoftTextField(
                                    value = subsequentWithdrawMin,
                                    onValueChange = { subsequentWithdrawMin = it.filter(Char::isDigit).take(7) },
                                    label = "Global Fallback Next Min",
                                    placeholder = "1000",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    testTag = "admin_repeat_withdraw_min_input",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            withdrawList.forEachIndexed { idx, opt ->
                                val fMin = opt.effectiveMinCoins(true, firstWithdrawMin.toLongOrNull() ?: 500L, subsequentWithdrawMin.toLongOrNull() ?: 1000L)
                                val nMin = opt.effectiveMinCoins(false, firstWithdrawMin.toLongOrNull() ?: 500L, subsequentWithdrawMin.toLongOrNull() ?: 1000L)
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${opt.label} • ${opt.network} (${opt.currency})", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                        Text("1st: ${AppConstants.formatCoins(fMin)} • Next: ${AppConstants.formatCoins(nMin)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = opt.enabled, onCheckedChange = { checked -> withdrawList[idx] = opt.copy(enabled = checked) })
                                    IconButton(onClick = { if (withdrawList.size > 1) withdrawList.removeAt(idx) }, enabled = withdrawList.size > 1) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = RoseError)
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = newLabel, onValueChange = { newLabel = it.take(24) }, label = { Text("Method/App") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                                OutlinedTextField(value = newNetwork, onValueChange = { newNetwork = it.take(24) }, label = { Text("Network") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = newCurrency, onValueChange = { newCurrency = it.uppercase().take(8) }, label = { Text("Currency") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                                OutlinedTextField(value = newMinCoins, onValueChange = { newMinCoins = it.filter(Char::isDigit).take(7) }, label = { Text("Min Leaves") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    val cleanLabel = newLabel.trim()
                                    val cleanNet = newNetwork.trim()
                                    if (cleanLabel.isNotBlank() && cleanNet.isNotBlank() && !cleanLabel.equals("paypal", true) && withdrawList.size < 20) {
                                        val minVal = (newMinCoins.toLongOrNull() ?: 1000L).coerceAtLeast(10L)
                                        withdrawList.add(
                                            WithdrawOption(
                                                id = AppConstants.sanitizeId("${cleanLabel.lowercase()}_${cleanNet.lowercase()}"),
                                                label = cleanLabel,
                                                network = cleanNet,
                                                currency = newCurrency.ifBlank { "USDT" },
                                                minCoins = minVal,
                                                firstWithdrawMinCoins = minVal,
                                                subsequentWithdrawMinCoins = minVal,
                                                enabled = true,
                                            )
                                        )
                                        newLabel = ""; newNetwork = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Method / Network")
                            }
                        }
                    }

                    SettingsSection.DEPOSIT_METHODS -> {
                        GlassCard(accentBorder = AmberGold, elevation = 6.dp) {
                            SectionHeader(
                                title = "Crypto (Instant) Deposit Controls",
                                subtitle = "Logos, Priority (Recommended), enable/disable & min USD ($0.10 floor)",
                            )
                            depositUploadMsg?.let { msg ->
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (depositUploadIsError) RoseError else ElectricEmerald,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Priority methods appear pinned at the top as Recommended in the User App. Pending deposit sessions are hidden in Admin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        DepositMethodControlCard(
                            key = "BINANCE",
                            title = "Binance Pay",
                            subtitle = "USDT ONLY • Instant • No Fee",
                            highlightBadge = "INSTANT • NO FEE",
                            accent = AmberGold,
                            enabled = depositBinanceEnabled,
                            onEnabledChange = { depositBinanceEnabled = it },
                            priority = depositPriorityBinance,
                            onPriorityChange = { depositPriorityBinance = it },
                            minUsd = depositMinBinance,
                            onMinUsdChange = { depositMinBinance = it.filter { c -> c.isDigit() || c == '.' }.take(8) },
                            logoUrl = depositLogoBinance,
                            onLogoUrlChange = { depositLogoBinance = it.take(600) },
                            uploading = uploadingDepositKey == "BINANCE",
                            onPickLogo = { pickDepositLogo("BINANCE") },
                        )
                        Spacer(Modifier.height(10.dp))
                        DepositMethodControlCard(
                            key = "BEP20",
                            title = "USDT (BEP20)",
                            subtitle = "BNB Smart Chain • CryptAPI",
                            accent = ElectricEmerald,
                            enabled = depositBep20Enabled,
                            onEnabledChange = { depositBep20Enabled = it },
                            priority = depositPriorityBep20,
                            onPriorityChange = { depositPriorityBep20 = it },
                            minUsd = depositMinBep20,
                            onMinUsdChange = { depositMinBep20 = it.filter { c -> c.isDigit() || c == '.' }.take(8) },
                            logoUrl = depositLogoBep20,
                            onLogoUrlChange = { depositLogoBep20 = it.take(600) },
                            uploading = uploadingDepositKey == "BEP20",
                            onPickLogo = { pickDepositLogo("BEP20") },
                        )
                        Spacer(Modifier.height(10.dp))
                        DepositMethodControlCard(
                            key = "POLYGON",
                            title = "USDT (Polygon)",
                            subtitle = "Polygon PoS • CryptAPI",
                            accent = CyberCyan,
                            enabled = depositPolygonEnabled,
                            onEnabledChange = { depositPolygonEnabled = it },
                            priority = depositPriorityPolygon,
                            onPriorityChange = { depositPriorityPolygon = it },
                            minUsd = depositMinPolygon,
                            onMinUsdChange = { depositMinPolygon = it.filter { c -> c.isDigit() || c == '.' }.take(8) },
                            logoUrl = depositLogoPolygon,
                            onLogoUrlChange = { depositLogoPolygon = it.take(600) },
                            uploading = uploadingDepositKey == "POLYGON",
                            onPickLogo = { pickDepositLogo("POLYGON") },
                        )
                        Spacer(Modifier.height(10.dp))
                        DepositMethodControlCard(
                            key = "ERC20",
                            title = "USDT (ERC20)",
                            subtitle = "Ethereum Mainnet • CryptAPI",
                            accent = AmberGold,
                            enabled = depositErc20Enabled,
                            onEnabledChange = { depositErc20Enabled = it },
                            priority = depositPriorityErc20,
                            onPriorityChange = { depositPriorityErc20 = it },
                            minUsd = depositMinErc20,
                            onMinUsdChange = { depositMinErc20 = it.filter { c -> c.isDigit() || c == '.' }.take(8) },
                            logoUrl = depositLogoErc20,
                            onLogoUrlChange = { depositLogoErc20 = it.take(600) },
                            uploading = uploadingDepositKey == "ERC20",
                            onPickLogo = { pickDepositLogo("ERC20") },
                        )
                        Spacer(Modifier.height(10.dp))
                        DepositMethodControlCard(
                            key = "LTC",
                            title = "Litecoin (LTC)",
                            subtitle = "Litecoin Network • CryptAPI",
                            accent = Color(0xFF4B83C5),
                            enabled = depositLtcEnabled,
                            onEnabledChange = { depositLtcEnabled = it },
                            priority = depositPriorityLtc,
                            onPriorityChange = { depositPriorityLtc = it },
                            minUsd = depositMinLtc,
                            onMinUsdChange = { depositMinLtc = it.filter { c -> c.isDigit() || c == '.' }.take(8) },
                            logoUrl = depositLogoLtc,
                            onLogoUrlChange = { depositLogoLtc = it.take(600) },
                            uploading = uploadingDepositKey == "LTC",
                            onPickLogo = { pickDepositLogo("LTC") },
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "The server enforces the highest of: $0.10 hard floor, your Admin minimum above, and CryptAPI's live blockchain minimum (in both USD and coin).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(16.dp))
                        GlassCard(accentBorder = Color(0xFFE2136E), elevation = 6.dp) {
                            SectionHeader(
                                title = "Mobile Banking (bKash & Nagad)",
                                subtitle = "No Fee • Lowest Deposit • Instant via Admin SMS Verification",
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Configure receiving numbers and minimums here. Manage Trusted Sender IDs and live SMS monitoring in More → Payment Verification.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        DepositMethodControlCard(
                            key = "BKASH",
                            title = "bKash",
                            subtitle = "Mobile Banking • BDT",
                            highlightBadge = "NO FEE • INSTANT",
                            accent = Color(0xFFE2136E),
                            enabled = depositBkashEnabled,
                            onEnabledChange = { depositBkashEnabled = it },
                            priority = depositPriorityBkash,
                            onPriorityChange = { depositPriorityBkash = it },
                            minUsd = depositMinBkashBdt,
                            onMinUsdChange = { depositMinBkashBdt = it.filter { c -> c.isDigit() || c == '.' }.take(8) },
                            minLabel = "Min Deposit BDT (৳)",
                            minPlaceholder = "20",
                            extraNumber = depositBkashNumber,
                            onExtraNumberChange = { depositBkashNumber = it.filter { c -> c.isDigit() || c == '+' }.take(20) },
                            extraNumberLabel = "bKash Receive Number",
                            logoUrl = depositLogoBkash,
                            onLogoUrlChange = { depositLogoBkash = it.take(600) },
                            uploading = uploadingDepositKey == "BKASH",
                            onPickLogo = { pickDepositLogo("BKASH") },
                        )
                        Spacer(Modifier.height(10.dp))
                        DepositMethodControlCard(
                            key = "NAGAD",
                            title = "Nagad",
                            subtitle = "Mobile Banking • BDT",
                            highlightBadge = "NO FEE • INSTANT",
                            accent = Color(0xFFF37021),
                            enabled = depositNagadEnabled,
                            onEnabledChange = { depositNagadEnabled = it },
                            priority = depositPriorityNagad,
                            onPriorityChange = { depositPriorityNagad = it },
                            minUsd = depositMinNagadBdt,
                            onMinUsdChange = { depositMinNagadBdt = it.filter { c -> c.isDigit() || c == '.' }.take(8) },
                            minLabel = "Min Deposit BDT (৳)",
                            minPlaceholder = "20",
                            extraNumber = depositNagadNumber,
                            onExtraNumberChange = { depositNagadNumber = it.filter { c -> c.isDigit() || c == '+' }.take(20) },
                            extraNumberLabel = "Nagad Receive Number",
                            logoUrl = depositLogoNagad,
                            onLogoUrlChange = { depositLogoNagad = it.take(600) },
                            uploading = uploadingDepositKey == "NAGAD",
                            onPickLogo = { pickDepositLogo("NAGAD") },
                        )
                    }

                    SettingsSection.WATCH_ADS -> {
                        val base = (watchAdBaseCoins.toLongOrNull() ?: 15L).coerceAtLeast(1L)
                        val pct = (watchAdRewardPercent.toLongOrNull() ?: 100L).coerceIn(1L, 200L)
                        val effective = max(1L, ((base * pct) / 100.0).roundToLong())
                        GlassCard(accentBorder = CyberCyan, elevation = 6.dp) {
                            SectionHeader(
                                title = "Watch & Earn Video Controls",
                                subtitle = "Controls video count, cooldown, reset cycle & user payout %",
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SoftTextField(
                                    value = watchAdDailyLimit,
                                    onValueChange = { watchAdDailyLimit = it.filter(Char::isDigit).take(2) },
                                    label = "Videos / Cycle (1–50)",
                                    placeholder = "10",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    testTag = "admin_watch_ad_limit_input",
                                    modifier = Modifier.weight(1f),
                                )
                                SoftTextField(
                                    value = watchAdResetHours,
                                    onValueChange = { watchAdResetHours = it.filter(Char::isDigit).take(3) },
                                    label = "Reset Hours (1–168)",
                                    placeholder = "24",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    testTag = "admin_watch_ad_reset_input",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            SoftTextField(
                                value = watchAdCooldownSec,
                                onValueChange = { watchAdCooldownSec = it.filter(Char::isDigit).take(3) },
                                label = "Cooldown Between Videos (seconds, 0–600)",
                                placeholder = "30",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                testTag = "admin_watch_ad_cooldown_input",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SoftTextField(
                                    value = watchAdBaseCoins,
                                    onValueChange = { watchAdBaseCoins = it.filter(Char::isDigit).take(5) },
                                    label = "Base Leaves / Video",
                                    placeholder = "15",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    testTag = "admin_watch_ad_base_input",
                                    modifier = Modifier.weight(1f),
                                )
                                SoftTextField(
                                    value = watchAdRewardPercent,
                                    onValueChange = { watchAdRewardPercent = it.filter(Char::isDigit).take(3) },
                                    label = "User Reward % (1–200)",
                                    placeholder = "100",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    testTag = "admin_watch_ad_percent_input",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Live payout preview: ${AppConstants.formatCoins(effective, coinsPerUsd.toLongOrNull() ?: 1000L)} Leaves / completed video",
                                    modifier = Modifier.padding(12.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    SettingsSection.AD_NETWORK -> {
                        GlassCard(elevation = 6.dp) {
                            SectionHeader(
                                title = "Ad Network (Start.io)",
                                subtitle = "Rewarded Video only for Check-In & Watch Ads",
                            )
                            Spacer(Modifier.height(10.dp))
                            ShadowDropdownSelector(
                                label = "Active Network",
                                items = AdNetworkType.entries,
                                selectedItem = selectedAdEnum,
                                itemLabel = { it.label },
                                onSelect = {
                                    adNetwork = it.name
                                    if (it == AdNetworkType.STARTIO && adAppId.isBlank()) {
                                        adAppId = "211422730"
                                    }
                                },
                                testTag = "admin_ad_network_dropdown",
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = adAppId,
                                onValueChange = { adAppId = it.take(200) },
                                label = { Text("Start.io App ID") },
                                placeholder = { Text("211422730") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Splash and return ads are disabled in the app. Only Rewarded Video is triggered for Daily Check-In and Video Tasks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    SettingsSection.OFFERWALL -> {
                        GlassCard(accentBorder = MaterialTheme.colorScheme.primary, elevation = 6.dp) {
                            SectionHeader(title = "Offerwall.gg", subtitle = "Hosted Offerwall in WebView")
                            Spacer(Modifier.height(8.dp))
                            ToggleRow("Enable Offerwall for Users", offerwallEnabled) { offerwallEnabled = it }
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "1:1 exact points — Offerwall rewards are passed through directly with no multiplier.",
                                    modifier = Modifier.padding(12.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    SettingsSection.SOCIAL -> {
                        GlassCard(accentBorder = AmberGold, elevation = 6.dp) {
                            SectionHeader(title = "PR.Social (Instagram)", subtitle = "Likes & follows reward configuration")
                            Spacer(Modifier.height(8.dp))
                            ToggleRow("Enable Social Section for Users", socialEnabled) { socialEnabled = it }
                            ToggleRow("Allow Instagram Likes", socialAllowLikes) { socialAllowLikes = it }
                            ToggleRow("Allow Instagram Follows", socialAllowFollows) { socialAllowFollows = it }
                            Spacer(Modifier.height(10.dp))
                            SoftTextField(
                                value = prSocialMultiplier,
                                onValueChange = { prSocialMultiplier = it.filter(Char::isDigit).take(6) },
                                label = "Reward Multiplier (1000 = \$1.000)",
                                placeholder = "1000",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                testTag = "admin_prsocial_multiplier_input",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    SettingsSection.SECURITY -> {
                        GlassCard(accentBorder = RoseError, elevation = 6.dp) {
                            SectionHeader(title = "Security Enforcement", subtitle = "Toggle strict blocking rules")
                            Spacer(Modifier.height(8.dp))
                            ToggleRow("Block VPN / Proxy", enforceVpn) { enforceVpn = it }
                            ToggleRow("Block Ad Blocker / Private DNS", enforceAdBlock) { enforceAdBlock = it }
                            ToggleRow("Block Rooted Devices", enforceRoot) { enforceRoot = it }
                            ToggleRow("Block Modified / Repackaged App", enforceMod) { enforceMod = it }
                            Spacer(Modifier.height(10.dp))
                            SoftTextField(
                                value = blockedWhatsAppNumber,
                                onValueChange = { blockedWhatsAppNumber = it.filter { ch -> ch.isDigit() || ch == '+' }.take(24) },
                                label = "Blocked Account WhatsApp Number",
                                placeholder = "e.g. 8801XXXXXXXXX (with country code)",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                testTag = "admin_blocked_whatsapp_input",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Shown as a direct WhatsApp Support button on banned & device-blocked screens.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    SettingsSection.NONE -> Unit
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }

        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Button(
                onClick = { saveConfig() },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("admin_save_config_btn"),
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save Settings Live")
            }
        }
    }
}

@Composable
private fun SettingsHubCard(
    title: String,
    subtitle: String,
    badge: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StatusChip(text = badge, color = accent)
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun DepositMethodControlCard(
    key: String,
    title: String,
    subtitle: String,
    highlightBadge: String? = null,
    accent: Color,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    priority: Boolean,
    onPriorityChange: (Boolean) -> Unit,
    minUsd: String,
    onMinUsdChange: (String) -> Unit,
    minLabel: String = "Min Deposit USD",
    minPlaceholder: String = "0.10",
    extraNumber: String? = null,
    onExtraNumberChange: ((String) -> Unit)? = null,
    extraNumberLabel: String = "Receive Number",
    logoUrl: String,
    onLogoUrlChange: (String) -> Unit,
    uploading: Boolean,
    onPickLogo: () -> Unit,
) {
    val borderColor = when {
        priority && enabled -> AmberGold
        enabled -> accent.copy(alpha = 0.45f)
        else -> RoseError.copy(alpha = 0.3f)
    }
    GlassCard(accentBorder = borderColor, elevation = 5.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                if (logoUrl.startsWith("http")) {
                    AsyncImage(
                        model = logoUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(Icons.Filled.Image, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!highlightBadge.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = AmberGold.copy(alpha = 0.18f),
                        border = BorderStroke(0.5.dp, AmberGold.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = highlightBadge,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = AmberGold,
                        )
                    }
                }
            }
            Switch(
                checked = enabled,
                onCheckedChange = onEnabledChange,
                modifier = Modifier.testTag("admin_dep_toggle_${key.lowercase()}"),
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = null,
                    tint = if (priority) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Priority (Recommended at top)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (priority) FontWeight.Bold else FontWeight.Normal,
                )
            }
            Switch(
                checked = priority,
                onCheckedChange = onPriorityChange,
                modifier = Modifier.testTag("admin_dep_priority_${key.lowercase()}"),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = onPickLogo,
                enabled = !uploading,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp).testTag("admin_dep_pick_logo_${key.lowercase()}"),
            ) {
                if (uploading) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                else Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pick Logo", maxLines = 1)
            }
            SoftTextField(
                value = minUsd,
                onValueChange = onMinUsdChange,
                label = minLabel,
                placeholder = minPlaceholder,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                testTag = "admin_min_${key.lowercase()}_input",
                modifier = Modifier.weight(1f),
            )
        }
        if (extraNumber != null && onExtraNumberChange != null) {
            Spacer(Modifier.height(8.dp))
            SoftTextField(
                value = extraNumber,
                onValueChange = onExtraNumberChange,
                label = extraNumberLabel,
                placeholder = "01XXXXXXXXX",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                testTag = "admin_dep_number_${key.lowercase()}",
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(8.dp))
        SoftTextField(
            value = logoUrl,
            onValueChange = onLogoUrlChange,
            label = "Logo Image URL (optional)",
            placeholder = "https://...",
            singleLine = true,
            testTag = "admin_dep_logo_url_${key.lowercase()}",
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
