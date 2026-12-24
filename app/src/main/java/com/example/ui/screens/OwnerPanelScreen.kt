package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppConstants
import com.example.core.UiState
import com.example.data.model.AppConfig
import com.example.data.model.AuditLog
import com.example.data.model.TaskLog
import com.example.data.model.UserProfile
import com.example.data.model.WithdrawRequest
import com.example.data.model.WithdrawStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.WithdrawStatusBadge
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.AmberLight
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.MintSoft
import com.example.ui.viewmodel.OwnerViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerPanelScreen(
    ownerViewModel: OwnerViewModel,
    config: AppConfig,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val usersState by ownerViewModel.usersState.collectAsStateWithLifecycle()
    val withdrawsState by ownerViewModel.withdrawsState.collectAsStateWithLifecycle()
    val auditState by ownerViewModel.auditLogsState.collectAsStateWithLifecycle()
    val selectedUserLogs by ownerViewModel.selectedUserLogs.collectAsStateWithLifecycle()
    val feedback by ownerViewModel.feedback.collectAsStateWithLifecycle()
    val isSaving by ownerViewModel.isSaving.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            ownerViewModel.clearFeedback()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var inspectingUserId by remember { mutableStateOf<String?>(null) }
    var inspectingUserName by remember { mutableStateOf("") }
    var activeWithdraw by remember { mutableStateOf<WithdrawRequest?>(null) }

    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val withdraws = (withdrawsState as? UiState.Success)?.data.orEmpty()
    val auditLogs = (auditState as? UiState.Success)?.data.orEmpty()

    if (activeWithdraw != null) {
        WithdrawDecisionDialog(
            req = activeWithdraw!!,
            onApprove = { note ->
                ownerViewModel.processWithdraw(activeWithdraw!!, true, note)
                activeWithdraw = null
            },
            onReject = { note ->
                ownerViewModel.processWithdraw(activeWithdraw!!, false, note)
                activeWithdraw = null
            },
            onDismiss = { activeWithdraw = null },
        )
    }

    if (inspectingUserId != null) {
        UserLogsDialog(
            userName = inspectingUserName,
            logs = selectedUserLogs,
            onDismiss = { inspectingUserId = null },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("ওনার প্যানেল", fontWeight = FontWeight.Bold)
                        Text(
                            text = AppConstants.OWNER_EMAIL,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("owner_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরে যান")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val tabs = listOf("সারাংশ", "উইথড্র", "ইউজার", "সেটিংস")
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label, maxLines = 1) },
                    )
                }
            }

            when (selectedTab) {
                0 -> OwnerOverviewTab(users = users, withdraws = withdraws, auditLogs = auditLogs, config = config)
                1 -> OwnerWithdrawsTab(
                    withdraws = withdraws,
                    onInspectLogs = { uid, name ->
                        inspectingUserId = uid
                        inspectingUserName = name
                        ownerViewModel.inspectUserLogs(uid)
                    },
                    onReview = { activeWithdraw = it },
                )
                2 -> OwnerUsersTab(
                    users = users,
                    onInspectLogs = { user ->
                        inspectingUserId = user.userId
                        inspectingUserName = user.displayName
                        ownerViewModel.inspectUserLogs(user.userId)
                    },
                    onToggleBan = { ownerViewModel.toggleUserBan(it) },
                    onClearRisk = { ownerViewModel.clearRiskFlag(it) },
                )
                else -> OwnerConfigTab(
                    config = config,
                    isSaving = isSaving,
                    onSave = { ownerViewModel.saveConfig(it) },
                )
            }
        }
    }
}

