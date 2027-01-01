package com.example.admin.mfs

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.remote.BackendApiClient
import com.example.ui.components.GlassCard
import com.example.ui.components.SoftTextField
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BkashPink = Color(0xFFE2136E)
private val NagadOrange = Color(0xFFF37021)

@Composable
fun AdminMfsVerificationScreen(
    workerUrl: String,
    onShowMessage: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val dark = isAppDarkTheme()
    val dao = remember(ctx) { MfsSmsDatabase.getInstance(ctx).smsDao() }

    val pendingLocal by dao.observePendingCount().collectAsStateWithLifecycle(initialValue = 0)
    val syncedLocal by dao.observeSyncedCount().collectAsStateWithLifecycle(initialValue = 0)
    val failedLocal by dao.observeFailedCount().collectAsStateWithLifecycle(initialValue = 0)

    val clipboard = LocalClipboardManager.current
    var tab by remember { mutableIntStateOf(0) } // 0=Dashboard, 1=Transactions, 2=SMS Inbox, 3=Senders, 4=Add SMS
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var overview by remember { mutableStateOf(MfsOverviewData()) }

    var monitoringEnabled by remember { mutableStateOf(MfsSmsPreferences.isMonitoringEnabled(ctx)) }
    var syncingNow by remember { mutableStateOf(false) }
    var lastSyncSummary by remember { mutableStateOf<String?>(null) }
    var lastSyncIsError by remember { mutableStateOf(false) }
    var showPermissionRationale by remember { mutableStateOf(false) }
    var hasSmsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val receiveGranted = grants[Manifest.permission.RECEIVE_SMS] == true
        hasSmsPermission = receiveGranted
        if (receiveGranted) {
            monitoringEnabled = true
            MfsSmsPreferences.setMonitoringEnabled(ctx, true)
            MfsSmsSyncWorker.enqueueNow(ctx)
            onShowMessage("SMS monitoring enabled for trusted bKash & Nagad senders.")
        } else {
            monitoringEnabled = false
            MfsSmsPreferences.setMonitoringEnabled(ctx, false)
            onShowMessage("SMS permission is required for automatic verification.")
        }
    }

    fun loadOverview() {
        loading = true
        scope.launch {
            if (workerUrl.isNotBlank()) {
                BackendApiClient.workerUrl = workerUrl.trim().trimEnd('/')
                MfsSmsPreferences.saveWorkerUrl(ctx, workerUrl)
            }
            BackendApiClient.post("/api/admin/mfs/overview", JSONObject())
                .onSuccess { res ->
                    if (res.optBoolean("ok", false)) {
                        val parsed = parseMfsOverview(res)
                        overview = parsed
                        // Keep local SMS receiver cache strictly synced with server Trusted Sender List
                        MfsSmsPreferences.saveTrustedSenders(
                            ctx,
                            parsed.trustedSenders.map {
                                CachedTrustedSender(it.id, it.provider, it.senderId, it.label, it.enabled)
                            },
                        )
                        // Automatically sync missed trusted SMS whenever status overview is checked
                        if (AdminSmsInboxReader.hasReadSmsPermission(ctx) && parsed.trustedSenders.any { it.enabled } && !syncingNow) {
                            MfsSmsSyncWorker.enqueueNow(ctx, pingId = "status_check_${System.currentTimeMillis()}")
                        }
                    } else {
                        onShowMessage(res.optString("error").ifBlank { "Could not load payment verification." })
                    }
                }
                .onFailure { onShowMessage(it.message ?: "Failed to load payment verification.") }
            loading = false
        }
    }

    LaunchedEffect(workerUrl) {
        if (workerUrl.isNotBlank()) MfsSmsPreferences.saveWorkerUrl(ctx, workerUrl)
        loadOverview()
    }

    // Filters & details modal state
    var txFilter by remember { mutableStateOf("ALL") }
    var txSearch by remember { mutableStateOf("") }
    var selectedRecord by remember { mutableStateOf<MfsUnifiedRecord?>(null) }

    // Sender form state
    var senderProvider by remember { mutableStateOf("BKASH") }
    var senderIdInput by remember { mutableStateOf("") }
    var senderLabelInput by remember { mutableStateOf("") }

    // SMS Inbox viewer state (reads device SMS strictly for owner inspection)
    var hasReadSmsPerm by remember { mutableStateOf(AdminSmsInboxReader.hasReadSmsPermission(ctx)) }
    var inboxLoading by remember { mutableStateOf(false) }
    var inboxItems by remember { mutableStateOf<List<DeviceSmsItem>>(emptyList()) }
    var inboxSearch by remember { mutableStateOf("") }
    var selectedSms by remember { mutableStateOf<DeviceSmsItem?>(null) }

    fun loadDeviceSmsInbox() {
        hasReadSmsPerm = AdminSmsInboxReader.hasReadSmsPermission(ctx)
        if (!hasReadSmsPerm) return
        inboxLoading = true
        scope.launch {
            AdminSmsInboxReader.loadRecentInbox(ctx, limit = 200)
                .onSuccess { inboxItems = it }
                .onFailure { onShowMessage(it.message ?: "Could not read SMS inbox.") }
            inboxLoading = false
        }
    }

    fun runManualTrustedSync() {
        if (syncingNow) return
        if (!AdminSmsInboxReader.hasReadSmsPermission(ctx)) {
            showPermissionRationale = true
            return
        }
        syncingNow = true
        lastSyncSummary = null
        lastSyncIsError = false
        scope.launch {
            val result = MfsSmsSyncEngine.syncNow(
                context = ctx,
                manual = true,
                pingId = "manual_${System.currentTimeMillis()}",
                workerUrlOverride = workerUrl,
            )
            val msg = result.summaryMessage()
            lastSyncSummary = msg
            lastSyncIsError = !result.ok
            onShowMessage(msg)
            syncingNow = false
            loadOverview()
        }
    }

    LaunchedEffect(tab) {
        if (tab == 2) loadDeviceSmsInbox()
    }

    // Missing SMS Entry form state (records UNMATCHED SMS; user verifies via TrxID!)
    var manualProvider by remember { mutableStateOf("BKASH") }
    var manualAmountBdt by remember { mutableStateOf("") }
    var manualTrxId by remember { mutableStateOf("") }
    var manualSenderAddr by remember { mutableStateOf("") }
    var manualRefCode by remember { mutableStateOf("") }
    var manualNotes by remember { mutableStateOf("") }

    fun addSenderFromInbox(provider: String, senderId: String) {
        val cleanId = senderId.trim()
        if (cleanId.isBlank()) return
        busy = true
        scope.launch {
            BackendApiClient.post(
                "/api/admin/mfs/senders/save",
                JSONObject()
                    .put("provider", provider)
                    .put("senderId", cleanId)
                    .put("label", "$provider SMS")
                    .put("enabled", true),
            ).onSuccess { res ->
                if (res.optBoolean("ok", false)) {
                    onShowMessage("Added '$cleanId' as trusted $provider sender!")
                    selectedSms = null
                    loadOverview()
                } else {
                    onShowMessage(res.optString("error").ifBlank { "Could not save sender." })
                }
            }.onFailure { onShowMessage(it.message ?: "Could not save sender.") }
            busy = false
        }
    }

    if (showPermissionRationale) {
        AlertDialog(
            onDismissRequest = { showPermissionRationale = false },
            title = { Text("Enable Payment SMS Monitoring") },
            text = {
                Text(
                    "Leaf Rewards Admin reads incoming SMS ONLY from official bKash and Nagad Sender IDs that you explicitly add in the Senders tab. " +
                        "Personal, OTP, and untrusted SMS are completely ignored and never saved or uploaded.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionRationale = false
                        smsPermissionLauncher.launch(
                            arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS),
                        )
                    },
                    modifier = Modifier.testTag("mfs_sms_rationale_allow_btn"),
                ) { Text("Allow & Enable") }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionRationale = false }) { Text("Cancel") }
            },
        )
    }

    selectedRecord?.let { rec ->
        MfsTransactionDetailsDialog(
            record = rec,
            busy = busy,
            onDismiss = { selectedRecord = null },
            onAction = { action, note ->
                if (rec.depositRequestId.isBlank()) {
                    onShowMessage("No linked deposit request to update.")
                    return@MfsTransactionDetailsDialog
                }
                busy = true
                scope.launch {
                    BackendApiClient.post(
                        "/api/admin/mfs/transaction/action",
                        JSONObject()
                            .put("depositRequestId", rec.depositRequestId)
                            .put("action", action)
                            .put("trxId", rec.trxId)
                            .put("amountBdt", rec.amountBdt)
                            .put("note", note),
                    ).onSuccess { res ->
                        if (res.optBoolean("ok", false)) {
                            onShowMessage("Updated successfully: $action")
                            selectedRecord = null
                            loadOverview()
                        } else {
                            onShowMessage(res.optString("error").ifBlank { "Action failed." })
                        }
                    }.onFailure { onShowMessage(it.message ?: "Action failed.") }
                    busy = false
                }
            },
        )
    }

    selectedSms?.let { sms ->
        MfsDeviceSmsDetailDialog(
            sms = sms,
            busy = busy,
            onCopySender = {
                clipboard.setText(AnnotatedString(sms.address))
                onShowMessage("Copied sender: ${sms.address}")
            },
            onCopyBody = {
                clipboard.setText(AnnotatedString(sms.body))
                onShowMessage("SMS body copied.")
            },
            onAddTrusted = { provider -> addSenderFromInbox(provider, sms.address) },
            onDismiss = { selectedSms = null },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sub-tab selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                0 to "Dashboard",
                1 to "Transactions (${overview.records.size})",
                2 to "SMS Inbox",
                3 to "Senders (${overview.trustedSenders.size})",
                4 to "Add SMS",
            ).forEach { (idx, label) ->
                val active = tab == idx
                Surface(
                    onClick = { tab = idx },
                    shape = CircleShape,
                    color = if (active) ElectricEmerald else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.height(48.dp).testTag("mfs_tab_$idx"),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            IconButton(onClick = { loadOverview() }, modifier = Modifier.testTag("mfs_refresh_btn")) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
            }
        }

        if (loading && overview.records.isEmpty() && overview.trustedSenders.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ElectricEmerald)
            }
            return@Column
        }

        when (tab) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // SMS Monitoring Control Card
                item {
                    val lastHb = overview.deviceHealth.lastHeartbeatMs
                    val isOnline = lastHb > 0L && (System.currentTimeMillis() - lastHb) < 5 * 60_000L
                    GlassCard(accentBorder = if (monitoringEnabled && hasSmsPermission) ElectricEmerald else AmberGold) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Filled.Sms, contentDescription = null, tint = if (monitoringEnabled) ElectricEmerald else AmberGold)
                                Column {
                                    Text("SMS Monitoring (bKash & Nagad)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = when {
                                            !hasSmsPermission -> "Permission required to listen for payment SMS"
                                            monitoringEnabled && isOnline -> "Active • Phone Online"
                                            monitoringEnabled -> "Active • Ready to sync"
                                            else -> "Paused • Enable switch to monitor"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = monitoringEnabled && hasSmsPermission,
                                onCheckedChange = { enable ->
                                    if (enable) {
                                        if (!hasSmsPermission) {
                                            showPermissionRationale = true
                                        } else {
                                            monitoringEnabled = true
                                            MfsSmsPreferences.setMonitoringEnabled(ctx, true)
                                            MfsSmsSyncWorker.enqueueNow(ctx)
                                            onShowMessage("SMS monitoring enabled.")
                                        }
                                    } else {
                                        monitoringEnabled = false
                                        MfsSmsPreferences.setMonitoringEnabled(ctx, false)
                                        MfsSmsSyncWorker.enqueueNow(ctx)
                                        onShowMessage("SMS monitoring paused.")
                                    }
                                },
                                modifier = Modifier.testTag("mfs_sms_toggle"),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MfsQueuePill("Pending", "$pendingLocal", AmberGold, Modifier.weight(1f))
                            MfsQueuePill("Synced", "$syncedLocal", ElectricEmerald, Modifier.weight(1f))
                            MfsQueuePill("Failed", "$failedLocal", RoseError, Modifier.weight(1f))
                        }
                        if (overview.trustedSenders.none { it.enabled }) {
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = AmberGold.copy(alpha = if (dark) 0.22f else 0.14f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.Warning, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                                    Text(
                                        "Trusted Sender List is empty! Add real bKash & Nagad Sender IDs in the Senders tab before SMS auto-matching can work.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { runManualTrustedSync() },
                            enabled = !syncingNow,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mfs_manual_sync_btn"),
                        ) {
                            if (syncingNow) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Syncing Trusted SMS…", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Sync Trusted SMS Now", fontWeight = FontWeight.Bold)
                            }
                        }
                        lastSyncSummary?.let { summary ->
                            Spacer(Modifier.height(8.dp))
                            val bannerTint = if (lastSyncIsError) RoseError else ElectricEmerald
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = bannerTint.copy(alpha = if (dark) 0.22f else 0.12f),
                                border = BorderStroke(1.dp, bannerTint.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth().testTag("mfs_sync_result_banner"),
                            ) {
                                Text(
                                    text = summary,
                                    modifier = Modifier.padding(10.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Tip: Disable Battery Optimization for Leaf Rewards Admin on this phone so background SMS sync stays instant. Only trusted payment SMS are queued — personal SMS are strictly ignored.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // 9 Payment Verification Stats Cards
                item {
                    val s = overview.stats
                    Text("Payment Verification Stats", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MfsStatTile("Total Transactions", "${s.totalTransactions}", CyberCyan, Modifier.weight(1f))
                            MfsStatTile("Verified", "${s.verified}", ElectricEmerald, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MfsStatTile("Pending", "${s.pending}", AmberGold, Modifier.weight(1f))
                            MfsStatTile("Automatic Verified", "${s.autoVerified}", ElectricEmerald, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MfsStatTile("Manual Requests", "${s.manualRequests}", CyberCyan, Modifier.weight(1f))
                            MfsStatTile("Rejected", "${s.rejected}", RoseError, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MfsStatTile("Suspicious", "${s.suspicious}", RoseError, Modifier.weight(1f))
                            MfsStatTile("Waiting SMS Sync", "${s.waitingForSync}", AmberGold, Modifier.weight(1f))
                        }
                        MfsStatTile(
                            "Total Deposit Amount",
                            "৳${String.format(Locale.US, "%.2f", s.totalDepositAmountBdt)} (≈ $${String.format(Locale.US, "%.2f", s.totalDepositAmountUsd)})",
                            ElectricEmerald,
                            Modifier.fillMaxWidth(),
                        )
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }

            1 -> {
                val filtered = overview.records.filter { rec ->
                    val statusOk = when (txFilter) {
                        "ALL" -> true
                        "WAITING_SYNC" -> rec.status == "WAITING_SYNC" || rec.status == "WAITING_PAYMENT"
                        else -> rec.status == txFilter
                    }
                    val q = txSearch.trim().lowercase()
                    val searchOk = q.isBlank() ||
                        rec.userName.lowercase().contains(q) ||
                        rec.userId.lowercase().contains(q) ||
                        rec.trxId.lowercase().contains(q) ||
                        rec.referenceCode.lowercase().contains(q) ||
                        rec.amountBdt.toString().contains(q)
                    statusOk && searchOk
                }
                Column(modifier = Modifier.fillMaxSize()) {
                    SoftTextField(
                        value = txSearch,
                        onValueChange = { txSearch = it },
                        placeholder = "Search user, TrxID, ref code, amount...",
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        testTag = "mfs_tx_search_input",
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf("ALL", "VERIFIED", "PENDING", "REJECTED", "SUSPICIOUS", "WAITING_SYNC").forEach { f ->
                            val sel = txFilter == f
                            Surface(
                                onClick = { txFilter = f },
                                shape = CircleShape,
                                color = if (sel) ElectricEmerald else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.height(48.dp).testTag("mfs_filter_${f.lowercase()}"),
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                    Text(
                                        text = f.replace("_", " "),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                    if (filtered.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No transactions match this filter.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(filtered, key = { "${it.isDepositRequest}_${it.id}" }) { rec ->
                                MfsRecordCard(rec = rec, onClick = { selectedRecord = rec })
                            }
                            item { Spacer(Modifier.height(14.dp)) }
                        }
                    }
                }
            }

            // Tab 2: Device SMS Inbox Viewer (inspect full body & metadata to find Sender Address)
            2 -> {
                val trustedSet = remember(overview.trustedSenders) {
                    overview.trustedSenders.map { it.senderId.trim().lowercase(Locale.US) }.toSet()
                }
                val filteredInbox = remember(inboxItems, inboxSearch) {
                    val q = inboxSearch.trim().lowercase(Locale.US)
                    if (q.isEmpty()) inboxItems
                    else inboxItems.filter {
                        it.address.lowercase(Locale.US).contains(q) || it.body.lowercase(Locale.US).contains(q)
                    }
                }
                val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        GlassCard(accentBorder = CyberCyan) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Device SMS Inbox", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Tap any message to view full body & metadata (Sender Address, SIM ID, Thread ID) so you can add exact Sender IDs.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = { loadDeviceSmsInbox() },
                                    modifier = Modifier.testTag("mfs_inbox_refresh_btn"),
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Reload SMS Inbox")
                                }
                            }
                            if (!hasReadSmsPerm) {
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = { showPermissionRationale = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = Color.White),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mfs_inbox_grant_btn"),
                                ) {
                                    Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Grant SMS Permission", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = { runManualTrustedSync() },
                                    enabled = !syncingNow,
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald, contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mfs_inbox_sync_trusted_btn"),
                                ) {
                                    if (syncingNow) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Syncing Trusted SMS…", fontWeight = FontWeight.Bold)
                                    } else {
                                        Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Sync Trusted SMS to Server", fontWeight = FontWeight.Bold)
                                    }
                                }
                                lastSyncSummary?.let { summary ->
                                    Spacer(Modifier.height(6.dp))
                                    val bannerTint = if (lastSyncIsError) RoseError else ElectricEmerald
                                    Text(
                                        text = summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = bannerTint,
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                SoftTextField(
                                    value = inboxSearch,
                                    onValueChange = { inboxSearch = it },
                                    label = "Filter by Sender or Text",
                                    placeholder = "e.g. bKash, Nagad, TrxID...",
                                    testTag = "mfs_inbox_search_input",
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                    if (hasReadSmsPerm && inboxLoading) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = CyberCyan)
                            }
                        }
                    } else if (hasReadSmsPerm && filteredInbox.isEmpty()) {
                        item {
                            GlassCard {
                                Text(
                                    "No SMS messages found.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else if (hasReadSmsPerm) {
                        items(filteredInbox, key = { it.id }) { sms ->
                            val isTrusted = sms.address.trim().lowercase(Locale.US) in trustedSet
                            GlassCard(
                                onClick = { selectedSms = sms },
                                accentBorder = if (isTrusted) ElectricEmerald else Color.Transparent,
                                elevation = 3.dp,
                                contentPadding = PaddingValues(12.dp),
                                modifier = Modifier.testTag("mfs_inbox_item_${sms.id}"),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = sms.address.ifBlank { "(Unknown)" },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isTrusted) ElectricEmerald else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (isTrusted) {
                                            Surface(shape = CircleShape, color = ElectricEmerald.copy(alpha = 0.16f)) {
                                                Text(
                                                    "TRUSTED",
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = ElectricEmerald,
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = if (sms.dateMs > 0L) dateFmt.format(Date(sms.dateMs)) else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = sms.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(14.dp)) }
                }
            }

            // Tab 3: Trusted Sender Management
            3 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    GlassCard(accentBorder = CyberCyan) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = CyberCyan)
                            Text("Add Trusted Sender ID", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Starts empty by design. Enter the exact official SMS sender ID shown on your phone for bKash or Nagad (e.g. from a real incoming receive-money SMS). Any SMS not matching this list is ignored without storing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("BKASH" to BkashPink, "NAGAD" to NagadOrange).forEach { (p, col) ->
                                val active = senderProvider == p
                                Surface(
                                    onClick = { senderProvider = p },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) col else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("mfs_sender_prov_${p.lowercase()}"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (p == "BKASH") "bKash" else "Nagad",
                                            fontWeight = FontWeight.Bold,
                                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        SoftTextField(
                            value = senderIdInput,
                            onValueChange = { senderIdInput = it.take(40) },
                            label = "Exact Sender ID *",
                            placeholder = "Paste exact SMS sender address",
                            testTag = "mfs_sender_id_input",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        SoftTextField(
                            value = senderLabelInput,
                            onValueChange = { senderLabelInput = it.take(60) },
                            label = "Label (optional)",
                            placeholder = "e.g. Official Receive SMS",
                            testTag = "mfs_sender_label_input",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                if (senderIdInput.trim().length < 2) {
                                    onShowMessage("Enter a valid exact Sender ID.")
                                    return@Button
                                }
                                busy = true
                                scope.launch {
                                    BackendApiClient.post(
                                        "/api/admin/mfs/senders/save",
                                        JSONObject()
                                            .put("provider", senderProvider)
                                            .put("senderId", senderIdInput.trim())
                                            .put("label", senderLabelInput.trim())
                                            .put("enabled", true),
                                    ).onSuccess { res ->
                                        if (res.optBoolean("ok", false)) {
                                            senderIdInput = ""
                                            senderLabelInput = ""
                                            onShowMessage("Trusted sender saved & synced!")
                                            loadOverview()
                                        } else {
                                            onShowMessage(res.optString("error").ifBlank { "Save failed." })
                                        }
                                    }.onFailure { onShowMessage(it.message ?: "Save failed.") }
                                    busy = false
                                }
                            },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mfs_sender_add_btn"),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Trusted Sender", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (overview.trustedSenders.isEmpty()) {
                    item {
                        GlassCard {
                            Text("No trusted senders configured yet.", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "All incoming SMS will be ignored safely until you add real bKash and/or Nagad Sender IDs above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    items(overview.trustedSenders, key = { it.id }) { s ->
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${if (s.provider == "BKASH") "bKash" else "Nagad"} • ${s.senderId}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (s.provider == "BKASH") BkashPink else NagadOrange,
                                    )
                                    Text(s.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = s.enabled,
                                    onCheckedChange = { enabled ->
                                        scope.launch {
                                            BackendApiClient.post(
                                                "/api/admin/mfs/senders/save",
                                                JSONObject()
                                                    .put("provider", s.provider)
                                                    .put("senderId", s.senderId)
                                                    .put("label", s.label)
                                                    .put("enabled", enabled),
                                            ).onSuccess { loadOverview() }
                                        }
                                    },
                                )
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            BackendApiClient.post("/api/admin/mfs/senders/delete", JSONObject().put("id", s.id))
                                                .onSuccess {
                                                    onShowMessage("Sender removed.")
                                                    loadOverview()
                                                }
                                        }
                                    },
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete sender", tint = RoseError)
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(14.dp)) }
            }

            // Tab 4: Missing SMS Entry (records UNMATCHED SMS — NO direct wallet credit!)
            4 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    GlassCard(accentBorder = ElectricEmerald) {
                        Text("Record Missing Payment SMS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "If a bKash or Nagad SMS was missed by auto-sync, enter its details here. " +
                                "This does NOT credit any wallet directly — once the user submits this TrxID in \"অটো ভেরিফাই হয়নি?\", the system verifies & credits automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("BKASH" to BkashPink, "NAGAD" to NagadOrange).forEach { (p, col) ->
                                val active = manualProvider == p
                                Surface(
                                    onClick = { manualProvider = p },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) col else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("mfs_add_sms_provider_${p.lowercase(Locale.US)}"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(if (p == "BKASH") "bKash" else "Nagad", fontWeight = FontWeight.Bold, color = if (active) Color.White else MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        SoftTextField(
                            value = manualTrxId,
                            onValueChange = { manualTrxId = it.uppercase(Locale.US).filter { c -> c.isLetterOrDigit() }.take(40) },
                            label = "Transaction ID (TrxID) *",
                            placeholder = "e.g. BL72K8M9PQ",
                            singleLine = true,
                            testTag = "mfs_manual_trxid_input",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        SoftTextField(
                            value = manualAmountBdt,
                            onValueChange = { manualAmountBdt = it.filter { c -> c.isDigit() || c == '.' }.take(10) },
                            label = "Amount Received (BDT) *",
                            placeholder = "e.g. 500",
                            singleLine = true,
                            testTag = "mfs_manual_amount_input",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        SoftTextField(
                            value = manualSenderAddr,
                            onValueChange = { manualSenderAddr = it.trim().take(48) },
                            label = "Sender Address / Number (optional)",
                            placeholder = "e.g. bKash or 01XXXXXXXXX",
                            singleLine = true,
                            testTag = "mfs_manual_sender_input",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        SoftTextField(
                            value = manualRefCode,
                            onValueChange = { manualRefCode = it.uppercase(Locale.US).trim().take(20) },
                            label = "Reference Code (optional)",
                            placeholder = "MX...",
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        SoftTextField(
                            value = manualNotes,
                            onValueChange = { manualNotes = it.take(300) },
                            label = "Notes (optional)",
                            placeholder = "e.g. SMS missed while phone offline",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                val amt = manualAmountBdt.toDoubleOrNull() ?: 0.0
                                val cleanTrx = manualTrxId.trim().uppercase(Locale.US)
                                if (amt <= 0.0 || cleanTrx.length < 4) {
                                    onShowMessage("Enter a valid TrxID and BDT amount.")
                                    return@Button
                                }
                                busy = true
                                scope.launch {
                                    BackendApiClient.post(
                                        "/api/admin/mfs/transaction/manual-create",
                                        JSONObject()
                                            .put("provider", manualProvider)
                                            .put("amountBdt", amt)
                                            .put("trxId", cleanTrx)
                                            .put("senderAddress", manualSenderAddr.trim())
                                            .put("referenceCode", manualRefCode.trim())
                                            .put("notes", manualNotes.trim()),
                                    ).onSuccess { res ->
                                        if (res.optBoolean("ok", false)) {
                                            onShowMessage("Missing SMS saved ($cleanTrx • ৳${amt.toInt()}). Ready for user TrxID verification!")
                                            manualAmountBdt = ""
                                            manualTrxId = ""
                                            manualSenderAddr = ""
                                            manualRefCode = ""
                                            manualNotes = ""
                                            loadOverview()
                                        } else {
                                            onShowMessage(res.optString("error").ifBlank { "Could not save SMS record." })
                                        }
                                    }.onFailure { onShowMessage(it.message ?: "Could not save SMS record.") }
                                    busy = false
                                }
                            },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("mfs_manual_submit_btn"),
                        ) {
                            if (busy) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            else Text("Save Missing SMS for Matching", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                item { Spacer(Modifier.height(14.dp)) }
            }
        }
    }
}

@Composable
private fun MfsStatTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier, contentPadding = PaddingValues(12.dp), elevation = 3.dp) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MfsQueuePill(label: String, count: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(10.dp), color = accent.copy(alpha = 0.14f)) {
        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(count, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MfsRecordCard(rec: MfsUnifiedRecord, onClick: () -> Unit) {
    val provColor = if (rec.provider == "BKASH") BkashPink else NagadOrange
    val statusColor = when (rec.status) {
        "VERIFIED" -> ElectricEmerald
        "PENDING", "WAITING_SYNC", "WAITING_PAYMENT" -> AmberGold
        else -> RoseError
    }
    GlassCard(onClick = onClick, elevation = 3.dp, contentPadding = PaddingValues(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "${if (rec.provider == "BKASH") "bKash" else "Nagad"} • ৳${String.format(Locale.US, "%.2f", rec.amountBdt)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = provColor,
                )
                Text(
                    "${rec.userName} • ${rec.userId.ifBlank { "unclaimed" }.take(10)}",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "TrxID: ${rec.trxId.ifBlank { "—" }} • Ref: ${rec.referenceCode.ifBlank { "—" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Sender: ${rec.senderAddress.ifBlank { "—" }} • Via: ${rec.verificationMethod}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(shape = CircleShape, color = statusColor.copy(alpha = 0.16f)) {
                Text(
                    rec.status.replace("_", " "),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = statusColor,
                )
            }
        }
    }
}

@Composable
private fun MfsTransactionDetailsDialog(
    record: MfsUnifiedRecord,
    busy: Boolean,
    onDismiss: () -> Unit,
    onAction: (action: String, note: String) -> Unit,
) {
    var note by remember { mutableStateOf(record.note) }
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${if (record.provider == "BKASH") "bKash" else "Nagad"} Transaction Details") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("User: ${record.userName} (${record.userId.ifBlank { "—" }})", style = MaterialTheme.typography.bodySmall)
                Text("Amount: ৳${String.format(Locale.US, "%.2f", record.amountBdt)} (≈ $${String.format(Locale.US, "%.2f", record.amountUsd)})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                Text("TrxID: ${record.trxId.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                Text("Reference Code: ${record.referenceCode.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                Text("Sender Address: ${record.senderAddress.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                Text("Method: ${record.verificationMethod}", style = MaterialTheme.typography.bodySmall)
                Text("Status: ${record.status}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                if (record.timeMs > 0L) {
                    Text("Time: ${fmt.format(Date(record.timeMs))}", style = MaterialTheme.typography.bodySmall)
                }
                if (record.status != "VERIFIED" && record.depositRequestId.isNotBlank()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    SoftTextField(
                        value = note,
                        onValueChange = { note = it.take(200) },
                        label = "Admin Note",
                        placeholder = "Optional review note",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { onAction("APPROVE", note) },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald, contentColor = Color.White),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) { Text("Approve", maxLines = 1) }
                        OutlinedButton(
                            onClick = { onAction("REJECT", note) },
                            enabled = !busy,
                            border = BorderStroke(1.dp, RoseError),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) { Text("Reject", color = RoseError, maxLines = 1) }
                    }
                    TextButton(
                        onClick = { onAction("SUSPICIOUS", note) },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) { Text("Flag as Suspicious", color = AmberGold) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun MfsDeviceSmsDetailDialog(
    sms: DeviceSmsItem,
    busy: Boolean,
    onCopySender: () -> Unit,
    onCopyBody: () -> Unit,
    onAddTrusted: (provider: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.US) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = sms.address.ifBlank { "(Unknown Sender)" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onCopySender) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy sender address")
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sender Address & Metadata", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Address: ${sms.address}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), fontWeight = FontWeight.Bold)
                        Text("Date: ${if (sms.dateMs > 0L) fmt.format(Date(sms.dateMs)) else "—"}", style = MaterialTheme.typography.labelSmall)
                        Text("Message ID: ${sms.id} • Thread ID: ${sms.threadId}", style = MaterialTheme.typography.labelSmall)
                        Text("SIM / Sub ID: ${sms.subId} • Type: ${sms.type} • Read: ${sms.read}", style = MaterialTheme.typography.labelSmall)
                        Text("Service Center: ${sms.serviceCenter}", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Full SMS Body", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onCopyBody) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy")
                    }
                }
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), modifier = Modifier.fillMaxWidth()) {
                    SelectionContainer {
                        Text(
                            text = sms.body,
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                if (sms.address.isNotBlank()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Text("Add Sender to Trusted List:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onAddTrusted("BKASH") },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = BkashPink, contentColor = Color.White),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) { Text("+ bKash", maxLines = 1, fontWeight = FontWeight.Bold) }
                        Button(
                            onClick = { onAddTrusted("NAGAD") },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = NagadOrange, contentColor = Color.White),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) { Text("+ Nagad", maxLines = 1, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
