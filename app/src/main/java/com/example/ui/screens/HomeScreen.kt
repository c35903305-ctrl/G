package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.AppConstants
import com.example.core.AppStrings
import com.example.core.LocalStrings
import com.example.core.ProfitCalculator
import com.example.core.ServerTimeProvider
import com.example.data.model.RecentPayout
import com.example.data.model.TaskLog
import com.example.data.model.TaskType
import com.example.ui.components.CoinPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import com.example.ui.viewmodel.MainUiState
import java.util.Locale

@Composable
fun HomeScreen(
    state: MainUiState,
    onToggleTheme: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onClaimCheckIn: () -> Unit,
    onNavigateToGames: (Int) -> Unit,
) {
    val strings = LocalStrings.current
    val user = state.user
    val cfg = state.config
    val isDark = isAppDarkTheme()
    val coins = user?.coins ?: 0L
    val bdtApprox = ProfitCalculator.round2(ProfitCalculator.coinsToBdt(coins, cfg.coinsPerUsd, state.usdtToBdtRate))
    val usdApprox = ProfitCalculator.round2(ProfitCalculator.coinsToUsd(coins, cfg.coinsPerUsd))
    val todayUtc = ServerTimeProvider.todayUtcIso()

    val lastCheckInMs = user?.lastCheckInAt?.toDate()?.time
    val checkedInToday = lastCheckInMs != null && ServerTimeProvider.sameUtcDay(lastCheckInMs, ServerTimeProvider.nowUtcMs())
    val checkInUserCoins = ProfitCalculator.calculate(cfg.dailyCheckInCoins, cfg.ownerMarginPercent).userCoins

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Top Header with Leaderboard Trophy, Theme Toggle & Bell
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

        // Elevated Hero Balance Card with prominent "Earn More" CTA button
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(14.dp, RoundedCornerShape(26.dp), spotColor = Color(0xFF10543C).copy(alpha = 0.4f))
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF10543C), Color(0xFF176B4D), Color(0xFF1D2822)),
                        )
                    ),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_rewards_1798130671086),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.16f,
                    modifier = Modifier.matchParentSize(),
                )
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = strings.totalBalance,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.18f),
                        ) {
                            Text(
                                text = "1 USDT = ৳${String.format(Locale.US, "%.2f", state.usdtToBdtRate)}",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = AppConstants.formatCoins(coins),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Text(
                            text = "${strings.approxValue}: ৳$bdtApprox  •  $$usdApprox",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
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
                }
            }
        }

        // Clean Daily Check-In Card
        item {
            GlassCard(
                accentBorder = if (checkedInToday) ElectricEmerald else AmberGold,
                elevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background((if (checkedInToday) ElectricEmerald else AmberGold).copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (checkedInToday) Icons.Filled.CheckCircle else Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = if (checkedInToday) ElectricEmerald else AmberGold,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = strings.dailyCheckIn,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (checkedInToday) {
                                    "${strings.checkInNextIn} ${AppConstants.formatCountdown(state.nextCheckInRemainingSec)}"
                                } else {
                                    strings.checkInReady
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    CoinPill("+$checkInUserCoins")
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onClaimCheckIn,
                    enabled = !checkedInToday && !state.isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("daily_checkin_btn"),
                ) {
                    Icon(
                        imageVector = if (checkedInToday) Icons.Filled.Schedule else Icons.Filled.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (checkedInToday) strings.checkInDone else strings.checkInClaimBtn)
                }
            }
        }

        // Monthly Leaderboard Promo Card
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
                            )
                            Text(
                                text = strings.leaderboardSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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

        // Daily Paid Notice (privacy-safe masked names, amount & method/network)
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
            items(state.recentPayouts.take(6), key = { "payout_${it.id}" }) { payout ->
                DailyPaidNoticeRow(payout = payout, paidBadge = strings.paidBadge)
            }
        }

        // Recent Earnings (clean top 5 rows)
        item {
            SectionHeader(title = strings.recentEarnings)
        }
        if (state.taskLogs.isEmpty()) {
            item {
                EmptyStateCard(Icons.Filled.TrendingUp, strings.noEarningsYet)
            }
        } else {
            items(state.taskLogs.take(5), key = { it.id }) { log ->
                RecentEarningRow(log = log, strings = strings)
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun RecentEarningRow(log: TaskLog, strings: AppStrings) {
    val dark = isAppDarkTheme()
    val (title, icon, tint) = when (log.taskType) {
        TaskType.CAPTCHA.name -> Triple(strings.gameCaptcha, Icons.Filled.Keyboard, ElectricEmerald)
        TaskType.QUIZ.name -> Triple(strings.gameQuiz, Icons.Filled.Calculate, CyberCyan)
        TaskType.SCRATCH.name -> Triple(strings.gameScratch, Icons.Filled.CardGiftcard, AmberGold)
        TaskType.CHECK_IN.name -> Triple(strings.taskCheckIn, Icons.Filled.CheckCircle, Color(0xFF28966E))
        else -> Triple(strings.taskSpinLegacy, Icons.Filled.TrendingUp, MaterialTheme.colorScheme.primary)
    }

    GlassCard(
        cornerRadius = 18.dp,
        elevation = 5.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(tint.copy(alpha = if (dark) 0.22f else 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = AppConstants.formatDateTime(log.createdAt?.toDate()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = if (dark) Color(0xFF15382B) else Color(0xFFE3F0E7),
            ) {
                Text(
                    text = "+${AppConstants.formatCoins(log.userCoins)}",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (dark) Color(0xFF7FE0B6) else Color(0xFF10543C),
                )
            }
        }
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
            .background(Color.White.copy(alpha = 0.14f))
            .padding(vertical = 8.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f), maxLines = 1)
    }
}

@Composable
private fun DailyPaidNoticeRow(payout: RecentPayout, paidBadge: String) {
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
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        modifier = Modifier.testTag("home_paid_notice_row"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ElectricEmerald.copy(alpha = if (dark) 0.24f else 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = paidBadge,
                        tint = if (dark) Color(0xFF7FE0B6) else ElectricEmerald,
                        modifier = Modifier.size(20.dp),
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
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${payout.method} • ${payout.network} • ${AppConstants.formatDateTime(payout.paidAt?.toDate())}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = amountText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (dark) Color(0xFF7FE0B6) else ElectricEmerald,
                    maxLines = 1,
                )
                Text(
                    text = "${AppConstants.formatCoins(payout.coins)} c",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
