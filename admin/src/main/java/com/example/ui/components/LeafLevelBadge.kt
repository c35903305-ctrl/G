package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.LeafLevel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LeafLevelBadge(
    level: LeafLevel,
    size: Dp = 52.dp,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f + if (level.prestigeTier >= 10) h * 0.04f else 0f
            val r = minOf(w, h) * (if (level.prestigeTier >= 10) 0.34f else 0.37f)
            val tier = level.prestigeTier

            if (tier >= 3) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(level.glowColor.copy(alpha = 0.35f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = r * 1.45f,
                    ),
                    radius = r * 1.45f,
                    center = Offset(cx, cy),
                )
            }

            if (tier >= 7) {
                val rayCount = if (tier >= 9) 12 else 8
                for (i in 0 until rayCount) {
                    val angle = (2.0 * PI * i) / rayCount - PI / 2.0
                    drawLine(
                        color = level.rimColor.copy(alpha = 0.65f),
                        start = Offset(cx + cos(angle).toFloat() * r * 1.04f, cy + sin(angle).toFloat() * r * 1.04f),
                        end = Offset(cx + cos(angle).toFloat() * r * 1.28f, cy + sin(angle).toFloat() * r * 1.28f),
                        strokeWidth = (w * 0.025f).coerceAtLeast(1.2f),
                        cap = StrokeCap.Round,
                    )
                }
            }

            val sides = when {
                tier >= 9 -> 10
                tier >= 7 -> 8
                tier >= 5 -> 6
                else -> 0
            }
            if (sides == 0) {
                drawCircle(
                    brush = Brush.linearGradient(listOf(level.primaryColor, level.secondaryColor)),
                    radius = r,
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = level.rimColor,
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = (w * 0.05f).coerceAtLeast(1.5f)),
                )
            } else {
                val p = Path().apply {
                    for (i in 0 until sides) {
                        val a = (2.0 * PI * i) / sides - PI / 2.0
                        val x = cx + cos(a).toFloat() * r * 1.02f
                        val y = cy + sin(a).toFloat() * r * 1.02f
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                drawPath(p, brush = Brush.linearGradient(listOf(level.primaryColor, level.secondaryColor)))
                drawPath(p, color = level.rimColor, style = Stroke(width = (w * 0.05f).coerceAtLeast(1.8f), join = StrokeJoin.Round))
            }

            drawAdminLeaf(cx, cy + r * 0.04f, r * 0.54f, level.rimColor)

            if (tier >= 10) {
                val cw = r * 0.92f
                val ch = r * 0.42f
                val baseY = cy - r * 0.95f
                val crown = Path().apply {
                    moveTo(cx - cw * 0.5f, baseY)
                    lineTo(cx - cw * 0.56f, baseY - ch * 0.85f)
                    lineTo(cx - cw * 0.22f, baseY - ch * 0.35f)
                    lineTo(cx, baseY - ch * 1.1f)
                    lineTo(cx + cw * 0.22f, baseY - ch * 0.35f)
                    lineTo(cx + cw * 0.56f, baseY - ch * 0.85f)
                    lineTo(cx + cw * 0.5f, baseY)
                    close()
                }
                drawPath(crown, brush = Brush.verticalGradient(listOf(Color(0xFFFFF5BA), Color(0xFFFFC83D))))
            }
        }
        Surface(
            shape = CircleShape,
            color = level.secondaryColor,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 0.dp),
        ) {
            Text(
                text = "L${level.level}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = level.rimColor,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
    }
}

private fun DrawScope.drawAdminLeaf(cx: Float, cy: Float, r: Float, tint: Color) {
    val path = Path().apply {
        moveTo(cx, cy - r * 0.96f)
        cubicTo(cx + r * 0.96f, cy - r * 0.44f, cx + r * 0.90f, cy + r * 0.72f, cx, cy + r * 0.88f)
        cubicTo(cx - r * 0.90f, cy + r * 0.72f, cx - r * 0.96f, cy - r * 0.44f, cx, cy - r * 0.96f)
        close()
    }
    drawPath(path, brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.95f), tint)))
    drawLine(
        color = Color(0xFF103B2A).copy(alpha = 0.45f),
        start = Offset(cx, cy - r * 0.6f),
        end = Offset(cx, cy + r * 0.95f),
        strokeWidth = (r * 0.11f).coerceAtLeast(1.2f),
        cap = StrokeCap.Round,
    )
}
