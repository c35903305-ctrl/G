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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppConstants
import com.example.core.ProfitCalculator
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
 * Sleek glowing earnings spline chart matching the obsidian dot-grid screenshot:
 * - Toggle between "7 days" and "30 days"
 * - Shows total USD equivalent + task count + Leaves earned
 * - Glowing smooth bezier stroke, soft vertical area gradient, bright endpoint dot
 * - Tap anywhere along the graph to inspect that day's earnings
 */
@Composable
fun EarningsChartCard(
    taskLogs: List<TaskLog>,
    coinsPerUsd: Long,
    isBengali: Boolean,
    modifier: Modifier = Modifier,
) {
    var selectedRange by remember { mutableIntStateOf(30) } // 7 or 30 days
    var inspectedIndex by remember(selectedRange) { mutableStateOf<Int?>(null) }

    val buckets = remember(taskLogs, selectedRange) {
        buildDailyBuckets(taskLogs, selectedRange)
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

    val cardBg = Brush.verticalGradient(
        colors = listOf(Color(0xFF131117), Color(0xFF0E0C10), Color(0xFF1A1012)),
    )
    val glowStroke = Color(0xFFFF8F5C)
    val glowCore = Color(0xFFFFC19A)
    val borderStroke = Color.White.copy(alpha = 0.08f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(24.dp), spotColor = Color(0xFF2B120C).copy(alpha = 0.5f))
            .clip(RoundedCornerShape(24.dp))
            .background(cardBg)
            .border(1.dp, borderStroke, RoundedCornerShape(24.dp))
            .testTag("home_earnings_chart_card"),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headerLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.4.sp,
                        color = Color(0xFFA0A0A8),
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "+$${String.format(Locale.US, "%.2f", displayUsd)}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                        )
                        Text(
                            text = if (isBengali) "$displayTasks টাস্ক" else "$displayTasks tasks",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF9F9FA8),
                            modifier = Modifier.padding(bottom = 3.dp),
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        LeafTokenIcon(size = 13.dp)
                        Text(
                            text = "${AppConstants.formatCoins(displayLeaves)} ${if (isBengali) "পাতা" else "leaves"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFC19A),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                // Segmented "7 days" | "30 days" pill matching screenshot
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF212026),
                    modifier = Modifier
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)),
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        RangeTogglePill(
                            label = if (isBengali) "৭ দিন" else "7 days",
                            selected = selectedRange == 7,
                            onClick = {
                                selectedRange = 7
                                inspectedIndex = null
                            },
                            testTag = "chart_toggle_7d",
                        )
                        RangeTogglePill(
                            label = if (isBengali) "৩০ দিন" else "30 days",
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

            Spacer(Modifier.height(14.dp))

            // Glowing Smooth Spline Chart over subtle dot-grid background
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .pointerInput(buckets) {
                        detectTapGestures { offset ->
                            if (buckets.size > 1 && size.width > 0) {
                                val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                val idx = (frac * (buckets.lastIndex)).roundToInt().coerceIn(0, buckets.lastIndex)
                                inspectedIndex = if (inspectedIndex == idx) null else idx
                            }
                        }
                    },
            ) {
                val w = size.width
                val h = size.height
                val topPad = 14.dp.toPx()
                val bottomPad = 10.dp.toPx()
                val chartH = (h - topPad - bottomPad).coerceAtLeast(10f)
                val endPad = 10.dp.toPx()
                val drawW = (w - endPad).coerceAtLeast(10f)

                // Subtle dot-matrix grid matching screenshot
                val cols = 10
                val rows = 4
                for (r in 0..rows) {
                    val y = topPad + (chartH * r / rows)
                    for (c in 0..cols) {
                        val x = (drawW * c / cols)
                        drawCircle(
                            color = Color.White.copy(alpha = 0.08f),
                            radius = 1.6.dp.toPx(),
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

                // Build smooth cubic-bezier path
                val linePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 0 until points.lastIndex) {
                        val p0 = points[i]
                        val p1 = points[i + 1]
                        val midX = (p0.x + p1.x) / 2f
                        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                    }
                }

                // Soft translucent area fill beneath spline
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
                            glowStroke.copy(alpha = 0.24f),
                            glowStroke.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                        startY = topPad,
                        endY = h,
                    ),
                )

                // Multi-layer glowing stroke
                drawPath(
                    path = linePath,
                    color = glowStroke.copy(alpha = 0.20f),
                    style = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawPath(
                    path = linePath,
                    color = glowStroke.copy(alpha = 0.45f),
                    style = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawPath(
                    path = linePath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(glowStroke, Color(0xFFFFA575), glowCore),
                    ),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )

                // Highlight inspected point OR rightmost latest point
                val activeIdx = inspectedIndex?.coerceIn(0, points.lastIndex) ?: points.lastIndex
                val activePt = points[activeIdx]

                // Soft glow halo around active dot
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowStroke.copy(alpha = 0.55f), Color.Transparent),
                        center = activePt,
                        radius = 15.dp.toPx(),
                    ),
                    radius = 15.dp.toPx(),
                    center = activePt,
                )
                drawCircle(
                    color = Color(0xFFFF8F5C).copy(alpha = 0.35f),
                    radius = 9.dp.toPx(),
                    center = activePt,
                )
                drawCircle(
                    color = Color.White,
                    radius = 4.6.dp.toPx(),
                    center = activePt,
                )
            }
        }
    }
}

@Composable
private fun RangeTogglePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) Color(0xFF434149) else Color.Transparent,
        label = "chart_toggle_bg",
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(11.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else Color(0xFFA0A0A8),
            maxLines = 1,
        )
    }
}

private fun buildDailyBuckets(taskLogs: List<TaskLog>, days: Int): List<DailyBucket> {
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
