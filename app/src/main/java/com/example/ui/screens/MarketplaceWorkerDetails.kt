package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayCircle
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.ui.components.GlassCard
import com.example.ui.components.SoftTextField
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.RoseError
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun WorkerCampaignDetailView(
    campaign: MarketplaceCampaign,
    coinsPerUsd: Long,
    commissionPercent: Int,
    isBn: Boolean,
    busy: Boolean,
    hasOtherActiveTask: Boolean = false,
    isAlreadyStartedHere: Boolean = false,
    errorMsg: String?,
    onStartTask: () -> Unit,
    onOpenMyTasks: () -> Unit = {},
    onReport: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val dark = isAppDarkTheme()
    val leaves = campaign.netLeaves(coinsPerUsd)
    val approvalText = campaign.approvalPercent?.let { "$it%" } ?: (if (isBn) "নতুন" else "New")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = if (dark) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f) else Color.White,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MarketplaceLogo(logoUrl = campaign.logoUrl, contentDescription = campaign.name, size = 56.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(campaign.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${campaign.displayDevices(isBn)} • ${campaign.displayCountries(isBn)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(shape = CircleShape, color = if (dark) MpDeepEmerald.copy(alpha = 0.35f) else MpMintPillBg) {
                        Text(
                            text = "+${AppConstants.formatCoins(leaves, coinsPerUsd)} (${AppConstants.formatUsdFromLeaves(leaves, coinsPerUsd)})",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (dark) Color(0xFF86EFAC) else MpMintPillText,
                        )
                    }
                }
                if (campaign.description.isNotBlank()) {
                    Text(campaign.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    campaign.tags.forEach { MpSoftTagChip(it, MpDeepEmerald) }
                    MpSoftTagChip("${campaign.availableSlots} ${if (isBn) "টি স্পট বাকি" else "spots left"}", MpTealEmerald)
                    if (campaign.minSubmitMinutes > 0) {
                        MpSoftTagChip(
                            if (isBn) "অপেক্ষা ${campaign.minSubmitMinutes} মি." else "Wait ${campaign.minSubmitMinutes}m",
                            AmberGold,
                        )
                    }
                    MpSoftTagChip("${if (isBn) "অ্যাপ্রুভাল" else "Approval"}: $approvalText", AmberGold)
                    MpSoftTagChip(campaign.displayProofTypes(isBn), CyberCyan)
                }
                MpMiniProgressBar(progress = campaign.usedRatio)
                Text(
                    text = if (isBn) {
                        "আপনি পুরো রিওয়ার্ড পাবেন: +${AppConstants.formatCoins(leaves, coinsPerUsd)} (${AppConstants.formatUsdFromLeaves(leaves, coinsPerUsd)})"
                    } else {
                        "Full reward you earn: +${AppConstants.formatCoins(leaves, coinsPerUsd)} (${AppConstants.formatUsdFromLeaves(leaves, coinsPerUsd)})"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (campaign.taskUrl.isNotBlank()) {
            if (isAlreadyStartedHere) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MpDeepEmerald.copy(alpha = if (dark) 0.25f else 0.10f),
                    border = BorderStroke(1.dp, MpDeepEmerald.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Filled.OpenInBrowser, contentDescription = null, tint = if (dark) Color(0xFF86EFAC) else MpDeepEmerald)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isBn) "টাস্ক / রেফারেল লিংক" else "Task / Referral Link",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald,
                                )
                                Text(
                                    text = campaign.taskUrl,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Button(
                            onClick = { openExternalUrl(context, campaign.taskUrl) },
                            colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald),
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mp_detail_task_link_btn"),
                        ) {
                            Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBn) "টাস্ক লিংক খুলুন" else "Open Task Link", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AmberGold.copy(alpha = if (dark) 0.16f else 0.10f),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.40f)),
                    modifier = Modifier.fillMaxWidth().testTag("mp_detail_link_locked_notice"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Filled.Link, contentDescription = null, tint = AmberGold)
                        Text(
                            text = if (isBn) "টাস্ক শুরু করার পর লিংকটি দেখা যাবে।" else "Start the task to unlock the task link.",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = if (dark) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f) else Color.White,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (isBn) "কাজের নির্দেশনা" else "Task Instructions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(campaign.instructions, style = MaterialTheme.typography.bodyMedium)
                if (campaign.videoUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = { openExternalUrl(context, campaign.videoUrl) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBn) "ভিডিও নির্দেশনা দেখুন" else "Watch Video Guide")
                    }
                }
                campaign.mediaUrls.forEachIndexed { idx, mUrl ->
                    OutlinedButton(
                        onClick = { openExternalUrl(context, mUrl) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBn) "রেফারেন্স ছবি #${idx + 1}" else "Reference Image #${idx + 1}")
                    }
                }
            }
        }

        if (hasOtherActiveTask) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = AmberGold.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (isBn) {
                            "আপনার আরেকটি টাস্ক চালু আছে। নতুন টাস্ক নিতে আগে সেটি সাবমিট বা বাতিল করুন।"
                        } else {
                            "You already have an active started task. Submit or cancel it first."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (dark) Color(0xFFFDE68A) else Color(0xFF92400E),
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onOpenMyTasks, modifier = Modifier.height(48.dp)) {
                        Text(if (isBn) "দেখুন" else "Open", color = mpAccentText(dark), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        errorMsg?.let { Text(it, color = RoseError, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold) }

        Button(
            onClick = onStartTask,
            enabled = !busy && (isAlreadyStartedHere || (!hasOtherActiveTask && campaign.availableSlots > 0)),
            colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald),
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("mp_start_task_btn"),
        ) {
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    when {
                        isAlreadyStartedHere -> if (isBn) "চালু টাস্ক খুলুন" else "Open Started Task"
                        else -> if (isBn) "টাস্ক শুরু করুন" else "Start Task"
                    },
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack, modifier = Modifier.height(48.dp)) {
                Text(if (isBn) "ফিরে যান" else "Back", color = mpAccentText(dark))
            }
            TextButton(onClick = onReport, modifier = Modifier.height(48.dp).testTag("mp_report_campaign_btn")) {
                Icon(Icons.Filled.Flag, contentDescription = null, tint = RoseError, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isBn) "রিপোর্ট" else "Report Task", color = RoseError)
            }
        }

        MpWorkerPolicyCard(isBn = isBn, commissionPercent = commissionPercent)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