@Composable
private fun OwnerOverviewTab(
    users: List<UserProfile>,
    withdraws: List<WithdrawRequest>,
    auditLogs: List<AuditLog>,
    config: AppConfig,
) {
    val pending = withdraws.filter { it.resolvedStatus() == WithdrawStatus.PENDING }
    val flagged = users.count { it.riskFlag }
    val banned = users.count { it.banned }
    val totalCoins = users.sumOf { it.coins }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("মোট ইউজার", "${users.size}", Icons.Rounded.People, Modifier.weight(1f))
                MetricTile("পেন্ডিং উইথড্র", "${pending.size}", Icons.Rounded.Payments, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("ওনার মার্জিন", "${config.ownerMarginPercent}%", Icons.Rounded.Shield, Modifier.weight(1f))
                MetricTile("ফ্ল্যাগড / ব্যানড", "$flagged / $banned", Icons.Rounded.Warning, Modifier.weight(1f))
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("মোট সার্কুলেটিং কয়েন", style = MaterialTheme.typography.labelLarge, color = EmeraldDeep)
                    Text("$totalCoins Coins", style = MaterialTheme.typography.headlineMedium, color = EmeraldDeep, fontWeight = FontWeight.Bold)
                    Text(
                        text = "অ্যাড নেটওয়ার্ক: ${config.resolvedAdNetwork().label}  •  PR.SOCIAL টাস্কে কোনো অ্যাড নেই",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldDeep,
                    )
                }
            }
        }
        item {
            Text("সাম্প্রতিক অডিট লগ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (auditLogs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.History,
                    title = "কোনো অডিট লগ নেই",
                    subtitle = "আপনার প্রতিটি অ্যাপ্রুভাল, ব্যান ও কনফিগ আপডেট এখানে রেকর্ড থাকবে।",
                )
            }
        } else {
            items(auditLogs.take(15), key = { it.id }) { log ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(log.action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(log.details, style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = AppConstants.formatDateTime(log.createdAt?.toDate()),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerWithdrawsTab(
    withdraws: List<WithdrawRequest>,
    onInspectLogs: (String, String) -> Unit,
    onReview: (WithdrawRequest) -> Unit,
) {
    var pendingOnly by remember { mutableStateOf(true) }
    val filtered = if (pendingOnly) withdraws.filter { it.resolvedStatus() == WithdrawStatus.PENDING } else withdraws

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = pendingOnly, onClick = { pendingOnly = true }, label = { Text("পেন্ডিং") })
                FilterChip(selected = !pendingOnly, onClick = { pendingOnly = false }, label = { Text("সবগুলো") })
            }
        }
        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "কোনো উইথড্র রিকোয়েস্ট নেই",
                    subtitle = "নতুন বিকাশ/নগদ/USDT রিকোয়েস্ট এলে এখানে দেখা যাবে।",
                )
            }
        } else {
            items(filtered, key = { it.id }) { req ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(req.userName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(req.userEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            WithdrawStatusBadge(req.resolvedStatus())
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${req.resolvedMethod().label}: ${req.accountDetails}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${req.coins} Coins → ${String.format(Locale.US, "%.2f", req.fiatAmount)} ${req.currency}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (req.riskFlag) {
                            Spacer(Modifier.height(4.dp))
                            StatusBadge("RISK FLAGGED", MaterialTheme.colorScheme.errorContainer, ErrorCrimson)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onInspectLogs(req.userId, req.userName) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("টাস্ক লগ")
                            }
                            if (req.resolvedStatus() == WithdrawStatus.PENDING) {
                                Button(
                                    onClick = { onReview(req) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("সিদ্ধান্ত নিন")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerUsersTab(
    users: List<UserProfile>,
    onInspectLogs: (UserProfile) -> Unit,
    onToggleBan: (UserProfile) -> Unit,
    onClearRisk: (UserProfile) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    val filtered = users.filter {
        search.isBlank() || it.displayName.contains(search, true) || it.email.contains(search, true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("নাম বা ইমেইল দিয়ে খুঁজুন") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        items(filtered, key = { it.userId }) { user ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (user.banned) {
                            StatusBadge("BANNED", MaterialTheme.colorScheme.errorContainer, ErrorCrimson)
                        } else if (user.riskFlag) {
                            StatusBadge("RISK", AmberLight, AmberDeep)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "ব্যালেন্স: ${user.coins} • মোট অর্জিত: ${user.totalEarned} • স্ট্রিক: ${user.streakDays}d",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onInspectLogs(user) }, modifier = Modifier.weight(1f)) {
                            Text("লগ")
                        }
                        if (user.riskFlag) {
                            OutlinedButton(onClick = { onClearRisk(user) }, modifier = Modifier.weight(1f)) {
                                Text("ক্লিয়ার")
                            }
                        }
                        Button(
                            onClick = { onToggleBan(user) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (user.banned) EmeraldPrimary else ErrorCrimson,
                            ),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(if (user.banned) Icons.Rounded.CheckCircle else Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (user.banned) "আনব্যান" else "ব্যান")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(8.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WithdrawDecisionDialog(
    req: WithdrawRequest,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("উইথড্র সিদ্ধান্ত") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${req.userName} • ${req.coins} Coins → ${String.format(Locale.US, "%.2f", req.fiatAmount)} ${req.currency}")
                Text("${req.resolvedMethod().label}: ${req.accountDetails}", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("মন্তব্য / ট্রানজেকশন আইডি") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "রিজেক্ট করলে কয়েন স্বয়ংক্রিয়ভাবে ইউজারের ওয়ালেটে ফেরত যাবে।",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onApprove(note.ifBlank { "Paid via ${req.resolvedMethod().label}" }) },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
            ) {
                Text("অ্যাপ্রুভ")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onDismiss) { Text("বাতিল") }
                Button(
                    onClick = { onReject(note.ifBlank { "অ্যাকাউন্ট যাচাইয়ে সমস্যা" }) },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                ) {
                    Text("রিজেক্ট")
                }
            }
        },
    )
}

@Composable
private fun UserLogsDialog(
    userName: String,
    logs: List<TaskLog>,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$userName — টাস্ক ও প্রফিট লগ") },
        text = {
            if (logs.isEmpty()) {
                Text("কোনো টাস্ক লগ পাওয়া যায়নি।")
            } else {
                LazyColumn(
                    modifier = Modifier.height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(logs, key = { it.id }) { log ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "${log.resolvedTaskType().label} • #${log.referenceId.take(14)}",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Text(
                                    text = "Gross: ${log.grossCoins} | ওনার প্রফিট: ${log.ownerProfitCoins} (${log.ownerMarginPercent}%) | ইউজার: +${log.userCoins}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldDeep,
                                )
                                Text(
                                    text = "${AppConstants.formatDateTime(log.createdAt?.toDate())} • Ad=${if (log.adVerified) "Yes" else "No"}",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("বন্ধ করুন")
            }
        },
    )
}
