package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.AppConstants
import com.example.core.LocalStrings
import com.example.data.model.SupportTicket
import com.example.data.model.TicketCategory
import com.example.data.model.TicketStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TicketStatusBadge
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.viewmodel.MainUiState

@Composable
fun SupportScreen(
    state: MainUiState,
    onRefreshTickets: () -> Unit,
    onCreateTicket: (TicketCategory, String, String, () -> Unit) -> Unit,
    onOpenTicket: (String) -> Unit,
    onReplyTicket: (SupportTicket, String, () -> Unit) -> Unit,
) {
    val strings = LocalStrings.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var activeTicket by remember { mutableStateOf<SupportTicket?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = strings.supportTitle,
                subtitle = strings.supportSubtitle,
                trailing = {
                    Row {
                        IconButton(onClick = onRefreshTickets, modifier = Modifier.testTag("support_refresh_btn")) {
                            Icon(Icons.Filled.Refresh, contentDescription = strings.refresh)
                        }
                    }
                },
            )
        }

        item {
            Button(
                onClick = { showCreateDialog = true },
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("new_ticket_btn"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.newTicket)
            }
        }

        item {
            SectionHeader(title = strings.myTickets)
        }

        if (state.isLoadingTickets) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        } else if (state.tickets.isEmpty()) {
            item {
                EmptyStateCard(Icons.Filled.SupportAgent, strings.noTicketsYet)
            }
        } else {
            items(state.tickets, key = { it.id }) { ticket ->
                GlassCard(
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(14.dp),
                    onClick = {
                        activeTicket = ticket
                        onOpenTicket(ticket.id)
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = ticket.subject,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(8.dp))
                        TicketStatusBadge(ticket.status)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = ticket.lastMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = ticket.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberCyan,
                        )
                        Text(
                            text = AppConstants.formatDateTime(ticket.updatedAt?.toDate() ?: ticket.createdAt?.toDate()),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showCreateDialog) {
        CreateTicketDialog(
            isBusy = state.isBusy,
            onDismiss = { showCreateDialog = false },
            onSubmit = { cat, subject, msg ->
                onCreateTicket(cat, subject, msg) { showCreateDialog = false }
            },
        )
    }

    activeTicket?.let { ticket ->
        TicketThreadDialog(
            ticket = state.tickets.firstOrNull { it.id == ticket.id } ?: ticket,
            messages = state.activeTicketMessages,
            isLoading = state.isLoadingMessages,
            isBusy = state.isBusy,
            onRefresh = { onOpenTicket(ticket.id) },
            onSendReply = { body, onSent -> onReplyTicket(ticket, body, onSent) },
            onDismiss = { activeTicket = null },
        )
    }
}

@Composable
private fun CreateTicketDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (TicketCategory, String, String) -> Unit,
) {
    val strings = LocalStrings.current
    var category by remember { mutableStateOf(TicketCategory.WITHDRAW) }
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        GlassCard(
            cornerRadius = 24.dp,
            modifier = Modifier.fillMaxWidth().padding(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(strings.newTicket, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = strings.close)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(strings.ticketCategory, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TicketCategory.entries) { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(if (strings.isBengali) cat.labelBn else cat.labelEn) },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it.take(120) },
                label = { Text(strings.ticketSubject) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("ticket_subject_input"),
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = message,
                onValueChange = { message = it.take(800) },
                label = { Text(strings.ticketMessage) },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth().testTag("ticket_message_input"),
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { onSubmit(category, subject.trim(), message.trim()) },
                enabled = !isBusy && subject.trim().length >= 2 && message.trim().isNotEmpty(),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ticket_submit_btn"),
            ) {
                Text(strings.createTicketBtn)
            }
        }
    }
}

@Composable
private fun TicketThreadDialog(
    ticket: SupportTicket,
    messages: List<com.example.data.model.TicketMessage>,
    isLoading: Boolean,
    isBusy: Boolean,
    onRefresh: () -> Unit,
    onSendReply: (String, () -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    var replyText by remember { mutableStateOf("") }
    val isClosed = ticket.status == TicketStatus.CLOSED.name

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        GlassCard(
            cornerRadius = 24.dp,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(ticket.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TicketStatusBadge(ticket.status)
                }
                Row {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Filled.Refresh, contentDescription = strings.refresh)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = strings.close)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (isLoading) {
                Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(messages, key = { it.id }) { msg ->
                        val isAdmin = msg.senderRole == "ADMIN"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isAdmin) Arrangement.Start else Arrangement.End,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isAdmin) ElectricEmerald.copy(alpha = 0.18f) else CyberCyan.copy(alpha = 0.2f),
                                modifier = Modifier.fillMaxWidth(0.85f),
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = if (isAdmin) "Admin" else msg.senderName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAdmin) ElectricEmerald else CyberCyan,
                                    )
                                    Text(msg.body, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = AppConstants.formatDateTime(msg.createdAt?.toDate()),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (!isClosed) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it.take(800) },
                        placeholder = { Text(strings.replyPlaceholder) },
                        modifier = Modifier.weight(1f).testTag("ticket_reply_input"),
                        maxLines = 3,
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (replyText.trim().isNotEmpty()) {
                                onSendReply(replyText.trim()) { replyText = "" }
                            }
                        },
                        enabled = !isBusy && replyText.trim().isNotEmpty(),
                        modifier = Modifier.testTag("ticket_reply_send_btn"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.sendReply, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
