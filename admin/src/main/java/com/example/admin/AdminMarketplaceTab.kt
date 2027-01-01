package com.example.admin

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusChip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import java.util.Locale

private val AdminViolet = Color(0xFF8B5CF6)

@Composable
fun AdminMarketplaceTab(
    mp: AdminMarketplaceState,
    onRefresh: () -> Unit,
    onResolveDispute: (disputeId: String, action: String, note: String) -> Unit,
    onCampaignAction: (campaignId: String, action: String, reason: String) -> Unit,
    onResolveReport: (reportId: String, status: String, note: String) -> Unit,
    onReviewSubmission: (submissionId: String, decision: String, rejectReason: String, rejectNote: String, allowRecheckOnReject: Boolean) -> Unit,
    onOpenCampaignSubmissions: (campaignId: String) -> Unit = {},
    onCloseCampaignSubmissions: () -> Unit = {},
) {
    val context = LocalContext.current
    var section by remember { mutableIntStateOf(0) } // 0=Review, 1=Disputes, 2=Tasks, 3=Deposits, 4=Reports
    var pendingAction by remember { mutableStateOf<AdminModalAction?>(null) }
    var rejectSubTarget by remember { mutableStateOf<AdminPendingSubmission?>(null) }

    fun openUrl(url: String) {
        runCatching {
            val clean = url.trim()
            if (clean.startsWith("http://") || clean.startsWith("https://")) {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(clean)))
            }
        }
    }

    val activeCampaign = mp.activeCampaignDetailId?.let { cid -> mp.campaigns.firstOrNull { it.id == cid } }
    if (activeCampaign != null) {
        AdminCampaignDetailScreen(
            campaign = activeCampaign,
            submissions = mp.campaignSubmissions,
            isLoading = mp.campaignSubmissionsLoading,
            errorMsg = mp.campaignSubmissionsError,
            isBusy = mp.isActionBusy,
            onBack = onCloseCampaignSubmissions,
            onRefresh = { onOpenCampaignSubmissions(activeCampaign.id) },
            onOpenUrl = ::openUrl,
            onToggleCampaign = { camp ->
                val next = if (camp.status == "ACTIVE") "PAUSE" else "RESUME"
                onCampaignAction(camp.id, next, "Admin quick toggle")
            },
            onCancelCampaign = { camp ->
                pendingAction = AdminModalAction.CancelCampaign(camp)
            },
            onApproveSubmission = { sub ->
                onReviewSubmission(sub.id, "APPROVE", "", "", false)
            },
            onRequestRejectSubmission = { sub ->
                rejectSubTarget = AdminPendingSubmission(
                    id = sub.id,
                    campaignId = sub.campaignId,
                    campaignName = sub.campaignName,
                    workerId = sub.workerId,
                    workerName = sub.workerName,
                    advertiserId = activeCampaign.advertiserId,
                    advertiserName = activeCampaign.advertiserName,
                    status = sub.status,
                    proofText = sub.proofText,
                    proofImageUrls = sub.proofImageUrls,
                    videoProofUrl = sub.videoProofUrl,
                    textProofLabel = sub.textProofLabel,
                    imageProofLabel = sub.imageProofLabel,
                    recheckUsed = sub.recheckUsed,
                    reviewDeadlineMs = sub.reviewDeadlineMs,
                    rewardUsd = sub.rewardUsd,
                    workerLeaves = sub.workerLeaves,
                    submittedAt = sub.submittedAt,
                )
            },
            onResolveDisputeAction = { disputeId, action, title, confirmLabel, isDestructive, campName ->
                pendingAction = AdminModalAction.ResolveDisputeById(
                    disputeId = disputeId,
                    campaignName = campName,
                    resolutionAction = action,
                    title = title,
                    confirmLabel = confirmLabel,
                    isDestructive = isDestructive,
                )
            },
        )
    } else {
    Column(modifier = Modifier.fillMaxSize()) {
        // Header + Sub-tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Marketplace Controls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "${mp.pendingSubmissions.size} pending reviews • ${mp.disputeCounts.totalOpen} open disputes • ${mp.campaignCounts.active} active",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("admin_mp_refresh_btn"),
            ) {
                if (mp.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh marketplace")
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val items = listOf(
                Triple(0, "Review", mp.pendingSubmissions.size),
                Triple(1, "Disputes", mp.disputeCounts.totalOpen),
                Triple(2, "Tasks", mp.campaignCounts.active),
                Triple(3, "Deposits", 0),
                Triple(4, "Reports", mp.reportCounts.open),
            )
            items.forEach { (idx, label, count) ->
                val active = section == idx
                Surface(
                    onClick = { section = idx },
                    shape = CircleShape,
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.testTag("admin_mp_subtab_$idx"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                        )
                        if (count > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (idx == 0 || idx == 1 || idx == 4) RoseError else (if (active) Color.White.copy(alpha = 0.25f) else AmberGold))
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    text = "$count",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        when (section) {
            0 -> PendingReviewsSection(
                submissions = mp.pendingSubmissions,
                isBusy = mp.isActionBusy,
                onOpenUrl = ::openUrl,
                onApprove = { sub ->
                    onReviewSubmission(sub.id, "APPROVE", "", "", false)
                },
                onRequestReject = { sub ->
                    rejectSubTarget = sub
                },
            )
            1 -> DisputesSection(
                disputes = mp.disputes,
                isBusy = mp.isActionBusy,
                onOpenUrl = ::openUrl,
                onTriggerAction = { pendingAction = it },
            )
            2 -> CampaignsSection(
                campaigns = mp.campaigns,
                isBusy = mp.isActionBusy,
                onOpenCampaign = { camp -> onOpenCampaignSubmissions(camp.id) },
                onQuickToggle = { camp ->
                    val next = if (camp.status == "ACTIVE") "PAUSE" else "RESUME"
                    onCampaignAction(camp.id, next, "Admin quick toggle")
                },
                onTriggerCancel = { camp ->
                    pendingAction = AdminModalAction.CancelCampaign(camp)
                },
            )
            3 -> DepositsSection(deposits = mp.deposits)
            else -> ReportsSection(
                reports = mp.reports,
                isBusy = mp.isActionBusy,
                onTriggerResolve = { rep, status ->
                    pendingAction = AdminModalAction.ResolveReport(rep, status)
                },
            )
        }
    }
    }

    rejectSubTarget?.let { sub ->
        AdminRejectSubmissionDialog(
            submission = sub,
            isBusy = mp.isActionBusy,
            onDismiss = { rejectSubTarget = null },
            onConfirm = { reason, note, allowRecheck ->
                onReviewSubmission(sub.id, "REJECT", reason, note, allowRecheck)
                rejectSubTarget = null
            },
        )
    }

    pendingAction?.let { act ->
        AdminActionNoteDialog(
            action = act,
            isBusy = mp.isActionBusy,
            onDismiss = { pendingAction = null },
            onConfirm = { note ->
                when (act) {
                    is AdminModalAction.ResolveDispute -> onResolveDispute(act.dispute.id, act.resolutionAction, note)
                    is AdminModalAction.ResolveDisputeById -> onResolveDispute(act.disputeId, act.resolutionAction, note)
                    is AdminModalAction.CancelCampaign -> onCampaignAction(act.campaign.id, "CANCEL", note)
                    is AdminModalAction.ResolveReport -> onResolveReport(act.report.id, act.targetStatus, note)
                }
                pendingAction = null
            },
        )
    }
}

private sealed class AdminModalAction {
    data class ResolveDispute(val dispute: AdminDisputeItem, val resolutionAction: String, val title: String, val confirmLabel: String, val isDestructive: Boolean) : AdminModalAction()
    data class ResolveDisputeById(val disputeId: String, val campaignName: String, val resolutionAction: String, val title: String, val confirmLabel: String, val isDestructive: Boolean) : AdminModalAction()
    data class CancelCampaign(val campaign: AdminCampaignItem) : AdminModalAction()
    data class ResolveReport(val report: AdminReportItem, val targetStatus: String) : AdminModalAction()
}

@Composable
private fun PendingReviewsSection(
    submissions: List<AdminPendingSubmission>,
    isBusy: Boolean,
    onOpenUrl: (String) -> Unit,
    onApprove: (AdminPendingSubmission) -> Unit,
    onRequestReject: (AdminPendingSubmission) -> Unit,
) {
    var filter by remember { mutableStateOf("ALL") }
    val filtered = remember(submissions, filter) {
        when (filter) {
            "PENDING" -> submissions.filter { it.status == "PENDING" }
            "RECHECK_PENDING" -> submissions.filter { it.status == "RECHECK_PENDING" }
            else -> submissions
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("ALL" to "All (${submissions.size})", "PENDING" to "New", "RECHECK_PENDING" to "Recheck")
                    .forEach { (key, label) ->
                        FilterChip(
                            selected = filter == key,
                            onClick = { filter = key },
                            label = { Text(label) },
                        )
                    }
            }
        }
        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.FactCheck,
                    message = "No pending task submissions awaiting review.",
                )
            }
        } else {
            items(filtered, key = { it.id }) { sub ->
                val isRecheck = sub.status == "RECHECK_PENDING"
                val accent = if (isRecheck) AmberGold else CyberCyan
                GlassCard(accentBorder = accent.copy(alpha = 0.65f), elevation = 5.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusChip(text = if (isRecheck) "RECHECK" else "PENDING", color = accent)
                            if (sub.recheckUsed) {
                                StatusChip(text = "RECHECK USED", color = AdminViolet)
                            }
                        }
                        Text(
                            text = "$${String.format(Locale.US, "%.2f", sub.rewardUsd)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ElectricEmerald,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(sub.campaignName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Worker: ${sub.workerName} (${AppConstants.formatCoins(sub.workerLeaves)} • ${AppConstants.formatUsdFromLeaves(sub.workerLeaves)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (sub.advertiserName.isNotBlank()) {
                        Text(
                            text = "Advertiser: ${sub.advertiserName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (sub.proofText.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        if (sub.textProofLabel.isNotBlank()) {
                            Text(
                                text = sub.textProofLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = CyberCyan,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = sub.proofText,
                                modifier = Modifier.padding(10.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    if (sub.videoProofUrl.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { onOpenUrl(sub.videoProofUrl) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Open Video Proof", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (sub.proofImageUrls.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        if (sub.imageProofLabel.isNotBlank()) {
                            Text(
                                text = sub.imageProofLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = CyberCyan,
                            )
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            sub.proofImageUrls.forEachIndexed { idx, url ->
                                OutlinedButton(
                                    onClick = { onOpenUrl(url) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Proof ${idx + 1}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onApprove(sub) },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_sub_approve_${sub.id}"),
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Approve", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onRequestReject(sub) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_sub_reject_${sub.id}"),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = null, tint = RoseError, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reject", color = RoseError, maxLines = 1)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun AdminRejectSubmissionDialog(
    submission: AdminPendingSubmission,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (reason: String, note: String, allowRecheck: Boolean) -> Unit,
) {
    var reason by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var allowRecheck by remember { mutableStateOf(!submission.recheckUsed) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reject Submission", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Rejecting ${submission.workerName}'s proof for \"${submission.campaignName}\" will move funds from Reserved to Frozen while dispute window is open.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(180) },
                    label = { Text("Reject reason *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_sub_reject_reason_input"),
                )
                val noteValid = note.trim().length >= 10
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(300) },
                    label = { Text("Full rejection reason (min 10 chars) *") },
                    isError = note.isNotEmpty() && !noteValid,
                    supportingText = {
                        Text(
                            if (noteValid) "Ready (${note.trim().length} chars)"
                            else "Required: minimum 10 characters (${note.trim().length}/10)"
                        )
                    },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("admin_sub_reject_note_input"),
                )
                if (!submission.recheckUsed) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Allow 1x Recheck by Worker?", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("Worker can fix proof once before appeal.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = allowRecheck,
                            onCheckedChange = { allowRecheck = it },
                            modifier = Modifier.testTag("admin_sub_reject_recheck_switch"),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason.trim().ifBlank { "Rejected by Admin" }, note.trim(), allowRecheck && !submission.recheckUsed) },
                enabled = !isBusy && note.trim().length >= 10,
                colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                modifier = Modifier.testTag("admin_sub_reject_confirm_btn"),
            ) {
                Text("Confirm Reject")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun DisputesSection(
    disputes: List<AdminDisputeItem>,
    isBusy: Boolean,
    onOpenUrl: (String) -> Unit,
    onTriggerAction: (AdminModalAction) -> Unit,
) {
    var filter by remember { mutableStateOf("OPEN") }
    val filtered = remember(disputes, filter) {
        when (filter) {
            "OPEN" -> disputes.filter { it.status == "OPEN" && (it.type == "APPEAL" || it.type == "CHARGEBACK") }
            "APPEAL" -> disputes.filter { it.type == "APPEAL" }
            "CHARGEBACK" -> disputes.filter { it.type == "CHARGEBACK" }
            "RESOLVED" -> disputes.filter { it.status != "OPEN" }
            else -> disputes
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("OPEN" to "Open", "APPEAL" to "Appeals", "CHARGEBACK" to "Chargebacks", "RESOLVED" to "Resolved", "ALL" to "All")
                    .forEach { (key, label) ->
                        FilterChip(
                            selected = filter == key,
                            onClick = { filter = key },
                            label = { Text(label) },
                        )
                    }
            }
        }
        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Gavel,
                    message = "No disputes here. Appeals and 24h chargeback requests appear here for Admin review.",
                )
            }
        } else {
            items(filtered, key = { it.id }) { dsp ->
                val accent = when {
                    dsp.status != "OPEN" -> ElectricEmerald
                    dsp.type == "CHARGEBACK" -> RoseError
                    dsp.type == "APPEAL" -> AdminViolet
                    else -> AmberGold
                }
                GlassCard(accentBorder = accent.copy(alpha = 0.65f), elevation = 5.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusChip(text = dsp.type, color = accent)
                            StatusChip(
                                text = if (dsp.status == "OPEN") "OPEN" else dsp.resolution.ifBlank { dsp.status },
                                color = if (dsp.status == "OPEN") AmberGold else ElectricEmerald,
                            )
                        }
                        Text(
                            text = "$${String.format(Locale.US, "%.2f", dsp.rewardUsd)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(dsp.campaignName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Worker: ${dsp.workerName} • ${AppConstants.formatCoins(dsp.workerLeaves)} (${AppConstants.formatUsdFromLeaves(dsp.workerLeaves)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (dsp.reason.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = dsp.reason,
                                modifier = Modifier.padding(10.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    if (dsp.proofText.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Proof: ${dsp.proofText}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (dsp.videoProofUrl.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { onOpenUrl(dsp.videoProofUrl) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Open Video Proof", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (dsp.proofImageUrls.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            dsp.proofImageUrls.forEachIndexed { idx, url ->
                                OutlinedButton(
                                    onClick = { onOpenUrl(url) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Proof ${idx + 1}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    if (dsp.adminNote.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Admin Note: ${dsp.adminNote}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricEmerald,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (dsp.status == "OPEN" && (dsp.type == "APPEAL" || dsp.type == "CHARGEBACK")) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (dsp.type == "APPEAL") {
                                Button(
                                    onClick = {
                                        onTriggerAction(
                                            AdminModalAction.ResolveDispute(
                                                dispute = dsp,
                                                resolutionAction = "APPROVE_WORKER",
                                                title = "Approve Appeal (Final)",
                                                confirmLabel = "Approve Final",
                                                isDestructive = false,
                                            )
                                        )
                                    },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("admin_disp_approve_${dsp.id}"),
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pay Worker", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        onTriggerAction(
                                            AdminModalAction.ResolveDispute(
                                                dispute = dsp,
                                                resolutionAction = "UPHOLD_REJECT",
                                                title = "Uphold Rejection",
                                                confirmLabel = "Final Reject",
                                                isDestructive = true,
                                            )
                                        )
                                    },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("admin_disp_reject_${dsp.id}"),
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = null, tint = RoseError, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reject", color = RoseError, maxLines = 1)
                                }
                            } else {
                                Button(
                                    onClick = {
                                        onTriggerAction(
                                            AdminModalAction.ResolveDispute(
                                                dispute = dsp,
                                                resolutionAction = "APPROVE_CHARGEBACK",
                                                title = "Approve Chargeback (Final • Frees 1 Slot)",
                                                confirmLabel = "Approve & Free Slot",
                                                isDestructive = true,
                                            )
                                        )
                                    },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("admin_cb_approve_${dsp.id}"),
                                ) {
                                    Text("Approve CB", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        onTriggerAction(
                                            AdminModalAction.ResolveDispute(
                                                dispute = dsp,
                                                resolutionAction = "REJECT_CHARGEBACK",
                                                title = "Decline Chargeback (Final)",
                                                confirmLabel = "Decline CB",
                                                isDestructive = false,
                                            )
                                        )
                                    },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("admin_cb_reject_${dsp.id}"),
                                ) {
                                    Text("Decline", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun CampaignsSection(
    campaigns: List<AdminCampaignItem>,
    isBusy: Boolean,
    onOpenCampaign: (AdminCampaignItem) -> Unit,
    onQuickToggle: (AdminCampaignItem) -> Unit,
    onTriggerCancel: (AdminCampaignItem) -> Unit,
) {
    var filter by remember { mutableStateOf("ALL") }
    val filtered = remember(campaigns, filter) {
        if (filter == "ALL") campaigns else campaigns.filter { it.status == filter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("ALL", "ACTIVE", "PAUSED", "COMPLETED", "CANCELLED").forEach { st ->
                    FilterChip(
                        selected = filter == st,
                        onClick = { filter = st },
                        label = { Text(st.lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
        }
        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Gavel,
                    message = "No tasks found. Advertiser campaigns will appear here.",
                )
            }
        } else {
            items(filtered, key = { it.id }) { camp ->
                val accent = when (camp.status) {
                    "ACTIVE" -> ElectricEmerald
                    "PAUSED" -> AmberGold
                    "COMPLETED" -> CyberCyan
                    else -> RoseError
                }
                val progress = if (camp.totalSlots > 0) (camp.usedSlots.toFloat() / camp.totalSlots).coerceIn(0f, 1f) else 0f
                GlassCard(accentBorder = accent.copy(alpha = 0.55f), elevation = 5.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(camp.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${camp.taskType} • ${camp.advertiserName.ifBlank { "Advertiser" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusChip(text = camp.status, color = accent)
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                        color = accent,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "${camp.usedSlots}/${camp.totalSlots} slots (${camp.remainingSlots} left)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "$${String.format(Locale.US, "%.2f", camp.rewardUsd)}/slot",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                        )
                    }
                    if (camp.pendingReviewCount > 0 || camp.maxPerUser > 1 || camp.minSubmitMinutes > 0) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Pending review: ${camp.pendingReviewCount} • Max/user: ${camp.maxPerUser} • Min wait: ${camp.minSubmitMinutes}m",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onOpenCampaign(camp) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_camp_view_subs_${camp.id}"),
                    ) {
                        Icon(Icons.Filled.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (camp.submittedCount > 0) "View Submissions & History (${camp.submittedCount})" else "View Submissions & History",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (camp.status == "ACTIVE" || camp.status == "PAUSED") {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onQuickToggle(camp) },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_camp_toggle_${camp.id}"),
                            ) {
                                Icon(
                                    imageVector = if (camp.status == "ACTIVE") Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (camp.status == "ACTIVE") "Pause" else "Resume", maxLines = 1)
                            }
                            Button(
                                onClick = { onTriggerCancel(camp) },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_camp_cancel_${camp.id}"),
                            ) {
                                Text("Cancel & Refund", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun DepositsSection(deposits: List<AdminDepositItem>) {
    val completedDeposits = remember(deposits) {
        deposits.filter { it.status.uppercase() in setOf("PAID", "COMPLETED", "CREDITED", "VERIFIED") }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (completedDeposits.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Gavel,
                    message = "No completed deposits yet. Verified Crypto & Binance Pay deposits appear here.",
                )
            }
        } else {
            items(completedDeposits, key = { it.id }) { dep ->
                val accent = ElectricEmerald
                val gatewayLabel = when (dep.gateway) {
                    "CRYPTAPI_LTC" -> "LTC (Litecoin)"
                    "CRYPTAPI_BEP20" -> "USDT BEP20"
                    "CRYPTAPI_POLYGON" -> "USDT Polygon"
                    "CRYPTAPI_ERC20" -> "USDT ERC20"
                    "BINANCE" -> "Binance Pay"
                    else -> dep.gateway.replace("CRYPTAPI_", "Crypto ")
                }
                GlassCard(accentBorder = accent.copy(alpha = 0.55f), elevation = 4.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$${String.format(Locale.US, "%.2f", dep.usdAmount)} USD",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "$gatewayLabel${if (dep.bdtAmount > 0.0) " • ৳${String.format(Locale.US, "%.0f", dep.bdtAmount)}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusChip(text = dep.status, color = accent)
                    }
                    if (dep.gatewayTxId.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Ref: ${dep.gatewayTxId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ReportsSection(
    reports: List<AdminReportItem>,
    isBusy: Boolean,
    onTriggerResolve: (AdminReportItem, String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (reports.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Gavel,
                    message = "No reports. Task and user reports will appear here.",
                )
            }
        } else {
            items(reports, key = { it.id }) { rep ->
                val isOpen = rep.status == "OPEN"
                val accent = if (isOpen) RoseError else ElectricEmerald
                GlassCard(accentBorder = accent.copy(alpha = 0.55f), elevation = 4.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusChip(text = rep.targetType, color = CyberCyan)
                        StatusChip(text = rep.status, color = accent)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Target: ${rep.targetId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(rep.reason, style = MaterialTheme.typography.bodySmall)
                    if (rep.adminNote.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text("Note: ${rep.adminNote}", style = MaterialTheme.typography.labelSmall, color = ElectricEmerald)
                    }
                    if (isOpen) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { onTriggerResolve(rep, "RESOLVED") },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) { Text("Resolve") }
                            OutlinedButton(
                                onClick = { onTriggerResolve(rep, "DISMISSED") },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) { Text("Dismiss") }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun AdminActionNoteDialog(
    action: AdminModalAction,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var note by remember { mutableStateOf("") }
    val title = when (action) {
        is AdminModalAction.ResolveDispute -> action.title
        is AdminModalAction.ResolveDisputeById -> action.title
        is AdminModalAction.CancelCampaign -> "Cancel & Refund Task"
        is AdminModalAction.ResolveReport -> if (action.targetStatus == "RESOLVED") "Resolve Report" else "Dismiss Report"
    }
    val desc = when (action) {
        is AdminModalAction.ResolveDispute -> "Add an optional Admin note for ${action.dispute.campaignName}."
        is AdminModalAction.ResolveDisputeById -> "Add an optional Admin note for ${action.campaignName}."
        is AdminModalAction.CancelCampaign -> "Unused escrow slots for \"${action.campaign.name}\" will be refunded to the Advertiser's Available wallet."
        is AdminModalAction.ResolveReport -> "Mark this ${action.report.targetType.lowercase()} report as ${action.targetStatus}."
    }
    val confirmLabel = when (action) {
        is AdminModalAction.ResolveDispute -> action.confirmLabel
        is AdminModalAction.ResolveDisputeById -> action.confirmLabel
        is AdminModalAction.CancelCampaign -> "Cancel Task"
        is AdminModalAction.ResolveReport -> "Confirm"
    }
    val destructive = when (action) {
        is AdminModalAction.ResolveDispute -> action.isDestructive
        is AdminModalAction.ResolveDisputeById -> action.isDestructive
        is AdminModalAction.CancelCampaign -> true
        is AdminModalAction.ResolveReport -> false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(300) },
                    label = { Text("Admin note (optional)") },
                    modifier = Modifier.fillMaxWidth().testTag("admin_action_note_input"),
                    maxLines = 3,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(note.trim()) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = if (destructive) RoseError else ElectricEmerald),
                modifier = Modifier.testTag("admin_action_confirm_btn"),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
