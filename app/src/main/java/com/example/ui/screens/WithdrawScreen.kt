package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.AppConstants
import com.example.core.LocalStrings
import com.example.core.ProfitCalculator
import com.example.core.ServerTimeProvider
import com.example.data.model.WithdrawOption
import com.example.ui.components.GlassCard
import com.example.ui.components.LeafTokenIcon
import com.example.ui.components.SoftTextField
import com.example.ui.components.StatusChip
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.viewmodel.MainUiState
import java.util.Locale

private data class WithdrawBrandStyle(val color: Color, val monogram: String)

private fun withdrawBrandStyleFor(option: WithdrawOption): WithdrawBrandStyle {
    val key = "${option.label} ${option.currency}".lowercase(Locale.US)
    return when {
        "bkash" in key -> WithdrawBrandStyle(Color(0xFFE2136E), "bK")
        "nagad" in key -> WithdrawBrandStyle(Color(0xFFF6921E), "N")
        "rocket" in key -> WithdrawBrandStyle(Color(0xFF8C3494), "R")
        "upay" in key -> WithdrawBrandStyle(Color(0xFF005BAA), "U")
        "usdt" in key || "tether" in key -> WithdrawBrandStyle(Color(0xFF26A17B), "₮")
        "trx" in key || "tron" in key -> WithdrawBrandStyle(Color(0xFFEF0027), "T")
        "btc" in key || "bitcoin" in key -> WithdrawBrandStyle(Color(0xFFF7931A), "₿")
        "eth" in key || "ethereum" in key -> WithdrawBrandStyle(Color(0xFF627EEA), "Ξ")
        "bnb" in key || "binance" in key -> WithdrawBrandStyle(Color(0xFFF3BA2F), "B")
        "ltc" in key || "litecoin" in key -> WithdrawBrandStyle(Color(0xFF345D9D), "Ł")
        else -> WithdrawBrandStyle(
            Color(0xFF176B45),
            option.label.trim().take(2).uppercase(Locale.US).ifBlank { "LR" },
        )
    }
}

