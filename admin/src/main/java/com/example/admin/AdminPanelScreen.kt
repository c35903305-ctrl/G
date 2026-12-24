package com.example.admin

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.AppConstants
import com.example.core.ThemeMode
import com.example.data.model.NotificationCategory
import com.example.data.model.SupportTicket
import com.example.data.model.TicketStatus
import com.example.data.model.UserProfile
import com.example.data.model.WithdrawRequest
import com.example.data.model.WithdrawStatus
import com.example.ui.components.AmbientGlassBackground
import com.example.ui.components.CoinPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.NotificationsSheet
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.components.TicketStatusBadge
import com.example.ui.components.WithdrawStatusBadge
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import java.util.Locale

@Composable
fun AdminPanelScreen(
    state: AdminUiState,
    vm: AdminViewModel,
    onSignOut: () -> Unit,
) {
    val tabs = listOf("Overview", "Withdraws", "Users", "Tickets", "Notify", "Settings")
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAlertsSheet by remember { mutableStateOf(false) }
    var auditTargetUid by remember { mutableStateOf<String?>(null) }
    var directNotifyUser by remember { mutableStateOf<UserProfile?>(null) }
    var activeTicket by remember { mutableStateOf<SupportTicket?>(null) }
    val snackbarHost = remember { SnackbarHostState() }

    LaunchedEffect(state.bannerMessage, state.errorMessage) {
        state.bannerMessage?.let { snackbarHost.showSnackbar(it); vm.clearMessages() }
        state.errorMessage?.let { snackbarHost.showSnackbar(it); vm.clearMessages() }
    }

    AmbientGlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHost) },
        ) { innerPadding ->
            Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("CoinMint Admin", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(state.ownerEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = vm::toggleTheme, modifier = Modifier.testTag("admin_theme_toggle")) {
                            Icon(if (state.themeMode == ThemeMode.DARK) Icons.Filled.LightMode else Icons.Filled.DarkMode, contentDescription = "Theme")
                        }
                        Box {
                            IconButton(onClick = { showAlertsSheet = true }, modifier = Modifier.testTag("admin_alerts_btn")) {
                                Icon(Icons.Filled.Notifications, contentDescription = "Owner Alerts")
                            }
                            if (state.unreadAlertsCount > 0) {
                                Box(
                                    modifier = Modifier.align(Alignment.TopEnd).offset(x = (-6).dp, y = 6.dp).size(18.dp).clip(CircleShape).background(RoseError),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(state.unreadAlertsCount.coerceAtMost(9).toString(), style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                        }
                        IconButton(onClick = onSignOut, modifier = Modifier.testTag("admin_sign_out_btn")) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                        }
                    }
                }

                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.Transparent,
                    edgePadding = 12.dp,
                    divider = {},
                ) {
                    tabs.forEachIndexed { idx, title ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text(title, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("admin_tab_$idx"),
                        )
                    }
                }

                when (selectedTab) {
                    0 -> AdminOverviewTab(state)
                    1 -> AdminWithdrawsTab(
                        withdraws = state.withdraws,
                        isBusy = state.isBusy,
                        onAuditUser = { uid ->
                            auditTargetUid = uid
                            vm.inspectUserLogs(uid)
                        },
                        onProcess = vm::processWithdraw,
                    )
                    2 -> AdminUsersTab(
                        users = state.users,
                        isBusy = state.isBusy,
                        onBanToggle = vm::toggleUserBan,
                        onClearRisk = vm::clearRiskFlag,
                        onNotifyUser = { directNotifyUser = it },
                    )
                    3 -> AdminTicketsTab(
                        state = state,
                        onRefresh = vm::refreshTickets,
                        onOpenTicket = { t ->
                            activeTicket = t
                            vm.loadTicketMessages(t.id)
                        },
                    )
                    4 -> AdminBroadcastTab(
                        isBusy = state.isBusy,
                        onSendGlobal = { t, b, c -> vm.sendGlobalNotification(t, b, c) },
                    )
                    else -> AdminSettingsTab(
                        config = state.config,
                        isBusy = state.isBusy,
                        onSave = vm::saveConfig,
                    )
                }
            }
        }
    }

    if (showAlertsSheet) {
        NotificationsSheet(
            notifications = state.ownerNotifications,
            onMarkRead = vm::markOwnerAlertRead,
            onMarkAllRead = vm::markAllOwnerAlertsRead,
            onDismiss = { showAlertsSheet = false },
        )
    }

    directNotifyUser?.let { target ->
        DirectNotifyDialog(
            user = target,
            isBusy = state.isBusy,
            onDismiss = { directNotifyUser = null },
            onSend = { t, b, c -> vm.sendUserNotification(target.id, t, b, c) { directNotifyUser = null } },
        )
    }

    auditTargetUid?.let { uid ->
        Dialog(onDismissRequest = { auditTargetUid = null }) {
            GlassCard {
                Text("User Task Audit (${uid.take(8)})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                if (state.inspectedUserLogs.isEmpty()) {
                    Text("No logs found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.inspectedUserLogs, key = { it.id }) { log ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${log.taskType} (Margin ${log.ownerProfitCoins})", style = MaterialTheme.typography.bodyMedium)
                                CoinPill("+${log.userCoins}")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = { auditTargetUid = null }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text("Close")
                }
            }
        }
    }

    activeTicket?.let { t ->
        AdminTicketReplyDialog(
            ticket = state.tickets.firstOrNull { it.id == t.id } ?: t,
            messages = state.activeTicketMessages,
            isLoading = state.isLoadingMessages,
            isBusy = state.isBusy,
            onRefresh = { vm.loadTicketMessages(t.id) },
            onReply = { body, close -> vm.replyTicket(t, body, close) { if (close) activeTicket = null } },
            onDismiss = { activeTicket = null },
        )
    }
}

