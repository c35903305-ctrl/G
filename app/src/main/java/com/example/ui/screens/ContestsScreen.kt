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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.core.LeafLevels
import com.example.core.LocalStrings
import com.example.ui.components.CoinPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LeafLevelBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.viewmodel.MainUiState

@Composable
fun ContestsScreen(
    state: MainUiState,
    onOpenFullLeafboard: () -> Unit,
    onOpenContentContest: () -> Unit,
) {
    val strings = LocalStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = if (strings.isBengali) {
        listOf("লিফবোর্ড", "ভিডিও", "রেফারেল")
    } else {
        listOf("Leafboard", "Content", "Referral")
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            SectionHeader(
                title = strings.navContests,
                subtitle = if (strings.isBengali) {
                    "শর্ত পূরণ করলেই অটোমেটিক জয়েন হবে — কোনো জয়েন বাটন নেই!"
                } else {
                    "Auto-enrolled once requirements are met — no Join button needed!"
                },
            )
        }

        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color.Transparent,
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = {
                        Text(
                            text = title,
                            fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    modifier = Modifier.testTag("contest_tab_$idx"),
                )
            }
        }

        when (selectedTab) {
            0 -> LeafboardContestTab(state = state, onOpenFullLeafboard = onOpenFullLeafboard)
            1 -> ContentContestPreviewTab(state = state, onOpenContentContest = onOpenContentContest)
            else -> ReferralContestTab(state = state)
        }
    }
}

