package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.ProfitCalculator
import com.example.data.model.AdNetworkType
import com.example.data.model.AppConfig
import com.example.ui.theme.EmeraldDeep
import kotlin.math.roundToInt

@Composable
fun OwnerConfigTab(
    config: AppConfig,
    isSaving: Boolean,
    onSave: (AppConfig) -> Unit,
) {
    var appName by remember(config.appName) { mutableStateOf(config.appName) }
    var notice by remember(config.notice) { mutableStateOf(config.notice) }
    var maintenance by remember(config.maintenance) { mutableStateOf(config.maintenance) }
    var marginPercent by remember(config.ownerMarginPercent) { mutableFloatStateOf(config.ownerMarginPercent.toFloat()) }
    var coinsPerUsd by remember(config.coinsPerUsd) { mutableStateOf(config.coinsPerUsd.toString()) }
    var usdToBdt by remember(config.usdToBdtRate) { mutableStateOf(config.usdToBdtRate.toString()) }
    var prSocialBase by remember(config.prSocialBaseCoins) { mutableStateOf(config.prSocialBaseCoins.toString()) }
    var captchaCoins by remember(config.captchaCoins) { mutableStateOf(config.captchaCoins.toString()) }
    var quizCoins by remember(config.quizCoins) { mutableStateOf(config.quizCoins.toString()) }
    var dailyLimit by remember(config.dailyTaskLimit) { mutableStateOf(config.dailyTaskLimit.toString()) }
    var cooldown by remember(config.cooldownSeconds) { mutableStateOf(config.cooldownSeconds.toString()) }
    var minWithdraw by remember(config.minWithdrawCoins) { mutableStateOf(config.minWithdrawCoins.toString()) }
    var adNetwork by remember(config.adNetwork) { mutableStateOf(config.resolvedAdNetwork()) }
    var adAppId by remember(config.adAppId) { mutableStateOf(config.adAppId) }
    var adUnitId by remember(config.adRewardedUnitId) { mutableStateOf(config.adRewardedUnitId) }

    val previewGross = prSocialBase.toIntOrNull()?.coerceIn(1, 5000) ?: 25
    val previewSplit = ProfitCalculator.computeSplit(previewGross, marginPercent.roundToInt())

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Live Profit Margin Calculator Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "ওনার প্রফিট মার্জিন: ${marginPercent.roundToInt()}%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldDeep,
                    )
                    Slider(
                        value = marginPercent,
                        onValueChange = { marginPercent = it },
                        valueRange = 0f..90f,
                        steps = 17,
                    )
                    Text(
                        text = "প্রিভিউ (Gross $previewGross কয়েন): আপনার লাভ = ${previewSplit.ownerProfitCoins} কয়েন • ইউজার পাবে = ${previewSplit.userCoins} কয়েন",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldDeep,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Alternative Ad Network Selector (for new apps where AdMob may restrict)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("অ্যাড নেটওয়ার্ক (শুধু গেমসের জন্য)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "নতুন অ্যাপে AdMob লিমিট থাকলে Unity Ads, AppLovin বা Start.io বেছে নিতে পারেন। PR.SOCIAL টাস্কে কোনো অ্যাড দেখানো হবে না।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AdNetworkType.entries.forEach { net ->
                            FilterChip(
                                selected = adNetwork == net,
                                onClick = { adNetwork = net },
                                label = { Text(net.label) },
                            )
                        }
                    }
                    Text(
                        text = adNetwork.helper,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    OutlinedTextField(
                        value = adAppId,
                        onValueChange = { adAppId = it },
                        label = { Text("Ad Network App ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = adUnitId,
                        onValueChange = { adUnitId = it },
                        label = { Text("Rewarded Ad Unit / Placement ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Economy & Rate Settings
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("রেট, টাস্ক ও সীমা", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NumberField("কয়েন / $1", coinsPerUsd, { coinsPerUsd = it }, Modifier.weight(1f))
                        NumberField("USD → BDT", usdToBdt, { usdToBdt = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NumberField("PR.SOCIAL বেস", prSocialBase, { prSocialBase = it }, Modifier.weight(1f))
                        NumberField("মিনিমাম উইথড্র", minWithdraw, { minWithdraw = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NumberField("ক্যাপচা কয়েন", captchaCoins, { captchaCoins = it }, Modifier.weight(1f))
                        NumberField("কুইজ কয়েন", quizCoins, { quizCoins = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NumberField("ডেইলি লিমিট", dailyLimit, { dailyLimit = it }, Modifier.weight(1f))
                        NumberField("কুলডাউন (sec)", cooldown, { cooldown = it }, Modifier.weight(1f))
                    }
                }
            }
        }

        // General Notice & Maintenance
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("সাধারণ সেটিংস", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = appName,
                        onValueChange = { appName = it.take(30) },
                        label = { Text("অ্যাপের নাম") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = notice,
                        onValueChange = { notice = it.take(400) },
                        label = { Text("হোম নোটিশ ব্যানার") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("মেইনটেন্যান্স মোড", style = MaterialTheme.typography.titleSmall)
                            Text("চালু থাকলে সাধারণ ইউজাররা টাস্ক করতে পারবে না", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = maintenance, onCheckedChange = { maintenance = it })
                    }
                }
            }
        }

        item {
            Button(
                onClick = {
                    val updated = config.copy(
                        appName = appName.trim().ifBlank { "CoinMint" },
                        notice = notice.trim(),
                        maintenance = maintenance,
                        ownerMarginPercent = marginPercent.roundToInt().coerceIn(0, 90),
                        coinsPerUsd = (coinsPerUsd.toIntOrNull() ?: config.coinsPerUsd).coerceIn(10, 100000),
                        usdToBdtRate = (usdToBdt.toIntOrNull() ?: config.usdToBdtRate).coerceIn(10, 500),
                        prSocialBaseCoins = (prSocialBase.toIntOrNull() ?: config.prSocialBaseCoins).coerceIn(1, 5000),
                        captchaCoins = (captchaCoins.toIntOrNull() ?: config.captchaCoins).coerceIn(1, 500),
                        quizCoins = (quizCoins.toIntOrNull() ?: config.quizCoins).coerceIn(1, 500),
                        dailyTaskLimit = (dailyLimit.toIntOrNull() ?: config.dailyTaskLimit).coerceIn(1, 500),
                        cooldownSeconds = (cooldown.toIntOrNull() ?: config.cooldownSeconds).coerceIn(0, 3600),
                        minWithdrawCoins = (minWithdraw.toIntOrNull() ?: config.minWithdrawCoins).coerceIn(10, 1000000),
                        adNetwork = adNetwork.name,
                        adAppId = adAppId.trim(),
                        adRewardedUnitId = adUnitId.trim(),
                    )
                    onSave(updated)
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_owner_config_button"),
            ) {
                Text(if (isSaving) "সংরক্ষণ হচ্ছে..." else "সব সেটিংস সংরক্ষণ করুন")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.filter(Char::isDigit).take(7)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}
