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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.core.LocalStrings
import com.example.data.remote.BackendApiClient
import com.example.ui.components.GlassCard
import com.example.ui.components.LeafTokenIcon
import com.example.ui.components.RewardedAdGateDialog
import com.example.ui.components.StatusChip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun WatchAdsScreen(
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    val isBn = strings.isBengali
    val scope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(true) }
    var isClaiming by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var successMsg by remember { mutableStateOf<String?>(null) }

    var watchedCount by remember { mutableIntStateOf(0) }
    var dailyLimit by remember { mutableIntStateOf(10) }
    var cooldownSec by remember { mutableLongStateOf(0L) }
    var resetRemainingSec by remember { mutableLongStateOf(0L) }
    var rewardLeaves by remember { mutableLongStateOf(15L) }
    var adNetwork by remember { mutableStateOf("STARTIO") }
    var adAppId by remember { mutableStateOf(com.example.core.StartIoAdManager.DEFAULT_APP_ID) }

    var showAdGate by remember { mutableStateOf(false) }
    var adStartMs by remember { mutableLongStateOf(0L) }

    BackHandler { onBack() }

    suspend fun loadStatus() {
        isLoading = true
        errorMsg = null
        if (!BackendApiClient.awaitConfigured(6000L)) {
            isLoading = false
            errorMsg = if (isBn) "ভিডিও সেবা সাময়িকভাবে অনুপলব্ধ। কিছুক্ষণ পর আবার চেষ্টা করুন।" else "Video ads are temporarily unavailable. Please try again shortly."
            return
        }
        BackendApiClient.post("/api/ads/watch-status", JSONObject())
            .onSuccess { json ->
                if (json.optBoolean("ok", false)) {
                    watchedCount = json.optInt("watchedCount", 0)
                    dailyLimit = json.optInt("dailyLimit", 10).coerceAtLeast(1)
                    cooldownSec = json.optLong("cooldownRemainingSec", 0L).coerceAtLeast(0L)
                    resetRemainingSec = json.optLong("resetRemainingSec", 0L).coerceAtLeast(0L)
                    rewardLeaves = json.optLong("rewardLeaves", 15L).coerceAtLeast(1L)
                    adNetwork = json.optString("adNetwork", "STARTIO")
                    adAppId = json.optString("adAppId", com.example.core.StartIoAdManager.DEFAULT_APP_ID).ifBlank {
                        com.example.core.StartIoAdManager.DEFAULT_APP_ID
                    }
                } else {
                    errorMsg = json.optString("error").ifBlank {
                        if (isBn) "তথ্য লোড করা যায়নি।" else "Failed to load watch status."
                    }
                }
            }
            .onFailure { err ->
                errorMsg = err.message ?: if (isBn) "তথ্য লোড করা যায়নি।" else "Failed to load watch status."
            }
        isLoading = false
    }

    LaunchedEffect(Unit) { loadStatus() }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            if (cooldownSec > 0L) cooldownSec -= 1L
            if (resetRemainingSec > 0L) resetRemainingSec -= 1L
        }
    }

    val remainingAds = (dailyLimit - watchedCount).coerceAtLeast(0)
    val limitReached = remainingAds == 0
    val inCooldown = cooldownSec > 0L
    val canWatch = !isLoading && !isClaiming && !limitReached && !inCooldown

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("watch_ads_back_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = if (isBn) "পিছনে" else "Back",
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "অ্যাড দেখে আয়" else "Watch & Earn",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isBn) "সম্পূর্ণ ভিডিও দেখলে সাথে সাথে পাতা যোগ হবে" else "Finish each video to receive your reward",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { scope.launch { loadStatus() } },
                    modifier = Modifier.testTag("watch_ads_refresh_btn"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = strings.refresh)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF0A3A2B), Color(0xFF0D5C43), Color(0xFF0E4D64)),
                        )
                    )
                    .padding(20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusChip(
                            text = if (isBn) "বাকি: $remainingAds / $dailyLimit" else "Left: $remainingAds / $dailyLimit",
                            color = if (limitReached) RoseError else ElectricEmerald,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            LeafTokenIcon(size = 16.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "+${AppConstants.formatCoins(rewardLeaves)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF3D9A4),
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayCircle,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "ভিডিও দেখে আয় করুন" else "Watch Short Videos",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Text(
                                text = if (isBn) {
                                    "প্রতিটি সম্পূর্ণ ভিডিওর জন্য +${AppConstants.formatCoins(rewardLeaves)}"
                                } else {
                                    "Earn +${AppConstants.formatCoins(rewardLeaves)} per completed video"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFD9F3E7),
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { (watchedCount.toFloat() / dailyLimit.toFloat()).coerceIn(0f, 1f) },
                            color = Color(0xFF7FE0B6),
                            trackColor = Color.White.copy(alpha = 0.22f),
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (isBn) "দেখা হয়েছে: $watchedCount / $dailyLimit" else "Watched: $watchedCount / $dailyLimit",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                            if (resetRemainingSec > 0L) {
                                Text(
                                    text = if (isBn) {
                                        "রিসেট: ${AppConstants.formatCountdown(resetRemainingSec)}"
                                    } else {
                                        "Resets in ${AppConstants.formatCountdown(resetRemainingSec)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFF3D9A4),
                                )
                            }
                        }
                    }
                }
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ElectricEmerald)
                }
            } else {
                successMsg?.let { msg ->
                    GlassCard(accentBorder = ElectricEmerald, elevation = 4.dp, contentPadding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ElectricEmerald, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(msg, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                errorMsg?.let { msg ->
                    GlassCard(accentBorder = RoseError, elevation = 4.dp, contentPadding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = RoseError, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(msg, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                if (inCooldown) {
                    GlassCard(accentBorder = AmberGold, elevation = 4.dp, contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Timer, contentDescription = null, tint = AmberGold)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = if (isBn) "পরবর্তী ভিডিওর জন্য অপেক্ষা করুন" else "Next video unlocks shortly",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            StatusChip(text = "${cooldownSec}s", color = AmberGold)
                        }
                    }
                }

                GlassCard(elevation = 6.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(20.dp))
                            Text(
                                text = if (isBn) "নিয়মাবলী" else "How It Works",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = if (isBn) {
                                "• প্রতিটি ভিডিও সম্পূর্ণ শেষ না করলে কোনো রিওয়ার্ড যোগ হবে না।\n• মাঝপথে বন্ধ করলে রিওয়ার্ড বাতিল হবে।\n• প্রতিটি ভিডিওর পর নির্দিষ্ট সময় বিরতি থাকবে ও সময়মতো রিসেট হবে।"
                            } else {
                                "• You must finish the entire video ad to receive your reward.\n• Closing or skipping early pays no reward.\n• Cooldown and daily reset apply automatically."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Spacer(Modifier.height(4.dp))

                        Button(
                            onClick = {
                                errorMsg = null
                                successMsg = null
                                adStartMs = System.currentTimeMillis()
                                showAdGate = true
                            },
                            enabled = canWatch,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("watch_ads_start_btn"),
                        ) {
                            if (isClaiming) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        limitReached -> if (isBn) "আজকের সব ভিডিও শেষ" else "Daily Limit Reached"
                                        inCooldown -> if (isBn) "${cooldownSec}s অপেক্ষা করুন" else "Wait ${cooldownSec}s"
                                        else -> if (isBn) "ভিডিও দেখুন (+${AppConstants.formatCoins(rewardLeaves)})" else "Watch Video (+${AppConstants.formatCoins(rewardLeaves)})"
                                    },
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                // Visual progress slots (e.g. 1..10)
                if (dailyLimit <= 20) {
                    GlassCard(elevation = 4.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (isBn) "ভিডিও অগ্রগতি" else "Video Progress",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            val rows = (1..dailyLimit).chunked(5)
                            rows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    rowItems.forEach { idx ->
                                        val done = idx <= watchedCount
                                        val isCurrent = idx == watchedCount + 1 && !limitReached
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = when {
                                                done -> ElectricEmerald.copy(alpha = 0.2f)
                                                isCurrent -> CyberCyan.copy(alpha = 0.18f)
                                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                            },
                                            modifier = Modifier.weight(1f).height(44.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                if (done) {
                                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ElectricEmerald, modifier = Modifier.size(20.dp))
                                                } else {
                                                    Text(
                                                        text = "#$idx",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (isCurrent) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        textAlign = TextAlign.Center,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    repeat(5 - rowItems.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }

    if (showAdGate) {
        RewardedAdGateDialog(
            adNetwork = adNetwork,
            rewardPreviewCoins = rewardLeaves,
            adAppId = adAppId,
            onDismissCancelled = { reason ->
                showAdGate = false
                errorMsg = reason?.takeIf { it.isNotBlank() } ?: if (isBn) {
                    "ভিডিও সম্পূর্ণ দেখেননি — কোনো রিওয়ার্ড যোগ হয়নি।"
                } else {
                    "Video ad was not completed — no reward credited."
                }
            },
            onAdCompleted = {
                val watchedSec = ((System.currentTimeMillis() - adStartMs) / 1000L).coerceAtLeast(0L)
                showAdGate = false
                scope.launch {
                    isClaiming = true
                    errorMsg = null
                    successMsg = null
                    val body = JSONObject()
                        .put("adCompleted", true)
                        .put("watchDurationSec", watchedSec)
                    BackendApiClient.post("/api/ads/watch-reward", body)
                        .onSuccess { json ->
                            if (json.optBoolean("ok", false)) {
                                val gained = json.optLong("rewardLeaves", rewardLeaves)
                                watchedCount = json.optInt("watchedCount", watchedCount + 1)
                                dailyLimit = json.optInt("dailyLimit", dailyLimit)
                                cooldownSec = json.optLong("cooldownRemainingSec", 0L).coerceAtLeast(0L)
                                resetRemainingSec = json.optLong("resetRemainingSec", resetRemainingSec).coerceAtLeast(0L)
                                successMsg = if (isBn) {
                                    "ধন্যবাদ! +${AppConstants.formatCoins(gained)} আপনার ব্যালেন্সে যোগ হয়েছে।"
                                } else {
                                    "Completed! +${AppConstants.formatCoins(gained)} credited to your balance."
                                }
                            } else {
                                errorMsg = json.optString("error").ifBlank {
                                    if (isBn) "রিওয়ার্ড যোগ করা যায়নি।" else "Could not credit reward."
                                }
                                val rem = json.optLong("cooldownRemainingSec", -1L)
                                if (rem >= 0L) cooldownSec = rem
                            }
                        }
                        .onFailure { err ->
                            errorMsg = err.message ?: if (isBn) "রিওয়ার্ড যোগ করা যায়নি।" else "Could not credit reward."
                        }
                    isClaiming = false
                }
            },
        )
    }
}
