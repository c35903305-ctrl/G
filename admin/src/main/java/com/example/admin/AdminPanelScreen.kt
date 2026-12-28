package com.example.admin

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.core.AppConstants
import com.example.core.LeafLevels
import com.example.core.ThemeMode
import com.example.data.model.AdNetworkType
import com.example.data.model.NotificationCategory
import com.example.data.model.SupportTicket
import com.example.data.model.TaskType
import com.example.data.model.TicketCategory
import com.example.data.model.TicketMessage
import com.example.data.model.TicketStatus
import com.example.data.model.UserProfile
import com.example.data.model.WithdrawRequest
import com.example.data.model.WithdrawStatus
import com.example.ui.components.AmbientGlassBackground
import com.example.ui.components.CoinPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LeafLevelBadge
import com.example.ui.components.LeafTokenIcon
import com.example.ui.components.NotificationsSheet
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShadowDropdownSelector
import com.example.ui.components.SoftTextField
import com.example.ui.components.StatusChip
import com.example.ui.components.TicketStatusBadge
import com.example.ui.components.WithdrawStatusBadge
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import java.util.Locale

private val adminSendableCategories = listOf(
    NotificationCategory.UPDATE,
    NotificationCategory.GENERAL,
    NotificationCategory.WITHDRAW,
    NotificationCategory.SUPPORT,
)

private fun friendlyTaskName(raw: String): String = when (raw) {
    TaskType.CAPTCHA.name -> "Captcha Challenge"
    TaskType.QUIZ.name -> "Math Quiz"
    TaskType.SCRATCH.name -> "Scratch Card"
    TaskType.CHECK_IN.name -> "Daily Check-In"
    TaskType.SPIN.name -> "Spin Bonus"
    "OFFERWALL" -> "Offerwall.me"
    "SOCIAL" -> "PR.Social (Instagram)"
    else -> raw.replace("_", " ").lowercase(Locale.US).replaceFirstChar { it.uppercase() }
}

private fun friendlyWithdrawAmount(wd: WithdrawRequest): String {
    return if (wd.currency.equals("BDT", ignoreCase = true)) {
        "৳${String.format(Locale.US, "%,.2f", wd.fiatAmount)}"
    } else {
        "${String.format(Locale.US, "%.4f", wd.fiatAmount)} ${wd.currency}"
    }
}

