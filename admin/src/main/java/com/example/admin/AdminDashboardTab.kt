package com.example.admin

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.core.LeafLevels
import com.example.data.model.AdNetworkType
import com.example.data.model.TicketStatus
import com.example.data.model.WithdrawStatus
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusChip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import java.util.Locale
import kotlin.math.max

private val HeroForestStart = Color(0xFF103D2B)
private val HeroForestMid = Color(0xFF176B45)
private val HeroForestEnd = Color(0xFF32A875)
private val VioletAccent = Color(0xFF4B83C5)

@Composable
fun AdminDashboardTab(
    state: AdminUiState,
    onRefreshMarketplace: () -> Unit,
    onOpenTab: (Int) -> Unit,
) {
    val mp = state.marketplace
    val wt = mp.walletTotals
    val cc = mp.campaignCounts
    val sc = mp.submissionCounts
    val dc = mp.disputeCounts
    val depc = mp.depositCounts

    val pendingWd = remember(state.withdraws) { state.withdraws.count { it.status == WithdrawStatus.PENDING.name } }
    val pendingLeaves = remember(state.withdraws) {
        state.withdraws.filter { it.status == WithdrawStatus.PENDING.name }.sumOf { it.coins }
    }
    val paidWd = remember(state.withdraws) { state.withdraws.count { it.status == WithdrawStatus.APPROVED.name } }
    val rejectedWd = remember(state.withdraws) { state.withdraws.count { it.status == WithdrawStatus.REJECTED.name } }
    val openTk = remember(state.tickets) { state.tickets.count { it.status == TicketStatus.OPEN.name } }
    val totalUserCoins = remember(state.users) { state.users.sumOf { it.coins } }
    val bannedUsers = remember(state.users) { state.users.count { it.banned } }
    val flaggedUsers = remember(state.users) { state.users.count { it.riskFlag } }
    val adNetworkLabel = AdNetworkType.entries.firstOrNull { it.name == state.config.adNetwork }?.label ?: state.config.adNetwork

    val levelCounts = remember(state.users) {
        val grouped = linkedMapOf<String, Int>()
        state.users.forEach { u ->
            val info = LeafLevels.resolve(u.totalEarned)
            val label = "L${info.current.level}"
            grouped[label] = (grouped[label] ?: 0) + 1
        }
        grouped.entries.sortedBy { it.key.removePrefix("L").toIntOrNull() ?: 0 }.take(6)
    }

    var chartReady by remember { mutableStateOf(false) }
    LaunchedEffect(mp.loadedOnce) { chartReady = true }
    val animProgress by animateFloatAsState(
        targetValue = if (chartReady) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "chart_anim",
    )

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1) Deep Emerald Executive Hero Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(HeroForestStart, HeroForestMid, HeroForestEnd)))
                    .padding(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PLATFORM OVERVIEW",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFA7F3D0),
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "$${String.format(Locale.US, "%.2f", wt.totalDepositedUsd)}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                            )
                            Text(
                                text = "Total Deposits • ≈ ৳${String.format(Locale.US, "%,.0f", wt.totalDepositedUsd * state.usdtToBdtRate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD1FAE5),
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.14f),
                        ) {
                            IconButton(
                                onClick = onRefreshMarketplace,
                                modifier = Modifier.testTag("admin_dashboard_refresh_btn"),
                            ) {
                                if (mp.isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "Refresh analytics",
                                        tint = Color.White,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HeroStatPill("Escrow", "$${fmtUsd(wt.totalEscrowUsd)}", Modifier.weight(1f))
                        HeroStatPill("Spent", "$${fmtUsd(wt.totalSpentUsd)}", Modifier.weight(1f))
                        HeroStatPill("Fee (10%)", "$${fmtUsd(wt.totalCommissionUsd)}", Modifier.weight(1f))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = (if (state.config.maintenance) RoseError else ElectricEmerald).copy(alpha = 0.25f),
                        ) {
                            Text(
                                text = if (state.config.maintenance) "Maintenance ON" else "System Live",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = "1 USD = ৳${String.format(Locale.US, "%.2f", state.usdtToBdtRate)}",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFECFDF5),
                            )
                        }
                    }
                }
            }
        }

        // Error notice if Worker unreachable
        if (!mp.error.isNullOrBlank()) {
            item {
                GlassCard(accentBorder = AmberGold, elevation = 3.dp, contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Marketplace analytics unavailable: ${mp.error}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        androidx.compose.material3.TextButton(onClick = onRefreshMarketplace) {
                            Text("Retry", color = AmberGold, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2) 2x2 Smart Interactive KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DashboardKpiCard(
                        title = "Total Users",
                        value = AppConstants.formatCoins(state.users.size.toLong()),
                        subtitle = "$bannedUsers banned • $flaggedUsers flagged",
                        icon = Icons.Filled.Group,
                        accent = ElectricEmerald,
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_users_card",
                        onClick = { onOpenTab(3) },
                    )
                    DashboardKpiCard(
                        title = "Pending Payouts",
                        value = "$pendingWd",
                        subtitle = "${AppConstants.formatCoins(pendingLeaves)} L waiting",
                        icon = Icons.Filled.Payments,
                        accent = AmberGold,
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_withdraws_card",
                        onClick = { onOpenTab(2) },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DashboardKpiCard(
                        title = "Active Tasks",
                        value = "${cc.active}",
                        subtitle = "${cc.total} total • ${cc.paused} paused",
                        icon = Icons.Filled.Campaign,
                        accent = CyberCyan,
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_tasks_card",
                        onClick = { onOpenTab(1) },
                    )
                    DashboardKpiCard(
                        title = "Open Disputes",
                        value = "${dc.totalOpen}",
                        subtitle = "${dc.openAppeals} appeals • ${dc.openChargebacks} CB",
                        icon = Icons.Filled.Gavel,
                        accent = if (dc.totalOpen > 0) RoseError else VioletAccent,
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_disputes_card",
                        onClick = { onOpenTab(1) },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DashboardKpiCard(
                        title = "Roadmap",
                        value = "Add / Edit",
                        subtitle = "Manage milestones",
                        icon = Icons.Filled.TrendingUp,
                        accent = AmberGold,
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_roadmap_card",
                        onClick = { onOpenTab(9) },
                    )
                    DashboardKpiCard(
                        title = "Withdraw Methods",
                        value = "Logos",
                        subtitle = "Logos, details & policy",
                        icon = Icons.Filled.AccountBalanceWallet,
                        accent = ElectricEmerald,
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_withdraw_methods_card",
                        onClick = { onOpenTab(10) },
                    )
                }
            }
        }

        // 3) 7-Day Activity Grouped Bar Chart
        item {
            GlassCard(elevation = 6.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.TrendingUp, contentDescription = null, tint = ElectricEmerald, modifier = Modifier.size(20.dp))
                        Column {
                            Text("7-Day Task Activity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Submissions vs Approvals (UTC)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LegendDot("Submit", CyberCyan)
                        LegendDot("Approved", ElectricEmerald)
                    }
                }
                Spacer(Modifier.height(14.dp))
                val series = mp.dailySeries
                if (series.isEmpty()) {
                    Text(
                        text = if (mp.isLoading) "Loading chart..." else "Tap refresh to load 7-day Marketplace analytics.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val maxVal = max(1, series.maxOf { max(it.submissions, it.approvals) })
                    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp),
                    ) {
                        val chartHeight = size.height - 8.dp.toPx()
                        // Horizontal guide lines
                        for (g in 0..3) {
                            val y = chartHeight * (g / 3f)
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.dp.toPx(),
                            )
                        }
                        val groupWidth = size.width / series.size
                        val barWidth = (groupWidth * 0.28f).coerceAtLeast(6.dp.toPx())
                        val gap = 3.dp.toPx()
                        series.forEachIndexed { idx, pt ->
                            val cx = idx * groupWidth + groupWidth / 2f
                            val hSub = (pt.submissions.toFloat() / maxVal) * chartHeight * animProgress
                            val hApp = (pt.approvals.toFloat() / maxVal) * chartHeight * animProgress
                            drawRoundRect(
                                color = CyberCyan,
                                topLeft = Offset(cx - barWidth - gap / 2f, chartHeight - hSub.coerceAtLeast(3.dp.toPx())),
                                size = Size(barWidth, hSub.coerceAtLeast(3.dp.toPx())),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                            )
                            drawRoundRect(
                                color = ElectricEmerald,
                                topLeft = Offset(cx + gap / 2f, chartHeight - hApp.coerceAtLeast(3.dp.toPx())),
                                size = Size(barWidth, hApp.coerceAtLeast(3.dp.toPx())),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        series.forEach { pt ->
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = pt.label.take(3),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = if (pt.depositsUsd > 0.0) "$${String.format(Locale.US, "%.0f", pt.depositsUsd)}" else "-",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (pt.depositsUsd > 0.0) AmberGold else MaterialTheme.colorScheme.outline,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4) Submission Breakdown Donut Ring Chart
        item {
            val segments = listOf(
                ChartSegment("Approved", sc.approved + sc.autoApproved, ElectricEmerald),
                ChartSegment("Pending", sc.pending + sc.recheckPending, AmberGold),
                ChartSegment("Appealed", sc.appealed, VioletAccent),
                ChartSegment("Open Rej.", sc.rejectedOpen, CyberCyan),
                ChartSegment("Final Rej.", sc.finalRejected, RoseError),
                ChartSegment("Chargeback", sc.chargebackApproved, Color(0xFFFB7185)),
            )
            val totalSubs = segments.sumOf { it.value }
            GlassCard(elevation = 6.dp) {
                Text("Submission Breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        modifier = Modifier.size(126.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val emptyTrack = MaterialTheme.colorScheme.surfaceVariant
                        Canvas(modifier = Modifier.size(126.dp)) {
                            val stroke = 16.dp.toPx()
                            val diameter = size.minDimension - stroke
                            val topLeft = Offset(stroke / 2f, stroke / 2f)
                            if (totalSubs <= 0) {
                                drawArc(
                                    color = emptyTrack,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = Size(diameter, diameter),
                                    style = Stroke(stroke),
                                )
                            } else {
                                var start = -90f
                                segments.filter { it.value > 0 }.forEach { seg ->
                                    val sweep = (seg.value.toFloat() / totalSubs) * 360f * animProgress
                                    drawArc(
                                        color = seg.color,
                                        startAngle = start,
                                        sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = Size(diameter, diameter),
                                        style = Stroke(stroke, cap = StrokeCap.Butt),
                                    )
                                    start += sweep
                                }
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$totalSubs",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "Total",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        segments.forEach { seg ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(Modifier.size(9.dp).clip(CircleShape).background(seg.color))
                                    Text(seg.label, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text("${seg.value}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 5) Financial Flow & Payment Gateway Bars
        item {
            GlassCard(elevation = 6.dp) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = AmberGold, modifier = Modifier.size(20.dp))
                    Text("Wallet & Deposit Analytics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                val maxUsd = max(1.0, listOf(wt.totalAvailableUsd, wt.totalReservedUsd, wt.totalFrozenUsd, wt.totalSpentUsd, depc.paidUsd).maxOrNull() ?: 1.0)
                HorizontalMetricBar("Available USD", "$${fmtUsd(wt.totalAvailableUsd)}", (wt.totalAvailableUsd / maxUsd).toFloat() * animProgress, ElectricEmerald)
                HorizontalMetricBar("Reserved Escrow", "$${fmtUsd(wt.totalReservedUsd)}", (wt.totalReservedUsd / maxUsd).toFloat() * animProgress, CyberCyan)
                HorizontalMetricBar("Frozen (Disputes)", "$${fmtUsd(wt.totalFrozenUsd)}", (wt.totalFrozenUsd / maxUsd).toFloat() * animProgress, RoseError)
                HorizontalMetricBar("Total Spent", "$${fmtUsd(wt.totalSpentUsd)}", (wt.totalSpentUsd / maxUsd).toFloat() * animProgress, VioletAccent)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = RoundedCornerShape(12.dp), color = ElectricEmerald.copy(alpha = 0.12f), modifier = Modifier.weight(1f)) {
                        Column(Modifier.padding(10.dp)) {
                            Text("EPS Pay", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("$${fmtUsd(depc.epsUsd)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ElectricEmerald)
                        }
                    }
                    Surface(shape = RoundedCornerShape(12.dp), color = AmberGold.copy(alpha = 0.14f), modifier = Modifier.weight(1f)) {
                        Column(Modifier.padding(10.dp)) {
                            Text("Binance Pay", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("$${fmtUsd(depc.binanceUsd)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = AmberGold)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Surface(shape = RoundedCornerShape(12.dp), color = CyberCyan.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Crypto USDT (Auto)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("$${fmtUsd(depc.cryptApiUsd)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = CyberCyan)
                        }
                        Text(
                            text = "BEP20 $${fmtUsd(depc.cryptApiBep20Usd)} • Polygon $${fmtUsd(depc.cryptApiPolygonUsd)} • ERC20 $${fmtUsd(depc.cryptApiErc20Usd)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // 6) Withdraws & User Levels Mini Charts
        item {
            GlassCard(elevation = 6.dp) {
                Text("Payouts & User Levels", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                val maxWd = max(1, listOf(pendingWd, paidWd, rejectedWd).maxOrNull() ?: 1)
                HorizontalMetricBar("Paid Payouts", "$paidWd", (paidWd.toFloat() / maxWd) * animProgress, ElectricEmerald)
                HorizontalMetricBar("Pending Payouts", "$pendingWd", (pendingWd.toFloat() / maxWd) * animProgress, AmberGold)
                HorizontalMetricBar("Rejected Payouts", "$rejectedWd", (rejectedWd.toFloat() / maxWd) * animProgress, RoseError)

                if (levelCounts.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Users by Level", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    val maxLv = max(1, levelCounts.maxOf { it.value })
                    Row(
                        modifier = Modifier.fillMaxWidth().height(74.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        levelCounts.forEach { (lv, cnt) ->
                            val frac = (cnt.toFloat() / maxLv) * animProgress
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                Text("$cnt", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(2.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((40f * frac).coerceAtLeast(4f).dp)
                                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                        .background(Brush.verticalGradient(listOf(ElectricEmerald, HeroForestEnd))),
                                )
                                Text(lv, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // 7) Live System Summary Card
        item {
            GlassCard(accentBorder = AmberGold.copy(alpha = 0.65f), elevation = 6.dp) {
                Text("Live System Health", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                DashboardSummaryRow("Total User Balances", "${AppConstants.formatCoins(totalUserCoins)} Leaves")
                DashboardSummaryRow("Advertisers", "${wt.advertiserCount} wallets")
                DashboardSummaryRow("Open Tickets / Reports", "$openTk tickets • ${mp.reportCounts.open} reports")
                DashboardSummaryRow("Ad Network", adNetworkLabel)
                DashboardSummaryRow("App Version Gate", "Min v${state.config.minRequiredVersionCode} • Latest v${state.config.latestVersionName}")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip(
                        text = if (state.config.maintenance) "Maintenance: ON" else "Status: Live",
                        color = if (state.config.maintenance) RoseError else ElectricEmerald,
                    )
                    StatusChip(
                        text = "Cooldown: ${state.config.cooldownSeconds}s",
                        color = CyberCyan,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

private data class ChartSegment(val label: String, val value: Int, val color: Color)

private fun fmtUsd(v: Double): String = String.format(Locale.US, "%.2f", v)

@Composable
private fun HeroStatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFD1FAE5), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
    }
}

@Composable
private fun DashboardKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 3.dp,
        modifier = modifier.testTag(testTag),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box(
                    modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(accent.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                }
            }
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HorizontalMetricBar(label: String, value: String, fraction: Float, color: Color) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun DashboardSummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}
