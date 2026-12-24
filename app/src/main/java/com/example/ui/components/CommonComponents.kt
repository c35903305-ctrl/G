package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.AppConstants
import com.example.core.LocalStrings
import com.example.core.SecurityReport
import com.example.data.model.AdNetworkType
import com.example.data.model.NotificationCategory
import com.example.data.model.NotificationItem
import com.example.data.model.TicketStatus
import com.example.data.model.WithdrawStatus
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.GlassDarkBorder
import com.example.ui.theme.GlassDarkFill
import com.example.ui.theme.GlassDarkHighlight
import com.example.ui.theme.GlassLightBorder
import com.example.ui.theme.GlassLightFill
import com.example.ui.theme.GlassLightHighlight
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoyalIndigo
import kotlinx.coroutines.delay

@Composable
fun isAppDarkTheme(): Boolean {
    return MaterialTheme.colorScheme.background.luminance() < 0.4f
}

/**
 * Ambient multi-glow backdrop behind screens for a rich glossy/glassy modern look.
 */
@Composable
fun AmbientGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = isAppDarkTheme()
    val bgColor = MaterialTheme.colorScheme.background
    val glowEmerald = if (dark) Color(0xFF176B4D).copy(alpha = 0.24f) else Color(0xFFE3F0E7).copy(alpha = 0.85f)
    val glowGold = if (dark) Color(0xFFC5A46D).copy(alpha = 0.14f) else Color(0xFFC5A46D).copy(alpha = 0.16f)
    val glowPlatinum = if (dark) Color(0xFF28332D).copy(alpha = 0.25f) else Color(0xFFEEF1EB).copy(alpha = 0.9f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .background(
                Brush.radialGradient(
                    colors = listOf(glowEmerald, Color.Transparent),
                    center = Offset(180f, 160f),
                    radius = 820f,
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(glowGold, Color.Transparent),
                    center = Offset(980f, 520f),
                    radius = 740f,
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(glowPlatinum, Color.Transparent),
                    center = Offset(320f, 1800f),
                    radius = 900f,
                )
            ),
        content = content,
    )
}

/**
 * Translucent glossy glass container with top sheen highlight and glowing hairline border.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    accentBorder: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = isAppDarkTheme()
    val fill = if (dark) GlassDarkFill else GlassLightFill
    val sheen = if (dark) GlassDarkHighlight else GlassLightHighlight
    val borderColor = accentBorder ?: if (dark) GlassDarkBorder else GlassLightBorder
    val shape = RoundedCornerShape(cornerRadius)

    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Box(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .background(
                Brush.verticalGradient(
                    colors = listOf(sheen, Color.Transparent),
                )
            )
            .border(BorderStroke(1.dp, borderColor), shape)
            .then(clickMod),
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun CoinPill(amount: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = AmberGold.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.MonetizationOn,
                contentDescription = null,
                tint = AmberGold,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = amount,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (isAppDarkTheme()) AmberGold else Color(0xFF92400E),
            )
        }
    }
}

@Composable
fun StatusChip(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
        )
    }
}

@Composable
fun WithdrawStatusBadge(status: String) {
    val color = when (status) {
        WithdrawStatus.APPROVED.name -> ElectricEmerald
        WithdrawStatus.REJECTED.name -> RoseError
        else -> AmberGold
    }
    StatusChip(text = status, color = color)
}

@Composable
fun TicketStatusBadge(status: String) {
    val strings = LocalStrings.current
    val (label, color) = when (status) {
        TicketStatus.REPLIED.name -> strings.statusReplied to ElectricEmerald
        TicketStatus.CLOSED.name -> strings.statusClosed to MaterialTheme.colorScheme.onSurfaceVariant
        else -> strings.statusOpen to CyberCyan
    }
    StatusChip(text = label, color = color)
}

@Composable
fun EmptyStateCard(icon: ImageVector, message: String, modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Rewarded Ad Gate Dialog. Calls `onAdFinished` ONLY when ad countdown completes or user closes after ad ends,
 * guaranteeing that post-ad cooldown starts immediately after every ad playback.
 */
