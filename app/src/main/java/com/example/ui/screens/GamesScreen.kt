package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.AppConstants
import com.example.core.LocalStrings
import com.example.core.ProfitCalculator
import com.example.core.ServerTimeProvider
import com.example.data.model.TaskType
import com.example.ui.components.CoinPill
import com.example.ui.components.GlassCard
import com.example.ui.components.RewardedAdGateDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.SoftTextField
import com.example.ui.components.StatusChip
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import com.example.ui.viewmodel.MainUiState
import kotlin.random.Random

private data class PendingReward(val type: TaskType, val grossCoins: Long, val userCoins: Long)

private fun randomCaptchaCode(): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
}

private data class MathQuestion(val prompt: String, val answer: Int, val options: List<Int>)

private fun randomMathQuestion(): MathQuestion {
    val a = Random.nextInt(6, 28)
    val b = Random.nextInt(3, 19)
    val ans = a + b
    val opts = mutableSetOf(ans)
    while (opts.size < 4) {
        opts.add((ans + Random.nextInt(-8, 9)).coerceAtLeast(1))
    }
    return MathQuestion("$a + $b = ?", ans, opts.shuffled())
}

@Composable
fun GamesScreen(
    state: MainUiState,
    initialGameIndex: Int?,
    onClearInitialGame: () -> Unit,
    onClaimCheckIn: () -> Unit,
    onAdFinished: (TaskType) -> Unit,
    onClaimReward: (TaskType, Long) -> Unit,
    onOpenOfferwall: () -> Unit = {},
    onOpenSocialLikes: () -> Unit = {},
    onOpenSocialFollows: () -> Unit = {},
    onOpenReferMarketplace: () -> Unit = {},
    onOpenWatchAds: () -> Unit = {},
) {
    val strings = LocalStrings.current
    val cfg = state.config
    val user = state.user
    val todayUtc = ServerTimeProvider.todayUtcIso()

    var activeGame by remember { mutableStateOf<TaskType?>(null) }
    var pendingReward by remember { mutableStateOf<PendingReward?>(null) }

    LaunchedEffect(initialGameIndex) {
        if (initialGameIndex != null) {
            activeGame = when (initialGameIndex) {
                0 -> TaskType.CAPTCHA
                1 -> TaskType.QUIZ
                2 -> TaskType.SCRATCH
                else -> null
            }
            onClearInitialGame()
        }
    }

    val captchaUsed = user?.usedTodayFor(TaskType.CAPTCHA, todayUtc) ?: 0L
    val quizUsed = user?.usedTodayFor(TaskType.QUIZ, todayUtc) ?: 0L
    val scratchUsed = user?.usedTodayFor(TaskType.SCRATCH, todayUtc) ?: 0L

    val captchaCd = state.cooldownByGame[TaskType.CAPTCHA] ?: 0L
    val quizCd = state.cooldownByGame[TaskType.QUIZ] ?: 0L
    val scratchCd = state.cooldownByGame[TaskType.SCRATCH] ?: 0L

    val currentGame = activeGame
    if (currentGame != null) {
        BackHandler { activeGame = null }
    }

    var selectedEarnKey by remember { mutableStateOf<String?>(null) }

    val lastCheckInMs = user?.lastCheckInAt?.toDate()?.time
    val checkedInToday = lastCheckInMs != null && ServerTimeProvider.sameUtcDay(lastCheckInMs, ServerTimeProvider.nowUtcMs())
    val checkInUserCoins = cfg.dailyCheckInCoins.coerceAtLeast(1L)

    val earnItems = remember(cfg, checkedInToday, state.nextCheckInRemainingSec, checkInUserCoins, strings.isBengali) {
        val isBn = strings.isBengali
        buildList {
            add(
                EarnListItem(
                    key = "checkin",
                    title = strings.dailyCheckIn,
                    subtitle = if (checkedInToday) {
                        "${strings.checkInNextIn} ${AppConstants.formatCountdown(state.nextCheckInRemainingSec)}"
                    } else {
                        strings.checkInReady
                    },
                    description = if (isBn) {
                        "প্রতিদিন লগইন করে বোনাস পাতা সংগ্রহ করুন। প্রতিদিন UTC সময় অনুযায়ী রিসেট হয়।"
                    } else {
                        "Claim your daily bonus Leaves every day. Resets daily at 00:00 UTC."
                    },
                    badge = "+$checkInUserCoins ${strings.coinsLabel}",
                    actionLabel = if (checkedInToday) strings.checkInDone else strings.checkInClaimBtn,
                    actionEnabled = !checkedInToday && !state.isBusy,
                    logoUrl = cfg.earnCheckInLogoUrl,
                    policy = cfg.earnCheckInPolicy,
                    accent = ElectricEmerald,
                    icon = if (checkedInToday) Icons.Filled.CheckCircle else Icons.Filled.VerifiedUser,
                    testTag = "earn_card_checkin",
                )
            )
            if (cfg.socialEnabled) {
                add(
                    EarnListItem(
                        key = "social",
                        title = if (isBn) "সোশ্যাল (Instagram)" else "Social (Instagram)",
                        subtitle = if (isBn) "লাইক ও ফলো আলাদা পেজে" else "Separate Like & Follow task pages",
                        description = if (isBn) {
                            "Instagram-এ লাইক ও ফলো টাস্ক সম্পন্ন করে দ্রুত পাতা আয় করুন। প্রতিটি টাস্কের আলাদা স্পট ও রিওয়ার্ড দেখুন।"
                        } else {
                            "Complete Instagram Like and Follow tasks to earn Leaves with live spot availability."
                        },
                        badge = if (isBn) "শুধু Instagram" else "Instagram Only",
                        actionLabel = if (isBn) "সোশ্যাল টাস্ক খুলুন" else "Open Social Tasks",
                        actionEnabled = true,
                        logoUrl = cfg.earnSocialLogoUrl,
                        policy = cfg.earnSocialPolicy,
                        accent = Color(0xFFD63E88),
                        icon = Icons.Filled.Favorite,
                        testTag = "earn_card_social",
                    )
                )
            }
            if (cfg.offerwallEnabled) {
                add(
                    EarnListItem(
                        key = "offerwall",
                        title = if (isBn) "অফারওয়াল (Offers)" else "Offerwall (Offers)",
                        subtitle = if (isBn) "অফার, সার্ভে ও শর্টলিংক" else "Offers, surveys & shortlinks",
                        description = if (isBn) {
                            "কোনো অতিরিক্ত লগইন ছাড়াই অফার, সার্ভে ও শর্টলিংক সম্পন্ন করে স্বয়ংক্রিয়ভাবে পাতা অর্জন করুন।"
                        } else {
                            "Complete offers, surveys, and links with automatic Leave credit — no extra login needed."
                        },
                        badge = if (isBn) "অটো ক্রেডিট" else "Auto Credit",
                        actionLabel = if (isBn) "অফারওয়াল খুলুন" else "Open Offerwall",
                        actionEnabled = true,
                        logoUrl = cfg.earnOfferwallLogoUrl,
                        policy = cfg.earnOfferwallPolicy,
                        accent = CyberCyan,
                        icon = Icons.Filled.Public,
                        testTag = "earn_card_offerwall",
                    )
                )
            }
            add(
                EarnListItem(
                    key = "marketplace",
                    title = if (isBn) "টাস্ক (Tasks)" else "Tasks Marketplace",
                    subtitle = if (isBn) "রেফারেল, ফলো, লাইক ও ভিউ টাস্ক" else "Referral, follow, like & view tasks",
                    description = if (isBn) {
                        "অ্যাডভার্টাইজারদের দেওয়া বিভিন্ন টাস্ক সম্পন্ন করে ও প্রমাণ জমা দিয়ে পাতা আয় করুন।"
                    } else {
                        "Complete advertiser-posted tasks including referrals, follows, likes, and views to earn Leaves."
                    },
                    badge = if (isBn) "মার্কেটপ্লেস" else "Marketplace",
                    actionLabel = if (isBn) "টাস্ক ব্রাউজ করুন" else "Browse Tasks",
                    actionEnabled = true,
                    logoUrl = cfg.earnTasksLogoUrl,
                    policy = cfg.earnTasksPolicy,
                    accent = ElectricEmerald,
                    icon = Icons.Filled.AutoAwesome,
                    testTag = "earn_card_refer_marketplace",
                )
            )
            add(
                EarnListItem(
                    key = "watch_ads",
                    title = if (isBn) "অ্যাড দেখে আয়" else "Watch & Earn",
                    subtitle = if (isBn) "ভিডিও অ্যাড সম্পূর্ণ দেখে আয়" else "Watch full video ads to earn",
                    description = if (isBn) {
                        "ছোট ভিডিও অ্যাড সম্পূর্ণ দেখুন এবং তাৎক্ষণিকভাবে পাতা অর্জন করুন। অ্যাড অসম্পূর্ণ রাখলে রিওয়ার্ড যোগ হবে না।"
                    } else {
                        "Watch short rewarded video ads to completion to earn Leaves instantly."
                    },
                    badge = if (isBn) "ভিডিও রিওয়ার্ড" else "Video Ads",
                    actionLabel = if (isBn) "ভিডিও দেখুন" else "Start Watching",
                    actionEnabled = true,
                    logoUrl = cfg.earnWatchAdsLogoUrl,
                    policy = cfg.earnWatchAdsPolicy,
                    accent = AmberGold,
                    icon = Icons.Filled.CardGiftcard,
                    testTag = "earn_card_watch_ads",
                )
            )
        }
    }

    val activeEarnItem = remember(selectedEarnKey, earnItems) {
        selectedEarnKey?.let { key -> earnItems.firstOrNull { it.key == key } }
    }
    if (activeEarnItem != null) {
        BackHandler { selectedEarnKey = null }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (currentGame == null && activeEarnItem != null) {
            EarnItemDetailView(
                item = activeEarnItem,
                isBn = strings.isBengali,
                onBack = { selectedEarnKey = null },
                onAction = {
                    when (activeEarnItem.key) {
                        "checkin" -> {
                            onClaimCheckIn()
                        }
                        "social" -> {
                            selectedEarnKey = null
                            onOpenSocialLikes()
                        }
                        "offerwall" -> {
                            selectedEarnKey = null
                            onOpenOfferwall()
                        }
                        "marketplace" -> {
                            selectedEarnKey = null
                            onOpenReferMarketplace()
                        }
                        "watch_ads" -> {
                            selectedEarnKey = null
                            onOpenWatchAds()
                        }
                    }
                },
            )
        } else if (currentGame == null) {
            SectionHeader(title = strings.gamesTitle, subtitle = if (strings.isBengali) "যেকোনো টাস্ক বেছে নিয়ে বিস্তারিত দেখুন" else "Tap any item to view details & policy")

            earnItems.forEach { item ->
                EarnListCard(
                    item = item,
                    isBn = strings.isBengali,
                    onClick = { selectedEarnKey = item.key },
                )
            }
        } else {
            val (gameTitle, gameArtwork, used, limit, gameCd) = when (currentGame) {
                TaskType.CAPTCHA -> GameMeta(strings.gameCaptcha, R.drawable.game_captcha_bg_1798142516586, captchaUsed, cfg.captchaDailyLimit, captchaCd)
                TaskType.QUIZ -> GameMeta(strings.gameQuiz, R.drawable.game_quiz_bg_1798142518194, quizUsed, cfg.quizDailyLimit, quizCd)
                else -> GameMeta(strings.gameScratch, R.drawable.game_scratch_bg_1798142533660, scratchUsed, cfg.scratchDailyLimit, scratchCd)
            }
            val limitReached = used >= limit
            val inCooldown = gameCd > 0L
            val canPlay = !inCooldown && !limitReached && !state.isBusy

            // Back Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { activeGame = null },
                    modifier = Modifier.testTag("game_back_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = strings.backToGames,
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = gameTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                StatusChip(
                    text = "${(limit - used).coerceAtLeast(0L)}/$limit",
                    color = if (limitReached) RoseError else ElectricEmerald,
                )
            }

            // Artwork Banner
            GameArtworkBanner(drawableRes = gameArtwork, title = gameTitle, used = used, limit = limit)

            // Independent Per-Game Cooldown Card
            if (inCooldown) {
                GlassCard(accentBorder = AmberGold, elevation = 6.dp, contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Timer, contentDescription = null, tint = AmberGold)
                            Spacer(Modifier.width(10.dp))
                            Text(strings.cooldownActive, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        StatusChip(text = "${gameCd}${strings.secUnit}", color = AmberGold)
                    }
                    if (cfg.cooldownSeconds > 0) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { ((cfg.cooldownSeconds - gameCd).toFloat() / cfg.cooldownSeconds.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                            color = AmberGold,
                        )
                    }
                }
            }

            when (currentGame) {
                TaskType.CAPTCHA -> CaptchaGameCard(
                    canPlay = canPlay,
                    rewardCoins = cfg.captchaCoins.coerceAtLeast(1L),
                    onSolved = {
                        val exact = cfg.captchaCoins.coerceAtLeast(1L)
                        pendingReward = PendingReward(TaskType.CAPTCHA, exact, exact)
                    },
                )
                TaskType.QUIZ -> MathQuizCard(
                    canPlay = canPlay,
                    rewardCoins = cfg.quizCoins.coerceAtLeast(1L),
                    onSolved = {
                        val exact = cfg.quizCoins.coerceAtLeast(1L)
                        pendingReward = PendingReward(TaskType.QUIZ, exact, exact)
                    },
                )
                else -> ScratchGameCard(
                    canPlay = canPlay,
                    minGross = cfg.scratchMinCoins,
                    maxGross = cfg.scratchMaxCoins,
                    onRevealClaim = { exact ->
                        pendingReward = PendingReward(TaskType.SCRATCH, exact, exact)
                    },
                )
            }
        }
        Spacer(Modifier.height(14.dp))
    }

    pendingReward?.let { reward ->
        RewardedAdGateDialog(
            adNetwork = cfg.adNetwork,
            rewardPreviewCoins = reward.userCoins,
            onDismissCancelled = { pendingReward = null },
            onAdCompleted = {
                pendingReward = null
                // Trigger cooldown ONLY for this specific game!
                onAdFinished(reward.type)
                onClaimReward(reward.type, reward.grossCoins)
            },
        )
    }
}

