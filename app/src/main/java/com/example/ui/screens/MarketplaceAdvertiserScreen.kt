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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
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
import org.json.JSONObject

@Composable
fun MarketplaceAdvertiserScreen(
    onOpenAdvertiserWallet: () -> Unit,
) {
    val strings = LocalStrings.current
    val isBn = strings.isBengali
    val scope = rememberCoroutineScope()

    var overview by remember { mutableStateOf<MarketplaceOverview?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var banner by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var activeTab by remember { mutableIntStateOf(0) } // 0=Overview, 1=Review, 2=Create

    var rejectTarget by remember { mutableStateOf<MarketplaceSubmission?>(null) }
    var cancelTarget by remember { mutableStateOf<MarketplaceCampaign?>(null) }
    var blockTarget by remember { mutableStateOf<MarketplaceSubmission?>(null) }
    var reportTarget by remember { mutableStateOf<String?>(null) }

    fun load() {
        loading = true
        errorMsg = null
        scope.launch {
            fetchMarketplaceOverview()
                .onSuccess { overview = it }
                .onFailure { errorMsg = it.message ?: "Failed to load advertiser dashboard" }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    val wallet = overview?.wallet ?: MarketplaceWallet()
    val stats = overview?.advStats ?: MarketplaceAdvStats()
    val gw = overview?.gateways ?: MarketplaceGateways()
    val myCampaigns = overview?.myCampaigns.orEmpty()
    val reviewQueue = overview?.advSubmissions.orEmpty().filter {
        it.status == "PENDING" || it.status == "RECHECK_PENDING"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f), shadowElevation = 4.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "অ্যাডভার্টাইজার ড্যাশবোর্ড" else "Advertiser Dashboard",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${if (isBn) "ব্যালেন্স" else "Available"}: ${formatUsd(wallet.availableUsd, 2)}  •  ${if (isBn) "এসক্রো" else "Escrow"}: ${formatUsd(wallet.reservedUsd, 2)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricEmerald,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                IconButton(onClick = { load() }, modifier = Modifier.testTag("adv_dash_refresh_btn")) {
                    Icon(Icons.Filled.Refresh, contentDescription = strings.refresh)
                }
            }
        }

        TabRow(selectedTabIndex = activeTab) {
            Tab(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                text = { Text(if (isBn) "ক্যাম্পেইন (${myCampaigns.size})" else "Campaigns", fontWeight = FontWeight.Bold) },
                modifier = Modifier.testTag("adv_tab_campaigns"),
            )
            Tab(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                text = { Text(if (isBn) "রিভিউ (${reviewQueue.size})" else "Review (${reviewQueue.size})", fontWeight = FontWeight.Bold) },
                modifier = Modifier.testTag("adv_tab_review"),
            )
            Tab(
                selected = activeTab == 2,
                onClick = { activeTab = 2 },
                text = { Text(if (isBn) "তৈরি করুন" else "Create", fontWeight = FontWeight.Bold) },
                modifier = Modifier.testTag("adv_tab_create"),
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
            } else when (activeTab) {
                0 -> {
                    // Hero Balance Card
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF0E3B2B), Color(0xFF155E75))))
                            .padding(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(if (isBn) "অ্যাডভার্টাইজার ব্যালেন্স" else "Escrow Available", style = MaterialTheme.typography.labelMedium, color = Color(0xFFD1FAE5))
                                Text(formatUsd(wallet.availableUsd, 2), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            Button(
                                onClick = onOpenAdvertiserWallet,
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0E3B2B)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp).testTag("adv_dash_deposit_btn"),
                            ) {
                                Text(if (isBn) "ডিপোজিট" else "Deposit", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MarketplaceKpiTile(if (isBn) "চালু" else "Active", "${stats.activeCampaigns}", ElectricEmerald, Modifier.weight(1f))
                        MarketplaceKpiTile(if (isBn) "সম্পন্ন" else "Done", "${stats.completedCampaigns}", CyberCyan, Modifier.weight(1f))
                        MarketplaceKpiTile(if (isBn) "রেফার কেনা" else "Purchased", "${stats.totalPurchased}", AmberGold, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MarketplaceKpiTile(if (isBn) "অনুমোদিত" else "Approved", "${stats.approved}", ElectricEmerald, Modifier.weight(1f))
                        MarketplaceKpiTile(if (isBn) "পেন্ডিং" else "Pending", "${stats.pending}", AmberGold, Modifier.weight(1f))
                        MarketplaceKpiTile(if (isBn) "চূড়ান্ত বাতিল" else "Final Rej.", "${stats.rejected}", RoseError, Modifier.weight(1f))
                    }

                    if (myCampaigns.isEmpty()) {
                        GlassCard(elevation = 4.dp) {
                            Text(
                                text = if (isBn) "আপনার এখনো কোনো ক্যাম্পেইন নেই। 'তৈরি করুন' ট্যাব থেকে শুরু করুন!" else "No campaigns yet. Open the Create tab to launch your first campaign.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        myCampaigns.forEach { camp ->
                            AdvertiserCampaignCard(
                                camp = camp,
                                isBn = isBn,
                                busy = busy,
                                onTogglePause = {
                                    busy = true
                                    errorMsg = null
                                    val act = if (camp.status == "ACTIVE") "PAUSE" else "RESUME"
                                    scope.launch {
                                        BackendApiClient.post(
                                            "/api/marketplace/campaign/action",
                                            JSONObject().put("campaignId", camp.id).put("action", act),
                                        ).onSuccess {
                                            banner = if (act == "PAUSE") "Campaign paused." else "Campaign resumed."
                                            load()
                                        }.onFailure { errorMsg = it.message ?: "Action failed" }
                                        busy = false
                                    }
                                },
                                onCancel = { cancelTarget = camp },
                            )
                        }
                    }
                }
                1 -> {
                    if (reviewQueue.isEmpty()) {
                        GlassCard(elevation = 4.dp) {
                            Text(
                                text = if (isBn) "রিভিউ করার মতো কোনো পেন্ডিং প্রুফ নেই।" else "All caught up! No pending proofs to review.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        reviewQueue.forEach { sub ->
                            AdvertiserReviewCard(
                                sub = sub,
                                isBn = isBn,
                                busy = busy,
                                onApprove = {
                                    busy = true
                                    errorMsg = null
                                    scope.launch {
                                        BackendApiClient.post(
                                            "/api/marketplace/submission/review",
                                            JSONObject().put("submissionId", sub.id).put("decision", "APPROVE"),
                                        ).onSuccess {
                                            banner = if (isBn) "অনুমোদিত! ওয়ার্কারকে Leaves দেওয়া হয়েছে।" else "Approved! Worker credited with Leaves."
                                            load()
                                        }.onFailure { errorMsg = it.message ?: "Approve failed" }
                                        busy = false
                                    }
                                },
                                onReject = { rejectTarget = sub },
                                onBlock = { blockTarget = sub },
                                onReport = { reportTarget = sub.workerId },
                            )
                        }
                    }
                }
                2 -> {
                    MarketplaceCreateCampaignForm(
                        availableUsd = wallet.availableUsd,
                        gateways = gw,
                        isBn = isBn,
                        onCreated = { msg ->
                            banner = msg
                            activeTab = 0
                            load()
                        },
                        onOpenWallet = onOpenAdvertiserWallet,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    rejectTarget?.let { sub ->
        AdvertiserRejectDialog(
            isBn = isBn,
            onDismiss = { rejectTarget = null },
            onConfirm = { reason, note ->
                busy = true
                errorMsg = null
                scope.launch {
                    BackendApiClient.post(
                        "/api/marketplace/submission/review",
                        JSONObject()
                            .put("submissionId", sub.id)
                            .put("decision", "REJECT")
                            .put("rejectReason", reason)
                            .put("rejectNote", note),
                    ).onSuccess {
                        banner = if (isBn) "বাতিল করা হয়েছে। অর্থ ২৪ ঘন্টার জন্য ফ্রোজেন থাকবে।" else "Rejected. Reward held in Frozen for 24h dispute window."
                        rejectTarget = null
                        load()
                    }.onFailure { errorMsg = it.message ?: "Reject failed" }
                    busy = false
                }
            },
        )
    }

    cancelTarget?.let { camp ->
        val estRefund = camp.availableSlots * camp.rewardUsd
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            title = { Text(if (isBn) "ক্যাম্পেইন বাতিল করবেন?" else "Cancel Campaign?") },
            text = {
                Text(
                    if (isBn) "অব্যবহৃত ${camp.availableSlots}টি স্লটের ~${formatUsd(estRefund, 2)} সাথে সাথে অ্যাডভার্টাইজার ওয়ালেটে ফেরত যাবে।"
                    else "Refunds ~${formatUsd(estRefund, 2)} for ${camp.availableSlots} unused slot(s) back to your Available balance."
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                    onClick = {
                        busy = true
                        scope.launch {
                            BackendApiClient.post(
                                "/api/marketplace/campaign/action",
                                JSONObject().put("campaignId", camp.id).put("action", "CANCEL"),
                            ).onSuccess {
                                banner = if (isBn) "ক্যাম্পেইন বাতিল ও রিফান্ড সম্পন্ন হয়েছে।" else "Campaign cancelled and unused budget refunded."
                                cancelTarget = null
                                load()
                            }.onFailure { errorMsg = it.message ?: "Cancel failed" }
                            busy = false
                        }
                    },
                ) { Text(if (isBn) "বাতিল নিশ্চিত" else "Confirm Cancel") }
            },
            dismissButton = { TextButton(onClick = { cancelTarget = null }) { Text(if (isBn) "না" else "Keep") } },
        )
    }

    blockTarget?.let { sub ->
        AlertDialog(
            onDismissRequest = { blockTarget = null },
            title = { Text(if (isBn) "ইউজার ব্লক করবেন?" else "Block Worker?") },
            text = {
                Text(
                    if (isBn) "${sub.workerName} আর আপনার কোনো ক্যাম্পেইনে অংশ নিতে পারবে না।"
                    else "${sub.workerName} will be blocked from all your current and future campaigns."
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                    onClick = {
                        scope.launch {
                            BackendApiClient.post(
                                "/api/marketplace/block-user",
                                JSONObject().put("workerId", sub.workerId).put("reason", "Blocked from review queue"),
                            ).onSuccess {
                                banner = if (isBn) "ইউজারকে ব্লক করা হয়েছে।" else "Worker blocked across your campaigns."
                            }.onFailure { errorMsg = it.message ?: "Block failed" }
                            blockTarget = null
                        }
                    },
                ) { Text(if (isBn) "ব্লক" else "Block") }
            },
            dismissButton = { TextButton(onClick = { blockTarget = null }) { Text(if (isBn) "বাতিল" else "Cancel") } },
        )
    }

    reportTarget?.let { uid ->
        MarketplaceReportDialog(
            isBn = isBn,
            onDismiss = { reportTarget = null },
            onSubmit = { reason ->
                scope.launch {
                    BackendApiClient.post(
                        "/api/marketplace/report",
                        JSONObject().put("targetType", "USER").put("targetId", uid).put("reason", reason),
                    ).onSuccess { banner = if (isBn) "রিপোর্ট জমা হয়েছে।" else "User reported." }
                        .onFailure { errorMsg = it.message ?: "Report failed" }
                    reportTarget = null
                }
            },
        )
    }
}

@Composable
private fun AdvertiserCampaignCard(
    camp: MarketplaceCampaign,
    isBn: Boolean,
    busy: Boolean,
    onTogglePause: () -> Unit,
    onCancel: () -> Unit,
) {
    val activeOrPaused = camp.status == "ACTIVE" || camp.status == "PAUSED"
    GlassCard(elevation = 5.dp) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            MarketplaceLogo(logoUrl = camp.logoUrl, contentDescription = camp.name, size = 44.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(camp.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "${formatUsd(camp.rewardUsd, 3)}/ref  •  ${camp.completedCount}/${camp.totalSlots} done  •  ${camp.availableSlots} left",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusChip(marketplaceStatusLabel(camp.status, isBn), marketplaceStatusColor(camp.status))
        }
        if (activeOrPaused) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onTogglePause, enabled = !busy, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(if (camp.status == "ACTIVE") Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (camp.status == "ACTIVE") (if (isBn) "বিরতি" else "Pause") else (if (isBn) "চালু" else "Resume"))
                }
                OutlinedButton(onClick = onCancel, enabled = !busy, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = null, tint = RoseError, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "বাতিল" else "Cancel", color = RoseError)
                }
            }
        }
    }
}

@Composable
private fun AdvertiserReviewCard(
    sub: MarketplaceSubmission,
    isBn: Boolean,
    busy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onBlock: () -> Unit,
    onReport: () -> Unit,
) {
    val context = LocalContext.current
    GlassCard(elevation = 6.dp) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(sub.campaignName.ifBlank { "Campaign" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("${sub.workerName}  •  ${formatUsd(sub.rewardUsd, 3)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StatusChip(marketplaceStatusLabel(sub.status, isBn), marketplaceStatusColor(sub.status))
        }
        if (sub.proofText.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth()) {
                Text(sub.proofText, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
        if (sub.proofImageUrls.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sub.proofImageUrls.forEachIndexed { idx, imgUrl ->
                    AsyncImage(
                        model = imgUrl,
                        contentDescription = "Proof #${idx + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { openExternalUrl(context, imgUrl) },
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onApprove,
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald),
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isBn) "অনুমোদন" else "Approve", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onReject,
                enabled = !busy,
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Icon(Icons.Filled.Close, contentDescription = null, tint = RoseError, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isBn) "বাতিল" else "Reject", color = RoseError, fontWeight = FontWeight.Bold)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onBlock, modifier = Modifier.height(48.dp)) {
                Icon(Icons.Filled.Block, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isBn) "ব্লক" else "Block User", color = AmberGold)
            }
            TextButton(onClick = onReport, modifier = Modifier.height(48.dp)) {
                Icon(Icons.Filled.Flag, contentDescription = null, tint = RoseError, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isBn) "রিপোর্ট" else "Report", color = RoseError)
            }
        }
    }
}

