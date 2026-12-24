package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.LocalStrings
import com.example.core.ProfitCalculator
import com.example.core.ServerTimeProvider
import com.example.data.model.TaskType
import com.example.ui.components.CoinPill
import com.example.ui.components.GlassCard
import com.example.ui.components.RewardedAdGateDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoyalIndigo
import com.example.ui.viewmodel.MainUiState
import kotlinx.coroutines.launch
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
    initialTab: Int,
    onAdFinished: () -> Unit,
    onClaimReward: (TaskType, Long) -> Unit,
) {
    val strings = LocalStrings.current
    val cfg = state.config
    val user = state.user
    val todayUtc = ServerTimeProvider.todayUtcIso()

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    var pendingReward by remember { mutableStateOf<PendingReward?>(null) }

    val cooldownSec = state.cooldownRemainingSec
    val inCooldown = cooldownSec > 0L

    val captchaUsed = user?.usedTodayFor(TaskType.CAPTCHA, todayUtc) ?: 0L
    val quizUsed = user?.usedTodayFor(TaskType.QUIZ, todayUtc) ?: 0L
    val scratchUsed = user?.usedTodayFor(TaskType.SCRATCH, todayUtc) ?: 0L
    val spinUsed = user?.usedTodayFor(TaskType.SPIN, todayUtc) ?: 0L

    val activeType = when (selectedTab) {
        0 -> TaskType.CAPTCHA
        1 -> TaskType.QUIZ
        2 -> TaskType.SCRATCH
        else -> TaskType.SPIN
    }
    val (activeUsed, activeLimit) = when (activeType) {
        TaskType.CAPTCHA -> captchaUsed to cfg.captchaDailyLimit
        TaskType.QUIZ -> quizUsed to cfg.quizDailyLimit
        TaskType.SCRATCH -> scratchUsed to cfg.scratchDailyLimit
        else -> spinUsed to cfg.spinDailyLimit
    }
    val limitReached = activeUsed >= activeLimit
    val canPlay = !inCooldown && !limitReached && !state.isBusy

    val tabLabels = listOf(
        strings.gameCaptcha to Icons.Filled.Keyboard,
        strings.gameQuiz to Icons.Filled.Calculate,
        strings.gameScratch to Icons.Filled.CardGiftcard,
        strings.gameSpin to Icons.Filled.Casino,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SectionHeader(title = strings.gamesTitle, subtitle = strings.gamesSubtitle)

        // Cooldown Countdown Banner (clearly visible whenever active)
        if (inCooldown) {
            GlassCard(
                accentBorder = AmberGold.copy(alpha = 0.7f),
                contentPadding = PaddingValues(14.dp),
            ) {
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
                    StatusChip(text = "${cooldownSec}${strings.secUnit}", color = AmberGold)
                }
                if (cfg.cooldownSeconds > 0) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { ((cfg.cooldownSeconds - cooldownSec).toFloat() / cfg.cooldownSeconds.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        color = AmberGold,
                    )
                }
            }
        }

        // Game Tabs
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color.Transparent,
            edgePadding = 0.dp,
            divider = {},
        ) {
            tabLabels.forEachIndexed { index, (label, icon) ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(label, fontWeight = FontWeight.SemiBold)
                        }
                    },
                    modifier = Modifier.testTag("game_tab_$index"),
                )
            }
        }

        // Per-Game Daily Limit Bar
        GlassCard(cornerRadius = 16.dp, contentPadding = PaddingValues(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${strings.remainingToday}: ${(activeLimit - activeUsed).coerceAtLeast(0L)} / $activeLimit",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                StatusChip(
                    text = if (limitReached) strings.limitReached else "$activeUsed/$activeLimit",
                    color = if (limitReached) RoseError else ElectricEmerald,
                )
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (activeUsed.toFloat() / activeLimit.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color = if (limitReached) RoseError else ElectricEmerald,
            )
        }

        when (selectedTab) {
            0 -> CaptchaGameCard(
                canPlay = canPlay,
                rewardCoins = ProfitCalculator.calculate(cfg.captchaCoins, cfg.ownerMarginPercent).userCoins,
                onSolved = {
                    val net = ProfitCalculator.calculate(cfg.captchaCoins, cfg.ownerMarginPercent).userCoins
                    pendingReward = PendingReward(TaskType.CAPTCHA, cfg.captchaCoins, net)
                },
            )
            1 -> MathQuizCard(
                canPlay = canPlay,
                rewardCoins = ProfitCalculator.calculate(cfg.quizCoins, cfg.ownerMarginPercent).userCoins,
                onSolved = {
                    val net = ProfitCalculator.calculate(cfg.quizCoins, cfg.ownerMarginPercent).userCoins
                    pendingReward = PendingReward(TaskType.QUIZ, cfg.quizCoins, net)
                },
            )
            2 -> ScratchGameCard(
                canPlay = canPlay,
                minGross = cfg.scratchMinCoins,
                maxGross = cfg.scratchMaxCoins,
                margin = cfg.ownerMarginPercent,
                onRevealClaim = { gross, net ->
                    pendingReward = PendingReward(TaskType.SCRATCH, gross, net)
                },
            )
            else -> SpinWheelCard(
                canPlay = canPlay,
                rewards = cfg.spinRewards.ifEmpty { listOf(5L, 10L, 15L, 20L) },
                margin = cfg.ownerMarginPercent,
                onSpinWon = { gross, net ->
                    pendingReward = PendingReward(TaskType.SPIN, gross, net)
                },
            )
        }
        Spacer(Modifier.height(12.dp))
    }

    pendingReward?.let { reward ->
        RewardedAdGateDialog(
            adNetwork = cfg.adNetwork,
            rewardPreviewCoins = reward.userCoins,
            onDismissCancelled = { pendingReward = null },
            onAdCompleted = {
                pendingReward = null
                // IMMEDIATELY trigger post-ad cooldown BEFORE crediting reward
                onAdFinished()
                onClaimReward(reward.type, reward.grossCoins)
            },
        )
    }
}

