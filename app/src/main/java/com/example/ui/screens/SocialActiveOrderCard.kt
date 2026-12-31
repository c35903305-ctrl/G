package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.ui.components.CoinPill
import com.example.ui.components.GlassCard
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError

internal data class SocialActiveOrder(
    val orderId: String,
    val url: String,
    val targetKind: String,
    val action: String,
    val serviceId: String,
    val serviceType: String,
    val requestedType: String,
    val rate: Double,
    val rewardLeaves: Double,
    val status: String,
    val isExam: Boolean,
    val expiresAtMs: Long,
    val retryAtMs: Long,
)

internal fun buildCleanInstagramUrl(rawUrl: String): String {
    val clean = rawUrl.trim()
    val noQuery = clean.substringBefore("?").substringBefore("#")
    return if (noQuery.startsWith("https://") || noQuery.startsWith("http://")) noQuery else clean
}

@Composable
internal fun SocialActiveOrderCard(
    curOrder: SocialActiveOrder,
    isBn: Boolean,
    nowMs: Long,
    autoRetryRemainingSec: Int,
    isChecking: Boolean,
    isBusy: Boolean,
    onOpenOriginal: (String) -> Unit,
    onOpenCleanBrowser: (String) -> Unit,
    onCopyLink: (String) -> Unit,
    onVerify: () -> Unit,
    onSkip: () -> Unit,
    onBrokenLink: () -> Unit,
) {
    val remainingAssignSec = ((curOrder.expiresAtMs - nowMs) / 1000L).coerceAtLeast(0L)
    val isOnCheck = curOrder.status == "ON_CHECK"
    val cleanUrl = buildCleanInstagramUrl(curOrder.url)
    val accent = if (curOrder.serviceType == "FOLLOW") ElectricEmerald else SocialRoseColor
    val profileOnLike = (curOrder.serviceType == "LIKE" || curOrder.serviceType == "EXAM_POST") && curOrder.targetKind == "PROFILE"
    val actionMismatch = curOrder.requestedType.isNotBlank() &&
        curOrder.serviceType != "EXAM_POST" &&
        !curOrder.requestedType.equals(curOrder.serviceType, ignoreCase = true)
    val hasWarning = profileOnLike || actionMismatch

    GlassCard(
        accentBorder = when {
            hasWarning -> RoseError
            isOnCheck -> AmberGold
            else -> accent
        },
        elevation = 8.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = when {
                    curOrder.serviceType == "EXAM_POST" -> if (isBn) "অ্যাকাউন্ট কনফার্মেশন লাইক" else "Account Verification Like"
                    curOrder.serviceType == "FOLLOW" -> if (isBn) "Instagram ফলো টাস্ক" else "Instagram Follow Task"
                    else -> if (isBn) "Instagram লাইক টাস্ক" else "Instagram Like Task"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (curOrder.rewardLeaves > 0.0) {
                CoinPill("+${AppConstants.formatCoins(curOrder.rewardLeaves)}")
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
                Text(
                    text = "#${curOrder.orderId}",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (curOrder.serviceId.isNotBlank()) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
                    Text(
                        text = "Svc #${curOrder.serviceId}",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = (if (curOrder.targetKind == "POST") ElectricEmerald else AmberGold).copy(alpha = 0.16f),
            ) {
                Text(
                    text = when (curOrder.targetKind) {
                        "POST" -> if (isBn) "পোস্ট / রিল" else "Post / Reel"
                        "PROFILE" -> if (isBn) "প্রোফাইল লিংক" else "Profile Link"
                        else -> if (isBn) "লিংক" else "Link"
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (curOrder.targetKind == "POST") ElectricEmerald else AmberGold,
                )
            }
        }

        if (hasWarning) {
            Spacer(Modifier.height(8.dp))
            Surface(shape = RoundedCornerShape(12.dp), color = RoseError.copy(alpha = 0.14f)) {
                Text(
                    text = when {
                        profileOnLike -> if (isBn) {
                            "সতর্কতা: এটি লাইক টাস্ক হলেও PR.Social প্রোফাইল লিংক পাঠিয়েছে! ফলো না করে 'ভাঙা লিংক' চাপুন।"
                        } else {
                            "Warning: PR.Social sent a profile link for this Like task. Tap Broken Link to report & skip it."
                        }
                        else -> if (isBn) {
                            "সতর্কতা: আপনি ${curOrder.requestedType} চেয়েছিলেন কিন্তু PR.Social ${curOrder.serviceType} অ্যাকশন পাঠিয়েছে।"
                        } else {
                            "Warning: Requested ${curOrder.requestedType} but PR.Social returned action ${curOrder.serviceType}."
                        }
                    },
                    modifier = Modifier.padding(10.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = RoseError,
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        // Show the exact URL returned by PR.Social so broken/wrong links are immediately transparent
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "টার্গেট লিংক (${curOrder.action.ifBlank { curOrder.serviceType.lowercase() }})" else "Target URL (${curOrder.action.ifBlank { curOrder.serviceType.lowercase() }})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SelectionContainer {
                        Text(
                            text = curOrder.url,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                IconButton(
                    onClick = { onCopyLink(cleanUrl) },
                    modifier = Modifier.testTag("social_copy_url_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = if (isBn) "লিংক কপি করুন" else "Copy link",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = if (isOnCheck) {
                if (isBn) "PR.Social আপনার কাজ যাচাই করছে। কনফার্ম হলেই পাতা অটো যোগ হবে।"
                else "PR.Social is verifying your action. Rewards credit in Leaves automatically once confirmed."
            } else {
                if (isBn) "লিংক না খুললে বা ব্রোকেন দেখালে নিচে 'ব্রাউজারে খুলুন' চেষ্টা করুন, তবুও না খুললে 'ভাঙা লিংক' চাপুন।"
                else "If Instagram fails to open, try Open in Browser below, or tap Broken Link if it is dead."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(8.dp))
        if (!isOnCheck && remainingAssignSec > 0L) {
            Text(
                text = (if (isBn) "সময় বাকি: " else "Time left: ") + AppConstants.formatCountdown(remainingAssignSec),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = AmberGold,
            )
            Spacer(Modifier.height(6.dp))
        }
        if (isOnCheck && autoRetryRemainingSec > 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.HourglassTop, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isBn) "স্বয়ংক্রিয়ভাবে চেক হবে ${autoRetryRemainingSec} সেকেন্ড পর..." else "Auto-checking in ${autoRetryRemainingSec}s...",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmberGold,
                )
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                color = AmberGold,
            )
            Spacer(Modifier.height(10.dp))
        }

        Button(
            onClick = { onOpenOriginal(curOrder.url) },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accent),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("social_open_ig_btn"),
        ) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (isBn) "Instagram খুলুন" else "Open Instagram", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { onOpenCleanBrowser(cleanUrl) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("social_open_browser_btn"),
        ) {
            Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (isBn) "ব্রাউজারে খুলুন (Clean Link)" else "Open in Browser (Clean Link)")
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onVerify,
            enabled = !isChecking && !isBusy && (!isOnCheck || autoRetryRemainingSec == 0),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("social_verify_btn"),
        ) {
            if (isChecking) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(if (isBn) "চেক হচ্ছে..." else "Checking...")
            } else {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    when {
                        isOnCheck && autoRetryRemainingSec > 0 ->
                            if (isBn) "যাচাই চলছে (${autoRetryRemainingSec}s)" else "Verifying (${autoRetryRemainingSec}s)"
                        isOnCheck ->
                            if (isBn) "এখনই চেক করুন" else "Check Now"
                        else ->
                            if (isBn) "কাজ শেষ — চেক ও রিওয়ার্ড নিন" else "Done — Verify & Claim"
                    },
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(
                onClick = onSkip,
                enabled = !isBusy && !isChecking,
                modifier = Modifier.testTag("social_skip_btn"),
            ) {
                Icon(Icons.Filled.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isBn) "স্কিপ করুন" else "Skip")
            }
            TextButton(
                onClick = onBrokenLink,
                enabled = !isBusy && !isChecking,
                modifier = Modifier.testTag("social_broken_btn"),
            ) {
                Icon(Icons.Filled.BrokenImage, contentDescription = null, modifier = Modifier.size(18.dp), tint = RoseError)
                Spacer(Modifier.width(4.dp))
                Text(if (isBn) "ভাঙা লিংক" else "Broken Link", color = RoseError)
            }
        }
    }
}
