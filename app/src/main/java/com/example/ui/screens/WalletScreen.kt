package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.core.LocalStrings
import com.example.core.ProfitCalculator
import com.example.data.model.WithdrawOption
import com.example.ui.components.CoinPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.components.WithdrawStatusBadge
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.viewmodel.MainUiState
import java.util.Locale

@Composable
fun WalletScreen(
    state: MainUiState,
    getSavedAccount: (String) -> String,
    onRefreshRate: () -> Unit,
    onSubmitWithdraw: (WithdrawOption, String, Long) -> Unit,
) {
    val strings = LocalStrings.current
    val cfg = state.config
    val enabledOptions = remember(cfg.withdrawOptions) {
        cfg.withdrawOptions.filter { it.enabled }.ifEmpty { WithdrawOption.defaults() }
    }
    var selectedOptionId by remember(enabledOptions) {
        mutableStateOf(enabledOptions.first().id)
    }
    val selectedOption = enabledOptions.firstOrNull { it.id == selectedOptionId } ?: enabledOptions.first()

    var accountInput by remember(selectedOption.id) { mutableStateOf(getSavedAccount(selectedOption.id)) }
    var coinsInput by remember(selectedOption.id) { mutableStateOf(selectedOption.minCoins.toString()) }

    // Autofill saved address when user profile loads or method switches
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
    val canSubmit = !state.isBusy && isValidAcc && coinsLong >= selectedOption.minCoins && coinsLong <= balance

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(title = strings.walletTitle)
        }

        // Balance + Live 60s Exchange Rate Card
        item {
            GlassCard(accentBorder = ElectricEmerald.copy(alpha = 0.5f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(strings.totalBalance, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$balance ${strings.coinsLabel}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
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
            }
        }

        // Dynamic Admin-Configured Method & Network Selector
        item {
            Text(strings.selectMethod, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(enabledOptions, key = { it.id }) { opt ->
                    val active = opt.id == selectedOption.id
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (active) 2.dp else 1.dp,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .clickable {
                                selectedOptionId = opt.id
                                accountInput = getSavedAccount(opt.id)
                            }
                            .testTag("withdraw_opt_${opt.id}"),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Text(opt.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(opt.network, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Text("${strings.minWithdrawLabel}: ${opt.minCoins}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        // Withdraw Form with Auto-Saved Address
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${selectedOption.label} (${selectedOption.network})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (hasSaved) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.BookmarkAdded, contentDescription = null, tint = ElectricEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.savedBadge, style = MaterialTheme.typography.labelSmall, color = ElectricEmerald)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = accountInput,
                    onValueChange = { accountInput = it.take(140) },
                    label = { Text(if (isBdt) strings.accountHintPhone else strings.accountHintAddress) },
                    singleLine = true,
                    isError = accountInput.isNotBlank() && !isValidAcc,
                    modifier = Modifier.fillMaxWidth().testTag("withdraw_account_input"),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = coinsInput,
                    onValueChange = { coinsInput = it.filter(Char::isDigit).take(9) },
                    label = { Text("${strings.amountCoinsLabel} (${strings.minWithdrawLabel} ${selectedOption.minCoins})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("withdraw_coins_input"),
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(strings.youReceive, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(estReceive, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ElectricEmerald)
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { onSubmitWithdraw(selectedOption, accountInput.trim(), coinsLong) },
                    enabled = canSubmit,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("withdraw_submit_btn"),
                ) {
                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.submitWithdraw)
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
                GlassCard(cornerRadius = 16.dp, contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${wd.method} • ${wd.network}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(wd.accountDetails, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            Text(
                                text = AppConstants.formatDateTime(wd.createdAt?.toDate()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            CoinPill("${wd.coins}")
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
