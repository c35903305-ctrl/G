package com.example.admin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.core.LeafLevels
import com.example.data.model.UserProfile
import com.example.ui.components.CoinPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LeafLevelBadge
import com.example.ui.components.ShadowDropdownSelector
import com.example.ui.components.StatusChip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import java.util.Locale

@Composable
internal fun AdminUsersScreen(
    users: List<UserProfile>,
    isBusy: Boolean,
    onOpenDetails: (UserProfile) -> Unit,
    onAdjustBalance: (UserProfile) -> Unit,
    onBanToggle: (UserProfile, Boolean) -> Unit,
    onClearRisk: (UserProfile) -> Unit,
    onNotifyUser: (UserProfile) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var limitInput by remember { mutableStateOf("25") }
    var selectedFilter by remember { mutableStateOf("All") }
    var selectedSort by remember { mutableStateOf("Newest") }

    val filterOptions = listOf("All", "Active", "Banned", "Flagged", "Lv 2+", "Has Balance")
    val sortOptions = listOf("Newest", "Highest Balance", "Highest Earned")
    val limitPresets = listOf("10", "25", "50", "100", "All")

    val filteredBeforeLimit = remember(users, searchQuery, selectedFilter, selectedSort) {
        val q = searchQuery.trim().lowercase(Locale.US)
        val matched = users.filter { u ->
            val qMatch = q.isEmpty() ||
                u.displayName.lowercase(Locale.US).contains(q) ||
                u.email.lowercase(Locale.US).contains(q) ||
                u.referralCode.lowercase(Locale.US).contains(q) ||
                u.id.lowercase(Locale.US).contains(q)
            val fMatch = when (selectedFilter) {
                "Active" -> !u.banned
                "Banned" -> u.banned
                "Flagged" -> u.riskFlag
                "Lv 2+" -> LeafLevels.resolve(u.totalEarned).current.level >= 2
                "Has Balance" -> u.coins > 0L
                else -> true
            }
            qMatch && fMatch
        }
        when (selectedSort) {
            "Highest Balance" -> matched.sortedByDescending { it.coins }
            "Highest Earned" -> matched.sortedByDescending { it.totalEarned }
            else -> matched.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    val numericLimit = limitInput.trim().toIntOrNull()?.takeIf { it > 0 }
    val displayedUsers = remember(filteredBeforeLimit, numericLimit) {
        if (numericLimit != null) filteredBeforeLimit.take(numericLimit) else filteredBeforeLimit
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "search_bar") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it.take(80) },
                placeholder = { Text("Search name, email, code, or UID") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search users") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("admin_user_search_input"),
            )
        }
        item(key = "controls") {
            GlassCard(cornerRadius = 18.dp, elevation = 4.dp, contentPadding = PaddingValues(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = limitInput,
                        onValueChange = { raw -> limitInput = raw.filter { it.isDigit() }.take(4) },
                        label = { Text("Show Range") },
                        placeholder = { Text("e.g. 25") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.9f).testTag("admin_user_range_input"),
                    )
                    Box(modifier = Modifier.weight(1.3f)) {
                        ShadowDropdownSelector(
                            label = "Sort By",
                            items = sortOptions,
                            selectedItem = selectedSort,
                            itemLabel = { it },
                            onSelect = { selectedSort = it },
                            testTag = "admin_user_sort_dropdown",
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    limitPresets.forEach { preset ->
                        val active = (preset == "All" && numericLimit == null) || limitInput == preset
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { limitInput = if (preset == "All") "" else preset }
                                .testTag("admin_range_preset_${preset.lowercase(Locale.US)}"),
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    filterOptions.forEach { opt ->
                        val active = selectedFilter == opt
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) ElectricEmerald else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedFilter = opt }
                                .testTag("admin_user_filter_${opt.lowercase(Locale.US).replace(" ", "_").replace("+", "p")}"),
                        ) {
                            Text(
                                text = opt,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
        item(key = "count") {
            Text(
                text = "Showing ${displayedUsers.size} of ${filteredBeforeLimit.size} matched (${users.size} total)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (displayedUsers.isEmpty()) {
            item(key = "empty") { EmptyStateCard(Icons.Filled.Search, "No users match your filter/range.") }
        } else {
            items(displayedUsers, key = { it.id }, contentType = { "user_card" }) { u ->
                val lvl = remember(u.totalEarned) { LeafLevels.resolve(u.totalEarned).current }
                GlassCard(
                    elevation = 5.dp,
                    accentBorder = if (u.banned) RoseError else null,
                    onClick = { onOpenDetails(u) },
                    modifier = Modifier.testTag("admin_user_card_${u.id}"),
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        LeafLevelBadge(level = lvl, size = 44.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(u.displayName.ifBlank { "Player" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text(u.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Lv ${lvl.level} • ${lvl.nameEn}", style = MaterialTheme.typography.labelSmall, color = lvl.primaryColor, fontWeight = FontWeight.Bold)
                        }
                        CoinPill(AppConstants.formatCoins(u.coins))
                    }
                    Spacer(Modifier.height(8.dp))
                    SummaryRow("Total Earned", "${AppConstants.formatCoins(u.totalEarned)} leaves")
                    SummaryRow("Referrals", "${u.referralCount} (${AppConstants.formatCoins(u.referralIncome)} leaves)")
                    SummaryRow("Joined", AppConstants.formatDateFull(u.createdAt?.toDate()))
                    if (u.banned || u.riskFlag) {
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (u.banned) StatusChip("Suspended", RoseError)
                            if (u.riskFlag) StatusChip("Flagged", AmberGold)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onOpenDetails(u) }, modifier = Modifier.weight(1f).height(48.dp).testTag("admin_view_user_btn_${u.id}")) {
                            Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Details")
                        }
                        OutlinedButton(onClick = { onAdjustBalance(u) }, modifier = Modifier.weight(1f).height(48.dp).testTag("admin_adjust_balance_btn_${u.id}")) {
                            Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Adjust")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onNotifyUser(u) }, modifier = Modifier.weight(1f).height(48.dp)) {
                            Icon(Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Notify")
                        }
                        Button(
                            onClick = { onBanToggle(u, !u.banned) },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = if (u.banned) ElectricEmerald else RoseError),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (u.banned) "Restore" else "Ban")
                        }
                    }
                    if (u.riskFlag) {
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = { onClearRisk(u) }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Clear Risk Flag") }
                    }
                }
            }
        }
    }
}
