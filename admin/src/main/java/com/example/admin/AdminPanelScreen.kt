package com.example.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.admin.mfs.AdminMfsVerificationScreen
import com.example.admin.mfs.MfsSmsPreferences
import com.example.admin.mfs.MfsSmsSyncWorker
import com.example.core.ThemeMode
import com.example.data.model.ContentSubmissionStatus
import com.example.data.model.TicketStatus
import com.example.data.model.UserProfile
import com.example.data.model.WithdrawRequest
import com.example.data.model.WithdrawStatus
import com.example.ui.components.AmbientGlassBackground
import com.example.ui.components.NotificationsSheet
import com.example.ui.theme.RoseError
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.launch

@Composable
fun AdminPanelScreen(
    state: AdminUiState,
    vm: AdminViewModel,
    onSignOut: () -> Unit,
) {
    var activeRoute by remember { mutableStateOf(AdminRoute.DASHBOARD) }
    var showAlertsSheet by remember { mutableStateOf(false) }
    var inspectTargetUser by remember { mutableStateOf<Pair<String, String>?>(null) }
    var directNotifyUser by remember { mutableStateOf<UserProfile?>(null) }
    var adjustBalanceUser by remember { mutableStateOf<UserProfile?>(null) }
    var rejectTargetWithdraw by remember { mutableStateOf<Pair<WithdrawRequest, String>?>(null) }
    var activeTicketId by remember { mutableStateOf<String?>(null) }
    var selectedUserDetailId by remember { mutableStateOf<String?>(null) }
    val snackbarHost = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val activeTicket = remember(activeTicketId, state.tickets) {
        activeTicketId?.let { id -> state.tickets.firstOrNull { it.id == id } }
    }
    val selectedUserDetail = remember(selectedUserDetailId, state.users) {
        selectedUserDetailId?.let { id -> state.users.firstOrNull { it.id == id } }
    }

    val mpAlertCount = remember(
        state.marketplace.disputeCounts.totalOpen,
        state.marketplace.reportCounts.open,
        state.marketplace.pendingSubmissions.size,
    ) {
        state.marketplace.disputeCounts.totalOpen + state.marketplace.reportCounts.open + state.marketplace.pendingSubmissions.size
    }
    val pendingWdCount = remember(state.withdraws) {
        state.withdraws.count { it.status == WithdrawStatus.PENDING.name }
    }
    val openTicketCount = remember(state.tickets) {
        state.tickets.count { it.status == TicketStatus.OPEN.name }
    }
    val pendingContestCount = remember(state.contentSubmissions) {
        state.contentSubmissions.count { it.status == ContentSubmissionStatus.OBSERVING.name }
    }
    val moreBadgeCount = openTicketCount + pendingContestCount

    val isTopLevel = activeRoute == AdminRoute.DASHBOARD ||
        activeRoute == AdminRoute.MARKETPLACE ||
        activeRoute == AdminRoute.WITHDRAWS ||
        activeRoute == AdminRoute.MORE

    LaunchedEffect(state.bannerMessage, state.errorMessage) {
        state.bannerMessage?.let { snackbarHost.showSnackbar(it); vm.clearMessages() }
        state.errorMessage?.let { snackbarHost.showSnackbar(it); vm.clearMessages() }
    }

    LaunchedEffect(state.config.workerUrl) {
        if (state.config.workerUrl.isNotBlank()) {
            MfsSmsPreferences.saveWorkerUrl(context, state.config.workerUrl)
        }
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
            if (!token.isNullOrBlank()) {
                MfsSmsPreferences.saveFcmToken(context, token)
                MfsSmsSyncWorker.enqueueNow(context)
            }
        }
    }

    // 1) Full-screen Ticket Chatbox
    if (activeTicket != null) {
        BackHandler { activeTicketId = null }
        AmbientGlassBackground {
            Scaffold(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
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
                        onCloseWithoutReply = { vm.closeTicketWithoutReply(activeTicket) },
                        onReopen = { vm.reopenTicket(activeTicket) },
                    )
                }
            }
        }
        return
    }

    // 2) Full-screen User Detail
    if (selectedUserDetail != null) {
        BackHandler { selectedUserDetailId = null }
        AmbientGlassBackground {
            Scaffold(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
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
                    vm.adjustUserBalance(target, amount, isAdd, reason) { adjustBalanceUser = null }
                },
                coinsPerUsd = state.config.coinsPerUsd,
            )
        }
        return
    }

    // Back navigation from sub-screens back to More hub
    if (!isTopLevel) {
        BackHandler { activeRoute = AdminRoute.MORE }
    } else if (activeRoute != AdminRoute.DASHBOARD) {
        BackHandler { activeRoute = AdminRoute.DASHBOARD }
    }

    AmbientGlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            snackbarHost = { SnackbarHost(snackbarHost) },
            bottomBar = {
                if (isTopLevel) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        tonalElevation = 6.dp,
                    ) {
                        NavigationBarItem(
                            selected = activeRoute == AdminRoute.DASHBOARD,
                            onClick = { activeRoute = AdminRoute.DASHBOARD },
                            icon = { Icon(Icons.Filled.Dashboard, contentDescription = "Overview") },
                            label = { Text("Home", maxLines = 1) },
                            modifier = Modifier.testTag("admin_nav_dashboard"),
                        )
                        NavigationBarItem(
                            selected = activeRoute == AdminRoute.MARKETPLACE,
                            onClick = { activeRoute = AdminRoute.MARKETPLACE },
                            icon = {
                                BadgedBox(badge = { if (mpAlertCount > 0) Badge { Text(mpAlertCount.coerceAtMost(99).toString()) } }) {
                                    Icon(Icons.Filled.Gavel, contentDescription = "Tasks")
                                }
                            },
                            label = { Text("Tasks", maxLines = 1) },
                            modifier = Modifier.testTag("admin_nav_tasks"),
                        )
                        NavigationBarItem(
                            selected = activeRoute == AdminRoute.WITHDRAWS,
                            onClick = { activeRoute = AdminRoute.WITHDRAWS },
                            icon = {
                                BadgedBox(badge = { if (pendingWdCount > 0) Badge { Text(pendingWdCount.coerceAtMost(99).toString()) } }) {
                                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = "Payouts")
                                }
                            },
                            label = { Text("Payouts", maxLines = 1) },
                            modifier = Modifier.testTag("admin_nav_payouts"),
                        )
                        NavigationBarItem(
                            selected = activeRoute == AdminRoute.MORE,
                            onClick = { activeRoute = AdminRoute.MORE },
                            icon = {
                                BadgedBox(badge = { if (moreBadgeCount > 0) Badge { Text(moreBadgeCount.coerceAtMost(99).toString()) } }) {
                                    Icon(Icons.Filled.GridView, contentDescription = "More")
                                }
                            },
                            label = { Text("More", maxLines = 1) },
                            modifier = Modifier.testTag("admin_nav_more"),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                // Header changes cleanly for top-level vs dedicated sub-screens
                if (isTopLevel) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (activeRoute == AdminRoute.DASHBOARD) "Leaf Rewards Admin" else activeRoute.label,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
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
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { activeRoute = AdminRoute.MORE }, modifier = Modifier.testTag("admin_subscreen_back_btn")) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to More")
                            }
                            Text(
                                text = activeRoute.label,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // Only the active screen is composed in memory at any moment (prevents cross-tab lag)
                when (activeRoute) {
                    AdminRoute.DASHBOARD -> AdminDashboardTab(
                        state = state,
                        onRefreshMarketplace = vm::loadAdminMarketplace,
                        onOpenTab = { idx ->
                            activeRoute = when (idx) {
                                1 -> AdminRoute.MARKETPLACE
                                2 -> AdminRoute.WITHDRAWS
                                3 -> AdminRoute.USERS
                                4 -> AdminRoute.TICKETS
                                5 -> AdminRoute.CONTESTS
                                6 -> AdminRoute.NEWS
                                7 -> AdminRoute.BROADCAST
                                8 -> AdminRoute.SETTINGS
                                9 -> AdminRoute.ROADMAP
                                10 -> AdminRoute.WITHDRAW_METHODS
                                else -> AdminRoute.DASHBOARD
                            }
                        },
                    )
                    AdminRoute.MARKETPLACE -> AdminMarketplaceTab(
                        mp = state.marketplace,
                        onRefresh = vm::loadAdminMarketplace,
                        onResolveDispute = vm::resolveMarketplaceDispute,
                        onCampaignAction = vm::adminCampaignAction,
                        onResolveReport = vm::resolveMarketplaceReport,
                        onReviewSubmission = vm::reviewMarketplaceSubmission,
                        onOpenCampaignSubmissions = vm::loadAdminCampaignSubmissions,
                        onCloseCampaignSubmissions = vm::clearAdminCampaignSubmissions,
                    )
                    AdminRoute.WITHDRAWS -> AdminWithdrawsScreen(
                        withdraws = state.withdraws,
                        isBusy = state.isBusy,
                        onInspectUser = { uid, name ->
                            inspectTargetUser = uid to name
                            vm.inspectUserLogs(uid)
                        },
                        onApprove = { wd, note -> vm.processWithdraw(wd, true, note) },
                        onRequestReject = { wd, note -> rejectTargetWithdraw = wd to note },
                    )
                    AdminRoute.MORE -> AdminMoreScreen(
                        totalUsers = state.users.size,
                        openTickets = openTicketCount,
                        pendingContests = pendingContestCount,
                        newsCount = state.newsItems.size,
                        roadmapCount = state.roadmapItems.size,
                        maintenance = state.config.maintenance,
                        onNavigate = { route -> activeRoute = route },
                    )
                    AdminRoute.USERS -> AdminUsersScreen(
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
                    AdminRoute.TICKETS -> AdminTicketsScreen(
                        tickets = state.tickets,
                        isLoadingTickets = state.isLoadingTickets,
                        onRefresh = vm::refreshTickets,
                        onOpenTicket = { t ->
                            activeTicketId = t.id
                            vm.loadTicketMessages(t.id)
                        },
                    )
                    AdminRoute.CONTESTS -> AdminContestsTab(
                        state = state,
                        onUpdateSubmission = { sub, status, days, note, onDone ->
                            vm.updateContentSubmission(sub, status, days, note, onDone)
                        },
                        onSaveConfig = vm::saveConfig,
                    )
                    AdminRoute.NEWS -> AdminNewsTab(
                        newsItems = state.newsItems,
                        isBusy = state.isBusy,
                        onCreateNews = { t, b, tag, pinned, sendPush, onDone ->
                            vm.createNewsItem(t, b, tag, pinned, sendPush, onDone)
                        },
                        onTogglePin = vm::toggleNewsPin,
                        onDeleteNews = vm::deleteNewsItem,
                    )
                    AdminRoute.ROADMAP -> AdminRoadmapScreen(
                        items = state.roadmapItems,
                        isLoading = state.isLoadingRoadmap,
                        isBusy = state.isBusy,
                        onRefresh = vm::loadRoadmap,
                        onSave = vm::saveRoadmapItem,
                        onDelete = vm::deleteRoadmapItem,
                    )
                    AdminRoute.WITHDRAW_METHODS -> AdminWithdrawMethodsScreen(
                        config = state.config,
                        isBusy = state.isBusy,
                        onSaveConfig = vm::saveConfig,
                    )
                    AdminRoute.PAYMENT_VERIFICATION -> AdminMfsVerificationScreen(
                        workerUrl = state.config.workerUrl,
                        onShowMessage = { msg ->
                            scope.launch { snackbarHost.showSnackbar(msg) }
                        },
                    )
                    AdminRoute.BROADCAST -> AdminBroadcastScreen(
                        isBusy = state.isBusy,
                        onSendGlobal = { t, b, c -> vm.sendGlobalNotification(t, b, c) },
                    )
                    AdminRoute.SETTINGS -> AdminSettingsTab(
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
                vm.processWithdraw(targetWd, false, note, refundOnReject = refund) {
                    rejectTargetWithdraw = null
                }
            },
        )
    }

    adjustBalanceUser?.let { target ->
        BalanceAdjustmentDialog(
            user = target,
            isBusy = state.isBusy,
            onDismiss = { adjustBalanceUser = null },
            onConfirm = { amount, isAdd, reason ->
                vm.adjustUserBalance(target, amount, isAdd, reason) { adjustBalanceUser = null }
            },
            coinsPerUsd = state.config.coinsPerUsd,
        )
    }

    inspectTargetUser?.let { (_, userName) ->
        InspectUserLogsDialog(
            userName = userName,
            logs = state.inspectedUserLogs,
            onDismiss = { inspectTargetUser = null },
        )
    }
}
