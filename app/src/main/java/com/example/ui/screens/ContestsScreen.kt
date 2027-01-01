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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import com.example.core.ServerTimeProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import com.example.data.model.LeaderboardEntry
import com.example.data.model.ReferralContestEntry
import com.example.data.remote.BackendApiClient
import org.json.JSONObject
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
    var infoDialogData by remember { mutableStateOf<Pair<String, List<String>>?>(null) }

    val tabs = if (strings.isBengali) {
        listOf("লিফবোর্ড", "ভিডিও", "রেফারেল")
    } else {
        listOf("Leafboard", "Content", "Referral")
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            SectionHeader(title = strings.navContests, subtitle = null)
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
            0 -> LeafboardContestTab(
                state = state,
                onOpenFullLeafboard = onOpenFullLeafboard,
                onShowInfo = { title, rules -> infoDialogData = title to rules },
            )
            1 -> ContentContestPreviewTab(
                state = state,
                onOpenContentContest = onOpenContentContest,
                onShowInfo = { title, rules -> infoDialogData = title to rules },
            )
            else -> ReferralContestTab(
                state = state,
                onShowInfo = { title, rules -> infoDialogData = title to rules },
            )
        }
    }

    infoDialogData?.let { (title, bullets) ->
        ContestInfoDialog(
            title = title,
            bullets = bullets,
            onDismiss = { infoDialogData = null },
        )
    }
}

