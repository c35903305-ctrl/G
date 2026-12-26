package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.core.LeafLevel
import com.example.core.LeafLevelProgress
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Progressive custom Canvas badge for Leaf Rewards' 10-level Leaf system.
 * Higher levels gain richer metallic rims, radial rays, sparkles, diamond rings, and a royal crown.
 */
@Composable
fun LeafLevelBadge(
    level: LeafLevel,
    size: Dp = 56.dp,
    unlocked: Boolean = true,
    showLevelPill: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f + if (level.prestigeTier >= 10) h * 0.04f else 0f
            val r = minOf(w, h) * (if (level.prestigeTier >= 10) 0.34f else 0.37f)
            val tier = level.prestigeTier

            val primary = if (unlocked) level.primaryColor else Color(0xFF5A6360)
            val secondary = if (unlocked) level.secondaryColor else Color(0xFF333937)
            val rim = if (unlocked) level.rimColor else Color(0xFF8C9692)
            val glow = if (unlocked) level.glowColor else Color.Transparent

            // Outer ambient glow halo (tier 3+)
            if (unlocked && tier >= 3) {
                val haloAlpha = (0.14f + (tier - 2) * 0.045f).coerceAtMost(0.52f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glow.copy(alpha = haloAlpha), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = r * 1.48f,
                    ),
                    radius = r * 1.48f,
                    center = Offset(cx, cy),
                )
            }

            // Radiant sunburst rays (tier 7+)
            if (unlocked && tier >= 7) {
                val rayCount = if (tier >= 9) 12 else 8
                for (i in 0 until rayCount) {
                    val angle = (2.0 * PI * i) / rayCount - PI / 2.0
                    val inner = r * 1.04f
                    val outer = r * (if (i % 2 == 0) 1.32f else 1.20f)
                    drawLine(
                        color = rim.copy(alpha = if (i % 2 == 0) 0.75f else 0.45f),
                        start = Offset(cx + cos(angle).toFloat() * inner, cy + sin(angle).toFloat() * inner),
                        end = Offset(cx + cos(angle).toFloat() * outer, cy + sin(angle).toFloat() * outer),
                        strokeWidth = (w * 0.025f).coerceAtLeast(1.2f),
                        cap = StrokeCap.Round,
                    )
                }
            }

            // Outer polygon / medallion body
            val sides = when {
                tier >= 9 -> 10
                tier >= 7 -> 8
                tier >= 5 -> 6
                else -> 0 // Smooth circle for Lv 1-4
            }
            if (sides == 0) {
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(primary, secondary),
                        start = Offset(cx - r, cy - r),
                        end = Offset(cx + r, cy + r),
                    ),
                    radius = r,
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = rim,
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = (w * (0.045f + tier * 0.004f)).coerceAtLeast(1.5f)),
                )
            } else {
                val bodyPath = polygonPath(cx, cy, r * 1.02f, sides)
                drawPath(
                    path = bodyPath,
                    brush = Brush.linearGradient(
                        colors = listOf(primary, secondary),
                        start = Offset(cx - r, cy - r),
                        end = Offset(cx + r, cy + r),
                    ),
                )
                drawPath(
                    path = bodyPath,
                    color = rim,
                    style = Stroke(
                        width = (w * (0.05f + tier * 0.003f)).coerceAtLeast(1.8f),
                        join = StrokeJoin.Round,
                    ),
                )
            }

            // Secondary inner engraved ring (tier 4+)
            if (tier >= 4) {
                drawCircle(
                    color = rim.copy(alpha = if (unlocked) 0.55f else 0.3f),
                    radius = r * 0.80f,
                    center = Offset(cx, cy),
                    style = Stroke(width = (w * 0.022f).coerceAtLeast(1f)),
                )
            }

            // Glossy top sheen highlight
            if (unlocked) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(cx - r * 0.28f, cy - r * 0.34f),
                        radius = r * 0.65f,
                    ),
                    radius = r * 0.72f,
                    center = Offset(cx, cy),
                )
            }

            // Cute stylized Leaf emblem centered inside badge
            drawEmblemLeaf(cx = cx, cy = cy + r * 0.05f, leafRadius = r * 0.54f, tint = rim, unlocked = unlocked)

            // Side sparkle stars (tier 6+)
            if (unlocked && tier >= 6) {
                val sparkR = w * 0.06f
                drawSparkle(Offset(cx - r * 0.98f, cy - r * 0.52f), sparkR, rim)
                drawSparkle(Offset(cx + r * 0.98f, cy - r * 0.52f), sparkR, rim)
            }
            if (unlocked && tier >= 9) {
                val sparkR = w * 0.055f
                drawSparkle(Offset(cx - r * 0.88f, cy + r * 0.78f), sparkR, Color.White.copy(alpha = 0.92f))
                drawSparkle(Offset(cx + r * 0.88f, cy + r * 0.78f), sparkR, Color.White.copy(alpha = 0.92f))
            }

            // Royal Crown for Level 10 (মুকুট পাতা)
            if (unlocked && tier >= 10) {
                val crownW = r * 0.95f
                val crownH = r * 0.44f
                val baseY = cy - r * 0.96f
                val crown = Path().apply {
                    moveTo(cx - crownW * 0.5f, baseY)
                    lineTo(cx - crownW * 0.58f, baseY - crownH * 0.85f)
                    lineTo(cx - crownW * 0.22f, baseY - crownH * 0.36f)
                    lineTo(cx, baseY - crownH * 1.12f)
                    lineTo(cx + crownW * 0.22f, baseY - crownH * 0.36f)
                    lineTo(cx + crownW * 0.58f, baseY - crownH * 0.85f)
                    lineTo(cx + crownW * 0.5f, baseY)
                    close()
                }
                drawPath(
                    path = crown,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFFF5BA), Color(0xFFFFC83D)),
                    ),
                )
                drawPath(
                    path = crown,
                    color = Color(0xFF9C6005),
                    style = Stroke(width = (w * 0.018f).coerceAtLeast(1f), join = StrokeJoin.Round),
                )
            }
        }
        // Subtle tiny level number pill at the bottom
        if (showLevelPill) {
            Surface(
                shape = CircleShape,
                color = if (unlocked) level.secondaryColor else Color(0xFF3E4543),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 0.dp),
            ) {
                Text(
                    text = "L${level.level}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (unlocked) level.rimColor else Color(0xFFAEB5B2),
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
    }
}