@Composable
fun AdminPanelScreen(
    state: AdminUiState,
    vm: AdminViewModel,
    onSignOut: () -> Unit,
) {
    val mpAlertCount = state.marketplace.disputeCounts.totalOpen + state.marketplace.reportCounts.open
    val tabs = listOf("Overview", if (mpAlertCount > 0) "Tasks ($mpAlertCount)" else "Tasks", "Withdraws", "Users", "Tickets", "Contests", "News", "Notify", "Settings")
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAlertsSheet by remember { mutableStateOf(false) }
    var inspectTargetUser by remember { mutableStateOf<Pair<String, String>?>(null) }
    var directNotifyUser by remember { mutableStateOf<UserProfile?>(null) }
    var adjustBalanceUser by remember { mutableStateOf<UserProfile?>(null) }
    var rejectTargetWithdraw by remember { mutableStateOf<Pair<WithdrawRequest, String>?>(null) }
    var activeTicketId by remember { mutableStateOf<String?>(null) }
    var selectedUserDetailId by remember { mutableStateOf<String?>(null) }
    val snackbarHost = remember { SnackbarHostState() }

    val activeTicket = activeTicketId?.let { id -> state.tickets.firstOrNull { it.id == id } }
    val selectedUserDetail = selectedUserDetailId?.let { id -> state.users.firstOrNull { it.id == id } }

    LaunchedEffect(state.bannerMessage, state.errorMessage) {
        state.bannerMessage?.let { snackbarHost.showSnackbar(it); vm.clearMessages() }
        state.errorMessage?.let { snackbarHost.showSnackbar(it); vm.clearMessages() }
    }

    if (activeTicket != null) {
        BackHandler { activeTicketId = null }
        AmbientGlassBackground {
            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHost) },
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    AdminTicketChatboxScreen(
                        ticket = activeTicket,
                        messages = state.activeTicketMessages,
                        isLoading = state.isLoadingMessages,
                        isBusy = state.isBusy,
                        onBack = { activeTicketId = null },
                        onRefresh = { vm.loadTicketMessages(activeTicket.id) },
                        onReply = { body, close ->
                            vm.replyTicket(activeTicket, body, close) {
                                if (close) activeTicketId = null
                            }
                        },
                        onCloseWithoutReply = {
                            vm.closeTicketWithoutReply(activeTicket)
                        },
                        onReopen = {
                            vm.reopenTicket(activeTicket)
                        },
                    )
                }
            }
        }
        return
    }

    if (selectedUserDetail != null) {
        AmbientGlassBackground {
            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHost) },
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    AdminUserDetailScreen(
                        user = selectedUserDetail,
                        detail = state.userDetail,
                        isBusy = state.isBusy,
                        onBack = { selectedUserDetailId = null },
                        onRefresh = { vm.loadUserDetail(selectedUserDetail.id) },
                        onAdjustBalance = { adjustBalanceUser = selectedUserDetail },
                        onNotify = { directNotifyUser = selectedUserDetail },
                        onClearRisk = { vm.clearRiskFlag(selectedUserDetail) },
                        onBanToggle = { ban -> vm.toggleUserBan(selectedUserDetail, ban) },
                        onOpenTicket = { tk ->
                            vm.refreshTickets()
                            activeTicketId = tk.id
                            vm.loadTicketMessages(tk.id)
                        },
                    )
                }
            }
        }
        directNotifyUser?.let { target ->
            DirectNotifyDialog(
                user = target,
                isBusy = state.isBusy,
                onDismiss = { directNotifyUser = null },
                onSend = { t, b, c -> vm.sendUserNotification(target.id, t, b, c) { directNotifyUser = null } },
            )
        }
        adjustBalanceUser?.let { target ->
            BalanceAdjustmentDialog(
                user = target,
                isBusy = state.isBusy,
                onDismiss = { adjustBalanceUser = null },
                onConfirm = { amount, isAdd, reason ->
                    vm.adjustUserBalance(
                        user = target,
                        amount = amount,
                        isAdd = isAdd,
                        reason = reason,
                    ) { adjustBalanceUser = null }
                },
            )
        }
        return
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
                            Text("Leaf Rewards Admin", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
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
                    0 -> AdminDashboardTab(
                        state = state,
                        onRefreshMarketplace = vm::loadAdminMarketplace,
                        onOpenTab = { idx -> selectedTab = idx },
                    )
                    1 -> AdminMarketplaceTab(
                        mp = state.marketplace,
                        onRefresh = vm::loadAdminMarketplace,
                        onResolveDispute = vm::resolveMarketplaceDispute,
                        onCampaignAction = vm::adminCampaignAction,
                        onResolveReport = vm::resolveMarketplaceReport,
                    )
                    2 -> AdminWithdrawsTab(
                        withdraws = state.withdraws,
                        isBusy = state.isBusy,
                        onInspectUser = { uid, name ->
                            inspectTargetUser = uid to name
                            vm.inspectUserLogs(uid)
                        },
                        onApprove = { wd, note -> vm.processWithdraw(wd, true, note) },
                        onRequestReject = { wd, note -> rejectTargetWithdraw = wd to note },
                    )
                    3 -> AdminUsersTab(
                        users = state.users,
                        isBusy = state.isBusy,
                        onOpenDetails = { u ->
                            selectedUserDetailId = u.id
                            vm.loadUserDetail(u.id)
                        },
                        onAdjustBalance = { adjustBalanceUser = it },
                        onBanToggle = vm::toggleUserBan,
                        onClearRisk = vm::clearRiskFlag,
                        onNotifyUser = { directNotifyUser = it },
                    )
                    4 -> AdminTicketsTab(
                        state = state,
                        onRefresh = vm::refreshTickets,
                        onOpenTicket = { t ->
                            activeTicketId = t.id
                            vm.loadTicketMessages(t.id)
                        },
                    )
                    5 -> AdminContestsTab(
                        state = state,
                        onUpdateSubmission = { sub, status, days, note, onDone ->
                            vm.updateContentSubmission(sub, status, days, note, onDone)
                        },
                        onSaveConfig = vm::saveConfig,
                    )
                    6 -> AdminNewsTab(
                        newsItems = state.newsItems,
                        isBusy = state.isBusy,
                        onCreateNews = { t, b, tag, pinned, sendPush, onDone ->
                            vm.createNewsItem(t, b, tag, pinned, sendPush, onDone)
                        },
                        onTogglePin = vm::toggleNewsPin,
                        onDeleteNews = vm::deleteNewsItem,
                    )
                    7 -> AdminBroadcastTab(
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

    rejectTargetWithdraw?.let { (targetWd, initialNote) ->
        RejectWithdrawDialog(
            request = targetWd,
            initialNote = initialNote,
            isBusy = state.isBusy,
            onDismiss = { rejectTargetWithdraw = null },
            onConfirmReject = { refund, note ->
                vm.processWithdraw(
                    request = targetWd,
                    approve = false,
                    note = note,
                    refundOnReject = refund,
                ) { rejectTargetWithdraw = null }
            },
        )
    }

    adjustBalanceUser?.let { target ->
        BalanceAdjustmentDialog(
            user = target,
            isBusy = state.isBusy,
            onDismiss = { adjustBalanceUser = null },
            onConfirm = { amount, isAdd, reason ->
                vm.adjustUserBalance(
                    user = target,
                    amount = amount,
                    isAdd = isAdd,
                    reason = reason,
                ) { adjustBalanceUser = null }
            },
        )
    }

    inspectTargetUser?.let { (_, userName) ->
        Dialog(onDismissRequest = { inspectTargetUser = null }) {
            GlassCard(elevation = 12.dp) {
                Text("Recent Activity • $userName", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                if (state.inspectedUserLogs.isEmpty()) {
                    Text("No recent task activity found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.inspectedUserLogs, key = { it.id }) { log ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(friendlyTaskName(log.taskType), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                        Text(
                                            text = AppConstants.formatDateTime(log.createdAt?.toDate()),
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
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { inspectTargetUser = null }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text("Close")
                }
            }
        }
    }
}

@Composable
private fun AdminOverviewTab(state: AdminUiState) {
    val pendingWd = state.withdraws.count { it.status == WithdrawStatus.PENDING.name }
    val pendingCoins = state.withdraws.filter { it.status == WithdrawStatus.PENDING.name }.sumOf { it.coins }
    val openTk = state.tickets.count { it.status == TicketStatus.OPEN.name }
    val totalUserCoins = state.users.sumOf { it.coins }
    val adNetworkLabel = AdNetworkType.entries.firstOrNull { it.name == state.config.adNetwork }?.label ?: state.config.adNetwork

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Total Users", AppConstants.formatCoins(state.users.size.toLong()), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                KpiCard("Pending Payouts", "$pendingWd", AmberGold, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Open Tickets", "$openTk", CyberCyan, Modifier.weight(1f))
                KpiCard("User Balances", AppConstants.formatCoins(totalUserCoins), ElectricEmerald, Modifier.weight(1f))
            }
        }
        item {
            GlassCard(accentBorder = AmberGold, elevation = 8.dp) {
                Text("Live System Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(10.dp))
                SummaryRow("USDT → BDT Rate", "৳${String.format(Locale.US, "%.2f", state.usdtToBdtRate)} (${state.rateSource})")
                SummaryRow("Ad Network", adNetworkLabel)
                SummaryRow("Pending Leaves Total", "${AppConstants.formatCoins(pendingCoins)} leaves")
                SummaryRow("App Version Gate", "Min v${state.config.minRequiredVersionCode} • Latest v${state.config.latestVersionName}")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip(
                        text = if (state.config.maintenance) "Maintenance: ON" else "App Status: Live",
                        color = if (state.config.maintenance) RoseError else ElectricEmerald,
                    )
                    StatusChip(
                        text = "Cooldown: ${state.config.cooldownSeconds}s",
                        color = CyberCyan,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun KpiCard(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier, accentBorder = accent, elevation = 7.dp) {
        Text(value, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AdminWithdrawsTab(
    withdraws: List<WithdrawRequest>,
    isBusy: Boolean,
    onInspectUser: (String, String) -> Unit,
    onApprove: (WithdrawRequest, String) -> Unit,
    onRequestReject: (WithdrawRequest, String) -> Unit,
) {
    val filterOptions = listOf("Pending", "Approved", "Rejected", "All")
    var selectedFilter by remember { mutableStateOf("Pending") }
    val filtered = remember(withdraws, selectedFilter) {
        when (selectedFilter) {
            "Pending" -> withdraws.filter { it.status == WithdrawStatus.PENDING.name }
            "Approved" -> withdraws.filter { it.status == WithdrawStatus.APPROVED.name }
            "Rejected" -> withdraws.filter { it.status == WithdrawStatus.REJECTED.name }
            else -> withdraws
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ShadowDropdownSelector(
                label = "Filter Requests",
                items = filterOptions,
                selectedItem = selectedFilter,
                itemLabel = { opt ->
                    val count = when (opt) {
                        "Pending" -> withdraws.count { it.status == WithdrawStatus.PENDING.name }
                        "Approved" -> withdraws.count { it.status == WithdrawStatus.APPROVED.name }
                        "Rejected" -> withdraws.count { it.status == WithdrawStatus.REJECTED.name }
                        else -> withdraws.size
                    }
                    "$opt ($count)"
                },
                onSelect = { selectedFilter = it },
                testTag = "admin_withdraw_filter_dropdown",
            )
        }
        if (filtered.isEmpty()) {
            item { EmptyStateCard(Icons.Filled.AccountBalanceWallet, "No withdrawal requests here.") }
        } else {
            items(filtered, key = { it.id }) { wd ->
                var note by remember(wd.id) { mutableStateOf("") }
                GlassCard(elevation = 7.dp, accentBorder = if (wd.status == WithdrawStatus.PENDING.name) AmberGold else null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(wd.userName.ifBlank { "Player" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("${wd.method} • ${wd.network}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        WithdrawStatusBadge(wd.status)
                    }
                    Spacer(Modifier.height(8.dp))
                    SummaryRow("Account / Wallet", wd.accountDetails)
                    SummaryRow("Payout Amount", friendlyWithdrawAmount(wd))
                    SummaryRow("Leaves", AppConstants.formatCoins(wd.coins))
                    SummaryRow("Requested", AppConstants.formatDateFull(wd.createdAt?.toDate()))
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { onInspectUser(wd.userId, wd.userName.ifBlank { "User" }) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("View User Activity")
                    }
                    if (wd.status == WithdrawStatus.PENDING.name) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it.take(200) },
                            label = { Text("Note for user (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onApprove(wd, note) },
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_approve_wd_btn_${wd.id}"),
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Approve")
                            }
                            Button(
                                onClick = { onRequestReject(wd, note) },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_reject_wd_btn_${wd.id}"),
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reject")
                            }
                        }
                    } else if (wd.ownerNote.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text("Note: ${wd.ownerNote}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    onOpenDetails: (UserProfile) -> Unit,
    onAdjustBalance: (UserProfile) -> Unit,
    onBanToggle: (UserProfile, Boolean) -> Unit,
    onClearRisk: (UserProfile) -> Unit,
    onNotifyUser: (UserProfile) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var limitInput by remember { mutableStateOf("50") }
    var selectedFilter by remember { mutableStateOf("All") }
    var selectedSort by remember { mutableStateOf("Newest") }

    val filterOptions = listOf("All", "Active", "Banned", "Flagged", "Lv 2+", "Has Balance")
    val sortOptions = listOf("Newest", "Highest Balance", "Highest Earned")
    val limitPresets = listOf("10", "25", "50", "100", "All")

    val filteredBeforeLimit = remember(users, searchQuery, selectedFilter, selectedSort) {
        val q = searchQuery.trim().lowercase(Locale.US)
        val matched = users.filter { u ->
            val qMatch = q.isEmpty() ||
                u.displayName.lowercase(Locale.US).contains(q) ||
                u.email.lowercase(Locale.US).contains(q) ||
                u.referralCode.lowercase(Locale.US).contains(q) ||
                u.id.lowercase(Locale.US).contains(q)
            val fMatch = when (selectedFilter) {
                "Active" -> !u.banned
                "Banned" -> u.banned
                "Flagged" -> u.riskFlag
                "Lv 2+" -> LeafLevels.resolve(u.totalEarned).current.level >= 2
                "Has Balance" -> u.coins > 0L
                else -> true
            }
            qMatch && fMatch
        }
        when (selectedSort) {
            "Highest Balance" -> matched.sortedByDescending { it.coins }
            "Highest Earned" -> matched.sortedByDescending { it.totalEarned }
            else -> matched.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    val numericLimit = limitInput.trim().toIntOrNull()?.takeIf { it > 0 }
    val displayedUsers = remember(filteredBeforeLimit, numericLimit) {
        if (numericLimit != null) filteredBeforeLimit.take(numericLimit) else filteredBeforeLimit
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it.take(80) },
                placeholder = { Text("Search name, email, code, or UID") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search users") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("admin_user_search_input"),
            )
        }
        // Range / Limit + Sort + Filter Controls
        item {
            GlassCard(cornerRadius = 18.dp, elevation = 4.dp, contentPadding = PaddingValues(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = limitInput,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }.take(4)
                            limitInput = clean
                        },
                        label = { Text("Show Range") },
                        placeholder = { Text("e.g. 10") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.9f).testTag("admin_user_range_input"),
                    )
                    Box(modifier = Modifier.weight(1.3f)) {
                        ShadowDropdownSelector(
                            label = "Sort By",
                            items = sortOptions,
                            selectedItem = selectedSort,
                            itemLabel = { it },
                            onSelect = { selectedSort = it },
                            testTag = "admin_user_sort_dropdown",
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    limitPresets.forEach { preset ->
                        val active = (preset == "All" && numericLimit == null) || limitInput == preset
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { limitInput = if (preset == "All") "" else preset }
                                .testTag("admin_range_preset_${preset.lowercase(Locale.US)}"),
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    filterOptions.forEach { opt ->
                        val active = selectedFilter == opt
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) ElectricEmerald else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedFilter = opt }
                                .testTag("admin_user_filter_${opt.lowercase(Locale.US).replace(" ", "_").replace("+", "p")}"),
                        ) {
                            Text(
                                text = opt,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
        item {
            Text(
                text = "Showing ${displayedUsers.size} of ${filteredBeforeLimit.size} matched (${users.size} total)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (displayedUsers.isEmpty()) {
            item { EmptyStateCard(Icons.Filled.Search, "No users match your filter/range.") }
        } else {
            items(displayedUsers, key = { it.id }) { u ->
                val lvl = LeafLevels.resolve(u.totalEarned).current
                GlassCard(
                    elevation = 7.dp,
                    accentBorder = if (u.banned) RoseError else null,
                    onClick = { onOpenDetails(u) },
                    modifier = Modifier.testTag("admin_user_card_${u.id}"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LeafLevelBadge(level = lvl, size = 44.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(u.displayName.ifBlank { "Player" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text(u.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Lv ${lvl.level} • ${lvl.nameEn}", style = MaterialTheme.typography.labelSmall, color = lvl.primaryColor, fontWeight = FontWeight.Bold)
                        }
                        CoinPill(AppConstants.formatCoins(u.coins))
                    }
                    Spacer(Modifier.height(8.dp))
                    SummaryRow("Total Earned", "${AppConstants.formatCoins(u.totalEarned)} leaves")
                    SummaryRow("Referrals", "${u.referralCount} (${AppConstants.formatCoins(u.referralIncome)} leaves)")
                    SummaryRow("Joined", AppConstants.formatDateFull(u.createdAt?.toDate()))
                    if (u.banned || u.riskFlag) {
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (u.banned) StatusChip("Suspended", RoseError)
                            if (u.riskFlag) StatusChip("Flagged", AmberGold)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onOpenDetails(u) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_view_user_btn_${u.id}"),
                        ) {
                            Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("View Details")
                        }
                        OutlinedButton(
                            onClick = { onAdjustBalance(u) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_adjust_balance_btn_${u.id}"),
                        ) {
                            Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Adjust")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onNotifyUser(u) }, modifier = Modifier.weight(1f).height(48.dp)) {
                            Icon(Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Notify")
                        }
                        Button(
                            onClick = { onBanToggle(u, !u.banned) },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = if (u.banned) ElectricEmerald else RoseError),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (u.banned) "Restore" else "Ban")
                        }
                    }
                    if (u.riskFlag) {
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = { onClearRisk(u) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text("Clear Risk Flag")
                        }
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
                subtitle = "Tap any ticket to open chatbox",
                trailing = { IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh tickets") } },
            )
        }
        if (state.isLoadingTickets) {
            item { Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        } else if (state.tickets.isEmpty()) {
            item { EmptyStateCard(Icons.Filled.SupportAgent, "No tickets submitted yet.") }
        } else {
            items(state.tickets, key = { it.id }) { t ->
                val catLabel = TicketCategory.entries.firstOrNull { it.name == t.category }?.labelEn ?: t.category
                GlassCard(elevation = 6.dp, onClick = { onOpenTicket(t) }) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(t.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.width(8.dp))
                        TicketStatusBadge(t.status)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("${t.userName.ifBlank { "Player" }} • $catLabel", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(2.dp))
                    Text(t.lastMessage, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Text(AppConstants.formatDateTime(t.updatedAt?.toDate() ?: t.createdAt?.toDate()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun AdminTicketChatboxScreen(
    ticket: SupportTicket,
    messages: List<TicketMessage>,
    isLoading: Boolean,
    isBusy: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onReply: (String, Boolean) -> Unit,
    onCloseWithoutReply: () -> Unit,
    onReopen: () -> Unit,
) {
    val dark = isAppDarkTheme()
    var reply by remember { mutableStateOf("") }
    val isClosed = ticket.status == TicketStatus.CLOSED.name
    val listState = rememberLazyListState()
    val catLabel = TicketCategory.entries.firstOrNull { it.name == ticket.category }?.labelEn ?: ticket.category

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("admin_chatbox_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(ticket.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${ticket.userName.ifBlank { "Player" }} • $catLabel", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                TicketStatusBadge(ticket.status)
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(messages, key = { it.id }) { m ->
                        val isAdmin = m.senderRole == "ADMIN"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isAdmin) Arrangement.End else Arrangement.Start,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 18.dp,
                                    topEnd = 18.dp,
                                    bottomStart = if (isAdmin) 18.dp else 4.dp,
                                    bottomEnd = if (isAdmin) 4.dp else 18.dp,
                                ),
                                color = if (isAdmin) {
                                    if (dark) Color(0xFF15382B) else Color(0xFF176B4D)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                shadowElevation = 3.dp,
                                modifier = Modifier.fillMaxWidth(0.8f),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                    Text(
                                        text = if (isAdmin) "You (Admin)" else m.senderName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAdmin) Color(0xFFF3D9A4) else MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = m.body,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (isAdmin) Color.White else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = AppConstants.formatDateTime(m.createdAt?.toDate()),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isAdmin) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = reply,
                        onValueChange = { reply = it.take(800) },
                        placeholder = { Text("Write reply to user...") },
                        shape = RoundedCornerShape(22.dp),
                        maxLines = 4,
                        modifier = Modifier.weight(1f).testTag("admin_chatbox_input"),
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = CircleShape,
                        color = if (!isBusy && reply.trim().isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(48.dp),
                    ) {
                        IconButton(
                            onClick = {
                                if (reply.trim().isNotEmpty()) {
                                    onReply(reply.trim(), false)
                                    reply = ""
                                }
                            },
                            enabled = !isBusy && reply.trim().isNotEmpty(),
                            modifier = Modifier.testTag("admin_chatbox_send_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send Reply",
                                tint = if (!isBusy && reply.trim().isNotEmpty()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                if (isClosed) {
                    Button(
                        onClick = onReopen,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_ticket_reopen_btn"),
                    ) {
                        Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reopen Ticket")
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (reply.trim().isNotEmpty()) {
                                    onReply(reply.trim(), true)
                                    reply = ""
                                }
                            },
                            enabled = !isBusy && reply.trim().isNotEmpty(),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_reply_and_close_btn"),
                        ) {
                            Text("Reply & Close", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onCloseWithoutReply,
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_close_no_reply_btn"),
                        ) {
                            Text("Close Ticket", color = RoseError, maxLines = 1)
                        }
                    }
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
        GlassCard(accentBorder = MaterialTheme.colorScheme.primary, elevation = 8.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Global Push Broadcast", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            ShadowDropdownSelector(
                label = "Category",
                items = adminSendableCategories,
                selectedItem = category,
                itemLabel = { it.labelEn },
                onSelect = { category = it },
                testTag = "admin_broadcast_category_dropdown",
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = title, onValueChange = { title = it.take(100) }, label = { Text("Title") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = body, onValueChange = { body = it.take(600) }, label = { Text("Message Body") }, minLines = 3, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { onSendGlobal(title, body, category); title = ""; body = "" },
                enabled = !isBusy && title.isNotBlank() && body.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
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
        GlassCard(elevation = 12.dp) {
            Text("Notify ${user.displayName.ifBlank { "User" }}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            ShadowDropdownSelector(
                label = "Category",
                items = adminSendableCategories,
                selectedItem = category,
                itemLabel = { it.labelEn },
                onSelect = { category = it },
                testTag = "admin_direct_category_dropdown",
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = title, onValueChange = { title = it.take(100) }, label = { Text("Title") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = body, onValueChange = { body = it.take(600) }, label = { Text("Message") }, minLines = 3, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { onSend(title, body, category) },
                enabled = !isBusy && title.isNotBlank() && body.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) { Text("Send Notification") }
        }
    }
}

@Composable
private fun RejectWithdrawDialog(
    request: WithdrawRequest,
    initialNote: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmReject: (refund: Boolean, note: String) -> Unit,
) {
    var refundLeaves by remember(request.id) { mutableStateOf(true) }
    var note by remember(request.id) { mutableStateOf(initialNote) }
    val dark = isAppDarkTheme()
    val leavesFmt = AppConstants.formatCoins(request.coins)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        GlassCard(
            elevation = 12.dp,
            accentBorder = RoseError,
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Reject Withdrawal",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${request.userName.ifBlank { "Player" }} • ${request.method} • $leavesFmt leaves",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }

                // Option 1: Refund leaves back to balance
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (refundLeaves) {
                        ElectricEmerald.copy(alpha = if (dark) 0.18f else 0.10f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    },
                    border = BorderStroke(
                        width = if (refundLeaves) 1.5.dp else 1.dp,
                        color = if (refundLeaves) ElectricEmerald else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { refundLeaves = true }
                        .testTag("admin_reject_option_refund"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = refundLeaves,
                            onClick = { refundLeaves = true },
                            colors = RadioButtonDefaults.colors(selectedColor = ElectricEmerald),
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Refund Leaves to User",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Return $leavesFmt leaves back to the user's wallet balance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Option 2: Permanently discard without refund
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (!refundLeaves) {
                        RoseError.copy(alpha = if (dark) 0.20f else 0.10f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    },
                    border = BorderStroke(
                        width = if (!refundLeaves) 1.5.dp else 1.dp,
                        color = if (!refundLeaves) RoseError else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { refundLeaves = false }
                        .testTag("admin_reject_option_discard"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = !refundLeaves,
                            onClick = { refundLeaves = false },
                            colors = RadioButtonDefaults.colors(selectedColor = RoseError),
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = RoseError, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Reject & Discard (No Refund)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = RoseError,
                                )
                            }
                            Text(
                                text = "Permanently cancel without returning $leavesFmt leaves.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(240) },
                    label = { Text("Reason / note for user (optional)") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_reject_reason_input"),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { onConfirmReject(refundLeaves, note) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = if (refundLeaves) AmberGold else RoseError),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("admin_confirm_reject_btn"),
                    ) {
                        Text(
                            text = if (refundLeaves) "Reject & Refund" else "Reject (Discard)",
                            maxLines = 1,
                            color = if (refundLeaves) Color(0xFF1F1600) else Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BalanceAdjustmentDialog(
    user: UserProfile,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (amount: Long, isAdd: Boolean, reason: String) -> Unit,
) {
    var isAdd by remember(user.id) { mutableStateOf(true) }
    var amountStr by remember(user.id) { mutableStateOf("") }
    var reason by remember(user.id) { mutableStateOf("") }
    val dark = isAppDarkTheme()

    val amount = amountStr.toLongOrNull() ?: 0L
    val projectedBalance = if (isAdd) user.coins + amount else user.coins - amount
    val canSubmit = !isBusy && amount > 0L && projectedBalance >= 0L && projectedBalance <= 100_000_000L
    val quickAmounts = listOf(50L, 100L, 500L, 1000L)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        GlassCard(
            elevation = 12.dp,
            accentBorder = if (isAdd) ElectricEmerald else RoseError,
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Balance Adjustment",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${user.displayName.ifBlank { "Player" }} • ${user.email}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }

                // Current Balance Banner
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Current Balance", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LeafTokenIcon(size = 20.dp)
                            Text(
                                text = "${AppConstants.formatCoins(user.coins)} leaves",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                // Add vs Deduct Segmented Toggle
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isAdd) ElectricEmerald else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { isAdd = true }
                            .testTag("admin_adjust_mode_add"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = null,
                                tint = if (isAdd) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Add Leaves",
                                fontWeight = FontWeight.Bold,
                                color = if (isAdd) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (!isAdd) RoseError else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { isAdd = false }
                            .testTag("admin_adjust_mode_deduct"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                Icons.Filled.Remove,
                                contentDescription = null,
                                tint = if (!isAdd) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Deduct Leaves",
                                fontWeight = FontWeight.Bold,
                                color = if (!isAdd) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                SoftTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it.filter(Char::isDigit).take(9) },
                    label = if (isAdd) "Amount to Add (Leaves)" else "Amount to Deduct (Leaves)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    testTag = "admin_adjust_amount_input",
                    modifier = Modifier.fillMaxWidth(),
                )

                // Quick Amount Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    quickAmounts.forEach { preset ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isAdd) {
                                ElectricEmerald.copy(alpha = if (dark) 0.2f else 0.12f)
                            } else {
                                RoseError.copy(alpha = if (dark) 0.2f else 0.12f)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { amountStr = preset.toString() },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${if (isAdd) "+" else "-"}$preset",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAdd) {
                                        if (dark) Color(0xFF7FE0B6) else ElectricEmerald
                                    } else {
                                        RoseError
                                    },
                                )
                            }
                        }
                    }
                }

                // Live Preview
                if (amount > 0L) {
                    val invalid = projectedBalance < 0L
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (invalid) {
                            RoseError.copy(alpha = 0.14f)
                        } else if (isAdd) {
                            ElectricEmerald.copy(alpha = 0.12f)
                        } else {
                            AmberGold.copy(alpha = 0.16f)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (invalid) {
                                "Insufficient balance! User only has ${AppConstants.formatCoins(user.coins)} leaves."
                            } else {
                                "New Balance Preview: ${AppConstants.formatCoins(user.coins)} → ${AppConstants.formatCoins(projectedBalance)} leaves"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (invalid) RoseError else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(240) },
                    label = { Text("Reason (sent in user notification)") },
                    placeholder = { Text(if (isAdd) "e.g. Referral bonus / reward correction" else "e.g. Duplicate claim correction") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_adjust_reason_input"),
                )

                Text(
                    text = "User will automatically receive an in-app & push notification about this balance adjustment.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { onConfirm(amount, isAdd, reason) },
                        enabled = canSubmit,
                        colors = ButtonDefaults.buttonColors(containerColor = if (isAdd) ElectricEmerald else RoseError),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("admin_adjust_confirm_btn"),
                    ) {
                        Text(
                            text = if (isAdd) "Add & Notify" else "Deduct & Notify",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

