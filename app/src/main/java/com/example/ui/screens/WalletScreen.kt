package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.core.LocalStrings
import com.example.core.ProfitCalculator
import com.example.core.ServerTimeProvider
import com.example.data.model.WithdrawOption
import com.example.ui.components.CoinPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LeafTokenIcon
import com.example.ui.components.SectionHeader
import com.example.ui.components.SoftTextField
import com.example.ui.components.StatusChip
import com.example.ui.components.WalletShimmerSkeleton
import com.example.ui.components.WithdrawStatusBadge
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.viewmodel.MainUiState
import java.util.Locale

private data class MethodBrandStyle(val color: Color, val monogram: String)

private fun brandStyleFor(option: WithdrawOption): MethodBrandStyle {
    val key = "${option.label} ${option.currency}".lowercase(Locale.US)
    return when {
        "bkash" in key -> MethodBrandStyle(Color(0xFFE2136E), "bK")
        "nagad" in key -> MethodBrandStyle(Color(0xFFF6921E), "N")
        "rocket" in key -> MethodBrandStyle(Color(0xFF8C3494), "R")
        "upay" in key -> MethodBrandStyle(Color(0xFF005BAA), "U")
        "usdt" in key || "tether" in key -> MethodBrandStyle(Color(0xFF26A17B), "₮")
        "trx" in key || "tron" in key -> MethodBrandStyle(Color(0xFFEF0027), "T")
        "btc" in key || "bitcoin" in key -> MethodBrandStyle(Color(0xFFF7931A), "₿")
        "eth" in key || "ethereum" in key -> MethodBrandStyle(Color(0xFF627EEA), "Ξ")
        "bnb" in key || "binance" in key -> MethodBrandStyle(Color(0xFFF3BA2F), "B")
        "ltc" in key || "litecoin" in key -> MethodBrandStyle(Color(0xFF345D9D), "Ł")
        else -> MethodBrandStyle(
            Color(0xFF176B4D),
            option.label.trim().take(2).uppercase(Locale.US).ifBlank { "CM" },
        )
    }
}