private fun polygonPath(cx: Float, cy: Float, radius: Float, sides: Int): Path {
    return Path().apply {
        for (i in 0 until sides) {
            val angle = (2.0 * PI * i) / sides - PI / 2.0
            val x = cx + cos(angle).toFloat() * radius
            val y = cy + sin(angle).toFloat() * radius
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

private fun DrawScope.drawEmblemLeaf(
    cx: Float,
    cy: Float,
    leafRadius: Float,
    tint: Color,
    unlocked: Boolean,
) {
    val path = Path().apply {
        moveTo(cx, cy - leafRadius * 0.96f)
        cubicTo(
            cx + leafRadius * 0.98f, cy - leafRadius * 0.45f,
            cx + leafRadius * 0.92f, cy + leafRadius * 0.72f,
            cx, cy + leafRadius * 0.88f,
        )
        cubicTo(
            cx - leafRadius * 0.92f, cy + leafRadius * 0.72f,
            cx - leafRadius * 0.98f, cy - leafRadius * 0.45f,
            cx, cy - leafRadius * 0.96f,
        )
        close()
    }
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = if (unlocked) {
                listOf(Color.White.copy(alpha = 0.96f), tint)
            } else {
                listOf(Color(0xFFB5BCBA), Color(0xFF7D8582))
            }
        ),
    )
    // Center vein
    drawLine(
        color = Color(0xFF103B2A).copy(alpha = if (unlocked) 0.45f else 0.35f),
        start = Offset(cx, cy - leafRadius * 0.62f),
        end = Offset(cx, cy + leafRadius * 0.95f),
        strokeWidth = (leafRadius * 0.11f).coerceAtLeast(1.2f),
        cap = StrokeCap.Round,
    )
    // Subtle angled side veins
    drawLine(
        color = Color(0xFF103B2A).copy(alpha = 0.30f),
        start = Offset(cx, cy - leafRadius * 0.1f),
        end = Offset(cx - leafRadius * 0.38f, cy - leafRadius * 0.35f),
        strokeWidth = (leafRadius * 0.08f).coerceAtLeast(1f),
        cap = StrokeCap.Round,
    )
    drawLine(
        color = Color(0xFF103B2A).copy(alpha = 0.30f),
        start = Offset(cx, cy + leafRadius * 0.18f),
        end = Offset(cx + leafRadius * 0.38f, cy - leafRadius * 0.08f),
        strokeWidth = (leafRadius * 0.08f).coerceAtLeast(1f),
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    val p = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(p, color = color)
}

@Composable
fun LeafLevelChip(
    progress: LeafLevelProgress,
    isBengali: Boolean,
    modifier: Modifier = Modifier,
) {
    val level = progress.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = level.secondaryColor.copy(alpha = 0.88f),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            LeafLevelBadge(level = level, size = 26.dp, showLevelPill = false)
            Column {
                Text(
                    text = "Lv ${level.level} • ${level.displayName(isBengali)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = level.rimColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun LeafLevelProgressBar(
    progress: LeafLevelProgress,
    isBengali: Boolean,
    onDarkBackground: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val current = progress.current
    val next = progress.next
    val textColor = if (onDarkBackground) Color.White.copy(alpha = 0.90f) else MaterialTheme.colorScheme.onSurface
    val mutedColor = if (onDarkBackground) Color.White.copy(alpha = 0.68f) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Lv ${current.level} • ${current.displayName(isBengali)}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (next != null) {
                    if (isBengali) {
                        "পরবর্তী: ${AppConstants.formatCoins(progress.leavesToNext)} পাতা"
                    } else {
                        "${AppConstants.formatCoins(progress.leavesToNext)} to Lv ${next.level}"
                    }
                } else {
                    if (isBengali) "সর্বোচ্চ লেভেল!" else "MAX LEVEL"
                },
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress.progress.coerceIn(0f, 1f) },
            color = current.rimColor,
            trackColor = if (onDarkBackground) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape),
        )
    }
}