@Composable
private fun LeafboardContestTab(
    state: MainUiState,
    onOpenFullLeafboard: () -> Unit,
    onShowInfo: (String, List<String>) -> Unit,
) {
    val strings = LocalStrings.current
    val cfg = state.config
    val myUid = state.user?.userId.orEmpty()
    val myTotalEarned = state.user?.totalEarned ?: 0.0
    val minLevel = cfg.contestLeaderboardMinLevel.coerceIn(1L, 10L).toInt()
    val minParticipants = cfg.contestLeaderboardMinParticipants.coerceAtLeast(1L)
    val reqLevelDef = LeafLevels.ALL.firstOrNull { it.level == minLevel } ?: LeafLevels.ALL.last()
    val myProgress = LeafLevels.resolve(myTotalEarned)
    val enrolled = myProgress.current.level >= minLevel
    val progressFrac = (myProgress.current.level.toFloat() / minLevel.toFloat()).coerceIn(0f, 1f)
    val nowMs = rememberContestClockMs()
    val phase = resolveContestPhase(cfg.contestLbStartMs, cfg.contestLbEndMs, nowMs)
    var contestEntries by remember { mutableStateOf<List<LeaderboardEntry>>(emptyList()) }
    LaunchedEffect(minLevel) {
        if (!BackendApiClient.awaitConfigured(4000L)) return@LaunchedEffect
        BackendApiClient.post("/api/contests/leaderboards", JSONObject())
            .onSuccess { json ->
                val arr = json.optJSONArray("leafboardContest") ?: return@onSuccess
                val parsed = mutableListOf<LeaderboardEntry>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    parsed += LeaderboardEntry(
                        userId = o.optString("userId"),
                        maskedName = o.optString("maskedName"),
                        monthlyCoins = o.optDouble("monthlyCoins", 0.0),
                        totalEarned = o.optDouble("totalEarned", 0.0),
                    )
                }
                contestEntries = parsed
            }
    }
    val top10 = contestEntries.take(10)

    val infoTitle = if (strings.isBengali) "লিফবোর্ড কনটেস্ট নিয়মাবলি" else "Leafboard Contest Policy"
    val infoBullets = if (strings.isBengali) {
        listOf(
            "এই কনটেস্ট কার্যকর হতে কমপক্ষে $minParticipants জন পার্টিসিপেন্ট থাকতে হবে।",
            "যোগ্যতা: মোট আয় (Total Earned) থেকে লেভেল গণনা করে Lv $minLevel (${reqLevelDef.displayName(true)}) পৌঁছাতে হবে।",
            "মাসিক লিফবোর্ডে শীর্ষ ৩ জন যথাক্রমে $${cfg.contestLbPrize1Usd}, $${cfg.contestLbPrize2Usd}, $${cfg.contestLbPrize3Usd} প্রাইজ পাবেন।",
            "রেফারেল বোনাস ও রিওয়ার্ডও মোট আয় এবং লিফবোর্ডে যুক্ত হয়।",
            "কোনো প্রতারণা বা মাল্টিপল অ্যাকাউন্ট ব্যবহার করলে অযোগ্য ঘোষণা করা হবে।",
        )
    } else {
        listOf(
            "At least $minParticipants participants are required for this contest to be active.",
            "Requirement: Reach Lv $minLevel (${reqLevelDef.displayName(false)}) based on Total Earned Leaves.",
            "Top 3 on the monthly Leafboard win $${cfg.contestLbPrize1Usd}, $${cfg.contestLbPrize2Usd}, and $${cfg.contestLbPrize3Usd}.",
            "Referral bonuses and rewards count toward Total Earned and Leafboard.",
            "Fraud or multiple accounts result in immediate disqualification.",
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TopThreePrizesCard(
                title = if (strings.isBengali) "লিফবোর্ড কনটেস্ট" else "Leafboard Contest",
                subtitle = if (strings.isBengali) "কমপক্ষে $minParticipants জন অংশগ্রহণকারী প্রয়োজন" else "Min $minParticipants participants required",
                prize1 = cfg.contestLbPrize1Usd,
                prize2 = cfg.contestLbPrize2Usd,
                prize3 = cfg.contestLbPrize3Usd,
                isBengali = strings.isBengali,
                infoTestTag = "contest_lb_info_btn",
                onInfoClick = { onShowInfo(infoTitle, infoBullets) },
            )
            ContestScheduleBanner(
                startMs = cfg.contestLbStartMs,
                endMs = cfg.contestLbEndMs,
                isBn = strings.isBengali,
            )
        }

        // Compact Auto-enrollment Eligibility Card
        item {
            GlassCard(accentBorder = if (enrolled) ElectricEmerald else AmberGold, elevation = 6.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        LeafLevelBadge(level = myProgress.current, size = 40.dp, showLevelPill = true)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (enrolled) {
                                    if (strings.isBengali) "যোগ্যতা পূর্ণ" else "Eligible"
                                } else {
                                    if (strings.isBengali) "প্রয়োজন: Lv $minLevel" else "Need Lv $minLevel"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (enrolled) ElectricEmerald else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Lv ${myProgress.current.level} / $minLevel • ${reqLevelDef.displayName(strings.isBengali)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Icon(
                        imageVector = if (enrolled) Icons.Filled.CheckCircle else Icons.Filled.Lock,
                        contentDescription = null,
                        tint = if (enrolled) ElectricEmerald else AmberGold,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progressFrac },
                    color = if (enrolled) ElectricEmerald else AmberGold,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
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

        item {
            val isGated = !enrolled || phase == ContestPhase.UPCOMING || phase == ContestPhase.STARTS_SOON
            GatedLeaderboardBox(
                isLocked = isGated,
                lockTitle = when {
                    !enrolled -> if (strings.isBengali) "যোগ্যতা অপূর্ণ (Ineligible)" else "Ineligible — Locked"
                    phase == ContestPhase.UPCOMING -> if (strings.isBengali) "কনটেস্ট এখনও শুরু হয়নি" else "Contest Not Started Yet"
                    else -> if (strings.isBengali) "শীঘ্রই শুরু হবে" else "Starts Soon"
                },
                lockSubtitle = when {
                    !enrolled -> if (strings.isBengali) {
                        "এই কনটেস্ট লিডারবোর্ডে অংশ নিতে Lv $minLevel পৌঁছাতে হবে। আপনার বর্তমান লেভেল: Lv ${myProgress.current.level}"
                    } else {
                        "Reach Lv $minLevel to unlock & join this contest. Current: Lv ${myProgress.current.level}"
                    }
                    cfg.contestLbStartMs > nowMs -> formatCountdownShort(cfg.contestLbStartMs - nowMs, strings.isBengali)
                    else -> if (strings.isBengali) "শুরু হলেই র‍্যাংকিং আনলক হবে" else "Rankings unlock when contest starts"
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (top10.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.EmojiEvents,
                            message = if (strings.isBengali) "এখনও কোনো যোগ্য প্রতিযোগী নেই।" else "No eligible contest participants yet.",
                        )
                    } else {
                        top10.forEachIndexed { idx, entry ->
                            val rank = idx + 1
                            val effectiveEarned = if (entry.userId == myUid) {
                                maxOf(entry.totalEarned, myTotalEarned)
                            } else {
                                if (entry.totalEarned > 0.0) entry.totalEarned else entry.monthlyCoins
                            }
                            val level = LeafLevels.resolve(effectiveEarned).current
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
    onShowInfo: (String, List<String>) -> Unit,
) {
    val strings = LocalStrings.current
    val cfg = state.config
    val poolUsd = cfg.contestContentPoolUsd.coerceAtLeast(0L)
    val maxSubs = cfg.contestContentMaxSubmissions.coerceIn(1L, 20L).toInt()
    val used = state.contentSubmissions.size

    val infoTitle = if (strings.isBengali) "কনটেন্ট ক্রিয়েশন নিয়মাবলি" else "Content Contest Policy"
    val endLabel = if (cfg.contestContentEndMs > 0L) AppConstants.formatDateTime(java.util.Date(cfg.contestContentEndMs)).substringBefore(",") else null
    val infoBullets = if (strings.isBengali) {
        listOf(
            "YouTube, TikTok, Instagram, Facebook বা X-এ অ্যাপ সম্পর্কিত আসল ভিডিও বানিয়ে সাবমিট করুন।",
            "একজন ইউজার সর্বোচ্চ $maxSubs টি ভিডিও সাবমিট করতে পারবেন।",
            "সাবমিট করা $maxSubs টি ভিডিওর মধ্যে সেরা ২ টি ভিডিওর পারফরম্যান্স সিলেক্ট করা হবে।",
            if (endLabel != null) "স্ন্যাপশট / শেষ তারিখ: $endLabel (এটিই চূড়ান্ত তারিখ)।" else "নির্ধারিত স্ন্যাপশট তারিখই হবে চূড়ান্ত ফলাফলের তারিখ।",
            "মোট $$poolUsd প্রাইজ পুল সেরা পারফর্মারদের মধ্যে ভাগ করা হবে।",
        )
    } else {
        listOf(
            "Create original videos about the app on YouTube, TikTok, Instagram, Facebook, or X.",
            "Each user may submit up to $maxSubs videos.",
            "Out of your $maxSubs submitted videos, the top 2 performing videos will be selected.",
            if (endLabel != null) "Snapshot / End Date: $endLabel (final date)." else "The snapshot date is the final cutoff date.",
            "The $$poolUsd prize pool is shared among top performers.",
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF103D2B), Color(0xFF176B45), Color(0xFF32A875))))
                    .padding(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = Color(0xFFFFD166), modifier = Modifier.size(24.dp))
                            Text(
                                text = if (strings.isBengali) "কনটেন্ট ক্রিয়েশন" else "Content Creation",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { onShowInfo(infoTitle, infoBullets) },
                            modifier = Modifier.testTag("contest_content_info_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = infoTitle,
                                tint = Color.White.copy(alpha = 0.92f),
                            )
                        }
                    }
                    Text(
                        text = if (strings.isBengali) "প্রাইজ পুল: $$poolUsd" else "Prize Pool: $$poolUsd",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF7FE0B6),
                    )
                    Text(
                        text = if (strings.isBengali) {
                            "সর্বোচ্চ $maxSubs টি ভিডিও • সেরা ২ টি সিলেক্ট হবে"
                        } else {
                            "Up to $maxSubs videos • Top 2 selected"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f),
                    )
                    val contentNow = rememberContestClockMs()
                    val contentPhase = resolveContestPhase(cfg.contestContentStartMs, cfg.contestContentEndMs, contentNow)
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onOpenContentContest,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("contest_open_content_page_btn"),
                    ) {
                        Text(
                            text = when (contentPhase) {
                                ContestPhase.LIVE -> if (strings.isBengali) "সাবমিট পেজ খুলুন ($used/$maxSubs)" else "Open Submit Page ($used/$maxSubs)"
                                ContestPhase.UPCOMING -> if (strings.isBengali) "বিস্তারিত দেখুন (আসছে)" else "View Details (Upcoming)"
                                ContestPhase.ENDED -> if (strings.isBengali) "ফলাফল / সাবমিশন দেখুন (শেষ)" else "View Submissions (Ended)"
                                ContestPhase.STARTS_SOON -> if (strings.isBengali) "শীঘ্রই শুরু হবে" else "Starts Soon"
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            ContestScheduleBanner(
                startMs = cfg.contestContentStartMs,
                endMs = cfg.contestContentEndMs,
                isBn = strings.isBengali,
            )
        }
        item {
            GlassCard(accentBorder = CyberCyan, elevation = 5.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (strings.isBengali) "আপনার সাবমিশন" else "Your Submissions",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    StatusChip(text = "$used / $maxSubs", color = CyberCyan)
                }
            }
        }
    }
}

@Composable
private fun ReferralContestTab(
    state: MainUiState,
    onShowInfo: (String, List<String>) -> Unit,
) {
    val strings = LocalStrings.current
    val cfg = state.config
    val myUid = state.user?.userId.orEmpty()
    val myTotalEarned = state.user?.totalEarned ?: 0.0
    val minActive = cfg.contestReferralMinActive.coerceAtLeast(1L)
    val minIncome = cfg.contestReferralMinIncome.coerceAtLeast(0L).toDouble()
    val activeRefThreshold = cfg.contestActiveRefMinEarned.coerceAtLeast(1L)
    val minParticipants = cfg.contestReferralMinParticipants.coerceAtLeast(1L)
    val minIncomeFmt = AppConstants.formatCoins(minIncome, cfg.coinsPerUsd)
    val activeThresholdFmt = AppConstants.formatCoins(activeRefThreshold, cfg.coinsPerUsd)

    val nowMs = rememberContestClockMs()
    val phase = resolveContestPhase(cfg.contestRefStartMs, cfg.contestRefEndMs, nowMs)
    var contestRefEntries by remember { mutableStateOf<List<ReferralContestEntry>>(emptyList()) }
    var serverMyActive by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(minActive, minIncome) {
        if (!BackendApiClient.awaitConfigured(4000L)) return@LaunchedEffect
        BackendApiClient.post("/api/contests/leaderboards", JSONObject())
            .onSuccess { json ->
                serverMyActive = json.optLong("myActiveReferrals", 0L)
                val arr = json.optJSONArray("referralContest") ?: return@onSuccess
                val parsed = mutableListOf<ReferralContestEntry>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    parsed += ReferralContestEntry(
                        userId = o.optString("userId"),
                        maskedName = o.optString("maskedName"),
                        activeReferrals = o.optLong("activeReferrals", 0L),
                        referralIncome = o.optDouble("referralIncome", 0.0),
                        totalEarned = o.optDouble("totalEarned", 0.0),
                        qualified = true,
                    )
                }
                contestRefEntries = parsed
            }
    }

    val myActive = maxOf(serverMyActive ?: 0L, state.verifiedActiveReferrals, state.user?.activeReferralCount ?: 0L)
    val myRefIncome = state.user?.referralIncome ?: 0.0
    val activeMet = myActive >= minActive
    val incomeMet = myRefIncome >= minIncome
    val enrolled = activeMet && incomeMet

    val top10 = contestRefEntries.take(10)

    val infoTitle = if (strings.isBengali) "রেফারেল কনটেস্ট নিয়মাবলি" else "Referral Contest Policy"
    val infoBullets = if (strings.isBengali) {
        listOf(
            "এই কনটেস্ট কার্যকর হতে কমপক্ষে $minParticipants জন পার্টিসিপেন্ট থাকতে হবে।",
            "যোগ্যতা: কমপক্ষে $minActive জন অ্যাক্টিভ রেফারেল ও $minIncomeFmt রেফারেল আয়।",
            "অ্যাক্টিভ রেফারেল: আপনার রেফারে জয়েন করা বন্ধু ডেইলি চেক-ইন ছাড়া কমপক্ষে $activeThresholdFmt আয় করলে গণ্য হবে।",
            "শীর্ষ ৩ জন রেফারার যথাক্রমে $${cfg.contestRefPrize1Usd}, $${cfg.contestRefPrize2Usd}, $${cfg.contestRefPrize3Usd} প্রাইজ পাবেন।",
            "ভুয়া বা নিজের অ্যাকাউন্ট দিয়ে রেফার করলে কনটেস্ট থেকে বাদ দেওয়া হবে।",
        )
    } else {
        listOf(
            "At least $minParticipants participants are required for this contest to be active.",
            "Requirement: At least $minActive active referrals and $minIncomeFmt in referral income.",
            "Active referral = referred friend earns at least $activeThresholdFmt excluding daily check-in.",
            "Top 3 referrers win $${cfg.contestRefPrize1Usd}, $${cfg.contestRefPrize2Usd}, and $${cfg.contestRefPrize3Usd}.",
            "Fake or self-referrals lead to immediate disqualification.",
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TopThreePrizesCard(
                title = if (strings.isBengali) "রেফারেল কনটেস্ট" else "Referral Contest",
                subtitle = if (strings.isBengali) "কমপক্ষে $minParticipants জন অংশগ্রহণকারী প্রয়োজন" else "Min $minParticipants participants required",
                prize1 = cfg.contestRefPrize1Usd,
                prize2 = cfg.contestRefPrize2Usd,
                prize3 = cfg.contestRefPrize3Usd,
                isBengali = strings.isBengali,
                infoTestTag = "contest_ref_info_btn",
                onInfoClick = { onShowInfo(infoTitle, infoBullets) },
            )
            ContestScheduleBanner(
                startMs = cfg.contestRefStartMs,
                endMs = cfg.contestRefEndMs,
                isBn = strings.isBengali,
            )
        }

        // Compact Auto-enrollment progress card
        item {
            GlassCard(accentBorder = if (enrolled) ElectricEmerald else CyberCyan, elevation = 6.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (enrolled) {
                            if (strings.isBengali) "যোগ্যতা পূর্ণ" else "Eligible"
                        } else {
                            if (strings.isBengali) "অগ্রগতি" else "Progress"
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
                    current = myActive.toDouble(),
                    target = minActive.toDouble(),
                    met = activeMet,
                    isUsd = false,
                )
                Spacer(Modifier.height(8.dp))
                RequirementBar(
                    label = if (strings.isBengali) "রেফারেল আয় (Leaves)" else "Referral Income (Leaves)",
                    current = myRefIncome,
                    target = minIncome,
                    met = incomeMet,
                    isUsd = true,
                    coinsPerUsd = cfg.coinsPerUsd,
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

        item {
            val isGated = !enrolled || phase == ContestPhase.UPCOMING || phase == ContestPhase.STARTS_SOON
            GatedLeaderboardBox(
                isLocked = isGated,
                lockTitle = when {
                    !enrolled -> if (strings.isBengali) "যোগ্যতা অপূর্ণ (Ineligible)" else "Ineligible — Locked"
                    phase == ContestPhase.UPCOMING -> if (strings.isBengali) "কনটেস্ট এখনও শুরু হয়নি" else "Contest Not Started Yet"
                    else -> if (strings.isBengali) "শীঘ্রই শুরু হবে" else "Starts Soon"
                },
                lockSubtitle = when {
                    !enrolled -> if (strings.isBengali) {
                        "প্রয়োজন: $minActive সক্রিয় রেফারেল ও $minIncomeFmt আয়।"
                    } else {
                        "Need $minActive active referrals & $minIncomeFmt referral income."
                    }
                    cfg.contestRefStartMs > nowMs -> formatCountdownShort(cfg.contestRefStartMs - nowMs, strings.isBengali)
                    else -> if (strings.isBengali) "শুরু হলেই র‍্যাংকিং আনলক হবে" else "Rankings unlock when contest starts"
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (top10.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.GroupAdd,
                            message = if (strings.isBengali) "এখনও কোনো যোগ্য রেফারেল প্রতিযোগী নেই।" else "No eligible referral contest entries yet.",
                        )
                    } else {
                        top10.forEachIndexed { idx, entry ->
                            val rank = idx + 1
                            val effectiveEarned = if (entry.userId == myUid) maxOf(entry.totalEarned, myTotalEarned) else entry.totalEarned
                            val level = LeafLevels.resolve(effectiveEarned).current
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
                                            StatusChip(text = if (strings.isBengali) "যোগ্য" else "Qualified", color = ElectricEmerald)
                                        }
                                        Text(
                                            text = "${entry.activeReferrals} active • ${AppConstants.formatCoins(entry.referralIncome, cfg.coinsPerUsd)}",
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
                }
            }
        }
        item { Spacer(Modifier.height(14.dp)) }
    }
}

private fun formatCountdownShort(remainingMs: Long, isBn: Boolean): String {
    val totalSec = (remainingMs / 1000L).coerceAtLeast(0L)
    val d = totalSec / 86400
    val h = (totalSec % 86400) / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (isBn) {
        "শুরু হতে বাকি: ${d}দি ${h}ঘ ${m}মি ${s}সে"
    } else {
        "Starts in: ${d}d ${h}h ${m}m ${s}s"
    }
}

@Composable
private fun GatedLeaderboardBox(
    isLocked: Boolean,
    lockTitle: String,
    lockSubtitle: String,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isLocked) Modifier.heightIn(min = 220.dp) else Modifier),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isLocked) Modifier.blur(12.dp) else Modifier),
        ) {
            content()
        }
        if (isLocked) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.78f))
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(AmberGold.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = AmberGold,
                            modifier = Modifier.size(25.dp),
                        )
                    }
                    Text(
                        text = lockTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                    )
                    Text(
                        text = lockSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 5,
                    )
                }
            }
        }
    }
}

