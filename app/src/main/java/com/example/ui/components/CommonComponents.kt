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
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.foundation.text.KeyboardOptions
import android.app.Activity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.CircularProgressIndicator
import com.example.core.AppConstants
import com.example.core.StartIoAdManager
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
    val glowEmerald = if (dark) Color(0xFF176B45).copy(alpha = 0.24f) else Color(0xFFDDF8E9).copy(alpha = 0.85f)
    val glowMint = if (dark) Color(0xFF45C58A).copy(alpha = 0.12f) else Color(0xFF8CE0B2).copy(alpha = 0.20f)
    val glowSoft = if (dark) Color(0xFF22392B).copy(alpha = 0.30f) else Color(0xFFEAF3ED).copy(alpha = 0.90f)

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
                    colors = listOf(glowMint, Color.Transparent),
                    center = Offset(980f, 520f),
                    radius = 740f,
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(glowSoft, Color.Transparent),
                    center = Offset(320f, 1800f),
                    radius = 900f,
                )
            ),
        content = {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
                content()
            }
        },
    )
}

/**
 * Elevated soft-shadow card with glass border & Light/Dark surface contrast.
 */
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

/**
 * Clean soft-surface input field with label ABOVE the box (eliminates floating placeholder background notches).
 */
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
    testTag: String = "dropdown_selector",
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    val dark = isAppDarkTheme()
    val shape = RoundedCornerShape(16.dp)
    val shadowTint = if (dark) Color.Black.copy(alpha = 0.45f) else Color(0xFF18211B).copy(alpha = 0.12f)
    val bgColor = if (dark) Color(0xFF232E28) else Color(0xFFF1F4EE)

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
                    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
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
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LeafTokenIcon(size = 18.dp)
            Spacer(Modifier.width(5.dp))
            Text(
                text = amount,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (dark) Color(0xFFB8F0D2) else Color(0xFF0E5A3E),
            )
        }
    }
}

@Composable
fun StatusChip(text: String, color: Color, modifier: Modifier = Modifier) {
    val dark = isAppDarkTheme()
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = color.copy(alpha = if (dark) 0.22f else 0.14f),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (dark) color.copy(alpha = 0.95f) else color,
        )
    }
}

