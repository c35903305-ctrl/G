package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AdNetworkType
import com.example.data.model.WithdrawStatus
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberLight
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.MintSoft
import kotlinx.coroutines.delay

@Composable
fun CoinPill(
    coins: Long,
    modifier: Modifier = Modifier,
    prefix: String = "",
) {
    Surface(
        modifier = modifier,
        color = AmberLight,
        shape = RoundedCornerShape(999.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.MonetizationOn,
                contentDescription = "কয়েন",
                tint = AmberGold,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "$prefix$coins",
                style = MaterialTheme.typography.labelMedium,
                color = AmberDeep,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun StatusBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun WithdrawStatusBadge(status: WithdrawStatus) {
    val (bg, fg) = when (status) {
        WithdrawStatus.PENDING -> AmberLight to AmberDeep
        WithdrawStatus.APPROVED -> MintSoft to EmeraldDeep
        WithdrawStatus.REJECTED -> MaterialTheme.colorScheme.errorContainer to ErrorCrimson
    }
    StatusBadge(text = status.label, containerColor = bg, contentColor = fg)
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Rewarded Ad Gate used ONLY for games/captcha/quiz/scratch/spin.
 * PR.SOCIAL social media tasks NEVER invoke this dialog (ad-free per owner requirement).
 */
@Composable
fun RewardedAdGateDialog(
    adNetwork: AdNetworkType,
    rewardCoins: Int,
    unitId: String,
    onCompleted: () -> Unit,
    onDismiss: () -> Unit,
) {
    val totalSeconds = 4
    var remaining by remember { mutableIntStateOf(totalSeconds) }
    val progress by animateFloatAsState(
        targetValue = (totalSeconds - remaining).toFloat() / totalSeconds.toFloat(),
        animationSpec = tween(450),
        label = "ad_progress",
    )

    LaunchedEffect(Unit) {
        while (remaining > 0) {
            delay(1000L)
            remaining -= 1
        }
    }

    val isReady = remaining == 0
    val isLiveConfigured = adNetwork != AdNetworkType.TEST && unitId.isNotBlank()

    Dialog(
        onDismissRequest = { if (isReady) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = isReady, dismissOnClickOutside = false),
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(if (isReady) MintSoft else AmberLight),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isReady) Icons.Rounded.Verified else Icons.Rounded.PlayCircle,
                        contentDescription = "Rewarded Ad",
                        tint = if (isReady) EmeraldDeep else AmberGold,
                        modifier = Modifier.size(36.dp),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = if (isReady) "রিওয়ার্ড প্রস্তুত!" else "রিওয়ার্ডেড অ্যাড চলছে...",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                StatusBadge(
                    text = if (isLiveConfigured) {
                        "${adNetwork.label} Adapter Ready"
                    } else {
                        "Safe Demo Mode • ${adNetwork.label}"
                    },
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (isReady) {
                        "ক্লেইম বাটনে ট্যাপ করলে +$rewardCoins কয়েন (প্রফিট মার্জিন সমন্বয়ের পর) আপনার ওয়ালেটে যোগ হবে।"
                    } else {
                        "অ্যাড শেষ হতে আরও $remaining সেকেন্ড অপেক্ষা করুন। জোর করে কোনো ক্লিক করার দরকার নেই।"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    color = if (isReady) EmeraldBright else AmberGold,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Spacer(Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("বাতিল")
                    }
                    Button(
                        onClick = onCompleted,
                        enabled = isReady,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("claim_ad_reward_button"),
                    ) {
                        Text(if (isReady) "কয়েন ক্লেইম করুন" else "অপেক্ষা ($remaining)")
                    }
                }
            }
        }
    }
}
