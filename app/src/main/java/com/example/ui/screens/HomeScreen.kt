package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.AppConstants
import com.example.core.LeafLevels
import com.example.core.LocalStrings
import com.example.core.ProfitCalculator
import com.example.data.remote.BackendApiClient
import com.example.ui.components.EmbeddedEarningsChart
import com.example.ui.components.GlassCard
import com.example.ui.components.HomeShimmerSkeleton
import com.example.ui.components.LeafLevelBadge
import com.example.ui.components.LeafTokenIcon
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import com.example.ui.viewmodel.MainUiState
import org.json.JSONObject
import java.util.Locale

private data class HomeOfferItem(
    val id: String,
    val title: String,
    val description: String,
    val imageUrl: String,
    val clickUrl: String,
    val rewardLeaves: Double,
    val category: String,
)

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
    onOpenOfferwall: () -> Unit = {},
    onOpenMarketplace: () -> Unit = {},
    onOpenRoadmap: () -> Unit = {},
) {
    val strings = LocalStrings.current
    val isBn = strings.isBengali
    val context = LocalContext.current
    if (state.isLoadingProfile && state.user == null) {
        HomeShimmerSkeleton()
        return
    }
    val user = state.user
    val cfg = state.config
    val isDark = isAppDarkTheme()
    val bgColor = MaterialTheme.colorScheme.background
    val coins = user?.coins ?: 0.0
    val levelProgress = LeafLevels.resolve(user?.totalEarned ?: 0.0)
    val bdtApprox = ProfitCalculator.round2(ProfitCalculator.coinsToBdt(coins, cfg.coinsPerUsd, state.usdtToBdtRate))

    var offersLoading by remember { mutableStateOf(true) }
    var topOffers by remember { mutableStateOf<List<HomeOfferItem>>(emptyList()) }
    var tasksLoading by remember { mutableStateOf(true) }
    var topTasks by remember { mutableStateOf<List<MarketplaceCampaign>>(emptyList()) }
    var coinsPerUsd by remember { mutableStateOf(cfg.coinsPerUsd.coerceAtLeast(100L)) }

    LaunchedEffect(cfg.offerwallEnabled) {
        if (!cfg.offerwallEnabled || !BackendApiClient.isConfigured()) {
            offersLoading = false
            return@LaunchedEffect
        }
        offersLoading = true
        BackendApiClient.post("/api/offerwall/offers", JSONObject())
            .onSuccess { json ->
                val arr = json.optJSONArray("offers")
                val parsed = mutableListOf<HomeOfferItem>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        parsed += HomeOfferItem(
                            id = o.optString("id", i.toString()),
                            title = o.optString("title", "Offer"),
                            description = o.optString("description"),
                            imageUrl = o.optString("imageUrl"),
                            clickUrl = o.optString("clickUrl"),
                            rewardLeaves = o.optDouble("rewardLeaves", 0.0),
                            category = o.optString("category", "Offer"),
                        )
                    }
                }
                topOffers = parsed.take(5)
            }
        offersLoading = false
    }

    LaunchedEffect(Unit) {
        if (!BackendApiClient.isConfigured()) {
            tasksLoading = false
            return@LaunchedEffect
        }
        tasksLoading = true
        fetchMarketplaceOverview()
            .onSuccess { ov ->
                coinsPerUsd = ov.gateways.coinsPerUsd.coerceAtLeast(100L)
                topTasks = ov.activeCampaigns
                    .filter { it.status.equals("ACTIVE", true) && (it.totalSlots - it.usedSlots) > 0 }
                    .sortedByDescending { if (it.workerNetUsd > 0.0) it.workerNetUsd else it.rewardUsd }
                    .take(5)
            }
        tasksLoading = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (isDark) {
                        listOf(Color(0xFF0C1912), Color(0xFF103D2B), Color(0xFF176B45))
                    } else {
                        listOf(Color(0xFF103D2B), Color(0xFF176B45), Color(0xFF32A875))
                    },
                )
            ),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_hero_rewards_1798130671086),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.Center,
            alpha = if (isDark) 0.24f else 0.30f,
            modifier = Modifier.fillMaxSize(),
        )
        // Subtle uniform scrim across the entire screen for crisp foreground contrast (no bottom blend/cutoff)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (isDark) {
                            listOf(Color(0x660C1912), Color(0x440C1912), Color(0x660C1912))
                        } else {
                            listOf(Color(0x4D103D2B), Color(0x28103D2B), Color(0x40103D2B))
                        },
                    )
                ),
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // FULLSCREEN EDGE-TO-EDGE HERO HEADER (no bottom blend, matches entire page)
            item(key = "home_dashboard_hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 8.dp, bottom = 6.dp),
                ) {
                    // Top App Header embedded cleanly on top of the fullscreen hero
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.appName,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = user?.displayName?.ifBlank { "Player" } ?: strings.loading,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.84f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                IconButton(
                                    onClick = onOpenNews,
                                    modifier = Modifier.testTag("home_news_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Article,
                                        contentDescription = strings.navNews,
                                        tint = Color.White,
                                    )
                                }
                                if (state.unreadNewsCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = (-10).dp, y = 10.dp)
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(RoseError)
                                            .testTag("home_news_unread_dot"),
                                    )
                                }
                            }
                            IconButton(
                                onClick = onToggleTheme,
                                modifier = Modifier.testTag("home_theme_toggle"),
                            ) {
                                Icon(
                                    imageVector = if (isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                    contentDescription = strings.appearance,
                                    tint = Color.White,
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
                                        tint = Color.White,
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

                    Spacer(Modifier.height(10.dp))

                    Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                        // Balance Header + Live Rate pill
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = strings.totalBalance,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.88f),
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

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LeafTokenIcon(size = 36.dp, contentDescription = strings.coinsLabel)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = AppConstants.formatCoins(coins, cfg.coinsPerUsd),
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                        Text(
                            text = "${strings.approxValue}: ৳$bdtApprox",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        Spacer(Modifier.height(14.dp))

                        // Leaf Level strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.14f))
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
                                        text = levelProgress.current.displayName(isBn),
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
                                    trackColor = Color.White.copy(alpha = 0.22f),
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape),
                                )
                                Text(
                                    text = if (levelProgress.next != null) {
                                        if (isBn) {
                                            "পরবর্তী লেভেল (${levelProgress.next.displayName(true)}): ${AppConstants.formatCoins(levelProgress.leavesToNext, cfg.coinsPerUsd)} বাকি"
                                        } else {
                                            "Next: ${levelProgress.next.displayName(false)} • ${AppConstants.formatCoins(levelProgress.leavesToNext, cfg.coinsPerUsd)} left"
                                        }
                                    } else {
                                        if (isBn) "সর্বোচ্চ লেভেল আনলক হয়েছে!" else "Max Crown Leaf unlocked!"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.82f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                        EmbeddedEarningsChart(
                            taskLogs = state.taskLogs,
                            referralRewards = state.referralRewards,
                            coinsPerUsd = cfg.coinsPerUsd,
                            isBengali = isBn,
                            fullBleed = false,
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            HeroMiniStat(
                                icon = Icons.Filled.TrendingUp,
                                label = strings.totalEarned,
                                value = AppConstants.formatCoins(user?.totalEarned ?: 0.0, cfg.coinsPerUsd),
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
                                value = AppConstants.formatCount(user?.referralCount ?: 0L),
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = onNavigateToEarn,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF8CE0B2),
                                    contentColor = Color(0xFF103D2B),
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
                                border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.55f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.16f),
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
                                    text = if (isBn) "উইথড্র" else "Withdraw",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

        // Clock Tamper Warning Banner
        if (state.clockTampered) {
            item {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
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
        }

        // ROW 1: FEATURED OFFERWALL OFFERS (neutral label, NO "High Paying" text)
        if (cfg.offerwallEnabled) {
            item(key = "home_offerwall_row") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "ফিচার্ড অফার" else "Featured Offers",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Text(
                                text = if (isBn) "অফারওয়াল থেকে নির্বাচিত অফার" else "Offers from Offerwall",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD5F2E5),
                            )
                        }
                        TextButton(
                            onClick = onOpenOfferwall,
                            colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF8CE0B2)),
                            modifier = Modifier.height(48.dp).testTag("home_offerwall_see_all_btn"),
                        ) {
                            Text(if (isBn) "সব দেখুন" else "See all", fontWeight = FontWeight.Bold)
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }

                    when {
                        offersLoading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF8CE0B2))
                                    Text(
                                        text = if (isBn) "অফার লোড হচ্ছে..." else "Loading offers...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFD5F2E5),
                                    )
                                }
                            }
                        }
                        topOffers.isEmpty() -> {
                            GlassCard(
                                accentBorder = CyberCyan.copy(alpha = 0.4f),
                                elevation = 4.dp,
                                onClick = onOpenOfferwall,
                                modifier = Modifier
                                    .padding(horizontal = 16.dp)
                                    .testTag("home_offerwall_open_card"),
                                contentPadding = PaddingValues(14.dp),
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
                                                .background(CyberCyan.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Filled.Public, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(22.dp))
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = if (isBn) "অফারওয়াল ব্রাউজ করুন" else "Browse Live Offerwall",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = if (isBn) "অফার ও সার্ভে সম্পন্ন করে পাতা আয় করুন" else "Complete offers & surveys to earn Leaves",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = CyberCyan)
                                }
                            }
                        }
                        else -> {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(topOffers, key = { it.id }) { offer ->
                                    FeaturedHorizontalCard(
                                        title = offer.title,
                                        subtitle = offer.category.ifBlank { "Offer" },
                                        imageUrl = offer.imageUrl,
                                        rewardLeaves = offer.rewardLeaves,
                                        coinsPerUsd = cfg.coinsPerUsd,
                                        accent = CyberCyan,
                                        fallbackIcon = Icons.Filled.Public,
                                        testTag = "home_offer_card_${offer.id}",
                                        onClick = {
                                            val url = offer.clickUrl.trim()
                                            if (url.startsWith("https://") || url.startsWith("http://")) {
                                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                                    .onFailure { onOpenOfferwall() }
                                            } else {
                                                onOpenOfferwall()
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ROW 2: FEATURED MARKETPLACE TASKS (neutral label, NO "High Paying" text)
        item(key = "home_marketplace_row") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "ফিচার্ড টাস্ক" else "Featured Tasks",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Text(
                            text = if (isBn) "মার্কেটপ্লেস থেকে চালু থাকা টাস্ক" else "Active tasks from Marketplace",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD5F2E5),
                        )
                    }
                    TextButton(
                        onClick = onOpenMarketplace,
                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF8CE0B2)),
                        modifier = Modifier.height(48.dp).testTag("home_marketplace_see_all_btn"),
                    ) {
                        Text(if (isBn) "সব দেখুন" else "See all", fontWeight = FontWeight.Bold)
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }

                when {
                    tasksLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF8CE0B2))
                                Text(
                                    text = if (isBn) "টাস্ক লোড হচ্ছে..." else "Loading tasks...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD5F2E5),
                                )
                            }
                        }
                    }
                    topTasks.isEmpty() -> {
                        GlassCard(
                            accentBorder = ElectricEmerald.copy(alpha = 0.4f),
                            elevation = 4.dp,
                            onClick = onOpenMarketplace,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .testTag("home_marketplace_open_card"),
                            contentPadding = PaddingValues(14.dp),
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
                                            .background(ElectricEmerald.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Filled.TaskAlt, contentDescription = null, tint = ElectricEmerald, modifier = Modifier.size(22.dp))
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = if (isBn) "মার্কেটপ্লেস টাস্ক দেখুন" else "Explore Marketplace Tasks",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = if (isBn) "নতুন টাস্ক যুক্ত হলে এখানে দেখা যাবে" else "New tasks appear here automatically",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = ElectricEmerald)
                            }
                        }
                    }
                    else -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(topTasks, key = { it.id }) { task ->
                                val netUsd = if (task.workerNetUsd > 0.0) task.workerNetUsd else task.rewardUsd
                                val rewardLeaves = (netUsd * coinsPerUsd).coerceAtLeast(0.0)
                                val left = (task.totalSlots - task.usedSlots).coerceAtLeast(0)
                                FeaturedHorizontalCard(
                                    title = task.name,
                                    subtitle = if (isBn) "$left স্লট বাকি" else "$left spots left",
                                    imageUrl = task.logoUrl,
                                    rewardLeaves = rewardLeaves,
                                    coinsPerUsd = coinsPerUsd,
                                    accent = ElectricEmerald,
                                    fallbackIcon = Icons.Filled.TaskAlt,
                                    testTag = "home_task_card_${task.id}",
                                    onClick = onOpenMarketplace,
                                )
                            }
                        }
                    }
                }
            }
        }

        // ROW 3: BLURRED CRYPTO AIRDROP PREVIEW CARD
        item(key = "home_airdrop_preview") {
            AirdropPreviewCard(
                isBn = isBn,
                onViewRoadmap = onOpenRoadmap,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
    }
}