@Composable
private fun AdvertiserRejectDialog(
    isBn: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var selectedReason by remember { mutableStateOf(MARKETPLACE_REJECT_REASONS.first()) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isBn) "প্রুফ বাতিল করুন" else "Reject Submission") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isBn) "বাতিল করলে অর্থ ২৪ ঘন্টার জন্য Frozen থাকবে (ওয়ার্কার রিচেক/আপিল করতে পারবে)।"
                    else "Reward stays Frozen for 24h while worker can Recheck or Appeal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberGold,
                )
                MARKETPLACE_REJECT_REASONS.forEach { reason ->
                    val sel = selectedReason == reason
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (sel) RoseError.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth().clickable { selectedReason = reason },
                    ) {
                        Text(
                            text = reason,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                            color = if (sel) RoseError else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                SoftTextField(
                    value = note,
                    onValueChange = { note = it.take(400) },
                    label = if (isBn) "অতিরিক্ত নোট (ঐচ্ছিক)" else "Additional Note (optional)",
                    placeholder = if (isBn) "কারণ লিখুন..." else "Details for the worker...",
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                onClick = { onConfirm(selectedReason, note.trim()) },
            ) { Text(if (isBn) "বাতিল নিশ্চিত" else "Reject") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (isBn) "ফিরে যান" else "Cancel") } },
    )
}