@Composable
private fun LeafboardContestTab(
    state: MainUiState,
    onOpenFullLeafboard: () -> Unit,
) {
    val strings = LocalStrings.current
    val cfg = state.config
    val minLevel = cfg.contestLeaderboardMinLevel.coerceIn(1L, 10L).toInt()
    val reqLevelDef = LeafLevels.ALL.firstOrNull { it.level == minLevel } ?: LeafLevels.ALL.last()
    val myProgress = LeafLevels.resolve(state.user?.totalEarned ?: 0L)
    val enrolled = myProgress.current.level >= minLevel
    val progressFrac = (myProgress.current.level.toFloat() / minLevel.toFloat()).coerceIn(0f, 1f)
    val top10 = state.leaderboard.take(10)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Prize Pool Card
        item {
            TopThreePrizesCard(
                title = if (strings.isBengali) "লিফবোর্ড কনটেস্ট প্রাইজ" else "Leafboard Contest Prizes",
                prize1 = cfg.contestLbPrize1Usd,
                prize2 = cfg.contestLbPrize2Usd,
                prize3 = cfg.contestLbPrize3Usd,
                isBengali = strings.isBengali,
            )
        }

        // Auto-enrollment Eligibility Card (NO manual join button)
        item {
            GlassCard(accentBorder = if (enrolled) ElectricEmerald else AmberGold, elevation = 7.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        LeafLevelBadge(level = myProgress.current, size = 42.dp, showLevelPill = true)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (enrolled) {
                                    if (strings.isBengali) "আপনি কনটেস্টে আছেন!" else "Auto-Enrolled!"
                                } else {
                                    if (strings.isBengali) "যোগ্যতা বাকি আছে" else "Requirement Pending"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (enrolled) ElectricEmerald else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (strings.isBengali) {
                                    "প্রয়োজন: Lv $minLevel (${reqLevelDef.displayName(true)})"
                                } else {
                                    "Required: Lv $minLevel (${reqLevelDef.displayName(false)})"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Icon(
                        imageVector = if (enrolled) Icons.Filled.CheckCircle else Icons.Filled.Lock,
                        contentDescription = null,
                        tint = if (enrolled) ElectricEmerald else AmberGold,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progressFrac },
                    color = if (enrolled) ElectricEmerald else AmberGold,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(CircleShape),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (strings.isBengali) {
                        "আপনার লেভেল: Lv ${myProgress.current.level} / Lv $minLevel"
                    } else {
                        "Your Level: Lv ${myProgress.current.level} / Lv $minLevel"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (strings.isBengali) "শীর্ষ ১০ লিফবোর্ড" else "Top 10 Leafboard",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Button(
                    onClick = onOpenFullLeafboard,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("contest_open_full_leafboard_btn"),
                ) {
                    Text(
                        text = if (strings.isBengali) "শীর্ষ ১০০ দেখুন" else "View Top 100",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        if (top10.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.EmojiEvents,
                    message = strings.noLeaderboardYet,
                )
            }
        } else {
            itemsIndexed(top10, key = { _, e -> e.userId }) { idx, entry ->
                val rank = idx + 1
                val level = LeafLevels.resolve(if (entry.totalEarned > 0L) entry.totalEarned else entry.monthlyCoins).current
                val rankColor = when (rank) {
                    1 -> Color(0xFFD4A03E)
                    2 -> Color(0xFF94A3B8)
                    3 -> Color(0xFFB87333)
                    else -> MaterialTheme.colorScheme.primary
                }
                GlassCard(
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    accentBorder = if (rank <= 3) rankColor else null,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "#$rank",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = rankColor,
                            modifier = Modifier.width(34.dp),
                        )
                        LeafLevelBadge(level = level, size = 32.dp, showLevelPill = false)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.maskedName.ifBlank { "Pl***r" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Lv ${level.level} • ${level.displayName(strings.isBengali)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        CoinPill(AppConstants.formatCoins(entry.monthlyCoins))
                    }
                }
            }
        }
        item { Spacer(Modifier.height(14.dp)) }
    }
}

@Composable
private fun ContentContestPreviewTab(
    state: MainUiState,
    onOpenContentContest: () -> Unit,
) {
    val strings = LocalStrings.current
    val cfg = state.config
    val poolUsd = cfg.contestContentPoolUsd.coerceAtLeast(0L)
    val maxSubs = cfg.contestContentMaxSubmissions.coerceIn(1L, 20L).toInt()
    val used = state.contentSubmissions.size

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF10543C), Color(0xFF176B4D), Color(0xFF1B2B25))))
                    .padding(20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = Color(0xFFFFD166), modifier = Modifier.size(28.dp))
                        Text(
                            text = if (strings.isBengali) "কনটেন্ট ক্রিয়েশন কনটেস্ট" else "Content Creation Contest",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                    }
                    Text(
                        text = if (strings.isBengali) "মোট প্রাইজ পুল: $$poolUsd" else "Total Prize Pool: $$poolUsd",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF7FE0B6),
                    )
                    Text(
                        text = if (strings.isBengali) {
                            "YouTube, TikTok, Instagram, Facebook বা X-এ ভিডিও বানিয়ে সাবমিট করুন। যে কেউ জয়েন করতে পারবেন!\n\n• ৭ দিন পর্যবেক্ষণ (প্রয়োজনে ৩০ দিন)\n• প্রাইজ পুল সেরা পারফর্মারদের মধ্যে ভাগ করা হবে\n• সর্বোচ্চ $maxSubs টি ভিডিও সাবমিট করা যাবে"
                        } else {
                            "Create a video on YouTube, TikTok, Instagram, Facebook, or X and submit it. Open to everyone!\n\n• 7-day observation (up to 30 days if needed)\n• Shared prize pool for top performers\n• Up to $maxSubs video submissions per user"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f),
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = onOpenContentContest,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("contest_open_content_page_btn"),
                    ) {
                        Text(
                            text = if (strings.isBengali) "ভিডিও সাবমিট পেজ খুলুন ($used/$maxSubs)" else "Open Submission Page ($used/$maxSubs)",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
        item {
            GlassCard(accentBorder = CyberCyan, elevation = 5.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = if (strings.isBengali) "আপনার সাবমিশন" else "Your Submissions",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (strings.isBengali) "পর্যবেক্ষণ ও রিভিউ স্ট্যাটাস দেখতে পেজটি খুলুন" else "Open the page to track status & admin notes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusChip(text = "$used / $maxSubs", color = CyberCyan)
                }
            }
        }
    }
}

