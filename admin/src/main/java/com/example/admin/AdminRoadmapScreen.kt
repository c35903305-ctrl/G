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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusChip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError

private val ROADMAP_STATUSES = listOf("LIVE", "UPCOMING", "UNDER_DEVELOPMENT", "PLANNED")

private fun statusColor(status: String): Color = when (status.uppercase()) {
    "LIVE" -> Color(0xFF16A34A)
    "UNDER_DEVELOPMENT" -> AmberGold
    "PLANNED" -> Color(0xFF64748B)
    else -> CyberCyan
}

@Composable
internal fun AdminRoadmapScreen(
    items: List<AdminRoadmapItem>,
    isLoading: Boolean,
    isBusy: Boolean,
    onRefresh: () -> Unit,
    onSave: (AdminRoadmapItem, () -> Unit) -> Unit,
    onDelete: (String) -> Unit,
) {
    var editingItem by remember { mutableStateOf<AdminRoadmapItem?>(null) }
    var deleteTarget by remember { mutableStateOf<AdminRoadmapItem?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${items.size} Roadmap Milestones",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Shown live on the User App winding Roadmap.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onRefresh, modifier = Modifier.testTag("admin_roadmap_refresh_btn")) {
                    if (isLoading) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Filled.Refresh, contentDescription = "Refresh Roadmap")
                }
            }

            if (items.isEmpty() && !isLoading) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    EmptyStateCard(
                        icon = Icons.Filled.LocationOn,
                        message = "No roadmap milestones yet. Tap + to create your first milestone.",
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(items, key = { it.id }) { rm ->
                        val accent = statusColor(rm.status)
                        GlassCard(accentBorder = accent.copy(alpha = 0.55f), elevation = 4.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StatusChip(text = "#${rm.order}", color = MaterialTheme.colorScheme.primary)
                                    StatusChip(text = rm.status.replace("_", " "), color = accent)
                                }
                                Row {
                                    IconButton(
                                        onClick = { editingItem = rm },
                                        modifier = Modifier.testTag("admin_roadmap_edit_${rm.id}"),
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = CyberCyan)
                                    }
                                    IconButton(
                                        onClick = { deleteTarget = rm },
                                        modifier = Modifier.testTag("admin_roadmap_delete_${rm.id}"),
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = RoseError)
                                    }
                                }
                            }
                            Text(rm.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (rm.description.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = rm.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (rm.launchDate.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                                    Text(rm.launchDate, style = MaterialTheme.typography.labelSmall, color = accent)
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { editingItem = AdminRoadmapItem(order = items.size + 1) },
            containerColor = ElectricEmerald,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("admin_roadmap_add_fab"),
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Add Roadmap Item")
        }
    }

    editingItem?.let { initial ->
        RoadmapEditorDialog(
            initial = initial,
            isBusy = isBusy,
            onDismiss = { editingItem = null },
            onSave = { updated ->
                onSave(updated) { editingItem = null }
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Milestone?", fontWeight = FontWeight.Bold) },
            text = { Text("Remove \"${target.title}\" from the public Roadmap?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(target.id)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                    modifier = Modifier.testTag("admin_roadmap_confirm_delete_btn"),
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoadmapEditorDialog(
    initial: AdminRoadmapItem,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (AdminRoadmapItem) -> Unit,
) {
    var title by remember(initial.id) { mutableStateOf(initial.title) }
    var description by remember(initial.id) { mutableStateOf(initial.description) }
    var status by remember(initial.id) { mutableStateOf(initial.status.ifBlank { "UPCOMING" }) }
    var launchDate by remember(initial.id) { mutableStateOf(initial.launchDate) }
    var imageUrl by remember(initial.id) { mutableStateOf(initial.imageUrl) }
    var orderText by remember(initial.id) { mutableStateOf(initial.order.toString()) }
    var statusExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial.id.isBlank()) "Add Roadmap Item" else "Edit Roadmap Item",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_rm_title_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(1200) },
                    label = { Text("Description") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("admin_rm_desc_input"),
                )
                ExposedDropdownMenuBox(
                    expanded = statusExpanded,
                    onExpandedChange = { statusExpanded = it },
                ) {
                    OutlinedTextField(
                        value = status.replace("_", " "),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Status") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = statusExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(
                        expanded = statusExpanded,
                        onDismissRequest = { statusExpanded = false },
                    ) {
                        ROADMAP_STATUSES.forEach { st ->
                            DropdownMenuItem(
                                text = { Text(st.replace("_", " ")) },
                                onClick = {
                                    status = st
                                    statusExpanded = false
                                },
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = launchDate,
                        onValueChange = { launchDate = it.take(40) },
                        label = { Text("Launch Date (opt)") },
                        placeholder = { Text("e.g. Feb 2026") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f).testTag("admin_rm_date_input"),
                    )
                    OutlinedTextField(
                        value = orderText,
                        onValueChange = { orderText = it.filter { c -> c.isDigit() || c == '-' }.take(4) },
                        label = { Text("Order") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f).testTag("admin_rm_order_input"),
                    )
                }
                OutlinedTextField(
                    value = imageUrl,
                    onValueChange = { imageUrl = it.trim().take(300) },
                    label = { Text("Image URL (optional)") },
                    placeholder = { Text("https://...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_rm_image_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            title = title.trim(),
                            description = description.trim(),
                            status = status,
                            launchDate = launchDate.trim(),
                            imageUrl = imageUrl.trim(),
                            order = orderText.toIntOrNull() ?: initial.order,
                        )
                    )
                },
                enabled = !isBusy && title.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald),
                modifier = Modifier.testTag("admin_rm_save_btn"),
            ) {
                if (isBusy) CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                else Text("Save")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