internal fun WorkerTaskPage(
    submission: MarketplaceSubmission,
    coinsPerUsd: Long,
    commissionPercent: Int,
    imgbbConfigured: Boolean,
    isBn: Boolean,
    busy: Boolean,
    bannerMsg: String?,
    errorMsg: String?,
    onSubmit: (proofText: String, imageUrls: List<String>, videoProofUrl: String) -> Unit,
    onCancelTask: () -> Unit,
    onRecheck: () -> Unit,
    onAppeal: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val dark = isAppDarkTheme()
    val scope = rememberCoroutineScope()

    var proofText by remember(submission.id) { mutableStateOf(submission.proofText) }
    var videoProofUrl by remember(submission.id) { mutableStateOf(submission.videoProofUrl) }
    var manualUrl by remember { mutableStateOf("") }
    val uploadedUrls = remember(submission.id) { mutableStateListOf<String>() }
    var uploading by remember { mutableStateOf(false) }
    var localErr by remember { mutableStateOf<String?>(null) }
    var nowTickMs by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(submission.id, submission.status, submission.submitUnlockAtMs, submission.reviewDeadlineMs, submission.disputeDeadlineMs) {
        nowTickMs = System.currentTimeMillis()
        while (
            (submission.status == "RESERVED" && submission.submitUnlockAtMs > nowTickMs) ||
            ((submission.status == "PENDING" || submission.status == "RECHECK_PENDING") && submission.reviewDeadlineMs > nowTickMs)
        ) {
            delay(1000L)
            nowTickMs = System.currentTimeMillis()
        }
    }

    val isReserved = submission.status == "RESERVED"
    val waitRemaining = isReserved && submission.submitUnlockAtMs > nowTickMs
    val waitLabel = if (waitRemaining) formatCountdownMmSs(submission.submitUnlockAtMs, nowTickMs) else ""

    val reqTypes = submission.effectiveProofTypes()
    val needsText = reqTypes.contains("TEXT")
    val needsMultiImage = reqTypes.contains("MULTI_IMAGE")
    val needsSingleImage = reqTypes.contains("SINGLE_IMAGE")
    val needsImage = needsSingleImage || needsMultiImage
    val needsVideo = reqTypes.contains("VIDEO_LINK")
    val maxImages = if (needsMultiImage) 5 else 1

    val displayStatus = if (submission.status == "CHARGEBACK_APPROVED") {
        "CHARGEBACK_APPROVED"
    } else {
        submission.status
    }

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

    val canSubmitProof = submission.isCampaignActive &&
        !waitRemaining &&
        !busy &&
        !uploading &&
        (!needsText || proofText.trim().length >= 3) &&
        (!needsImage || uploadedUrls.isNotEmpty()) &&
        (!needsVideo || videoProofUrl.trim().let { it.startsWith("https://") || it.startsWith("http://") })

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        bannerMsg?.let { msg ->
            Surface(shape = RoundedCornerShape(14.dp), color = MpDeepEmerald.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                Text(msg, modifier = Modifier.padding(12.dp), color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            }
        }

        // Status Header Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = if (dark) Color(0xFF1D2824) else Color.White,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, marketplaceStatusColor(displayStatus).copy(alpha = 0.4f)),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    MarketplaceLogo(logoUrl = submission.campaignLogoUrl, contentDescription = submission.campaignName, size = 50.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(submission.campaignName.ifBlank { "Task" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(2.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            MpSoftTagChip(marketplaceStatusLabel(displayStatus, isBn), marketplaceStatusColor(displayStatus))
                            Text(
                                text = "+${AppConstants.formatCoins(submission.estimatedLeaves(coinsPerUsd), coinsPerUsd)} (${AppConstants.formatUsdFromLeaves(submission.estimatedLeaves(coinsPerUsd), coinsPerUsd)})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald,
                            )
                        }
                    }
                }
                if (submission.description.isNotBlank()) {
                    Text(submission.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                // Contextual Status Banners
                when {
                    isReserved && !submission.isCampaignActive -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = RoseError.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (isBn) {
                                    "টাস্ক স্ট্যাটাস: ${marketplaceStatusLabel(submission.campaignStatus, true)} — এখন প্রুফ জমা বন্ধ আছে। অনুগ্রহ করে টাস্কটি বাতিল করুন।"
                                } else {
                                    "Task is ${marketplaceStatusLabel(submission.campaignStatus, false)} — submission is disabled. Please cancel this task."
                                },
                                modifier = Modifier.padding(10.dp),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = RoseError,
                            )
                        }
                    }
                    isReserved && waitRemaining -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AmberGold.copy(alpha = 0.16f),
                            modifier = Modifier.fillMaxWidth().testTag("mp_submit_wait_timer_banner"),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Filled.Schedule, contentDescription = null, tint = AmberGold)
                                Text(
                                    text = if (isBn) "সাবমিট আনলক হতে বাকি: $waitLabel" else "Wait $waitLabel before submitting proof",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (dark) Color(0xFFFDE68A) else Color(0xFF92400E),
                                )
                            }
                        }
                    }
                    isReserved -> {
                        Text(
                            text = if (isBn) {
                                "বাকি সময়: ${formatRemainingMs(submission.reservedUntilMs, nowTickMs)} • সাবমিট করলে স্লট সংরক্ষিত হবে"
                            } else {
                                "Submit within ${formatRemainingMs(submission.reservedUntilMs, nowTickMs)} • Slot is reserved on submit"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = AmberGold,
                        )
                    }
                    (submission.status == "PENDING" || submission.status == "RECHECK_PENDING") && submission.reviewDeadlineMs > nowTickMs -> {
                        Text(
                            text = if (isBn) {
                                "রিভিউয়ের অপেক্ষায় • অটো অ্যাপ্রুভাল বাকি: ${formatRemainingMs(submission.reviewDeadlineMs, nowTickMs)}"
                            } else {
                                "Awaiting review • Auto-approves in ${formatRemainingMs(submission.reviewDeadlineMs, nowTickMs)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberGold,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    submission.status == "APPEALED" -> {
                        Text(
                            text = if (isBn) "অ্যাডমিন রিভিউতে আছে। অ্যাডমিনের সিদ্ধান্ত চূড়ান্ত।" else "Under Admin appeal review. Admin decision is final.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CyberCyan,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    submission.finalizedByAdmin && (submission.status == "APPROVED" || submission.status == "AUTO_APPROVED") -> {
                        Text(
                            text = if (isBn) "অ্যাডমিন আপিলে অনুমোদিত — এটি চূড়ান্ত সিদ্ধান্ত।" else "Approved by Admin appeal — final decision.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    submission.status == "CHARGEBACK_APPROVED" -> {
                        Text(
                            text = if (isBn) "চার্জব্যাক অনুমোদিত হওয়ায় ব্যালেন্স সমন্বয় করা হয়েছে।" else "Chargeback was approved by Admin and balance was adjusted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = RoseError,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        // Clickable Task / Referral Link
        if (submission.taskUrl.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MpDeepEmerald.copy(alpha = if (dark) 0.25f else 0.10f),
                border = BorderStroke(1.dp, MpDeepEmerald.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Filled.OpenInBrowser, contentDescription = null, tint = if (dark) Color(0xFF86EFAC) else MpDeepEmerald)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "টাস্ক / রেফারেল লিংক" else "Task / Referral Link",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (dark) Color(0xFF86EFAC) else MpDeepEmerald,
                            )
                            Text(
                                text = submission.taskUrl,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Button(
                        onClick = { openExternalUrl(context, submission.taskUrl) },
                        colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald),
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mp_task_page_link_btn"),
                    ) {
                        Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBn) "টাস্ক লিংক খুলুন" else "Open Task Link", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Instructions & Media
        if (submission.instructions.isNotBlank() || submission.videoUrl.isNotBlank() || submission.mediaUrls.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = if (dark) Color(0xFF1D2824) else Color.White,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isBn) "কাজের নির্দেশনা" else "Instructions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (submission.instructions.isNotBlank()) {
                        Text(submission.instructions, style = MaterialTheme.typography.bodySmall)
                    }
                    if (submission.videoUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = { openExternalUrl(context, submission.videoUrl) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBn) "ভিডিও নির্দেশনা দেখুন" else "Watch Video Guide")
                        }
                    }
                    submission.mediaUrls.forEachIndexed { idx, mUrl ->
                        OutlinedButton(
                            onClick = { openExternalUrl(context, mUrl) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBn) "রেফারেন্স ছবি #${idx + 1}" else "Reference Image #${idx + 1}")
                        }
                    }
                }
            }
        }

        // Proof Submission Form (RESERVED) OR Submitted Proof Status View
        if (isReserved) {
            GlassCard(elevation = 4.dp) {
                Text(
                    text = if (isBn) "প্রুফ জমা দিন" else "Submit Your Proof",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(8.dp))
                if (needsText) {
                    val customLabel = submission.textProofLabel.trim()
                    SoftTextField(
                        value = proofText,
                        onValueChange = { proofText = it },
                        label = if (customLabel.isNotBlank()) "$customLabel *" else if (isBn) "প্রয়োজনীয় টেক্সট প্রুফ *" else "Required Text Proof *",
                        placeholder = if (customLabel.isNotBlank()) customLabel else if (isBn) "প্রয়োজনীয় তথ্য লিখুন..." else "Enter required text...",
                        singleLine = false,
                        testTag = "mp_proof_text_input",
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    SoftTextField(
                        value = proofText,
                        onValueChange = { proofText = it },
                        label = if (isBn) "নোট (ঐচ্ছিক)" else "Note (optional)",
                        placeholder = "note",
                        singleLine = false,
                        testTag = "mp_proof_text_input",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (needsVideo) {
                    Spacer(Modifier.height(10.dp))
                    SoftTextField(
                        value = videoProofUrl,
                        onValueChange = { videoProofUrl = it.trim().take(500) },
                        label = if (isBn) "ভিডিও প্রুফ URL (আবশ্যক) *" else "Video Proof URL (required) *",
                        placeholder = "https://youtube.com/... or https://drive.google.com/...",
                        singleLine = true,
                        testTag = "mp_proof_video_url_input",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (needsImage) {
                    Spacer(Modifier.height(12.dp))
                    val customImgLabel = submission.imageProofLabel.trim()
                    Text(
                        text = if (customImgLabel.isNotBlank()) {
                            "$customImgLabel (${uploadedUrls.size}/$maxImages) *"
                        } else if (isBn) {
                            "স্ক্রিনশট প্রুফ (${uploadedUrls.size}/$maxImages) *"
                        } else {
                            "Screenshot Proof (${uploadedUrls.size}/$maxImages) *"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = mpAccentText(dark),
                    )
                    Spacer(Modifier.height(6.dp))
                    if (!imgbbConfigured) {
                        Text(
                            text = if (isBn) {
                                "সরাসরি আপলোড সাময়িকভাবে বন্ধ আছে। নিচে ইমেজ লিংক পেস্ট করুন।"
                            } else {
                                "Direct upload is currently unavailable. You can paste an image link below."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberGold,
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    OutlinedButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !uploading && uploadedUrls.size < maxImages,
                        shape = RoundedCornerShape(14.dp),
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
                            colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald),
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
                onClick = { onSubmit(proofText.trim(), uploadedUrls.toList(), videoProofUrl.trim()) },
                enabled = canSubmitProof,
                colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("mp_submit_proof_btn"),
            ) {
                if (busy) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                else Text(
                    text = when {
                        waitRemaining -> if (isBn) "অপেক্ষা করুন ($waitLabel)" else "Wait $waitLabel to Submit"
                        else -> if (isBn) "প্রুফ জমা দিন" else "Submit Proof"
                    },
                    fontWeight = FontWeight.Bold,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onBack, modifier = Modifier.height(48.dp)) {
                    Text(if (isBn) "ফিরে যান" else "Back", color = mpAccentText(dark))
                }
                TextButton(
                    onClick = onCancelTask,
                    enabled = !busy,
                    modifier = Modifier.height(48.dp).testTag("mp_submit_screen_cancel_task_btn"),
                ) {
                    Text(if (isBn) "টাস্ক বাতিল করুন" else "Cancel Task", color = RoseError, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            // Submitted Proof Summary Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = if (dark) Color(0xFF1D2824) else Color.White,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isBn) "আপনার জমা দেওয়া প্রুফ" else "Submitted Proof", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (submission.proofText.isNotBlank()) {
                        Text(submission.proofText, style = MaterialTheme.typography.bodySmall)
                    }
                    if (submission.videoProofUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = { openExternalUrl(context, submission.videoProofUrl) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBn) "ভিডিও প্রুফ খুলুন" else "Open Video Proof")
                        }
                    }
                    if (submission.proofImageUrls.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            submission.proofImageUrls.forEachIndexed { idx, imgUrl ->
                                AsyncImage(
                                    model = imgUrl,
                                    contentDescription = "Proof #${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(80.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { openExternalUrl(context, imgUrl) },
                                )
                            }
                        }
                    }
                    if (submission.proofText.isBlank() && submission.videoProofUrl.isBlank() && submission.proofImageUrls.isEmpty()) {
                        Text(if (isBn) "কোনো প্রুফ পাওয়া যায়নি।" else "No proof details stored.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (submission.status == "REJECTED_OPEN") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = RoseError.copy(alpha = 0.11f),
                    border = BorderStroke(1.dp, RoseError.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${if (isBn) "বাতিলের কারণ" else "Reject Reason"}: ${submission.rejectReason.ifBlank { "Invalid" }}${if (submission.rejectNote.isNotBlank()) " — ${submission.rejectNote}" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = RoseError,
                        )
                        Text(
                            text = if (isBn) "ডিসপিউট সময় বাকি: ${formatRemainingMs(submission.disputeDeadlineMs, nowTickMs)}" else "Dispute window: ${formatRemainingMs(submission.disputeDeadlineMs, nowTickMs)} left",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberCyan,
                        )
                        if (submission.canRequestRecheck) {
                            Button(
                                onClick = onRecheck,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mp_task_page_recheck_btn"),
                            ) {
                                Text(if (isBn) "রিচেক অনুরোধ পাঠান (১×)" else "Request Recheck (1x)", fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = if (isBn) "প্রথমে ১× রিচেক ব্যবহার করুন; আবার বাতিল হলে অ্যাডমিন আপিল খুলবে।" else "Use your 1x Recheck first; Admin Appeal unlocks if rejected again.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Button(
                                onClick = onAppeal,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mp_task_page_appeal_btn"),
                            ) {
                                Text(if (isBn) "অ্যাডমিন আপিল করুন" else "Appeal to Admin", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }

            errorMsg?.let { Text(it, color = RoseError, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold) }

            TextButton(onClick = onBack, modifier = Modifier.height(48.dp)) {
                Text(if (isBn) "ফিরে যান" else "Back", color = mpAccentText(dark))
            }
        }

        MpWorkerPolicyCard(isBn = isBn, commissionPercent = commissionPercent)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
internal fun WorkerDisputeDialog(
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
                colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald),
                onClick = {
                    val out = newUrls.toMutableList()
                    val clean = urlInput.trim()
                    if (clean.startsWith("https://") || clean.startsWith("http://")) out.add(clean)
                    onSubmit(note.trim(), out)
                },
                enabled = !uploading && note.trim().length >= 3,
            ) { Text(if (isBn) "পাঠান" else "Submit") }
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
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                onClick = { onSubmit(reason.trim()) },
                enabled = reason.trim().length >= 3,
            ) { Text(if (isBn) "পাঠান" else "Submit") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isBn) "বাতিল" else "Cancel") }
        },
    )
}
