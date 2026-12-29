package com.example.admin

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
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.data.model.SupportTicket
import com.example.data.model.TicketCategory
import com.example.data.model.TicketMessage
import com.example.data.model.TicketStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TicketStatusBadge
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError

@Composable
internal fun AdminTicketsScreen(
    tickets: List<SupportTicket>,
    isLoadingTickets: Boolean,
    onRefresh: () -> Unit,
    onOpenTicket: (SupportTicket) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "header") {
            SectionHeader(
                title = "Support Tickets",
                subtitle = "Tap any ticket to open chatbox",
                trailing = { IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh tickets") } },
            )
        }
        if (isLoadingTickets) {
            item(key = "loading") { Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        } else if (tickets.isEmpty()) {
            item(key = "empty") { EmptyStateCard(Icons.Filled.SupportAgent, "No tickets submitted yet.") }
        } else {
            items(tickets, key = { it.id }, contentType = { "ticket_card" }) { t ->
                val catLabel = TicketCategory.entries.firstOrNull { it.name == t.category }?.labelEn ?: t.category
                GlassCard(elevation = 5.dp, onClick = { onOpenTicket(t) }) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(t.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.width(8.dp))
                        TicketStatusBadge(t.status)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("${t.userName.ifBlank { "Player" }} • $catLabel", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(2.dp))
                    Text(t.lastMessage, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Text(AppConstants.formatDateTime(t.updatedAt?.toDate() ?: t.createdAt?.toDate()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
internal fun AdminTicketChatboxScreen(
    ticket: SupportTicket,
    messages: List<TicketMessage>,
    isLoading: Boolean,
    isBusy: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onReply: (String, Boolean) -> Unit,
    onCloseWithoutReply: () -> Unit,
    onReopen: () -> Unit,
) {
    val dark = isAppDarkTheme()
    var reply by remember { mutableStateOf("") }
    val isClosed = ticket.status == TicketStatus.CLOSED.name
    val listState = rememberLazyListState()
    val catLabel = TicketCategory.entries.firstOrNull { it.name == ticket.category }?.labelEn ?: ticket.category

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("admin_chatbox_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(ticket.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${ticket.userName.ifBlank { "Player" }} • $catLabel", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                TicketStatusBadge(ticket.status)
                IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh") }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(messages, key = { it.id }, contentType = { "ticket_msg" }) { m ->
                        val isAdmin = m.senderRole == "ADMIN"
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (isAdmin) Arrangement.End else Arrangement.Start) {
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 18.dp,
                                    topEnd = 18.dp,
                                    bottomStart = if (isAdmin) 18.dp else 4.dp,
                                    bottomEnd = if (isAdmin) 4.dp else 18.dp,
                                ),
                                color = if (isAdmin) { if (dark) Color(0xFF15382B) else Color(0xFF176B4D) } else MaterialTheme.colorScheme.surface,
                                shadowElevation = 3.dp,
                                modifier = Modifier.fillMaxWidth(0.8f),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                    Text(
                                        text = if (isAdmin) "You (Admin)" else m.senderName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAdmin) Color(0xFFF3D9A4) else MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(m.body, style = MaterialTheme.typography.bodyLarge, color = if (isAdmin) Color.White else MaterialTheme.colorScheme.onSurface)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = AppConstants.formatDateTime(m.createdAt?.toDate()),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isAdmin) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = reply,
                        onValueChange = { reply = it.take(800) },
                        placeholder = { Text("Write reply to user...") },
                        shape = RoundedCornerShape(22.dp),
                        maxLines = 4,
                        modifier = Modifier.weight(1f).testTag("admin_chatbox_input"),
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = CircleShape,
                        color = if (!isBusy && reply.trim().isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(48.dp),
                    ) {
                        IconButton(
                            onClick = { if (reply.trim().isNotEmpty()) { onReply(reply.trim(), false); reply = "" } },
                            enabled = !isBusy && reply.trim().isNotEmpty(),
                            modifier = Modifier.testTag("admin_chatbox_send_btn"),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send Reply",
                                tint = if (!isBusy && reply.trim().isNotEmpty()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                if (isClosed) {
                    Button(
                        onClick = onReopen,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_ticket_reopen_btn"),
                    ) {
                        Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reopen Ticket")
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { if (reply.trim().isNotEmpty()) { onReply(reply.trim(), true); reply = "" } },
                            enabled = !isBusy && reply.trim().isNotEmpty(),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_reply_and_close_btn"),
                        ) { Text("Reply & Close", maxLines = 1) }
                        OutlinedButton(
                            onClick = onCloseWithoutReply,
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_close_no_reply_btn"),
                        ) { Text("Close Ticket", color = RoseError, maxLines = 1) }
                    }
                }
            }
        }
    }
}
