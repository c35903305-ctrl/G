package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.core.LocalStrings
import com.example.core.ProfitCalculator
import com.example.core.ServerTimeProvider
import com.example.ui.components.CoinPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LeafTokenIcon
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.components.WalletShimmerSkeleton
import com.example.ui.components.WithdrawStatusBadge
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.viewmodel.MainUiState
import java.util.Locale

@Composable
fun WalletScreen(
    state: MainUiState,
    onRefreshRate: () -> Unit,
    onOpenWithdrawPage: () -> Unit,
) {
    val strings = LocalStrings.current
    val isBn = strings.isBengali
    if (state.isLoadingProfile && state.user == null) {
        WalletShimmerSkeleton()
        return
    }
    val cfg = state.config
    val balance = state.user?.coins ?: 0L
    val bdtApprox = ProfitCalculator.round2(ProfitCalculator.coinsToBdt(balance, cfg.coinsPerUsd, state.usdtToBdtRate))
    val usdApprox = ProfitCalculator.round2(ProfitCalculator.coinsToUsd(balance, cfg.coinsPerUsd))
    val isFirstWithdraw = (state.user?.withdrawCount ?: 0L) == 0L
    val ruleMinLeaves = (if (isFirstWithdraw) cfg.firstWithdrawMinCoins else cfg.subsequentWithdrawMinCoins)
        .coerceAtLeast(10L)
    val maxPerDay = cfg.maxWithdrawPerDay.coerceIn(1L, 20L)
    val usedToday = state.user?.withdrawsUsedToday(ServerTimeProvider.todayUtcIso()) ?: 0L
    val dailyLimitReached = usedToday >= maxPerDay

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(title = strings.walletTitle)
        }

        // Balance + Rate + Withdraw Button ONLY (form lives on dedicated WithdrawScreen)
        item {
            GlassCard(accentBorder = ElectricEmerald, elevation = 8.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.totalBalance,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LeafTokenIcon(size = 28.dp, contentDescription = strings.coinsLabel)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${AppConstants.formatCoins(balance)} ${strings.coinsLabel}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = "${strings.approxValue}: ৳$bdtApprox  •  $$usdApprox",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onRefreshRate, modifier = Modifier.testTag("wallet_refresh_rate_btn")) {
                        Icon(Icons.Filled.Refresh, contentDescription = strings.refresh)
                    }
                }
                Spacer(Modifier.height(10.dp))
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
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip(
                        text = "${strings.withdrawLimitToday} $usedToday / $maxPerDay",
                        color = if (dailyLimitReached) MaterialTheme.colorScheme.error else ElectricEmerald,
                    )
                    StatusChip(
                        text = if (isFirstWithdraw) {
                            if (isBn) "১ম মিনিমাম: $ruleMinLeaves" else "1st Min: $ruleMinLeaves"
                        } else {
                            if (isBn) "পরবর্তী মিনিমাম: $ruleMinLeaves" else "Repeat Min: $ruleMinLeaves"
                        },
                        color = CyberCyan,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onOpenWithdrawPage,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("wallet_open_withdraw_btn"),
                ) {
                    Icon(Icons.Filled.ArrowOutward, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isBn) "উইথড্র করুন" else "Withdraw Funds",
                        fontWeight = FontWeight.Bold,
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
                GlassCard(cornerRadius = 18.dp, elevation = 4.dp, contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${wd.method} • ${wd.network}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = wd.accountDetails,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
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
                        Text(
                            text = wd.ownerNote,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}
