package com.example.admin

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VideoLibrary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.AppConstants
import com.example.core.LeafLevels
import com.example.data.model.AppConfig
import com.example.data.model.ContentPlatform
import com.example.data.model.ContentSubmission
import com.example.data.model.ContentSubmissionStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LeafLevelBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShadowDropdownSelector
import com.example.ui.components.SoftTextField
import com.example.ui.components.StatusChip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError

private enum class SubmissionFilter(val label: String) {
    ALL("All"),
    OBSERVING("Observing"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
}

private data class ReviewActionRequest(
    val submission: ContentSubmission,
    val status: ContentSubmissionStatus,
    val observeDays: Long,
)

@Composable
fun AdminContestsTab(
    state: AdminUiState,
    onUpdateSubmission: (ContentSubmission, ContentSubmissionStatus, Long, String, () -> Unit) -> Unit,
    onSaveConfig: (AppConfig) -> Unit,
) {
    var subTab by remember { mutableIntStateOf(0) }
    var pendingReview by remember { mutableStateOf<ReviewActionRequest?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = subTab,
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        ) {
            Tab(
                selected = subTab == 0,
                onClick = { subTab = 0 },
                text = { Text("Submissions (${state.contentSubmissions.size})", fontWeight = FontWeight.SemiBold, maxLines = 1) },
                modifier = Modifier.testTag("admin_contests_subtab_submissions"),
            )
            Tab(
                selected = subTab == 1,
                onClick = { subTab = 1 },
                text = { Text("Rules & Prizes", fontWeight = FontWeight.SemiBold, maxLines = 1) },
                modifier = Modifier.testTag("admin_contests_subtab_rules"),
            )
        }

        if (subTab == 0) {
            SubmissionsListSection(
                submissions = state.contentSubmissions,
                maxSubmissions = state.config.contestContentMaxSubmissions,
                isBusy = state.isBusy,
                onRequestReview = { sub, status, days ->
                    pendingReview = ReviewActionRequest(sub, status, days)
                },
            )
        } else {
            ContestRulesSection(
                config = state.config,
                isBusy = state.isBusy,
                onSaveConfig = onSaveConfig,
            )
        }
    }

    pendingReview?.let { req ->
        ReviewSubmissionDialog(
            request = req,
            isBusy = state.isBusy,
            onDismiss = { pendingReview = null },
            onConfirm = { note ->
                onUpdateSubmission(req.submission, req.status, req.observeDays, note) {
                    pendingReview = null
                }
            },
        )
    }
}

