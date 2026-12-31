package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.core.LocalStrings
import com.example.data.remote.BackendApiClient
import com.example.ui.components.CoinPill
import com.example.ui.components.GlassCard
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import org.json.JSONObject
import java.util.Locale

enum class SocialTaskPage { LIKE, FOLLOW }

internal val SocialRoseColor = Color(0xFFE0569C)

internal data class SocialServiceItem(
    val serviceId: String,
    val name: String,
    val serviceType: String,
    val action: String = "",
    val description: String = "",
    val rate: Double,
    val rewardLeaves: Double,
    val available: Long,
    val delaySec: Long,
    val holdDays: Long = 0L,
)

internal fun formatSocialUsdRate(rate: Double): String {
    if (rate <= 0.0) return "$0.00"
    return when {
        rate < 0.001 -> String.format(Locale.US, "$%.5f", rate)
        rate < 0.01 -> String.format(Locale.US, "$%.4f", rate)
        else -> String.format(Locale.US, "$%.3f", rate)
    }
}

internal fun parseSocialServicesJson(json: JSONObject): List<SocialServiceItem> {
    val arr = json.optJSONArray("services") ?: return emptyList()
    val parsed = mutableListOf<SocialServiceItem>()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        parsed += SocialServiceItem(
            serviceId = o.optString("serviceId"),
            name = o.optString("name"),
            serviceType = o.optString("serviceType", "LIKE"),
            action = o.optString("action", ""),
            description = o.optString("description", ""),
            rate = o.optDouble("rate", 0.0),
            rewardLeaves = o.optDouble("rewardLeaves", 0.0),
            available = o.optLong("available", 0L),
            delaySec = o.optLong("delaySec", 0L),
            holdDays = o.optLong("holdDays", 0L),
        )
    }
    return parsed
}

@Composable
fun HomeSocialTasksSection(
    enabled: Boolean,
    onOpenSocialPage: (SocialTaskPage, String?) -> Unit,
) {
    if (!enabled) return
    val strings = LocalStrings.current
    val isBn = strings.isBengali

    var isLoading by remember { mutableStateOf(true) }
    var services by remember { mutableStateOf<List<SocialServiceItem>>(emptyList()) }
    var loadError by remember { mutableStateOf(false) }

    LaunchedEffect(enabled) {
        if (!BackendApiClient.isConfigured()) {
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        loadError = false
        BackendApiClient.post("/api/social/services", JSONObject())
            .onSuccess { json ->
                if (json.has("error")) {
                    loadError = true
                } else {
                    services = parseSocialServicesJson(json)
                }
            }
            .onFailure {
                loadError = true
            }
        isLoading = false
    }

    val likeServices = remember(services) { services.filter { it.serviceType == "LIKE" } }
    val followServices = remember(services) { services.filter { it.serviceType == "FOLLOW" } }
    val likeSpots = remember(likeServices) { likeServices.sumOf { it.available } }
    val followSpots = remember(followServices) { followServices.sumOf { it.available } }

    val previewList = remember(services) {
        services
            .sortedWith(compareByDescending<SocialServiceItem> { it.available > 0L }.thenByDescending { it.available })
            .take(4)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isBn) "সোশ্যাল টাস্ক (Instagram)" else "Social Tasks (Instagram)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isBn) "লাইক বা ফলো আলাদা পেজে গিয়ে টাস্ক নিন" else "Open Like or Follow page to browse tasks",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(
                onClick = { onOpenSocialPage(SocialTaskPage.LIKE, null) },
                modifier = Modifier.testTag("home_social_see_all_btn"),
            ) {
                Text(
                    text = if (isBn) "সব দেখুন" else "See all",
                    color = SocialRoseColor,
                    fontWeight = FontWeight.Bold,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = SocialRoseColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Dedicated entry cards for Like Tasks page & Follow Tasks page
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SocialEntrySplitCard(
                modifier = Modifier.weight(1f),
                title = if (isBn) "লাইক টাস্ক" else "Like Tasks",
                subtitle = if (isLoading) {
                    if (isBn) "লোড হচ্ছে..." else "Loading..."
                } else {
                    if (isBn) "${likeServices.size}টি • $likeSpots স্পট" else "${likeServices.size} • $likeSpots spots"
                },
                accent = SocialRoseColor,
                icon = Icons.Filled.Favorite,
                testTag = "home_open_social_likes_btn",
                onClick = { onOpenSocialPage(SocialTaskPage.LIKE, null) },
            )
            SocialEntrySplitCard(
                modifier = Modifier.weight(1f),
                title = if (isBn) "ফলো টাস্ক" else "Follow Tasks",
                subtitle = if (isLoading) {
                    if (isBn) "লোড হচ্ছে..." else "Loading..."
                } else {
                    if (isBn) "${followServices.size}টি • $followSpots স্পট" else "${followServices.size} • $followSpots spots"
                },
                accent = ElectricEmerald,
                icon = Icons.Filled.PersonAdd,
                testTag = "home_open_social_follows_btn",
                onClick = { onOpenSocialPage(SocialTaskPage.FOLLOW, null) },
            )
        }

        when {
            isLoading -> {
                GlassCard(elevation = 4.dp, contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = SocialRoseColor)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (isBn) "লাইভ টাস্ক লোড হচ্ছে..." else "Loading live tasks...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            loadError || previewList.isEmpty() -> {
                GlassCard(
                    accentBorder = SocialRoseColor.copy(alpha = 0.45f),
                    elevation = 4.dp,
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenSocialPage(SocialTaskPage.LIKE, null) }
                            .testTag("home_social_empty_card"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "লাইভ Instagram টাস্ক চেক করুন" else "Check live Instagram tasks",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (isBn) "রিফ্রেশ করে খালি স্পট ও রিওয়ার্ড দেখুন" else "Tap to refresh available spots & rewards",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = SocialRoseColor)
                    }
                }
            }
            else -> {
                previewList.forEach { svc ->
                    val isLike = svc.serviceType == "LIKE"
                    val accent = if (isLike) SocialRoseColor else ElectricEmerald
                    val targetPage = if (isLike) SocialTaskPage.LIKE else SocialTaskPage.FOLLOW
                    GlassCard(
                        accentBorder = accent.copy(alpha = 0.5f),
                        elevation = 4.dp,
                        contentPadding = PaddingValues(12.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSocialPage(targetPage, svc.serviceId) }
                                .testTag("home_social_task_${svc.serviceId}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isLike) Icons.Filled.Favorite else Icons.Filled.PersonAdd,
                                    contentDescription = if (isLike) "Like" else "Follow",
                                    tint = accent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = svc.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(shape = CircleShape, color = accent.copy(alpha = 0.15f)) {
                                        Text(
                                            text = if (isLike) (if (isBn) "লাইক" else "Like") else (if (isBn) "ফলো" else "Follow"),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = accent,
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = (if (svc.available > 0L) AmberGold else RoseError).copy(alpha = 0.16f),
                                    ) {
                                        Text(
                                            text = if (isBn) "${svc.available} স্পট" else "${svc.available} spots",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (svc.available > 0L) AmberGold else RoseError,
                                        )
                                    }
                                    Text(
                                        text = formatSocialUsdRate(svc.rate),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            CoinPill("+${AppConstants.formatCoins(svc.rewardLeaves)}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SocialEntrySplitCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit,
) {
    GlassCard(
        modifier = modifier,
        accentBorder = accent.copy(alpha = 0.65f),
        elevation = 5.dp,
        contentPadding = PaddingValues(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .testTag(testTag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(imageVector = icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
