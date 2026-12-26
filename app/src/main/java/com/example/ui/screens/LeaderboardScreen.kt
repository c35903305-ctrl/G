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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.core.LeafLevels
import com.example.core.LocalStrings
import com.example.core.ProfitCalculator
import com.example.data.model.LeaderboardEntry
import com.example.ui.components.CoinPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LeaderboardShimmerList
import com.example.ui.components.LeafLevelBadge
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
    val entries = state.leaderboard.take(100)
    val myUid = state.user?.userId.orEmpty()
    val myIndex = entries.indexOfFirst { it.userId == myUid }
    val myMonthlyCoins = if (state.user?.earnedMonth == state.currentMonthIso) {
        state.user.monthlyEarned
    } else {
        0L
    }
    val myLevel = LeafLevels.resolve(state.user?.totalEarned ?: 0L).current
    val myBdt = ProfitCalculator.round2(
        ProfitCalculator.coinsToBdt(myMonthlyCoins, state.config.coinsPerUsd, state.usdtToBdtRate)
    )
    val monthLabel = AppConstants.formatMonthLabel(state.currentMonthIso)

    // When NOT in Top 100, strictly show percentile — never a rank number
    val positionLabel = when {
        myIndex >= 0 -> "#${myIndex + 1}"
        state.leaderboardPercentile != null -> {
            val pct = state.leaderboardPercentile.coerceIn(1, 99)
            if (strings.isBengali) "শীর্ষ $pct%" else "Top $pct%"
        }
        else -> if (strings.isBengali) "শীর্ষের বাইরে" else "Outside Top 100"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${strings.leaderboardSubtitle} • $monthLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                StatusChip(text = monthLabel.substringBefore(" "), color = AmberGold)
            }
        }

        // User's Own Monthly Position Card (Rank #1..#100 OR Percentile if outside Top 100)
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
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LeafLevelBadge(level = myLevel, size = 46.dp, showLevelPill = true)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = strings.yourRank,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.82f),
                            )
                            Text(
                                text = positionLabel,
                                style = if (myIndex >= 0) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Lv ${myLevel.level} • ${myLevel.displayName(strings.isBengali)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = myLevel.rimColor,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = strings.monthlyIncome,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LeafTokenIcon(size = 18.dp)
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
            item {
                TopPodiumRow(
                    topThree = entries.take(3),
                    coinsPerUsd = state.config.coinsPerUsd,
                    usdtToBdtRate = state.usdtToBdtRate,
                    myUid = myUid,
                    myTotalEarned = state.user?.totalEarned ?: 0L,
                )
            }

            // Full Ranked List (#1 .. #100) with explicit position number + Leaf Level badge
            itemsIndexed(entries, key = { _, item -> item.userId }) { idx, entry ->
                val rank = idx + 1
                val isMe = entry.userId == myUid
                val effectiveEarned = if (isMe) {
                    maxOf(entry.totalEarned, state.user?.totalEarned ?: 0L)
                } else {
                    if (entry.totalEarned > 0L) entry.totalEarned else entry.monthlyCoins
                }
                val entryLevel = LeafLevels.resolve(effectiveEarned).current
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
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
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
                        // Explicit position number (#1 .. #100)
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(badgeColor.copy(alpha = if (dark) 0.25f else 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "#$rank",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = badgeColor,
                                maxLines = 1,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        // User Leaf Level Badge
                        LeafLevelBadge(
                            level = entryLevel,
                            size = 34.dp,
                            showLevelPill = false,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = entry.maskedName.ifBlank { AppConstants.maskName("Player") },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (isMe) {
                                    StatusChip(
                                        text = if (strings.isBengali) "আপনি" else "You",
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Text(
                                text = "Lv ${entryLevel.level} • ${entryLevel.displayName(strings.isBengali)} • ≈ ৳$bdtVal",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(6.dp))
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
    myTotalEarned: Long,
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
                myTotalEarned = myTotalEarned,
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
                myTotalEarned = myTotalEarned,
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
                myTotalEarned = myTotalEarned,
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
    myTotalEarned: Long,
    modifier: Modifier = Modifier,
) {
    val effectiveEarned = if (isMe) {
        maxOf(entry.totalEarned, myTotalEarned)
    } else {
        if (entry.totalEarned > 0L) entry.totalEarned else entry.monthlyCoins
    }
    val entryLevel = LeafLevels.resolve(effectiveEarned).current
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
            LeafLevelBadge(
                level = entryLevel,
                size = if (rank == 1) 48.dp else 40.dp,
                showLevelPill = true,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "#$rank",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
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
                LeafTokenIcon(size = 15.dp)
                Spacer(Modifier.width(4.dp))
                Text(
                    text = AppConstants.formatCoins(entry.monthlyCoins),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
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