@Composable
private fun ReferralContestTab(state: MainUiState) {
    val strings = LocalStrings.current
    val cfg = state.config
    val minActive = cfg.contestReferralMinActive.coerceAtLeast(1L)
    val minIncome = cfg.contestReferralMinIncome.coerceAtLeast(0L)
    val activeRefThreshold = cfg.contestActiveRefMinEarned.coerceAtLeast(1L)

    val myActive = maxOf(state.verifiedActiveReferrals, state.user?.activeReferralCount ?: 0L)
    val myRefIncome = state.user?.referralIncome ?: 0L
    val activeMet = myActive >= minActive
    val incomeMet = myRefIncome >= minIncome
    val enrolled = activeMet && incomeMet

    val top10 = state.referralContest.take(10)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TopThreePrizesCard(
                title = if (strings.isBengali) "রেফারেল কনটেস্ট প্রাইজ" else "Referral Contest Prizes",
                prize1 = cfg.contestRefPrize1Usd,
                prize2 = cfg.contestRefPrize2Usd,
                prize3 = cfg.contestRefPrize3Usd,
                isBengali = strings.isBengali,
            )
        }

        // Auto-enrollment status + Live requirements progress bars
        item {
            GlassCard(accentBorder = if (enrolled) ElectricEmerald else CyberCyan, elevation = 7.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (enrolled) {
                            if (strings.isBengali) "আপনি রেফারেল কনটেস্টে আছেন!" else "Auto-Enrolled in Contest!"
                        } else {
                            if (strings.isBengali) "অংশগ্রহণের শর্তাবলি" else "Auto-Entry Requirements"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (enrolled) ElectricEmerald else MaterialTheme.colorScheme.onSurface,
                    )
                    Icon(
                        imageVector = if (enrolled) Icons.Filled.CheckCircle else Icons.Filled.GroupAdd,
                        contentDescription = null,
                        tint = if (enrolled) ElectricEmerald else CyberCyan,
                    )
                }
                Spacer(Modifier.height(10.dp))

                RequirementBar(
                    label = if (strings.isBengali) "অ্যাক্টিভ রেফারেল" else "Active Referrals",
                    current = myActive,
                    target = minActive,
                    met = activeMet,
                )
                Spacer(Modifier.height(10.dp))
                RequirementBar(
                    label = if (strings.isBengali) "রেফারেল আয় (পাতা)" else "Referral Income (leaves)",
                    current = myRefIncome,
                    target = minIncome,
                    met = incomeMet,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (strings.isBengali) {
                        "* অ্যাক্টিভ রেফারেল = যাকে রেফার করেছেন তিনি ডেইলি চেক-ইন ছাড়া কমপক্ষে $activeRefThreshold পাতা আয় করলে।"
                    } else {
                        "* Active referral = referred user earns at least $activeRefThreshold leaves excluding daily check-in."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Text(
                text = if (strings.isBengali) "শীর্ষ ১০ রেফারার" else "Top 10 Referrers",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        if (top10.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.GroupAdd,
                    message = if (strings.isBengali) "এখনও কোনো রেফারেল কনটেস্ট এন্ট্রি নেই।" else "No referral contest entries yet.",
                )
            }
        } else {
            itemsIndexed(top10, key = { _, e -> e.userId }) { idx, entry ->
                val rank = idx + 1
                val qualified = entry.activeReferrals >= minActive && entry.referralIncome >= minIncome
                val level = LeafLevels.resolve(entry.totalEarned).current
                val rankColor = when (rank) {
                    1 -> Color(0xFFD4A03E)
                    2 -> Color(0xFF94A3B8)
                    3 -> Color(0xFFB87333)
                    else -> MaterialTheme.colorScheme.primary
                }
                GlassCard(
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    accentBorder = if (rank <= 3) rankColor else null,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "#$rank",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = rankColor,
                            modifier = Modifier.width(34.dp),
                        )
                        LeafLevelBadge(level = level, size = 32.dp, showLevelPill = false)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = entry.maskedName.ifBlank { "Pl***r" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (qualified) {
                                    StatusChip(text = if (strings.isBengali) "যোগ্য" else "Qualified", color = ElectricEmerald)
                                }
                            }
                            Text(
                                text = "${entry.activeReferrals} active • ${AppConstants.formatCoins(entry.referralIncome)} ${strings.coinsLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(14.dp)) }
    }
}

@Composable
private fun RequirementBar(
    label: String,
    current: Long,
    target: Long,
    met: Boolean,
) {
    val safeTarget = target.coerceAtLeast(1L)
    val frac = (current.toFloat() / safeTarget.toFloat()).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = "${AppConstants.formatCoins(current)} / ${AppConstants.formatCoins(target)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (met) ElectricEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { frac },
            color = if (met) ElectricEmerald else CyberCyan,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape),
        )
    }
}

@Composable
private fun TopThreePrizesCard(
    title: String,
    prize1: Long,
    prize2: Long,
    prize3: Long,
    isBengali: Boolean,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF10543C), Color(0xFF176B4D), Color(0xFF1D2822))))
            .padding(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PrizeBadge(place = if (isBengali) "১ম" else "1st", amount = "$$prize1", color = Color(0xFFFFD166), modifier = Modifier.weight(1f))
                PrizeBadge(place = if (isBengali) "২য়" else "2nd", amount = "$$prize2", color = Color(0xFFD6E0E8), modifier = Modifier.weight(1f))
                PrizeBadge(place = if (isBengali) "৩য়" else "3rd", amount = "$$prize3", color = Color(0xFFEDAA7E), modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PrizeBadge(place: String, amount: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(2.dp))
        Text(place, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
        Text(amount, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
    }
}
