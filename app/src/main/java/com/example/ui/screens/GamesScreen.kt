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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppConstants
import com.example.core.ProfitCalculator
import com.example.data.model.AppConfig
import com.example.data.model.TaskType
import com.example.data.model.UserProfile
import com.example.ui.components.CoinPill
import com.example.ui.components.RewardedAdGateDialog
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberLight
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MintSoft
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.random.Random

private data class PendingReward(val taskType: TaskType, val refId: String, val grossCoins: Int)

@Composable
fun GamesScreen(
    user: UserProfile?,
    config: AppConfig,
    initialTab: TaskType,
    isBusy: Boolean,
    isOwner: Boolean,
    onClaimReward: (TaskType, String, Int, Boolean) -> Unit,
) {
    val gameTabs = listOf(TaskType.CAPTCHA, TaskType.QUIZ, TaskType.SCRATCH, TaskType.SPIN)
    var selectedTab by remember(initialTab) {
        mutableStateOf(if (initialTab in gameTabs) initialTab else TaskType.CAPTCHA)
    }
    var pendingReward by remember { mutableStateOf<PendingReward?>(null) }

    val today = AppConstants.todayIso()
    val todayTasks = if (user?.todayDate == today) user.todayTasks else 0
    val limitReached = todayTasks >= config.dailyTaskLimit
    val blocked = (config.maintenance && !isOwner) || (user?.banned == true) || limitReached

    pendingReward?.let { reward ->
        val split = ProfitCalculator.computeSplit(reward.grossCoins, config.ownerMarginPercent)
        RewardedAdGateDialog(
            adNetwork = config.resolvedAdNetwork(),
            rewardCoins = split.userCoins,
            unitId = config.adRewardedUnitId,
            onCompleted = {
                onClaimReward(reward.taskType, reward.refId, reward.grossCoins, true)
                pendingReward = null
            },
            onDismiss = { pendingReward = null },
        )
    }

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
                        text = "গেমস ও টাস্ক",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "প্রতিটি গেম শেষে অ্যাড সম্পন্ন হলে কয়েন যুক্ত হবে",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusBadge(
                    text = config.resolvedAdNetwork().label,
                    containerColor = AmberLight,
                    contentColor = AmberDeep,
                )
            }
        }

        // Daily limit bar
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (limitReached) "আজকের লিমিট শেষ হয়েছে" else "আজকের প্রোগ্রেস (কুলডাউন: ${config.cooldownSeconds}s)",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (limitReached) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "$todayTasks / ${config.dailyTaskLimit}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (todayTasks.toFloat() / config.dailyTaskLimit.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(7.dp)),
                    )
                }
            }
        }

        // Game switcher chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                gameTabs.forEach { tab ->
                    val label = when (tab) {
                        TaskType.CAPTCHA -> "ক্যাপচা"
                        TaskType.QUIZ -> "কুইজ"
                        TaskType.SCRATCH -> "স্ক্র্যাচ"
                        TaskType.SPIN -> "স্পিন"
                        else -> tab.label
                    }
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            when (selectedTab) {
                TaskType.CAPTCHA -> CaptchaCard(
                    config = config,
                    enabled = !blocked && !isBusy,
                    onSolved = { code ->
                        pendingReward = PendingReward(TaskType.CAPTCHA, "cap_${code}_${System.currentTimeMillis()}", config.captchaCoins)
                    },
                )
                TaskType.QUIZ -> MathQuizCard(
                    config = config,
                    enabled = !blocked && !isBusy,
                    onSolved = { token ->
                        pendingReward = PendingReward(TaskType.QUIZ, "quiz_$token", config.quizCoins)
                    },
                )
                TaskType.SCRATCH -> ScratchCardGame(
                    config = config,
                    enabled = !blocked && !isBusy,
                    onRevealed = { gross ->
                        pendingReward = PendingReward(TaskType.SCRATCH, "scr_${System.currentTimeMillis()}", gross)
                    },
                )
                else -> SpinWheelGame(
                    config = config,
                    enabled = !blocked && !isBusy,
                    onWon = { gross ->
                        pendingReward = PendingReward(TaskType.SPIN, "spin_${System.currentTimeMillis()}", gross)
                    },
                )
            }
        }
        item { Spacer(Modifier.height(10.dp)) }
    }
}