@Composable
fun WithdrawScreen(
    state: MainUiState,
    getSavedAccount: (String) -> String,
    onSubmitWithdraw: (WithdrawOption, String, Long) -> Unit,
    onOpenSupport: () -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    val isBn = strings.isBengali
    val cfg = state.config
    val balance = state.user?.coins ?: 0.0
    val isFirstWithdraw = (state.user?.withdrawCount ?: 0L) == 0L
    val ruleMinLeaves = (if (isFirstWithdraw) cfg.firstWithdrawMinCoins else cfg.subsequentWithdrawMinCoins)
        .coerceAtLeast(10L)
    val ruleMinUsdFmt = AppConstants.formatCoins(ruleMinLeaves, cfg.coinsPerUsd)
    val enabledOptions = remember(cfg.withdrawOptions) {
        cfg.withdrawOptions.filter { it.enabled }.ifEmpty { WithdrawOption.defaults() }
    }
    var selectedOptionId by remember { mutableStateOf<String?>(null) }
    val selectedOption = remember(selectedOptionId, enabledOptions) {
        selectedOptionId?.let { id -> enabledOptions.firstOrNull { it.id == id } }
    }

    val maxPerDay = cfg.maxWithdrawPerDay.coerceIn(1L, 20L)
    val usedToday = state.user?.withdrawsUsedToday(ServerTimeProvider.todayUtcIso()) ?: 0L
    val dailyLimitReached = usedToday >= maxPerDay

    if (selectedOption != null) {
        // Step 2: Dedicated Withdraw Form Page for the selected method
        WithdrawFormPage(
            option = selectedOption,
            state = state,
            balance = balance,
            ruleMinLeaves = ruleMinLeaves,
            isFirstWithdraw = isFirstWithdraw,
            usedToday = usedToday,
            maxPerDay = maxPerDay,
            dailyLimitReached = dailyLimitReached,
            savedAccount = getSavedAccount(selectedOption.id),
            onSubmit = { account, amount ->
                onSubmitWithdraw(selectedOption, account, amount)
                onBack()
            },
            onOpenSupport = onOpenSupport,
            onBack = { selectedOptionId = null },
        )
        return
    }

    // Step 1: Withdrawal Methods List Page (NOT a grid)
    BackHandler { onBack() }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            shadowElevation = 3.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("withdraw_page_back_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = if (isBn) "ফিরে যান" else "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "উইথড্র মেথড" else "Withdraw Methods",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (isBn) "যেকোনো একটি মেথড বেছে নিন" else "Select a method to continue",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                GlassCard(accentBorder = ElectricEmerald, elevation = 5.dp, contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = strings.totalBalance,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LeafTokenIcon(size = 22.dp, contentDescription = strings.coinsLabel)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = AppConstants.formatCoins(balance, cfg.coinsPerUsd),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusChip(
                                text = "${strings.withdrawLimitToday} $usedToday / $maxPerDay",
                                color = if (dailyLimitReached) MaterialTheme.colorScheme.error else ElectricEmerald,
                            )
                            StatusChip(
                                text = if (isFirstWithdraw) {
                                    if (isBn) "১ম মিনিমাম: $ruleMinUsdFmt" else "1st Min: $ruleMinUsdFmt"
                                } else {
                                    if (isBn) "মিনিমাম: $ruleMinUsdFmt" else "Min: $ruleMinUsdFmt"
                                },
                                color = CyberCyan,
                            )
                        }
                    }
                }
            }

            items(enabledOptions, key = { it.id }) { opt ->
                WithdrawMethodListCard(
                    option = opt,
                    effectiveMin = ruleMinLeaves,
                    coinsPerUsd = cfg.coinsPerUsd,
                    hasSavedAccount = getSavedAccount(opt.id).isNotBlank(),
                    isBn = isBn,
                    minLabel = strings.minWithdrawLabel,
                    savedLabel = strings.savedBadge,
                    onClick = { selectedOptionId = opt.id },
                )
            }

            item {
                TextButton(
                    onClick = onOpenSupport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("withdraw_manual_support_btn"),
                ) {
                    Text(
                        text = if (isBn) {
                            "উইথড্র মেথড পাওয়া যাচ্ছে না? ম্যানুয়াল উইথড্রর জন্য সাপোর্টে যোগাযোগ করুন।"
                        } else {
                            "Withdraw method unavailable? Contact support for manual."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun WithdrawMethodListCard(
    option: WithdrawOption,
    effectiveMin: Long,
    coinsPerUsd: Long,
    hasSavedAccount: Boolean,
    isBn: Boolean,
    minLabel: String,
    savedLabel: String,
    onClick: () -> Unit,
) {
    val dark = isAppDarkTheme()
    val brand = withdrawBrandStyleFor(option)
    val detailText = option.description.ifBlank {
        "${option.network} • $minLabel ${AppConstants.formatCoins(effectiveMin, coinsPerUsd)}"
    }

    GlassCard(
        cornerRadius = 18.dp,
        elevation = 4.dp,
        accentBorder = brand.color.copy(alpha = 0.28f),
        onClick = onClick,
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("withdraw_method_card_${option.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Left Logo (Admin-uploaded image or brand monogram fallback)
            WithdrawMethodLogo(
                option = option,
                brand = brand,
                size = 56.dp,
            )

            // Right Details beside logo
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Surface(
                        shape = CircleShape,
                        color = brand.color.copy(alpha = if (dark) 0.24f else 0.14f),
                    ) {
                        Text(
                            text = option.currency,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (dark) Color.White else brand.color,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    if (hasSavedAccount) {
                        Surface(
                            shape = CircleShape,
                            color = ElectricEmerald.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = savedLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ElectricEmerald,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = detailText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${option.network} • $minLabel ${AppConstants.formatCoins(effectiveMin, coinsPerUsd)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (option.policy.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = if (isBn) "নির্দেশনা" else "Policy",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = AmberGold,
                            )
                        }
                    }
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = option.label,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WithdrawFormPage(
    option: WithdrawOption,
    state: MainUiState,
    balance: Double,
    ruleMinLeaves: Long,
    isFirstWithdraw: Boolean,
    usedToday: Long,
    maxPerDay: Long,
    dailyLimitReached: Boolean,
    savedAccount: String,
    onSubmit: (String, Long) -> Unit,
    onOpenSupport: () -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    val isBn = strings.isBengali
    val cfg = state.config
    val brand = withdrawBrandStyleFor(option)
    val minUsdValue = AppConstants.leavesToUsd(ruleMinLeaves, cfg.coinsPerUsd)
    val minUsdFormatted = AppConstants.formatCoins(ruleMinLeaves, cfg.coinsPerUsd)
    val minUsdPlain = String.format(Locale.US, "%.3f", minUsdValue)

    var accountInput by remember(option.id) { mutableStateOf(savedAccount) }
    var usdInput by remember(option.id, ruleMinLeaves) { mutableStateOf(minUsdPlain) }

    LaunchedEffect(option.id, savedAccount) {
        if (savedAccount.isNotBlank() && accountInput.isBlank()) {
            accountInput = savedAccount
        }
    }

    BackHandler { onBack() }

    val enteredUsd = usdInput.toDoubleOrNull() ?: 0.0
    val safeCoinsPerUsd = cfg.coinsPerUsd.coerceAtLeast(1L)
    val coinsDouble = enteredUsd * safeCoinsPerUsd.toDouble()
    val coinsLong = kotlin.math.floor(coinsDouble + 1e-9).toLong()
    val isBdt = option.currency.equals("BDT", ignoreCase = true)
    val estReceive = if (isBdt) {
        "৳${ProfitCalculator.floor2(ProfitCalculator.coinsToBdt(coinsDouble, cfg.coinsPerUsd, state.usdtToBdtRate))}"
    } else {
        "${ProfitCalculator.floor4(enteredUsd)} ${option.currency}"
    }
    val isValidAcc = AppConstants.isValidWithdrawAddress(option.currency, option.network, accountInput)
    val canSubmit = !state.isBusy && !dailyLimitReached && isValidAcc && coinsLong >= ruleMinLeaves && coinsDouble <= (balance + 1e-6)

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            shadowElevation = 3.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("withdraw_form_back_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = if (isBn) "মেথড তালিকায় ফিরে যান" else "Back to methods",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isBn) "${option.label} উইথড্র" else "${option.label} Withdraw",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Selected Method Summary Card
            item {
                GlassCard(elevation = 6.dp, accentBorder = brand.color.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        WithdrawMethodLogo(option = option, brand = brand, size = 56.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${option.label} • ${option.network}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = option.description.ifBlank {
                                    if (isBn) {
                                        "ব্যালেন্স: ${AppConstants.formatCoins(balance, cfg.coinsPerUsd)} • মিনিমাম: $minUsdFormatted"
                                    } else {
                                        "Balance: ${AppConstants.formatCoins(balance, cfg.coinsPerUsd)} • Min: $minUsdFormatted"
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                StatusChip(
                                    text = "${strings.withdrawLimitToday} $usedToday / $maxPerDay",
                                    color = if (dailyLimitReached) MaterialTheme.colorScheme.error else ElectricEmerald,
                                )
                                StatusChip(
                                    text = if (isFirstWithdraw) {
                                        if (isBn) "১ম মিনিমাম: $minUsdFormatted" else "1st Min: $minUsdFormatted"
                                    } else {
                                        if (isBn) "মিনিমাম: $minUsdFormatted" else "Min: $minUsdFormatted"
                                    },
                                    color = CyberCyan,
                                )
                            }
                        }
                    }
                    if (savedAccount.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.BookmarkAdded, contentDescription = null, tint = ElectricEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.savedBadge, style = MaterialTheme.typography.labelSmall, color = ElectricEmerald)
                        }
                    }
                }
            }

            // Optional Admin-configured Policy / Instructions card
            if (option.policy.isNotBlank()) {
                item {
                    GlassCard(accentBorder = AmberGold.copy(alpha = 0.55f), elevation = 4.dp, contentPadding = PaddingValues(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = if (isBn) "নীতিমালা ও নির্দেশনা" else "Policy & Instructions",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = option.policy,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Payout Form
            item {
                GlassCard(elevation = 7.dp, accentBorder = ElectricEmerald.copy(alpha = 0.4f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isBn) "পেমেন্ট তথ্য দিন" else "Payout Details",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LeafTokenIcon(size = 16.dp)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = AppConstants.formatCoins(balance, cfg.coinsPerUsd),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = ElectricEmerald,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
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
                        value = usdInput,
                        onValueChange = { raw ->
                            val filtered = buildString {
                                var seenDot = false
                                var decimals = 0
                                for (ch in raw) {
                                    when {
                                        ch.isDigit() -> {
                                            if (!seenDot || decimals < 3) {
                                                append(ch)
                                                if (seenDot) decimals++
                                            }
                                        }
                                        ch == '.' && !seenDot -> {
                                            append(ch)
                                            seenDot = true
                                        }
                                    }
                                }
                            }.take(10)
                            usdInput = filtered
                        },
                        label = "${strings.amountCoinsLabel} (${strings.minWithdrawLabel} $minUsdFormatted)",
                        placeholder = minUsdPlain,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        trailingIcon = {
                            TextButton(
                                onClick = {
                                    usdInput = String.format(
                                        Locale.US,
                                        "%.3f",
                                        AppConstants.leavesToUsd(balance.coerceAtLeast(0.0), cfg.coinsPerUsd),
                                    )
                                },
                                enabled = balance > 0.0,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("withdraw_max_btn"),
                            ) {
                                Text(
                                    text = "MAX",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (balance > 0.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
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
                        onClick = { onSubmit(accountInput.trim(), coinsLong) },
                        enabled = canSubmit,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("withdraw_submit_btn"),
                    ) {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.submitWithdraw, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = onOpenSupport,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("withdraw_form_support_btn"),
                    ) {
                        Text(
                            text = if (isBn) {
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
            item { Spacer(Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun WithdrawMethodLogo(
    option: WithdrawOption,
    brand: WithdrawBrandStyle,
    size: androidx.compose.ui.unit.Dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(brand.color.copy(alpha = if (option.logoUrl.startsWith("http")) 0.10f else 1f)),
        contentAlignment = Alignment.Center,
    ) {
        if (option.logoUrl.startsWith("http")) {
            AsyncImage(
                model = option.logoUrl,
                contentDescription = option.label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = brand.monogram,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
    }
}