@Composable
private fun AdminOverviewTab(state: AdminUiState) {
    val pendingWd = state.withdraws.count { it.status == WithdrawStatus.PENDING.name }
    val openTk = state.tickets.count { it.status == TicketStatus.OPEN.name }
    val riskUsers = state.users.count { it.riskFlag }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Users", "${state.users.size}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                KpiCard("Pending WD", "$pendingWd", AmberGold, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Open Tickets", "$openTk", CyberCyan, Modifier.weight(1f))
                KpiCard("Risk Flags", "$riskUsers", RoseError, Modifier.weight(1f))
            }
        }
        item {
            GlassCard(accentBorder = AmberGold.copy(alpha = 0.45f)) {
                Text("Live Exchange & Margin", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("1 USDT = ৳${String.format(Locale.US, "%.2f", state.usdtToBdtRate)} (${state.rateSource})", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                Text("Owner Margin: ${state.config.ownerMarginPercent}%  •  Ad Network: ${state.config.adNetwork}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Maintenance: ${if (state.config.maintenance) "ON" else "OFF"}  •  Min Ver: ${state.config.minRequiredVersionCode}", style = MaterialTheme.typography.bodyMedium, color = if (state.config.maintenance) RoseError else MaterialTheme.colorScheme.primary)
            }
        }
        item { SectionHeader(title = "Recent Audit Logs") }
        items(state.auditLogs, key = { it.id }) { ev ->
            GlassCard(cornerRadius = 14.dp, contentPadding = PaddingValues(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(ev.action, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text(AppConstants.formatDateTime(ev.createdAt?.toDate()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(ev.details, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun KpiCard(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier, accentBorder = accent.copy(alpha = 0.45f)) {
        Text(value, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = accent)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AdminWithdrawsTab(
    withdraws: List<WithdrawRequest>,
    isBusy: Boolean,
    onAuditUser: (String) -> Unit,
    onProcess: (WithdrawRequest, Boolean, String) -> Unit,
) {
    var filterPending by remember { mutableStateOf(true) }
    val filtered = if (filterPending) withdraws.filter { it.status == WithdrawStatus.PENDING.name } else withdraws

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = filterPending, onClick = { filterPending = true }, label = { Text("Pending") })
                FilterChip(selected = !filterPending, onClick = { filterPending = false }, label = { Text("All (${withdraws.size})") })
            }
        }
        if (filtered.isEmpty()) {
            item { EmptyStateCard(Icons.Filled.AccountBalanceWallet, "No withdrawal requests here.") }
        } else {
            items(filtered, key = { it.id }) { wd ->
                var note by remember(wd.id) { mutableStateOf("") }
                GlassCard(accentBorder = if (wd.riskFlag) RoseError.copy(alpha = 0.6f) else null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${wd.userName} • ${wd.method} (${wd.network})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(wd.accountDetails, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                            Text("${wd.fiatAmount} ${wd.currency} (${wd.coins} coins)", style = MaterialTheme.typography.bodyMedium)
                        }
                        WithdrawStatusBadge(wd.status)
                    }
                    if (wd.riskFlag) {
                        Spacer(Modifier.height(4.dp))
                        StatusChip(text = "RISK FLAG", color = RoseError)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { onAuditUser(wd.userId) }, modifier = Modifier.height(48.dp)) {
                        Text("Inspect Task Logs")
                    }
                    if (wd.status == WithdrawStatus.PENDING.name) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = note, onValueChange = { note = it.take(200) }, label = { Text("Owner Note (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onProcess(wd, true, note) },
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Approve")
                            }
                            Button(
                                onClick = { onProcess(wd, false, note) },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reject")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUsersTab(
    users: List<UserProfile>,
    isBusy: Boolean,
    onBanToggle: (UserProfile, Boolean) -> Unit,
    onClearRisk: (UserProfile) -> Unit,
    onNotifyUser: (UserProfile) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(users, key = { it.id }) { u ->
            GlassCard(accentBorder = if (u.banned || u.riskFlag) RoseError.copy(alpha = 0.55f) else null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(u.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(u.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    CoinPill("${u.coins}")
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (u.banned) StatusChip("BANNED", RoseError)
                    if (u.riskFlag) StatusChip("RISK", AmberGold)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onNotifyUser(u) }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Icon(Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Notify")
                    }
                    if (u.riskFlag) {
                        OutlinedButton(onClick = { onClearRisk(u) }, modifier = Modifier.height(48.dp)) { Text("Clear Risk") }
                    }
                    Button(
                        onClick = { onBanToggle(u, !u.banned) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = if (u.banned) ElectricEmerald else RoseError),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (u.banned) "Unban" else "Ban")
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminTicketsTab(
    state: AdminUiState,
    onRefresh: () -> Unit,
    onOpenTicket: (SupportTicket) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            SectionHeader(
                title = "Support Tickets",
                subtitle = "Non-live refreshable inbox",
                trailing = { IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh tickets") } },
            )
        }
        if (state.isLoadingTickets) {
            item { Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        } else if (state.tickets.isEmpty()) {
            item { EmptyStateCard(Icons.Filled.SupportAgent, "No tickets submitted yet.") }
        } else {
            items(state.tickets, key = { it.id }) { t ->
                GlassCard(onClick = { onOpenTicket(t) }) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(t.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
                        TicketStatusBadge(t.status)
                    }
                    Text("${t.userName} (${t.category})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(t.lastMessage, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
            }
        }
    }
}

@Composable
private fun AdminBroadcastTab(
    isBusy: Boolean,
    onSendGlobal: (String, String, NotificationCategory) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(NotificationCategory.UPDATE) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Global Push Broadcast", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(NotificationCategory.entries) { c ->
                    FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.labelEn) })
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = title, onValueChange = { title = it.take(100) }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = body, onValueChange = { body = it.take(600) }, label = { Text("Message Body") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { onSendGlobal(title, body, category); title = ""; body = "" },
                enabled = !isBusy && title.isNotBlank() && body.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("admin_send_global_btn"),
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Send to All Users")
            }
        }
    }
}

@Composable
private fun DirectNotifyDialog(
    user: UserProfile,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSend: (String, String, NotificationCategory) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(NotificationCategory.GENERAL) }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard {
            Text("Notify ${user.displayName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(NotificationCategory.entries) { c ->
                    FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.labelEn) })
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = title, onValueChange = { title = it.take(100) }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = body, onValueChange = { body = it.take(600) }, label = { Text("Message") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { onSend(title, body, category) },
                enabled = !isBusy && title.isNotBlank() && body.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) { Text("Send Notification") }
        }
    }
}

@Composable
private fun AdminTicketReplyDialog(
    ticket: SupportTicket,
    messages: List<com.example.data.model.TicketMessage>,
    isLoading: Boolean,
    isBusy: Boolean,
    onRefresh: () -> Unit,
    onReply: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var reply by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        GlassCard(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(ticket.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(ticket.userEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row {
                    IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh") }
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (isLoading) {
                Box(modifier = Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().height(240.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(messages, key = { it.id }) { m ->
                        val isAdmin = m.senderRole == "ADMIN"
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isAdmin) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(if (isAdmin) "Admin" else m.senderName, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Text(m.body, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = reply, onValueChange = { reply = it.take(800) }, label = { Text("Admin Reply") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onReply(reply.trim(), false); reply = "" },
                    enabled = !isBusy && reply.trim().isNotEmpty(),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) { Text("Reply") }
                OutlinedButton(
                    onClick = { onReply(reply.trim(), true); reply = "" },
                    enabled = !isBusy && reply.trim().isNotEmpty(),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) { Text("Reply & Close") }
            }
        }
    }
}
