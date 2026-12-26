package com.example.ui.screens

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.core.LocalStrings
import com.example.core.ProfitCalculator
import com.example.data.model.LeaderboardEntry
import com.example.ui.components.CoinPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LeaderboardShimmerList
import com.example.ui.components.LeafTokenIcon
import com.example.ui.components.StatusChip
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldPressed
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.viewmodel.MainUiState

@Composable
fun LeaderboardScreen(
    state: MainUiState,
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val strings = LocalStrings.current
    val dark = isAppDarkTheme()
    val entries = state.leaderboard
    val myUid = state.user?.userId.orEmpty()
    val myIndex = entries.indexOfFirst { it.userId == myUid }
    val myMonthlyCoins = if (state.user?.earnedMonth == state.currentMonthIso) {
        state.user.monthlyEarned
    } else {
        0L
    }
    val myBdt = ProfitCalculator.round2(
        ProfitCalculator.coinsToBdt(myMonthlyCoins, state.config.coinsPerUsd, state.usdtToBdtRate)
    )
    val monthLabel = AppConstants.formatMonthLabel(state.currentMonthIso)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header with optional Back Button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("leaderboard_back_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.navHome,
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.leaderboardTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "${strings.leaderboardSubtitle} • $monthLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusChip(text = monthLabel.substringBefore(" "), color = AmberGold)
            }
        }

        // User's Own Monthly Rank Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(10.dp, RoundedCornerShape(24.dp), spotColor = EmeraldPrimary.copy(alpha = 0.28f))
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(listOf(EmeraldPressed, EmeraldPrimary, Color(0xFF1F382E)))
                    )
                    .padding(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.yourRank,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.82f),
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (myIndex >= 0) "#${myIndex + 1}" else "—",
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = AppConstants.maskName(state.user?.displayName.orEmpty()),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFF3D9A4),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = strings.monthlyIncome,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LeafTokenIcon(size = 20.dp)
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = AppConstants.formatCoins(myMonthlyCoins),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                        Text(
                            text = "≈ ৳$myBdt",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFD5F2E5),
                        )
                    }
                }
            }
        }

        if (state.isLoadingLeaderboard) {
            item {
                LeaderboardShimmerList()
            }
        } else if (entries.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.EmojiEvents,
                    message = strings.noLeaderboardYet,
                )
            }
        } else {
            // Top 3 Podium
            if (entries.isNotEmpty()) {
                item {
                    TopPodiumRow(
                        topThree = entries.take(3),
                        coinsPerUsd = state.config.coinsPerUsd,
                        usdtToBdtRate = state.usdtToBdtRate,
                        myUid = myUid,
                    )
                }
            }

            // Full Ranked List
            itemsIndexed(entries, key = { _, item -> item.userId }) { idx, entry ->
                val rank = idx + 1
                val isMe = entry.userId == myUid
                val bdtVal = ProfitCalculator.round2(
                    ProfitCalculator.coinsToBdt(entry.monthlyCoins, state.config.coinsPerUsd, state.usdtToBdtRate)
                )
                val badgeColor = when (rank) {
                    1 -> Color(0xFFD4A03E)
                    2 -> Color(0xFF94A3B8)
                    3 -> Color(0xFFB87333)
                    else -> MaterialTheme.colorScheme.primary
                }
                GlassCard(
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    elevation = if (isMe) 9.dp else 5.dp,
                    containerColor = if (isMe) {
                        if (dark) Color(0xFF1A2F25) else Color(0xFFEAF4EE)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    accentBorder = if (isMe) EmeraldPrimary else if (rank <= 3) badgeColor else null,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(badgeColor.copy(alpha = if (dark) 0.25f else 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (rank <= 3) {
                                Icon(
                                    imageVector = Icons.Filled.WorkspacePremium,
                                    contentDescription = "#$rank",
                                    tint = badgeColor,
                                    modifier = Modifier.size(22.dp),
                                )
                            } else {
                                Text(
                                    text = "$rank",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor,
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = entry.maskedName.ifBlank { AppConstants.maskName("Player") },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (isMe) {
                                    Spacer(Modifier.width(6.dp))
                                    StatusChip(
                                        text = if (strings.isBengali) "আপনি" else "You",
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Text(
                                text = "≈ ৳$bdtVal",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        CoinPill(AppConstants.formatCoins(entry.monthlyCoins))
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun TopPodiumRow(
    topThree: List<LeaderboardEntry>,
    coinsPerUsd: Long,
    usdtToBdtRate: Double,
    myUid: String,
) {
    val first = topThree.getOrNull(0)
    val second = topThree.getOrNull(1)
    val third = topThree.getOrNull(2)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        if (second != null) {
            PodiumCard(
                rank = 2,
                entry = second,
                accent = Color(0xFF94A3B8),
                heightBoost = 0,
                coinsPerUsd = coinsPerUsd,
                usdtToBdtRate = usdtToBdtRate,
                isMe = second.userId == myUid,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (first != null) {
            PodiumCard(
                rank = 1,
                entry = first,
                accent = Color(0xFFD4A03E),
                heightBoost = 18,
                coinsPerUsd = coinsPerUsd,
                usdtToBdtRate = usdtToBdtRate,
                isMe = first.userId == myUid,
                modifier = Modifier.weight(1.12f),
            )
        }
        if (third != null) {
            PodiumCard(
                rank = 3,
                entry = third,
                accent = Color(0xFFB87333),
                heightBoost = 0,
                coinsPerUsd = coinsPerUsd,
                usdtToBdtRate = usdtToBdtRate,
                isMe = third.userId == myUid,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun PodiumCard(
    rank: Int,
    entry: LeaderboardEntry,
    accent: Color,
    heightBoost: Int,
    coinsPerUsd: Long,
    usdtToBdtRate: Double,
    isMe: Boolean,
    modifier: Modifier = Modifier,
) {
    val dark = isAppDarkTheme()
    val bdt = ProfitCalculator.round2(
        ProfitCalculator.coinsToBdt(entry.monthlyCoins, coinsPerUsd, usdtToBdtRate)
    )
    GlassCard(
        modifier = modifier,
        cornerRadius = 20.dp,
        elevation = if (rank == 1) 12.dp else 7.dp,
        accentBorder = if (isMe) EmeraldPrimary else accent,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = (12 + heightBoost / 2).dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(if (rank == 1) 46.dp else 38.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (dark) 0.28f else 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.EmojiEvents,
                    contentDescription = "#$rank",
                    tint = accent,
                    modifier = Modifier.size(if (rank == 1) 26.dp else 20.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "#$rank",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = entry.maskedName.ifBlank { "Pl***r" },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LeafTokenIcon(size = 16.dp)
                Spacer(Modifier.width(4.dp))
                Text(
                    text = AppConstants.formatCoins(entry.monthlyCoins),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = "৳$bdt",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
