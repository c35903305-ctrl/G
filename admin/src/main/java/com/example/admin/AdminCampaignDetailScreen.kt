package com.example.admin

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val AdminCampaignViolet = Color(0xFF8B5CF6)

private fun formatAdminRemaining(deadlineMs: Long, nowMs: Long): String {
    val rem = (deadlineMs - nowMs).coerceAtLeast(0L)
    if (rem <= 0L) return "0m"
    val totalMin = rem / 60_000L
    val h = totalMin / 60L
    val m = totalMin % 60L
    return if (h > 0L) "${h}h ${m}m" else "${m}m"
}

private fun formatAdminTimestamp(ms: Long, iso: String): String {
    if (ms > 0L) {
        return runCatching {
            SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(ms))
        }.getOrDefault(iso.take(16))
    }
    return iso.replace("T", " ").take(16)
}

@Composable
internal fun AdminCampaignDetailScreen(
    campaign: AdminCampaignItem,
    submissions: List<AdminCampaignSubmissionItem>,
    isLoading: Boolean,
    errorMsg: String?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onToggleCampaign: (AdminCampaignItem) -> Unit,
    onCancelCampaign: (AdminCampaignItem) -> Unit,
    onApproveSubmission: (AdminCampaignSubmissionItem) -> Unit,
    onRequestRejectSubmission: (AdminCampaignSubmissionItem) -> Unit,
    onResolveDisputeAction: (disputeId: String, action: String, title: String, confirmLabel: String, isDestructive: Boolean, campaignName: String) -> Unit,
) {
    BackHandler { onBack() }

    var filter by remember { mutableStateOf("ALL") }
    val nowMs = System.currentTimeMillis()
    val filtered = remember(submissions, filter) {
        when (filter) {
            "PENDING" -> submissions.filter { it.status == "PENDING" }
            "RECHECK" -> submissions.filter { it.status == "RECHECK_PENDING" }
            "APPROVED" -> submissions.filter { it.status == "APPROVED" || it.status == "AUTO_APPROVED" }
            "REJECTED" -> submissions.filter { it.status == "REJECTED_OPEN" || it.status == "FINAL_REJECTED" }
            "APPEALED" -> submissions.filter { it.status == "APPEALED" }
            "CHARGEBACK" -> submissions.filter { it.status == "CHARGEBACK_APPROVED" || (it.chargebackRequested && it.chargebackStatus == "OPEN") }
            else -> submissions
        }
    }

    val accent = when (campaign.status) {
        "ACTIVE" -> ElectricEmerald
        "PAUSED" -> AmberGold
        "COMPLETED" -> CyberCyan
        else -> RoseError
    }
    val progress = if (campaign.totalSlots > 0) {
        (campaign.usedSlots.toFloat() / campaign.totalSlots).coerceIn(0f, 1f)
    } else 0f

    Column(modifier = Modifier.fillMaxSize()) {
        // Top header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("admin_camp_detail_back_btn"),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to tasks")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = campaign.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${submissions.size} submissions • ${campaign.advertiserName.ifBlank { "Advertiser" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("admin_camp_detail_refresh_btn"),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh submissions")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Campaign overview card
            item {
                GlassCard(accentBorder = accent.copy(alpha = 0.6f), elevation = 5.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusChip(text = campaign.status, color = accent)
                        Text(
                            text = "$${String.format(Locale.US, "%.2f", campaign.rewardUsd)} / slot",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ElectricEmerald,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                        color = accent,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${campaign.usedSlots}/${campaign.totalSlots} slots used (${campaign.remainingSlots} left) • Approved: ${campaign.approvedCount} • Pending: ${campaign.pendingReviewCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Max/user: ${campaign.maxPerUser}x • Min wait: ${campaign.minSubmitMinutes}m",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (campaign.textProofLabel.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Text Proof Label: ${campaign.textProofLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = CyberCyan,
                        )
                    }
                    if (campaign.imageProofLabel.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Image Proof Label: ${campaign.imageProofLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = CyberCyan,
                        )
                    }
                    if (campaign.taskUrl.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onOpenUrl(campaign.taskUrl) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_camp_detail_open_link"),
                        ) {
                            Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Task Link", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (campaign.status == "ACTIVE" || campaign.status == "PAUSED") {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onToggleCampaign(campaign) },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Icon(
                                    imageVector = if (campaign.status == "ACTIVE") Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (campaign.status == "ACTIVE") "Pause" else "Resume", maxLines = 1)
                            }
                            Button(
                                onClick = { onCancelCampaign(campaign) },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Text("Cancel & Refund", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // Status filter chips
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val chips = listOf(
                        "ALL" to "All (${submissions.size})",
                        "PENDING" to "Pending",
                        "RECHECK" to "Recheck",
                        "APPROVED" to "Approved",
                        "REJECTED" to "Rejected",
                        "APPEALED" to "Appeals",
                        "CHARGEBACK" to "Chargebacks",
                    )
                    chips.forEach { (key, label) ->
                        FilterChip(
                            selected = filter == key,
                            onClick = { filter = key },
                            label = { Text(label) },
                        )
                    }
                }
            }

            if (!errorMsg.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RoseError.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = errorMsg,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = RoseError,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            if (isLoading && submissions.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.FactCheck,
                        message = "No submissions found for this filter.",
                    )
                }
            } else {
                items(filtered, key = { it.id }) { sub ->
                    AdminCampaignSubmissionCard(
                        sub = sub,
                        nowMs = nowMs,
                        isBusy = isBusy,
                        onOpenUrl = onOpenUrl,
                        onApprove = { onApproveSubmission(sub) },
                        onReject = { onRequestRejectSubmission(sub) },
                        onResolveDisputeAction = onResolveDisputeAction,
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun AdminCampaignSubmissionCard(
    sub: AdminCampaignSubmissionItem,
    nowMs: Long,
    isBusy: Boolean,
    onOpenUrl: (String) -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onResolveDisputeAction: (disputeId: String, action: String, title: String, confirmLabel: String, isDestructive: Boolean, campaignName: String) -> Unit,
) {
    val hasOpenCb = sub.chargebackRequested && sub.chargebackStatus.equals("OPEN", ignoreCase = true)
    val accent = when {
        hasOpenCb || sub.status == "CHARGEBACK_APPROVED" || sub.status == "FINAL_REJECTED" -> RoseError
        sub.status == "APPEALED" -> AdminCampaignViolet
        sub.status == "APPROVED" || sub.status == "AUTO_APPROVED" -> ElectricEmerald
        sub.status == "PENDING" || sub.status == "RECHECK_PENDING" -> AmberGold
        else -> CyberCyan
    }
    val statusBadge = if (hasOpenCb) "CHARGEBACK OPEN" else sub.status.replace("_", " ")

    GlassCard(accentBorder = accent.copy(alpha = 0.6f), elevation = 4.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusChip(text = statusBadge, color = accent)
                if (sub.recheckUsed) {
                    StatusChip(text = "RECHECK USED", color = AdminCampaignViolet)
                }
            }
            Text(
                text = "+${AppConstants.formatCoins(sub.workerLeaves)} • $${String.format(Locale.US, "%.2f", sub.rewardUsd)}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(sub.workerName.ifBlank { "Worker" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        val metaLine = buildString {
            if (sub.workerEmail.isNotBlank()) append(sub.workerEmail)
            val ts = formatAdminTimestamp(sub.submittedAtMs, sub.submittedAt)
            if (ts.isNotBlank()) {
                if (isNotEmpty()) append(" • ")
                append(ts)
            }
        }
        if (metaLine.isNotBlank()) {
            Text(
                text = metaLine,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Proof content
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
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Proof ${idx + 1}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Reject / chargeback / admin notes
        if (sub.rejectReason.isNotBlank() || sub.rejectNote.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Reject: ${sub.rejectReason}${if (sub.rejectNote.isNotBlank()) " — ${sub.rejectNote}" else ""}",
                style = MaterialTheme.typography.labelSmall,
                color = RoseError,
            )
        }
        if (sub.chargebackReason.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Chargeback reason: ${sub.chargebackReason}",
                style = MaterialTheme.typography.labelSmall,
                color = RoseError,
            )
        }
        if (sub.openDisputeReason.isNotBlank() && sub.openDisputeType == "APPEAL") {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Appeal note: ${sub.openDisputeReason}",
                style = MaterialTheme.typography.labelSmall,
                color = AdminCampaignViolet,
            )
        }
        if (sub.adminNote.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Admin Note: ${sub.adminNote}",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricEmerald,
                fontWeight = FontWeight.SemiBold,
            )
        }

        // Timing window status & timing-compliant action controls
        Spacer(Modifier.height(8.dp))
        when {
            sub.status == "PENDING" || sub.status == "RECHECK_PENDING" -> {
                val windowExpired = sub.reviewDeadlineMs > 0L && nowMs > sub.reviewDeadlineMs
                TimingBanner(
                    text = if (windowExpired) {
                        "48h review window expired — auto-approving"
                    } else if (sub.reviewDeadlineMs > 0L) {
                        "48h review window: ${formatAdminRemaining(sub.reviewDeadlineMs, nowMs)} left"
                    } else {
                        "Awaiting review"
                    },
                    color = if (windowExpired) RoseError else AmberGold,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onApprove,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("admin_camp_sub_approve_${sub.id}"),
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Approve", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !isBusy && !windowExpired,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("admin_camp_sub_reject_${sub.id}"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, tint = if (windowExpired) MaterialTheme.colorScheme.onSurfaceVariant else RoseError, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reject", color = if (windowExpired) MaterialTheme.colorScheme.onSurfaceVariant else RoseError, maxLines = 1)
                    }
                }
            }
            sub.status == "APPEALED" && sub.openDisputeId.isNotBlank() -> {
                TimingBanner("Worker appeal awaiting Admin final decision", AdminCampaignViolet)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            onResolveDisputeAction(
                                sub.openDisputeId,
                                "APPROVE_WORKER",
                                "Approve Appeal (Final)",
                                "Approve Final",
                                false,
                                sub.campaignName,
                            )
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Text("Pay Worker", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            onResolveDisputeAction(
                                sub.openDisputeId,
                                "UPHOLD_REJECT",
                                "Uphold Rejection",
                                "Final Reject",
                                true,
                                sub.campaignName,
                            )
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Text("Uphold Reject", color = RoseError, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            hasOpenCb && sub.openDisputeId.isNotBlank() -> {
                TimingBanner("Chargeback requested — awaiting Admin final decision", RoseError)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            onResolveDisputeAction(
                                sub.openDisputeId,
                                "APPROVE_CHARGEBACK",
                                "Approve Chargeback (Final • Frees 1 Slot)",
                                "Approve & Free Slot",
                                true,
                                sub.campaignName,
                            )
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Text("Approve CB", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            onResolveDisputeAction(
                                sub.openDisputeId,
                                "REJECT_CHARGEBACK",
                                "Decline Chargeback (Final)",
                                "Decline CB",
                                false,
                                sub.campaignName,
                            )
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Text("Decline CB", maxLines = 1)
                    }
                }
            }
            sub.status == "REJECTED_OPEN" -> {
                val left = if (sub.disputeDeadlineMs > nowMs) "${formatAdminRemaining(sub.disputeDeadlineMs, nowMs)} left" else "expired"
                TimingBanner(
                    text = "Worker 24h dispute window: $left (${if (sub.allowRecheckOnReject && !sub.recheckUsed) "Recheck allowed" else "Appeal available"})",
                    color = CyberCyan,
                )
            }
            sub.status == "APPROVED" || sub.status == "AUTO_APPROVED" -> {
                val msg = when {
                    sub.finalizedByAdmin -> "Finalized by Admin — no chargeback allowed"
                    sub.chargebackDeadlineMs > nowMs -> "24h chargeback window: ${formatAdminRemaining(sub.chargebackDeadlineMs, nowMs)} left"
                    else -> "Finalized — 24h chargeback window closed"
                }
                TimingBanner(msg, ElectricEmerald)
            }
            sub.status == "CHARGEBACK_APPROVED" -> {
                TimingBanner("Chargeback approved — Balance reversed & slot reopened", RoseError)
            }
            sub.status == "FINAL_REJECTED" -> {
                TimingBanner("Final rejected — closed", RoseError)
            }
        }
    }
}

@Composable
private fun TimingBanner(text: String, color: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Filled.Schedule, contentDescription = null, tint = color, modifier = Modifier.size(15.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}
