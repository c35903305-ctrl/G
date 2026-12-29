package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.core.LocalStrings
import com.example.data.model.ContentPlatform
import com.example.data.model.ContentSubmission
import com.example.data.model.ContentSubmissionStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.SoftTextField
import com.example.ui.components.StatusChip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import com.example.ui.viewmodel.MainUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContentContestScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onSubmit: (ContentPlatform, String, String, String, () -> Unit) -> Unit,
) {
    BackHandler { onBack() }
    val strings = LocalStrings.current
    val context = LocalContext.current
    val cfg = state.config
    val maxSubs = cfg.contestContentMaxSubmissions.coerceIn(1L, 20L).toInt()
    val usedSubs = state.contentSubmissions.size
    val reachedLimit = usedSubs >= maxSubs
    val poolUsd = cfg.contestContentPoolUsd.coerceAtLeast(0L)

    var selectedPlatform by remember { mutableStateOf(ContentPlatform.YOUTUBE) }
    var profileUrl by remember { mutableStateOf("") }
    var videoUrl by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val profileValid = profileUrl.trim().startsWith("http://") || profileUrl.trim().startsWith("https://")
    val videoValid = videoUrl.trim().startsWith("http://") || videoUrl.trim().startsWith("https://")
    val nowMs = rememberContestClockMs()
    val phase = resolveContestPhase(cfg.contestContentStartMs, cfg.contestContentEndMs, nowMs)
    val isLive = phase == ContestPhase.LIVE
    val canSubmit = isLive && !reachedLimit && !state.isBusy && profileValid && videoValid

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("content_contest_back_btn"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = strings.close,
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (strings.isBengali) "কনটেন্ট ক্রিয়েশন কনটেস্ট" else "Content Creation Contest",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (strings.isBengali) "সাবমিট করা ভিডিও: $usedSubs / $maxSubs" else "Submissions used: $usedSubs / $maxSubs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusChip(
                text = "$$poolUsd",
                color = AmberGold,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Rules & Prize Pool Hero Card
            item {
                val startStr = if (cfg.contestContentStartMs > 0L) AppConstants.formatDateTime(java.util.Date(cfg.contestContentStartMs)).substringBefore(",") else null
                val endStr = if (cfg.contestContentEndMs > 0L) AppConstants.formatDateTime(java.util.Date(cfg.contestContentEndMs)).substringBefore(",") else null
                val snapshotLineBn = if (endStr != null) "\n• ফাইনাল স্ন্যাপশট / শেষ তারিখ: $endStr (এটিই চূড়ান্ত তারিখ)।" else "\n• স্ন্যাপশট তারিখই হবে চূড়ান্ত ফলাফলের তারিখ।"
                val snapshotLineEn = if (endStr != null) "\n• Final Snapshot / End Date: $endStr (this is the final date)." else "\n• The snapshot date is the final cutoff date."
                val startLineBn = if (startStr != null) "\n• শুরু: $startStr" else ""
                val startLineEn = if (startStr != null) "\n• Start: $startStr" else ""
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF103D2B), Color(0xFF176B45), Color(0xFF32A875))))
                        .padding(18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = Color(0xFFFFD166), modifier = Modifier.size(22.dp))
                            Text(
                                text = if (strings.isBengali) "মোট প্রাইজ পুল: $$poolUsd" else "Total Prize Pool: $$poolUsd",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                            )
                        }
                        Text(
                            text = if (strings.isBengali) {
                                "• প্রাইজ পুল সেরা পারফর্মারদের মধ্যে ভাগ করে দেওয়া হবে (একজনকে নয়)।$startLineBn$snapshotLineBn\n• সর্বোচ্চ $maxSubs টি ভিডিও সাবমিট করা যাবে — এর মধ্যে সেরা ২ টি ভিডিওর পারফরম্যান্স সিলেক্ট হবে।"
                            } else {
                                "• Shared among top performers — not awarded to a single winner.$startLineEn$snapshotLineEn\n• Submit up to $maxSubs videos — the top 2 performing videos will be selected."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.92f),
                        )
                    }
                }
                ContestScheduleBanner(
                    startMs = cfg.contestContentStartMs,
                    endMs = cfg.contestContentEndMs,
                    isBn = strings.isBengali,
                )
            }

            // Submission Form Card
            item {
                GlassCard(accentBorder = ElectricEmerald, elevation = 7.dp) {
                    Text(
                        text = if (strings.isBengali) "নতুন ভিডিও সাবমিট করুন" else "Submit a Video",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (strings.isBengali) "প্ল্যাটফর্ম নির্বাচন করুন" else "Select Platform",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ContentPlatform.entries.forEach { platform ->
                            FilterChip(
                                selected = selectedPlatform == platform,
                                onClick = { selectedPlatform = platform },
                                label = { Text(platform.label, maxLines = 1) },
                                modifier = Modifier.testTag("content_platform_${platform.name.lowercase()}"),
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    SoftTextField(
                        value = profileUrl,
                        onValueChange = { profileUrl = it.take(300) },
                        label = if (strings.isBengali) "প্রোফাইল / চ্যানেল লিংক" else "Profile / Channel Link",
                        placeholder = "https://youtube.com/@yourchannel",
                        isError = profileUrl.isNotBlank() && !profileValid,
                        testTag = "content_profile_url_input",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    SoftTextField(
                        value = videoUrl,
                        onValueChange = { videoUrl = it.take(300) },
                        label = if (strings.isBengali) "ভিডিও লিংক" else "Video Link",
                        placeholder = "https://youtube.com/watch?v=...",
                        isError = videoUrl.isNotBlank() && !videoValid,
                        testTag = "content_video_url_input",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    SoftTextField(
                        value = note,
                        onValueChange = { note = it.take(500) },
                        label = if (strings.isBengali) "নোট (ঐচ্ছিক)" else "Note (Optional)",
                        placeholder = if (strings.isBengali) "আপনার ভিডিও সম্পর্কে কিছু লিখুন..." else "Share details about your video...",
                        singleLine = false,
                        minLines = 2,
                        maxLines = 4,
                        testTag = "content_note_input",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            onSubmit(selectedPlatform, profileUrl, videoUrl, note) {
                                profileUrl = ""
                                videoUrl = ""
                                note = ""
                            }
                        },
                        enabled = canSubmit,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("content_submit_btn"),
                    ) {
                        Icon(
                            imageVector = if (reachedLimit) Icons.Filled.CheckCircle else Icons.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                phase == ContestPhase.STARTS_SOON -> if (strings.isBengali) "শীঘ্রই শুরু হবে" else "Starts Soon"
                                phase == ContestPhase.UPCOMING -> if (strings.isBengali) "কনটেস্ট এখনও শুরু হয়নি" else "Contest Not Started Yet"
                                phase == ContestPhase.ENDED -> if (strings.isBengali) "কনটেস্ট শেষ হয়েছে" else "Contest Ended"
                                reachedLimit -> if (strings.isBengali) "সর্বোচ্চ লিমিট ($maxSubs/$maxSubs) পূর্ণ" else "Limit Reached ($maxSubs/$maxSubs)"
                                else -> if (strings.isBengali) "সাবমিট করুন ($usedSubs/$maxSubs)" else "Submit Entry ($usedSubs/$maxSubs)"
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // My Submissions Section
            item {
                Text(
                    text = if (strings.isBengali) "আমার সাবমিশনসমূহ ($usedSubs/$maxSubs)" else "My Submissions ($usedSubs/$maxSubs)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            if (state.contentSubmissions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.VideoLibrary,
                        message = if (strings.isBengali) "এখনও কোনো ভিডিও সাবমিট করা হয়নি।" else "No videos submitted yet.",
                    )
                }
            } else {
                items(state.contentSubmissions, key = { it.id }) { sub ->
                    MySubmissionCard(
                        sub = sub,
                        isBengali = strings.isBengali,
                        onOpenUrl = { url ->
                            if (url.startsWith("http://") || url.startsWith("https://")) {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            }
                        },
                    )
                }
            }
            item { Spacer(Modifier.height(18.dp)) }
        }
    }
}

@Composable
private fun MySubmissionCard(
    sub: ContentSubmission,
    isBengali: Boolean,
    onOpenUrl: (String) -> Unit,
) {
    val statusEnum = ContentSubmissionStatus.entries.firstOrNull { it.name == sub.status } ?: ContentSubmissionStatus.OBSERVING
    val statusColor = when (statusEnum) {
        ContentSubmissionStatus.APPROVED -> ElectricEmerald
        ContentSubmissionStatus.REJECTED -> RoseError
        ContentSubmissionStatus.OBSERVING -> AmberGold
    }
    val platformLabel = ContentPlatform.entries.firstOrNull { it.name == sub.platform }?.label ?: sub.platform

    GlassCard(accentBorder = statusColor, elevation = 5.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusChip(text = platformLabel, color = CyberCyan)
                StatusChip(text = if (isBengali) statusEnum.labelBn else statusEnum.labelEn, color = statusColor)
            }
            Text(
                text = "${sub.observeDays}d",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "${if (isBengali) "জমা:" else "Submitted:"} ${AppConstants.formatDateTime(sub.createdAt?.toDate())}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        ClickableUrlRow(label = if (isBengali) "প্রোফাইল:" else "Profile:", url = sub.profileUrl, onClick = { onOpenUrl(sub.profileUrl) })
        Spacer(Modifier.height(4.dp))
        ClickableUrlRow(label = if (isBengali) "ভিডিও:" else "Video:", url = sub.videoUrl, onClick = { onOpenUrl(sub.videoUrl) })
        if (sub.note.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = sub.note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (sub.adminNote.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(statusColor.copy(alpha = 0.14f))
                    .padding(10.dp),
            ) {
                Text(
                    text = "${if (isBengali) "অ্যাডমিন নোট:" else "Admin Note:"} ${sub.adminNote}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun ClickableUrlRow(label: String, url: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = url,
            style = MaterialTheme.typography.labelMedium,
            color = CyberCyan,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(4.dp))
        Icon(Icons.Filled.OpenInNew, contentDescription = label, tint = CyberCyan, modifier = Modifier.size(14.dp))
    }
}
