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
                            text = "+$leaves L",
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
                    MpSoftTagChip("${campaign.availableSlots}/${campaign.totalSlots} ${if (isBn) "বাকি" else "left"}", MpTealEmerald)
                    MpSoftTagChip("${campaign.maxPerUser}x/${if (isBn) "জন" else "user"}", CyberCyan)
                    if (campaign.minSubmitMinutes > 0) {
                        MpSoftTagChip(
                            if (isBn) "অপেক্ষা ${campaign.minSubmitMinutes} মি." else "Wait ${campaign.minSubmitMinutes}m",
                            AmberGold,
                        )
                    }
                    MpSoftTagChip("${if (isBn) "অ্যাপ্রুভাল" else "Approval"}: $approvalText", AmberGold)
                    MpSoftTagChip(campaign.proofType.replace("_", " "), CyberCyan)
                }
                MpMiniProgressBar(progress = campaign.usedRatio)
                Text(
                    text = if (isBn) {
                        "কমিশন ($commissionPercent%) বাদে পাবেন: +$leaves Leaves (${formatUsd(campaign.workerNetUsd, 3)})"
                    } else {
                        "Net payout after $commissionPercent% fee: +$leaves Leaves (${formatUsd(campaign.workerNetUsd, 3)})"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MpDeepEmerald,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = if (dark) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f) else Color.White,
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

        GlassCard(elevation = 2.dp) {
            Text(
                text = if (isBn) {
                    "• দেশ: ${campaign.displayCountries(true)}\n• ডিভাইস: ${campaign.displayDevices(true)}\n• প্রতি ইউজার সর্বোচ্চ: ${campaign.maxPerUser} বার (বাতিল চেষ্টাও গণনা হবে)\n${if (campaign.minSubmitMinutes > 0) "• সাবমিট অপেক্ষার সময়: শুরু করার পর ${campaign.minSubmitMinutes} মিনিট\n" else ""}• টাস্ক শুরু করলে স্লট লক হবে না; প্রুফ সাবমিট করলে স্লট সংরক্ষিত হবে।\n• একসাথে কেবল ১টি টাস্ক চালু রাখা যাবে।\n• ৪৮ ঘন্টার মধ্যে রিভিউ না হলে অটো অনুমোদিত হবে।\n• বাতিল হলে ২৪ ঘন্টার মধ্যে ${if (campaign.allowRecheck) "১× রিচেক বা " else ""}অ্যাডমিন আপিল করতে পারবেন।"
                } else {
                    "• Countries: ${campaign.displayCountries(false)}\n• Devices: ${campaign.displayDevices(false)}\n• Max per user: ${campaign.maxPerUser}x (rejected attempts also count)\n${if (campaign.minSubmitMinutes > 0) "• Min submit wait: ${campaign.minSubmitMinutes} minute(s) after Start\n" else ""}• Starting a task does NOT reserve a slot; slot is taken on submit.\n• Only 1 active started task allowed at a time.\n• Unreviewed proofs auto-approve after 48 hours.\n• On rejection, ${if (campaign.allowRecheck) "1x Recheck or " else ""}Admin Appeal is open for 24 hours."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
                        Text(if (isBn) "দেখুন" else "My Tasks", color = MpDeepEmerald, fontWeight = FontWeight.Bold)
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
                        isAlreadyStartedHere -> if (isBn) "আমার টাস্কে যান" else "Open in My Tasks"
                        else -> if (isBn) "টাস্ক শুরু করুন" else "Start Task"
                    },
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack, modifier = Modifier.height(48.dp)) {
                Text(if (isBn) "ফিরে যান" else "Back", color = MpDeepEmerald)
            }
            TextButton(onClick = onReport, modifier = Modifier.height(48.dp).testTag("mp_report_campaign_btn")) {
                Icon(Icons.Filled.Flag, contentDescription = null, tint = RoseError, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isBn) "রিপোর্ট" else "Report Task", color = RoseError)
            }
        }
    }
}

