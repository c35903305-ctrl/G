package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.AppConstants
import com.example.core.LocalStrings
import com.example.data.model.NewsItem
import com.example.data.model.NewsTag
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusChip
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoyalIndigo
import com.example.ui.viewmodel.MainUiState

@Composable
fun NewsScreen(
    state: MainUiState,
    onMarkNewsRead: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val strings = LocalStrings.current
    var selectedTag by remember { mutableStateOf<NewsTag?>(null) }
    var openedItem by remember { mutableStateOf<NewsItem?>(null) }

    val filtered = remember(state.newsItems, selectedTag) {
        if (selectedTag == null) state.newsItems
        else state.newsItems.filter { it.tag.equals(selectedTag!!.name, ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header with Back Arrow
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("news_back_btn"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = strings.close,
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (strings.isBengali) "নিউজ ও ঘোষণা" else "News & Announcements",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (strings.isBengali) "সর্বশেষ আপডেট, কনটেস্ট ও অফিসিয়াল ঘোষণা" else "Official updates, contests & news",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Tag filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = selectedTag == null,
                onClick = { selectedTag = null },
                label = { Text(if (strings.isBengali) "সব" else "All") },
                modifier = Modifier.testTag("news_filter_all"),
            )
            NewsTag.entries.forEach { tag ->
                FilterChip(
                    selected = selectedTag == tag,
                    onClick = { selectedTag = if (selectedTag == tag) null else tag },
                    label = { Text(if (strings.isBengali) tag.labelBn else tag.labelEn) },
                    modifier = Modifier.testTag("news_filter_${tag.name.lowercase()}"),
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                EmptyStateCard(
                    icon = Icons.Filled.Article,
                    message = if (strings.isBengali) "এখনও কোনো নিউজ বা ঘোষণা নেই।" else "No news or announcements yet.",
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(filtered, key = { it.id }) { item ->
                    val isUnread = !state.readNewsIds.contains(item.id)
                    NewsPreviewCard(
                        item = item,
                        isUnread = isUnread,
                        isBengali = strings.isBengali,
                        onClick = {
                            openedItem = item
                            onMarkNewsRead(item.id)
                        },
                    )
                }
                item { Spacer(Modifier.height(14.dp)) }
            }
        }
    }

    openedItem?.let { item ->
        NewsDetailDialog(
            item = item,
            isBengali = strings.isBengali,
            onDismiss = { openedItem = null },
        )
    }
}

@Composable
private fun NewsPreviewCard(
    item: NewsItem,
    isUnread: Boolean,
    isBengali: Boolean,
    onClick: () -> Unit,
) {
    val dark = isAppDarkTheme()
    val tag = NewsTag.entries.firstOrNull { it.name.equals(item.tag, ignoreCase = true) } ?: NewsTag.ANNOUNCEMENT
    val (tint, icon) = newsTagStyle(tag)

    GlassCard(
        cornerRadius = 20.dp,
        elevation = if (item.pinned || isUnread) 9.dp else 6.dp,
        accentBorder = when {
            isUnread -> RoseError.copy(alpha = 0.72f)
            item.pinned -> AmberGold
            else -> tint.copy(alpha = 0.55f)
        },
        onClick = onClick,
        modifier = Modifier.testTag("news_card_${item.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tint.copy(alpha = if (dark) 0.24f else 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp),
                    )
                }
                StatusChip(
                    text = if (isBengali) tag.labelBn else tag.labelEn,
                    color = tint,
                )
                if (item.pinned) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = "Pinned",
                        tint = AmberGold,
                        modifier = Modifier.size(15.dp),
                    )
                }
                if (isUnread) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(RoseError),
                    )
                }
            }
            Text(
                text = AppConstants.formatDateTime(item.createdAt?.toDate()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = item.body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (isBengali) "বিস্তারিত পড়তে ট্যাপ করুন →" else "Tap to read full details →",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun NewsDetailDialog(
    item: NewsItem,
    isBengali: Boolean,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val tag = NewsTag.entries.firstOrNull { it.name.equals(item.tag, ignoreCase = true) } ?: NewsTag.ANNOUNCEMENT
    val (tint, _) = newsTagStyle(tag)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            GlassCard(
                cornerRadius = 24.dp,
                accentBorder = if (item.pinned) AmberGold else tint,
                contentPadding = PaddingValues(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatusChip(
                            text = if (isBengali) tag.labelBn else tag.labelEn,
                            color = tint,
                        )
                        if (item.pinned) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = "Pinned",
                                tint = AmberGold,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("news_detail_close_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.close,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = AppConstants.formatDateTime(item.createdAt?.toDate()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = item.body,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("news_detail_ok_btn"),
                ) {
                    Text(strings.close)
                }
            }
        }
    }
}

private fun newsTagStyle(tag: NewsTag): Pair<Color, ImageVector> {
    return when (tag) {
        NewsTag.NEWS -> CyberCyan to Icons.Filled.Article
        NewsTag.ANNOUNCEMENT -> AmberGold to Icons.Filled.Campaign
        NewsTag.CONTEST -> RoyalIndigo to Icons.Filled.EmojiEvents
        NewsTag.UPDATE -> ElectricEmerald to Icons.Filled.SystemUpdate
        NewsTag.PAYOUT -> Color(0xFF28966E) to Icons.Filled.Payments
    }
}
