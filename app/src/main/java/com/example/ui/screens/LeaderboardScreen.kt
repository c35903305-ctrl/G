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
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.data.model.ReferralContestEntry
import com.example.ui.components.CoinPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LeaderboardShimmerList
import com.example.ui.components.LeafLevelBadge
import com.example.ui.components.LeafTokenIcon
import com.example.ui.components.StatusChip
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.viewmodel.MainUiState

@Composable
fun LeaderboardScreen(
    state: MainUiState,
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val strings = LocalStrings.current
    val isBn = strings.isBengali
    val dark = isAppDarkTheme()
    var selectedSection by remember { mutableIntStateOf(0) } // 0 = Top 100 Earners, 1 = Top 100 Referrers

    val earners = state.leaderboard.take(100)
    val referrers = state.referralContest.take(100)
    val myUid = state.user?.userId.orEmpty()
    val myMonthlyCoins = if (state.user?.earnedMonth == state.currentMonthIso) state.user.monthlyEarned else 0.0
    val myActiveRefs = maxOf(state.verifiedActiveReferrals, state.user?.activeReferralCount ?: 0L)
    val myRefIncome = state.user?.referralIncome ?: 0.0
    val myLevel = LeafLevels.resolve(state.user?.totalEarned ?: 0.0).current
    val myBdt = ProfitCalculator.round2(
        ProfitCalculator.coinsToBdt(myMonthlyCoins, state.config.coinsPerUsd, state.usdtToBdtRate)
    )
    val monthLabel = AppConstants.formatMonthLabel(state.currentMonthIso)

    val myEarnerIdx = earners.indexOfFirst { it.userId == myUid }
    val myRefIdx = referrers.indexOfFirst { it.userId == myUid }

    val earnerPosLabel = when {
        myEarnerIdx >= 0 -> "#${myEarnerIdx + 1}"
        state.leaderboardPercentile != null -> {
            val pct = state.leaderboardPercentile.coerceIn(1, 99)
            if (isBn) "শীর্ষ $pct%" else "Top $pct%"
        }
        else -> if (isBn) "শীর্ষ ১০০-এর বাইরে" else "Outside Top 100"
    }
    val refPosLabel = when {
        myRefIdx >= 0 -> "#${myRefIdx + 1}"
        else -> if (isBn) "শীর্ষ ১০০-এর বাইরে" else "Outside Top 100"
    }

    val tabs = if (isBn) {
        listOf("শীর্ষ ১০০ আর্নার", "শীর্ষ ১০০ রেফারার")
    } else {
        listOf("Top 100 Earners", "Top 100 Referrers")
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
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

        // Two-Section Switcher: Top 100 Earners | Top 100 Referrers
        PrimaryTabRow(
            selectedTabIndex = selectedSection,
            containerColor = Color.Transparent,
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedSection == idx,
                    onClick = { selectedSection = idx },
                    text = {
                        Text(
                            text = label,
                            fontWeight = if (selectedSection == idx) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    modifier = Modifier.testTag("leaderboard_tab_$idx"),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // My Position Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(10.dp, RoundedCornerShape(24.dp), spotColor = EmeraldPrimary.copy(alpha = 0.28f))
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.linearGradient(listOf(DeepEmerald, EmeraldPrimary, EmeraldAccent)))
                        .padding(18.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            LeafLevelBadge(level = myLevel, size = 46.dp, showLevelPill = true)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = strings.yourRank,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.85f),
                                )
                                Text(
                                    text = if (selectedSection == 0) earnerPosLabel else refPosLabel,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Lv ${myLevel.level} • ${myLevel.displayName(isBn)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF8CE0B2),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            if (selectedSection == 0) {
                                Text(strings.monthlyIncome, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    LeafTokenIcon(size = 18.dp)
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = AppConstants.formatCoins(myMonthlyCoins, state.config.coinsPerUsd),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                    )
                                }
                                Text("≈ ৳$myBdt", style = MaterialTheme.typography.labelMedium, color = Color(0xFFDDF8E9))
                            } else {
                                Text(if (isBn) "অ্যাক্টিভ রেফার" else "Active Refs", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                                Text(
                                    text = AppConstants.formatCount(myActiveRefs),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                                Text(
                                    text = AppConstants.formatCoins(myRefIncome, state.config.coinsPerUsd),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFDDF8E9),
                                )
                            }
                        }
                    }
                }
            }

            if (selectedSection == 0) {
                if (state.isLoadingLeaderboard) {
                    item { LeaderboardShimmerList() }
                } else if (earners.isEmpty()) {
                    item { EmptyStateCard(icon = Icons.Filled.EmojiEvents, message = strings.noLeaderboardYet) }
                } else {
                    item {
                        TopPodiumRow(
                            topThree = earners.take(3),
                            coinsPerUsd = state.config.coinsPerUsd,
                            usdtToBdtRate = state.usdtToBdtRate,
                            myUid = myUid,
                            myTotalEarned = state.user?.totalEarned ?: 0.0,
                        )
                    }
                    itemsIndexed(earners, key = { _, item -> "e_${item.userId}" }) { idx, entry ->
                        EarnerLeaderboardRow(
                            rank = idx + 1,
                            entry = entry,
                            isMe = entry.userId == myUid,
                            myTotalEarned = state.user?.totalEarned ?: 0.0,
                            coinsPerUsd = state.config.coinsPerUsd,
                            usdtToBdtRate = state.usdtToBdtRate,
                            isBn = isBn,
                            dark = dark,
                        )
                    }
                }
            } else {
                if (referrers.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.GroupAdd,
                            message = if (isBn) "এখনও কোনো রেফারার র‍্যাঙ্কিং নেই।" else "No referrer rankings yet.",
                        )
                    }
                } else {
                    itemsIndexed(referrers, key = { _, item -> "r_${item.userId}" }) { idx, entry ->
                        ReferrerLeaderboardRow(
                            rank = idx + 1,
                            entry = entry,
                            isMe = entry.userId == myUid,
                            myTotalEarned = state.user?.totalEarned ?: 0.0,
                            isBn = isBn,
                            dark = dark,
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun EarnerLeaderboardRow(
    rank: Int,
    entry: LeaderboardEntry,
    isMe: Boolean,
    myTotalEarned: Double,
    coinsPerUsd: Long,
    usdtToBdtRate: Double,
    isBn: Boolean,
    dark: Boolean,
) {
    val effectiveEarned = if (isMe) maxOf(entry.totalEarned, myTotalEarned) else if (entry.totalEarned > 0.0) entry.totalEarned else entry.monthlyCoins
    val entryLevel = LeafLevels.resolve(effectiveEarned).current
    val bdtVal = ProfitCalculator.round2(ProfitCalculator.coinsToBdt(entry.monthlyCoins, coinsPerUsd, usdtToBdtRate))
    val badgeColor = when (rank) {
        1 -> Color(0xFFD4A03E)
        2 -> Color(0xFF94A3B8)
        3 -> Color(0xFFB87333)
        else -> MaterialTheme.colorScheme.primary
    }
    GlassCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
        elevation = if (isMe) 8.dp else 4.dp,
        containerColor = if (isMe) {
            if (dark) Color(0xFF22392B) else Color(0xFFDDF8E9)
        } else null,
        accentBorder = if (isMe) EmeraldPrimary else if (rank <= 3) badgeColor else null,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = if (dark) 0.25f else 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Text("#$rank", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = badgeColor, maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            LeafLevelBadge(level = entryLevel, size = 34.dp, showLevelPill = false)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = entry.maskedName.ifBlank { AppConstants.maskName("Player") },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isMe) StatusChip(text = if (isBn) "আপনি" else "You", color = MaterialTheme.colorScheme.primary)
                }
                Text(
                    text = "Lv ${entryLevel.level} • ${entryLevel.displayName(isBn)} • ≈ ৳$bdtVal",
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

@Composable
private fun ReferrerLeaderboardRow(
    rank: Int,
    entry: ReferralContestEntry,
    isMe: Boolean,
    myTotalEarned: Double,
    isBn: Boolean,
    dark: Boolean,
) {
    val effectiveEarned = if (isMe) maxOf(entry.totalEarned, myTotalEarned) else entry.totalEarned
    val entryLevel = LeafLevels.resolve(effectiveEarned).current
    val badgeColor = when (rank) {
        1 -> Color(0xFFD4A03E)
        2 -> Color(0xFF94A3B8)
        3 -> Color(0xFFB87333)
        else -> CyberCyan
    }
    GlassCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
        elevation = if (isMe) 8.dp else 4.dp,
        containerColor = if (isMe) {
            if (dark) Color(0xFF22392B) else Color(0xFFDDF8E9)
        } else null,
        accentBorder = if (isMe) EmeraldPrimary else if (rank <= 3) badgeColor else null,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = if (dark) 0.25f else 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Text("#$rank", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = badgeColor, maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            LeafLevelBadge(level = entryLevel, size = 34.dp, showLevelPill = false)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = entry.maskedName.ifBlank { AppConstants.maskName("Player") },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isMe) StatusChip(text = if (isBn) "আপনি" else "You", color = MaterialTheme.colorScheme.primary)
                }
                Text(
                    text = if (isBn) "আয়: ${AppConstants.formatCoins(entry.referralIncome)}" else "Income: ${AppConstants.formatCoins(entry.referralIncome)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(6.dp))
            StatusChip(
                text = if (isBn) "${entry.activeReferrals} রেফার" else "${entry.activeReferrals} refs",
                color = badgeColor,
            )
        }
    }
}

@Composable
private fun TopPodiumRow(
    topThree: List<LeaderboardEntry>,
    coinsPerUsd: Long,
    usdtToBdtRate: Double,
    myUid: String,
    myTotalEarned: Double,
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
            PodiumCard(2, second, Color(0xFF94A3B8), 0, coinsPerUsd, usdtToBdtRate, second.userId == myUid, myTotalEarned, Modifier.weight(1f))
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (first != null) {
            PodiumCard(1, first, Color(0xFFD4A03E), 18, coinsPerUsd, usdtToBdtRate, first.userId == myUid, myTotalEarned, Modifier.weight(1.12f))
        }
        if (third != null) {
            PodiumCard(3, third, Color(0xFFB87333), 0, coinsPerUsd, usdtToBdtRate, third.userId == myUid, myTotalEarned, Modifier.weight(1f))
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
    myTotalEarned: Double,
    modifier: Modifier = Modifier,
) {
    val effectiveEarned = if (isMe) maxOf(entry.totalEarned, myTotalEarned) else if (entry.totalEarned > 0.0) entry.totalEarned else entry.monthlyCoins
    val entryLevel = LeafLevels.resolve(effectiveEarned).current
    val bdt = ProfitCalculator.round2(ProfitCalculator.coinsToBdt(entry.monthlyCoins, coinsPerUsd, usdtToBdtRate))
    GlassCard(
        modifier = modifier,
        cornerRadius = 20.dp,
        elevation = if (rank == 1) 10.dp else 6.dp,
        accentBorder = if (isMe) EmeraldPrimary else accent,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = (12 + heightBoost / 2).dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            LeafLevelBadge(level = entryLevel, size = if (rank == 1) 48.dp else 40.dp, showLevelPill = true)
            Spacer(Modifier.height(6.dp))
            Text("#$rank", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = accent)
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
            Text("৳$bdt", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
