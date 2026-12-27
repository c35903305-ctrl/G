package com.example.ui.screens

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
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.LocalStrings
import com.example.data.remote.BackendApiClient
import com.example.ui.components.SoftTextField
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.RoseError
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun MarketplaceAdvertiserScreen(
    onOpenAdvertiserWallet: () -> Unit,
) {
    val strings = LocalStrings.current
    val isBn = strings.isBengali
    val dark = isAppDarkTheme()
    val scope = rememberCoroutineScope()

    var overview by remember { mutableStateOf<MarketplaceOverview?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var banner by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var activeTab by remember { mutableIntStateOf(0) } // 0=Campaigns, 1=Review, 2=Create
    var reviewSubTab by remember { mutableIntStateOf(0) } // 0=Pending, 1=History
    var showAllCampaigns by remember { mutableStateOf(false) }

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
    val allAdvSubs = overview?.advSubmissions.orEmpty()
    val reviewQueue = allAdvSubs.filter { it.status == "PENDING" || it.status == "RECHECK_PENDING" }
    val reviewHistory = allAdvSubs.filter { it.status != "PENDING" && it.status != "RECHECK_PENDING" }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header matching Panel 3 & 4
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (activeTab == 1) {
                        if (isBn) "রিভিউ সাবমিশন" else "Review Submissions"
                    } else {
                        if (isBn) "অ্যাডভার্টাইজার ড্যাশবোর্ড" else "Advertiser Dashboard"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    text = if (activeTab == 1) {
                        if (isBn) "ইউজারদের প্রুফ যাচাই করুন" else "Verify user task proofs"
                    } else {
                        "${if (isBn) "ব্যালেন্স" else "Available"}: ${formatUsd(wallet.availableUsd, 2)} • ${if (isBn) "এসক্রো" else "Escrow"}: ${formatUsd(wallet.reservedUsd, 2)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (activeTab == 1 && reviewQueue.isNotEmpty()) {
                Surface(shape = CircleShape, color = AmberGold.copy(alpha = 0.20f)) {
                    Text(
                        text = "${reviewQueue.size} Pending",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = AmberGold,
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
            IconButton(onClick = { load() }, modifier = Modifier.testTag("adv_dash_refresh_btn")) {
                Icon(Icons.Filled.Refresh, contentDescription = strings.refresh, tint = MpDeepEmerald)
            }
        }

        // Top 3-Segment Pill Bar
        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            MpSegmentedTabs(
                tabs = listOf(
                    if (isBn) "ক্যাম্পেইন" else "Campaigns",
                    if (isBn) "রিভিউ (${reviewQueue.size})" else "Review (${reviewQueue.size})",
                    if (isBn) "তৈরি" else "Create",
                ),
                selectedIndex = activeTab,
                onSelect = { activeTab = it },
                testTagPrefix = "adv_tab",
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
            } else when (activeTab) {
                0 -> {
                    // Panel 3: Deep Emerald Hero Balance Card
                    MpEmeraldHeroCard(
                        title = if (isBn) "ব্যবহারযোগ্য ব্যালেন্স" else "Available Balance",
                        balanceUsd = wallet.availableUsd,
                        bdtRate = gw.usdToBdtRate,
                        reservedUsd = wallet.reservedUsd,
                        frozenUsd = wallet.frozenUsd,
                        spentUsd = wallet.spentUsd,
                        isBn = isBn,
                        actionButtonLabel = if (isBn) "ডিপোজিট" else "Deposit",
                        onActionClick = onOpenAdvertiserWallet,
                        actionTestTag = "adv_dash_deposit_btn",
                    )

                    // Campaign Performance Card w/ Ascending Green Bars
                    val approvalLabel = stats.approvalRatePercent?.let { "$it% ${if (isBn) "অ্যাপ্রুভাল" else "Approval"} ↗" }
                        ?: (if (isBn) "নতুন" else "No reviews yet")
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = if (dark) Color(0xFF1D2824) else Color.White,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MpDeepEmerald.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.BarChart, contentDescription = null, tint = MpDeepEmerald)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (isBn) "ক্যাম্পেইন পারফরম্যান্স" else "Campaign Performance",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    approvalLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald,
                                )
                            }
                            MpMiniPerformanceBars(modifier = Modifier.width(68.dp).height(42.dp))
                        }
                    }

                    // Mini Stats Strip
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MarketplaceKpiTile(if (isBn) "চালু" else "Active", "${stats.activeCampaigns}", MpDeepEmerald, Modifier.weight(1f))
                        MarketplaceKpiTile(if (isBn) "কেনা" else "Refs", "${stats.totalPurchased}", MpTealEmerald, Modifier.weight(1f))
                        MarketplaceKpiTile(if (isBn) "পেন্ডিং" else "Pending", "${stats.pending}", AmberGold, Modifier.weight(1f))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(if (isBn) "আপনার ক্যাম্পেইন" else "Your Campaigns", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (myCampaigns.size > 4) {
                            TextButton(onClick = { showAllCampaigns = !showAllCampaigns }) {
                                Text(
                                    if (showAllCampaigns) (if (isBn) "কম দেখুন" else "Show less") else (if (isBn) "সব দেখুন →" else "See all →"),
                                    color = MpDeepEmerald,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    val displayed = if (showAllCampaigns) myCampaigns else myCampaigns.take(4)
                    if (displayed.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (dark) Color(0xFF1D2824) else Color.White,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (isBn) "এখনো কোনো ক্যাম্পেইন নেই। 'তৈরি' ট্যাব থেকে শুরু করুন!" else "No campaigns yet. Tap Create to launch your first referral campaign.",
                                modifier = Modifier.padding(20.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        displayed.forEach { camp ->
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
                    // Panel 4: Review Sub-Tabs
                    MpSegmentedTabs(
                        tabs = listOf(
                            if (isBn) "পেন্ডিং (${reviewQueue.size})" else "Pending (${reviewQueue.size})",
                            if (isBn) "হিস্টোরি (${reviewHistory.size})" else "History (${reviewHistory.size})",
                        ),
                        selectedIndex = reviewSubTab,
                        onSelect = { reviewSubTab = it },
                        testTagPrefix = "adv_review_sub",
                    )

                    if (reviewSubTab == 0) {
                        if (reviewQueue.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (dark) Color(0xFF1D2824) else Color.White,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = if (isBn) "রিভিউ করার মতো কোনো পেন্ডিং প্রুফ নেই।" else "All caught up! No pending proofs to review.",
                                    modifier = Modifier.padding(20.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            reviewQueue.forEach { sub ->
                                AdvertiserReviewCard(
                                    sub = sub,
                                    coinsPerUsd = gw.coinsPerUsd,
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
                    } else {
                        if (reviewHistory.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (dark) Color(0xFF1D2824) else Color.White,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = if (isBn) "এখনো কোনো রিভিউ হিস্টোরি নেই।" else "No reviewed submissions yet.",
                                    modifier = Modifier.padding(20.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            reviewHistory.forEach { sub ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (dark) Color(0xFF1D2824) else Color.White,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        MarketplaceLogo(sub.campaignLogoUrl, sub.campaignName, size = 40.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(sub.campaignName.ifBlank { "Campaign" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${sub.workerName} • ${formatRelativeIsoTime(sub.createdAt, sub.submittedAtMs)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        MpSoftTagChip(marketplaceStatusLabel(sub.status, isBn), marketplaceStatusColor(sub.status))
                                    }
                                }
                            }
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
            Spacer(Modifier.height(18.dp))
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
    val dark = isAppDarkTheme()
    val activeOrPaused = camp.status == "ACTIVE" || camp.status == "PAUSED"
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = if (dark) Color(0xFF1D2824) else Color.White,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MarketplaceLogo(logoUrl = camp.logoUrl, contentDescription = camp.name, size = 46.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(camp.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${camp.tags.firstOrNull().orEmpty().ifBlank { "REFERRAL" }} • ${camp.displayDevices(isBn)} • ${camp.displayCountries(isBn)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                MpSoftTagChip(marketplaceStatusLabel(camp.status, isBn), marketplaceStatusColor(camp.status))
                if (activeOrPaused) {
                    Box {
                        IconButton(onClick = { menuOpen = true }, enabled = !busy) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Options")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(if (camp.status == "ACTIVE") (if (isBn) "বিরতি" else "Pause") else (if (isBn) "চালু" else "Resume")) },
                                leadingIcon = { Icon(if (camp.status == "ACTIVE") Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onTogglePause()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (isBn) "ক্যাম্পেইন বাতিল" else "Cancel Campaign", color = RoseError) },
                                leadingIcon = { Icon(Icons.Filled.Close, contentDescription = null, tint = RoseError) },
                                onClick = {
                                    menuOpen = false
                                    onCancel()
                                },
                            )
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "${camp.completedCount} / ${camp.totalSlots} ${if (isBn) "রেফারেল" else "referrals"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${formatUsd(camp.rewardUsd, 3)}/ref",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            MpMiniProgressBar(progress = camp.usedRatio)
            Text(
                text = "${camp.availableSlots} ${if (isBn) "টি স্লট বাকি" else "slots left"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AdvertiserReviewCard(
    sub: MarketplaceSubmission,
    coinsPerUsd: Long,
    isBn: Boolean,
    busy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onBlock: () -> Unit,
    onReport: () -> Unit,
) {
    val context = LocalContext.current
    val dark = isAppDarkTheme()
    var menuOpen by remember { mutableStateOf(false) }
    val relTime = formatRelativeIsoTime(sub.createdAt, sub.submittedAtMs)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = if (dark) Color(0xFF1D2824) else Color.White,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MarketplaceLogo(logoUrl = sub.campaignLogoUrl, contentDescription = sub.campaignName, size = 44.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(sub.campaignName.ifBlank { "Campaign" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${sub.workerName}${if (relTime.isNotBlank()) " • $relTime" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(shape = CircleShape, color = if (dark) MpDeepEmerald.copy(alpha = 0.36f) else MpMintPillBg) {
                    Text(
                        text = "${sub.estimatedLeaves(coinsPerUsd)} L",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (dark) Color(0xFF86EFAC) else MpMintPillText,
                    )
                }
            }

            // Tinted Submitted Proof Box
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (isBn) "জমা দেওয়া প্রুফ" else "Submitted Proof", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (dark) Color(0xFF23322D) else Color(0xFFF1F5F9),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (sub.proofText.isNotBlank()) {
                            Text(sub.proofText, style = MaterialTheme.typography.bodySmall)
                        }
                        if (sub.proofImageUrls.isNotEmpty()) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                sub.proofImageUrls.forEachIndexed { idx, imgUrl ->
                                    AsyncImage(
                                        model = imgUrl,
                                        contentDescription = "Proof #${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(82.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { openExternalUrl(context, imgUrl) },
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.Image, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(14.dp))
                                Text("${sub.proofImageUrls.size} image(s) • tap to open", style = MaterialTheme.typography.labelSmall, color = CyberCyan, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Soft Emerald Approve + Soft Rose Reject Pills + Overflow
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onApprove,
                    enabled = !busy,
                    shape = CircleShape,
                    color = MpDeepEmerald.copy(alpha = if (dark) 0.34f else 0.14f),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("adv_approve_${sub.id}"),
                ) {
                    Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = if (dark) Color(0xFF86EFAC) else MpDeepEmerald, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "অনুমোদন" else "Approve", fontWeight = FontWeight.Bold, color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald)
                    }
                }
                Surface(
                    onClick = onReject,
                    enabled = !busy,
                    shape = CircleShape,
                    color = RoseError.copy(alpha = if (dark) 0.28f else 0.13f),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("adv_reject_${sub.id}"),
                ) {
                    Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Close, contentDescription = null, tint = RoseError, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "বাতিল" else "Reject", fontWeight = FontWeight.Bold, color = RoseError)
                    }
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "More actions")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(if (isBn) "ইউজার ব্লক" else "Block User", color = AmberGold) },
                            leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null, tint = AmberGold) },
                            onClick = {
                                menuOpen = false
                                onBlock()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(if (isBn) "রিপোর্ট" else "Report", color = RoseError) },
                            leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null, tint = RoseError) },
                            onClick = {
                                menuOpen = false
                                onReport()
                            },
                        )
                    }
                }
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
