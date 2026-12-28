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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (currentGame == null) {
            SectionHeader(title = strings.gamesTitle, subtitle = null)

            // Prominent Daily Check-In Graphic Card matching internal game card style
            val lastCheckInMs = user?.lastCheckInAt?.toDate()?.time
            val checkedInToday = lastCheckInMs != null && ServerTimeProvider.sameUtcDay(lastCheckInMs, ServerTimeProvider.nowUtcMs())
            val checkInUserCoins = cfg.dailyCheckInCoins.coerceAtLeast(1L)
            val isPreview = LocalInspectionMode.current

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .shadow(10.dp, RoundedCornerShape(24.dp), spotColor = Color(0xFF10543C).copy(alpha = 0.28f))
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF103F2E)),
            ) {
                if (!isPreview) {
                    AsyncImage(
                        model = R.drawable.img_earn_checkin_bg,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.14f
                                scaleY = 1.14f
                            },
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xF20A2F22), Color(0xD20C3627), Color(0x360C3627))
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background((if (checkedInToday) ElectricEmerald else AmberGold).copy(alpha = 0.26f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (checkedInToday) Icons.Filled.CheckCircle else Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    tint = if (checkedInToday) ElectricEmerald else Color(0xFFF3D9A4),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = strings.dailyCheckIn,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (checkedInToday) {
                                        "${strings.checkInNextIn} ${AppConstants.formatCountdown(state.nextCheckInRemainingSec)}"
                                    } else {
                                        strings.checkInReady
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFE3F0E7),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(shape = CircleShape, color = Color(0xE6332A19)) {
                            Text(
                                text = "+$checkInUserCoins ${strings.coinsLabel}",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF3D9A4),
                            )
                        }
                    }
                    Button(
                        onClick = onClaimCheckIn,
                        enabled = !checkedInToday && !state.isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF10543C),
                            disabledContainerColor = Color.White.copy(alpha = 0.24f),
                            disabledContentColor = Color.White,
                        ),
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
                        Text(
                            text = if (checkedInToday) strings.checkInDone else strings.checkInClaimBtn,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (cfg.socialEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EarnSectionGraphicCard(
                        title = if (strings.isBengali) "সোশ্যাল (Instagram)" else "Social (Instagram)",
                        description = if (strings.isBengali) "লাইক ও ফলো আলাদা পেজে — স্পট ও রিওয়ার্ড দেখে নিন" else "Separate Like & Follow task pages with live spots",
                        badgeText = if (strings.isBengali) "শুধু Instagram" else "Instagram Only",
                        actionText = if (strings.isBengali) "লাইক খুলুন" else "Likes",
                        icon = Icons.Filled.Favorite,
                        drawableRes = R.drawable.img_earn_social_bg,
                        baseColor = Color(0xFF281227),
                        scrimColors = listOf(Color(0xF01D0F1E), Color(0xCD1D1723), Color(0x321D0F1E)),
                        accentColor = Color(0xFFFFCEE6),
                        accentPillBg = Color(0xD9491B3D),
                        onClick = onOpenSocialLikes,
                        testTag = "earn_card_social",
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onOpenSocialLikes,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SocialRoseColor),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("earn_social_likes_btn"),
                        ) {
                            Icon(Icons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (strings.isBengali) "লাইক টাস্ক" else "Like Tasks", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onOpenSocialFollows,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("earn_social_follows_btn"),
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (strings.isBengali) "ফলো টাস্ক" else "Follow Tasks", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (cfg.offerwallEnabled) {
                EarnSectionGraphicCard(
                    title = if (strings.isBengali) "অফারওয়াল (Offers)" else "Offerwall (Offers)",
                    description = if (strings.isBengali) "লগইন ছাড়াই অফার, সার্ভে ও শর্টলিংক করুন" else "Complete offers, surveys & links — no extra login",
                    badgeText = if (strings.isBengali) "অটো ক্রেডিট" else "Auto Credit",
                    actionText = if (strings.isBengali) "খুলুন" else "Open",
                    icon = Icons.Filled.Public,
                    drawableRes = R.drawable.img_earn_offerwall_bg,
                    baseColor = Color(0xFF0A2E33),
                    scrimColors = listOf(Color(0xF0082529), Color(0xCB0A3035), Color(0x300A3035)),
                    accentColor = Color(0xFFA6F2FA),
                    accentPillBg = Color(0xD90E474E),
                    onClick = onOpenOfferwall,
                    testTag = "earn_card_offerwall",
                )
            }

            EarnSectionGraphicCard(
                title = if (strings.isBengali) "টাস্ক (Tasks)" else "Tasks",
                description = if (strings.isBengali) "রেফারেল, ফলো, লাইক, ভিউসহ বিভিন্ন টাস্ক করে Leaves আয় করুন" else "Complete referral, follow, like, view & more tasks to earn Leaves",
                badgeText = if (strings.isBengali) "টাস্ক মার্কেট" else "Marketplace",
                actionText = if (strings.isBengali) "দেখুন" else "Browse",
                icon = Icons.Filled.AutoAwesome,
                drawableRes = R.drawable.img_earn_checkin_bg,
                baseColor = Color(0xFF0E3B2B),
                scrimColors = listOf(Color(0xF00A2D21), Color(0xCC114756), Color(0x380E3B2B)),
                accentColor = Color(0xFFA7F3D0),
                accentPillBg = Color(0xD9115E59),
                onClick = onOpenReferMarketplace,
                testTag = "earn_card_refer_marketplace",
            )

            val captchaNet = cfg.captchaCoins.coerceAtLeast(1L)
            val quizNet = cfg.quizCoins.coerceAtLeast(1L)
            val scratchMinNet = cfg.scratchMinCoins.coerceAtLeast(1L)
            val scratchMaxNet = cfg.scratchMaxCoins.coerceAtLeast(scratchMinNet)

            GameSelectionCard(
                title = strings.gameCaptcha,
                description = strings.gameCaptchaDesc,
                icon = Icons.Filled.Keyboard,
                drawableRes = R.drawable.game_captcha_bg_1798142516586,
                rewardText = "+$captchaNet",
                used = captchaUsed,
                limit = cfg.captchaDailyLimit,
                cooldownSec = captchaCd,
                onClick = { activeGame = TaskType.CAPTCHA },
                testTag = "game_card_captcha",
            )

            GameSelectionCard(
                title = strings.gameQuiz,
                description = strings.gameQuizDesc,
                icon = Icons.Filled.Calculate,
                drawableRes = R.drawable.game_quiz_bg_1798142518194,
                rewardText = "+$quizNet",
                used = quizUsed,
                limit = cfg.quizDailyLimit,
                cooldownSec = quizCd,
                onClick = { activeGame = TaskType.QUIZ },
                testTag = "game_card_quiz",
            )

            GameSelectionCard(
                title = strings.gameScratch,
                description = strings.gameScratchDesc,
                icon = Icons.Filled.CardGiftcard,
                drawableRes = R.drawable.game_scratch_bg_1798142533660,
                rewardText = "+$scratchMinNet–$scratchMaxNet",
                used = scratchUsed,
                limit = cfg.scratchDailyLimit,
                cooldownSec = scratchCd,
                onClick = { activeGame = TaskType.SCRATCH },
                testTag = "game_card_scratch",
            )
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
