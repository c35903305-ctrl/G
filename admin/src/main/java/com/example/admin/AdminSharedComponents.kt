package com.example.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.AppConstants
import com.example.data.model.NotificationCategory
import com.example.data.model.TaskLog
import com.example.data.model.TaskType
import com.example.data.model.UserProfile
import com.example.data.model.WithdrawRequest
import com.example.ui.components.CoinPill
import com.example.ui.components.GlassCard
import com.example.ui.components.LeafTokenIcon
import com.example.ui.components.ShadowDropdownSelector
import com.example.ui.components.SoftTextField
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import java.util.Locale

internal val adminSendableCategories = listOf(
    NotificationCategory.UPDATE,
    NotificationCategory.GENERAL,
    NotificationCategory.WITHDRAW,
    NotificationCategory.SUPPORT,
)

internal fun friendlyTaskName(raw: String): String = when (raw) {
    TaskType.CAPTCHA.name -> "Captcha Challenge"
    TaskType.QUIZ.name -> "Math Quiz"
    TaskType.SCRATCH.name -> "Scratch Card"
    TaskType.CHECK_IN.name -> "Daily Check-In"
    TaskType.SPIN.name -> "Spin Bonus"
    "OFFERWALL" -> "Offerwall.gg"
    "SOCIAL" -> "PR.Social (Instagram)"
    else -> raw.replace("_", " ").lowercase(Locale.US).replaceFirstChar { it.uppercase() }
}

internal fun friendlyWithdrawAmount(wd: WithdrawRequest): String {
    return if (wd.currency.equals("BDT", ignoreCase = true)) {
        "৳${String.format(Locale.US, "%,.2f", wd.fiatAmount)}"
    } else {
        "${String.format(Locale.US, "%.4f", wd.fiatAmount)} ${wd.currency}"
    }
}

@Composable
internal fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
internal fun DirectNotifyDialog(
    user: UserProfile,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSend: (String, String, NotificationCategory) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(NotificationCategory.GENERAL) }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(elevation = 12.dp) {
            Text("Notify ${user.displayName.ifBlank { "User" }}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            ShadowDropdownSelector(
                label = "Category",
                items = adminSendableCategories,
                selectedItem = category,
                itemLabel = { it.labelEn },
                onSelect = { category = it },
                testTag = "admin_direct_category_dropdown",
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = title, onValueChange = { title = it.take(100) }, label = { Text("Title") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = body, onValueChange = { body = it.take(600) }, label = { Text("Message") }, minLines = 3, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { onSend(title, body, category) },
                enabled = !isBusy && title.isNotBlank() && body.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) { Text("Send Notification") }
        }
    }
}