@Composable
fun RewardedAdGateDialog(
    adNetwork: String,
    rewardPreviewCoins: Long,
    onDismissCancelled: () -> Unit,
    onAdCompleted: () -> Unit,
) {
    val strings = LocalStrings.current
    val totalSeconds = 5
    var remaining by remember { mutableIntStateOf(totalSeconds) }
    val networkLabel = AdNetworkType.entries.firstOrNull { it.name == adNetwork }?.label ?: "Test Mode"

    LaunchedEffect(Unit) {
        while (remaining > 0) {
            delay(1000L)
            remaining -= 1
        }
    }

    Dialog(
        onDismissRequest = { if (remaining == 0) onAdCompleted() else onDismissCancelled() },
        properties = DialogProperties(dismissOnBackPress = remaining == 0, dismissOnClickOutside = false),
    ) {
        GlassCard(cornerRadius = 26.dp, accentBorder = ElectricEmerald.copy(alpha = 0.55f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                StatusChip(text = networkLabel, color = CyberCyan)
                if (remaining == 0) {
                    IconButton(
                        onClick = onAdCompleted,
                        modifier = Modifier.testTag("ad_gate_close_btn"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = strings.close)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF064E3B), Color(0xFF0C4A6E), Color(0xFF312E81)),
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (remaining > 0) Icons.Filled.PlayCircle else Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(48.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (remaining > 0) "${strings.adGateTitle} ($remaining${strings.secUnit})" else "+$rewardPreviewCoins ${strings.coinsLabel}!",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { (totalSeconds - remaining).toFloat() / totalSeconds.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = ElectricEmerald,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = strings.adGateSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onAdCompleted,
                enabled = remaining == 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("ad_gate_claim_btn"),
            ) {
                Text(if (remaining > 0) "${remaining}s..." else strings.claimRewardBtn)
            }
            if (remaining > 0) {
                TextButton(
                    onClick = onDismissCancelled,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(strings.cancel)
                }
            }
        }
    }
}

@Composable
fun MaintenanceOverlay(message: String, onRetry: () -> Unit) {
    val strings = LocalStrings.current
    AmbientGlassBackground {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            GlassCard(accentBorder = AmberGold.copy(alpha = 0.6f), contentPadding = PaddingValues(28.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(AmberGold.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Build, contentDescription = null, tint = AmberGold, modifier = Modifier.size(36.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = strings.maintenanceTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = message.ifBlank { "Servers are under scheduled maintenance." },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = onRetry,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("maintenance_retry_btn"),
                    ) {
                        Text(strings.retry)
                    }
                }
            }
        }
    }
}

@Composable
fun ForceUpdateOverlay(latestVersionName: String, message: String, onUpdateClick: () -> Unit) {
    val strings = LocalStrings.current
    AmbientGlassBackground {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            GlassCard(accentBorder = CyberCyan.copy(alpha = 0.6f), contentPadding = PaddingValues(28.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(CyberCyan.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(36.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(strings.updateRequiredTitle, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    StatusChip(text = "v$latestVersionName", color = CyberCyan)
                    Spacer(Modifier.height(10.dp))
                    Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = onUpdateClick,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("force_update_btn"),
                    ) {
                        Text(strings.updateNowBtn)
                    }
                }
            }
        }
    }
}

@Composable
fun SecurityBlockOverlay(report: SecurityReport, onRecheck: () -> Unit) {
    val strings = LocalStrings.current
    AmbientGlassBackground {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            GlassCard(accentBorder = RoseError.copy(alpha = 0.6f), contentPadding = PaddingValues(26.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(RoseError.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = RoseError, modifier = Modifier.size(36.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(strings.securityBlockTitle, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    report.issues.filter { it.blocking }.forEach { issue ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(RoseError.copy(alpha = 0.12f))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = RoseError, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (strings.isBengali) issue.titleBn else issue.titleEn,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = onRecheck,
                        colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("security_recheck_btn"),
                    ) {
                        Text(strings.recheckSecurity)
                    }
                }
            }
        }
    }
}

@Composable
fun BannedOverlay(onSignOut: () -> Unit) {
    val strings = LocalStrings.current
    AmbientGlassBackground {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            GlassCard(accentBorder = RoseError.copy(alpha = 0.6f), contentPadding = PaddingValues(28.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = RoseError, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(strings.bannedTitle, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(strings.bannedBody, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(20.dp))
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text(strings.signOut)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsSheet(
    notifications: List<NotificationItem>,
    onMarkRead: (NotificationItem) -> Unit,
    onMarkAllRead: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.notificationsTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                if (notifications.any { !it.read }) {
                    TextButton(onClick = onMarkAllRead, modifier = Modifier.height(48.dp).testTag("notif_mark_all_btn")) {
                        Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.markAllRead)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (notifications.isEmpty()) {
                EmptyStateCard(Icons.Filled.Notifications, strings.noNotifications)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(notifications, key = { (if (it.globalSource) "g_" else "u_") + it.id }) { item ->
                        val catIcon = when (item.category) {
                            NotificationCategory.WITHDRAW.name -> Icons.Filled.AccountBalanceWallet
                            NotificationCategory.SUPPORT.name -> Icons.Filled.SupportAgent
                            NotificationCategory.SECURITY.name -> Icons.Filled.Security
                            NotificationCategory.UPDATE.name -> Icons.Filled.SystemUpdate
                            else -> Icons.Filled.Campaign
                        }
                        val accent = if (!item.read) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        GlassCard(
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(14.dp),
                            accentBorder = accent.copy(alpha = if (!item.read) 0.7f else 0.35f),
                            onClick = { onMarkRead(item) },
                        ) {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(catIcon, contentDescription = null, tint = if (!item.read) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = if (!item.read) FontWeight.Bold else FontWeight.Medium,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (item.globalSource) {
                                            Spacer(Modifier.width(6.dp))
                                            StatusChip(text = strings.globalBadge, color = CyberCyan)
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = item.body,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = AppConstants.formatDateTime(item.createdAt?.toDate()),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
