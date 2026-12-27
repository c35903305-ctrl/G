package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.AppConstants
import com.example.core.LocalStrings
import com.example.data.remote.BackendApiClient
import com.example.ui.components.GlassCard
import com.example.ui.components.SoftTextField
import com.example.ui.components.StatusChip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun MarketplaceWorkerScreen(
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    val isBn = strings.isBengali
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

    var detailCampaign by remember { mutableStateOf<MarketplaceCampaign?>(null) }
    var submitTarget by remember { mutableStateOf<MarketplaceSubmission?>(null) }
    var disputeTarget by remember { mutableStateOf<Pair<MarketplaceSubmission, String>?>(null) } // submission, RECHECK|APPEAL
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

    LaunchedEffect(Unit) { load() }

    BackHandler {
        when {
            submitTarget != null -> submitTarget = null
            detailCampaign != null -> detailCampaign = null
            else -> onBack()
        }
    }

    val gw = overview?.gateways ?: MarketplaceGateways()
    val campaigns = overview?.activeCampaigns.orEmpty().filter { c ->
        val matchesTag = selectedTag == "ALL" || c.tags.any { it.equals(selectedTag, ignoreCase = true) }
        val q = searchQuery.trim()
        val matchesQ = q.isBlank() || c.name.contains(q, ignoreCase = true) || c.description.contains(q, ignoreCase = true)
        matchesTag && matchesQ
    }
    val mySubs = overview?.mySubmissions.orEmpty()
    val stats = overview?.workerStats ?: MarketplaceWorkerStats()

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Header
        Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f), shadowElevation = 4.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = {
                    when {
                        submitTarget != null -> submitTarget = null
                        detailCampaign != null -> detailCampaign = null
                        else -> onBack()
                    }
                }, modifier = Modifier.testTag("mp_worker_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "রেফার টাস্ক মার্কেটপ্লেস" else "Refer Tasks",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    Text(
                        text = if (isBn) "রেফারেল সম্পন্ন করে Leaves আয় করুন" else "Complete referrals & earn Leaves",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { load() }, modifier = Modifier.testTag("mp_worker_refresh_btn")) {
                    Icon(Icons.Filled.Refresh, contentDescription = strings.refresh)
                }
            }
        }

        // Sub-screens: Submit Proof OR Campaign Detail
        val curSubmit = submitTarget
        val curDetail = detailCampaign
        if (curSubmit != null) {
            WorkerSubmitProofView(
                submission = curSubmit,
                imgbbConfigured = gw.imgbbConfigured,
                isBn = isBn,
                busy = busy,
                onSubmit = { text, urls ->
                    busy = true
                    errorMsg = null
                    scope.launch {
                        BackendApiClient.post(
                            "/api/marketplace/task/submit",
                            JSONObject()
                                .put("submissionId", curSubmit.id)
                                .put("proofText", text)
                                .put("proofImageUrls", JSONArray(urls))
                                .put("deviceFingerprint", marketplaceDeviceFingerprint(context)),
                        ).onSuccess {
                            banner = if (isBn) "প্রুফ জমা হয়েছে! ৪৮ ঘন্টার মধ্যে যাচাই হবে।" else "Proof submitted! Review within 48h."
                            submitTarget = null
                            activeTab = 1
                            load()
                        }.onFailure {
                            errorMsg = it.message ?: "Submit failed"
                        }
                        busy = false
                    }
                },
                onBack = { submitTarget = null },
                errorMsg = errorMsg,
            )
            return@Column
        }

        if (curDetail != null) {
            WorkerCampaignDetailView(
                campaign = curDetail,
                coinsPerUsd = gw.coinsPerUsd,
                commissionPercent = gw.commissionPercent,
                isBn = isBn,
                busy = busy,
                errorMsg = errorMsg,
                onStartTask = {
                    busy = true
                    errorMsg = null
                    scope.launch {
                        BackendApiClient.post(
                            "/api/marketplace/task/reserve",
                            JSONObject()
                                .put("campaignId", curDetail.id)
                                .put("deviceFingerprint", marketplaceDeviceFingerprint(context)),
                        ).onSuccess { resp ->
                            val subObj = resp.optJSONObject("submission")
                            if (subObj != null) {
                                banner = if (isBn) "স্লট ৩ ঘন্টার জন্য সংরক্ষিত হয়েছে!" else "Slot reserved for 3 hours!"
                                detailCampaign = null
                                activeTab = 1
                                load()
                            }
                        }.onFailure {
                            errorMsg = it.message ?: "Could not reserve slot"
                        }
                        busy = false
                    }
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
                                JSONObject()
                                    .put("targetType", "CAMPAIGN")
                                    .put("targetId", tid)
                                    .put("reason", reason),
                            ).onSuccess {
                                banner = if (isBn) "রিপোর্ট পাঠানো হয়েছে।" else "Report submitted."
                            }.onFailure {
                                errorMsg = it.message ?: "Report failed"
                            }
                            reportTargetId = null
                        }
                    },
                )
            }
            return@Column
        }

        TabRow(selectedTabIndex = activeTab) {
            Tab(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                text = { Text(if (isBn) "টাস্ক (${campaigns.size})" else "Explore (${campaigns.size})", fontWeight = FontWeight.Bold) },
                modifier = Modifier.testTag("mp_worker_tab_explore"),
            )
            Tab(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                text = { Text(if (isBn) "আমার টাস্ক (${mySubs.size})" else "My Tasks (${mySubs.size})", fontWeight = FontWeight.Bold) },
                modifier = Modifier.testTag("mp_worker_tab_mine"),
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
                Surface(shape = RoundedCornerShape(12.dp), color = ElectricEmerald.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                    Text(msg, modifier = Modifier.padding(12.dp), color = ElectricEmerald, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
            }
            errorMsg?.let { msg ->
                Surface(shape = RoundedCornerShape(12.dp), color = RoseError.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                    Text(msg, modifier = Modifier.padding(12.dp), color = RoseError, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
            }

            if (loading && overview == null) {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ElectricEmerald)
                }
            } else if (activeTab == 0) {
                SoftTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = if (isBn) "ক্যাম্পেইন খুঁজুন" else "Search campaigns",
                    placeholder = if (isBn) "নাম লিখুন..." else "Search by name...",
                    singleLine = true,
                    testTag = "mp_worker_search_input",
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    (listOf("ALL") + MARKETPLACE_TAGS).forEach { tag ->
                        val sel = selectedTag == tag
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (sel) ElectricEmerald else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { selectedTag = tag },
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
                if (campaigns.isEmpty()) {
                    GlassCard(elevation = 4.dp) {
                        Text(
                            text = if (isBn) "এই মুহূর্তে কোনো রেফার ক্যাম্পেইন নেই।" else "No active referral campaigns right now.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    campaigns.forEach { camp ->
                        WorkerCampaignCard(
                            campaign = camp,
                            coinsPerUsd = gw.coinsPerUsd,
                            isBn = isBn,
                            onClick = { detailCampaign = camp },
                        )
                    }
                }
            } else {
                // Worker KPI Summary
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MarketplaceKpiTile(if (isBn) "অনুমোদিত" else "Approved", "${stats.approved}", ElectricEmerald, Modifier.weight(1f))
                    MarketplaceKpiTile(if (isBn) "পেন্ডিং" else "Pending", "${stats.pending}", AmberGold, Modifier.weight(1f))
                    MarketplaceKpiTile(if (isBn) "পেন্ডিং Leaves" else "Pending Leaves", AppConstants.formatCoins(stats.pendingLeaves), CyberCyan, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MarketplaceKpiTile(if (isBn) "রিচেক" else "Recheck", "${stats.recheckCount}", CyberCyan, Modifier.weight(1f))
                    MarketplaceKpiTile(if (isBn) "আপিল" else "Appealed", "${stats.appealCount}", AmberGold, Modifier.weight(1f))
                    MarketplaceKpiTile(if (isBn) "বাতিল" else "Final Rej.", "${stats.rejected}", RoseError, Modifier.weight(1f))
                }

                if (mySubs.isEmpty()) {
                    GlassCard(elevation = 4.dp) {
                        Text(
                            text = if (isBn) "আপনি এখনো কোনো রেফার টাস্ক শুরু করেননি।" else "You haven't started any referral tasks yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    mySubs.forEach { sub ->
                        WorkerSubmissionCard(
                            sub = sub,
                            coinsPerUsd = gw.coinsPerUsd,
                            isBn = isBn,
                            onSubmitProof = { submitTarget = sub },
                            onRecheck = { disputeTarget = sub to "RECHECK" },
                            onAppeal = { disputeTarget = sub to "APPEAL" },
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    disputeTarget?.let { (sub, dtype) ->
        WorkerDisputeDialog(
            submission = sub,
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
                    }.onFailure {
                        errorMsg = it.message ?: "Request failed"
                    }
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
    val leaves = campaign.netLeaves(coinsPerUsd)
    val approvalTxt = campaign.approvalPercent?.let { "$it%" } ?: (if (isBn) "নতুন" else "New")
    GlassCard(
        elevation = 6.dp,
        onClick = onClick,
        modifier = Modifier.testTag("mp_campaign_card_${campaign.id}"),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            MarketplaceLogo(logoUrl = campaign.logoUrl, contentDescription = campaign.name, size = 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(campaign.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (campaign.description.isNotBlank()) {
                    Text(campaign.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.width(8.dp))
            Surface(shape = RoundedCornerShape(14.dp), color = ElectricEmerald.copy(alpha = 0.14f)) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.End) {
                    Text("+$leaves", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ElectricEmerald)
                    Text(if (isBn) "Leaves" else formatUsd(campaign.workerNetUsd, 3), style = MaterialTheme.typography.labelSmall, color = ElectricEmerald)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            campaign.tags.take(3).forEach { tag ->
                StatusChip(text = tag, color = CyberCyan)
            }
            StatusChip(text = "${campaign.availableSlots}/${campaign.totalSlots} ${if (isBn) "স্পট" else "slots"}", color = if (campaign.availableSlots > 0) ElectricEmerald else RoseError)
            StatusChip(text = "${if (isBn) "অ্যাপ্রুভাল" else "Approve"}: $approvalTxt", color = AmberGold)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "${if (isBn) "দেশ" else "Geo"}: ${campaign.allowedCountries}  •  ${if (isBn) "ডিভাইস" else "Device"}: ${campaign.allowedDevices}  •  ${if (isBn) "গড় সময়" else "Avg"}: ${formatApprovalTime(campaign.avgApprovalSec)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun WorkerCampaignDetailView(
    campaign: MarketplaceCampaign,
    coinsPerUsd: Long,
    commissionPercent: Int,
    isBn: Boolean,
    busy: Boolean,
    errorMsg: String?,
    onStartTask: () -> Unit,
    onReport: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val leaves = campaign.netLeaves(coinsPerUsd)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassCard(elevation = 7.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MarketplaceLogo(logoUrl = campaign.logoUrl, contentDescription = campaign.name, size = 56.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(campaign.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (isBn) "+$leaves Leaves (${commissionPercent}% ফি বাদে)" else "+$leaves Leaves (${formatUsd(campaign.workerNetUsd, 3)} net after ${commissionPercent}% fee)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = ElectricEmerald,
                    )
                }
            }
            if (campaign.description.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(campaign.description, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                campaign.tags.forEach { StatusChip(it, CyberCyan) }
                StatusChip("${campaign.availableSlots}/${campaign.totalSlots} ${if (isBn) "বাকি" else "left"}", ElectricEmerald)
                StatusChip(campaign.proofType.replace("_", " "), AmberGold)
            }
        }

        GlassCard(elevation = 5.dp) {
            Text(if (isBn) "কাজের নির্দেশনা" else "Task Instructions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(campaign.instructions, style = MaterialTheme.typography.bodyMedium)
            if (campaign.mediaUrls.isNotEmpty() || campaign.videoUrl.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                if (campaign.videoUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = { openExternalUrl(context, campaign.videoUrl) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBn) "ভিডিও নির্দেশনা দেখুন" else "Watch Video Guide")
                    }
                    Spacer(Modifier.height(6.dp))
                }
                campaign.mediaUrls.forEachIndexed { idx, mUrl ->
                    OutlinedButton(
                        onClick = { openExternalUrl(context, mUrl) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBn) "রেফারেন্স ছবি #${idx + 1}" else "Reference Image #${idx + 1}")
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }

        GlassCard(elevation = 4.dp) {
            Text(
                text = if (isBn) {
                    "• দেশ: ${campaign.allowedCountries}\n• ডিভাইস: ${campaign.allowedDevices}\n• টাস্ক শুরু করলে স্লট ৩ ঘন্টার জন্য সংরক্ষিত থাকবে।\n• প্রুফ জমার ৪৮ ঘন্টার মধ্যে যাচাই না হলে অটো অনুমোদিত হবে।\n• বাতিল হলে ২৪ ঘন্টার মধ্যে ${if (campaign.allowRecheck) "১ বার রিচেক বা " else ""}অ্যাডমিন আপিল করতে পারবেন।"
                } else {
                    "• Geo: ${campaign.allowedCountries}\n• Device: ${campaign.allowedDevices}\n• Starting locks 1 slot for 3 hours.\n• Unreviewed proofs auto-approve after 48 hours.\n• On rejection, ${if (campaign.allowRecheck) "1x Recheck or " else ""}Admin Appeal is open for 24 hours."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        errorMsg?.let { Text(it, color = RoseError, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold) }

        Button(
            onClick = onStartTask,
            enabled = !busy && campaign.availableSlots > 0,
            colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("mp_start_task_btn"),
        ) {
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isBn) "টাস্ক শুরু করুন (৩ ঘন্টা স্লট লক)" else "Start Task (Lock 3h Slot)", fontWeight = FontWeight.Bold)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack, modifier = Modifier.height(48.dp)) {
                Text(if (isBn) "ফিরে যান" else "Back")
            }
            TextButton(onClick = onReport, modifier = Modifier.height(48.dp).testTag("mp_report_campaign_btn")) {
                Icon(Icons.Filled.Flag, contentDescription = null, tint = RoseError, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isBn) "রিপোর্ট" else "Report Campaign", color = RoseError)
            }
        }
    }
}

@Composable
private fun WorkerSubmitProofView(
    submission: MarketplaceSubmission,
    imgbbConfigured: Boolean,
    isBn: Boolean,
    busy: Boolean,
    errorMsg: String?,
    onSubmit: (String, List<String>) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var proofText by remember { mutableStateOf("") }
    var manualUrl by remember { mutableStateOf("") }
    val uploadedUrls = remember { mutableStateListOf<String>() }
    var uploading by remember { mutableStateOf(false) }
    var localErr by remember { mutableStateOf<String?>(null) }

    val needsImage = submission.proofType == "SINGLE_IMAGE" || submission.proofType == "MULTI_IMAGE"
    val maxImages = if (submission.proofType == "MULTI_IMAGE") 5 else 1

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        uploading = true
        localErr = null
        scope.launch {
            uploadPickedImageToWorker(context, uri, "proof")
                .onSuccess { url ->
                    if (uploadedUrls.size < maxImages) uploadedUrls.add(url)
                }
                .onFailure { localErr = it.message ?: "Upload failed" }
            uploading = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassCard(accentBorder = AmberGold, elevation = 6.dp) {
            Text(submission.campaignName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Schedule, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                Text(
                    text = if (isBn) "বাকি সময়: ${formatRemainingMs(submission.reservedUntilMs)}" else "Time left: ${formatRemainingMs(submission.reservedUntilMs)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = AmberGold,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        GlassCard(elevation = 6.dp) {
            SoftTextField(
                value = proofText,
                onValueChange = { proofText = it },
                label = if (isBn) "প্রুফ বিবরণ (ইউজারেম/নোট)" else "Proof Details (username / note)",
                placeholder = if (isBn) "আপনার সাইনআপ ইমেইল/ইউজারনেম লিখুন..." else "Enter signup ID, username or completion note...",
                singleLine = false,
                testTag = "mp_proof_text_input",
                modifier = Modifier.fillMaxWidth(),
            )
            if (needsImage) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (isBn) "স্ক্রিনশট প্রুফ (${uploadedUrls.size}/$maxImages)" else "Screenshot Proof (${uploadedUrls.size}/$maxImages)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                if (!imgbbConfigured) {
                    Text(
                        text = if (isBn) "ImgBB আপলোড কী এখনো সার্ভারে সেট করা হয়নি। নিচে ইমেজ লিংক পেস্ট করতে পারেন।" else "ImgBB upload key is not configured on Worker yet. Paste an image URL below or configure IMGBB_API_KEY.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberGold,
                    )
                    Spacer(Modifier.height(6.dp))
                }
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !uploading && uploadedUrls.size < maxImages,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mp_pick_proof_img_btn"),
                ) {
                    if (uploading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBn) "গ্যালারি থেকে স্ক্রিনশট আপলোড" else "Upload Screenshot from Gallery")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftTextField(
                        value = manualUrl,
                        onValueChange = { manualUrl = it },
                        label = if (isBn) "অথবা ইমেজ URL" else "Or Image URL",
                        placeholder = "https://...",
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val clean = manualUrl.trim()
                            if (clean.startsWith("https://") || clean.startsWith("http://")) {
                                if (uploadedUrls.size < maxImages) {
                                    uploadedUrls.add(clean)
                                    manualUrl = ""
                                }
                            } else {
                                localErr = "Enter a valid https:// image URL"
                            }
                        },
                        enabled = uploadedUrls.size < maxImages,
                        modifier = Modifier.height(48.dp),
                    ) { Text(if (isBn) "যোগ" else "Add") }
                }

                uploadedUrls.forEachIndexed { idx, imgUrl ->
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AsyncImage(
                            model = imgUrl,
                            contentDescription = "Proof ${idx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)),
                        )
                        Text(imgUrl, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { uploadedUrls.removeAt(idx) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = RoseError)
                        }
                    }
                }
            }
        }

        localErr?.let { Text(it, color = RoseError, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold) }
        errorMsg?.let { Text(it, color = RoseError, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold) }

        Button(
            onClick = { onSubmit(proofText.trim(), uploadedUrls.toList()) },
            enabled = !busy && !uploading && (if (needsImage) uploadedUrls.isNotEmpty() else proofText.trim().length >= 3),
            colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("mp_submit_proof_btn"),
        ) {
            if (busy) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            else Text(if (isBn) "প্রুফ জমা দিন" else "Submit Proof", fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterHorizontally).height(48.dp)) {
            Text(if (isBn) "বাতিল" else "Cancel")
        }
    }
}

@Composable
private fun WorkerSubmissionCard(
    sub: MarketplaceSubmission,
    coinsPerUsd: Long,
    isBn: Boolean,
    onSubmitProof: () -> Unit,
    onRecheck: () -> Unit,
    onAppeal: () -> Unit,
) {
    val stColor = marketplaceStatusColor(sub.status)
    val nowMs = System.currentTimeMillis()
    GlassCard(elevation = 5.dp) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            MarketplaceLogo(logoUrl = sub.campaignLogoUrl, contentDescription = sub.campaignName, size = 40.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(sub.campaignName.ifBlank { "Campaign" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("+${sub.estimatedLeaves(coinsPerUsd)} Leaves", style = MaterialTheme.typography.labelMedium, color = ElectricEmerald, fontWeight = FontWeight.SemiBold)
            }
            StatusChip(marketplaceStatusLabel(sub.status, isBn), stColor)
        }
        if (sub.status == "RESERVED" && sub.reservedUntilMs > nowMs) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isBn) "প্রুফ জমা দেওয়ার বাকি সময়: ${formatRemainingMs(sub.reservedUntilMs, nowMs)}" else "Submit within ${formatRemainingMs(sub.reservedUntilMs, nowMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = AmberGold,
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onSubmitProof,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mp_open_submit_${sub.id}"),
            ) {
                Text(if (isBn) "প্রুফ জমা দিন" else "Submit Proof", fontWeight = FontWeight.Bold)
            }
        } else if ((sub.status == "PENDING" || sub.status == "RECHECK_PENDING") && sub.reviewDeadlineMs > nowMs) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isBn) "অটো অ্যাপ্রুভাল বাকি: ${formatRemainingMs(sub.reviewDeadlineMs, nowMs)}" else "Auto-approves in ${formatRemainingMs(sub.reviewDeadlineMs, nowMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (sub.status == "REJECTED_OPEN") {
            Spacer(Modifier.height(6.dp))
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
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (sub.allowRecheck && !sub.recheckUsed) {
                    OutlinedButton(onClick = onRecheck, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text(if (isBn) "রিচেক (১×)" else "Recheck (1x)", fontWeight = FontWeight.Bold)
                    }
                }
                Button(
                    onClick = onAppeal,
                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Text(if (isBn) "অ্যাডমিন আপিল" else "Appeal", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun WorkerDisputeDialog(
    submission: MarketplaceSubmission,
    disputeType: String,
    imgbbConfigured: Boolean,
    isBn: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, List<String>) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf("") }
    var urlInput by remember { mutableStateOf("") }
    val newUrls = remember { mutableStateListOf<String>() }
    var uploading by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        uploading = true
        scope.launch {
            uploadPickedImageToWorker(context, uri, "dispute").onSuccess { newUrls.add(it) }
            uploading = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (disputeType == "RECHECK") {
                    if (isBn) "রিচেক অনুরোধ (১ বার)" else "Request Recheck (1x)"
                } else {
                    if (isBn) "অ্যাডমিন আপিল" else "Appeal to Admin"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = if (isBn) "ব্যাখ্যা লিখুন" else "Explanation",
                    placeholder = if (isBn) "কেন কাজটি সঠিক..." else "Explain why your proof is valid...",
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (imgbbConfigured) {
                    OutlinedButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !uploading,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text(if (uploading) "Uploading..." else (if (isBn) "নতুন স্ক্রিনশট যোগ" else "Add New Screenshot"))
                    }
                } else {
                    SoftTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = if (isBn) "ঐচ্ছিক নতুন ইমেজ URL" else "Optional Image URL",
                        placeholder = "https://...",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val out = newUrls.toMutableList()
                    val clean = urlInput.trim()
                    if (clean.startsWith("https://") || clean.startsWith("http://")) out.add(clean)
                    onSubmit(note.trim(), out)
                },
                enabled = !uploading && note.trim().length >= 3,
            ) {
                Text(if (isBn) "পাঠান" else "Submit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isBn) "বাতিল" else "Cancel") }
        },
    )
}

@Composable
fun MarketplaceReportDialog(
    isBn: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isBn) "রিপোর্ট করুন" else "Report") },
        text = {
            SoftTextField(
                value = reason,
                onValueChange = { reason = it },
                label = if (isBn) "সমস্যার বিবরণ" else "Reason",
                placeholder = if (isBn) "কেন রিপোর্ট করছেন লিখুন..." else "Describe the issue...",
                singleLine = false,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(onClick = { onSubmit(reason.trim()) }, enabled = reason.trim().length >= 3) {
                Text(if (isBn) "পাঠান" else "Submit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isBn) "বাতিল" else "Cancel") }
        },
    )
}
