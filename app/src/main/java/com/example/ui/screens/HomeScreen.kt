package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.AppConstants
import com.example.core.ProfitCalculator
import com.example.data.model.AppConfig
import com.example.data.model.TaskLog
import com.example.data.model.TaskType
import com.example.data.model.UserProfile
import com.example.ui.components.CoinPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberLight
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MintSoft
import java.util.Locale

@Composable
fun HomeScreen(
    user: UserProfile?,
    config: AppConfig,
    recentLogs: List<TaskLog>,
    isBusy: Boolean,
    isOwner: Boolean,
    onCheckIn: () -> Unit,
    onNavigateToSocial: () -> Unit,
    onNavigateToGame: (TaskType) -> Unit,
    onNavigateToWallet: () -> Unit,
) {
    val today = AppConstants.todayIso()
    val checkedInToday = user?.lastCheckInDate == today
    val todayTasks = if (user?.todayDate == today) user.todayTasks else 0
    val progress = (todayTasks.toFloat() / config.dailyTaskLimit.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val bdtVal = ProfitCalculator.coinsToBdt(user?.coins ?: 0L, config)
    val usdVal = ProfitCalculator.coinsToUsd(user?.coins ?: 0L, config)
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_rewards_1798130671086)
    } else null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = config.appName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "স্বাগতম, ${user?.displayName ?: "Earner"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                CoinPill(coins = user?.coins ?: 0L)
            }
        }

        if (config.maintenance && !isOwner) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = "মেইনটেন্যান্স",
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "অ্যাপটি এখন মেইনটেন্যান্সে আছে। অনুগ্রহ করে কিছুক্ষণ পরে চেষ্টা করুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }

        // Hero Balance Banner
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onNavigateToWallet)
                    .testTag("hero_balance_card"),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = R.drawable.img_hero_rewards_1798130671086,
                        contentDescription = "রিওয়ার্ড ব্যানার",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 8.5f),
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xD9033A2A),
                                        Color(0x88047857),
                                        Color.Transparent,
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                    ) {
                        Text(
                            text = "মোট কয়েন ব্যালেন্স",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${user?.coins ?: 0L} Coins",
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = String.format(Locale.US, "≈ ৳%.2f  •  $%.2f USDT", bdtVal, usdVal),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AmberLight,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(14.dp))
                        Surface(
                            color = Color.White.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "উইথড্র করুন (বিকাশ / নগদ / USDT)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Notice Banner
        if (config.notice.isNotBlank()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Campaign,
                            contentDescription = "নোটিশ",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = config.notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Daily Check-in + Progress Row
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(AmberLight),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = "স্ট্রিক",
                                    tint = AmberGold,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "ডেইলি চেক-ইন (${user?.streakDays ?: 0} দিন)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = if (checkedInToday) "আজকের বোনাস নেওয়া হয়েছে" else "আজই +${ProfitCalculator.computeSplit(config.dailyCheckInCoins, config.ownerMarginPercent).userCoins} কয়েন নিন",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Button(
                            onClick = onCheckIn,
                            enabled = !checkedInToday && !isBusy && (!config.maintenance || isOwner),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPrimary,
                                disabledContainerColor = MintSoft,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("daily_checkin_button"),
                        ) {
                            Text(if (checkedInToday) "সম্পন্ন" else "নিন")
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "আজকের গেম টাস্ক",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "$todayTasks / ${config.dailyTaskLimit}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                }
            }
        }

        // Featured PR.SOCIAL Ad-Free Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onNavigateToSocial)
                    .testTag("home_social_card"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(EmeraldDeep),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "PR.SOCIAL",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "PR.SOCIAL টাস্ক",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldDeep,
                            )
                            Spacer(Modifier.width(8.dp))
                            StatusBadge(
                                text = "No Ads",
                                containerColor = AmberLight,
                                contentColor = AmberDeep,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        val estUserCoins = ProfitCalculator.computeSplit(config.prSocialBaseCoins, config.ownerMarginPercent).userCoins
                        Text(
                            text = "লাইক, ফলো ও সাবস্ক্রাইব করে সরাসরি ~$estUserCoins কয়েন পান",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldDeep.copy(alpha = 0.85f),
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = EmeraldDeep,
                    )
                }
            }
        }

        // Quick Games Grid
        item {
            Text(
                text = "কয়েন জমানোর গেমস",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        item {
            val capReward = ProfitCalculator.computeSplit(config.captchaCoins, config.ownerMarginPercent).userCoins
            val quizReward = ProfitCalculator.computeSplit(config.quizCoins, config.ownerMarginPercent).userCoins
            val scrReward = ProfitCalculator.computeSplit(config.scratchMaxCoins, config.ownerMarginPercent).userCoins
            val spinReward = ProfitCalculator.computeSplit(config.spinRewards.maxOrNull()?.toInt() ?: 20, config.ownerMarginPercent).userCoins

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GameShortcutCard(
                        title = "ক্যাপচা টাইপিং",
                        subtitle = "+$capReward কয়েন",
                        icon = Icons.Rounded.Pin,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToGame(TaskType.CAPTCHA) },
                    )
                    GameShortcutCard(
                        title = "ম্যাথ কুইজ",
                        subtitle = "+$quizReward কয়েন",
                        icon = Icons.Rounded.Quiz,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToGame(TaskType.QUIZ) },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GameShortcutCard(
                        title = "স্ক্র্যাচ কার্ড",
                        subtitle = "$scrReward পর্যন্ত",
                        icon = Icons.Rounded.Style,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToGame(TaskType.SCRATCH) },
                    )
                    GameShortcutCard(
                        title = "স্পিন হুইল",
                        subtitle = "$spinReward পর্যন্ত",
                        icon = Icons.Rounded.Casino,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToGame(TaskType.SPIN) },
                    )
                }
            }
        }

        // Recent Activity
        item {
            Text(
                text = "সাম্প্রতিক আয়",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        if (recentLogs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.History,
                    title = "এখনো কোনো টাস্ক সম্পন্ন হয়নি",
                    subtitle = "উপরের PR.SOCIAL টাস্ক বা গেম খেলে কয়েন জমানো শুরু করুন।",
                )
            }
        } else {
            items(recentLogs.take(5), key = { it.id }) { log ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = log.resolvedTaskType().label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = AppConstants.formatDateTime(log.createdAt?.toDate()),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        CoinPill(coins = log.userCoins.toLong(), prefix = "+")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun GameShortcutCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
