package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.core.LocalStrings
import com.example.data.model.TaskType
import com.example.data.model.WithdrawStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LeafTokenIcon
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import com.example.ui.viewmodel.MainUiState
import java.util.Locale

private enum class ActivityFilter(val labelEn: String, val labelBn: String) {
    ALL("All", "সব"),
    EARNINGS("Earnings", "আয়"),
    CHARGEBACK("Chargeback", "চার্জব্যাক"),
    ADJUSTMENTS("Adjustments", "অ্যাডজাস্টমেন্ট"),
    WITHDRAWALS("Withdrawals", "উইথড্র"),
    REFERRALS("Referrals", "রেফারেল"),
}

private data class UnifiedActivityRow(
    val id: String,
    val filterType: ActivityFilter,
    val title: String,
    val subtitle: String,
    val dateMs: Long,
    val dateText: String,
    val amountText: String,
    val positive: Boolean,
    val badgeText: String? = null,
    val badgeColor: Color? = null,
    val icon: ImageVector,
    val tint: Color,
)

@Composable
fun ActivitiesScreen(state: MainUiState) {
    val strings = LocalStrings.current
    val isBn = strings.isBengali
    val dark = isAppDarkTheme()
    var filter by remember { mutableStateOf(ActivityFilter.ALL) }

    val allItems = remember(
        state.taskLogs,
        state.balanceLogs,
        state.withdraws,
        state.referralRewards,
        isBn,
    ) {
        val out = mutableListOf<UnifiedActivityRow>()

        // 1. Recent Earnings (TaskLogs)
        state.taskLogs.forEach { log ->
            val (title, icon, tint) = when (log.taskType) {
                TaskType.CAPTCHA.name -> Triple(strings.gameCaptcha, Icons.Filled.Keyboard, ElectricEmerald)
                TaskType.QUIZ.name -> Triple(strings.gameQuiz, Icons.Filled.Calculate, CyberCyan)
                TaskType.SCRATCH.name -> Triple(strings.gameScratch, Icons.Filled.CardGiftcard, AmberGold)
                TaskType.CHECK_IN.name -> Triple(strings.taskCheckIn, Icons.Filled.CheckCircle, Color(0xFF28966E))
                "MARKETPLACE" -> Triple(if (isBn) "টাস্ক মার্কেটপ্লেস" else "Task Marketplace", Icons.Filled.TaskAlt, Color(0xFF0D5C43))
                "OFFERWALL" -> Triple(if (isBn) "অফারওয়াল" else "Offerwall", Icons.Filled.TrendingUp, CyberCyan)
                "SOCIAL" -> Triple(if (isBn) "সোশ্যাল টাস্ক" else "Social Task", Icons.Filled.TrendingUp, Color(0xFFE0569C))
                "WATCH_AD" -> Triple(if (isBn) "অ্যাড দেখে আয়" else "Watch & Earn", Icons.Filled.TrendingUp, ElectricEmerald)
                TaskType.SPIN.name, "SPIN" -> Triple(strings.taskSpinLegacy, Icons.Filled.TrendingUp, ElectricEmerald)
                else -> Triple(if (isBn) "বোনাস টাস্ক" else "Reward Task", Icons.Filled.TaskAlt, ElectricEmerald)
            }
            val dt = log.createdAt?.toDate()
            out += UnifiedActivityRow(
                id = "task_${log.id}",
                filterType = ActivityFilter.EARNINGS,
                title = title,
                subtitle = if (isBn) "টাস্ক আয়" else "Task earning",
                dateMs = dt?.time ?: 0L,
                dateText = AppConstants.formatDateTime(dt),
                amountText = "+${AppConstants.formatCoins(log.userCoins)}",
                positive = true,
                icon = icon,
                tint = tint,
            )
        }

        // 2. Balance Logs (Chargebacks separated from Admin Adjustments)
        state.balanceLogs.forEach { adj ->
            val isChargeback = adj.type.equals("CHARGEBACK", ignoreCase = true) ||
                adj.reason.contains("chargeback", ignoreCase = true)
            val isAdd = !isChargeback && adj.type.equals("ADD", ignoreCase = true)
            val absAmount = kotlin.math.abs(adj.amount)
            val dt = adj.createdAt?.toDate()
            val title = when {
                isChargeback -> if (isBn) "টাস্ক চার্জব্যাক" else "Task Chargeback"
                isAdd -> if (isBn) "অ্যাডমিন ব্যালেন্স যোগ করেছেন" else "Admin Added Funds"
                else -> if (isBn) "অ্যাডমিন ব্যালেন্স কেটেছেন" else "Admin Deducted Funds"
            }
            val reasonPart = adj.reason.takeIf { it.isNotBlank() }?.let { "$it • " }.orEmpty()
            val sub = "${reasonPart}${AppConstants.formatCoins(adj.balanceBefore)} → ${AppConstants.formatCoins(adj.balanceAfter)}"
            val badgeText = when {
                isChargeback -> if (isBn) "চার্জব্যাক" else "Chargeback"
                else -> if (isBn) "অ্যাডজাস্ট" else "Adjustment"
            }
            val rowTint = when {
                isChargeback -> AmberGold
                isAdd -> ElectricEmerald
                else -> RoseError
            }
            out += UnifiedActivityRow(
                id = "adj_${adj.id}",
                filterType = if (isChargeback) ActivityFilter.CHARGEBACK else ActivityFilter.ADJUSTMENTS,
                title = title,
                subtitle = sub,
                dateMs = dt?.time ?: 0L,
                dateText = AppConstants.formatDateTime(dt),
                amountText = "${if (isAdd) "+" else "-"}${AppConstants.formatCoins(absAmount)}",
                positive = isAdd,
                badgeText = badgeText,
                badgeColor = rowTint,
                icon = if (isAdd) Icons.Filled.AddCircleOutline else Icons.Filled.RemoveCircleOutline,
                tint = rowTint,
            )
        }

        // 3. Withdrawals
        state.withdraws.forEach { wd ->
            val dt = wd.createdAt?.toDate()
            val (badge, bColor) = when (wd.status) {
                WithdrawStatus.APPROVED.name -> (if (isBn) "পেইড" else "Paid") to ElectricEmerald
                WithdrawStatus.REJECTED.name -> (if (isBn) "রিজেক্ট" else "Rejected") to RoseError
                else -> (if (isBn) "পেন্ডিং" else "Pending") to AmberGold
            }
            val fiat = if (wd.currency.equals("BDT", ignoreCase = true)) {
                "৳${String.format(Locale.US, "%.2f", wd.fiatAmount)}"
            } else {
                "${String.format(Locale.US, "%.2f", wd.fiatAmount)} ${wd.currency}"
            }
            val noteSuffix = wd.ownerNote.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
            out += UnifiedActivityRow(
                id = "wd_${wd.id}",
                filterType = ActivityFilter.WITHDRAWALS,
                title = "${wd.method} (${wd.network})",
                subtitle = "$fiat$noteSuffix",
                dateMs = dt?.time ?: 0L,
                dateText = AppConstants.formatDateTime(dt),
                amountText = "-${AppConstants.formatCoins(wd.coins)}",
                positive = false,
                badgeText = badge,
                badgeColor = bColor,
                icon = Icons.Filled.AccountBalanceWallet,
                tint = bColor,
            )
        }

        // 4. Referral Earnings
        state.referralRewards.forEach { ref ->
            val dt = ref.createdAt?.toDate()
            val isSignup = ref.type.equals("SIGNUP", ignoreCase = true)
            val title = if (isSignup) {
                if (isBn) "রেফারেল বোনাস" else "Referral Signup Bonus"
            } else {
                if (isBn) "রেফারেল কমিশন (${ref.commissionPercent}%)" else "Referral Commission (${ref.commissionPercent}%)"
            }
            val fromLabel = ref.fromMaskedName.ifBlank { if (isBn) "বন্ধু" else "Friend" }
            val sub = if (isSignup) {
                if (isBn) "$fromLabel যোগ দিয়েছেন" else "From $fromLabel"
            } else {
                if (isBn) "$fromLabel • ${ref.sourceTask}" else "$fromLabel • ${ref.sourceTask}"
            }
            out += UnifiedActivityRow(
                id = "ref_${ref.id}",
                filterType = ActivityFilter.REFERRALS,
                title = title,
                subtitle = sub,
                dateMs = dt?.time ?: 0L,
                dateText = AppConstants.formatDateTime(dt),
                amountText = "+${AppConstants.formatCoins(ref.rewardCoins)}",
                positive = true,
                badgeText = if (ref.claimed) {
                    if (isBn) "ক্রেডিটেড" else "Credited"
                } else {
                    if (isBn) "পেন্ডিং" else "Pending"
                },
                badgeColor = if (ref.claimed) ElectricEmerald else AmberGold,
                icon = Icons.Filled.GroupAdd,
                tint = AmberGold,
            )
        }

        out.sortedByDescending { it.dateMs }
    }

    val filtered = remember(allItems, filter) {
        if (filter == ActivityFilter.ALL) allItems else allItems.filter { it.filterType == filter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("activities_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = if (isBn) "সব কার্যক্রম" else "Activities",
                subtitle = if (isBn) "আয়, চার্জব্যাক, অ্যাডজাস্টমেন্ট, উইথড্র ও রেফারেল ইতিহাস" else "Earnings, chargebacks, adjustments, withdrawals & referrals",
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ActivityFilter.entries.forEach { tab ->
                    val selected = filter == tab
                    val count = if (tab == ActivityFilter.ALL) allItems.size else allItems.count { it.filterType == tab }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (dark) 0.5f else 0.85f)
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { filter = tab }
                            .testTag("activities_filter_${tab.name.lowercase(Locale.US)}"),
                    ) {
                        Text(
                            text = "${if (isBn) tab.labelBn else tab.labelEn} ($count)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.History,
                    message = if (isBn) "এই ক্যাটাগরিতে এখনো কোনো কার্যক্রম নেই।" else "No activities recorded in this category yet.",
                )
            }
        } else {
            items(filtered, key = { it.id }) { row ->
                GlassCard(
                    cornerRadius = 18.dp,
                    elevation = 5.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(row.tint.copy(alpha = if (dark) 0.22f else 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = row.icon,
                                contentDescription = row.title,
                                tint = row.tint,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = row.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (row.badgeText != null && row.badgeColor != null) {
                                    StatusChip(text = row.badgeText, color = row.badgeColor)
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = row.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = row.dateText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = if (row.positive) {
                                if (dark) Color(0xFF15382B) else Color(0xFFE3F0E7)
                            } else {
                                RoseError.copy(alpha = if (dark) 0.22f else 0.12f)
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                LeafTokenIcon(size = 13.dp)
                                Text(
                                    text = row.amountText,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (row.positive) {
                                        if (dark) Color(0xFF7FE0B6) else Color(0xFF10543C)
                                    } else {
                                        RoseError
                                    },
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(14.dp)) }
    }
}
