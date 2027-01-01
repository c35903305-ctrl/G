package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.LocalStrings
import com.example.data.remote.BackendApiClient
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusChip
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import kotlinx.coroutines.launch
import org.json.JSONObject

data class RoadmapMilestone(
    val id: String,
    val title: String,
    val description: String,
    val status: String, // LIVE | UPCOMING | PLANNED | UNDER_DEVELOPMENT
    val launchDate: String = "",
    val imageUrl: String = "",
    val order: Int = 0,
)

private data class RoadmapStyle(
    val pillLabelEn: String,
    val pillLabelBn: String,
    val accent: Color,
    val nodeIcon: ImageVector,
)

private fun roadmapStyleFor(status: String): RoadmapStyle {
    return when (status.uppercase()) {
        "LIVE" -> RoadmapStyle("Live", "লাইভ", Color(0xFF16A34A), Icons.Filled.Check)
        "UNDER_DEVELOPMENT" -> RoadmapStyle("In Progress", "কাজ চলছে", AmberGold, Icons.Filled.Build)
        "PLANNED" -> RoadmapStyle("Planned", "পরিকল্পিত", Color(0xFF64748B), Icons.Filled.CalendarMonth)
        else -> RoadmapStyle("Upcoming", "আসছে", CyberCyan, Icons.Filled.Schedule)
    }
}

