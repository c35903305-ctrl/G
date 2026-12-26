package com.example.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppConstants
import com.example.core.LeafLevels
import com.example.core.LocalStrings
import com.example.core.ProfitCalculator
import com.example.data.model.RecentPayout
import com.example.ui.components.EmbeddedEarningsChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.HomeShimmerSkeleton
import com.example.ui.components.LeafLevelBadge
import com.example.ui.components.LeafTokenIcon
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import com.example.ui.viewmodel.MainUiState
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun HomeScreen(
    state: MainUiState,
    onToggleTheme: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenNews: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenProfile: () -> Unit,
    onNavigateToEarn: () -> Unit,
    onNavigateToWithdraw: () -> Unit,
) {
    val strings = LocalStrings.current
    if (state.isLoadingProfile && state.user == null) {
        HomeShimmerSkeleton()
        return
    }
    val user = state.user
    val cfg = state.config
    val isDark = isAppDarkTheme()
    val coins = user?.coins ?: 0L
    val levelProgress = LeafLevels.resolve(user?.totalEarned ?: 0L)
    val bdtApprox = ProfitCalculator.round2(ProfitCalculator.coinsToBdt(coins, cfg.coinsPerUsd, state.usdtToBdtRate))
    val usdApprox = ProfitCalculator.round2(ProfitCalculator.coinsToUsd(coins, cfg.coinsPerUsd))

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Top Header with News, Theme Toggle & Notifications Bell
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = user?.displayName?.ifBlank { "Player" } ?: strings.loading,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenNews,
                        modifier = Modifier.testTag("home_news_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Article,
                            contentDescription = strings.navNews,
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("home_theme_toggle"),
                    ) {
                        Icon(
                            imageVector = if (isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = strings.appearance,
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Box {
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("home_notifications_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = strings.notificationsTitle,
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        if (state.unreadNotifCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-6).dp, y = 6.dp)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(RoseError),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = state.unreadNotifCount.coerceAtMost(9).toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Clock Tamper Warning Banner
        if (state.clockTampered) {
            item {
                GlassCard(
                    accentBorder = RoseError.copy(alpha = 0.65f),
                    contentPadding = PaddingValues(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = RoseError, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = strings.clockTamperWarning,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Unified Hero Dashboard Card: Balance + Clean Level Layout + Embedded Chart + Earn/Withdraw Buttons
        item(key = "home_dashboard_hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(14.dp, RoundedCornerShape(26.dp), spotColor = Color(0xFF10543C).copy(alpha = 0.4f))
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF10543C), Color(0xFF176B4D), Color(0xFF142A21)),
                        )
                    ),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_rewards_1798130671086),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.14f,
                    modifier = Modifier.matchParentSize(),
                )
                Column(modifier = Modifier.padding(18.dp)) {
                    // Balance Header + Live Rate pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = strings.totalBalance,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = "1 USDT = ৳${String.format(Locale.US, "%.2f", state.usdtToBdtRate)}",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    // Big Leaf Balance
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LeafTokenIcon(size = 34.dp, contentDescription = strings.coinsLabel)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = AppConstants.formatCoins(coins),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = strings.coinsLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFD5F2E5),
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = "${strings.approxValue}: ৳$bdtApprox  •  $$usdApprox",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Spacer(Modifier.height(14.dp))

                    // Clean, non-overlapping Leaf Level badge + name + progress row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable(onClick = onOpenProfile)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("home_level_badge"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        LeafLevelBadge(
                            level = levelProgress.current,
                            size = 44.dp,
                            showLevelPill = true,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = levelProgress.current.displayName(strings.isBengali),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Lv ${levelProgress.current.level}/10",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = levelProgress.current.rimColor,
                                    maxLines = 1,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { levelProgress.progress.coerceIn(0f, 1f) },
                                color = levelProgress.current.rimColor,
                                trackColor = Color.White.copy(alpha = 0.20f),
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                            )
                            Text(
                                text = if (levelProgress.next != null) {
                                    if (strings.isBengali) {
                                        "পরবর্তী লেভেল (${levelProgress.next.displayName(true)}): ${AppConstants.formatCoins(levelProgress.leavesToNext)} পাতা বাকি"
                                    } else {
                                        "Next: ${levelProgress.next.displayName(false)} • ${AppConstants.formatCoins(levelProgress.leavesToNext)} leaves left"
                                    }
                                } else {
                                    if (strings.isBengali) "সর্বোচ্চ লেভেল আনলক হয়েছে!" else "Max Crown Leaf unlocked!"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // App-themed Embedded Toggleable Earnings Chart INSIDE Dashboard
                    EmbeddedEarningsChart(
                        taskLogs = state.taskLogs,
                        coinsPerUsd = cfg.coinsPerUsd,
                        isBengali = strings.isBengali,
                    )

                    Spacer(Modifier.height(12.dp))

                    // Mini Stats Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HeroMiniStat(
                            icon = Icons.Filled.TrendingUp,
                            label = strings.totalEarned,
                            value = AppConstants.formatCoins(user?.totalEarned ?: 0L),
                            modifier = Modifier.weight(1f),
                        )
                        HeroMiniStat(
                            icon = Icons.Filled.LocalFireDepartment,
                            label = strings.streakLabel,
                            value = "${user?.streakDays ?: 0L}d",
                            modifier = Modifier.weight(1f),
                        )
                        HeroMiniStat(
                            icon = Icons.Filled.Group,
                            label = strings.referralsLabel,
                            value = "${user?.referralCount ?: 0L}",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    // Primary Action Buttons inside Dashboard: Earn & Withdraw
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onNavigateToEarn,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF7FE0B6),
                                contentColor = Color(0xFF0A3928),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("home_earn_btn"),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = strings.navEarn,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = onNavigateToWithdraw,
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.2.dp, Color.White.copy(alpha = 0.45f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White.copy(alpha = 0.10f),
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("home_withdraw_btn"),
                        ) {
                            Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (strings.isBengali) "উইথড্র" else "Withdraw",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Leafboard Promo Card
        item {
            GlassCard(
                elevation = 7.dp,
                accentBorder = AmberGold,
                contentPadding = PaddingValues(14.dp),
                onClick = onOpenLeaderboard,
                modifier = Modifier.testTag("home_leaderboard_card"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(AmberGold.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = strings.leaderboardTitle,
                                tint = AmberGold,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = strings.leaderboardTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = strings.leaderboardSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Announcement Banner
        if (cfg.notice.isNotBlank()) {
            item {
                GlassCard(
                    accentBorder = CyberCyan,
                    elevation = 5.dp,
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(strings.noticeTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = CyberCyan)
                            Spacer(Modifier.height(2.dp))
                            Text(cfg.notice, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Daily Paid Notice Carousel
        item {
            SectionHeader(
                title = strings.dailyPaidNoticeTitle,
                subtitle = strings.dailyPaidNoticeSubtitle,
            )
        }
        if (state.recentPayouts.isEmpty()) {
            item {
                EmptyStateCard(Icons.Filled.AccountBalanceWallet, strings.noPaidToday)
            }
        } else {
            item(key = "daily_paid_notice_carousel") {
                DailyPaidNoticeCarousel(
                    payouts = state.recentPayouts.take(10),
                    paidBadge = strings.paidBadge,
                )
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun HeroMiniStat(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .padding(vertical = 8.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DailyPaidNoticeCarousel(payouts: List<RecentPayout>, paidBadge: String) {
    val dark = isAppDarkTheme()
    val pagerState = rememberPagerState(pageCount = { payouts.size })

    LaunchedEffect(payouts.size) {
        if (payouts.size <= 1) return@LaunchedEffect
        while (true) {
            delay(3500L)
            if (!pagerState.isScrollInProgress) {
                val next = (pagerState.currentPage + 1) % payouts.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_paid_notice_carousel"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 10.dp,
            contentPadding = PaddingValues(end = if (payouts.size > 1) 20.dp else 0.dp),
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            DailyPaidNoticeRow(
                payout = payouts[page],
                paidBadge = paidBadge,
                indexLabel = if (payouts.size > 1) "${page + 1}/${payouts.size}" else null,
            )
        }
        if (payouts.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                payouts.forEachIndexed { idx, _ ->
                    val selected = pagerState.currentPage == idx
                    val dotWidth by animateDpAsState(
                        targetValue = if (selected) 20.dp else 6.dp,
                        label = "paid_notice_dot",
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(6.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(
                                if (selected) {
                                    if (dark) Color(0xFF7FE0B6) else ElectricEmerald
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                                }
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyPaidNoticeRow(
    payout: RecentPayout,
    paidBadge: String,
    indexLabel: String? = null,
) {
    val dark = isAppDarkTheme()
    val amountText = if (payout.currency.equals("BDT", ignoreCase = true)) {
        "৳${String.format(Locale.US, "%.2f", payout.fiatAmount)}"
    } else {
        "${String.format(Locale.US, "%.2f", payout.fiatAmount)} ${payout.currency}"
    }
    GlassCard(
        cornerRadius = 18.dp,
        elevation = 5.dp,
        accentBorder = ElectricEmerald,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_paid_notice_row"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ElectricEmerald.copy(alpha = if (dark) 0.24f else 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = paidBadge,
                        tint = if (dark) Color(0xFF7FE0B6) else ElectricEmerald,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = payout.maskedName.ifBlank { "Pl***r" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        StatusChip(text = paidBadge, color = if (dark) Color(0xFF7FE0B6) else ElectricEmerald)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${payout.method} • ${payout.network}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(AppConstants.formatDateTime(payout.paidAt?.toDate()))
                            if (indexLabel != null) append("  •  $indexLabel")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = amountText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (dark) Color(0xFF7FE0B6) else ElectricEmerald,
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LeafTokenIcon(size = 14.dp)
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = AppConstants.formatCoins(payout.coins),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
