package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppConstants
import com.example.core.ProfitCalculator
import com.example.data.model.ReferralReward
import com.example.data.model.TaskLog
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private data class DailyBucket(
    val dayKey: String,
    val label: String,
    val leaves: Long,
    val tasks: Int,
)

/**
 * App-themed toggleable earnings spline chart designed to live INSIDE the Dashboard hero card.
 * - Matches Leaf Rewards' emerald-mint palette
 * - Toggle between "7 days" and "30 days" (48dp touch targets)
 * - Tap anywhere along the spline to inspect that day's leaves, USD estimate, and task count
 */
@Composable
fun EmbeddedEarningsChart(
    taskLogs: List<TaskLog>,
    referralRewards: List<ReferralReward> = emptyList(),
    coinsPerUsd: Long,
    isBengali: Boolean,
    fullBleed: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var selectedRange by remember { mutableIntStateOf(7) } // Default 7d, toggleable to 30d
    var inspectedIndex by remember(selectedRange) { mutableStateOf<Int?>(null) }

    val buckets = remember(taskLogs, referralRewards, selectedRange) {
        buildDailyBuckets(taskLogs, referralRewards, selectedRange)
    }

    val totalLeaves = remember(buckets) { buckets.sumOf { it.leaves } }
    val totalTasks = remember(buckets) { buckets.sumOf { it.tasks } }
    val totalUsd = remember(totalLeaves, coinsPerUsd) {
        ProfitCalculator.coinsToUsd(totalLeaves, coinsPerUsd)
    }

    val inspectedBucket = inspectedIndex?.let { buckets.getOrNull(it) }
    val displayUsd = if (inspectedBucket != null) {
        ProfitCalculator.coinsToUsd(inspectedBucket.leaves, coinsPerUsd)
    } else {
        totalUsd
    }
    val displayTasks = inspectedBucket?.tasks ?: totalTasks
    val displayLeaves = inspectedBucket?.leaves ?: totalLeaves
    val headerLabel = when {
        inspectedBucket != null -> inspectedBucket.label.uppercase(Locale.US)
        selectedRange == 7 -> if (isBengali) "গত ৭ দিন" else "LAST 7 DAYS"
        else -> if (isBengali) "গত ৩০ দিন" else "LAST 30 DAYS"
    }

    val glowMint = Color(0xFF7FE0B6)
    val glowBright = Color(0xFFD5F9E8)
    val containerTint = if (fullBleed) Color.Black.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f)
    val borderTint = Color.White.copy(alpha = 0.14f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (fullBleed) {
                    Modifier.background(containerTint).padding(top = 12.dp, bottom = 2.dp)
                } else {
                    Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(containerTint)
                        .border(1.dp, borderTint, RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                }
            )
            .testTag("home_earnings_chart_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fullBleed) Modifier.padding(horizontal = 18.dp) else Modifier),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = headerLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "+$${String.format(Locale.US, "%.2f", displayUsd)}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                    )
                    Text(
                        text = if (isBengali) "• $displayTasks টাস্ক" else "• $displayTasks tasks",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.75f),
                        modifier = Modifier.padding(bottom = 2.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    LeafTokenIcon(size = 12.dp)
                    Text(
                        text = "${AppConstants.formatCoins(displayLeaves)} ${if (isBengali) "পাতা" else "leaves"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = glowMint,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            // Segmented "7d" | "30d" toggle matching app emerald-mint theme
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.22f),
                modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp)),
            ) {
                Row(modifier = Modifier.padding(2.dp)) {
                    HeroRangeTogglePill(
                        label = if (isBengali) "৭ দিন" else "7d",
                        selected = selectedRange == 7,
                        onClick = {
                            selectedRange = 7
                            inspectedIndex = null
                        },
                        testTag = "chart_toggle_7d",
                    )
                    HeroRangeTogglePill(
                        label = if (isBengali) "৩০ দিন" else "30d",
                        selected = selectedRange == 30,
                        onClick = {
                            selectedRange = 30
                            inspectedIndex = null
                        },
                        testTag = "chart_toggle_30d",
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .pointerInput(buckets) {
                    detectTapGestures { offset ->
                        if (buckets.size > 1 && size.width > 0) {
                            val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val idx = (frac * buckets.lastIndex).roundToInt().coerceIn(0, buckets.lastIndex)
                            inspectedIndex = if (inspectedIndex == idx) null else idx
                        }
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            val topPad = 10.dp.toPx()
            val bottomPad = 8.dp.toPx()
            val chartH = (h - topPad - bottomPad).coerceAtLeast(10f)
            val endPad = if (fullBleed) 12.dp.toPx() else 8.dp.toPx()
            val drawW = (w - endPad).coerceAtLeast(10f)

            // Subtle dot-matrix grid
            val cols = 9
            val rows = 3
            for (r in 0..rows) {
                val y = topPad + (chartH * r / rows)
                for (c in 0..cols) {
                    val x = drawW * c / cols
                    drawCircle(
                        color = Color.White.copy(alpha = 0.12f),
                        radius = 1.4.dp.toPx(),
                        center = Offset(x, y),
                    )
                }
            }

            if (buckets.isEmpty()) return@Canvas
            val maxVal = buckets.maxOf { it.leaves }.coerceAtLeast(1L).toFloat()
            val hasData = buckets.any { it.leaves > 0L }

            val points = buckets.mapIndexed { idx, bucket ->
                val x = if (buckets.size == 1) drawW else (drawW * idx / buckets.lastIndex)
                val norm = if (hasData) (bucket.leaves.toFloat() / maxVal) else 0f
                val y = topPad + chartH - (norm * chartH)
                Offset(x, y)
            }

            val linePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 0 until points.lastIndex) {
                    val p0 = points[i]
                    val p1 = points[i + 1]
                    val midX = (p0.x + p1.x) / 2f
                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }
            }

            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(points.last().x, h)
                lineTo(points.first().x, h)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        glowMint.copy(alpha = 0.34f),
                        glowMint.copy(alpha = 0.08f),
                        Color.Transparent,
                    ),
                    startY = topPad,
                    endY = h,
                ),
            )

            // Multi-layer glowing emerald-mint stroke
            drawPath(
                path = linePath,
                color = glowMint.copy(alpha = 0.24f),
                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                path = linePath,
                brush = Brush.horizontalGradient(
                    colors = listOf(glowMint, glowBright),
                ),
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            val activeIdx = inspectedIndex?.coerceIn(0, points.lastIndex) ?: points.lastIndex
            val activePt = points[activeIdx]

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowMint.copy(alpha = 0.65f), Color.Transparent),
                    center = activePt,
                    radius = 13.dp.toPx(),
                ),
                radius = 13.dp.toPx(),
                center = activePt,
            )
            drawCircle(
                color = Color.White,
                radius = 4.2.dp.toPx(),
                center = activePt,
            )
        }
    }
}

