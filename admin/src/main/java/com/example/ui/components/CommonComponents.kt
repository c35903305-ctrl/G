package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.core.AppConstants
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

@Composable
fun isAppDarkTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.4f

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
            .background(Brush.radialGradient(listOf(glowEmerald, Color.Transparent), Offset(180f, 160f), 820f))
            .background(Brush.radialGradient(listOf(glowGold, Color.Transparent), Offset(980f, 520f), 740f))
            .background(Brush.radialGradient(listOf(glowPlatinum, Color.Transparent), Offset(320f, 1800f), 900f)),
        content = content,
    )
}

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
            .background(Brush.verticalGradient(listOf(sheen, Color.Transparent)))
            .border(BorderStroke(1.dp, borderColor), shape)
            .then(clickMod),
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun SectionHeader(title: String, subtitle: String? = null, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(amount, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (isAppDarkTheme()) AmberGold else Color(0xFF7D5D28))
        }
    }
}

@Composable
fun StatusChip(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = CircleShape, color = color.copy(alpha = 0.16f), border = BorderStroke(1.dp, color.copy(alpha = 0.45f))) {
        Text(text, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = color)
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
    val color = when (status) {
        TicketStatus.REPLIED.name -> ElectricEmerald
        TicketStatus.CLOSED.name -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> CyberCyan
    }
    StatusChip(text = status, color = color)
}

@Composable
fun EmptyStateCard(icon: ImageVector, message: String, modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
            Spacer(Modifier.height(8.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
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
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Owner Alerts", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                if (notifications.any { !it.read }) {
                    TextButton(onClick = onMarkAllRead, modifier = Modifier.height(48.dp).testTag("notif_mark_all_btn")) {
                        Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Mark all read")
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (notifications.isEmpty()) {
                EmptyStateCard(Icons.Filled.Notifications, "No alerts yet.")
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().height(360.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(notifications, key = { it.id }) { item ->
                        val catIcon = when (item.category) {
                            NotificationCategory.WITHDRAW.name -> Icons.Filled.AccountBalanceWallet
                            NotificationCategory.SUPPORT.name -> Icons.Filled.SupportAgent
                            NotificationCategory.SECURITY.name -> Icons.Filled.Security
                            NotificationCategory.UPDATE.name -> Icons.Filled.SystemUpdate
                            else -> Icons.Filled.Campaign
                        }
                        val accent = if (!item.read) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        GlassCard(cornerRadius = 16.dp, contentPadding = PaddingValues(14.dp), accentBorder = accent.copy(alpha = if (!item.read) 0.7f else 0.35f), onClick = { onMarkRead(item) }) {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(catIcon, contentDescription = null, tint = if (!item.read) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = if (!item.read) FontWeight.Bold else FontWeight.Medium)
                                    Spacer(Modifier.height(4.dp))
                                    Text(item.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(4.dp))
                                    Text(AppConstants.formatDateTime(item.createdAt?.toDate()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
