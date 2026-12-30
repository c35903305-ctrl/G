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
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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

    var tab by remember { mutableIntStateOf(0) } // 0=Dashboard, 1=Transactions, 2=Senders, 3=Manual
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var overview by remember { mutableStateOf(MfsOverviewData()) }

    var monitoringEnabled by remember { mutableStateOf(MfsSmsPreferences.isMonitoringEnabled(ctx)) }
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

    // Manual transaction form state
    var userSearchQuery by remember { mutableStateOf("") }
    var userResults by remember { mutableStateOf<List<MfsUserPickItem>>(emptyList()) }
    var selectedManualUser by remember { mutableStateOf<MfsUserPickItem?>(null) }
    var manualProvider by remember { mutableStateOf("BKASH") }
    var manualAmountBdt by remember { mutableStateOf("") }
    var manualTrxId by remember { mutableStateOf("") }
    var manualRefCode by remember { mutableStateOf("") }
    var manualNotes by remember { mutableStateOf("") }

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
                2 to "Senders (${overview.trustedSenders.size})",
                3 to "Manual Entry",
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
                            onClick = {
                                MfsSmsSyncWorker.enqueueNow(ctx, pingId = "manual_${System.currentTimeMillis()}")
                                onShowMessage("Manual SMS queue sync & heartbeat triggered.")
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mfs_manual_sync_btn"),
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Manual Sync Now", fontWeight = FontWeight.Bold)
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

            2 -> LazyColumn(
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

            3 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    GlassCard(accentBorder = ElectricEmerald) {
                        Text("Create Manual Deposit Transaction", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Atomically credits the user's Advertiser Wallet with duplicate TrxID protection and audit logging.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SoftTextField(
                                value = userSearchQuery,
                                onValueChange = { userSearchQuery = it },
                                label = "Find User (name, email, or UID)",
                                placeholder = "Search user...",
                                testTag = "mfs_manual_user_search",
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    scope.launch {
                                        BackendApiClient.post("/api/admin/mfs/users/search", JSONObject().put("query", userSearchQuery.trim()))
                                            .onSuccess { res ->
                                                val arr = res.optJSONArray("users")
                                                val list = mutableListOf<MfsUserPickItem>()
                                                if (arr != null) {
                                                    for (i in 0 until arr.length()) {
                                                        val o = arr.optJSONObject(i) ?: continue
                                                        list += MfsUserPickItem(o.optString("userId"), o.optString("displayName"), o.optString("email"))
                                                    }
                                                }
                                                userResults = list
                                            }
                                            .onFailure { onShowMessage(it.message ?: "Search failed") }
                                    }
                                },
                                modifier = Modifier.padding(top = 22.dp).height(52.dp).testTag("mfs_manual_search_btn"),
                            ) { Text("Find") }
                        }
                        selectedManualUser?.let { u ->
                            Spacer(Modifier.height(8.dp))
                            Surface(shape = RoundedCornerShape(10.dp), color = ElectricEmerald.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ElectricEmerald, modifier = Modifier.size(18.dp))
                                    Text("Selected: ${u.displayName} (${u.email})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        if (userResults.isNotEmpty() && selectedManualUser == null) {
                            Spacer(Modifier.height(8.dp))
                            userResults.take(5).forEach { u ->
                                Surface(
                                    onClick = { selectedManualUser = u },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(u.displayName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text("${u.email} • ${u.userId.take(12)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("BKASH" to BkashPink, "NAGAD" to NagadOrange).forEach { (p, col) ->
                                val active = manualProvider == p
                                Surface(
                                    onClick = { manualProvider = p },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) col else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(if (p == "BKASH") "bKash" else "Nagad", fontWeight = FontWeight.Bold, color = if (active) Color.White else MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        SoftTextField(
                            value = manualAmountBdt,
                            onValueChange = { manualAmountBdt = it.filter { c -> c.isDigit() || c == '.' }.take(10) },
                            label = "Amount (BDT) *",
                            placeholder = "e.g. 500",
                            testTag = "mfs_manual_amount_input",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        SoftTextField(
                            value = manualTrxId,
                            onValueChange = { manualTrxId = it.trim().take(40) },
                            label = "Transaction ID (TrxID) *",
                            placeholder = "Unique TrxID",
                            testTag = "mfs_manual_trxid_input",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        SoftTextField(
                            value = manualRefCode,
                            onValueChange = { manualRefCode = it.trim().take(20) },
                            label = "Reference Code (optional)",
                            placeholder = "MX...",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        SoftTextField(
                            value = manualNotes,
                            onValueChange = { manualNotes = it.take(300) },
                            label = "Admin Notes",
                            placeholder = "Reason / verification note",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                val u = selectedManualUser
                                val amt = manualAmountBdt.toDoubleOrNull() ?: 0.0
                                if (u == null || amt <= 0.0 || manualTrxId.trim().length < 4) {
                                    onShowMessage("Select a user, valid BDT amount, and TrxID.")
                                    return@Button
                                }
                                busy = true
                                scope.launch {
                                    BackendApiClient.post(
                                        "/api/admin/mfs/transaction/manual-create",
                                        JSONObject()
                                            .put("userId", u.userId)
                                            .put("provider", manualProvider)
                                            .put("amountBdt", amt)
                                            .put("trxId", manualTrxId.trim())
                                            .put("referenceCode", manualRefCode.trim())
                                            .put("notes", manualNotes.trim()),
                                    ).onSuccess { res ->
                                        if (res.optBoolean("ok", false)) {
                                            onShowMessage("Credited $${String.format(Locale.US, "%.2f", res.optDouble("amountUsd", 0.0))} successfully!")
                                            selectedManualUser = null
                                            userResults = emptyList()
                                            manualAmountBdt = ""
                                            manualTrxId = ""
                                            manualRefCode = ""
                                            manualNotes = ""
                                            loadOverview()
                                        } else {
                                            onShowMessage(res.optString("error").ifBlank { "Manual create failed." })
                                        }
                                    }.onFailure { onShowMessage(it.message ?: "Manual create failed.") }
                                    busy = false
                                }
                            },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("mfs_manual_submit_btn"),
                        ) {
                            if (busy) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            else Text("Create & Credit Wallet", fontWeight = FontWeight.Bold)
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
