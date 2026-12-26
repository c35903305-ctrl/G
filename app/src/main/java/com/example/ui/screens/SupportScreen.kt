package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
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
import com.example.data.model.TicketMessage
import com.example.data.model.TicketStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShadowDropdownSelector
import com.example.ui.components.SoftTextField
import com.example.ui.components.SupportShimmerList
import com.example.ui.components.TicketStatusBadge
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.viewmodel.MainUiState

@Composable
fun SupportScreen(
    state: MainUiState,
    initialTicketId: String? = null,
    onClearInitialTicketId: () -> Unit = {},
    onRefreshTickets: () -> Unit,
    onCreateTicket: (TicketCategory, String, String, () -> Unit) -> Unit,
    onOpenTicket: (String) -> Unit,
    onReplyTicket: (SupportTicket, String, () -> Unit) -> Unit,
    onCloseTicket: (SupportTicket, () -> Unit) -> Unit,
) {
    val strings = LocalStrings.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var activeTicketId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialTicketId, state.tickets) {
        val targetId = initialTicketId ?: return@LaunchedEffect
        val match = state.tickets.firstOrNull { it.id == targetId }
        if (match != null) {
            activeTicketId = match.id
            onOpenTicket(match.id)
            onClearInitialTicketId()
        }
    }

    val activeTicket = activeTicketId?.let { id -> state.tickets.firstOrNull { it.id == id } }

    if (activeTicket != null) {
        BackHandler { activeTicketId = null }
        TicketChatboxScreen(
            ticket = activeTicket,
            messages = state.activeTicketMessages,
            isLoading = state.isLoadingMessages,
            isBusy = state.isBusy,
            onBack = { activeTicketId = null },
            onRefresh = { onOpenTicket(activeTicket.id) },
            onSendReply = { body, onSent -> onReplyTicket(activeTicket, body, onSent) },
            onCloseTicket = {
                onCloseTicket(activeTicket) { activeTicketId = null }
            },
        )
        return
    }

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
                    IconButton(onClick = onRefreshTickets, modifier = Modifier.testTag("support_refresh_btn")) {
                        Icon(Icons.Filled.Refresh, contentDescription = strings.refresh)
                    }
                },
            )
        }

        item {
            val openTicket = state.tickets.firstOrNull {
                it.status == TicketStatus.OPEN.name || it.status == TicketStatus.REPLIED.name
            }
            if (openTicket != null) {
                GlassCard(
                    accentBorder = AmberGold,
                    elevation = 7.dp,
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Text(
                        text = strings.activeTicketExists,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            activeTicketId = openTicket.id
                            onOpenTicket(openTicket.id)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_active_ticket_btn"),
                    ) {
                        Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.openActiveTicket)
                    }
                }
            } else {
                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("new_ticket_btn"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.newTicket)
                }
            }
        }

        item {
            SectionHeader(title = strings.myTickets)
        }

        if (state.isLoadingTickets) {
            item {
                SupportShimmerList()
            }
        } else if (state.tickets.isEmpty()) {
            item {
                EmptyStateCard(Icons.Filled.SupportAgent, strings.noTicketsYet)
            }
        } else {
            items(state.tickets, key = { it.id }) { ticket ->
                val catObj = TicketCategory.entries.firstOrNull { it.name == ticket.category }
                val catLabel = catObj?.let { if (strings.isBengali) it.labelBn else it.labelEn } ?: ticket.category
                GlassCard(
                    cornerRadius = 18.dp,
                    elevation = 6.dp,
                    contentPadding = PaddingValues(14.dp),
                    onClick = {
                        activeTicketId = ticket.id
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
                            color = MaterialTheme.colorScheme.onSurface,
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
                            text = catLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberCyan,
                            fontWeight = FontWeight.SemiBold,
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
}

@Composable
private fun TicketChatboxScreen(
    ticket: SupportTicket,
    messages: List<TicketMessage>,
    isLoading: Boolean,
    isBusy: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSendReply: (String, () -> Unit) -> Unit,
    onCloseTicket: () -> Unit,
) {
    val strings = LocalStrings.current
    val dark = isAppDarkTheme()
    var replyText by remember { mutableStateOf("") }
    var showCloseConfirm by remember { mutableStateOf(false) }
    val isClosed = ticket.status == TicketStatus.CLOSED.name
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    if (showCloseConfirm) {
        AlertDialog(
            onDismissRequest = { showCloseConfirm = false },
            title = {
                Text(if (strings.isBengali) "টিকিট ক্লোজ করবেন?" else "Close Ticket?")
            },
            text = {
                Text(
                    if (strings.isBengali) {
                        "আপনি কি নিশ্চিত যে এই সাপোর্ট টিকিটটি ক্লোজ করতে চান?"
                    } else {
                        "Are you sure you want to close this support ticket? You won't be able to send more replies unless an admin reopens it."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCloseConfirm = false
                        onCloseTicket()
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("ticket_close_confirm_btn"),
                ) {
                    Text(if (strings.isBengali) "ক্লোজ করুন" else "Close Ticket")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCloseConfirm = false }) {
                    Text(if (strings.isBengali) "বাতিল" else "Cancel")
                }
            },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        // Chatbox Top Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("chatbox_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ticket.subject,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    TicketStatusBadge(ticket.status)
                }
                if (!isClosed) {
                    OutlinedButton(
                        onClick = { showCloseConfirm = true },
                        enabled = !isBusy,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp).testTag("user_ticket_close_btn"),
                    ) {
                        Text(
                            text = if (strings.isBengali) "ক্লোজ" else "Close",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                IconButton(onClick = onRefresh, modifier = Modifier.testTag("chatbox_refresh_btn")) {
                    Icon(Icons.Filled.Refresh, contentDescription = strings.refresh)
                }
            }
        }

        // Scrollable Message History
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(messages, key = { it.id }) { msg ->
                        val isAdmin = msg.senderRole == "ADMIN"
                        val bubbleColor = if (isAdmin) {
                            MaterialTheme.colorScheme.surface
                        } else {
                            if (dark) Color(0xFF15382B) else Color(0xFF176B4D)
                        }
                        val textColor = if (isAdmin) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            Color.White
                        }
                        val metaColor = if (isAdmin) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            Color.White.copy(alpha = 0.78f)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isAdmin) Arrangement.Start else Arrangement.End,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 18.dp,
                                    topEnd = 18.dp,
                                    bottomStart = if (isAdmin) 4.dp else 18.dp,
                                    bottomEnd = if (isAdmin) 18.dp else 4.dp,
                                ),
                                color = bubbleColor,
                                shadowElevation = 3.dp,
                                modifier = Modifier.fillMaxWidth(0.8f),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                    Text(
                                        text = if (isAdmin) "Support Admin" else msg.senderName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAdmin) MaterialTheme.colorScheme.primary else Color(0xFFF3D9A4),
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = msg.body,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = textColor,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = AppConstants.formatDateTime(msg.createdAt?.toDate()),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = metaColor,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pinned Bottom Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (isClosed) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = strings.ticketClosedNotice,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SoftTextField(
                        value = replyText,
                        onValueChange = { replyText = it.take(800) },
                        placeholder = strings.replyPlaceholder,
                        singleLine = false,
                        maxLines = 4,
                        testTag = "ticket_reply_input",
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = CircleShape,
                        color = if (!isBusy && replyText.trim().isNotEmpty()) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(48.dp),
                    ) {
                        IconButton(
                            onClick = {
                                if (replyText.trim().isNotEmpty()) {
                                    onSendReply(replyText.trim()) { replyText = "" }
                                }
                            },
                            enabled = !isBusy && replyText.trim().isNotEmpty(),
                            modifier = Modifier.testTag("ticket_reply_send_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = strings.sendReply,
                                tint = if (!isBusy && replyText.trim().isNotEmpty()) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }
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
            elevation = 12.dp,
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
            Spacer(Modifier.height(10.dp))
            ShadowDropdownSelector(
                label = strings.ticketCategory,
                items = TicketCategory.entries,
                selectedItem = category,
                itemLabel = { cat -> if (strings.isBengali) cat.labelBn else cat.labelEn },
                onSelect = { category = it },
                testTag = "ticket_category_dropdown",
            )
            Spacer(Modifier.height(12.dp))
            SoftTextField(
                value = subject,
                onValueChange = { subject = it.take(120) },
                label = strings.ticketSubject,
                placeholder = strings.ticketSubject,
                singleLine = true,
                testTag = "ticket_subject_input",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            SoftTextField(
                value = message,
                onValueChange = { message = it.take(800) },
                label = strings.ticketMessage,
                placeholder = strings.ticketMessage,
                singleLine = false,
                minLines = 3,
                maxLines = 6,
                testTag = "ticket_message_input",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { onSubmit(category, subject.trim(), message.trim()) },
                enabled = !isBusy && subject.trim().length >= 2 && message.trim().isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ticket_submit_btn"),
            ) {
                Text(strings.createTicketBtn)
            }
        }
    }
}