@Composable
private fun ContestInfoDialog(
    title: String,
    bullets: List<String>,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            GlassCard(
                cornerRadius = 24.dp,
                accentBorder = ElectricEmerald,
                contentPadding = PaddingValues(18.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = ElectricEmerald, modifier = Modifier.size(22.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    bullets.forEach { line ->
                        Row(verticalAlignment = Alignment.Top) {
                            Text(
                                text = "•  ",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = ElectricEmerald,
                            )
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("contest_info_ok_btn"),
                ) {
                    Text(strings.ok)
                }
            }
        }
    }
}

@Composable
private fun RequirementBar(
    label: String,
    current: Double,
    target: Double,
    met: Boolean,
    isUsd: Boolean = false,
    coinsPerUsd: Long = AppConstants.DEFAULT_COINS_PER_USD,
) {
    val safeTarget = target.coerceAtLeast(1.0)
    val frac = (current / safeTarget).toFloat().coerceIn(0f, 1f)
    val textValue = if (isUsd) {
        "${AppConstants.formatCoins(current, coinsPerUsd)} / ${AppConstants.formatCoins(target, coinsPerUsd)}"
    } else {
        "${AppConstants.formatCount(current.toLong())} / ${AppConstants.formatCount(target.toLong())}"
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = textValue,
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
                .height(6.dp)
                .clip(CircleShape),
        )
    }
}

