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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
    val glowEmerald = if (dark) Color(0xFF176B45).copy(alpha = 0.24f) else Color(0xFFDDF8E9).copy(alpha = 0.85f)
    val glowMint = if (dark) Color(0xFF45C58A).copy(alpha = 0.12f) else Color(0xFF8CE0B2).copy(alpha = 0.20f)
    val glowSoft = if (dark) Color(0xFF22392B).copy(alpha = 0.30f) else Color(0xFFEAF3ED).copy(alpha = 0.90f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .background(Brush.radialGradient(listOf(glowEmerald, Color.Transparent), Offset(180f, 160f), 820f))
            .background(Brush.radialGradient(listOf(glowMint, Color.Transparent), Offset(980f, 520f), 740f))
            .background(Brush.radialGradient(listOf(glowSoft, Color.Transparent), Offset(320f, 1800f), 900f)),
        content = content,
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    accentBorder: Color? = null,
    elevation: Dp = 8.dp,
    containerColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = isAppDarkTheme()
    val baseFill = containerColor ?: if (dark) Color(0xFF17271D) else Color(0xCCFFFFFF)
    val bottomTint = if (dark) Color(0xFF17271D) else Color(0xFFEDF7F0)
    val borderCol = accentBorder?.copy(alpha = if (dark) 0.55f else 0.45f)
        ?: if (dark) Color(0xFF2D4033) else Color(0xB8FFFFFF)
    val shadowTint = if (accentBorder != null) {
        accentBorder.copy(alpha = if (dark) 0.32f else 0.18f)
    } else if (dark) {
        Color.Black.copy(alpha = 0.50f)
    } else {
        Color(0x12103D2B)
    }
    val shape = RoundedCornerShape(cornerRadius)
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Box(
        modifier = modifier
            .shadow(
                elevation = if (dark) (elevation * 1.1f) else elevation,
                shape = shape,
                ambientColor = shadowTint,
                spotColor = shadowTint,
            )
            .clip(shape)
            .background(if (containerColor != null) Brush.verticalGradient(listOf(baseFill, baseFill)) else Brush.verticalGradient(listOf(baseFill, bottomTint)))
            .border(width = 1.dp, color = borderCol, shape = shape)
            .then(clickMod),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

@Composable
fun SoftTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    isError: Boolean = false,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    testTag: String? = null,
) {
    val dark = isAppDarkTheme()
    val shape = RoundedCornerShape(15.dp)
    val bgColor = if (dark) Color(0xFF22392B) else Color(0xFFEAF3ED)
    val focusBorder = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val idleBorder = if (isError) MaterialTheme.colorScheme.error.copy(alpha = 0.7f) else if (dark) Color(0xFF2D4033) else Color(0xFFE1ECE4)

    Column(modifier = modifier) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = if (placeholder.isNotBlank()) {
                {
                    Text(
                        text = placeholder,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    )
                }
            } else null,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            isError = isError,
            enabled = enabled,
            keyboardOptions = keyboardOptions,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            shape = shape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = bgColor,
                unfocusedContainerColor = bgColor,
                disabledContainerColor = bgColor.copy(alpha = 0.55f),
                errorContainerColor = bgColor,
                focusedBorderColor = focusBorder,
                unfocusedBorderColor = idleBorder,
                disabledBorderColor = Color.Transparent,
                errorBorderColor = MaterialTheme.colorScheme.error,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                disabledTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                cursorColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> ShadowDropdownSelector(
    label: String,
    items: List<T>,
    selectedItem: T,
    itemLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "admin_dropdown_selector",
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    val dark = isAppDarkTheme()
    val shape = RoundedCornerShape(16.dp)
    val bgColor = if (dark) Color(0xFF232E28) else Color(0xFFF1F4EE)
    val shadowTint = if (dark) Color.Black.copy(alpha = 0.45f) else Color(0xFF18211B).copy(alpha = 0.1f)

    Column(modifier = modifier.fillMaxWidth()) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
            )
        }
        ExposedDropdownMenuBox(
            expanded = expanded && enabled,
            onExpandedChange = { if (enabled) expanded = !expanded },
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedTextField(
                value = itemLabel(selectedItem),
                onValueChange = {},
                readOnly = true,
                enabled = enabled,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded && enabled) },
                shape = shape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = bgColor,
                    unfocusedContainerColor = bgColor,
                    disabledContainerColor = bgColor.copy(alpha = 0.6f),
                    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    unfocusedBorderColor = Color.Transparent,
                    disabledBorderColor = Color.Transparent,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .shadow(4.dp, shape, ambientColor = shadowTint, spotColor = shadowTint)
                    .testTag(testTag),
            )
            ExposedDropdownMenu(
                expanded = expanded && enabled,
                onDismissRequest = { expanded = false },
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                items.forEach { item ->
                    val isSelected = item == selectedItem
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = itemLabel(item),
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelect(item)
                        },
                    )
                }
            }
        }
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
fun LeafTokenIcon(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    contentDescription: String? = null,
) {
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.ic_leaf_token),
        contentDescription = contentDescription,
        modifier = modifier.size(size),
    )
}

@Composable
fun CoinPill(amount: String, modifier: Modifier = Modifier) {
    val dark = isAppDarkTheme()
    Surface(
        modifier = modifier,
        shape = CircleShape,
        shadowElevation = 2.dp,
        color = if (dark) Color(0xFF1A3327) else Color(0xFFEAF6EF),
    ) {
        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            LeafTokenIcon(size = 18.dp)
            Spacer(Modifier.width(5.dp))
            Text(amount, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (dark) Color(0xFFB8F0D2) else Color(0xFF0E5A3E))
        }
    }
}

@Composable
fun StatusChip(text: String, color: Color, modifier: Modifier = Modifier) {
    val dark = isAppDarkTheme()
    Surface(modifier = modifier, shape = CircleShape, color = color.copy(alpha = if (dark) 0.22f else 0.14f)) {
        Text(text, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
fun WithdrawStatusBadge(status: String) {
    val (label, color) = when (status) {
        WithdrawStatus.APPROVED.name -> "Approved" to ElectricEmerald
        WithdrawStatus.REJECTED.name -> "Rejected" to RoseError
        else -> "Pending" to AmberGold
    }
    StatusChip(text = label, color = color)
}

@Composable
fun TicketStatusBadge(status: String) {
    val (label, color) = when (status) {
        TicketStatus.REPLIED.name -> "Replied" to ElectricEmerald
        TicketStatus.CLOSED.name -> "Closed" to MaterialTheme.colorScheme.onSurfaceVariant
        else -> "Open" to CyberCyan
    }
    StatusChip(text = label, color = color)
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