@Composable
private fun CaptchaGameCard(canPlay: Boolean, rewardCoins: Long, onSolved: () -> Unit) {
    val strings = LocalStrings.current
    var code by remember { mutableStateOf(randomCaptchaCode()) }
    var input by remember { mutableStateOf("") }
    var mismatch by remember { mutableStateOf(false) }

    GlassCard(accentBorder = ElectricEmerald.copy(alpha = 0.5f)) {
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
                .height(84.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF064E3B), Color(0xFF0F172A)))),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = code.toCharArray().joinToString("  "),
                    style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = 4.sp),
                    fontWeight = FontWeight.Bold,
                    color = ElectricEmerald,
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
        OutlinedTextField(
            value = input,
            onValueChange = {
                input = it.uppercase().take(6)
                mismatch = false
            },
            label = { Text(strings.captchaPlaceholder) },
            isError = mismatch,
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("captcha_input"),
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
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("captcha_submit_btn"),
        ) {
            Text(strings.verifyAndClaim)
        }
    }
}

@Composable
private fun MathQuizCard(canPlay: Boolean, rewardCoins: Long, onSolved: () -> Unit) {
    val strings = LocalStrings.current
    var question by remember { mutableStateOf(randomMathQuestion()) }
    var wrongShake by remember { mutableStateOf(false) }

    GlassCard(accentBorder = CyberCyan.copy(alpha = 0.5f)) {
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
                .height(100.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF0C4A6E), Color(0xFF1E1B4B)))),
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
        Text(strings.answerHint, style = MaterialTheme.typography.bodyMedium, color = if (wrongShake) RoseError else MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            question.options.chunked(2).forEach { rowOpts ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowOpts.forEach { opt ->
                        OutlinedButton(
                            onClick = {
                                if (opt == question.answer) {
                                    wrongShake = false
                                    question = randomMathQuestion()
                                    onSolved()
                                } else {
                                    wrongShake = true
                                }
                            },
                            enabled = canPlay,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(50.dp).testTag("quiz_opt_$opt"),
                        ) {
                            Text(opt.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
    margin: Long,
    onRevealClaim: (Long, Long) -> Unit,
) {
    val strings = LocalStrings.current
    val safeMin = minGross.coerceAtLeast(1L)
    val safeMax = maxGross.coerceAtLeast(safeMin)
    var currentGross by remember { mutableStateOf(Random.nextLong(safeMin, safeMax + 1L)) }
    val strokes = remember { mutableStateListOf<Offset>() }
    val scratchProgress = (strokes.size / 42f).coerceIn(0f, 1f)
    val revealed = scratchProgress >= 0.5f

    GlassCard(accentBorder = AmberGold.copy(alpha = 0.55f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(strings.gameScratch, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            CoinPill("+${ProfitCalculator.calculate(safeMin, margin).userCoins}-${ProfitCalculator.calculate(safeMax, margin).userCoins}")
        }
        Spacer(Modifier.height(10.dp))
        Text(strings.scratchHint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF78350F), Color(0xFFD97706))))
                .pointerInput(canPlay, currentGross) {
                    if (canPlay) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            strokes.add(change.position)
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val netPreview = ProfitCalculator.calculate(currentGross, margin).userCoins
            Text(
                text = "+$netPreview ${strings.coinsLabel}!",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            if (!revealed) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        color = Color(0xFF64748B).copy(alpha = (1f - scratchProgress * 0.85f).coerceIn(0.15f, 1f)),
                    )
                    strokes.forEach { pt ->
                        drawCircle(color = Color(0xFFD97706).copy(alpha = 0.4f), radius = 34f, center = pt)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                val wonGross = currentGross
                val wonNet = ProfitCalculator.calculate(wonGross, margin).userCoins
                strokes.clear()
                currentGross = Random.nextLong(safeMin, safeMax + 1L)
                onRevealClaim(wonGross, wonNet)
            },
            enabled = canPlay && revealed,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("scratch_claim_btn"),
        ) {
            Text(strings.scratchRevealBtn)
        }
    }
}

@Composable
private fun SpinWheelCard(
    canPlay: Boolean,
    rewards: List<Long>,
    margin: Long,
    onSpinWon: (Long, Long) -> Unit,
) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val angle = remember { Animatable(0f) }
    var spinning by remember { mutableStateOf(false) }
    var lastDeg by remember { mutableFloatStateOf(0f) }
    val sliceColors = listOf(ElectricEmerald, CyberCyan, RoyalIndigo, AmberGold, RoseError, Color(0xFF14B8A6))

    GlassCard(accentBorder = RoyalIndigo.copy(alpha = 0.55f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(strings.gameSpin, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            CoinPill("Max +${ProfitCalculator.calculate(rewards.maxOrNull() ?: 20L, margin).userCoins}")
        }
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier.fillMaxWidth().height(230.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(210.dp)) {
                val sweep = 360f / rewards.size
                rotate(degrees = angle.value) {
                    rewards.forEachIndexed { idx, _ ->
                        drawArc(
                            color = sliceColors[idx % sliceColors.size],
                            startAngle = idx * sweep,
                            sweepAngle = sweep,
                            useCenter = true,
                            topLeft = Offset.Zero,
                            size = Size(size.width, size.height),
                        )
                    }
                }
                // Center glossy knob
                drawCircle(color = Color.White, radius = 24f)
                drawCircle(color = Color(0xFF0F172A), radius = 14f)
            }
            // Top pointer indicator
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .size(width = 16.dp, height = 22.dp)
                    .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                    .background(AmberGold),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = rewards.joinToString(" • ") { "${ProfitCalculator.calculate(it, margin).userCoins}" },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                if (spinning || !canPlay) return@Button
                spinning = true
                val winIdx = Random.nextInt(rewards.size)
                val target = lastDeg + 1440f + Random.nextInt(40, 320).toFloat()
                scope.launch {
                    angle.animateTo(
                        targetValue = target,
                        animationSpec = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
                    )
                    lastDeg = target % 360f
                    spinning = false
                    val gross = rewards[winIdx]
                    val net = ProfitCalculator.calculate(gross, margin).userCoins
                    onSpinWon(gross, net)
                }
            },
            enabled = canPlay && !spinning,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("spin_now_btn"),
        ) {
            Text(if (spinning) strings.spinning else strings.spinBtn)
        }
    }
}
