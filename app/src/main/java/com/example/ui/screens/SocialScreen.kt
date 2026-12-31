package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.AnalyticsTracker
import com.example.core.AppConstants
import com.example.core.AppPreferences
import com.example.core.LocalStrings
import com.example.data.remote.BackendApiClient
import com.example.ui.components.CoinPill
import com.example.ui.components.GlassCard
import com.example.ui.components.SoftTextField
import com.example.ui.components.StatusChip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

private data class SocialAccountState(
    val igUsername: String,
    val status: String,
    val totalCompleted: Long,
    val totalLeavesEarned: Double,
    val lastError: String,
    val activeOrder: SocialActiveOrder?,
)

private fun parseSocialOrder(obj: JSONObject?): SocialActiveOrder? {
    if (obj == null) return null
    val oid = obj.optString("orderId").trim()
    if (oid.isBlank()) return null
    val rawUrl = obj.optString("url")
    val detectedKind = when {
        obj.optString("targetKind").isNotBlank() -> obj.optString("targetKind").uppercase()
        Regex("/(p|reel|reels|tv)/", RegexOption.IGNORE_CASE).containsMatchIn(rawUrl) -> "POST"
        else -> "PROFILE"
    }
    return SocialActiveOrder(
        orderId = oid,
        url = rawUrl,
        targetKind = detectedKind,
        action = obj.optString("action", ""),
        serviceId = obj.optString("serviceId"),
        serviceType = obj.optString("serviceType", "LIKE"),
        requestedType = obj.optString("requestedType", ""),
        rate = obj.optDouble("rate", 0.0),
        rewardLeaves = obj.optDouble("rewardLeaves", 0.0),
        status = obj.optString("status", "ASSIGNED"),
        isExam = obj.optBoolean("isExam", false),
        expiresAtMs = obj.optLong("expiresAtMs", 0L),
        retryAtMs = obj.optLong("retryAtMs", 0L),
    )
}

private fun parseSocialAccount(obj: JSONObject?): SocialAccountState? {
    if (obj == null) return null
    val ig = obj.optString("igUsername").trim()
    if (ig.isBlank()) return null
    return SocialAccountState(
        igUsername = ig,
        status = obj.optString("status", "EXAM"),
        totalCompleted = obj.optLong("totalCompleted", 0L),
        totalLeavesEarned = obj.optDouble("totalLeavesEarned", 0.0),
        lastError = obj.optString("lastError"),
        activeOrder = parseSocialOrder(obj.optJSONObject("activeOrder")),
    )
}