@Composable
fun WalletScreen(
    state: MainUiState,
    getSavedAccount: (String) -> String,
    onRefreshRate: () -> Unit,
    onSubmitWithdraw: (WithdrawOption, String, Long) -> Unit,
    onOpenSupport: () -> Unit = {},
) {
    val strings = LocalStrings.current
    if (state.isLoadingProfile && state.user == null) {
        WalletShimmerSkeleton()
        return
    }
    val cfg = state.config
    val isFirstWithdraw = (state.user?.withdrawCount ?: 0L) == 0L
    val ruleMinLeaves = (if (isFirstWithdraw) cfg.firstWithdrawMinCoins else cfg.subsequentWithdrawMinCoins)
        .coerceAtLeast(10L)
    val enabledOptions = remember(cfg.withdrawOptions) {
        cfg.withdrawOptions.filter { it.enabled }.ifEmpty { WithdrawOption.defaults() }
    }
    var selectedOptionId by remember(enabledOptions) {
        mutableStateOf(enabledOptions.first().id)
    }
    val selectedOption = enabledOptions.firstOrNull { it.id == selectedOptionId } ?: enabledOptions.first()

    var accountInput by remember(selectedOption.id) { mutableStateOf(getSavedAccount(selectedOption.id)) }
    var coinsInput by remember(selectedOption.id, ruleMinLeaves) { mutableStateOf(ruleMinLeaves.toString()) }

    LaunchedEffect(selectedOption.id, state.user?.savedAccounts) {
        val saved = getSavedAccount(selectedOption.id)
        if (saved.isNotBlank() && accountInput.isBlank()) {
            accountInput = saved
        }
    }

    val coinsLong = coinsInput.toLongOrNull() ?: 0L
    val isBdt = selectedOption.currency.equals("BDT", ignoreCase = true)
    val estReceive = if (isBdt) {
        "৳${ProfitCalculator.round2(ProfitCalculator.coinsToBdt(coinsLong, cfg.coinsPerUsd, state.usdtToBdtRate))}"
    } else {
        "${ProfitCalculator.round4(ProfitCalculator.coinsToUsd(coinsLong, cfg.coinsPerUsd))} ${selectedOption.currency}"
    }
    val isValidAcc = AppConstants.isValidWithdrawAddress(selectedOption.currency, selectedOption.network, accountInput)
    val hasSaved = getSavedAccount(selectedOption.id).isNotBlank()
    val balance = state.user?.coins ?: 0L
    val maxPerDay = cfg.maxWithdrawPerDay.coerceIn(1L, 20L)
    val usedToday = state.user?.withdrawsUsedToday(ServerTimeProvider.todayUtcIso()) ?: 0L
    val dailyLimitReached = usedToday >= maxPerDay
    val canSubmit = !state.isBusy && !dailyLimitReached && isValidAcc && coinsLong >= ruleMinLeaves && coinsLong <= balance

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(title = strings.walletTitle)
        }

        // Balance + Live Rate Card
        item {
            GlassCard(accentBorder = ElectricEmerald, elevation = 9.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(strings.totalBalance, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LeafTokenIcon(size = 26.dp, contentDescription = strings.coinsLabel)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${AppConstants.formatCoins(balance)} ${strings.coinsLabel}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    IconButton(onClick = onRefreshRate, modifier = Modifier.testTag("wallet_refresh_rate_btn")) {
                        Icon(Icons.Filled.Refresh, contentDescription = strings.refresh)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.CurrencyExchange, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                    Text(
                        text = "1 USDT = ৳${String.format(Locale.US, "%.2f", state.usdtToBdtRate)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = CyberCyan,
                    )
                    StatusChip(text = state.rateSource, color = CyberCyan)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip(
                        text = "${strings.withdrawLimitToday} $usedToday / $maxPerDay",
                        color = if (dailyLimitReached) MaterialTheme.colorScheme.error else ElectricEmerald,
                    )
                    StatusChip(
                        text = if (isFirstWithdraw) {
                            if (strings.isBengali) "১ম মিনিমাম: $ruleMinLeaves" else "1st Min: $ruleMinLeaves"
                        } else {
                            if (strings.isBengali) "পরবর্তী মিনিমাম: $ruleMinLeaves" else "Repeat Min: $ruleMinLeaves"
                        },
                        color = CyberCyan,
                    )
                }
            }
        }

        // Selectable Branded Logo Cards for Withdrawal Methods
        item {
            Text(
                text = strings.selectMethod,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 2.dp),
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                enabledOptions.chunked(2).forEach { rowOptions ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowOptions.forEach { opt ->
                            WithdrawMethodLogoCard(
                                option = opt,
                                effectiveMin = ruleMinLeaves,
                                selected = opt.id == selectedOption.id,
                                minLabel = strings.minWithdrawLabel,
                                onClick = {
                                    selectedOptionId = opt.id
                                    accountInput = getSavedAccount(opt.id)
                                    coinsInput = ruleMinLeaves.toString()
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowOptions.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Withdraw Form using SoftTextField (zero floating label notch cutout)
        item {
            val brand = brandStyleFor(selectedOption)
            GlassCard(elevation = 8.dp, accentBorder = brand.color) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(brand.color),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = brand.monogram,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "${selectedOption.label} • ${selectedOption.network}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (hasSaved) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.BookmarkAdded, contentDescription = null, tint = ElectricEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.savedBadge, style = MaterialTheme.typography.labelSmall, color = ElectricEmerald)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                SoftTextField(
                    value = accountInput,
                    onValueChange = { accountInput = it.take(140) },
                    label = if (isBdt) strings.accountHintPhone else strings.accountHintAddress,
                    placeholder = if (isBdt) "017XXXXXXXX" else "T... / 0x...",
                    singleLine = true,
                    isError = accountInput.isNotBlank() && !isValidAcc,
                    testTag = "withdraw_account_input",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                SoftTextField(
                    value = coinsInput,
                    onValueChange = { coinsInput = it.filter(Char::isDigit).take(9) },
                    label = "${strings.amountCoinsLabel} (${strings.minWithdrawLabel} $ruleMinLeaves ${strings.coinsLabel})",
                    placeholder = ruleMinLeaves.toString(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    trailingIcon = {
                        TextButton(
                            onClick = { coinsInput = balance.coerceAtLeast(0L).toString() },
                            enabled = balance > 0L,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("withdraw_max_btn"),
                        ) {
                            Text(
                                text = "MAX",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (balance > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    testTag = "withdraw_coins_input",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(strings.youReceive, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(estReceive, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(14.dp))
                if (dailyLimitReached) {
                    Text(
                        text = strings.withdrawLimitReached,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.height(10.dp))
                }
                Button(
                    onClick = { onSubmitWithdraw(selectedOption, accountInput.trim(), coinsLong) },
                    enabled = canSubmit,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("withdraw_submit_btn"),
                ) {
                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.submitWithdraw)
                }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onOpenSupport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("withdraw_manual_support_btn"),
                ) {
                    Text(
                        text = if (strings.isBengali) {
                            "উইথড্র মেথড পাওয়া যাচ্ছে না? ম্যানুয়াল উইথড্রর জন্য সাপোর্টে যোগাযোগ করুন।"
                        } else {
                            "Withdraw method unavailable? Contact support for manual."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        item {
            SectionHeader(title = strings.withdrawHistory)
        }
        if (state.withdraws.isEmpty()) {
            item {
                EmptyStateCard(Icons.Filled.AccountBalanceWallet, strings.noWithdrawHistory)
            }
        } else {
            items(state.withdraws, key = { it.id }) { wd ->
                GlassCard(cornerRadius = 18.dp, elevation = 5.dp, contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${wd.method} • ${wd.network}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text(wd.accountDetails, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            Text(
                                text = AppConstants.formatDateTime(wd.createdAt?.toDate()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            CoinPill(AppConstants.formatCoins(wd.coins))
                            Spacer(Modifier.height(4.dp))
                            WithdrawStatusBadge(wd.status)
                        }
                    }
                    if (wd.ownerNote.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(wd.ownerNote, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun WithdrawMethodLogoCard(
    option: WithdrawOption,
    effectiveMin: Long,
    selected: Boolean,
    minLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isAppDarkTheme()
    val brand = brandStyleFor(option)
    val shape = RoundedCornerShape(18.dp)
    val bgColor = if (selected) {
        if (dark) Color(0xFF1A3127) else Color(0xFFE7F3EC)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val shadowColor = if (selected) {
        brand.color.copy(alpha = if (dark) 0.5f else 0.34f)
    } else if (dark) {
        Color.Black.copy(alpha = 0.55f)
    } else {
        Color(0xFF18211B).copy(alpha = 0.14f)
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = if (selected) 10.dp else 5.dp,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor,
            )
            .clip(shape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(12.dp)
            .testTag("withdraw_method_card_${option.id}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(brand.color),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = brand.monogram,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = option.label,
                        tint = brand.color,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = option.label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${option.network} • $minLabel $effectiveMin",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
