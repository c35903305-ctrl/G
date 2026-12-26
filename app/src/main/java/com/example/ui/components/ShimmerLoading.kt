package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Theme-aware shimmer brush modifier for skeleton placeholders across Light & Dark modes.
 */
fun Modifier.shimmerEffect(shape: Shape = RoundedCornerShape(12.dp)): Modifier = composed {
    val dark = isAppDarkTheme()
    val base = if (dark) Color(0xFF1F2B25) else Color(0xFFE3EAE5)
    val highlight = if (dark) Color(0xFF2E4037) else Color(0xFFF3F8F5)

    val transition = rememberInfiniteTransition(label = "shimmer_transition")
    val translate by transition.animateFloat(
        initialValue = -350f,
        targetValue = 950f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_translate",
    )

    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(translate, 0f),
        end = Offset(translate + 320f, 180f),
    )

    this
        .clip(shape)
        .background(brush)
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    height: Dp = 16.dp,
    shape: Shape = RoundedCornerShape(10.dp),
) {
    Box(
        modifier = modifier
            .height(height)
            .shimmerEffect(shape)
    )
}

@Composable
fun HomeShimmerSkeleton() {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_shimmer_loading"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header skeleton
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShimmerBox(modifier = Modifier.width(150.dp), height = 24.dp)
                    ShimmerBox(modifier = Modifier.width(100.dp), height = 14.dp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.size(40.dp).shimmerEffect(CircleShape))
                    Box(modifier = Modifier.size(40.dp).shimmerEffect(CircleShape))
                }
            }
        }
        // Hero Balance Card skeleton
        item {
            GlassCard(cornerRadius = 26.dp, elevation = 8.dp, contentPadding = PaddingValues(20.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ShimmerBox(modifier = Modifier.width(110.dp), height = 14.dp)
                    ShimmerBox(modifier = Modifier.width(110.dp), height = 22.dp, shape = CircleShape)
                }
                Spacer(Modifier.height(14.dp))
                ShimmerBox(modifier = Modifier.width(180.dp), height = 40.dp)
                Spacer(Modifier.height(8.dp))
                ShimmerBox(modifier = Modifier.width(160.dp), height = 14.dp)
                Spacer(Modifier.height(18.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ShimmerBox(modifier = Modifier.weight(1f), height = 58.dp, shape = RoundedCornerShape(14.dp))
                    ShimmerBox(modifier = Modifier.weight(1f), height = 58.dp, shape = RoundedCornerShape(14.dp))
                    ShimmerBox(modifier = Modifier.weight(1f), height = 58.dp, shape = RoundedCornerShape(14.dp))
                }
            }
        }
        // Daily Check-in Card skeleton
        item {
            GlassCard(cornerRadius = 22.dp, elevation = 6.dp) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(46.dp).shimmerEffect(RoundedCornerShape(14.dp)))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ShimmerBox(modifier = Modifier.fillMaxWidth(0.55f), height = 16.dp)
                        ShimmerBox(modifier = Modifier.fillMaxWidth(0.75f), height = 12.dp)
                    }
                    ShimmerBox(modifier = Modifier.width(56.dp), height = 28.dp, shape = CircleShape)
                }
                Spacer(Modifier.height(14.dp))
                ShimmerBox(modifier = Modifier.fillMaxWidth(), height = 48.dp, shape = RoundedCornerShape(14.dp))
            }
        }
        // Leaderboard & Daily Paid Notice Card skeletons
        items(3) {
            GlassCard(cornerRadius = 18.dp, elevation = 4.dp, contentPadding = PaddingValues(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(42.dp).shimmerEffect(RoundedCornerShape(12.dp)))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ShimmerBox(modifier = Modifier.fillMaxWidth(0.5f), height = 15.dp)
                        ShimmerBox(modifier = Modifier.fillMaxWidth(0.72f), height = 12.dp)
                    }
                    ShimmerBox(modifier = Modifier.width(62.dp), height = 24.dp, shape = CircleShape)
                }
            }
        }
    }
}

@Composable
fun WalletShimmerSkeleton() {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("wallet_shimmer_loading"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ShimmerBox(modifier = Modifier.width(170.dp), height = 24.dp)
        }
        item {
            GlassCard(cornerRadius = 22.dp, elevation = 7.dp) {
                ShimmerBox(modifier = Modifier.width(100.dp), height = 13.dp)
                Spacer(Modifier.height(8.dp))
                ShimmerBox(modifier = Modifier.width(180.dp), height = 32.dp)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShimmerBox(modifier = Modifier.width(140.dp), height = 22.dp, shape = CircleShape)
                    ShimmerBox(modifier = Modifier.width(80.dp), height = 22.dp, shape = CircleShape)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(2) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ShimmerBox(modifier = Modifier.weight(1f), height = 92.dp, shape = RoundedCornerShape(18.dp))
                        ShimmerBox(modifier = Modifier.weight(1f), height = 92.dp, shape = RoundedCornerShape(18.dp))
                    }
                }
            }
        }
        item {
            GlassCard(cornerRadius = 22.dp, elevation = 6.dp) {
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.5f), height = 18.dp)
                Spacer(Modifier.height(14.dp))
                ShimmerBox(modifier = Modifier.fillMaxWidth(), height = 52.dp, shape = RoundedCornerShape(15.dp))
                Spacer(Modifier.height(12.dp))
                ShimmerBox(modifier = Modifier.fillMaxWidth(), height = 52.dp, shape = RoundedCornerShape(15.dp))
                Spacer(Modifier.height(14.dp))
                ShimmerBox(modifier = Modifier.fillMaxWidth(), height = 50.dp, shape = RoundedCornerShape(14.dp))
            }
        }
    }
}

@Composable
fun LeaderboardShimmerList() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("leaderboard_shimmer_loading"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Podium shimmer
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            ShimmerBox(modifier = Modifier.weight(1f), height = 128.dp, shape = RoundedCornerShape(20.dp))
            ShimmerBox(modifier = Modifier.weight(1.12f), height = 148.dp, shape = RoundedCornerShape(20.dp))
            ShimmerBox(modifier = Modifier.weight(1f), height = 128.dp, shape = RoundedCornerShape(20.dp))
        }
        repeat(5) {
            GlassCard(cornerRadius = 18.dp, elevation = 4.dp, contentPadding = PaddingValues(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(38.dp).shimmerEffect(CircleShape))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ShimmerBox(modifier = Modifier.fillMaxWidth(0.48f), height = 15.dp)
                        ShimmerBox(modifier = Modifier.fillMaxWidth(0.3f), height = 12.dp)
                    }
                    ShimmerBox(modifier = Modifier.width(64.dp), height = 28.dp, shape = CircleShape)
                }
            }
        }
    }
}

@Composable
fun SupportShimmerList() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("support_shimmer_loading"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        repeat(4) {
            GlassCard(cornerRadius = 18.dp, elevation = 4.dp, contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.6f), height = 16.dp)
                    ShimmerBox(modifier = Modifier.width(56.dp), height = 22.dp, shape = CircleShape)
                }
                Spacer(Modifier.height(8.dp))
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.88f), height = 13.dp)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ShimmerBox(modifier = Modifier.width(72.dp), height = 11.dp)
                    ShimmerBox(modifier = Modifier.width(96.dp), height = 11.dp)
                }
            }
        }
    }
}