private data class GameMeta(
    val title: String,
    val drawableRes: Int,
    val used: Long,
    val limit: Long,
    val cooldownSec: Long,
)

private data class EarnListItem(
    val key: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val badge: String,
    val actionLabel: String,
    val actionEnabled: Boolean,
    val logoUrl: String,
    val policy: String,
    val accent: Color,
    val icon: ImageVector,
    val testTag: String,
)

@Composable
private fun EarnListCard(
    item: EarnListItem,
    isBn: Boolean,
    onClick: () -> Unit,
) {
    val dark = isAppDarkTheme()
    GlassCard(
        cornerRadius = 18.dp,
        elevation = 4.dp,
        onClick = onClick,
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(item.testTag),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Left Logo (Admin-uploaded image URL or crisp fallback icon)
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(item.accent.copy(alpha = if (dark) 0.22f else 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                if (item.logoUrl.startsWith("http")) {
                    AsyncImage(
                        model = item.logoUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.title,
                        tint = item.accent,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            // Right Details beside logo
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        shape = CircleShape,
                        color = item.accent.copy(alpha = if (dark) 0.22f else 0.14f),
                    ) {
                        Text(
                            text = item.badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (dark) Color.White else item.accent,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.policy.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = ElectricEmerald,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = if (isBn) "নীতিমালা যুক্ত আছে" else "Policy included",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ElectricEmerald,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EarnItemDetailView(
    item: EarnListItem,
    isBn: Boolean,
    onBack: () -> Unit,
    onAction: () -> Unit,
) {
    val dark = isAppDarkTheme()
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("earn_detail_back_btn"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = if (isBn) "ফিরে যান" else "Back",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            StatusChip(text = item.badge, color = item.accent)
        }

        GlassCard(accentBorder = item.accent.copy(alpha = 0.45f), elevation = 6.dp) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(item.accent.copy(alpha = if (dark) 0.24f else 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (item.logoUrl.startsWith("http")) {
                        AsyncImage(
                            model = item.logoUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.title,
                            tint = item.accent,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = item.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (item.policy.isNotBlank()) {
            GlassCard(
                accentBorder = AmberGold.copy(alpha = 0.55f),
                elevation = 4.dp,
                contentPadding = PaddingValues(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = if (isBn) "নীতিমালা ও নির্দেশনা" else "Policy & Guidelines",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = item.policy,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Button(
            onClick = onAction,
            enabled = item.actionEnabled,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("earn_detail_action_btn"),
        ) {
            Text(text = item.actionLabel, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun EarnSectionGraphicCard(
    title: String,
    description: String,
    badgeText: String,
    actionText: String,
    icon: ImageVector,
    drawableRes: Int,
    baseColor: Color,
    scrimColors: List<Color>,
    accentColor: Color,
    accentPillBg: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    val isPreview = LocalInspectionMode.current
    val shape = RoundedCornerShape(24.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(142.dp)
            .shadow(10.dp, shape, spotColor = baseColor.copy(alpha = 0.35f))
            .clip(shape)
            .background(baseColor)
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        if (!isPreview) {
            AsyncImage(
                model = drawableRes,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.horizontalGradient(scrimColors)),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFEAEFF0),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(shape = CircleShape, color = accentPillBg) {
                    Text(
                        text = badgeText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                    )
                }
                Surface(shape = CircleShape, color = Color.White) {
                    Text(
                        text = actionText,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = baseColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun GameSelectionCard(
    title: String,
    description: String,
    icon: ImageVector,
    drawableRes: Int,
    rewardText: String,
    used: Long,
    limit: Long,
    cooldownSec: Long,
    onClick: () -> Unit,
    testTag: String,
) {
    val strings = LocalStrings.current
    val isPreview = LocalInspectionMode.current
    val left = (limit - used).coerceAtLeast(0L)
    val shape = RoundedCornerShape(24.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp)
            .shadow(10.dp, shape, spotColor = Color(0xFF10543C).copy(alpha = 0.28f))
            .clip(shape)
            .background(Color(0xFF134836))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        if (!isPreview) {
            AsyncImage(
                model = drawableRes,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xF00B3325),
                            Color(0xCF0E3B2B),
                            Color(0x380E3B2B),
                        )
                    )
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFE3F0E7),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = Color(0xE6332A19)) {
                        Text(
                            text = "$rewardText ${strings.coinsLabel}",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF3D9A4),
                        )
                    }
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.2f)) {
                        Text(
                            text = "${strings.remainingToday}: $left/$limit",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }
                if (cooldownSec > 0L) {
                    Surface(shape = CircleShape, color = Color(0xE6B45309)) {
                        Text(
                            text = "${cooldownSec}${strings.secUnit}",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                } else {
                    Surface(shape = CircleShape, color = Color.White) {
                        Text(
                            text = if (left > 0) strings.playNow else strings.limitReached,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (left > 0) Color(0xFF10543C) else RoseError,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GameArtworkBanner(drawableRes: Int, title: String, used: Long, limit: Long) {
    val strings = LocalStrings.current
    val isPreview = LocalInspectionMode.current
    val shape = RoundedCornerShape(20.dp)
    val left = (limit - used).coerceAtLeast(0L)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .shadow(6.dp, shape, spotColor = Color(0xFF10543C).copy(alpha = 0.22f))
            .clip(shape)
            .background(Color(0xFF134836)),
    ) {
        if (!isPreview) {
            AsyncImage(
                model = drawableRes,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xEB0B3325), Color(0xA60E3B2B), Color(0x280E3B2B))
                    )
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "${strings.remainingToday}: $left / $limit",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (used.toFloat() / limit.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(6.dp)
                    .clip(CircleShape),
                color = AmberGold,
                trackColor = Color.White.copy(alpha = 0.25f),
            )
        }
    }
}

@Composable
private fun CaptchaGameCard(canPlay: Boolean, rewardCoins: Long, onSolved: () -> Unit) {
    val strings = LocalStrings.current
    var code by remember { mutableStateOf(randomCaptchaCode()) }
    var input by remember { mutableStateOf("") }
    var mismatch by remember { mutableStateOf(false) }

    GlassCard(elevation = 8.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(strings.gameCaptcha, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            CoinPill("+$rewardCoins")
        }
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(90.dp)
                .shadow(4.dp, RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF0E3B2B), Color(0xFF176B4D)))),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = code.toCharArray().joinToString("  "),
                    style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = 4.sp),
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF3D9A4),
                )
                Spacer(Modifier.width(12.dp))
                IconButton(
                    onClick = {
                        code = randomCaptchaCode()
                        input = ""
                        mismatch = false
                    },
                    modifier = Modifier.testTag("captcha_refresh_btn"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = strings.refresh, tint = Color.White)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        SoftTextField(
            value = input,
            onValueChange = {
                input = it.uppercase().take(6)
                mismatch = false
            },
            label = strings.captchaPlaceholder,
            placeholder = "A1B2C3",
            isError = mismatch,
            singleLine = true,
            testTag = "captcha_input",
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                if (input.trim().equals(code, ignoreCase = true)) {
                    code = randomCaptchaCode()
                    input = ""
                    mismatch = false
                    onSolved()
                } else {
                    mismatch = true
                }
            },
            enabled = canPlay && input.length >= 6,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("captcha_submit_btn"),
        ) {
            Text(strings.verifyAndClaim)
        }
    }
}

@Composable
private fun MathQuizCard(canPlay: Boolean, rewardCoins: Long, onSolved: () -> Unit) {
    val strings = LocalStrings.current
    val dark = isAppDarkTheme()
    var question by remember { mutableStateOf(randomMathQuestion()) }
    var wrongShake by remember { mutableStateOf(false) }

    GlassCard(elevation = 8.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(strings.gameQuiz, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            CoinPill("+$rewardCoins")
        }
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp)
                .shadow(4.dp, RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF10543C), Color(0xFF223C34)))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = question.prompt,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
        Spacer(Modifier.height(10.dp))
        if (wrongShake) {
            Text(
                text = if (strings.isBengali) "ভুল উত্তর! নতুন প্রশ্ন দেওয়া হয়েছে।" else "Wrong answer! New question loaded.",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = RoseError,
            )
            Spacer(Modifier.height(10.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            question.options.chunked(2).forEach { rowOpts ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowOpts.forEach { opt ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            shadowElevation = 4.dp,
                            color = if (dark) MaterialTheme.colorScheme.surfaceVariant else Color(0xFFF6F7F3),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clickable(enabled = canPlay) {
                                    if (opt == question.answer) {
                                        wrongShake = false
                                        question = randomMathQuestion()
                                        onSolved()
                                    } else {
                                        // Only 1 attempt allowed per question: immediately load a new question (no timer)
                                        wrongShake = true
                                        question = randomMathQuestion()
                                    }
                                }
                                .testTag("quiz_opt_$opt"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = opt.toString(),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (canPlay) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScratchGameCard(
    canPlay: Boolean,
    minGross: Long,
    maxGross: Long,
    onRevealClaim: (Long) -> Unit,
) {
    val strings = LocalStrings.current
    val haptic = LocalHapticFeedback.current
    val safeMin = minGross.coerceAtLeast(1L)
    val safeMax = maxGross.coerceAtLeast(safeMin)
    var currentGross by remember { mutableStateOf(Random.nextLong(safeMin, safeMax + 1L)) }
    val erasePath = remember { Path() }
    val touchPoints = remember { mutableStateListOf<Offset>() }
    var cardSize by remember { mutableStateOf(IntSize.Zero) }
    var pathVersion by remember { mutableIntStateOf(0) }
    val coveredCells = remember { mutableSetOf<Int>() }
    var scratchedRatio by remember { mutableStateOf(0f) }
    var hapticMilestone by remember { mutableIntStateOf(0) }

    val revealed = scratchedRatio >= 0.78f
    val netPreview = currentGross

    fun markCoverage(pos: Offset) {
        if (cardSize.width <= 0 || cardSize.height <= 0) return
        val cols = 12
        val rows = 7
        val gx = ((pos.x / cardSize.width.toFloat()) * cols).toInt().coerceIn(0, cols - 1)
        val gy = ((pos.y / cardSize.height.toFloat()) * rows).toInt().coerceIn(0, rows - 1)
        coveredCells.add(gy * cols + gx)
        if (gx > 0) coveredCells.add(gy * cols + (gx - 1))
        if (gx < cols - 1) coveredCells.add(gy * cols + (gx + 1))
        val ratio = (coveredCells.size.toFloat() / (cols * rows).toFloat()).coerceIn(0f, 1f)
        scratchedRatio = ratio
        val milestone = (ratio * 5).toInt()
        if (milestone > hapticMilestone) {
            hapticMilestone = milestone
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    GlassCard(elevation = 10.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(strings.gameScratch, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            CoinPill("+$safeMin–$safeMax")
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = strings.scratchHint,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))

        // Live Scratch Progress Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = strings.scratchProgress,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "${(scratchedRatio * 100).toInt()}%",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (revealed) ElectricEmerald else AmberGold,
            )
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { if (revealed) 1f else scratchedRatio },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
            color = if (revealed) ElectricEmerald else AmberGold,
        )
        Spacer(Modifier.height(12.dp))

        // Real Offscreen-Composited Metallic Gold Foil Scratch Surface
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(188.dp)
                .shadow(10.dp, RoundedCornerShape(22.dp), spotColor = AmberGold.copy(alpha = 0.35f))
                .clip(RoundedCornerShape(22.dp))
                .onSizeChanged { cardSize = it }
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF0E3B2B), Color(0xFF176B4D), Color(0xFF234D3C))
                    )
                )
                .pointerInput(canPlay, currentGross, revealed) {
                    if (canPlay && !revealed) {
                        detectDragGestures(
                            onDragStart = { start ->
                                erasePath.moveTo(start.x, start.y)
                                touchPoints.add(start)
                                markCoverage(start)
                                pathVersion++
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val pt = change.position
                                erasePath.lineTo(pt.x, pt.y)
                                touchPoints.add(pt)
                                markCoverage(pt)
                                pathVersion++
                            },
                        )
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            // Hidden Reward Layer underneath foil
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedVisibility(visible = revealed, enter = fadeIn() + scaleIn()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFFF3D9A4), modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = strings.scratchRevealedTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF3D9A4),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "+$netPreview",
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 44.sp),
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    text = strings.coinsLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFD5F2E5),
                )
            }

            // Brushed Metallic Gold Foil Layer (erased cleanly with BlendMode.Clear)
            if (!revealed) {
                val redrawTrigger = pathVersion
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
                ) {
                    // Use redrawTrigger so Canvas invalidates on each drag stroke
                    if (redrawTrigger >= 0) {
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFC5A46D),
                                    Color(0xFFE7CE9B),
                                    Color(0xFFB39158),
                                    Color(0xFFDCC08A),
                                )
                            ),
                            cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx()),
                        )
                        // Subtle shimmer diagonal stripes
                        val stripeCount = 9
                        val step = size.width / stripeCount
                        for (i in -2..stripeCount + 2) {
                            val sx = i * step
                            drawLine(
                                color = Color.White.copy(alpha = 0.18f),
                                start = Offset(sx, 0f),
                                end = Offset(sx - size.height * 0.45f, size.height),
                                strokeWidth = 14f,
                            )
                        }
                        // Sparkle dots
                        val dots = listOf(0.18f to 0.25f, 0.78f to 0.2f, 0.85f to 0.72f, 0.22f to 0.76f)
                        dots.forEach { (px, py) ->
                            drawCircle(
                                color = Color.White.copy(alpha = 0.55f),
                                radius = 7f,
                                center = Offset(size.width * px, size.height * py),
                            )
                        }
                        // Erase scratched strokes (tighter brush for real scratching feel)
                        drawPath(
                            path = erasePath,
                            color = Color.Transparent,
                            style = Stroke(width = 68f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            blendMode = BlendMode.Clear,
                        )
                        touchPoints.forEach { pt ->
                            drawCircle(
                                color = Color.Transparent,
                                radius = 30f,
                                center = pt,
                                blendMode = BlendMode.Clear,
                            )
                        }
                    }
                }
                if (touchPoints.isEmpty()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.CardGiftcard,
                            contentDescription = null,
                            tint = Color(0xFF4F3B17),
                            modifier = Modifier.size(34.dp),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (strings.isBengali) "এখানে ঘষুন" else "SCRATCH HERE",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF4F3B17),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = {
                val wonExact = currentGross
                erasePath.reset()
                touchPoints.clear()
                coveredCells.clear()
                scratchedRatio = 0f
                hapticMilestone = 0
                pathVersion = 0
                currentGross = Random.nextLong(safeMin, safeMax + 1L)
                onRevealClaim(wonExact)
            },
            enabled = canPlay && revealed,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("scratch_claim_btn"),
        ) {
            Text(strings.scratchRevealBtn)
        }
    }
}