@Composable
private fun CaptchaCard(
    config: AppConfig,
    enabled: Boolean,
    onSolved: (String) -> Unit,
) {
    fun generateCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }

    var code by remember { mutableStateOf(generateCode()) }
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val userReward = ProfitCalculator.computeSplit(config.captchaCoins, config.ownerMarginPercent).userCoins

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Pin, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("ক্যাপচা টাইপিং", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                CoinPill(coins = userReward.toLong(), prefix = "+")
            }
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(MintSoft, AmberLight))),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    for (i in 0..6) {
                        drawLine(
                            color = EmeraldDeep.copy(alpha = 0.16f),
                            start = Offset(0f, (i * size.height / 6f)),
                            end = Offset(size.width, size.height - (i * size.height / 7f)),
                            strokeWidth = 3f,
                        )
                    }
                }
                Text(
                    text = code.toCharArray().joinToString("  "),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontStyle = FontStyle.Italic,
                    color = EmeraldDeep,
                    letterSpacing = 2.sp,
                )
                IconButton(
                    onClick = {
                        code = generateCode()
                        input = ""
                        error = null
                    },
                    modifier = Modifier.align(Alignment.TopEnd),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "নতুন ক্যাপচা", tint = EmeraldDeep)
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = input,
                onValueChange = {
                    input = it.uppercase().take(6)
                    error = null
                },
                label = { Text("উপরের ৬ অক্ষরের কোডটি লিখুন") },
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("captcha_input"),
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (input.trim().equals(code, ignoreCase = true)) {
                        val solved = code
                        code = generateCode()
                        input = ""
                        error = null
                        onSolved(solved)
                    } else {
                        error = "কোড মেলেনি! আবার সঠিকভাবে লিখুন।"
                    }
                },
                enabled = enabled && input.length == 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("captcha_submit_button"),
            ) {
                Text("যাচাই করে কয়েন নিন")
            }
        }
    }
}

@Composable
private fun MathQuizCard(
    config: AppConfig,
    enabled: Boolean,
    onSolved: (String) -> Unit,
) {
    fun nextProblem(): Triple<Int, Int, String> {
        val ops = listOf("+", "-", "×")
        val op = ops[Random.nextInt(ops.size)]
        val a = Random.nextInt(5, 30)
        val b = if (op == "×") Random.nextInt(2, 10) else Random.nextInt(2, 20)
        return if (op == "-" && b > a) Triple(b, a, op) else Triple(a, b, op)
    }

    var problem by remember { mutableStateOf(nextProblem()) }
    var answerInput by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val userReward = ProfitCalculator.computeSplit(config.quizCoins, config.ownerMarginPercent).userCoins

    val expectedAnswer = when (problem.third) {
        "+" -> problem.first + problem.second
        "-" -> problem.first - problem.second
        else -> problem.first * problem.second
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Quiz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("ম্যাথ কুইজ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                CoinPill(coins = userReward.toLong(), prefix = "+")
            }
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${problem.first}  ${problem.third}  ${problem.second}  =  ?",
                    style = MaterialTheme.typography.displaySmall,
                    color = EmeraldDeep,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = answerInput,
                onValueChange = {
                    answerInput = it.filter { ch -> ch.isDigit() || ch == '-' }.take(6)
                    error = null
                },
                label = { Text("সঠিক উত্তর লিখুন") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quiz_input"),
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        problem = nextProblem()
                        answerInput = ""
                        error = null
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("নতুন প্রশ্ন")
                }
                Button(
                    onClick = {
                        if (answerInput.toIntOrNull() == expectedAnswer) {
                            problem = nextProblem()
                            answerInput = ""
                            error = null
                            onSolved("${System.currentTimeMillis()}")
                        } else {
                            error = "ভুল উত্তর! আবার হিসাব করে চেষ্টা করুন।"
                        }
                    },
                    enabled = enabled && answerInput.isNotBlank(),
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("quiz_submit_button"),
                ) {
                    Text("উত্তর জমা দিন")
                }
            }
        }
    }
}

