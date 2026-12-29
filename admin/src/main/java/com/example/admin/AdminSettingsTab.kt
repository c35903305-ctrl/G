package com.example.admin

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.core.ProfitCalculator
import com.example.data.model.AdNetworkType
import com.example.data.model.AppConfig
import com.example.data.model.WithdrawOption
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShadowDropdownSelector
import com.example.ui.components.SoftTextField
import com.example.ui.components.StatusChip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.RoseError
import kotlin.math.roundToLong

@Composable
fun AdminSettingsTab(
    config: AppConfig,
    isBusy: Boolean,
    onSave: (AppConfig) -> Unit,
) {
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

    var captchaCoins by remember(config.captchaCoins) { mutableStateOf(config.captchaCoins.toString()) }
    var captchaLimit by remember(config.captchaDailyLimit) { mutableStateOf(config.captchaDailyLimit.toString()) }
    var quizCoins by remember(config.quizCoins) { mutableStateOf(config.quizCoins.toString()) }
    var quizLimit by remember(config.quizDailyLimit) { mutableStateOf(config.quizDailyLimit.toString()) }
    var scratchMin by remember(config.scratchMinCoins) { mutableStateOf(config.scratchMinCoins.toString()) }
    var scratchMax by remember(config.scratchMaxCoins) { mutableStateOf(config.scratchMaxCoins.toString()) }
    var scratchLimit by remember(config.scratchDailyLimit) { mutableStateOf(config.scratchDailyLimit.toString()) }
    var checkInCoins by remember(config.dailyCheckInCoins) { mutableStateOf(config.dailyCheckInCoins.toString()) }
    var cooldownSec by remember(config.cooldownSeconds) { mutableStateOf(config.cooldownSeconds.toString()) }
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
    var offerwallMultiplier by remember(config.offerwallCoinsMultiplier) { mutableStateOf(config.offerwallCoinsMultiplier.toString()) }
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            GlassCard(accentBorder = if (maintenance) RoseError else MaterialTheme.colorScheme.primary, elevation = 7.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Maintenance Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Immediately blocks all users", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = maintenance, onCheckedChange = { maintenance = it }, modifier = Modifier.testTag("admin_maint_switch"))
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = maintMsg, onValueChange = { maintMsg = it.take(400) }, label = { Text("Maintenance Message") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = notice, onValueChange = { notice = it.take(400) }, label = { Text("Home Notice Banner") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
            }
        }

        item {
            GlassCard(elevation = 7.dp) {
                SectionHeader(title = "Version Control", subtitle = "Force update blocks outdated APKs")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = minVer, onValueChange = { minVer = it.filter(Char::isDigit) }, label = { Text("Min Code") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = latestVer, onValueChange = { latestVer = it.filter(Char::isDigit) }, label = { Text("Latest Code") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = latestVerName, onValueChange = { latestVerName = it.take(20) }, label = { Text("Ver Name") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = updateUrl, onValueChange = { updateUrl = it.take(500) }, label = { Text("Update Download URL") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = updateMsg, onValueChange = { updateMsg = it.take(400) }, label = { Text("Update Message") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
            }
        }

        item {
            GlassCard(accentBorder = AmberGold, elevation = 7.dp) {
                SectionHeader(title = "Exchange Rate & Valuation", subtitle = "Rewards credit 100% of the manual amounts set below")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = coinsPerUsd, onValueChange = { coinsPerUsd = it.filter(Char::isDigit) }, label = { Text("Leaves / $1 USDT") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = fallbackBdt, onValueChange = { fallbackBdt = it.filter(Char::isDigit) }, label = { Text("Fallback BDT") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                }
            }
        }

        item {
            GlassCard(accentBorder = MaterialTheme.colorScheme.primary, elevation = 7.dp) {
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
                    text = "Earning Commission: ${refCommissionPct.roundToLong()}% of every game/check-in earned by referred friends",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(value = refCommissionPct, onValueChange = { refCommissionPct = it }, valueRange = 0f..50f)
            }
        }

        item {
            GlassCard(elevation = 7.dp) {
                SectionHeader(title = "Withdraw Leaves & Networks", subtitle = "First/repeat mins & daily limit • Manage logos, details & policies in More → Withdraw Methods")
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

        item {
            GlassCard(elevation = 7.dp) {
                SectionHeader(title = "Games, Daily Limits & Cooldown", subtitle = "Per-game cooldown runs independently")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = captchaCoins, onValueChange = { captchaCoins = it.filter(Char::isDigit) }, label = { Text("Captcha Leaves") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = captchaLimit, onValueChange = { captchaLimit = it.filter(Char::isDigit) }, label = { Text("Captcha/Day") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = quizCoins, onValueChange = { quizCoins = it.filter(Char::isDigit) }, label = { Text("Quiz Leaves") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = quizLimit, onValueChange = { quizLimit = it.filter(Char::isDigit) }, label = { Text("Quiz/Day") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = scratchMin, onValueChange = { scratchMin = it.filter(Char::isDigit) }, label = { Text("Scratch Min") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = scratchMax, onValueChange = { scratchMax = it.filter(Char::isDigit) }, label = { Text("Scratch Max") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = scratchLimit, onValueChange = { scratchLimit = it.filter(Char::isDigit) }, label = { Text("Limit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = checkInCoins, onValueChange = { checkInCoins = it.filter(Char::isDigit) }, label = { Text("Check-In Leaves") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = cooldownSec, onValueChange = { cooldownSec = it.filter(Char::isDigit) }, label = { Text("Cooldown (sec)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                }
            }
        }

        item {
            GlassCard(elevation = 7.dp) {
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
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = adAppId, onValueChange = { adAppId = it.take(200) }, label = { Text("Ad App ID") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = adUnitId, onValueChange = { adUnitId = it.take(200) }, label = { Text("Rewarded Unit ID") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
            }
        }

        item {
            GlassCard(accentBorder = MaterialTheme.colorScheme.primary, elevation = 7.dp) {
                SectionHeader(title = "Offerwall.me", subtitle = "Hosted Offerwall in WebView • keys stay in Cloudflare Secrets")
                Spacer(Modifier.height(6.dp))
                ToggleRow("Enable Offerwall for Users", offerwallEnabled) { offerwallEnabled = it }
                Spacer(Modifier.height(8.dp))
                SoftTextField(
                    value = offerwallMultiplier,
                    onValueChange = { offerwallMultiplier = it.filter(Char::isDigit).take(6) },
                    label = "Reward Multiplier (1 = exact, 1000 = \$1 → 1000 leaves)",
                    placeholder = "1",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    testTag = "admin_offerwall_multiplier_input",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item {
            GlassCard(accentBorder = AmberGold, elevation = 7.dp) {
                SectionHeader(title = "PR.Social (Instagram)", subtitle = "Token stays in Cloudflare Secret • PR_SOCIAL_API_TOKEN")
                Spacer(Modifier.height(6.dp))
                ToggleRow("Enable Social Section for Users", socialEnabled) { socialEnabled = it }
                ToggleRow("Allow Instagram Likes", socialAllowLikes) { socialAllowLikes = it }
                ToggleRow("Allow Instagram Follows", socialAllowFollows) { socialAllowFollows = it }
                Spacer(Modifier.height(8.dp))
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

        item {
            GlassCard(accentBorder = RoseError, elevation = 7.dp) {
                SectionHeader(title = "Security Enforcement", subtitle = "Toggle strict blocking rules")
                Spacer(Modifier.height(6.dp))
                ToggleRow("Block VPN / Proxy", enforceVpn) { enforceVpn = it }
                ToggleRow("Block Ad Blocker / Private DNS", enforceAdBlock) { enforceAdBlock = it }
                ToggleRow("Block Rooted Devices", enforceRoot) { enforceRoot = it }
                ToggleRow("Block Modified / Repackaged App", enforceMod) { enforceMod = it }
            }
        }

        item {
            Button(
                onClick = {
                    val sMin = (scratchMin.toLongOrNull() ?: 5L).coerceAtLeast(1L)
                    val sMax = (scratchMax.toLongOrNull() ?: 25L).coerceAtLeast(sMin)
                    onSave(
                        config.copy(
                            notice = notice.trim(),
                            maintenance = maintenance,
                            maintenanceMessage = maintMsg.trim(),
                            minRequiredVersionCode = (minVer.toLongOrNull() ?: 1L).coerceAtLeast(1L),
                            latestVersionCode = (latestVer.toLongOrNull() ?: 1L).coerceAtLeast(1L),
                            latestVersionName = latestVerName.trim().ifBlank { "2.0" },
                            updateUrl = updateUrl.trim(),
                            updateMessage = updateMsg.trim(),
                            ownerMarginPercent = 0L,
                            coinsPerUsd = (coinsPerUsd.toLongOrNull() ?: 1000L).coerceAtLeast(10L),
                            usdToBdtRate = (fallbackBdt.toLongOrNull() ?: 120L).coerceIn(10L, 500L),
                            captchaCoins = (captchaCoins.toLongOrNull() ?: 10L).coerceAtLeast(1L),
                            captchaDailyLimit = (captchaLimit.toLongOrNull() ?: 15L).coerceAtLeast(1L),
                            quizCoins = (quizCoins.toLongOrNull() ?: 12L).coerceAtLeast(1L),
                            quizDailyLimit = (quizLimit.toLongOrNull() ?: 15L).coerceAtLeast(1L),
                            scratchMinCoins = sMin,
                            scratchMaxCoins = sMax,
                            scratchDailyLimit = (scratchLimit.toLongOrNull() ?: 10L).coerceAtLeast(1L),
                            dailyCheckInCoins = (checkInCoins.toLongOrNull() ?: 20L).coerceAtLeast(1L),
                            referralBonusCoins = (refBonusCoins.toLongOrNull() ?: 100L).coerceIn(1L, 5000L),
                            referralCommissionPercent = refCommissionPct.roundToLong().coerceIn(0L, 50L),
                            cooldownSeconds = (cooldownSec.toLongOrNull() ?: 25L).coerceIn(0L, 3600L),
                            firstWithdrawMinCoins = (firstWithdrawMin.toLongOrNull() ?: 500L).coerceIn(10L, 1_000_000L),
                            subsequentWithdrawMinCoins = (subsequentWithdrawMin.toLongOrNull() ?: 1000L).coerceIn(10L, 1_000_000L),
                            maxWithdrawPerDay = (maxWithdrawPerDay.toLongOrNull() ?: 3L).coerceIn(1L, 20L),
                            withdrawOptions = withdrawList.toList().ifEmpty { WithdrawOption.defaults() },
                            adNetwork = adNetwork,
                            adAppId = adAppId.trim(),
                            adRewardedUnitId = adUnitId.trim(),
                            securityEnforceVpn = enforceVpn,
                            securityEnforceAdBlock = enforceAdBlock,
                            securityEnforceRoot = enforceRoot,
                            securityEnforceMod = enforceMod,
                            offerwallEnabled = offerwallEnabled,
                            offerwallCoinsMultiplier = (offerwallMultiplier.toLongOrNull() ?: 1L).coerceIn(1L, 100000L),
                            socialEnabled = socialEnabled,
                            prSocialCoinsMultiplier = (prSocialMultiplier.toLongOrNull() ?: 1000L).coerceIn(1L, 100000L),
                            socialAllowLikes = socialAllowLikes,
                            socialAllowFollows = socialAllowFollows,
                            // Preserve existing Cloudflare Worker URL silently without exposing it in UI
                            workerUrl = config.workerUrl.trim().trimEnd('/'),
                        )
                    )
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("admin_save_config_btn"),
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save All Settings Live")
            }
            Spacer(Modifier.height(20.dp))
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