@Composable
fun WithdrawStatusBadge(status: String) {
    val strings = LocalStrings.current
    val (label, color) = when (status) {
        WithdrawStatus.APPROVED.name -> (if (strings.isBengali) "অনুমোদিত" else "Approved") to ElectricEmerald
        WithdrawStatus.REJECTED.name -> (if (strings.isBengali) "প্রত্যাখ্যাত" else "Rejected") to RoseError
        else -> (if (strings.isBengali) "অপেক্ষমান" else "Pending") to AmberGold
    }
    StatusChip(text = label, color = color)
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
 * Displays Leaves balance with collapsed decimal suffix (e.g., "100.1...") in a muted/darker shade.
 * Tapping toggles showing the full exact decimal balance.
 */
@Composable
fun CollapsibleBalanceText(
    leaves: Double,
    style: TextStyle,
    mainColor: Color,
    decimalColor: Color,
    modifier: Modifier = Modifier,
    suffix: String = " Leaves",
    testTag: String = "balance_collapsible_text",
) {
    var expanded by remember { mutableStateOf(false) }
    val fullNum = AppConstants.formatLeaves(leaves)
    val dotIdx = fullNum.indexOf('.')
    val hasLongDecimal = dotIdx >= 0 && (fullNum.length - dotIdx - 1) > 1
    val annotated = remember(fullNum, expanded, mainColor, decimalColor, suffix, hasLongDecimal) {
        buildAnnotatedString {
            if (!expanded && hasLongDecimal) {
                val intPart = fullNum.substring(0, dotIdx)
                val firstDec = fullNum.substring(dotIdx, (dotIdx + 2).coerceAtMost(fullNum.length))
                withStyle(SpanStyle(color = mainColor, fontWeight = FontWeight.ExtraBold)) {
                    append(intPart)
                }
                withStyle(SpanStyle(color = decimalColor, fontWeight = FontWeight.Bold)) {
                    append("$firstDec…")
                }
            } else if (dotIdx >= 0) {
                val intPart = fullNum.substring(0, dotIdx)
                val decPart = fullNum.substring(dotIdx)
                withStyle(SpanStyle(color = mainColor, fontWeight = FontWeight.ExtraBold)) {
                    append(intPart)
                }
                withStyle(SpanStyle(color = decimalColor, fontWeight = FontWeight.Bold)) {
                    append(decPart)
                }
            } else {
                withStyle(SpanStyle(color = mainColor, fontWeight = FontWeight.ExtraBold)) {
                    append(fullNum)
                }
            }
            if (suffix.isNotEmpty()) {
                withStyle(SpanStyle(color = mainColor.copy(alpha = 0.88f), fontWeight = FontWeight.SemiBold)) {
                    append(suffix)
                }
            }
        }
    }
    Text(
        text = annotated,
        style = style,
        maxLines = if (expanded) 2 else 1,
        modifier = modifier
            .clickable { expanded = !expanded }
            .testTag(testTag),
    )
}

/**
 * Rewarded Ad Gate Dialog.
 * - When `adNetwork == "STARTIO"`, plays a real Start.io Rewarded Video (App ID 211422730).
 * - When `adNetwork == "TEST"`, runs the simulated 5-second countdown for Owner testing.
 * Calls `onAdCompleted` ONLY when the video finishes completely.
 */
@Composable
fun RewardedAdGateDialog(
    adNetwork: String,
    rewardPreviewCoins: Long,
    adAppId: String = StartIoAdManager.DEFAULT_APP_ID,
    onDismissCancelled: (reason: String?) -> Unit,
    onAdCompleted: () -> Unit,
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val useStartIo = adNetwork.equals(AdNetworkType.STARTIO.name, ignoreCase = true)

    if (useStartIo) {
        var loading by remember { mutableStateOf(true) }
        LaunchedEffect(Unit) {
            val activity = context as? Activity
            if (activity == null) {
                loading = false
                onDismissCancelled(if (strings.isBengali) "ভিডিও প্লে করা সম্ভব হয়নি।" else "Unable to open video ad.")
                return@LaunchedEffect
            }
            StartIoAdManager.showRewardedVideo(
                activity = activity,
                appIdOverride = adAppId,
                onCompleted = {
                    loading = false
                    onAdCompleted()
                },
                onCancelled = { reason ->
                    loading = false
                    onDismissCancelled(reason)
                },
            )
        }
        if (loading) {
            Dialog(
                onDismissRequest = { onDismissCancelled(null) },
                properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false),
            ) {
                GlassCard(cornerRadius = 24.dp, accentBorder = ElectricEmerald.copy(alpha = 0.5f)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(color = ElectricEmerald)
                        Text(
                            text = if (strings.isBengali) "ভিডিও অ্যাড লোড হচ্ছে..." else "Loading rewarded video...",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        TextButton(
                            onClick = { onDismissCancelled(null) },
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text(strings.cancel)
                        }
                    }
                }
            }
        }
        return
    }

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
        onDismissRequest = { if (remaining == 0) onAdCompleted() else onDismissCancelled(null) },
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
                        text = if (remaining > 0) "${strings.adGateTitle} ($remaining${strings.secUnit})" else "+${AppConstants.formatCoins(rewardPreviewCoins)}!",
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
                    onClick = { onDismissCancelled(null) },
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
fun BannedOverlay(
    whatsAppNumber: String = "",
    onSignOut: () -> Unit,
) {
    val strings = LocalStrings.current
    val context = androidx.compose.ui.platform.LocalContext.current
    AmbientGlassBackground {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            GlassCard(accentBorder = RoseError.copy(alpha = 0.6f), contentPadding = PaddingValues(28.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = RoseError, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(strings.bannedTitle, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(strings.bannedBody, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (whatsAppNumber.filter { it.isDigit() }.length >= 7) {
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = {
                                val digits = whatsAppNumber.filter { it.isDigit() }
                                val uri = android.net.Uri.parse("https://wa.me/$digits?text=${android.net.Uri.encode("Hello Leaf Rewards Support, my account is blocked.")}")
                                runCatching {
                                    context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = com.example.ui.theme.ElectricEmerald),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("banned_whatsapp_support_btn"),
                        ) {
                            Text(if (strings.isBengali) "হোয়াটসঅ্যাপ সাপোর্ট" else "WhatsApp Support")
                        }
                    }
                    Spacer(Modifier.height(12.dp))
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
    onNotificationClick: (NotificationItem) -> Unit,
    onMarkAllRead: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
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
                    Text(
                        text = strings.notificationsTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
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
                    modifier = Modifier.fillMaxWidth().height(380.dp),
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
                            onClick = { onNotificationClick(item) },
                        ) {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    catIcon,
                                    contentDescription = null,
                                    tint = if (!item.read) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp),
                                )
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
                                            color = MaterialTheme.colorScheme.onSurface,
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
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = AppConstants.formatDateTime(item.createdAt?.toDate()),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = strings.tapToOpen,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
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