@Composable
private fun ScratchCardGame(
    config: AppConfig,
    enabled: Boolean,
    onRevealed: (Int) -> Unit,
) {
    fun drawPrize(): Int {
        val min = config.scratchMinCoins.coerceAtLeast(1)
        val max = config.scratchMaxCoins.coerceAtLeast(min)
        return Random.nextInt(min, max + 1)
    }

    var prizeGross by remember(config.scratchMinCoins, config.scratchMaxCoins) { mutableIntStateOf(drawPrize()) }
    var strokesCount by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }
    val dragPoints = remember { mutableStateListOf<Offset>() }
    val userPreview = ProfitCalculator.computeSplit(prizeGross, config.ownerMarginPercent).userCoins

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Style, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("স্ক্র্যাচ কার্ড", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                val maxUser = ProfitCalculator.computeSplit(config.scratchMaxCoins, config.ownerMarginPercent).userCoins
                CoinPill(coins = maxUser.toLong(), prefix = "≤")
            }
            Spacer(Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(AmberLight, MintSoft)))
                    .pointerInput(enabled, revealed) {
                        if (!enabled || revealed) return@pointerInput
                        detectDragGestures { change, _ ->
                            change.consume()
                            dragPoints.add(change.position)
                            strokesCount += 1
                            if (strokesCount >= 22) {
                                revealed = true
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (revealed) "+$userPreview Coins!" else "???",
                        style = MaterialTheme.typography.displaySmall,
                        color = EmeraldDeep,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (revealed) "অভিনন্দন! অ্যাড দেখে ক্লেইম করুন" else "ঘষে কয়েন দেখুন",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldDeep,
                    )
                }

                if (!revealed) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawRect(color = Color(0xFF94A3B8))
                        dragPoints.forEach { pt ->
                            drawCircle(
                                color = AmberLight.copy(alpha = 0.85f),
                                radius = 44f,
                                center = pt,
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.4f))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "আঙুল দিয়ে ঘষুন (${((strokesCount / 22f) * 100).toInt().coerceAtMost(100)}%)",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        prizeGross = drawPrize()
                        dragPoints.clear()
                        strokesCount = 0
                        revealed = false
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("নতুন কার্ড")
                }
                Button(
                    onClick = {
                        val won = prizeGross
                        prizeGross = drawPrize()
                        dragPoints.clear()
                        strokesCount = 0
                        revealed = false
                        onRevealed(won)
                    },
                    enabled = enabled && revealed,
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("scratch_claim_button"),
                ) {
                    Text("কয়েন নিন")
                }
            }
        }
    }
}

@Composable
private fun SpinWheelGame(
    config: AppConfig,
    enabled: Boolean,
    onWon: (Int) -> Unit,
) {
    val rewards = remember(config.spinRewards) {
        config.spinRewards.ifEmpty { listOf(2L, 5L, 8L, 10L, 15L, 20L) }
    }
    val rotation = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var spinning by remember { mutableStateOf(false) }
    var lastPrize by remember { mutableStateOf<Int?>(null) }

    val sliceColors = listOf(
        EmeraldPrimary, AmberGold, Color(0xFF0F766E),
        Color(0xFFD97706), Color(0xFF059669), Color(0xFFB45309),
    )

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Casino, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("লাকি স্পিন হুইল", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                val maxUser = ProfitCalculator.computeSplit(rewards.maxOrNull()?.toInt() ?: 20, config.ownerMarginPercent).userCoins
                CoinPill(coins = maxUser.toLong(), prefix = "≤")
            }
            Spacer(Modifier.height(16.dp))

            Box(modifier = Modifier.size(210.dp), contentAlignment = Alignment.TopCenter) {
                Canvas(
                    modifier = Modifier
                        .size(200.dp)
                        .align(Alignment.Center),
                ) {
                    val sweep = 360f / rewards.size
                    rotate(rotation.value) {
                        rewards.forEachIndexed { idx, _ ->
                            drawArc(
                                color = sliceColors[idx % sliceColors.size],
                                startAngle = idx * sweep - 90f,
                                sweepAngle = sweep,
                                useCenter = true,
                                size = Size(size.width, size.height),
                            )
                            drawArc(
                                color = Color.White,
                                startAngle = idx * sweep - 90f,
                                sweepAngle = sweep,
                                useCenter = true,
                                style = Stroke(width = 4f),
                                size = Size(size.width, size.height),
                            )
                        }
                        drawCircle(color = Color.White, radius = 24f)
                        drawCircle(color = AmberGold, radius = 14f)
                    }
                }
                // Top pointer triangle
                Canvas(modifier = Modifier.size(26.dp)) {
                    val path = Path().apply {
                        moveTo(size.width / 2f, size.height)
                        lineTo(0f, 0f)
                        lineTo(size.width, 0f)
                        close()
                    }
                    drawPath(path = path, color = EmeraldDeep)
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = lastPrize?.let {
                    val userC = ProfitCalculator.computeSplit(it, config.ownerMarginPercent).userCoins
                    "জিতেছেন: +$userC কয়েন!"
                } ?: "স্পিন ঘুরিয়ে রিওয়ার্ড জিতুন",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    spinning = true
                    val targetIdx = Random.nextInt(rewards.size)
                    val sweep = 360f / rewards.size
                    val extraTurns = 360f * 5f
                    val desiredAngle = 360f - (targetIdx * sweep + sweep / 2f)
                    val currentMod = ((rotation.value % 360f) + 360f) % 360f
                    val delta = extraTurns + abs(desiredAngle - currentMod)
                    scope.launch {
                        rotation.animateTo(
                            targetValue = rotation.value + delta,
                            animationSpec = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
                        )
                        val prizeGross = rewards[targetIdx].toInt().coerceAtLeast(1)
                        lastPrize = prizeGross
                        spinning = false
                        onWon(prizeGross)
                    }
                },
                enabled = enabled && !spinning,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("spin_wheel_button"),
            ) {
                Text(if (spinning) "ঘুরছে..." else "স্পিন ঘোরান")
            }
        }
    }
}