@Composable
fun SocialScreen(
    pageMode: SocialTaskPage = SocialTaskPage.LIKE,
    initialServiceId: String? = null,
    isOwner: Boolean = false,
    onSwitchPage: (SocialTaskPage) -> Unit = {},
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    val isBn = strings.isBengali
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isPreview = LocalInspectionMode.current

    val isLikePage = pageMode == SocialTaskPage.LIKE
    val pageAccent = if (isLikePage) SocialRoseColor else ElectricEmerald
    val targetFilterType = if (isLikePage) "LIKE" else "FOLLOW"
    val otherPage = if (isLikePage) SocialTaskPage.FOLLOW else SocialTaskPage.LIKE

    var highlightedServiceId by remember(initialServiceId, pageMode) {
        mutableStateOf(initialServiceId?.takeIf { it.isNotBlank() })
    }

    var isLoading by remember { mutableStateOf(true) }
    var isBusy by remember { mutableStateOf(false) }
    var isChecking by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }
    var enabled by remember { mutableStateOf(true) }
    var configured by remember { mutableStateOf(true) }

    var account by remember { mutableStateOf<SocialAccountState?>(null) }
    var services by remember { mutableStateOf<List<SocialServiceItem>>(emptyList()) }
    var socialHistory by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var showChangeAccount by remember { mutableStateOf(false) }
    var usernameInput by remember { mutableStateOf("") }

    var debugJson by remember { mutableStateOf<String?>(null) }
    var debugLoading by remember { mutableStateOf(false) }

    val prefs = remember(context) { AppPreferences(context) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var autoCheckAttempts by remember { mutableIntStateOf(0) }
    var autoRetryRemainingSec by remember { mutableIntStateOf(0) }
    var globalCooldownSec by remember {
        val rem = ((prefs.getSocialCooldownUntilMs() - System.currentTimeMillis()) / 1000L).toInt().coerceIn(0, 60)
        mutableIntStateOf(rem)
    }

    fun applyGlobalCooldown(seconds: Int) {
        val clamped = seconds.coerceIn(0, 60)
        if (clamped <= 0) return
        val until = System.currentTimeMillis() + clamped * 1000L
        if (until > prefs.getSocialCooldownUntilMs()) {
            prefs.setSocialCooldownUntilMs(until)
        }
        globalCooldownSec = maxOf(globalCooldownSec, clamped)
    }

    BackHandler { onBack() }

    fun copyText(label: String, value: String) {
        runCatching {
            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cb.setPrimaryClip(ClipData.newPlainText(label, value))
            feedbackMsg = if (isBn) "কপি হয়েছে!" else "Copied!"
        }
    }

    fun openExternalLink(rawUrl: String, forceChooser: Boolean = false) {
        val clean = rawUrl.trim()
        if (!(clean.startsWith("https://") || clean.startsWith("http://"))) {
            errorMsg = if (isBn) "অবৈধ লিংক: $clean" else "Invalid link: $clean"
            return
        }
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clean))
            if (forceChooser) {
                context.startActivity(Intent.createChooser(intent, if (isBn) "ব্রাউজার নির্বাচন করুন" else "Open with browser"))
            } else {
                context.startActivity(intent)
            }
        }.onFailure {
            errorMsg = if (isBn) "লিংক খোলা যায়নি — কপি করে ব্রাউজারে খুলুন।" else "Could not open link — copy and open in browser."
        }
    }

    suspend fun loadServices() {
        val feedRes = BackendApiClient.post("/api/social/feed", JSONObject())
        feedRes.onSuccess { json ->
            val tasksArr = json.optJSONArray("tasks")
            val parsedTasks = mutableListOf<SocialServiceItem>()
            if (tasksArr != null) {
                for (i in 0 until tasksArr.length()) {
                    val o = tasksArr.optJSONObject(i) ?: continue
                    val leaves = o.optDouble("rewardLeaves", 0.0)
                    if (leaves <= 0.0) continue // Genuine price only
                    parsedTasks += SocialServiceItem(
                        serviceId = o.optString("serviceId", o.optString("taskId")),
                        name = o.optString("name", "Instagram Task"),
                        serviceType = o.optString("serviceType", "LIKE").uppercase(),
                        action = o.optString("serviceType", "like").lowercase(),
                        description = "",
                        rate = o.optDouble("rate", 0.0),
                        rewardLeaves = leaves,
                        available = o.optLong("available", 0L),
                        delaySec = 0L,
                        holdDays = 0L,
                    )
                }
            }
            services = parsedTasks
            val histArr = json.optJSONArray("history")
            val parsedHist = mutableListOf<JSONObject>()
            if (histArr != null) {
                for (i in 0 until histArr.length()) {
                    histArr.optJSONObject(i)?.let { parsedHist += it }
                }
            }
            socialHistory = parsedHist
        }
    }

    suspend fun loadStatus() {
        isLoading = true
        errorMsg = null
        if (!BackendApiClient.awaitConfigured(6000L)) {
            configured = false
            isLoading = false
            errorMsg = if (isBn) "সোশ্যাল টাস্ক সাময়িকভাবে অনুপলব্ধ। কিছুক্ষণ পর আবার চেষ্টা করুন।" else "Social tasks are temporarily unavailable. Please try again shortly."
            return
        }
        BackendApiClient.post("/api/social/status", JSONObject())
            .onSuccess { json ->
                enabled = json.optBoolean("enabled", true)
                configured = json.optBoolean("configured", true)
                val parsedAcct = parseSocialAccount(json.optJSONObject("account"))
                account = parsedAcct
                usernameInput = parsedAcct?.igUsername.orEmpty()
                val serverRetry = json.optInt("retryAfter", 0).coerceIn(0, 60)
                if (serverRetry > 0) applyGlobalCooldown(serverRetry)
                val serverNow = json.optLong("serverNowMs", System.currentTimeMillis())
                nowMs = serverNow
                val active = parsedAcct?.activeOrder
                if (active != null && active.status == "ON_CHECK") {
                    autoRetryRemainingSec = ((active.retryAtMs - serverNow) / 1000L).toInt().coerceIn(1, 300)
                }
                if (enabled && configured) {
                    loadServices()
                }
            }
            .onFailure { err ->
                errorMsg = err.message ?: if (isBn) "সোশ্যাল ডেটা লোড করা যায়নি।" else "Failed to load social status."
            }
        isLoading = false
    }

    suspend fun runCheck(isAuto: Boolean) {
        if (isChecking || isBusy) return
        isChecking = true
        errorMsg = null
        if (!isAuto) feedbackMsg = null
        BackendApiClient.post("/api/social/check", JSONObject())
            .onSuccess { json ->
                if (json.has("error") && json.optString("state").isBlank()) {
                    errorMsg = json.optString("error")
                    autoRetryRemainingSec = 0
                    return@onSuccess
                }
                val parsedAcct = parseSocialAccount(json.optJSONObject("account"))
                if (parsedAcct != null) account = parsedAcct
                when (json.optString("state")) {
                    "ON_CHECK" -> {
                        val waitSec = json.optInt("retryAfter", 20).coerceIn(15, 300)
                        autoCheckAttempts++
                        autoRetryRemainingSec = if (autoCheckAttempts < 8) waitSec else 0
                        feedbackMsg = if (isBn) {
                            if (autoCheckAttempts < 8) "যাচাই চলছে — ${waitSec} সেকেন্ড পর আবার স্বয়ংক্রিয়ভাবে চেক হবে।"
                            else "যাচাই এখনো চলছে। কিছুক্ষণ পর আবার ম্যানুয়ালি চেক করুন।"
                        } else {
                            if (autoCheckAttempts < 8) "Verifying — auto-checking again in ${waitSec}s."
                            else "Still verifying. Tap Check Now in a moment."
                        }
                    }
                    "PAID" -> {
                        autoCheckAttempts = 0
                        autoRetryRemainingSec = 0
                        applyGlobalCooldown(maxOf(json.optInt("retryAfter", 5), 5))
                        val earned = json.optDouble("leaves", 0.0)
                        if (!json.optBoolean("alreadyCredited", false)) {
                            AnalyticsTracker.logSocialEvent("paid", targetFilterType.lowercase(), earned)
                        }
                        val earnedStr = AppConstants.formatCoins(earned)
                        feedbackMsg = if (json.optBoolean("alreadyCredited", false)) {
                            if (isBn) "এই টাস্কের রিওয়ার্ড আগেই যোগ হয়েছে।" else "Reward for this task was already credited."
                        } else {
                            if (isBn) "কনফার্ম হয়েছে! +$earnedStr আপনার ব্যালেন্সে যোগ হয়েছে।" else "Confirmed! +$earnedStr credited to your balance."
                        }
                    }
                    "CONFIRMED_EXAM" -> {
                        autoCheckAttempts = 0
                        autoRetryRemainingSec = 0
                        applyGlobalCooldown(maxOf(json.optInt("retryAfter", 5), 5))
                        AnalyticsTracker.logSocialEvent("exam_confirmed", targetFilterType.lowercase())
                        feedbackMsg = if (isBn) "Instagram অ্যাকাউন্ট ভেরিফাই হয়েছে! এখন পেইড টাস্ক করতে পারবেন।" else "Instagram account verified! You can now do paid tasks."
                        loadServices()
                    }
                    "FAILED" -> {
                        autoCheckAttempts = 0
                        autoRetryRemainingSec = 0
                        applyGlobalCooldown(maxOf(json.optInt("retryAfter", 5), 5))
                        errorMsg = json.optString("message").ifBlank {
                            if (isBn) "কাজটি যাচাই করা যায়নি, কোনো রিওয়ার্ড যোগ হয়নি।" else "Action could not be verified — no reward credited."
                        }
                    }
                    else -> autoRetryRemainingSec = 0
                }
            }
            .onFailure { err ->
                errorMsg = err.message ?: if (isBn) "চেক করা যায়নি।" else "Check failed."
                autoRetryRemainingSec = 0
            }
        isChecking = false
    }

    LaunchedEffect(Unit) { loadStatus() }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
            val prefRem = ((prefs.getSocialCooldownUntilMs() - nowMs) / 1000L).toInt().coerceIn(0, 60)
            globalCooldownSec = prefRem
            if (autoRetryRemainingSec > 0) autoRetryRemainingSec--
        }
    }

    val activeOrder = account?.activeOrder
    LaunchedEffect(activeOrder?.orderId, activeOrder?.status, autoRetryRemainingSec, autoCheckAttempts) {
        if (activeOrder != null && activeOrder.status == "ON_CHECK" && autoRetryRemainingSec == 0 && autoCheckAttempts in 1..7 && !isChecking) {
            runCheck(isAuto = true)
        }
    }
    LaunchedEffect(activeOrder?.orderId, activeOrder?.status) {
        if (activeOrder != null && activeOrder.status == "ON_CHECK" && autoCheckAttempts == 0 && activeOrder.retryAtMs <= System.currentTimeMillis()) {
            runCheck(isAuto = true)
        }
    }

    // Unified feed: show BOTH Likes & Follows together (no toggle, genuine prices only)
    val pageServices = remember(services, highlightedServiceId) {
        val hi = highlightedServiceId
        val valid = services.filter { it.rewardLeaves > 0.0 && it.available > 0L }
        if (hi == null) {
            valid.sortedByDescending { it.rewardLeaves }
        } else {
            valid.sortedWith(
                compareByDescending<SocialServiceItem> { it.serviceId == hi }
                    .thenByDescending { it.rewardLeaves }
            )
        }
    }
    val totalSpots = remember(pageServices) { pageServices.sumOf { it.available } }
    val topReward = remember(pageServices) { pageServices.maxOfOrNull { it.rewardLeaves } ?: 0.0 }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Dedicated Page Top Bar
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
                    modifier = Modifier.testTag("social_back_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = if (isBn) "পিছনে" else "Back",
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "সোশ্যাল টাস্ক (Instagram)" else "Instagram Social Tasks",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (isBn) "লাইক ও ফলো — সব টাস্ক একসাথে" else "All Likes & Follows in one feed",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isOwner) {
                    IconButton(
                        onClick = {
                            if (debugLoading) return@IconButton
                            scope.launch {
                                debugLoading = true
                                errorMsg = null
                                BackendApiClient.post("/api/social/debug", JSONObject())
                                    .onSuccess { json -> debugJson = json.toString(2) }
                                    .onFailure { err -> errorMsg = err.message ?: "Debug failed" }
                                debugLoading = false
                            }
                        },
                        modifier = Modifier.testTag("social_debug_btn"),
                    ) {
                        if (debugLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Filled.BugReport,
                                contentDescription = "Inspect API Response",
                                tint = AmberGold,
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { scope.launch { loadStatus() } },
                    modifier = Modifier.testTag("social_refresh_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = if (isBn) "রিফ্রেশ" else "Refresh",
                    )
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
            // Dedicated Hero Banner for Like vs Follow page
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .shadow(8.dp, RoundedCornerShape(22.dp), spotColor = pageAccent.copy(alpha = 0.28f))
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (isLikePage) Color(0xFF281227) else Color(0xFF0A2A20)),
            ) {
                val previewPainter = if (isPreview) painterResource(R.drawable.img_earn_social_bg) else null
                AsyncImage(
                    model = R.drawable.img_earn_social_bg,
                    contentDescription = null,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                if (isLikePage) listOf(Color(0xEE1D0F1E), Color(0xBD291224), Color(0x281D0F1E))
                                else listOf(Color(0xEE082118), Color(0xBD0D3125), Color(0x28082118))
                            )
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(shape = CircleShape, color = pageAccent.copy(alpha = 0.28f)) {
                            Text(
                                text = if (isBn) "লাইক ও ফলো" else "Likes & Follows",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                    Column {
                        Text(
                            text = if (isBn) "সব উপলব্ধ সোশ্যাল টাস্ক" else "All Available Social Tasks",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isBn) {
                                "${pageServices.size}টি টাস্ক • $totalSpots স্পট বাকি • সর্বোচ্চ +${AppConstants.formatCoins(topReward)}"
                            } else {
                                "${pageServices.size} tasks • $totalSpots spots left • Up to +${AppConstants.formatCoins(topReward)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFEFF5F1),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = pageAccent)
                }
            } else if (!enabled || !configured) {
                GlassCard(accentBorder = AmberGold, elevation = 6.dp) {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = AmberGold, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (!enabled) {
                                if (isBn) "সোশ্যাল টাস্ক এখন সাময়িকভাবে বন্ধ আছে।" else "Social tasks are currently disabled."
                            } else {
                                if (isBn) "সোশ্যাল টাস্ক এখন সাময়িকভাবে অনুপলব্ধ। পরে আবার চেষ্টা করুন।" else "Social tasks are temporarily unavailable. Please check back soon."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                feedbackMsg?.let { msg ->
                    GlassCard(accentBorder = ElectricEmerald, elevation = 4.dp, contentPadding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ElectricEmerald, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(msg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                errorMsg?.let { msg ->
                    GlassCard(accentBorder = RoseError, elevation = 4.dp, contentPadding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = RoseError, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(msg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                if (globalCooldownSec > 0) {
                    GlassCard(accentBorder = AmberGold, elevation = 3.dp, contentPadding = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (isBn) "গ্লোবাল কুলডাউন চলছে (Like ও Follow উভয়ের জন্য)" else "Global cooldown active (applies to Like & Follow)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            StatusChip(text = "${globalCooldownSec}s", color = AmberGold)
                        }
                    }
                }

                val acct = account
                if (acct == null || showChangeAccount) {
                    GlassCard(accentBorder = pageAccent, elevation = 7.dp) {
                        Text(
                            text = if (isBn) "আপনার Instagram অ্যাকাউন্ট লিংক করুন" else "Link Your Instagram Account",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (isBn) {
                                "শুধু পাবলিক ও সচল Instagram ইউজারনেম দিন। প্রতি ইউজার ১টি অ্যাকাউন্ট লিংক করতে পারবে।"
                            } else {
                                "Enter a public, active Instagram username. Each user can link 1 account."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        SoftTextField(
                            value = usernameInput,
                            onValueChange = { usernameInput = it.take(80) },
                            label = if (isBn) "Instagram ইউজারনেম" else "Instagram Username",
                            placeholder = "@your_username",
                            singleLine = true,
                            testTag = "social_ig_username_input",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (acct != null) {
                                OutlinedButton(
                                    onClick = { showChangeAccount = false },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) { Text(if (isBn) "বাতিল" else "Cancel") }
                            }
                            Button(
                                onClick = {
                                    if (usernameInput.isBlank() || isBusy) return@Button
                                    scope.launch {
                                        isBusy = true
                                        errorMsg = null
                                        feedbackMsg = null
                                        BackendApiClient.post("/api/social/link", JSONObject().put("username", usernameInput.trim()))
                                            .onSuccess { json ->
                                                if (json.has("error")) {
                                                    errorMsg = json.optString("error")
                                                    val retry = json.optInt("retryAfter", 0).coerceIn(0, 60)
                                                    if (retry > 0) applyGlobalCooldown(retry)
                                                } else {
                                                    account = parseSocialAccount(json.optJSONObject("account"))
                                                    showChangeAccount = false
                                                    feedbackMsg = if (isBn) "Instagram অ্যাকাউন্ট লিংক হয়েছে!" else "Instagram account linked!"
                                                    if (services.isEmpty()) loadServices()
                                                }
                                            }
                                            .onFailure { err -> errorMsg = err.message }
                                        isBusy = false
                                    }
                                },
                                enabled = !isBusy && usernameInput.isNotBlank(),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = pageAccent),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("social_link_btn"),
                            ) {
                                if (isBusy) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                else Text(if (isBn) "লিংক করুন" else "Link Account", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    val statusColor = when (acct.status.uppercase()) {
                        "CONFIRMED" -> ElectricEmerald
                        "FAILED" -> RoseError
                        else -> AmberGold
                    }
                    val statusText = when (acct.status.uppercase()) {
                        "CONFIRMED" -> if (isBn) "ভেরিফায়েড" else "Verified"
                        "PENDING" -> if (isBn) "চেক চলছে" else "Checking"
                        "FAILED" -> if (isBn) "ফেল" else "Failed"
                        else -> if (isBn) "এক্সাম বাকি" else "Exam Needed"
                    }

                    GlassCard(accentBorder = statusColor, elevation = 5.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "@${acct.igUsername}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (acct.status.equals("CONFIRMED", true)) {
                                        Spacer(Modifier.width(6.dp))
                                        Icon(Icons.Filled.Verified, contentDescription = null, tint = ElectricEmerald, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (isBn) "সম্পন্ন: ${acct.totalCompleted} • মোট আয়: ${AppConstants.formatCoins(acct.totalLeavesEarned)}"
                                    else "Done: ${acct.totalCompleted} • Earned: ${AppConstants.formatCoins(acct.totalLeavesEarned)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusChip(text = statusText, color = statusColor)
                            IconButton(
                                onClick = {
                                    usernameInput = acct.igUsername
                                    showChangeAccount = true
                                },
                                modifier = Modifier.testTag("social_change_ig_btn"),
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = if (isBn) "পরিবর্তন" else "Change", modifier = Modifier.size(20.dp))
                            }
                        }
                        if (acct.lastError.isNotBlank() && acct.activeOrder == null) {
                            Spacer(Modifier.height(8.dp))
                            Text(acct.lastError, style = MaterialTheme.typography.bodySmall, color = RoseError)
                        }
                    }

                    val curOrder = acct.activeOrder
                    if (curOrder != null) {
                        SocialActiveOrderCard(
                            curOrder = curOrder,
                            isBn = isBn,
                            nowMs = nowMs,
                            autoRetryRemainingSec = autoRetryRemainingSec,
                            isChecking = isChecking,
                            isBusy = isBusy,
                            onOpenOriginal = { url -> openExternalLink(url, forceChooser = false) },
                            onOpenCleanBrowser = { url -> openExternalLink(url, forceChooser = true) },
                            onCopyLink = { url -> copyText("Instagram task link", url) },
                            onVerify = {
                                autoCheckAttempts = 0
                                scope.launch { runCheck(isAuto = false) }
                            },
                            onSkip = {
                                scope.launch {
                                    isBusy = true
                                    errorMsg = null
                                    BackendApiClient.post("/api/social/skip", JSONObject().put("reason", "ignore"))
                                        .onSuccess { json ->
                                            if (json.has("error")) {
                                                errorMsg = json.optString("error")
                                            } else {
                                                account = parseSocialAccount(json.optJSONObject("account"))
                                                autoRetryRemainingSec = 0
                                                autoCheckAttempts = 0
                                                applyGlobalCooldown(maxOf(json.optInt("retryAfter", 5), 5))
                                                feedbackMsg = if (isBn) "টাস্ক স্কিপ হয়েছে। অন্য টাস্ক নিতে পারেন।" else "Task skipped. Pick another task."
                                            }
                                        }
                                        .onFailure { err -> errorMsg = err.message ?: if (isBn) "স্কিপ করা যায়নি।" else "Skip failed." }
                                    isBusy = false
                                }
                            },
                            onBrokenLink = {
                                scope.launch {
                                    isBusy = true
                                    errorMsg = null
                                    val ord = activeOrder ?: run {
                                        isBusy = false
                                        return@launch
                                    }
                                    BackendApiClient.post(
                                        "/api/social/mark-broken",
                                        JSONObject()
                                            .put("orderId", ord.orderId)
                                            .put("taskId", ord.serviceId.ifBlank { ord.orderId })
                                            .put("serviceType", ord.serviceType),
                                    )
                                    BackendApiClient.post("/api/social/skip", JSONObject().put("reason", "cancel"))
                                        .onSuccess { json ->
                                            account = parseSocialAccount(json.optJSONObject("account"))
                                            autoRetryRemainingSec = 0
                                            autoCheckAttempts = 0
                                            applyGlobalCooldown(maxOf(json.optInt("retryAfter", 5), 5))
                                            feedbackMsg = if (isBn) "ভাঙা লিংক রিপোর্ট করা হয়েছে এবং লুকানো হয়েছে।" else "Broken link reported and hidden."
                                            loadServices()
                                        }
                                        .onFailure { err -> errorMsg = err.message ?: if (isBn) "রিপোর্ট করা যায়নি।" else "Report failed." }
                                    isBusy = false
                                }
                            },
                        )
                        val currentOrd = activeOrder
                        if (currentOrd != null && !currentOrd.isExam && currentOrd.rewardLeaves > 0.0) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        isBusy = true
                                        errorMsg = null
                                        val payload = JSONObject()
                                            .put("orderId", currentOrd.orderId)
                                            .put("taskId", currentOrd.serviceId.ifBlank { currentOrd.orderId })
                                            .put("igUsername", acct.igUsername)
                                            .put("serviceType", currentOrd.serviceType)
                                            .put("url", currentOrd.url)
                                            .put("rate", currentOrd.rate)
                                            .put("rewardLeaves", currentOrd.rewardLeaves)
                                        BackendApiClient.post("/api/social/submit", payload)
                                            .onSuccess {
                                                account = account?.copy(activeOrder = null)
                                                feedbackMsg = if (isBn) {
                                                    "সাবমিট সম্পন্ন! ১৫ মিনিট পর স্বয়ংক্রিয়ভাবে যাচাই হবে।"
                                                } else {
                                                    "Submitted! Automatic verification starts in 15 min."
                                                }
                                                loadServices()
                                            }
                                            .onFailure { err -> errorMsg = err.message }
                                        isBusy = false
                                    }
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("social_submit_auto_verify_btn"),
                            ) {
                                Text(if (isBn) "কাজ শেষ — অটো ভেরিফাইয়ের জন্য সাবমিট" else "Done — Submit for Auto Verification")
                            }
                        }
                    } else {
                        if (!acct.status.equals("CONFIRMED", true)) {
                            GlassCard(accentBorder = AmberGold, elevation = 6.dp) {
                                Text(
                                    text = if (isBn) "প্রথম লাইক কনফার্মেশন এক্সাম" else "First-Like Confirmation Exam",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (isBn) {
                                        "নতুন Instagram অ্যাকাউন্ট দিয়ে সব পেইড টাস্ক চালু করতে ১টি লাইক কনফার্ম করুন।"
                                    } else {
                                        "Complete 1 quick like confirmation to unlock all paid Instagram tasks."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        scope.launch {
                                            isBusy = true
                                            errorMsg = null
                                            val firstLikeId = services.firstOrNull { it.serviceType == "LIKE" }?.serviceId.orEmpty()
                                            val body = JSONObject()
                                                .put("serviceId", firstLikeId)
                                                .put("serviceType", "LIKE")
                                                .put("isExam", true)
                                                .put("preferExamPost", true)
                                            BackendApiClient.post("/api/social/order", body)
                                                .onSuccess { json ->
                                                    if (json.has("error")) {
                                                        errorMsg = json.optString("error")
                                                        val retry = json.optInt("retryAfter", 0).coerceIn(0, 60)
                                                        if (retry > 0) applyGlobalCooldown(retry)
                                                    } else if (json.optBoolean("alreadyConfirmed", false)) {
                                                        account = parseSocialAccount(json.optJSONObject("account"))
                                                        feedbackMsg = if (isBn) "আপনার Instagram অ্যাকাউন্ট আগেই ভেরিফাই হয়েছে!" else "Your Instagram account is already verified!"
                                                    } else {
                                                        account = parseSocialAccount(json.optJSONObject("account"))
                                                    }
                                                }
                                                .onFailure { err -> errorMsg = err.message }
                                            isBusy = false
                                        }
                                    },
                                    enabled = !isBusy && globalCooldownSec == 0,
                                    colors = ButtonDefaults.buttonColors(containerColor = AmberGold),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("social_start_exam_btn"),
                                ) {
                                    Text(
                                        text = if (globalCooldownSec > 0) "${globalCooldownSec}s" else (if (isBn) "কনফার্মেশন এক্সাম শুরু করুন" else "Start Confirmation Exam"),
                                        color = Color(0xFF231802),
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }

                        if (pageServices.isEmpty()) {
                            GlassCard(elevation = 4.dp) {
                                Text(
                                    text = if (isLikePage) {
                                        if (isBn) "এই মুহূর্তে কোনো Instagram লাইক টাস্ক নেই। একটু পরে রিফ্রেশ করুন।" else "No Instagram Like tasks available right now. Refresh shortly."
                                    } else {
                                        if (isBn) "এই মুহূর্তে কোনো Instagram ফলো টাস্ক নেই। একটু পরে রিফ্রেশ করুন।" else "No Instagram Follow tasks available right now. Refresh shortly."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        } else {
                            pageServices.forEach { svc ->
                                val isHighlighted = svc.serviceId == highlightedServiceId
                                val hasSpots = svc.available > 0L
                                GlassCard(
                                    accentBorder = if (isHighlighted) AmberGold else pageAccent.copy(alpha = 0.65f),
                                    elevation = if (isHighlighted) 9.dp else 5.dp,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(pageAccent.copy(alpha = 0.16f)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                val isTaskFollow = svc.serviceType.equals("FOLLOW", ignoreCase = true)
                                                Icon(
                                                    imageVector = if (isTaskFollow) Icons.Filled.PersonAdd else Icons.Filled.Favorite,
                                                    contentDescription = null,
                                                    tint = if (isTaskFollow) ElectricEmerald else SocialRoseColor,
                                                    modifier = Modifier.size(22.dp),
                                                )
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = svc.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = "ID #${svc.serviceId} • ${if (svc.serviceType.equals("FOLLOW", true)) "follow" else "like"}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        CoinPill("+${AppConstants.formatCoins(svc.rewardLeaves)}")
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = (if (hasSpots) ElectricEmerald else RoseError).copy(alpha = 0.12f),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                                Text(
                                                    text = if (isBn) "বাকি স্পট" else "Spots Left",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Text(
                                                    text = if (hasSpots) "${svc.available}" else (if (isBn) "০ (শেষ)" else "0 (Empty)"),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (hasSpots) ElectricEmerald else RoseError,
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = AmberGold.copy(alpha = 0.14f),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                                Text(
                                                    text = if (isBn) "কত পাবে" else "Reward",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Text(
                                                    text = formatSocialUsdRate(svc.rate),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = AmberGold,
                                                )
                                            }
                                        }
                                        if (svc.delaySec > 0L || svc.holdDays > 0L) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier.weight(0.9f),
                                            ) {
                                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                                    Text(
                                                        text = if (svc.holdDays > 0L) (if (isBn) "হোল্ড" else "Hold") else (if (isBn) "বিরতি" else "Delay"),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                    Text(
                                                        text = if (svc.holdDays > 0L) "${svc.holdDays}d" else "${svc.delaySec}s",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (svc.description.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = svc.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Button(
                                        onClick = {
                                            highlightedServiceId = null
                                            scope.launch {
                                                isBusy = true
                                                errorMsg = null
                                                feedbackMsg = null
                                                val body = JSONObject()
                                                    .put("serviceId", svc.serviceId)
                                                    .put("serviceType", svc.serviceType)
                                                    .put("estimatedRate", svc.rate)
                                                    .put("isExam", !acct.status.equals("CONFIRMED", true))
                                                    .put("preferExamPost", false)
                                                BackendApiClient.post("/api/social/order", body)
                                                    .onSuccess { json ->
                                                        if (json.has("error")) {
                                                            errorMsg = json.optString("error")
                                                            val retry = json.optInt("retryAfter", 0)
                                                            if (retry > 0) applyGlobalCooldown(retry)
                                                        } else {
                                                            account = parseSocialAccount(json.optJSONObject("account"))
                                                            autoCheckAttempts = 0
                                                            autoRetryRemainingSec = 0
                                                        }
                                                    }
                                                    .onFailure { err -> errorMsg = err.message }
                                                isBusy = false
                                            }
                                        },
                                        enabled = !isBusy && globalCooldownSec == 0 && hasSpots,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = pageAccent),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("social_start_service_${svc.serviceId}"),
                                    ) {
                                        Text(
                                            when {
                                                !hasSpots -> if (isBn) "এখন কোনো স্পট নেই" else "No Spots Available"
                                                globalCooldownSec > 0 -> if (isBn) "${globalCooldownSec} সেকেন্ড অপেক্ষা করুন" else "Wait ${globalCooldownSec}s"
                                                else -> if (isBn) "এই টাস্ক নিন (+${AppConstants.formatCoins(svc.rewardLeaves)})" else "Take Task (+${AppConstants.formatCoins(svc.rewardLeaves)})"
                                            },
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Unified Social Task History (PENDING / APPROVED / REJECTED / BROKEN / FAILED)
            if (!isLoading) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isBn) "সোশ্যাল টাস্ক হিস্টোরি" else "Task History",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (socialHistory.isEmpty()) {
                    GlassCard(elevation = 3.dp) {
                        Text(
                            text = if (isBn) "এখনও কোনো সোশ্যাল টাস্ক হিস্টোরি নেই।" else "No social task history yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    socialHistory.take(40).forEach { item ->
                        val status = item.optString("status", "PENDING").uppercase()
                        val reward = item.optDouble("rewardLeaves", 0.0)
                        val kind = item.optString("serviceType", "LIKE").uppercase()
                        val details = item.optString("details", "")
                        val tsMs = item.optLong("createdAtMs", 0L)
                        val badgeColor = when (status) {
                            "APPROVED" -> ElectricEmerald
                            "REJECTED", "FAILED", "BROKEN" -> RoseError
                            else -> AmberGold
                        }
                        val timeText = if (tsMs > 0L) com.example.core.AppConstants.formatDateTime(java.util.Date(tsMs)) else ""
                        GlassCard(cornerRadius = 16.dp, contentPadding = PaddingValues(12.dp), elevation = 3.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (kind == "FOLLOW") (if (isBn) "Instagram ফলো" else "Instagram Follow") else (if (isBn) "Instagram লাইক" else "Instagram Like"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (details.isNotBlank()) {
                                        Text(
                                            text = details,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (timeText.isNotBlank()) {
                                        Text(
                                            text = timeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    StatusChip(text = status, color = badgeColor)
                                    if (reward > 0.0) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "+${AppConstants.formatCoins(reward)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (status == "APPROVED") ElectricEmerald else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }

    // Owner-only live redacted API response inspector
    debugJson?.let { raw ->
        AlertDialog(
            onDismissRequest = { debugJson = null },
            title = { Text("PR.Social Live Response") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    SelectionContainer {
                        Text(
                            text = raw,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { copyText("PR.Social Debug JSON", raw) },
                    modifier = Modifier.testTag("social_debug_copy_btn"),
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isBn) "কপি" else "Copy")
                }
            },
            dismissButton = {
                TextButton(onClick = { debugJson = null }) {
                    Text(if (isBn) "বন্ধ" else "Close")
                }
            },
        )
    }
}
