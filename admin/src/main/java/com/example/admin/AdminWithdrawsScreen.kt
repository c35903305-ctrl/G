package com.example.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.widget.Toast
import kotlinx.coroutines.delay
import com.example.core.AppConstants
import com.example.data.model.WithdrawRequest
import com.example.data.model.WithdrawStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.ShadowDropdownSelector
import com.example.ui.components.WithdrawStatusBadge
import com.example.ui.theme.AmberGold
import com.example.ui.theme.RoseError

@Composable
internal fun AdminWithdrawsScreen(
    withdraws: List<WithdrawRequest>,
    isBusy: Boolean,
    onInspectUser: (String, String) -> Unit,
    onApprove: (WithdrawRequest, String) -> Unit,
    onRequestReject: (WithdrawRequest, String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val filterOptions = listOf("Pending", "Approved", "Rejected", "All")
    var selectedFilter by remember { mutableStateOf("Pending") }
    val pendingCount = remember(withdraws) { withdraws.count { it.status == WithdrawStatus.PENDING.name } }
    val approvedCount = remember(withdraws) { withdraws.count { it.status == WithdrawStatus.APPROVED.name } }
    val rejectedCount = remember(withdraws) { withdraws.count { it.status == WithdrawStatus.REJECTED.name } }

    val filtered = remember(withdraws, selectedFilter) {
        when (selectedFilter) {
            "Pending" -> withdraws.filter { it.status == WithdrawStatus.PENDING.name }
            "Approved" -> withdraws.filter { it.status == WithdrawStatus.APPROVED.name }
            "Rejected" -> withdraws.filter { it.status == WithdrawStatus.REJECTED.name }
            else -> withdraws
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "filter_bar") {
            ShadowDropdownSelector(
                label = "Filter Requests",
                items = filterOptions,
                selectedItem = selectedFilter,
                itemLabel = { opt ->
                    val count = when (opt) {
                        "Pending" -> pendingCount
                        "Approved" -> approvedCount
                        "Rejected" -> rejectedCount
                        else -> withdraws.size
                    }
                    "$opt ($count)"
                },
                onSelect = { selectedFilter = it },
                testTag = "admin_withdraw_filter_dropdown",
            )
        }
        if (filtered.isEmpty()) {
            item(key = "empty") { EmptyStateCard(Icons.Filled.AccountBalanceWallet, "No withdrawal requests here.") }
        } else {
            items(filtered, key = { it.id }, contentType = { "withdraw_card" }) { wd ->
                var note by remember(wd.id) { mutableStateOf("") }
                var copied by remember(wd.id) { mutableStateOf(false) }
                LaunchedEffect(copied) {
                    if (copied) {
                        delay(2000L)
                        copied = false
                    }
                }
                GlassCard(elevation = 6.dp, accentBorder = if (wd.status == WithdrawStatus.PENDING.name) AmberGold else null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
                            Text(wd.userName.ifBlank { "Player" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("${wd.method} • ${wd.network}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        WithdrawStatusBadge(wd.status)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f)) {
                            SummaryRow("Account / Wallet", wd.accountDetails)
                        }
                        if (wd.accountDetails.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(wd.accountDetails))
                                    copied = true
                                    Toast.makeText(context, "Payout address copied", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.testTag("admin_copy_payout_${wd.id}"),
                            ) {
                                Icon(
                                    imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                    contentDescription = if (copied) "Copied" else "Copy payout address",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                    SummaryRow("Payout Amount", friendlyWithdrawAmount(wd))
                    SummaryRow("Amount (Leaves)", AppConstants.formatCoins(wd.coins))
                    SummaryRow("Requested", AppConstants.formatDateFull(wd.createdAt?.toDate()))
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { onInspectUser(wd.userId, wd.userName.ifBlank { "User" }) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("View User Activity")
                    }
                    if (wd.status == WithdrawStatus.PENDING.name) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it.take(200) },
                            label = { Text("Note for user (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onApprove(wd, note) },
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_approve_wd_btn_${wd.id}"),
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Approve")
                            }
                            Button(
                                onClick = { onRequestReject(wd, note) },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_reject_wd_btn_${wd.id}"),
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reject")
                            }
                        }
                    } else if (wd.ownerNote.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text("Note: ${wd.ownerNote}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