@Composable
fun RoadmapScreen(
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    val isBn = strings.isBengali
    val dark = isAppDarkTheme()
    val scope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(true) }
    var items by remember { mutableStateOf<List<RoadmapMilestone>>(emptyList()) }
    var selectedItem by remember { mutableStateOf<RoadmapMilestone?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    BackHandler { onBack() }

    suspend fun loadRoadmap() {
        isLoading = true
        errorMsg = null
        if (!BackendApiClient.isConfigured()) {
            isLoading = false
            return
        }
        BackendApiClient.post("/api/roadmap", JSONObject())
            .onSuccess { json ->
                val arr = json.optJSONArray("items")
                val parsed = mutableListOf<RoadmapMilestone>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        parsed += RoadmapMilestone(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            description = o.optString("description"),
                            status = o.optString("status", "UPCOMING").uppercase(),
                            launchDate = o.optString("launchDate"),
                            imageUrl = o.optString("imageUrl"),
                            order = o.optInt("order", i),
                        )
                    }
                }
                items = parsed.sortedBy { it.order }
            }
            .onFailure { err ->
                errorMsg = err.message ?: if (isBn) "রোডম্যাপ লোড করা যায়নি।" else "Could not load roadmap."
            }
        isLoading = false
    }

    LaunchedEffect(Unit) { loadRoadmap() }

    val bgBrush = if (dark) {
        Brush.verticalGradient(listOf(Color(0xFF0C1912), Color(0xFF17271D), Color(0xFF0C1912)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF103D2B), Color(0xFF176B45), Color(0xFF32A875)))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Pill Header Matching Attached Roadmap Design
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    modifier = Modifier.size(48.dp).testTag("roadmap_back_btn"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, Color(0xFF7FE0B6).copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = Color(0xFF7FE0B6), modifier = Modifier.size(20.dp))
                        Text(
                            text = if (isBn) "রোডম্যাপ" else "Roadmap",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }

                Surface(
                    onClick = { scope.launch { loadRoadmap() } },
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    modifier = Modifier.size(48.dp).testTag("roadmap_refresh_btn"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Refresh, contentDescription = strings.refresh, tint = Color.White)
                    }
                }
            }

            Text(
                text = if (isBn) "সামনে কী নতুন আসছে দেখুন!" else "Discover what's coming next!",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFD5F2E5),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            )

            when {
                isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFF7FE0B6))
                    }
                }
                errorMsg != null -> {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(errorMsg.orEmpty(), color = Color.White, textAlign = TextAlign.Center)
                    }
                }
                items.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        EmptyStateCard(
                            icon = Icons.Filled.LocationOn,
                            message = if (isBn) "এখনো কোনো রোডম্যাপ মাইলস্টোন যোগ করা হয়নি।" else "No roadmap milestones added yet.",
                        )
                    }
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.roadmap_bg),
                            contentDescription = null,
                            contentScale = ContentScale.FillWidth,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier.matchParentSize(),
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0x330A2016), Color(0x220A2016), Color(0x440A2016))
                                    )
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                        ) {
                            items.forEachIndexed { index, milestone ->
                                val isLeft = index % 2 == 0
                                val hasPrev = index > 0
                                val hasNext = index < items.lastIndex
                                RoadmapCurveRow(
                                    milestone = milestone,
                                    isLeft = isLeft,
                                    hasPrev = hasPrev,
                                    hasNext = hasNext,
                                    isBn = isBn,
                                    onClick = { selectedItem = milestone },
                                )
                            }
                            Spacer(Modifier.height(36.dp))
                        }
                    }
                }
            }
        }
    }

    selectedItem?.let { item ->
        val style = roadmapStyleFor(item.status)
        AlertDialog(
            onDismissRequest = { selectedItem = null },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatusChip(text = if (isBn) style.pillLabelBn else style.pillLabelEn, color = style.accent)
                        if (item.launchDate.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Text(item.launchDate, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    Text(item.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (item.imageUrl.startsWith("http")) {
                        AsyncImage(
                            model = item.imageUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(16.dp)),
                        )
                    }
                    Text(
                        text = item.description.ifBlank { if (isBn) "বিস্তারিত তথ্য শীঘ্রই আসছে।" else "More details coming soon." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedItem = null }, modifier = Modifier.height(48.dp)) {
                    Text(if (isBn) "বন্ধ করুন" else "Close", fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}

@Composable
private fun RoadmapCurveRow(
    milestone: RoadmapMilestone,
    isLeft: Boolean,
    hasPrev: Boolean,
    hasNext: Boolean,
    isBn: Boolean,
    onClick: () -> Unit,
) {
    val style = roadmapStyleFor(milestone.status)
    val rowHeight = 166.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight),
    ) {
        // S-curve glowing connector line drawn behind the card & node
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val centerY = h * 0.5f
            val nodeX = if (isLeft) w * 0.56f else w * 0.44f
            val prevNodeX = if (isLeft) w * 0.44f else w * 0.56f
            val nextNodeX = prevNodeX

            val lineGlow = Brush.verticalGradient(listOf(Color(0x667FE0B6), style.accent.copy(alpha = 0.55f), Color(0x667FE0B6)))
            val lineCore = Color(0xFFD5F2E5).copy(alpha = 0.9f)

            if (hasPrev) {
                val pTop = Path().apply {
                    moveTo(w * 0.5f, 0f)
                    cubicTo(
                        lerp(w * 0.5f, prevNodeX, 0.2f), h * 0.22f,
                        nodeX, h * 0.26f,
                        nodeX, centerY,
                    )
                }
                drawPath(pTop, brush = lineGlow, style = Stroke(width = 16f, cap = StrokeCap.Round))
                drawPath(pTop, color = lineCore, style = Stroke(width = 5f, cap = StrokeCap.Round))
            }

            if (hasNext) {
                val pBottom = Path().apply {
                    moveTo(nodeX, centerY)
                    cubicTo(
                        nodeX, h * 0.74f,
                        lerp(w * 0.5f, nextNodeX, 0.2f), h * 0.78f,
                        w * 0.5f, h,
                    )
                }
                drawPath(pBottom, brush = lineGlow, style = Stroke(width = 16f, cap = StrokeCap.Round))
                drawPath(pBottom, color = lineCore, style = Stroke(width = 5f, cap = StrokeCap.Round))
            }

            // Glowing circular milestone node
            drawCircle(
                color = style.accent.copy(alpha = 0.32f),
                radius = 30.dp.toPx() * 0.62f,
                center = Offset(nodeX, centerY),
            )
            drawCircle(
                color = Color.White,
                radius = 16.dp.toPx(),
                center = Offset(nodeX, centerY),
            )
            drawCircle(
                color = style.accent,
                radius = 12.dp.toPx(),
                center = Offset(nodeX, centerY),
            )
        }

        // Node icon centered directly on the glowing node
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .align(if (isLeft) Alignment.CenterStart else Alignment.CenterEnd)
                    .fillMaxWidth(if (isLeft) 0.56f else 0.56f)
            ) {
                // Card + floating pill positioned on alternating left / right side
                Box(
                    modifier = Modifier
                        .align(if (isLeft) Alignment.CenterStart else Alignment.CenterEnd)
                        .fillMaxWidth(0.90f)
                        .padding(top = 12.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xCC0D2E23),
                        border = BorderStroke(1.dp, style.accent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .shadow(10.dp, RoundedCornerShape(20.dp), spotColor = style.accent.copy(alpha = 0.35f))
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onClick)
                            .testTag("roadmap_card_${milestone.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(style.accent.copy(alpha = 0.24f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (milestone.imageUrl.startsWith("http")) {
                                    AsyncImage(
                                        model = milestone.imageUrl,
                                        contentDescription = milestone.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = milestone.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = milestone.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFD5F2E5).copy(alpha = 0.88f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (milestone.launchDate.isNotBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CalendarMonth,
                                            contentDescription = null,
                                            tint = Color(0xFF7FE0B6),
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = milestone.launchDate,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF7FE0B6),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Floating Status Pill straddling the top edge of the card
                    Surface(
                        shape = CircleShape,
                        color = style.accent,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .shadow(6.dp, CircleShape, spotColor = style.accent.copy(alpha = 0.5f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                            )
                            Text(
                                text = if (isBn) style.pillLabelBn else style.pillLabelEn,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun lerp(start: Float, stop: Float, fraction: Float): Float = start + (stop - start) * fraction