@Composable
private fun AirdropPreviewCard(
    isBn: Boolean,
    onViewRoadmap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isAppDarkTheme()
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = if (isBn) "ক্রিপ্টো এয়ারড্রপ" else "Crypto Airdrop",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp)),
        ) {
            // Blurred decorative background preview (no fake claimable balances or promised dates)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = if (dark) Color(0xFF13261C) else Color(0xFF164A36),
                border = BorderStroke(1.dp, Color(0xFF7FE0B6).copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .blur(12.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF8CE0B2).copy(alpha = 0.28f)),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .width(120.dp)
                                        .height(14.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.28f)),
                                )
                                Box(
                                    modifier = Modifier
                                        .width(84.dp)
                                        .height(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF8CE0B2).copy(alpha = 0.24f)),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .width(72.dp)
                                .height(28.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFFD166).copy(alpha = 0.30f)),
                        )
                    }
                    LinearProgressIndicator(
                        progress = { 0.62f },
                        color = Color(0xFF7FE0B6),
                        trackColor = Color.White.copy(alpha = 0.16f),
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.14f)),
                            )
                        }
                    }
                }
            }

            // Frosted overlay with lock badge, message & View Roadmap button
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xCC0D281D),
                                Color(0xDD0A1F16),
                            ),
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF8CE0B2).copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = Color(0xFF8CE0B2),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Text(
                        text = if (isBn) "আমাদের ক্রিপ্টো এয়ারড্রপ শীঘ্রই আসছে" else "Our crypto airdrop launches soon",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Button(
                        onClick = onViewRoadmap,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF8CE0B2),
                            contentColor = Color(0xFF103D2B),
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("home_airdrop_view_roadmap_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RocketLaunch,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isBn) "রোডম্যাপ দেখুন" else "View Roadmap",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedHorizontalCard(
    title: String,
    subtitle: String,
    imageUrl: String,
    rewardLeaves: Double,
    coinsPerUsd: Long,
    accent: Color,
    fallbackIcon: ImageVector,
    testTag: String,
    onClick: () -> Unit,
) {
    val dark = isAppDarkTheme()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (dark) Color(0xFF17271D) else Color.White,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, if (dark) Color(0xFF2D4033) else Color(0xFFE1ECE4)),
        modifier = Modifier
            .width(166.dp)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = if (dark) 0.24f else 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (imageUrl.startsWith("http")) {
                        AsyncImage(
                            model = imageUrl,
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = fallbackIcon,
                            contentDescription = title,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = if (dark) 0.24f else 0.14f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        LeafTokenIcon(size = 13.dp)
                        Text(
                            text = "+${AppConstants.formatCoins(rewardLeaves, coinsPerUsd)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (dark) Color.White else accent,
                            maxLines = 1,
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
            .padding(vertical = 8.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = Color(0xFF8CE0B2),
            modifier = Modifier.size(16.dp),
        )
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
            color = Color.White.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
