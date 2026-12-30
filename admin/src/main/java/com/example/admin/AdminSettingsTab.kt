package com.example.admin

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.data.model.AdNetworkType
import com.example.data.model.AppConfig
import com.example.data.model.WithdrawOption
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShadowDropdownSelector
import com.example.ui.components.SoftTextField
import com.example.ui.components.StatusChip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.RoseError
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
    WITHDRAW_LIMITS("Withdraw Limits", "Mins, daily cap & payout networks", Icons.Filled.AccountBalanceWallet, "withdraw_limits"),
    DEPOSIT_METHODS("Crypto (Instant) Deposits", "Enable/disable & set min USD per network", Icons.Filled.AccountBalance, "deposit_methods"),
    WATCH_ADS("Watch & Earn Video", "Daily limit, cooldown, reset & reward %", Icons.Filled.PlayCircle, "watch_ads"),
    AD_NETWORK("Ad Network", "Active rewarded ad SDK & unit IDs", Icons.Filled.Tv, "ad_network"),
    OFFERWALL("Offerwall.me", "Enable offerwall (1:1 exact points)", Icons.Filled.MonetizationOn, "offerwall"),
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

    var watchAdDailyLimit by remember(config.watchAdDailyLimit) { mutableStateOf(config.watchAdDailyLimit.toString()) }
    var watchAdCooldownSec by remember(config.watchAdCooldownSeconds) { mutableStateOf(config.watchAdCooldownSeconds.toString()) }
    var watchAdResetHours by remember(config.watchAdResetHours) { mutableStateOf(config.watchAdResetHours.toString()) }
    var watchAdBaseCoins by remember(config.watchAdBaseCoins) { mutableStateOf(config.watchAdBaseCoins.toString()) }
    var watchAdRewardPercent by remember(config.watchAdRewardPercent) { mutableStateOf(config.watchAdRewardPercent.toString()) }

    var refBonusCoins by remember(config.referralBonusCoins) { mutableStateOf(config.referralBonusCoins.toString()) }
    var refCommissionPct by remember(config.referralCommissionPercent) { mutableStateOf(config.referralCommissionPercent.toFloat()) }
    var firstWithdrawMin by remember(config.firstWithdrawMinCoins) { mutableStateOf(config.firstWithdrawMinCoins.toString()) }
    var subsequentWithdrawMin by remember(config.subsequentWithdrawMinCoins) { mutableStateOf(config.subsequentWithdrawMinCoins.toString()) }
    var maxWithdrawPerDay by remember(config.maxWithdrawPerDay) { mutableStateOf(config.maxWithdrawPerDay.toString()) }

    var enforceVpn by remember(config.securityEnforceVpn) { mutableStateOf(config.securityEnforceVpn) }
    var enforceAdBlock by remember(config.securityEnforceAdBlock) { mutableStateOf(config.securityEnforceAdBlock) }
    var enforceRoot by remember(config.securityEnforceRoot) { mutableStateOf(config.securityEnforceRoot) }
    var enforceMod by remember(config.securityEnforceMod) { mutableStateOf(config.securityEnforceMod) }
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

    val selectedAdEnum = AdNetworkType.entries.firstOrNull { it.name == adNetwork } ?: AdNetworkType.TEST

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
                maxWithdrawPerDay = (maxWithdrawPerDay.toLongOrNull() ?: 3L).coerceIn(1L, 20L),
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
                    SettingsSection.EXCHANGE -> "${coinsPerUsd.ifBlank { "1000" }} L / $1"
                    SettingsSection.REFERRAL -> "${refCommissionPct.roundToLong()}%"
                    SettingsSection.WITHDRAW_LIMITS -> "${withdrawList.count { it.enabled }} active"
                    SettingsSection.DEPOSIT_METHODS -> {
                        val cnt = listOf(depositBep20Enabled, depositPolygonEnabled, depositErc20Enabled, depositLtcEnabled, depositBinanceEnabled).count { it }
                        "$cnt/5 on"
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
                                OutlinedTextField(value = coinsPerUsd, onValueChange = { coinsPerUsd = it.filter(Char::isDigit) }, label = { Text("Leaves / $1 USDT") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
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
                                label = "Signup Bonus (leaves per friend)",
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
                            SectionHeader(title = "Withdraw Leaves & Networks", subtitle = "Manage logos, details & policies in More → Withdraw Methods")
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SoftTextField(
                                    value = firstWithdrawMin,
                                    onValueChange = { firstWithdrawMin = it.filter(Char::isDigit).take(7) },
                                    label = "1st Withdraw Min",
                                    placeholder = "500",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    testTag = "admin_first_withdraw_min_input",
                                    modifier = Modifier.weight(1f),
                                )
                                SoftTextField(
                                    value = subsequentWithdrawMin,
                                    onValueChange = { subsequentWithdrawMin = it.filter(Char::isDigit).take(7) },
                                    label = "Repeat Withdraw Min",
                                    placeholder = "1000",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    testTag = "admin_repeat_withdraw_min_input",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            SoftTextField(
                                value = maxWithdrawPerDay,
                                onValueChange = { maxWithdrawPerDay = it.filter(Char::isDigit).take(2) },
                                label = "Max Withdraws / Day (1–20)",
                                placeholder = "3",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                testTag = "admin_max_withdraw_per_day_input",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(12.dp))
                            withdrawList.forEachIndexed { idx, opt ->
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${opt.label} • ${opt.network} (${opt.currency})", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                        Text("Min (legacy): ${AppConstants.formatCoins(opt.minCoins)} leaves", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                        withdrawList.add(WithdrawOption(id = AppConstants.sanitizeId("${cleanLabel.lowercase()}_${cleanNet.lowercase()}"), label = cleanLabel, network = cleanNet, currency = newCurrency.ifBlank { "USDT" }, minCoins = (newMinCoins.toLongOrNull() ?: 1000L).coerceAtLeast(10L), enabled = true))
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
                                subtitle = "Enable/disable networks & set minimum deposit USD (hard floor: $0.10)",
                            )
                            Spacer(Modifier.height(10.dp))
                            ToggleRow("USDT BEP20 (BNB Smart Chain)", depositBep20Enabled) { depositBep20Enabled = it }
                            SoftTextField(
                                value = depositMinBep20,
                                onValueChange = { depositMinBep20 = it.filter { c -> c.isDigit() || c == '.' }.take(8) },
                                label = "Min Deposit USD (BEP20)",
                                placeholder = "1.0",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                testTag = "admin_min_bep20_input",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))
                            ToggleRow("USDT Polygon (Polygon PoS)", depositPolygonEnabled) { depositPolygonEnabled = it }
                            SoftTextField(
                                value = depositMinPolygon,
                                onValueChange = { depositMinPolygon = it.filter { c -> c.isDigit() || c == '.' }.take(8) },
                                label = "Min Deposit USD (Polygon)",
                                placeholder = "0.5",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                testTag = "admin_min_polygon_input",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))
                            ToggleRow("USDT ERC20 (Ethereum Mainnet)", depositErc20Enabled) { depositErc20Enabled = it }
                            SoftTextField(
                                value = depositMinErc20,
                                onValueChange = { depositMinErc20 = it.filter { c -> c.isDigit() || c == '.' }.take(8) },
                                label = "Min Deposit USD (ERC20)",
                                placeholder = "2.0",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                testTag = "admin_min_erc20_input",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))
                            ToggleRow("Litecoin (LTC)", depositLtcEnabled) { depositLtcEnabled = it }
                            SoftTextField(
                                value = depositMinLtc,
                                onValueChange = { depositMinLtc = it.filter { c -> c.isDigit() || c == '.' }.take(8) },
                                label = "Min Deposit USD (LTC)",
                                placeholder = "0.25",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                testTag = "admin_min_ltc_input",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))
                            ToggleRow("Binance Pay (USDT)", depositBinanceEnabled) { depositBinanceEnabled = it }
                            SoftTextField(
                                value = depositMinBinance,
                                onValueChange = { depositMinBinance = it.filter { c -> c.isDigit() || c == '.' }.take(8) },
                                label = "Min Deposit USD (Binance Pay)",
                                placeholder = "0.10",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                testTag = "admin_min_binance_input",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "The server enforces the highest of: $0.10 hard floor, your Admin minimum above, and CryptAPI's live blockchain minimum.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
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
                                    text = "Live payout preview: $effective leaves / completed video",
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
                            SectionHeader(title = "Ad Network")
                            Spacer(Modifier.height(10.dp))
                            ShadowDropdownSelector(
                                label = "Active Network",
                                items = AdNetworkType.entries,
                                selectedItem = selectedAdEnum,
                                itemLabel = { it.label },
                                onSelect = { adNetwork = it.name },
                                testTag = "admin_ad_network_dropdown",
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(value = adAppId, onValueChange = { adAppId = it.take(200) }, label = { Text("Ad App ID") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(value = adUnitId, onValueChange = { adUnitId = it.take(200) }, label = { Text("Rewarded Unit ID") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        }
                    }

                    SettingsSection.OFFERWALL -> {
                        GlassCard(accentBorder = MaterialTheme.colorScheme.primary, elevation = 6.dp) {
                            SectionHeader(title = "Offerwall.me", subtitle = "Hosted Offerwall in WebView")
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
                                label = "Reward Multiplier (1000 = \$0.001 → 1 leaf)",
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