@Composable
internal fun WorkerSubmitProofView(
    submission: MarketplaceSubmission,
    imgbbConfigured: Boolean,
    isBn: Boolean,
    busy: Boolean,
    errorMsg: String?,
    onSubmit: (String, List<String>) -> Unit,
    onCancelTask: () -> Unit = {},
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var proofText by remember { mutableStateOf("") }
    var manualUrl by remember { mutableStateOf("") }
    val uploadedUrls = remember { mutableStateListOf<String>() }
    var uploading by remember { mutableStateOf(false) }
    var localErr by remember { mutableStateOf<String?>(null) }
    var nowTickMs by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(submission.id, submission.submitUnlockAtMs) {
        nowTickMs = System.currentTimeMillis()
        while (submission.submitUnlockAtMs > nowTickMs) {
            delay(1000L)
            nowTickMs = System.currentTimeMillis()
        }
    }
    val waitRemaining = submission.submitUnlockAtMs > nowTickMs
    val waitLabel = if (waitRemaining) formatCountdownMmSs(submission.submitUnlockAtMs, nowTickMs) else ""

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
        val campActive = submission.isCampaignActive
        val campStLabel = marketplaceStatusLabel(submission.campaignStatus, isBn)
        if (!campActive) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = RoseError.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, RoseError.copy(alpha = 0.45f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isBn) "টাস্ক স্ট্যাটাস: $campStLabel" else "Task Status: $campStLabel",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = RoseError,
                    )
                    Text(
                        text = if (isBn) {
                            "এই টাস্কটি বর্তমানে চালু নেই। প্রুফ জমা দেওয়া বন্ধ আছে — অনুগ্রহ করে টাস্কটি বাতিল করুন।"
                        } else {
                            "This task is no longer active. Submission is disabled — please cancel this task."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = RoseError,
                    )
                }
            }
        } else if (waitRemaining) {
            Surface(
                modifier = Modifier.fillMaxWidth().testTag("mp_submit_wait_timer_banner"),
                shape = RoundedCornerShape(18.dp),
                color = AmberGold.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.size(42.dp).clip(CircleShape).background(AmberGold.copy(alpha = 0.24f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = AmberGold)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(submission.campaignName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (isBn) {
                                "সাবমিট আনলক হতে বাকি: $waitLabel"
                            } else {
                                "Wait $waitLabel to submit proof"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = AmberGold,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = AmberGold.copy(alpha = 0.14f),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(AmberGold.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = AmberGold)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(submission.campaignName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (isBn) "বাকি সময়: ${formatRemainingMs(submission.reservedUntilMs, nowTickMs)}" else "Submit within ${formatRemainingMs(submission.reservedUntilMs, nowTickMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberGold,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        GlassCard(elevation = 4.dp) {
            SoftTextField(
                value = proofText,
                onValueChange = { proofText = it },
                label = if (isBn) "প্রুফ বিবরণ (ইউজারনেম/নোট)" else "Proof Details (username / note)",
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
                        text = if (isBn) "ImgBB আপলোড কী এখনো সার্ভারে সেট করা হয়নি। নিচে ইমেজ লিংক পেস্ট করতে পারেন।" else "ImgBB key is not set on Worker yet. Paste an image URL below or configure IMGBB_API_KEY.",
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
            onClick = { onSubmit(proofText.trim(), uploadedUrls.toList()) },
            enabled = campActive && !waitRemaining && !busy && !uploading && (if (needsImage) uploadedUrls.isNotEmpty() else proofText.trim().length >= 3),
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
                Text(if (isBn) "ফিরে যান" else "Back", color = MpDeepEmerald)
            }
            TextButton(
                onClick = onCancelTask,
                enabled = !busy,
                modifier = Modifier.height(48.dp).testTag("mp_submit_screen_cancel_task_btn"),
            ) {
                Text(if (isBn) "টাস্ক বাতিল করুন" else "Cancel Task", color = RoseError, fontWeight = FontWeight.Bold)
            }
        }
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
