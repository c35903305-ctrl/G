package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.example.core.LocalStrings
import com.example.data.remote.BackendApiClient
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.RoseError
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private enum class WorkerSortMode { REWARD, SLOTS, APPROVAL }

private enum class WorkerSubFilter {
    ALL,
    APPROVED,
    PENDING,
    PENDING_LEAVES,
    RECHECK,
    APPEALED,
    FINAL_REJECTED,
}

@Composable
fun MarketplaceWorkerScreen(
    onBack: () -> Unit,
    workerUrl: String = "",
) {
    val strings = LocalStrings.current
    val isBn = strings.isBengali
    val dark = isAppDarkTheme()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var overview by remember { mutableStateOf<MarketplaceOverview?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var banner by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Explore, 1 = My Tasks
    var searchQuery by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf("ALL") }
    var selectedDevice by remember { mutableStateOf("ALL") }
    var showFilterPanel by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(WorkerSortMode.REWARD) }
    var subFilter by remember { mutableStateOf(WorkerSubFilter.ALL) }
    var nowTickMs by remember { mutableStateOf(System.currentTimeMillis()) }

    var detailCampaign by remember { mutableStateOf<MarketplaceCampaign?>(null) }
    var submitTarget by remember { mutableStateOf<MarketplaceSubmission?>(null) }
    var cancelTarget by remember { mutableStateOf<MarketplaceSubmission?>(null) }
    var disputeTarget by remember { mutableStateOf<Pair<MarketplaceSubmission, String>?>(null) }
    var reportTargetId by remember { mutableStateOf<String?>(null) }

    fun load() {
        loading = true
        errorMsg = null
        scope.launch {
            fetchMarketplaceOverview()
                .onSuccess { overview = it }
                .onFailure { errorMsg = it.message ?: "Failed to load marketplace" }
            loading = false
        }
    }

    LaunchedEffect(workerUrl) {
        if (workerUrl.isNotBlank()) {
            BackendApiClient.workerUrl = workerUrl.trim().trimEnd('/')
        }
        if (overview == null) {
            load()
        }
    }

    BackHandler {
        when {
            submitTarget != null -> submitTarget = null
            detailCampaign != null -> detailCampaign = null
            else -> onBack()
        }
    }

    val currentUid = remember { runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull().orEmpty() }
    val gw = overview?.gateways ?: MarketplaceGateways()
    val rawCampaigns = overview?.activeCampaigns.orEmpty()
        .filter { c ->
            val notOwn = currentUid.isBlank() || c.advertiserId != currentUid
            val underLimit = c.myAttemptCount < c.maxPerUser
            val hasSlots = c.availableSlots > 0
            notOwn && underLimit && hasSlots
        }
    val filteredCampaigns = rawCampaigns.filter { c ->
        val matchesTag = selectedTag == "ALL" || c.tags.any { it.equals(selectedTag, ignoreCase = true) }
        val matchesDevice = selectedDevice == "ALL" ||
            c.devices.isEmpty() ||
            c.devices.any { it.equals("ALL", true) || it.equals(selectedDevice, true) }
        val q = searchQuery.trim()
        val matchesQ = q.isBlank() ||
            c.name.contains(q, ignoreCase = true) ||
            c.description.contains(q, ignoreCase = true) ||
            c.tags.any { it.contains(q, ignoreCase = true) }
        matchesTag && matchesDevice && matchesQ
    }.let { list ->
        when (sortMode) {
            WorkerSortMode.REWARD -> list.sortedByDescending { it.workerNetUsd }
            WorkerSortMode.SLOTS -> list.sortedByDescending { it.availableSlots }
            WorkerSortMode.APPROVAL -> list.sortedByDescending { it.approvalPercent ?: 0 }
        }
    }
    val mySubs = overview?.mySubmissions.orEmpty()
        .filter { s ->
            when (s.status.uppercase()) {
                "EXPIRED", "CANCELLED" -> false
                "RESERVED" -> s.reservedUntilMs == 0L || s.reservedUntilMs > nowTickMs
                else -> true
            }
        }
    val hasActiveWaitTimer = mySubs.any { it.status == "RESERVED" && it.submitUnlockAtMs > nowTickMs }
    LaunchedEffect(hasActiveWaitTimer) {
        if (hasActiveWaitTimer) {
            while (true) {
                delay(1000L)
                nowTickMs = System.currentTimeMillis()
                if (mySubs.none { it.status == "RESERVED" && it.submitUnlockAtMs > nowTickMs }) break
            }
        }
    }
    val filteredMySubs = when (subFilter) {
        WorkerSubFilter.ALL -> mySubs
        WorkerSubFilter.APPROVED -> mySubs.filter { it.status == "APPROVED" || it.status == "AUTO_APPROVED" }
        WorkerSubFilter.PENDING -> mySubs.filter { it.status == "PENDING" }
        WorkerSubFilter.PENDING_LEAVES -> mySubs.filter {
            it.status == "PENDING" || it.status == "RECHECK_PENDING" || it.status == "APPEALED"
        }
        WorkerSubFilter.RECHECK -> mySubs.filter { it.status == "RECHECK_PENDING" }
        WorkerSubFilter.APPEALED -> mySubs.filter { it.status == "APPEALED" }
        WorkerSubFilter.FINAL_REJECTED -> mySubs.filter {
            it.status == "FINAL_REJECTED" || it.status == "REJECTED_OPEN" || it.status == "CHARGEBACK_APPROVED"
        }
    }
    val stats = overview?.workerStats ?: MarketplaceWorkerStats()
    val computedEarnedLeaves = if (stats.earnedLeaves > 0.0) {
        stats.earnedLeaves
    } else {
        mySubs.filter { it.status == "APPROVED" || it.status == "AUTO_APPROVED" }
            .sumOf { it.estimatedLeaves(gw.coinsPerUsd) }
    }
    val activeStartedSub = mySubs.firstOrNull {
        it.status == "RESERVED" && (it.reservedUntilMs == 0L || it.reservedUntilMs > nowTickMs)
    }

    fun requestCancelSubmission(sub: MarketplaceSubmission) {
        cancelTarget = sub
    }

    cancelTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!busy) cancelTarget = null },
            title = { Text(if (isBn) "টাস্ক বাতিল করবেন?" else "Cancel Started Task?") },
            text = {
                Text(
                    if (isBn) {
                        "\"${target.campaignName}\" বাতিল করলে আপনি অন্য টাস্ক শুরু করতে পারবেন।"
                    } else {
                        "Cancelling \"${target.campaignName}\" will let you start another task."
                    }
                )
            },
            confirmButton = {
                Button(
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                    onClick = {
                        busy = true
                        errorMsg = null
                        scope.launch {
                            BackendApiClient.post(
                                "/api/marketplace/task/cancel",
                                JSONObject().put("submissionId", target.id),
                            ).onSuccess {
                                banner = if (isBn) "টাস্ক বাতিল হয়েছে। এখন নতুন টাস্ক নিতে পারবেন।" else "Task cancelled. You can start a new task now."
                                cancelTarget = null
                                if (submitTarget?.id == target.id) submitTarget = null
                                load()
                            }.onFailure { errorMsg = it.message ?: "Failed to cancel task" }
                            busy = false
                        }
                    },
                    modifier = Modifier.testTag("mp_confirm_cancel_task_btn"),
                ) {
                    Text(if (isBn) "হ্যাঁ, বাতিল" else "Yes, Cancel", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { cancelTarget = null }) {
                    Text(if (isBn) "না" else "Keep")
                }
            },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header matching Panels 1 & 2
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    when {
                        submitTarget != null -> submitTarget = null
                        detailCampaign != null -> detailCampaign = null
                        else -> onBack()
                    }
                },
                modifier = Modifier.testTag("mp_worker_back_btn"),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        submitTarget != null -> if (isBn) "টাস্ক পেজ" else "Task Page"
                        detailCampaign != null -> if (isBn) "টাস্ক বিবরণ" else "Task Details"
                        activeTab == 1 -> if (isBn) "আমার টাস্ক" else "My Tasks"
                        else -> if (isBn) "টাস্ক সমূহ" else "Tasks"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    text = if (activeTab == 1) {
                        if (isBn) "আপনার টাস্ক কার্যক্রম ও আয় দেখুন" else "Track your tasks & Leaves earned"
                    } else {
                        if (isBn) "টাস্ক সম্পন্ন করে পাতা আয় করুন" else "Complete tasks & earn Leaves"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            IconButton(onClick = { load() }, modifier = Modifier.testTag("mp_worker_refresh_btn")) {
                Icon(Icons.Filled.Refresh, contentDescription = strings.refresh, tint = MpDeepEmerald)
            }
        }

        // Dedicated Full-Screen Worker Task Page (pre-submit AND post-submit!)
        val curSubmitRaw = submitTarget
        val curDetail = detailCampaign
        if (curSubmitRaw != null) {
            val liveSub = mySubs.firstOrNull { it.id == curSubmitRaw.id } ?: curSubmitRaw
            WorkerTaskPage(
                submission = liveSub,
                coinsPerUsd = gw.coinsPerUsd,
                commissionPercent = gw.commissionPercent,
                imgbbConfigured = gw.imgbbConfigured,
                isBn = isBn,
                busy = busy,
                bannerMsg = banner,
                errorMsg = errorMsg,
                onSubmit = { text, urls, videoUrl ->
                    busy = true
                    errorMsg = null
                    scope.launch {
                        BackendApiClient.post(
                            "/api/marketplace/task/submit",
                            JSONObject()
                                .put("submissionId", liveSub.id)
                                .put("proofText", text)
                                .put("proofImageUrls", JSONArray(urls))
                                .put("videoProofUrl", videoUrl)
                                .put("deviceFingerprint", marketplaceDeviceFingerprint(context)),
                        ).onSuccess { resp ->
                            banner = if (isBn) "প্রুফ জমা হয়েছে! ৪৮ ঘন্টার মধ্যে যাচাই হবে।" else "Proof submitted! Review within 48h."
                            // Stay on this same dedicated task page showing live submitted status!
                            submitTarget = liveSub.copy(
                                status = "PENDING",
                                proofText = text,
                                proofImageUrls = urls,
                                videoProofUrl = videoUrl,
                                submittedAtMs = System.currentTimeMillis(),
                                reviewDeadlineMs = resp.optLong("reviewDeadlineMs", System.currentTimeMillis() + 172_800_000L),
                            )
                            load()
                        }.onFailure { errorMsg = it.message ?: "Submit failed" }
                        busy = false
                    }
                },
                onCancelTask = { requestCancelSubmission(liveSub) },
                onRecheck = { disputeTarget = liveSub to "RECHECK" },
                onAppeal = { disputeTarget = liveSub to "APPEAL" },
                onBack = {
                    submitTarget = null
                    banner = null
                },
            )
            disputeTarget?.let { (sub, dtype) ->
                WorkerDisputeDialog(
                    disputeType = dtype,
                    imgbbConfigured = gw.imgbbConfigured,
                    isBn = isBn,
                    onDismiss = { disputeTarget = null },
                    onSubmit = { note, urls ->
                        busy = true
                        errorMsg = null
                        scope.launch {
                            BackendApiClient.post(
                                "/api/marketplace/submission/dispute",
                                JSONObject()
                                    .put("submissionId", sub.id)
                                    .put("type", dtype)
                                    .put("note", note)
                                    .put("newProofUrls", JSONArray(urls)),
                            ).onSuccess {
                                banner = if (dtype == "RECHECK") {
                                    if (isBn) "রিচেক অনুরোধ পাঠানো হয়েছে।" else "Recheck request sent to advertiser."
                                } else {
                                    if (isBn) "অ্যাডমিন আপিল জমা হয়েছে।" else "Appeal escalated to Admin."
                                }
                                submitTarget = sub.copy(
                                    status = if (dtype == "RECHECK") "RECHECK_PENDING" else "APPEALED",
                                    recheckUsed = if (dtype == "RECHECK") true else sub.recheckUsed,
                                )
                                disputeTarget = null
                                load()
                            }.onFailure { errorMsg = it.message ?: "Request failed" }
                            busy = false
                        }
                    },
                )
            }
            return@Column
        }

        if (curDetail != null) {
            val hasOtherActive = activeStartedSub != null && activeStartedSub.campaignId != curDetail.id
            val isAlreadyHere = activeStartedSub != null && activeStartedSub.campaignId == curDetail.id
            WorkerCampaignDetailView(
                campaign = curDetail,
                coinsPerUsd = gw.coinsPerUsd,
                commissionPercent = gw.commissionPercent,
                isBn = isBn,
                busy = busy,
                hasOtherActiveTask = hasOtherActive,
                isAlreadyStartedHere = isAlreadyHere,
                errorMsg = errorMsg,
                onStartTask = {
                    if (isAlreadyHere && activeStartedSub != null) {
                        detailCampaign = null
                        submitTarget = activeStartedSub
                        return@WorkerCampaignDetailView
                    }
                    busy = true
                    errorMsg = null
                    scope.launch {
                        BackendApiClient.post(
                            "/api/marketplace/task/reserve",
                            JSONObject()
                                .put("campaignId", curDetail.id)
                                .put("deviceFingerprint", marketplaceDeviceFingerprint(context)),
                        ).onSuccess { resp ->
                            val subJson = resp.optJSONObject("submission")
                            if (subJson != null) {
                                val parsed = parseMarketplaceSubmission(subJson).let { s ->
                                    s.copy(
                                        taskUrl = s.taskUrl.ifBlank { curDetail.taskUrl },
                                        description = s.description.ifBlank { curDetail.description },
                                        instructions = s.instructions.ifBlank { curDetail.instructions },
                                        videoUrl = s.videoUrl.ifBlank { curDetail.videoUrl },
                                        mediaUrls = s.mediaUrls.ifEmpty { curDetail.mediaUrls },
                                        proofTypes = s.proofTypes.ifEmpty { curDetail.effectiveProofTypes() },
                                        textProofLabel = s.textProofLabel.ifBlank { curDetail.textProofLabel },
                                        imageProofLabel = s.imageProofLabel.ifBlank { curDetail.imageProofLabel },
                                    )
                                }
                                banner = if (isBn) {
                                    "টাস্ক শুরু হয়েছে! নির্দেশনা মেনে নিচে প্রুফ জমা দিন।"
                                } else {
                                    "Task started! Complete the steps and submit proof below."
                                }
                                detailCampaign = null
                                submitTarget = parsed
                                load()
                            }
                        }.onFailure { errorMsg = it.message ?: "Could not start task" }
                        busy = false
                    }
                },
                onOpenMyTasks = {
                    detailCampaign = null
                    if (activeStartedSub != null) submitTarget = activeStartedSub else activeTab = 1
                },
                onReport = { reportTargetId = curDetail.id },
                onBack = { detailCampaign = null },
            )
            reportTargetId?.let { tid ->
                MarketplaceReportDialog(
                    isBn = isBn,
                    onDismiss = { reportTargetId = null },
                    onSubmit = { reason ->
                        scope.launch {
                            BackendApiClient.post(
                                "/api/marketplace/report",
                                JSONObject().put("targetType", "CAMPAIGN").put("targetId", tid).put("reason", reason),
                            ).onSuccess {
                                banner = if (isBn) "রিপোর্ট পাঠানো হয়েছে।" else "Report submitted."
                            }.onFailure { errorMsg = it.message ?: "Report failed" }
                            reportTargetId = null
                        }
                    },
                )
            }
            return@Column
        }

        // Segmented Pill Tabs
        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            MpSegmentedTabs(
                tabs = listOf(
                    if (isBn) "টাস্ক ${rawCampaigns.size}" else "Explore ${rawCampaigns.size}",
                    if (isBn) "আমার (${mySubs.size.toString().padStart(2, '0')})" else "My Tasks (${mySubs.size.toString().padStart(2, '0')})",
                ),
                selectedIndex = activeTab,
                onSelect = { activeTab = it },
                testTagPrefix = "mp_worker_tab",
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            banner?.let { msg ->
                Surface(shape = RoundedCornerShape(14.dp), color = MpDeepEmerald.copy(alpha = 0.13f), modifier = Modifier.fillMaxWidth()) {
                    Text(msg, modifier = Modifier.padding(12.dp), color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
            }
            errorMsg?.let { msg ->
                Surface(shape = RoundedCornerShape(14.dp), color = RoseError.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                    Text(msg, modifier = Modifier.padding(12.dp), color = RoseError, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
            }

            if (loading && overview == null) {
                Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MpDeepEmerald)
                }
            } else if (activeTab == 0) {
                if (activeStartedSub != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = AmberGold.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth().testTag("mp_active_task_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = AmberGold)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isBn) "১টি টাস্ক চালু আছে" else "1 Active Started Task",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (dark) Color(0xFFFDE68A) else Color(0xFF92400E),
                                )
                                Text(
                                    text = if (isBn) {
                                        "নতুন টাস্ক নিতে আগে এটি সাবমিট বা বাতিল করুন।"
                                    } else {
                                        "Submit or cancel it before starting a new task."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                            TextButton(
                                onClick = { activeTab = 1 },
                                modifier = Modifier.height(48.dp).testTag("mp_go_active_task_btn"),
                            ) {
                                Text(if (isBn) "দেখুন" else "Open", fontWeight = FontWeight.Bold, color = mpAccentText(dark))
                            }
                        }
                    }
                }
                // Rounded Search Bar + Filter Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(if (isBn) "টাস্ক খুঁজুন..." else "Search tasks...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        singleLine = true,
                        shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = if (dark) Color(0xFF1F2B26) else Color.White,
                            unfocusedContainerColor = if (dark) Color(0xFF1F2B26) else Color.White,
                            focusedBorderColor = MpDeepEmerald,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        ),
                        modifier = Modifier.weight(1f).testTag("mp_worker_search_input"),
                    )
                    Surface(
                        onClick = { showFilterPanel = !showFilterPanel },
                        shape = CircleShape,
                        color = if (showFilterPanel || selectedDevice != "ALL") MpDeepEmerald else (if (dark) Color(0xFF1F2B26) else Color.White),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        modifier = Modifier.size(50.dp).testTag("mp_worker_filter_btn"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.Tune,
                                contentDescription = "Filter",
                                tint = if (showFilterPanel || selectedDevice != "ALL") Color.White else MpDeepEmerald,
                            )
                        }
                    }
                }

                if (showFilterPanel) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (dark) Color(0xFF1D2824) else Color.White,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (isBn) "ডিভাইস ফিল্টার" else "Filter by Device", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                (listOf("ALL" to (if (isBn) "সব" else "All")) + MARKETPLACE_DEVICE_OPTIONS).forEach { (code, label) ->
                                    val sel = selectedDevice == code
                                    Surface(
                                        onClick = { selectedDevice = code },
                                        shape = CircleShape,
                                        color = if (sel) MpDeepEmerald else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Tag Pill Strip
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    (listOf("ALL") + MARKETPLACE_TAGS).forEach { tag ->
                        val sel = selectedTag == tag
                        val label = if (tag == "ALL") (if (isBn) "সব" else "All") else tag.lowercase().replaceFirstChar { it.uppercase() }
                        Surface(
                            onClick = { selectedTag = tag },
                            shape = CircleShape,
                            color = if (sel) MpDeepEmerald else (if (dark) Color(0xFF1F2B26) else Color.White),
                            border = if (sel) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                            modifier = Modifier.height(48.dp).testTag("mp_tag_$tag"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                    color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                // Recommended Header + Sort
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isBn) "প্রস্তাবিত টাস্ক" else "Recommended Tasks",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Surface(
                        onClick = {
                            sortMode = when (sortMode) {
                                WorkerSortMode.REWARD -> WorkerSortMode.SLOTS
                                WorkerSortMode.SLOTS -> WorkerSortMode.APPROVAL
                                WorkerSortMode.APPROVAL -> WorkerSortMode.REWARD
                            }
                        },
                        shape = CircleShape,
                        color = Color.Transparent,
                        modifier = Modifier.height(48.dp).testTag("mp_worker_sort_btn"),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
                            Text(
                                text = when (sortMode) {
                                    WorkerSortMode.REWARD -> if (isBn) "রিওয়ার্ড অনুযায়ী" else "Sort by reward"
                                    WorkerSortMode.SLOTS -> if (isBn) "স্পট অনুযায়ী" else "Sort by slots"
                                    WorkerSortMode.APPROVAL -> if (isBn) "অ্যাপ্রুভাল অনুযায়ী" else "Sort by approval"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald,
                            )
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = if (dark) Color(0xFF86EFAC) else MpDeepEmerald, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (filteredCampaigns.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (dark) Color(0xFF1D2824) else Color.White,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (isBn) "এই মুহূর্তে কোনো মিল থাকা টাস্ক নেই।" else "No matching tasks right now.",
                            modifier = Modifier.padding(20.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    filteredCampaigns.forEach { camp ->
                        WorkerCampaignCard(
                            campaign = camp,
                            coinsPerUsd = gw.coinsPerUsd,
                            isBn = isBn,
                            onClick = { detailCampaign = camp },
                        )
                    }
                }
            } else {
                // Earned Leaves Summary Banner
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MpDeepEmerald.copy(alpha = if (dark) 0.28f else 0.12f),
                    border = BorderStroke(1.dp, MpDeepEmerald.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().testTag("mp_worker_earned_leaves_card"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isBn) "মোট অর্জিত (অনুমোদিত)" else "Earned (Approved)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "+${AppConstants.formatCoins(computedEarnedLeaves, gw.coinsPerUsd)} (${AppConstants.formatUsdFromLeaves(computedEarnedLeaves, gw.coinsPerUsd)})",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = AmberGold.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = "${if (isBn) "পেন্ডিং" else "Pending"}: ${AppConstants.formatCoins(stats.pendingLeaves, gw.coinsPerUsd)} (${AppConstants.formatUsdFromLeaves(stats.pendingLeaves, gw.coinsPerUsd)})",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (dark) Color(0xFFFDE68A) else Color(0xFF92400E),
                            )
                        }
                    }
                }

                // Panel 2: 2x3 Clickable Color-Tinted KPI Card Grid
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MpTintedKpiCard(
                        icon = Icons.Filled.CheckCircle,
                        label = if (isBn) "অনুমোদিত" else "Approved",
                        value = stats.approved.toString().padStart(2, '0'),
                        tint = MpDeepEmerald,
                        selected = subFilter == WorkerSubFilter.APPROVED,
                        onClick = { subFilter = if (subFilter == WorkerSubFilter.APPROVED) WorkerSubFilter.ALL else WorkerSubFilter.APPROVED },
                        testTag = "mp_kpi_approved",
                        modifier = Modifier.weight(1f),
                    )
                    MpTintedKpiCard(
                        icon = Icons.Filled.Schedule,
                        label = if (isBn) "পেন্ডিং" else "Pending",
                        value = stats.pending.toString().padStart(2, '0'),
                        tint = AmberGold,
                        selected = subFilter == WorkerSubFilter.PENDING,
                        onClick = { subFilter = if (subFilter == WorkerSubFilter.PENDING) WorkerSubFilter.ALL else WorkerSubFilter.PENDING },
                        testTag = "mp_kpi_pending",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MpTintedKpiCard(
                        icon = Icons.Filled.Eco,
                        label = if (isBn) "পেন্ডিং (Leaves)" else "Pending (Leaves)",
                        value = "${AppConstants.formatCoins(stats.pendingLeaves, gw.coinsPerUsd)} (${AppConstants.formatUsdFromLeaves(stats.pendingLeaves, gw.coinsPerUsd)})",
                        tint = MpTealEmerald,
                        selected = subFilter == WorkerSubFilter.PENDING_LEAVES,
                        onClick = { subFilter = if (subFilter == WorkerSubFilter.PENDING_LEAVES) WorkerSubFilter.ALL else WorkerSubFilter.PENDING_LEAVES },
                        testTag = "mp_kpi_pending_leaves",
                        modifier = Modifier.weight(1f),
                    )
                    MpTintedKpiCard(
                        icon = Icons.Filled.Sync,
                        label = if (isBn) "রিচেক পেন্ডিং" else "Recheck Pending",
                        value = stats.recheckCount.toString().padStart(2, '0'),
                        tint = CyberCyan,
                        selected = subFilter == WorkerSubFilter.RECHECK,
                        onClick = { subFilter = if (subFilter == WorkerSubFilter.RECHECK) WorkerSubFilter.ALL else WorkerSubFilter.RECHECK },
                        testTag = "mp_kpi_recheck",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MpTintedKpiCard(
                        icon = Icons.Filled.Balance,
                        label = if (isBn) "আপিল" else "Appealed",
                        value = stats.appealCount.toString().padStart(2, '0'),
                        tint = AmberGold,
                        selected = subFilter == WorkerSubFilter.APPEALED,
                        onClick = { subFilter = if (subFilter == WorkerSubFilter.APPEALED) WorkerSubFilter.ALL else WorkerSubFilter.APPEALED },
                        testTag = "mp_kpi_appealed",
                        modifier = Modifier.weight(1f),
                    )
                    MpTintedKpiCard(
                        icon = Icons.Filled.Cancel,
                        label = if (isBn) "বাতিল" else "Rejected",
                        value = (stats.rejected + stats.rejectedOpen).toString().padStart(2, '0'),
                        tint = RoseError,
                        selected = subFilter == WorkerSubFilter.FINAL_REJECTED,
                        onClick = { subFilter = if (subFilter == WorkerSubFilter.FINAL_REJECTED) WorkerSubFilter.ALL else WorkerSubFilter.FINAL_REJECTED },
                        testTag = "mp_kpi_rejected",
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(2.dp))
                val filteredLeavesTotal = filteredMySubs.sumOf { it.estimatedLeaves(gw.coinsPerUsd) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = when (subFilter) {
                                WorkerSubFilter.ALL -> if (isBn) "টাস্ক হিস্টোরি" else "Task History"
                                WorkerSubFilter.APPROVED -> if (isBn) "অনুমোদিত টাস্ক" else "Approved Tasks"
                                WorkerSubFilter.PENDING -> if (isBn) "পেন্ডিং টাস্ক" else "Pending Tasks"
                                WorkerSubFilter.PENDING_LEAVES -> if (isBn) "পেন্ডিং আয় টাস্ক" else "Pending Earnings Tasks"
                                WorkerSubFilter.RECHECK -> if (isBn) "রিচেক পেন্ডিং টাস্ক" else "Recheck Pending"
                                WorkerSubFilter.APPEALED -> if (isBn) "আপিল টাস্ক" else "Appealed Tasks"
                                WorkerSubFilter.FINAL_REJECTED -> if (isBn) "বাতিল টাস্ক" else "Rejected Tasks"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${filteredMySubs.size} ${if (isBn) "টি" else "items"} • ${AppConstants.formatCoins(filteredLeavesTotal, gw.coinsPerUsd)} (${AppConstants.formatUsdFromLeaves(filteredLeavesTotal, gw.coinsPerUsd)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (subFilter != WorkerSubFilter.ALL) {
                        Surface(
                            onClick = { subFilter = WorkerSubFilter.ALL },
                            shape = CircleShape,
                            color = MpDeepEmerald.copy(alpha = 0.14f),
                            modifier = Modifier.height(48.dp).testTag("mp_kpi_reset_all"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text(
                                    text = if (isBn) "সব দেখুন" else "All",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                if (filteredMySubs.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (dark) Color(0xFF1D2824) else Color.White,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (subFilter == WorkerSubFilter.ALL) {
                                if (isBn) "আপনি এখনো কোনো টাস্ক শুরু করেননি।" else "You haven't started any tasks yet."
                            } else {
                                if (isBn) "এই ক্যাটাগরিতে কোনো টাস্ক নেই।" else "No tasks in this filter."
                            },
                            modifier = Modifier.padding(20.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    filteredMySubs.forEach { sub ->
                        WorkerSubmissionCard(
                            sub = sub,
                            coinsPerUsd = gw.coinsPerUsd,
                            nowMs = nowTickMs,
                            isBn = isBn,
                            onOpenTask = { submitTarget = sub },
                            onSubmitProof = { submitTarget = sub },
                            onCancelTask = { requestCancelSubmission(sub) },
                            onRecheck = { disputeTarget = sub to "RECHECK" },
                            onAppeal = { disputeTarget = sub to "APPEAL" },
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }

    disputeTarget?.let { (sub, dtype) ->
        WorkerDisputeDialog(
            disputeType = dtype,
            imgbbConfigured = gw.imgbbConfigured,
            isBn = isBn,
            onDismiss = { disputeTarget = null },
            onSubmit = { note, urls ->
                busy = true
                errorMsg = null
                scope.launch {
                    BackendApiClient.post(
                        "/api/marketplace/submission/dispute",
                        JSONObject()
                            .put("submissionId", sub.id)
                            .put("type", dtype)
                            .put("note", note)
                            .put("newProofUrls", JSONArray(urls)),
                    ).onSuccess {
                        banner = if (dtype == "RECHECK") {
                            if (isBn) "রিচেক অনুরোধ পাঠানো হয়েছে।" else "Recheck request sent to advertiser."
                        } else {
                            if (isBn) "অ্যাডমিন আপিল জমা হয়েছে।" else "Appeal escalated to Admin."
                        }
                        disputeTarget = null
                        load()
                    }.onFailure { errorMsg = it.message ?: "Request failed" }
                    busy = false
                }
            },
        )
    }
}

@Composable
private fun WorkerCampaignCard(
    campaign: MarketplaceCampaign,
    coinsPerUsd: Long,
    isBn: Boolean,
    onClick: () -> Unit,
) {
    val dark = isAppDarkTheme()
    val leaves = campaign.netLeaves(coinsPerUsd)
    val approvalTxt = campaign.approvalPercent?.let { "$it% ${if (isBn) "অ্যাপ্রুভ" else "approval"}" } ?: (if (isBn) "নতুন" else "New")
    val primaryTag = campaign.tags.firstOrNull().orEmpty().ifBlank { "REFERRAL" }
    val usedCount = (campaign.totalSlots - campaign.availableSlots).coerceAtLeast(0)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = if (dark) Color(0xFF1D2824) else Color.White,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().testTag("mp_campaign_card_${campaign.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                MarketplaceLogo(logoUrl = campaign.logoUrl, contentDescription = campaign.name, size = 50.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(campaign.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "$primaryTag • ${campaign.displayDevices(isBn)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (campaign.description.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            campaign.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Surface(shape = CircleShape, color = if (dark) MpDeepEmerald.copy(alpha = 0.36f) else MpMintPillBg) {
                    Text(
                        text = "+${AppConstants.formatCoins(leaves, coinsPerUsd)} (${AppConstants.formatUsdFromLeaves(leaves, coinsPerUsd)})",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (dark) Color(0xFF86EFAC) else MpMintPillText,
                    )
                }
            }

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                campaign.tags.take(2).forEach { tag ->
                    MpSoftTagChip(tag.lowercase().replaceFirstChar { it.uppercase() }, MpDeepEmerald)
                }
                MpSoftTagChip(campaign.displayCountries(isBn), MpTealEmerald)
                MpSoftTagChip("${campaign.availableSlots} ${if (isBn) "টি স্পট বাকি" else "spots left"}", CyberCyan)
                if (campaign.minSubmitMinutes > 0) {
                    MpSoftTagChip(
                        if (isBn) "অপেক্ষা ${campaign.minSubmitMinutes} মি." else "Wait ${campaign.minSubmitMinutes}m",
                        AmberGold,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.Group, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                    Text(
                        text = "$usedCount / ${campaign.totalSlots} ${if (isBn) "স্লট" else "slots"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = if (dark) Color(0xFF86EFAC) else MpDeepEmerald, modifier = Modifier.size(14.dp))
                    Text(
                        text = approvalTxt,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            MpMiniProgressBar(progress = campaign.usedRatio)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(if (campaign.availableSlots > 0) MpDeepEmerald else RoseError))
                    Text(
                        text = "Avg. ${formatApprovalTime(campaign.avgApprovalSec)} • ${if (campaign.availableSlots > 0) (if (isBn) "উপলব্ধ" else "Available") else (if (isBn) "পূর্ণ" else "Full")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (campaign.availableSlots > 0) (if (dark) Color(0xFF86EFAC) else MpDeepEmerald) else RoseError,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Surface(shape = CircleShape, color = MpDeepEmerald) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (isBn) "বিস্তারিত" else "View Task",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkerSubmissionCard(
    sub: MarketplaceSubmission,
    coinsPerUsd: Long,
    nowMs: Long,
    isBn: Boolean,
    onOpenTask: () -> Unit,
    onSubmitProof: () -> Unit,
    onCancelTask: () -> Unit,
    onRecheck: () -> Unit,
    onAppeal: () -> Unit,
) {
    val dark = isAppDarkTheme()
    val displayStatus = if (sub.status == "CHARGEBACK_APPROVED") {
        "CHARGEBACK_APPROVED"
    } else {
        sub.status
    }
    val stColor = marketplaceStatusColor(displayStatus)
    val relTime = formatRelativeIsoTime(sub.createdAt, sub.submittedAtMs)
    val waitRemaining = sub.submitUnlockAtMs > nowMs
    val waitLabel = if (waitRemaining) formatCountdownMmSs(sub.submitUnlockAtMs, nowMs) else ""

    Surface(
        onClick = onOpenTask,
        modifier = Modifier.fillMaxWidth().testTag("mp_sub_card_${sub.id}"),
        shape = RoundedCornerShape(18.dp),
        color = if (dark) Color(0xFF1D2824) else Color.White,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MarketplaceLogo(logoUrl = sub.campaignLogoUrl, contentDescription = sub.campaignName, size = 44.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(sub.campaignName.ifBlank { "Task" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (relTime.isNotBlank()) {
                        Text(relTime, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MpSoftTagChip(marketplaceStatusLabel(displayStatus, isBn), stColor)
                    Text(
                        text = "+${AppConstants.formatCoins(sub.estimatedLeaves(coinsPerUsd), coinsPerUsd)} (${AppConstants.formatUsdFromLeaves(sub.estimatedLeaves(coinsPerUsd), coinsPerUsd)})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald,
                    )
                }
            }

            if (sub.status == "RESERVED" && (sub.reservedUntilMs == 0L || sub.reservedUntilMs > nowMs)) {
                val campActive = sub.isCampaignActive
                if (!campActive) {
                    val campStLabel = marketplaceStatusLabel(sub.campaignStatus, isBn)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RoseError.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (isBn) {
                                "টাস্ক স্ট্যাটাস: $campStLabel — এখন প্রুফ জমা বন্ধ আছে। অনুগ্রহ করে টাস্ক বাতিল করুন।"
                            } else {
                                "Task status: $campStLabel — submission is disabled. Please cancel this task."
                            },
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = RoseError,
                        )
                    }
                } else if (waitRemaining) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AmberGold.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (isBn) {
                                "সাবমিট আনলক হতে বাকি: $waitLabel • অপেক্ষা শেষে প্রুফ জমা দিন"
                            } else {
                                "Wait $waitLabel before submitting proof"
                            },
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = if (dark) Color(0xFFFDE68A) else Color(0xFF92400E),
                        )
                    }
                } else {
                    Text(
                        text = if (isBn) {
                            "বাকি সময়: ${formatRemainingMs(sub.reservedUntilMs, nowMs)} • সাবমিট করলে স্লট সংরক্ষিত হবে"
                        } else {
                            "Submit within ${formatRemainingMs(sub.reservedUntilMs, nowMs)} • Slot taken on submit"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberGold,
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onCancelTask,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, RoseError.copy(alpha = 0.6f)),
                        modifier = Modifier.weight(0.9f).height(48.dp).testTag("mp_cancel_task_${sub.id}"),
                    ) {
                        Text(if (isBn) "বাতিল" else "Cancel", color = RoseError, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onSubmitProof,
                        enabled = campActive && !waitRemaining,
                        colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald),
                        shape = CircleShape,
                        modifier = Modifier.weight(1.3f).height(48.dp).testTag("mp_open_submit_${sub.id}"),
                    ) {
                        Text(
                            text = when {
                                waitRemaining -> if (isBn) "অপেক্ষা $waitLabel" else "Wait $waitLabel"
                                else -> if (isBn) "প্রুফ জমা দিন" else "Submit Proof"
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            } else if ((sub.status == "PENDING" || sub.status == "RECHECK_PENDING") && sub.reviewDeadlineMs > nowMs) {
                Text(
                    text = if (isBn) "অটো অ্যাপ্রুভাল বাকি: ${formatRemainingMs(sub.reviewDeadlineMs, nowMs)}" else "Auto-approves in ${formatRemainingMs(sub.reviewDeadlineMs, nowMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (sub.status == "REJECTED_OPEN") {
                Text(
                    text = "${if (isBn) "কারণ" else "Reason"}: ${sub.rejectReason.ifBlank { "Invalid" }}${if (sub.rejectNote.isNotBlank()) " — ${sub.rejectNote}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = RoseError,
                )
                Text(
                    text = if (isBn) "ডিসপিউট উইন্ডো বাকি: ${formatRemainingMs(sub.disputeDeadlineMs, nowMs)}" else "Dispute window: ${formatRemainingMs(sub.disputeDeadlineMs, nowMs)} left",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyberCyan,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (sub.canRequestRecheck) {
                        OutlinedButton(onClick = onRecheck, shape = CircleShape, modifier = Modifier.weight(1f).height(48.dp)) {
                            Text(if (isBn) "রিচেক (১×)" else "Recheck (1x)", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = onAppeal,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Text(if (isBn) "অ্যাডমিন আপিল" else "Appeal to Admin", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