@Composable
private fun HeroRangeTogglePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) Color(0xFF7FE0B6) else Color.Transparent,
        label = "chart_toggle_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Color(0xFF0A3928) else Color.White.copy(alpha = 0.85f),
        label = "chart_toggle_fg",
    )
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(11.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
        )
    }
}

private fun buildDailyBuckets(
    taskLogs: List<TaskLog>,
    referralRewards: List<ReferralReward>,
    days: Int,
): List<DailyBucket> {
    val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val labelFmt = SimpleDateFormat("dd MMM", Locale.getDefault())
    val byDayLeaves = mutableMapOf<String, Long>()
    val byDayTasks = mutableMapOf<String, Int>()

    taskLogs.forEach { log ->
        val dt = log.createdAt?.toDate() ?: return@forEach
        val key = keyFmt.format(dt)
        byDayLeaves[key] = (byDayLeaves[key] ?: 0L) + log.userCoins
        byDayTasks[key] = (byDayTasks[key] ?: 0) + 1
    }

    referralRewards.forEach { ref ->
        if (!ref.claimed || ref.rewardCoins <= 0L) return@forEach
        val dt = ref.createdAt?.toDate() ?: return@forEach
        val key = keyFmt.format(dt)
        byDayLeaves[key] = (byDayLeaves[key] ?: 0L) + ref.rewardCoins
        byDayTasks[key] = (byDayTasks[key] ?: 0) + 1
    }

    val cal = Calendar.getInstance()
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)

    val result = ArrayList<DailyBucket>(days)
    for (offset in (days - 1) downTo 0) {
        val c = cal.clone() as Calendar
        c.add(Calendar.DAY_OF_YEAR, -offset)
        val key = keyFmt.format(c.time)
        result.add(
            DailyBucket(
                dayKey = key,
                label = labelFmt.format(c.time),
                leaves = byDayLeaves[key] ?: 0L,
                tasks = byDayTasks[key] ?: 0,
            )
        )
    }
    return result
}