@Composable
private fun SubmissionsListSection(
    submissions: List<ContentSubmission>,
    maxSubmissions: Long,
    isBusy: Boolean,
    onRequestReview: (ContentSubmission, ContentSubmissionStatus, Long) -> Unit,
) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf(SubmissionFilter.ALL) }

    val userCounts = remember(submissions) {
        submissions.groupingBy { it.userId }.eachCount()
    }
    val filtered = remember(submissions, filter) {
        when (filter) {
            SubmissionFilter.ALL -> submissions
            SubmissionFilter.OBSERVING -> submissions.filter { it.status == ContentSubmissionStatus.OBSERVING.name }
            SubmissionFilter.APPROVED -> submissions.filter { it.status == ContentSubmissionStatus.APPROVED.name }
            SubmissionFilter.REJECTED -> submissions.filter { it.status == ContentSubmissionStatus.REJECTED.name }
        }
    }

    fun openExternalUrl(raw: String) {
        val trimmed = raw.trim()
        val url = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Content Submissions",
                subtitle = "Review creator videos and approve or reject entries",
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SubmissionFilter.entries.forEach { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = { filter = option },
                        label = { Text(option.label, maxLines = 1) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("admin_sub_filter_${option.name.lowercase()}"),
                    )
                }
            }
        }
        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.VideoLibrary,
                    message = if (filter == SubmissionFilter.ALL) {
                        "No content creation submissions yet."
                    } else {
                        "No ${filter.label.lowercase()} submissions found."
                    },
                )
            }
        } else {
            items(filtered, key = { it.id }) { sub ->
                val level = LeafLevels.resolve(sub.userTotalEarned).current
                val platformLabel = ContentPlatform.entries.firstOrNull { it.name == sub.platform }?.label ?: sub.platform
                val (statusLabel, statusColor) = when (sub.status) {
                    ContentSubmissionStatus.APPROVED.name -> "Approved" to ElectricEmerald
                    ContentSubmissionStatus.REJECTED.name -> "Rejected" to RoseError
                    else -> "Observing" to AmberGold
                }
                val userCount = userCounts[sub.userId] ?: 1

                GlassCard(elevation = 6.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LeafLevelBadge(level = level, size = 46.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sub.userName.ifBlank { "Player" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = sub.userEmail.ifBlank { sub.userId.take(12) },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "UID: ${sub.userId.take(16)} • ${level.nameEn}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        StatusChip(text = "$userCount/$maxSubmissions", color = CyberCyan)
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusChip(text = platformLabel, color = MaterialTheme.colorScheme.primary)
                        StatusChip(text = statusLabel, color = statusColor)
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = AppConstants.formatDateTime(sub.createdAt?.toDate()),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    LinkRow(
                        label = "Profile",
                        url = sub.profileUrl,
                        testTag = "admin_sub_profile_link_${sub.id}",
                        onClick = { openExternalUrl(sub.profileUrl) },
                    )
                    Spacer(Modifier.height(6.dp))
                    LinkRow(
                        label = "Video",
                        url = sub.videoUrl,
                        testTag = "admin_sub_video_link_${sub.id}",
                        onClick = { openExternalUrl(sub.videoUrl) },
                    )

                    if (sub.note.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "User note: ${sub.note}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (sub.adminNote.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Admin note: ${sub.adminNote}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { onRequestReview(sub, ContentSubmissionStatus.APPROVED, sub.observeDays) },
                            enabled = !isBusy && sub.status != ContentSubmissionStatus.APPROVED.name,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_sub_approve_${sub.id}"),
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Approve", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = { onRequestReview(sub, ContentSubmissionStatus.REJECTED, sub.observeDays) },
                            enabled = !isBusy && sub.status != ContentSubmissionStatus.REJECTED.name,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_sub_reject_${sub.id}"),
                        ) {
                            Text("Reject", color = RoseError, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LinkRow(
    label: String,
    url: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$label:",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = url,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Filled.OpenInNew,
                contentDescription = "Open $label link",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ReviewSubmissionDialog(
    request: ReviewActionRequest,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var note by remember(request) { mutableStateOf(request.submission.adminNote) }
    val heading = when (request.status) {
        ContentSubmissionStatus.APPROVED -> "Approve Submission"
        ContentSubmissionStatus.REJECTED -> "Reject Submission"
        ContentSubmissionStatus.OBSERVING -> "Update Submission"
    }
    val actionColor = when (request.status) {
        ContentSubmissionStatus.APPROVED -> ElectricEmerald
        ContentSubmissionStatus.REJECTED -> RoseError
        ContentSubmissionStatus.OBSERVING -> AmberGold
    }
    val actionLabel = when (request.status) {
        ContentSubmissionStatus.APPROVED -> "Approve"
        ContentSubmissionStatus.REJECTED -> "Reject"
        ContentSubmissionStatus.OBSERVING -> "Save"
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(heading, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }
                Text(
                    text = "${request.submission.userName.ifBlank { "Player" }} • ${request.submission.platform}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(300) },
                    label = { Text("Optional admin note (sent to user)") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_sub_review_note_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { onConfirm(note.trim()) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = actionColor),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_sub_review_confirm_btn"),
                    ) {
                        Text(actionLabel, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ContestRulesSection(
    config: AppConfig,
    isBusy: Boolean,
    onSaveConfig: (AppConfig) -> Unit,
) {
    var lbMinLevel by remember(config.contestLeaderboardMinLevel) { mutableIntStateOf(config.contestLeaderboardMinLevel.toInt().coerceIn(1, 10)) }
    var lbMinParticipants by remember(config.contestLeaderboardMinParticipants) { mutableStateOf(config.contestLeaderboardMinParticipants.toString()) }
    var lbPrize1 by remember(config.contestLbPrize1Usd) { mutableStateOf(config.contestLbPrize1Usd.toString()) }
    var lbPrize2 by remember(config.contestLbPrize2Usd) { mutableStateOf(config.contestLbPrize2Usd.toString()) }
    var lbPrize3 by remember(config.contestLbPrize3Usd) { mutableStateOf(config.contestLbPrize3Usd.toString()) }
    var lbStartDate by remember(config.contestLbStartMs) { mutableStateOf(formatUtcDate(config.contestLbStartMs)) }
    var lbEndDate by remember(config.contestLbEndMs) { mutableStateOf(formatUtcDate(config.contestLbEndMs)) }

    var refMinActive by remember(config.contestReferralMinActive) { mutableStateOf(config.contestReferralMinActive.toString()) }
    var refMinIncome by remember(config.contestReferralMinIncome) { mutableStateOf(config.contestReferralMinIncome.toString()) }
    var refMinParticipants by remember(config.contestReferralMinParticipants) { mutableStateOf(config.contestReferralMinParticipants.toString()) }
    var activeRefMinEarned by remember(config.contestActiveRefMinEarned) { mutableStateOf(config.contestActiveRefMinEarned.toString()) }
    var refPrize1 by remember(config.contestRefPrize1Usd) { mutableStateOf(config.contestRefPrize1Usd.toString()) }
    var refPrize2 by remember(config.contestRefPrize2Usd) { mutableStateOf(config.contestRefPrize2Usd.toString()) }
    var refPrize3 by remember(config.contestRefPrize3Usd) { mutableStateOf(config.contestRefPrize3Usd.toString()) }
    var refStartDate by remember(config.contestRefStartMs) { mutableStateOf(formatUtcDate(config.contestRefStartMs)) }
    var refEndDate by remember(config.contestRefEndMs) { mutableStateOf(formatUtcDate(config.contestRefEndMs)) }

    var contentPoolUsd by remember(config.contestContentPoolUsd) { mutableStateOf(config.contestContentPoolUsd.toString()) }
    var contentMaxSubs by remember(config.contestContentMaxSubmissions) { mutableStateOf(config.contestContentMaxSubmissions.toString()) }
    var contentStartDate by remember(config.contestContentStartMs) { mutableStateOf(formatUtcDate(config.contestContentStartMs)) }
    var contentEndDate by remember(config.contestContentEndMs) { mutableStateOf(formatUtcDate(config.contestContentEndMs)) }

    val selectedLevel = LeafLevels.ALL.firstOrNull { it.level == lbMinLevel } ?: LeafLevels.ALL.last()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Contest Rules & Prizes",
                subtitle = "Changes apply live in the user app",
            )
        }
        item {
            GlassCard(accentBorder = AmberGold, elevation = 6.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = AmberGold)
                    Spacer(Modifier.width(8.dp))
                    Text("Leafboard Contest", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                ShadowDropdownSelector(
                    label = "Minimum Level to Auto-Enroll",
                    items = LeafLevels.ALL,
                    selectedItem = selectedLevel,
                    itemLabel = { "Lv ${it.level} — ${it.nameEn} (${it.nameBn})" },
                    onSelect = { lbMinLevel = it.level },
                    testTag = "admin_contest_lb_level_dropdown",
                )
                Spacer(Modifier.height(8.dp))
                SoftTextField(
                    value = lbMinParticipants,
                    onValueChange = { lbMinParticipants = it.filter(Char::isDigit).take(5) },
                    label = "Min Participants to Activate Contest",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    testTag = "admin_contest_lb_min_participants",
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftTextField(
                        value = lbPrize1,
                        onValueChange = { lbPrize1 = it.filter(Char::isDigit).take(6) },
                        label = "1st ($)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        testTag = "admin_contest_lb_p1",
                    )
                    SoftTextField(
                        value = lbPrize2,
                        onValueChange = { lbPrize2 = it.filter(Char::isDigit).take(6) },
                        label = "2nd ($)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        testTag = "admin_contest_lb_p2",
                    )
                    SoftTextField(
                        value = lbPrize3,
                        onValueChange = { lbPrize3 = it.filter(Char::isDigit).take(6) },
                        label = "3rd ($)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        testTag = "admin_contest_lb_p3",
                    )
                }
                Spacer(Modifier.height(10.dp))
                ContestDateRangeInputs(
                    startDate = lbStartDate,
                    onStartChange = { lbStartDate = it },
                    endDate = lbEndDate,
                    onEndChange = { lbEndDate = it },
                    tagPrefix = "admin_contest_lb",
                )
            }
        }
        item {
            GlassCard(accentBorder = ElectricEmerald, elevation = 6.dp) {
                Text("Referral Contest", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftTextField(
                        value = refMinActive,
                        onValueChange = { refMinActive = it.filter(Char::isDigit).take(5) },
                        label = "Min Active Refs",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        testTag = "admin_contest_ref_min_active",
                    )
                    SoftTextField(
                        value = refMinIncome,
                        onValueChange = { refMinIncome = it.filter(Char::isDigit).take(7) },
                        label = "Min Ref Income",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        testTag = "admin_contest_ref_min_income",
                    )
                }
                Spacer(Modifier.height(8.dp))
                SoftTextField(
                    value = activeRefMinEarned,
                    onValueChange = { activeRefMinEarned = it.filter(Char::isDigit).take(6) },
                    label = "Active Ref Threshold (non-check-in units, 1000 = $1)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    testTag = "admin_contest_active_ref_threshold",
                )
                Spacer(Modifier.height(8.dp))
                SoftTextField(
                    value = refMinParticipants,
                    onValueChange = { refMinParticipants = it.filter(Char::isDigit).take(5) },
                    label = "Min Participants to Activate Contest",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    testTag = "admin_contest_ref_min_participants",
                )
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftTextField(
                        value = refPrize1,
                        onValueChange = { refPrize1 = it.filter(Char::isDigit).take(6) },
                        label = "1st ($)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        testTag = "admin_contest_ref_p1",
                    )
                    SoftTextField(
                        value = refPrize2,
                        onValueChange = { refPrize2 = it.filter(Char::isDigit).take(6) },
                        label = "2nd ($)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        testTag = "admin_contest_ref_p2",
                    )
                    SoftTextField(
                        value = refPrize3,
                        onValueChange = { refPrize3 = it.filter(Char::isDigit).take(6) },
                        label = "3rd ($)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        testTag = "admin_contest_ref_p3",
                    )
                }
                Spacer(Modifier.height(10.dp))
                ContestDateRangeInputs(
                    startDate = refStartDate,
                    onStartChange = { refStartDate = it },
                    endDate = refEndDate,
                    onEndChange = { refEndDate = it },
                    tagPrefix = "admin_contest_ref",
                )
            }
        }
        item {
            GlassCard(accentBorder = CyberCyan, elevation = 6.dp) {
                Text("Content Creation Contest", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftTextField(
                        value = contentPoolUsd,
                        onValueChange = { contentPoolUsd = it.filter(Char::isDigit).take(7) },
                        label = "Prize Pool ($)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        testTag = "admin_contest_content_pool",
                    )
                    SoftTextField(
                        value = contentMaxSubs,
                        onValueChange = { contentMaxSubs = it.filter(Char::isDigit).take(2) },
                        label = "Max Submissions",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        testTag = "admin_contest_content_max_subs",
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Rule: Top 2 performing videos are selected out of up to $contentMaxSubs submitted videos.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                ContestDateRangeInputs(
                    startDate = contentStartDate,
                    onStartChange = { contentStartDate = it },
                    endDate = contentEndDate,
                    onEndChange = { contentEndDate = it },
                    tagPrefix = "admin_contest_content",
                )
            }
        }
        item {
            Button(
                onClick = {
                    val updated = config.copy(
                        contestLeaderboardMinLevel = lbMinLevel.toLong().coerceIn(1L, 10L),
                        contestLeaderboardMinParticipants = (lbMinParticipants.toLongOrNull() ?: config.contestLeaderboardMinParticipants).coerceIn(1L, 10000L),
                        contestLbPrize1Usd = (lbPrize1.toLongOrNull() ?: config.contestLbPrize1Usd).coerceIn(0L, 100000L),
                        contestLbPrize2Usd = (lbPrize2.toLongOrNull() ?: config.contestLbPrize2Usd).coerceIn(0L, 100000L),
                        contestLbPrize3Usd = (lbPrize3.toLongOrNull() ?: config.contestLbPrize3Usd).coerceIn(0L, 100000L),
                        contestLbStartMs = parseUtcDateMs(lbStartDate, endOfDay = false, fallback = config.contestLbStartMs),
                        contestLbEndMs = parseUtcDateMs(lbEndDate, endOfDay = true, fallback = config.contestLbEndMs),
                        contestReferralMinActive = (refMinActive.toLongOrNull() ?: config.contestReferralMinActive).coerceIn(1L, 10000L),
                        contestReferralMinIncome = (refMinIncome.toLongOrNull() ?: config.contestReferralMinIncome).coerceIn(0L, 1000000L),
                        contestReferralMinParticipants = (refMinParticipants.toLongOrNull() ?: config.contestReferralMinParticipants).coerceIn(1L, 10000L),
                        contestActiveRefMinEarned = (activeRefMinEarned.toLongOrNull() ?: config.contestActiveRefMinEarned).coerceIn(1L, 100000L),
                        contestRefPrize1Usd = (refPrize1.toLongOrNull() ?: config.contestRefPrize1Usd).coerceIn(0L, 100000L),
                        contestRefPrize2Usd = (refPrize2.toLongOrNull() ?: config.contestRefPrize2Usd).coerceIn(0L, 100000L),
                        contestRefPrize3Usd = (refPrize3.toLongOrNull() ?: config.contestRefPrize3Usd).coerceIn(0L, 100000L),
                        contestRefStartMs = parseUtcDateMs(refStartDate, endOfDay = false, fallback = config.contestRefStartMs),
                        contestRefEndMs = parseUtcDateMs(refEndDate, endOfDay = true, fallback = config.contestRefEndMs),
                        contestContentPoolUsd = (contentPoolUsd.toLongOrNull() ?: config.contestContentPoolUsd).coerceIn(0L, 1000000L),
                        contestContentMaxSubmissions = (contentMaxSubs.toLongOrNull() ?: config.contestContentMaxSubmissions).coerceIn(1L, 20L),
                        contestContentStartMs = parseUtcDateMs(contentStartDate, endOfDay = false, fallback = config.contestContentStartMs),
                        contestContentEndMs = parseUtcDateMs(contentEndDate, endOfDay = true, fallback = config.contestContentEndMs),
                    )
                    onSaveConfig(updated)
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("admin_contest_rules_save_btn"),
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save Contest Rules & Prizes", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ContestDateRangeInputs(
    startDate: String,
    onStartChange: (String) -> Unit,
    endDate: String,
    onEndChange: (String) -> Unit,
    tagPrefix: String,
) {
    val startMs = remember(startDate) { parseUtcDateMs(startDate, endOfDay = false, fallback = -1L) }
    val endMs = remember(endDate) { parseUtcDateMs(endDate, endOfDay = true, fallback = -1L) }
    val nowMs = System.currentTimeMillis()
    val statusPreview = when {
        startMs == -1L || endMs == -1L -> "Invalid date format" to RoseError
        startMs <= 0L && endMs <= 0L -> "Starts Soon (no dates set)" to CyberCyan
        endMs > 0L && nowMs >= endMs -> "Ended" to RoseError
        startMs > 0L && nowMs < startMs -> "Upcoming" to AmberGold
        else -> "Live Now" to ElectricEmerald
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Schedule UTC (leave blank = Starts Soon)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            StatusChip(text = statusPreview.first, color = statusPreview.second)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftTextField(
                value = startDate,
                onValueChange = { raw -> onStartChange(raw.filter { it.isDigit() || it == '-' || it == ':' || it == ' ' }.take(16)) },
                label = "Start (YYYY-MM-DD HH:mm)",
                placeholder = "2026-01-01 00:00",
                modifier = Modifier.weight(1f),
                testTag = "${tagPrefix}_start_date",
            )
            SoftTextField(
                value = endDate,
                onValueChange = { raw -> onEndChange(raw.filter { it.isDigit() || it == '-' || it == ':' || it == ' ' }.take(16)) },
                label = "End (YYYY-MM-DD HH:mm)",
                placeholder = "2026-01-31 23:59",
                modifier = Modifier.weight(1f),
                testTag = "${tagPrefix}_end_date",
            )
        }
    }
}

private fun formatUtcDate(ms: Long): String {
    if (ms <= 0L) return ""
    val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return fmt.format(Date(ms))
}

private fun parseUtcDateMs(raw: String, endOfDay: Boolean, fallback: Long): Long {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return 0L
    val dateTimePattern = Regex("^\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}$")
    val dateOnlyPattern = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    return when {
        dateTimePattern.matches(trimmed) -> runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
                isLenient = false
                timeZone = TimeZone.getTimeZone("UTC")
            }
            fmt.parse(trimmed)?.time ?: return fallback
        }.getOrDefault(fallback)
        dateOnlyPattern.matches(trimmed) -> runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                isLenient = false
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val base = fmt.parse(trimmed)?.time ?: return fallback
            if (endOfDay) base + 86_399_999L else base
        }.getOrDefault(fallback)
        else -> fallback
    }
}