@Composable
private fun TopThreePrizesCard(
    title: String,
    subtitle: String,
    prize1: Long,
    prize2: Long,
    prize3: Long,
    isBengali: Boolean,
    infoTestTag: String,
    onInfoClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF10543C), Color(0xFF176B4D), Color(0xFF1D2822))))
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF9EE8C8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onInfoClick,
                    modifier = Modifier.testTag(infoTestTag),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = title,
                        tint = Color.White.copy(alpha = 0.92f),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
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

internal enum class ContestPhase {
    STARTS_SOON,
    UPCOMING,
    LIVE,
    ENDED,
}

internal fun resolveContestPhase(startMs: Long, endMs: Long, nowMs: Long): ContestPhase {
    return when {
        startMs <= 0L && endMs <= 0L -> ContestPhase.STARTS_SOON
        endMs > 0L && nowMs >= endMs -> ContestPhase.ENDED
        startMs > 0L && nowMs < startMs -> ContestPhase.UPCOMING
        else -> ContestPhase.LIVE
    }
}

@Composable
internal fun rememberContestClockMs(): Long {
    var nowMs by remember { mutableLongStateOf(ServerTimeProvider.nowUtcMs()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = ServerTimeProvider.nowUtcMs()
        }
    }
    return nowMs
}