@Composable
internal fun RejectWithdrawDialog(
    request: WithdrawRequest,
    initialNote: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmReject: (refund: Boolean, note: String) -> Unit,
) {
    var refundLeaves by remember(request.id) { mutableStateOf(true) }
    var note by remember(request.id) { mutableStateOf(initialNote) }
    val dark = isAppDarkTheme()
    val leavesFmt = AppConstants.formatCoins(request.coins)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        GlassCard(
            elevation = 12.dp,
            accentBorder = RoseError,
            modifier = Modifier.fillMaxWidth().padding(18.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Reject Withdrawal", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            text = "${request.userName.ifBlank { "Player" }} • ${request.method} • $leavesFmt",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (refundLeaves) ElectricEmerald.copy(alpha = if (dark) 0.18f else 0.10f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(if (refundLeaves) 1.5.dp else 1.dp, if (refundLeaves) ElectricEmerald else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { refundLeaves = true }.testTag("admin_reject_option_refund"),
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = refundLeaves, onClick = { refundLeaves = true }, colors = RadioButtonDefaults.colors(selectedColor = ElectricEmerald))
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Refund Balance to User", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Return $leavesFmt back to the user's wallet balance.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (!refundLeaves) RoseError.copy(alpha = if (dark) 0.20f else 0.10f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(if (!refundLeaves) 1.5.dp else 1.dp, if (!refundLeaves) RoseError else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { refundLeaves = false }.testTag("admin_reject_option_discard"),
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = !refundLeaves, onClick = { refundLeaves = false }, colors = RadioButtonDefaults.colors(selectedColor = RoseError))
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = RoseError, modifier = Modifier.size(16.dp))
                                Text("Reject & Discard (No Refund)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RoseError)
                            }
                            Text("Permanently cancel without returning $leavesFmt.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(240) },
                    label = { Text("Reason / note for user (optional)") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_reject_reason_input"),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) { Text("Cancel") }
                    Button(
                        onClick = { onConfirmReject(refundLeaves, note) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = if (refundLeaves) AmberGold else RoseError),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("admin_confirm_reject_btn"),
                    ) {
                        Text(
                            text = if (refundLeaves) "Reject & Refund" else "Reject (Discard)",
                            maxLines = 1,
                            color = if (refundLeaves) Color(0xFF1F1600) else Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun BalanceAdjustmentDialog(
    user: UserProfile,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, isAdd: Boolean, reason: String) -> Unit,
    coinsPerUsd: Long = AppConstants.DEFAULT_COINS_PER_USD,
) {
    var isAdd by remember(user.id) { mutableStateOf(true) }
    var amountStr by remember(user.id) { mutableStateOf("") }
    var reason by remember(user.id) { mutableStateOf("") }
    val dark = isAppDarkTheme()

    val enteredUsd = amountStr.toDoubleOrNull() ?: 0.0
    val safeRate = if (coinsPerUsd > 0L) coinsPerUsd.toDouble() else AppConstants.DEFAULT_COINS_PER_USD.toDouble()
    val amountUnits = com.example.core.ProfitCalculator.round6(enteredUsd * safeRate)
    val projectedBalance = com.example.core.ProfitCalculator.round6(if (isAdd) user.coins + amountUnits else user.coins - amountUnits)
    val canSubmit = !isBusy && amountUnits > 0.0 && projectedBalance >= 0.0 && projectedBalance <= 100_000_000.0
    val quickUsdAmounts = listOf("0.05", "0.10", "0.50", "1.00")

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        GlassCard(
            elevation = 12.dp,
            accentBorder = if (isAdd) ElectricEmerald else RoseError,
            modifier = Modifier.fillMaxWidth().padding(18.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Balance Adjustment", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text("${user.displayName.ifBlank { "Player" }} • ${user.email}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
                }

                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Current Balance", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LeafTokenIcon(size = 20.dp)
                            Text(AppConstants.formatCoins(user.coins, coinsPerUsd), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isAdd) ElectricEmerald else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp)).clickable { isAdd = true }.testTag("admin_adjust_mode_add"),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = if (isAdd) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add USD", fontWeight = FontWeight.Bold, color = if (isAdd) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (!isAdd) RoseError else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp)).clickable { isAdd = false }.testTag("admin_adjust_mode_deduct"),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(Icons.Filled.Remove, contentDescription = null, tint = if (!isAdd) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Deduct USD", fontWeight = FontWeight.Bold, color = if (!isAdd) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                SoftTextField(
                    value = amountStr,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() || it == '.' }
                        val parts = cleaned.split('.')
                        amountStr = if (parts.size <= 2) {
                            if (parts.size == 2) "${parts[0].take(6)}.${parts[1].take(3)}" else cleaned.take(6)
                        } else amountStr
                    },
                    label = if (isAdd) "Amount to Add (USD, e.g. 0.050)" else "Amount to Deduct (USD, e.g. 0.050)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    testTag = "admin_adjust_amount_input",
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickUsdAmounts.forEach { preset ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isAdd) ElectricEmerald.copy(alpha = if (dark) 0.2f else 0.12f) else RoseError.copy(alpha = if (dark) 0.2f else 0.12f),
                            modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(10.dp)).clickable { amountStr = preset },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${if (isAdd) "+" else "-"}$$preset",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAdd) (if (dark) Color(0xFF7FE0B6) else ElectricEmerald) else RoseError,
                                )
                            }
                        }
                    }
                }

                if (amountUnits > 0.0) {
                    val invalid = projectedBalance < 0.0
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (invalid) RoseError.copy(alpha = 0.14f) else if (isAdd) ElectricEmerald.copy(alpha = 0.12f) else AmberGold.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (invalid) "Insufficient balance! User only has ${AppConstants.formatCoins(user.coins, coinsPerUsd)}."
                            else "New Balance Preview: ${AppConstants.formatCoins(user.coins, coinsPerUsd)} → ${AppConstants.formatCoins(projectedBalance, coinsPerUsd)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (invalid) RoseError else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(240) },
                    label = { Text("Reason (sent in user notification)") },
                    placeholder = { Text(if (isAdd) "e.g. Referral bonus / reward correction" else "e.g. Duplicate claim correction") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_adjust_reason_input"),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) { Text("Cancel") }
                    Button(
                        onClick = { onConfirm(amountUnits, isAdd, reason) },
                        enabled = canSubmit,
                        colors = ButtonDefaults.buttonColors(containerColor = if (isAdd) ElectricEmerald else RoseError),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("admin_adjust_confirm_btn"),
                    ) {
                        Text(if (isAdd) "Add & Notify" else "Deduct & Notify", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
internal fun InspectUserLogsDialog(
    userName: String,
    logs: List<TaskLog>,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        GlassCard(elevation = 12.dp) {
            Text("Recent Activity • $userName", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            if (logs.isEmpty()) {
                Text("No recent task activity found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(logs, key = { it.id }) { log ->
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(friendlyTaskName(log.taskType), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                    Text(AppConstants.formatDateTime(log.createdAt?.toDate()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                CoinPill("+${AppConstants.formatCoins(log.userCoins)}")
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Close") }
        }
    }
}
