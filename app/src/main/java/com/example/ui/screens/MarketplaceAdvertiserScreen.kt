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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.core.AppConstants
import com.example.core.LocalStrings
import com.example.data.remote.BackendApiClient
import com.example.ui.components.SoftTextField
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.RoseError
import kotlinx.coroutines.launch
import org.json.JSONObject

private val ADV_VISIBLE_SUB_STATUSES = setOf(
    "PENDING",
    "RECHECK_PENDING",
    "APPROVED",
    "AUTO_APPROVED",
    "REJECTED_OPEN",
    "APPEALED",
    "FINAL_REJECTED",
    "CHARGEBACK_OPEN",
    "CHARGEBACK_APPROVED",
    "CHARGEBACK_REJECTED",
)

@Composable
fun MarketplaceAdvertiserScreen(
    onOpenAdvertiserWallet: () -> Unit,
    workerUrl: String = "",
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
    var activeTab by remember { mutableIntStateOf(0) } // 0=Tasks, 1=Create
    var selectedCampaignId by remember { mutableStateOf<String?>(null) }
    var reviewSubTab by remember { mutableIntStateOf(0) } // 0=Pending, 1=History
    var showAllCampaigns by remember { mutableStateOf(false) }

    var rejectTarget by remember { mutableStateOf<MarketplaceSubmission?>(null) }
    var chargebackTarget by remember { mutableStateOf<MarketplaceSubmission?>(null) }
    var cancelTarget by remember { mutableStateOf<MarketplaceCampaign?>(null) }
    var relaunchTarget by remember { mutableStateOf<MarketplaceCampaign?>(null) }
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

    LaunchedEffect(workerUrl) {
        if (workerUrl.isNotBlank()) {
            BackendApiClient.workerUrl = workerUrl.trim().trimEnd('/')
        }
        if (overview == null) {
            load()
        }
    }

    val wallet = overview?.wallet ?: MarketplaceWallet()
    val stats = overview?.advStats ?: MarketplaceAdvStats()
    val gw = overview?.gateways ?: MarketplaceGateways()
    val myCampaigns = overview?.myCampaigns.orEmpty()
    // Strictly hide RESERVED (started), EXPIRED, and CANCELLED from Advertiser completely
    val allAdvSubs = overview?.advSubmissions.orEmpty()
        .filter { ADV_VISIBLE_SUB_STATUSES.contains(it.status.uppercase()) }

    val selectedCampaign = selectedCampaignId?.let { cid -> myCampaigns.firstOrNull { it.id == cid } }
    val campSubs = if (selectedCampaign != null) {
        allAdvSubs.filter { it.campaignId == selectedCampaign.id }
    } else {
        emptyList()
    }
    val campPendingQueue = campSubs.filter { it.status == "PENDING" || it.status == "RECHECK_PENDING" }
    val campHistory = campSubs.filter { it.status != "PENDING" && it.status != "RECHECK_PENDING" }
    val totalPendingReviews = allAdvSubs.count { it.status == "PENDING" || it.status == "RECHECK_PENDING" }
    val nowMs = System.currentTimeMillis()

    BackHandler(enabled = selectedCampaign != null || relaunchTarget != null) {
        if (selectedCampaign != null) {
            selectedCampaignId = null
            reviewSubTab = 0
        } else {
            relaunchTarget = null
            activeTab = 0
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (selectedCampaign != null) 8.dp else 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (selectedCampaign != null) {
                IconButton(
                    onClick = {
                        selectedCampaignId = null
                        reviewSubTab = 0
                    },
                    modifier = Modifier.testTag("adv_task_subs_back_btn"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (selectedCampaign != null) {
                        selectedCampaign.name
                    } else {
                        if (isBn) "অ্যাডভার্টাইজার ড্যাশবোর্ড" else "Advertiser Dashboard"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (selectedCampaign != null) {
                        if (isBn) "এই টাস্কের জমা হওয়া প্রুফ যাচাই করুন" else "Review submitted proofs for this task"
                    } else {
                        "${if (isBn) "ব্যালেন্স" else "Available"}: ${formatUsd(wallet.availableUsd, 2)} • ${if (isBn) "এসক্রো" else "Escrow"}: ${formatUsd(wallet.reservedUsd, 2)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selectedCampaign != null && campPendingQueue.isNotEmpty()) {
                Surface(shape = CircleShape, color = RoseError.copy(alpha = 0.16f)) {
                    Text(
                        text = "${campPendingQueue.size} Pending",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = RoseError,
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
            IconButton(onClick = { load() }, modifier = Modifier.testTag("adv_dash_refresh_btn")) {
                Icon(Icons.Filled.Refresh, contentDescription = strings.refresh, tint = mpAccentText(dark))
            }
        }

        // Top 2-Segment Pill Bar (only when not inside a specific task's submissions)
        if (selectedCampaign == null) {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                MpSegmentedTabs(
                    tabs = listOf(
                        if (isBn) "টাস্ক (${myCampaigns.size})" else "Tasks (${myCampaigns.size})",
                        if (isBn) "পোস্ট করুন" else "Create",
                    ),
                    selectedIndex = activeTab,
                    onSelect = { idx ->
                        if (idx == 0) relaunchTarget = null
                        activeTab = idx
                    },
                    testTagPrefix = "adv_tab",
                )
            }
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
            } else if (selectedCampaign != null) {
                // Dedicated Per-Task Submissions View
                MpSegmentedTabs(
                    tabs = listOf(
                        if (isBn) "পেন্ডিং (${campPendingQueue.size})" else "Pending (${campPendingQueue.size})",
                        if (isBn) "হিস্টোরি (${campHistory.size})" else "History (${campHistory.size})",
                    ),
                    selectedIndex = reviewSubTab,
                    onSelect = { reviewSubTab = it },
                    testTagPrefix = "adv_review_sub",
                )

                if (reviewSubTab == 0) {
                    if (campPendingQueue.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (dark) Color(0xFF1D2824) else Color.White,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (isBn) "এই টাস্কে রিভিউ করার মতো কোনো পেন্ডিং প্রুফ নেই।" else "No pending proofs for this task right now.",
                                modifier = Modifier.padding(20.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        campPendingQueue.forEach { sub ->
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
                                            banner = if (isBn) "অনুমোদিত! ওয়ার্কারকে রিওয়ার্ড দেওয়া হয়েছে।" else "Approved! Worker credited in Leaves."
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
                    if (campHistory.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (dark) Color(0xFF1D2824) else Color.White,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (isBn) "এই টাস্কে এখনো কোনো রিভিউ হিস্টোরি নেই।" else "No reviewed submissions for this task yet.",
                                modifier = Modifier.padding(20.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        val context = LocalContext.current
                        campHistory.forEach { sub ->
                            val isApproved = sub.status == "APPROVED" || sub.status == "AUTO_APPROVED"
                            val cbDeadline = sub.effectiveChargebackDeadlineMs()
                            val canRequestChargeback = isApproved && !sub.finalizedByAdmin && !sub.chargebackRequested && cbDeadline > nowMs
                            val displayStatus = when {
                                sub.status == "CHARGEBACK_APPROVED" -> "CHARGEBACK_APPROVED"
                                sub.chargebackRequested && sub.chargebackStatus.equals("OPEN", true) -> "CHARGEBACK_OPEN"
                                sub.chargebackRequested && sub.chargebackStatus.equals("REJECTED", true) -> "CHARGEBACK_REJECTED"
                                else -> sub.status
                            }
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (dark) Color(0xFF1D2824) else Color.White,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        MarketplaceLogo(sub.campaignLogoUrl, sub.campaignName, size = 40.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = sub.workerName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${AppConstants.formatCoins(sub.estimatedLeaves(gw.coinsPerUsd), gw.coinsPerUsd)} (${AppConstants.formatUsdFromLeaves(sub.estimatedLeaves(gw.coinsPerUsd), gw.coinsPerUsd)}) • ${formatRelativeIsoTime(sub.createdAt, sub.submittedAtMs)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        MpSoftTagChip(marketplaceStatusLabel(displayStatus, isBn), marketplaceStatusColor(displayStatus))
                                    }

                                    if (sub.proofText.isNotBlank()) {
                                        Text(
                                            text = sub.proofText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    if (sub.videoProofUrl.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = { openExternalUrl(context, sub.videoProofUrl) },
                                            shape = CircleShape,
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (isBn) "ভিডিও প্রুফ খুলুন" else "Open Video Proof", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }

                                    if (sub.proofImageUrls.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            sub.proofImageUrls.forEachIndexed { idx, imgUrl ->
                                                AsyncImage(
                                                    model = imgUrl,
                                                    contentDescription = "Proof #${idx + 1}",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(64.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .clickable { openExternalUrl(context, imgUrl) },
                                                )
                                            }
                                        }
                                    }

                                    if (sub.finalizedByAdmin) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MpDeepEmerald.copy(alpha = 0.12f),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = if (isBn) {
                                                    "অ্যাডমিন আপিল চূড়ান্ত সিদ্ধান্ত — কোনো চার্জব্যাক প্রযোজ্য নয়।"
                                                } else {
                                                    "Finalized by Admin appeal — no chargeback available."
                                                },
                                                modifier = Modifier.padding(10.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald,
                                            )
                                        }
                                    } else if (sub.status == "CHARGEBACK_APPROVED") {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = RoseError.copy(alpha = 0.12f),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = if (isBn) {
                                                    "চার্জব্যাক অনুমোদিত — অর্থ ফেরত/এসক্রোতে যুক্ত ও স্লট পুনরায় খোলা হয়েছে।"
                                                } else {
                                                    "Chargeback approved — funds restored and slot reopened (if active)."
                                                },
                                                modifier = Modifier.padding(10.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = RoseError,
                                            )
                                        }
                                    } else if (sub.chargebackRequested) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = AmberGold.copy(alpha = 0.14f),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = if (isBn) {
                                                    "চার্জব্যাক স্ট্যাটাস: ${marketplaceStatusLabel(displayStatus, true)}${if (sub.chargebackReason.isNotBlank()) " • ${sub.chargebackReason}" else ""}"
                                                } else {
                                                    "Chargeback: ${marketplaceStatusLabel(displayStatus, false)}${if (sub.chargebackReason.isNotBlank()) " • ${sub.chargebackReason}" else ""}"
                                                },
                                                modifier = Modifier.padding(10.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = AmberGold,
                                            )
                                        }
                                    } else if (canRequestChargeback) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = if (isBn) {
                                                    "চার্জব্যাক সময় বাকি: ${formatRemainingMs(cbDeadline, nowMs)}"
                                                } else {
                                                    "Chargeback window: ${formatRemainingMs(cbDeadline, nowMs)} left"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            OutlinedButton(
                                                onClick = { chargebackTarget = sub },
                                                enabled = !busy,
                                                shape = CircleShape,
                                                border = BorderStroke(1.dp, RoseError.copy(alpha = 0.65f)),
                                                modifier = Modifier.height(48.dp).testTag("adv_chargeback_${sub.id}"),
                                            ) {
                                                Icon(Icons.Filled.ReportProblem, contentDescription = null, tint = RoseError, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = if (isBn) "চার্জব্যাক" else "Chargeback",
                                                    color = RoseError,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else when (activeTab) {
                0 -> {
                    // Deep Emerald Hero Balance Card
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

                    // Compact 2-Tile Stats Strip (Active + Pending only — Refs & Performance removed)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MarketplaceKpiTile(if (isBn) "চালু টাস্ক" else "Active Tasks", "${stats.activeCampaigns}", MpDeepEmerald, Modifier.weight(1f))
                        MarketplaceKpiTile(if (isBn) "পেন্ডিং রিভিউ" else "Pending Reviews", "$totalPendingReviews", if (totalPendingReviews > 0) RoseError else AmberGold, Modifier.weight(1f))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(if (isBn) "আপনার টাস্ক সমূহ" else "Your Tasks", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (myCampaigns.size > 6) {
                            TextButton(onClick = { showAllCampaigns = !showAllCampaigns }) {
                                Text(
                                    if (showAllCampaigns) (if (isBn) "কম দেখুন" else "Show less") else (if (isBn) "সব দেখুন →" else "See all →"),
                                    color = mpAccentText(dark),
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    val displayed = if (showAllCampaigns) myCampaigns else myCampaigns.take(6)
                    if (displayed.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (dark) Color(0xFF1D2824) else Color.White,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (isBn) "এখনো কোনো টাস্ক নেই। 'পোস্ট করুন' ট্যাব থেকে শুরু করুন!" else "No tasks yet. Tap Create to post your first task.",
                                modifier = Modifier.padding(20.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        displayed.forEach { camp ->
                            val pendingCountForCamp = maxOf(
                                camp.pendingReviewCount,
                                allAdvSubs.count { it.campaignId == camp.id && (it.status == "PENDING" || it.status == "RECHECK_PENDING") },
                            )
                            AdvertiserCampaignCard(
                                camp = camp,
                                pendingCount = pendingCountForCamp,
                                isBn = isBn,
                                busy = busy,
                                onOpenSubmissions = {
                                    selectedCampaignId = camp.id
                                    reviewSubTab = if (pendingCountForCamp > 0) 0 else 1
                                },
                                onTogglePause = {
                                    busy = true
                                    errorMsg = null
                                    val act = if (camp.status == "ACTIVE") "PAUSE" else "RESUME"
                                    scope.launch {
                                        BackendApiClient.post(
                                            "/api/marketplace/campaign/action",
                                            JSONObject().put("campaignId", camp.id).put("action", act),
                                        ).onSuccess {
                                            banner = if (act == "PAUSE") "Task paused." else "Task resumed."
                                            load()
                                        }.onFailure { errorMsg = it.message ?: "Action failed" }
                                        busy = false
                                    }
                                },
                                onCancel = { cancelTarget = camp },
                                onRelaunch = {
                                    relaunchTarget = camp
                                    activeTab = 1
                                },
                            )
                        }
                    }
                }

                1 -> {
                    MarketplaceCreateCampaignForm(
                        availableUsd = wallet.availableUsd,
                        gateways = gw,
                        isBn = isBn,
                        initialCampaign = relaunchTarget,
                        relaunchCampaignId = relaunchTarget?.id,
                        onCancelRelaunch = {
                            relaunchTarget = null
                            activeTab = 0
                        },
                        onCreated = { msg ->
                            banner = msg
                            relaunchTarget = null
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
            recheckAlreadyUsed = sub.recheckUsed,
            onDismiss = { rejectTarget = null },
            onConfirm = { reason, note, allowRecheck ->
                busy = true
                errorMsg = null
                scope.launch {
                    BackendApiClient.post(
                        "/api/marketplace/submission/review",
                        JSONObject()
                            .put("submissionId", sub.id)
                            .put("decision", "REJECT")
                            .put("rejectReason", reason)
                            .put("rejectNote", note)
                            .put("allowRecheckOnReject", allowRecheck),
                    ).onSuccess {
                        banner = if (allowRecheck) {
                            if (isBn) "বাতিল করা হয়েছে। ওয়ার্কার ১ বার রিচেকের সুযোগ পাবে।" else "Rejected. Worker may request 1x Recheck within 24h."
                        } else {
                            if (isBn) "বাতিল করা হয়েছে। ওয়ার্কার সরাসরি অ্যাডমিন আপিল করতে পারবে।" else "Rejected. Worker may Appeal to Admin within 24h."
                        }
                        rejectTarget = null
                        load()
                    }.onFailure { errorMsg = it.message ?: "Reject failed" }
                    busy = false
                }
            },
        )
    }

    chargebackTarget?.let { sub ->
        AdvertiserChargebackDialog(
            isBn = isBn,
            onDismiss = { chargebackTarget = null },
            onConfirm = { reason ->
                busy = true
                errorMsg = null
                scope.launch {
                    BackendApiClient.post(
                        "/api/marketplace/submission/chargeback",
                        JSONObject()
                            .put("submissionId", sub.id)
                            .put("reason", reason),
                    ).onSuccess {
                        banner = if (isBn) "চার্জব্যাক রিকোয়েস্ট অ্যাডমিনের কাছে পাঠানো হয়েছে।" else "Chargeback request submitted to Admin."
                        chargebackTarget = null
                        load()
                    }.onFailure { errorMsg = it.message ?: "Chargeback request failed" }
                    busy = false
                }
            },
        )
    }

    cancelTarget?.let { camp ->
        val estRefund = camp.availableSlots * camp.rewardUsd
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            title = { Text(if (isBn) "টাস্ক বাতিল করবেন?" else "Cancel Task?") },
            text = {
                Text(
                    if (isBn) {
                        "কেবল অব্যবহৃত ${camp.availableSlots}টি স্লটের ~${formatUsd(estRefund, 2)} সাথে সাথে ওয়ালেটে ফেরত যাবে।\n\nসতর্কতা: ইতিমধ্যে সাবমিট করা বা পেন্ডিং টাস্কগুলোর অর্থ চূড়ান্ত নিষ্পত্তি (অনুমোদন/বাতিল/চার্জব্যাক) না হওয়া পর্যন্ত রিফান্ড হবে না।"
                    } else {
                        "Only ~${formatUsd(estRefund, 2)} for ${camp.availableSlots} unused slot(s) will be refunded immediately.\n\nNote: Funds for already-submitted or active review tasks will NOT be refunded until final settlement (approval, rejection, or chargeback)."
                    }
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
                                banner = if (isBn) "টাস্ক বাতিল ও অব্যবহৃত বাজেট রিফান্ড হয়েছে।" else "Task cancelled and unused budget refunded."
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
                    if (isBn) "${sub.workerName} আর আপনার কোনো টাস্কে অংশ নিতে পারবে না।"
                    else "${sub.workerName} will be blocked from all your current and future tasks."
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
                                banner = if (isBn) "ইউজারকে ব্লক করা হয়েছে।" else "Worker blocked across your tasks."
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
    pendingCount: Int,
    isBn: Boolean,
    busy: Boolean,
    onOpenSubmissions: () -> Unit,
    onTogglePause: () -> Unit,
    onCancel: () -> Unit,
    onRelaunch: () -> Unit,
) {
    val dark = isAppDarkTheme()
    val activeOrPaused = camp.status == "ACTIVE" || camp.status == "PAUSED"
    val canRelaunch = camp.status == "CANCELLED" || camp.status == "COMPLETED"
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        onClick = onOpenSubmissions,
        modifier = Modifier.fillMaxWidth().testTag("adv_task_card_${camp.id}"),
        shape = RoundedCornerShape(20.dp),
        color = if (dark) Color(0xFF1D2824) else Color.White,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 2.dp,
        border = BorderStroke(
            if (pendingCount > 0) 1.5.dp else 1.dp,
            if (pendingCount > 0) RoseError.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    MarketplaceLogo(logoUrl = camp.logoUrl, contentDescription = camp.name, size = 46.dp)
                    if (pendingCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(RoseError)
                                .testTag("adv_task_badge_${camp.id}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (pendingCount > 99) "99" else "$pendingCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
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
                if (activeOrPaused || canRelaunch) {
                    Box {
                        IconButton(onClick = { menuOpen = true }, enabled = !busy) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Options")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (activeOrPaused) {
                                DropdownMenuItem(
                                    text = { Text(if (camp.status == "ACTIVE") (if (isBn) "বিরতি" else "Pause") else (if (isBn) "চালু" else "Resume")) },
                                    leadingIcon = { Icon(if (camp.status == "ACTIVE") Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        onTogglePause()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isBn) "টাস্ক বাতিল" else "Cancel Task", color = RoseError) },
                                    leadingIcon = { Icon(Icons.Filled.Close, contentDescription = null, tint = RoseError) },
                                    onClick = {
                                        menuOpen = false
                                        onCancel()
                                    },
                                )
                            }
                            if (canRelaunch) {
                                DropdownMenuItem(
                                    text = { Text(if (isBn) "পুনরায় চালু (Relaunch)" else "Relaunch Task", color = mpAccentText(dark)) },
                                    leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null, tint = mpAccentText(dark)) },
                                    onClick = {
                                        menuOpen = false
                                        onRelaunch()
                                    },
                                )
                            }
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "${camp.completedCount} / ${camp.totalSlots} ${if (isBn) "সম্পন্ন" else "completed"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${formatUsd(camp.rewardUsd, 3)}/task",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            MpMiniProgressBar(progress = camp.usedRatio)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${camp.availableSlots} ${if (isBn) "টি স্পট বাকি" else "spots left"}${if (camp.minSubmitMinutes > 0) " • ${camp.minSubmitMinutes}m wait" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (pendingCount > 0) {
                        if (isBn) "$pendingCount টি রিভিউ বাকি →" else "$pendingCount to review →"
                    } else {
                        if (isBn) "সাবমিশন দেখুন →" else "Submissions →"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (pendingCount > 0) RoseError else mpAccentText(dark),
                )
            }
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
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MarketplaceLogo(logoUrl = sub.campaignLogoUrl, contentDescription = sub.campaignName, size = 44.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(sub.campaignName.ifBlank { "Task" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${sub.workerName}${if (relTime.isNotBlank()) " • $relTime" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(shape = CircleShape, color = if (dark) MpDeepEmerald.copy(alpha = 0.36f) else MpMintPillBg) {
                    Text(
                        text = "${AppConstants.formatCoins(sub.estimatedLeaves(coinsPerUsd), coinsPerUsd)} (${AppConstants.formatUsdFromLeaves(sub.estimatedLeaves(coinsPerUsd), coinsPerUsd)})",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (dark) Color(0xFF86EFAC) else MpMintPillText,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (isBn) "জমা দেওয়া প্রুফ" else "Submitted Proof", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (dark) Color(0xFF23322D) else Color(0xFFF1F5F9),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (sub.proofText.isNotBlank()) {
                            Text(sub.proofText, style = MaterialTheme.typography.bodySmall)
                        }
                        if (sub.videoProofUrl.isNotBlank()) {
                            OutlinedButton(
                                onClick = { openExternalUrl(context, sub.videoProofUrl) },
                                shape = CircleShape,
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isBn) "ভিডিও প্রুফ খুলুন" else "Open Video Proof", style = MaterialTheme.typography.labelMedium)
                            }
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
                        Icon(Icons.Filled.Check, contentDescription = null, tint = mpAccentText(dark), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "অনুমোদন" else "Approve", fontWeight = FontWeight.Bold, color = mpAccentText(dark))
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
    recheckAlreadyUsed: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Boolean) -> Unit,
) {
    var selectedReason by remember { mutableStateOf(MARKETPLACE_REJECT_REASONS.first()) }
    var note by remember { mutableStateOf("") }
    var allowRecheck by remember { mutableStateOf(!recheckAlreadyUsed) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isBn) "প্রুফ বাতিল করুন" else "Reject Submission") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = if (isBn) "বাতিল করলে অর্থ ২৪ ঘন্টার জন্য Frozen থাকবে।"
                    else "Reward stays Frozen for 24h while worker can respond.",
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
                val noteValid = note.trim().length >= 10
                SoftTextField(
                    value = note,
                    onValueChange = { note = it.take(400) },
                    label = if (isBn) "বাতিলের বিস্তারিত কারণ (আবশ্যক, কমপক্ষে ১০ অক্ষর) *" else "Full rejection reason (required, min 10 chars) *",
                    placeholder = if (isBn) "কেন বাতিল করা হচ্ছে স্পষ্টভাবে লিখুন..." else "Explain clearly why the proof was rejected...",
                    singleLine = false,
                    testTag = "adv_reject_note_input",
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!noteValid) {
                    Text(
                        text = if (isBn) {
                            "সাবমিট করতে কমপক্ষে ১০ অক্ষরের পূর্ণ কারণ লিখুন (${note.trim().length}/১০)।"
                        } else {
                            "Please enter at least 10 characters explaining the reason (${note.trim().length}/10)."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = RoseError,
                    )
                }
                if (!recheckAlreadyUsed) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isBn) "ওয়ার্কারকে ১× রিচেক অনুমতি দেবেন?" else "Allow 1x Recheck by Worker?",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        androidx.compose.material3.Switch(
                            checked = allowRecheck,
                            onCheckedChange = { allowRecheck = it },
                            modifier = Modifier.testTag("adv_reject_allow_recheck_switch"),
                        )
                    }
                } else {
                    Text(
                        text = if (isBn) "ওয়ার্কার ইতিমধ্যে ১× রিচেক ব্যবহার করেছে; এবার বাতিল হলে সরাসরি অ্যাডমিন আপিল করতে পারবে।"
                        else "Worker already used 1x Recheck; rejecting now opens Admin Appeal.",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberCyan,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                enabled = note.trim().length >= 10,
                onClick = { onConfirm(selectedReason, note.trim(), !recheckAlreadyUsed && allowRecheck) },
                modifier = Modifier.testTag("adv_reject_confirm_btn"),
            ) { Text(if (isBn) "বাতিল নিশ্চিত" else "Reject") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (isBn) "ফিরে যান" else "Cancel") } },
    )
}

@Composable
private fun AdvertiserChargebackDialog(
    isBn: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isBn) "চার্জব্যাক রিকোয়েস্ট" else "Request Chargeback") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isBn) {
                        "অনুমোদনের ২৪ ঘন্টার মধ্যে এই রিকোয়েস্টটি অ্যাডমিনের কাছে পাঠানো হবে। কেন চার্জব্যাক চান স্পষ্টভাবে লিখুন।"
                    } else {
                        "Escalates this approved submission to Admin within 24 hours of approval. Clearly explain the issue."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SoftTextField(
                    value = reason,
                    onValueChange = { reason = it.take(500) },
                    label = if (isBn) "চার্জব্যাকের কারণ *" else "Chargeback Reason *",
                    placeholder = if (isBn) "যেমন: ভুয়া/ডুপ্লিকেট প্রুফ বা অসম্পূর্ণ কাজ..." else "e.g., Fake proof or undone task after approval...",
                    singleLine = false,
                    testTag = "adv_chargeback_reason_input",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                enabled = reason.trim().length >= 5,
                onClick = { onConfirm(reason.trim()) },
                modifier = Modifier.testTag("adv_chargeback_confirm_btn"),
            ) { Text(if (isBn) "রিকোয়েস্ট পাঠান" else "Submit Request") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isBn) "বাতিল" else "Cancel") }
        },
    )
}
