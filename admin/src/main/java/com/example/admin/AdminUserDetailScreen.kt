package com.example.admin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.core.LeafLevels
import com.example.core.ServerTimeProvider
import com.example.data.model.SupportTicket
import com.example.data.model.TaskType
import com.example.data.model.UserProfile
import com.example.ui.components.CoinPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LeafLevelBadge
import com.example.ui.components.StatusChip
import com.example.ui.components.TicketStatusBadge
import com.example.ui.components.WithdrawStatusBadge
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.data.remote.BackendApiClient
import com.example.ui.theme.RoseError
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Date
import java.util.Locale

@Composable
fun AdminUserDetailScreen(
    user: UserProfile,
    detail: UserDetailBundle?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onAdjustBalance: () -> Unit,
    onNotify: () -> Unit,
    onClearRisk: () -> Unit,
    onBanToggle: (Boolean) -> Unit,
    onOpenTicket: (SupportTicket) -> Unit,
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val todayUtc = ServerTimeProvider.todayUtcIso()
    val levelProg = LeafLevels.resolve(user.totalEarned)
    val historyTabs = listOf("Tasks", "Adjustments", "Withdraws", "Tickets")
    var selectedHistoryTab by remember { mutableIntStateOf(0) }

    val matchingDetail = detail?.takeIf { it.uid == user.id }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            shadowElevation = 5.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("admin_user_detail_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.displayName.ifBlank { "Player" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "User Details & Moderation",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onRefresh, modifier = Modifier.testTag("admin_user_detail_refresh_btn")) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh user details")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Identity & Leaf Level Card
            item {
                GlassCard(
                    elevation = 8.dp,
                    accentBorder = if (user.banned) RoseError else levelProg.current.primaryColor,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        LeafLevelBadge(level = levelProg.current, size = 62.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user.displayName.ifBlank { "Player" },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = user.email.ifBlank { "No email" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Lv ${levelProg.current.level} • ${levelProg.current.nameEn} (${levelProg.current.nameBn})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = levelProg.current.primaryColor,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { levelProg.progress.coerceIn(0f, 1f) },
                        color = levelProg.current.primaryColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (levelProg.isMax) {
                            "MAX LEVEL REACHED (${AppConstants.formatCoins(user.totalEarned)} total earned)"
                        } else {
                            "${AppConstants.formatCoins(levelProg.leavesToNext)} to Lv ${levelProg.next?.level}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "UID: ${user.id}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("User UID", user.id))
                                Toast.makeText(context, "UID copied", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("admin_user_copy_uid_btn"),
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy UID", modifier = Modifier.size(18.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusChip(
                            text = if (user.banned) "Suspended" else "Active",
                            color = if (user.banned) RoseError else ElectricEmerald,
                        )
                        if (user.riskFlag) {
                            StatusChip(text = "Risk Flagged", color = AmberGold)
                        }
                        StatusChip(
                            text = if (user.fcmToken.isNotBlank()) "Push Ready" else "No Push Token",
                            color = if (user.fcmToken.isNotBlank()) CyberCyan else Color.Gray,
                        )
                    }
                }
            }

            // Core Financial & Growth Stats
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DetailMiniStat("Current Balance", AppConstants.formatCoins(user.coins), ElectricEmerald, Modifier.weight(1f))
                    DetailMiniStat("Total Earned", AppConstants.formatCoins(user.totalEarned), AmberGold, Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DetailMiniStat("Monthly Earned", AppConstants.formatCoins(user.monthlyEarned), CyberCyan, Modifier.weight(1f))
                    DetailMiniStat("Referral Income", "${AppConstants.formatCoins(user.referralIncome)} (${user.referralCount})", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                }
            }

            // Profile Metadata & Daily Tasks Card
            item {
                GlassCard(elevation = 6.dp) {
                    Text("Account Profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    DetailInfoRow("Referral Code", user.referralCode.ifBlank { "—" })
                    DetailInfoRow("Referred By", user.referredBy.ifBlank { "None" })
                    DetailInfoRow("Streak Days", "${user.streakDays} days")
                    DetailInfoRow("Withdraws Done", "${user.withdrawCount} total")
                    DetailInfoRow("Withdraws Today", "${user.withdrawsUsedToday(todayUtc)}")
                    DetailInfoRow("Joined", AppConstants.formatDateFull(user.createdAt?.toDate()))
                    DetailInfoRow("Last Task", user.lastTaskAt?.toDate()?.let { AppConstants.formatDateTime(it) } ?: "Never")
                    DetailInfoRow("Last Check-In", user.lastCheckInAt?.toDate()?.let { AppConstants.formatDateTime(it) } ?: "Never")
                    DetailInfoRow("Live Country", user.lastCountry.ifBlank { "Unknown" })
                    if (user.deviceBlocked) {
                        DetailInfoRow(
                            "Device Block",
                            "Blocked (${user.deviceBlockedEmailMasked.ifBlank { user.deviceBlockedReason.ifBlank { "Duplicate device" } }})",
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Today's Task Usage ($todayUtc)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Captcha: ${user.usedTodayFor(TaskType.CAPTCHA, todayUtc)}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                        Text("Quiz: ${user.usedTodayFor(TaskType.QUIZ, todayUtc)}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                        Text("Scratch: ${user.usedTodayFor(TaskType.SCRATCH, todayUtc)}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    }
                    if (user.savedAccounts.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("Saved Payout Accounts", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        user.savedAccounts.forEach { (method, acct) ->
                            DetailInfoRow(method, acct)
                        }
                    }
                }
            }

            // Linked Device Accounts & Silent Risk Events (Admin only)
            item {
                AdminUserSecurityCard(userId = user.id)
            }

            // Admin Actions (Adjust, Notify, Clear Flag, Ban/Restore)
            item {
                GlassCard(elevation = 7.dp, accentBorder = if (user.banned) RoseError else AmberGold) {
                    Text("Moderation Actions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onAdjustBalance,
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("detail_adjust_balance_btn"),
                        ) {
                            Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Adjust Leaves")
                        }
                        OutlinedButton(
                            onClick = onNotify,
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("detail_notify_btn"),
                        ) {
                            Icon(Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Send Notify")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (user.riskFlag) {
                            OutlinedButton(
                                onClick = onClearRisk,
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("detail_clear_flag_btn"),
                            ) {
                                Text("Clear Risk Flag")
                            }
                        }
                        Button(
                            onClick = { onBanToggle(!user.banned) },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = if (user.banned) ElectricEmerald else RoseError),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("detail_ban_toggle_btn"),
                        ) {
                            Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (user.banned) "Restore User" else "Ban / Suspend User")
                        }
                    }
                }
            }

            // History Sub-tabs
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    historyTabs.forEachIndexed { idx, label ->
                        val selected = selectedHistoryTab == idx
                        val count = when (idx) {
                            0 -> matchingDetail?.taskLogs?.size ?: 0
                            1 -> matchingDetail?.balanceLogs?.size ?: 0
                            2 -> matchingDetail?.withdraws?.size ?: 0
                            else -> matchingDetail?.tickets?.size ?: 0
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedHistoryTab = idx }
                                .testTag("detail_history_tab_$idx"),
                        ) {
                            Text(
                                text = "$label ($count)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }

            if (matchingDetail == null || matchingDetail.isLoading) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else {
                when (selectedHistoryTab) {
                    0 -> {
                        if (matchingDetail.taskLogs.isEmpty()) {
                            item { EmptyStateCard(Icons.Filled.Refresh, "No task logs yet.") }
                        } else {
                            items(matchingDetail.taskLogs, key = { "tl_${it.id}" }) { log ->
                                GlassCard(cornerRadius = 16.dp, elevation = 4.dp, contentPadding = PaddingValues(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(log.taskType, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                "${AppConstants.formatDateTime(log.createdAt?.toDate())} • Profit +${AppConstants.formatCoins(log.ownerProfitCoins)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        CoinPill("+${AppConstants.formatCoins(log.userCoins)}")
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        if (matchingDetail.balanceLogs.isEmpty()) {
                            item { EmptyStateCard(Icons.Filled.Tune, "No balance adjustments yet.") }
                        } else {
                            items(matchingDetail.balanceLogs, key = { "bl_${it.id}" }) { adj ->
                                val isAdd = adj.type.equals("ADD", ignoreCase = true)
                                GlassCard(cornerRadius = 16.dp, elevation = 4.dp, contentPadding = PaddingValues(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isAdd) "Added Balance" else "Deducted Balance",
                                                fontWeight = FontWeight.Bold,
                                                color = if (isAdd) ElectricEmerald else RoseError,
                                            )
                                            if (adj.reason.isNotBlank()) {
                                                Text(adj.reason, style = MaterialTheme.typography.bodySmall)
                                            }
                                            Text(
                                                "${AppConstants.formatCoins(adj.balanceBefore)} → ${AppConstants.formatCoins(adj.balanceAfter)} • ${AppConstants.formatDateTime(adj.createdAt?.toDate())}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        StatusChip(
                                            text = "${if (isAdd) "+" else "-"}${AppConstants.formatCoins(adj.amount)}",
                                            color = if (isAdd) ElectricEmerald else RoseError,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    2 -> {
                        if (matchingDetail.withdraws.isEmpty()) {
                            item { EmptyStateCard(Icons.Filled.AccountBalanceWallet, "No withdrawals yet.") }
                        } else {
                            items(matchingDetail.withdraws, key = { "wd_${it.id}" }) { wd ->
                                val fiat = if (wd.currency.equals("BDT", ignoreCase = true)) {
                                    "৳${String.format(Locale.US, "%.2f", wd.fiatAmount)}"
                                } else {
                                    "${String.format(Locale.US, "%.4f", wd.fiatAmount)} ${wd.currency}"
                                }
                                GlassCard(cornerRadius = 16.dp, elevation = 4.dp, contentPadding = PaddingValues(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${wd.method} • ${wd.network}", fontWeight = FontWeight.Bold)
                                            Text("$fiat (${AppConstants.formatCoins(wd.coins)})", style = MaterialTheme.typography.bodySmall)
                                            Text(wd.accountDetails, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(AppConstants.formatDateTime(wd.createdAt?.toDate()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        WithdrawStatusBadge(wd.status)
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        if (matchingDetail.tickets.isEmpty()) {
                            item { EmptyStateCard(Icons.Filled.SupportAgent, "No support tickets from this user.") }
                        } else {
                            items(matchingDetail.tickets, key = { "tk_${it.id}" }) { tk ->
                                GlassCard(
                                    cornerRadius = 16.dp,
                                    elevation = 4.dp,
                                    contentPadding = PaddingValues(12.dp),
                                    onClick = { onOpenTicket(tk) },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(tk.subject, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Spacer(Modifier.width(8.dp))
                                        TicketStatusBadge(tk.status)
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(tk.lastMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun DetailMiniStat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier, elevation = 5.dp, contentPadding = PaddingValues(12.dp), accentBorder = color) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun DetailInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(10.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private data class LinkedAccountSummary(
    val userId: String,
    val displayName: String,
    val email: String,
    val deviceBlocked: Boolean,
    val banned: Boolean,
)

private data class RiskEventSummary(
    val id: String,
    val eventType: String,
    val details: String,
    val country: String,
    val createdAtMs: Long,
)

@Composable
private fun AdminUserSecurityCard(userId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember(userId) { mutableStateOf(true) }
    var errorMsg by remember(userId) { mutableStateOf<String?>(null) }
    var deviceBlocked by remember(userId) { mutableStateOf(false) }
    var clearedByAdmin by remember(userId) { mutableStateOf(false) }
    var maskedEmail by remember(userId) { mutableStateOf("") }
    var lastCountry by remember(userId) { mutableStateOf("") }
    var boundKeysCount by remember(userId) { mutableIntStateOf(0) }
    var linkedAccounts by remember(userId) { mutableStateOf<List<LinkedAccountSummary>>(emptyList()) }
    var riskEvents by remember(userId) { mutableStateOf<List<RiskEventSummary>>(emptyList()) }
    var showUnlinkConfirm by remember(userId) { mutableStateOf(false) }
    var unlinking by remember(userId) { mutableStateOf(false) }
    var reloadNonce by remember(userId) { mutableIntStateOf(0) }

    LaunchedEffect(userId, reloadNonce) {
        if (userId.isBlank()) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        errorMsg = null
        BackendApiClient.post("/api/admin/user/security", JSONObject().put("userId", userId))
            .onSuccess { json ->
                deviceBlocked = json.optBoolean("deviceBlocked", false)
                clearedByAdmin = json.optBoolean("deviceBlockClearedByAdmin", false)
                maskedEmail = json.optString("deviceBlockedEmailMasked", "")
                lastCountry = json.optString("lastCountry", "")
                boundKeysCount = json.optInt("boundKeysCount", 0)
                val linkedArr = json.optJSONArray("linkedAccounts")
                val parsedLinked = mutableListOf<LinkedAccountSummary>()
                if (linkedArr != null) {
                    for (i in 0 until linkedArr.length()) {
                        val o = linkedArr.optJSONObject(i) ?: continue
                        parsedLinked.add(
                            LinkedAccountSummary(
                                userId = o.optString("userId", ""),
                                displayName = o.optString("displayName", "User"),
                                email = o.optString("email", ""),
                                deviceBlocked = o.optBoolean("deviceBlocked", false),
                                banned = o.optBoolean("banned", false),
                            ),
                        )
                    }
                }
                linkedAccounts = parsedLinked
                val riskArr = json.optJSONArray("riskEvents")
                val parsedRisk = mutableListOf<RiskEventSummary>()
                if (riskArr != null) {
                    for (i in 0 until riskArr.length()) {
                        val o = riskArr.optJSONObject(i) ?: continue
                        parsedRisk.add(
                            RiskEventSummary(
                                id = o.optString("id", "$i"),
                                eventType = o.optString("eventType", "RISK"),
                                details = o.optString("details", ""),
                                country = o.optString("country", ""),
                                createdAtMs = o.optLong("createdAtMs", 0L),
                            ),
                        )
                    }
                }
                riskEvents = parsedRisk
                loading = false
            }
            .onFailure { err ->
                errorMsg = err.message ?: "Failed to load security data."
                loading = false
            }
    }

    if (showUnlinkConfirm) {
        AlertDialog(
            onDismissRequest = { if (!unlinking) showUnlinkConfirm = false },
            title = { Text("Clear Device Block?") },
            text = { Text("This clears the device block immediately so the user can use the app without being re-blocked, and unlinks any hardware keys owned by this account. Other duplicate accounts remain blocked.") },
            confirmButton = {
                Button(
                    enabled = !unlinking,
                    onClick = {
                        unlinking = true
                        scope.launch {
                            BackendApiClient.post("/api/admin/device/unlink", JSONObject().put("userId", userId))
                                .onSuccess { res ->
                                    val unlinked = res.optInt("unlinkedKeys", 0)
                                    Toast.makeText(context, "Unlinked $unlinked device key(s) & cleared block", Toast.LENGTH_SHORT).show()
                                    showUnlinkConfirm = false
                                    unlinking = false
                                    reloadNonce++
                                }
                                .onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Unlink failed", Toast.LENGTH_SHORT).show()
                                    unlinking = false
                                }
                        }
                    },
                    modifier = Modifier.testTag("confirm_unlink_device_btn"),
                ) {
                    Text(if (unlinking) "Unlinking..." else "Confirm Unlink")
                }
            },
            dismissButton = {
                TextButton(enabled = !unlinking, onClick = { showUnlinkConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    GlassCard(elevation = 6.dp, accentBorder = if (deviceBlocked || linkedAccounts.isNotEmpty()) RoseError else CyberCyan) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    Icons.Filled.Security,
                    contentDescription = null,
                    tint = if (deviceBlocked) RoseError else CyberCyan,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("Device Security & Risk", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            IconButton(
                onClick = { reloadNonce++ },
                modifier = Modifier.testTag("refresh_user_security_btn"),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh Security", modifier = Modifier.size(18.dp))
            }
        }

        if (loading) {
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        } else if (errorMsg != null) {
            Spacer(Modifier.height(6.dp))
            Text(errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = RoseError)
        } else {
            DetailInfoRow("Bound Device Keys", "$boundKeysCount")
            DetailInfoRow("Live Country (No VPN)", lastCountry.ifBlank { "Unknown" })
            DetailInfoRow(
                "Device Block Status",
                when {
                    deviceBlocked -> "BLOCKED ${if (maskedEmail.isNotBlank()) "($maskedEmail)" else ""}".trim()
                    clearedByAdmin -> "Cleared by Admin (Allowed)"
                    else -> "Clear"
                },
            )

            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { showUnlinkConfirm = true },
                enabled = boundKeysCount > 0 || deviceBlocked,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("detail_unlink_device_btn"),
            ) {
                Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Clear Block & Unlink Device")
            }

            if (linkedAccounts.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Linked Device Accounts (${linkedAccounts.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = RoseError,
                )
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    linkedAccounts.forEach { acct ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(acct.displayName.ifBlank { "User" }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                Text(acct.email.ifBlank { acct.userId }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (acct.deviceBlocked) StatusChip("Device Blocked", RoseError)
                                    if (acct.banned) StatusChip("Banned", RoseError)
                                    if (!acct.deviceBlocked && !acct.banned) StatusChip("Original / Active", ElectricEmerald)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                "Silent Risk Events (${riskEvents.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(4.dp))
            if (riskEvents.isEmpty()) {
                Text("No risk events recorded.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    riskEvents.take(15).forEach { ev ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(ev.eventType, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = AmberGold)
                                    if (ev.country.isNotBlank()) {
                                        Text(ev.country, style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                                    }
                                }
                                if (ev.details.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(ev.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                }
                                if (ev.createdAtMs > 0L) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        AppConstants.formatDateTime(Date(ev.createdAtMs)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