internal fun formatContestDuration(remainingMs: Long): String {
    val totalSec = (remainingMs / 1000L).coerceAtLeast(0L)
    val days = totalSec / 86_400L
    val hours = (totalSec % 86_400L) / 3_600L
    val mins = (totalSec % 3_600L) / 60L
    val secs = totalSec % 60L
    return if (days > 0L) {
        String.format(java.util.Locale.US, "%dd %02dh %02dm %02ds", days, hours, mins, secs)
    } else {
        String.format(java.util.Locale.US, "%02dh %02dm %02ds", hours, mins, secs)
    }
}

@Composable
internal fun ContestScheduleBanner(
    startMs: Long,
    endMs: Long,
    isBn: Boolean,
) {
    val nowMs = rememberContestClockMs()
    val phase = resolveContestPhase(startMs, endMs, nowMs)
    val fmt = remember {
        java.text.SimpleDateFormat("dd MMM yyyy, HH:mm 'UTC'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
    }
    val startStr = if (startMs > 0L) fmt.format(java.util.Date(startMs)) else null
    val endStr = if (endMs > 0L) fmt.format(java.util.Date(endMs)) else null

    val (statusText, statusColor) = when (phase) {
        ContestPhase.STARTS_SOON -> (if (isBn) "শীঘ্রই শুরু" else "Starts Soon") to CyberCyan
        ContestPhase.UPCOMING -> (if (isBn) "আসছে" else "Upcoming") to AmberGold
        ContestPhase.LIVE -> (if (isBn) "চলমান" else "Live") to ElectricEmerald
        ContestPhase.ENDED -> (if (isBn) "শেষ হয়েছে" else "Ended") to MaterialTheme.colorScheme.error
    }

    val timerLabel = when (phase) {
        ContestPhase.UPCOMING -> if (isBn) "শুরু হতে বাকি: ${formatContestDuration(startMs - nowMs)}" else "Starts in: ${formatContestDuration(startMs - nowMs)}"
        ContestPhase.LIVE -> if (endMs > 0L) {
            if (isBn) "শেষ হতে বাকি: ${formatContestDuration(endMs - nowMs)}" else "Ends in: ${formatContestDuration(endMs - nowMs)}"
        } else {
            if (isBn) "এখন চলছে" else "Live now"
        }
        ContestPhase.ENDED -> if (isBn) "ফাইনাল স্ন্যাপশট সম্পন্ন" else "Final snapshot reached"
        ContestPhase.STARTS_SOON -> if (isBn) "সময়সূচি শীঘ্রই ঘোষণা হবে" else "Schedule will be announced soon"
    }

    Spacer(Modifier.height(8.dp))
    GlassCard(
        cornerRadius = 16.dp,
        elevation = 4.dp,
        accentBorder = statusColor.copy(alpha = 0.55f),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = timerLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusChip(text = statusText, color = statusColor)
            }
            if (startStr != null || endStr != null) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (startStr != null) {
                        Text(
                            text = if (isBn) "শুরু: $startStr" else "Start: $startStr",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (endStr != null) {
                        Text(
                            text = if (isBn) "ফাইনাল স্ন্যাপশট / শেষ: $endStr" else "Final Snapshot / End: $endStr",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}


