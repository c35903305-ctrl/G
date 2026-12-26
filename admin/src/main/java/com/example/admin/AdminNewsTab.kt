package com.example.admin

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.data.model.NewsItem
import com.example.data.model.NewsTag
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShadowDropdownSelector
import com.example.ui.components.SoftTextField
import com.example.ui.components.StatusChip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError

@Composable
fun AdminNewsTab(
    newsItems: List<NewsItem>,
    isBusy: Boolean,
    onCreateNews: (title: String, body: String, tag: NewsTag, pinned: Boolean, sendPush: Boolean, onDone: () -> Unit) -> Unit,
    onTogglePin: (NewsItem) -> Unit,
    onDeleteNews: (String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf(NewsTag.ANNOUNCEMENT) }
    var pinned by remember { mutableStateOf(false) }
    var sendPush by remember { mutableStateOf(true) }

    val canPublish = !isBusy && title.trim().length >= 2 && body.trim().length >= 2

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "News & Announcements",
                subtitle = "Publish posts to the user app's News page",
            )
        }
        item {
            GlassCard(accentBorder = MaterialTheme.colorScheme.primary, elevation = 8.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Article, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Compose News Post", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                ShadowDropdownSelector(
                    label = "Tag",
                    items = NewsTag.entries,
                    selectedItem = tag,
                    itemLabel = { "${it.labelEn} (${it.labelBn})" },
                    onSelect = { tag = it },
                    testTag = "admin_news_tag_dropdown",
                )
                Spacer(Modifier.height(10.dp))
                SoftTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = "Headline",
                    placeholder = "e.g. Monthly Leafboard Contest Started!",
                    testTag = "admin_news_title_input",
                )
                Spacer(Modifier.height(8.dp))
                SoftTextField(
                    value = body,
                    onValueChange = { body = it.take(1200) },
                    label = "Message Body",
                    placeholder = "Write announcement details...",
                    singleLine = false,
                    minLines = 3,
                    maxLines = 6,
                    testTag = "admin_news_body_input",
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Pin to top of News feed", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = pinned,
                        onCheckedChange = { pinned = it },
                        modifier = Modifier.testTag("admin_news_pin_switch"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Also send push notification", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = sendPush,
                        onCheckedChange = { sendPush = it },
                        modifier = Modifier.testTag("admin_news_push_switch"),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        onCreateNews(title.trim(), body.trim(), tag, pinned, sendPush) {
                            title = ""
                            body = ""
                            pinned = false
                        }
                    },
                    enabled = canPublish,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("admin_news_publish_btn"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Publish News", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (newsItems.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Article,
                    message = "No news posts published yet.",
                )
            }
        } else {
            items(newsItems, key = { it.id }) { item ->
                val tagObj = NewsTag.entries.firstOrNull { it.name == item.tag } ?: NewsTag.NEWS
                val tagColor = when (tagObj) {
                    NewsTag.CONTEST -> AmberGold
                    NewsTag.PAYOUT -> ElectricEmerald
                    NewsTag.UPDATE -> CyberCyan
                    NewsTag.ANNOUNCEMENT -> MaterialTheme.colorScheme.primary
                    NewsTag.NEWS -> MaterialTheme.colorScheme.secondary
                }
                GlassCard(
                    elevation = 5.dp,
                    accentBorder = if (item.pinned) AmberGold.copy(alpha = 0.7f) else null,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusChip(text = tagObj.labelEn, color = tagColor)
                        if (item.pinned) {
                            StatusChip(text = "Pinned", color = AmberGold)
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = AppConstants.formatDateTime(item.createdAt?.toDate()),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = item.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { onTogglePin(item) },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("admin_news_pin_btn_${item.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = if (item.pinned) "Unpin news" else "Pin news",
                                tint = if (item.pinned) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = { onDeleteNews(item.id) },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("admin_news_delete_btn_${item.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete news",
                                tint = RoseError,
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}
