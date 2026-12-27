package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.AppConstants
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

private val SocialAccentRose = Color(0xFFE0569C)

private data class SocialActiveOrder(
    val orderId: String,
    val url: String,
    val targetKind: String,
    val serviceId: String,
    val serviceType: String,
    val rate: Double,
    val rewardLeaves: Long,
    val status: String,
    val isExam: Boolean,
    val expiresAtMs: Long,
    val retryAtMs: Long,
)

private data class SocialAccountState(
    val igUsername: String,
    val status: String,
    val totalCompleted: Long,
    val totalLeavesEarned: Long,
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
        serviceId = obj.optString("serviceId"),
        serviceType = obj.optString("serviceType", "LIKE"),
        rate = obj.optDouble("rate", 0.0),
        rewardLeaves = obj.optLong("rewardLeaves", 0L),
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
        totalLeavesEarned = obj.optLong("totalLeavesEarned", 0L),
        lastError = obj.optString("lastError"),
        activeOrder = parseSocialOrder(obj.optJSONObject("activeOrder")),
    )
}

@Composable
fun SocialScreen(
    initialServiceId: String? = null,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    val isBn = strings.isBengali
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isPreview = LocalInspectionMode.current
    var highlightedServiceId by remember(initialServiceId) { mutableStateOf(initialServiceId?.takeIf { it.isNotBlank() }) }

    var isLoading by remember { mutableStateOf(true) }
    var isBusy by remember { mutableStateOf(false) }
    var isChecking by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }
    var enabled by remember { mutableStateOf(true) }
    var configured by remember { mutableStateOf(true) }

    var account by remember { mutableStateOf<SocialAccountState?>(null) }
    var services by remember { mutableStateOf<List<SocialServiceItem>>(emptyList()) }
    var filterMode by remember { mutableStateOf("ALL") } // ALL, LIKE, FOLLOW
    var showChangeAccount by remember { mutableStateOf(false) }
    var usernameInput by remember { mutableStateOf("") }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var autoCheckAttempts by remember { mutableIntStateOf(0) }
    var autoRetryRemainingSec by remember { mutableIntStateOf(0) }
    var globalCooldownSec by remember { mutableIntStateOf(0) }

    BackHandler { onBack() }

    fun openExternalLink(rawUrl: String) {
        val clean = rawUrl.trim()
        if (clean.startsWith("https://") || clean.startsWith("http://")) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(clean)))
            }
        }
    }

    suspend fun loadServices() {
        val svcRes = BackendApiClient.post("/api/social/services", JSONObject())
        svcRes.onSuccess { json ->
            if (json.has("error")) {
                val retry = json.optInt("retryAfter", 0)
                if (retry > 0) globalCooldownSec = retry.coerceAtMost(300)
                return@onSuccess
            }
            services = parseSocialServicesJson(json)
        }
    }

    suspend fun loadStatus() {
        isLoading = true
        errorMsg = null
        if (!BackendApiClient.isConfigured()) {
            configured = false
            isLoading = false
            errorMsg = if (isBn) "সার্ভার কনফিগারেশন এখনো সম্পন্ন হয়নি।" else "Backend server URL is not configured yet."
            return
        }
        val res = BackendApiClient.post("/api/social/status", JSONObject())
        res.onSuccess { json ->
            enabled = json.optBoolean("enabled", true)
            configured = json.optBoolean("configured", true)
            val parsedAcct = parseSocialAccount(json.optJSONObject("account"))
            account = parsedAcct
            usernameInput = parsedAcct?.igUsername.orEmpty()
            val serverRetry = json.optInt("retryAfter", 0).coerceIn(0, 300)
            if (serverRetry > 0) {
                globalCooldownSec = maxOf(globalCooldownSec, serverRetry)
            }
            val serverNow = json.optLong("serverNowMs", System.currentTimeMillis())
            nowMs = serverNow
            val active = parsedAcct?.activeOrder
            if (active != null && active.status == "ON_CHECK") {
                val left = ((active.retryAtMs - serverNow) / 1000L).toInt().coerceAtLeast(1)
                autoRetryRemainingSec = left.coerceAtMost(300)
            }
            if (enabled && configured) {
                loadServices()
            }
        }.onFailure { err ->
            errorMsg = err.message ?: if (isBn) "সোশ্যাল ডেটা লোড করা যায়নি।" else "Failed to load social status."
        }
        isLoading = false
    }

    suspend fun runCheck(isAuto: Boolean) {
        if (isChecking || isBusy) return
        isChecking = true
        errorMsg = null
        if (!isAuto) feedbackMsg = null
        val res = BackendApiClient.post("/api/social/check", JSONObject())
        res.onSuccess { json ->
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
                    val earned = json.optLong("leaves", 0L)
                    feedbackMsg = if (json.optBoolean("alreadyCredited", false)) {
                        if (isBn) "এই টাস্কের পাতা আগেই যোগ হয়েছে।" else "Leaves for this task were already credited."
                    } else {
                        if (isBn) "কনফার্ম হয়েছে! +$earned পাতা আপনার ব্যালেন্সে যোগ হয়েছে।" else "Confirmed! +$earned leaves credited to your balance."
                    }
                }
                "CONFIRMED_EXAM" -> {
                    autoCheckAttempts = 0
                    autoRetryRemainingSec = 0
                    feedbackMsg = if (isBn) "Instagram অ্যাকাউন্ট ভেরিফাই হয়েছে! এখন পেইড টাস্ক করতে পারবেন।" else "Instagram account verified! You can now do paid tasks."
                    loadServices()
                }
                "FAILED" -> {
                    autoCheckAttempts = 0
                    autoRetryRemainingSec = 0
                    errorMsg = json.optString("message").ifBlank {
                        if (isBn) "কাজটি যাচাই করা যায়নি, কোনো পাতা যোগ হয়নি।" else "Action could not be verified — no leaves credited."
                    }
                }
                else -> {
                    autoRetryRemainingSec = 0
                }
            }
        }.onFailure { err ->
            errorMsg = err.message ?: if (isBn) "চেক করা যায়নি।" else "Check failed."
            autoRetryRemainingSec = 0
        }
        isChecking = false
    }

    LaunchedEffect(Unit) {
        loadStatus()
    }

    // Live 1-second ticker for assignment expiry, retry countdown & global cooldown
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
            if (globalCooldownSec > 0) globalCooldownSec--
            if (autoRetryRemainingSec > 0) {
                autoRetryRemainingSec--
            }
        }
    }

    // Automatic re-check when ON_CHECK countdown reaches 0 (while screen stays open)
    val activeOrder = account?.activeOrder
    LaunchedEffect(activeOrder?.orderId, activeOrder?.status, autoRetryRemainingSec, autoCheckAttempts) {
        if (activeOrder != null && activeOrder.status == "ON_CHECK" && autoRetryRemainingSec == 0 && autoCheckAttempts in 1..7 && !isChecking) {
            runCheck(isAuto = true)
        }
    }
    // Also auto-trigger once on reopening screen if an ON_CHECK task's retryAtMs already passed
    LaunchedEffect(activeOrder?.orderId, activeOrder?.status) {
        if (activeOrder != null && activeOrder.status == "ON_CHECK" && autoCheckAttempts == 0 && activeOrder.retryAtMs <= System.currentTimeMillis()) {
            runCheck(isAuto = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Top App Bar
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
                        text = if (isBn) "সোশ্যাল টাস্ক (Instagram)" else "Social Tasks (Instagram)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (isBn) "ভেরিফাই হলেই অটো পাতা যোগ হবে" else "Auto-credits once PR.Social confirms",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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
            // Hero Banner matching internal game artwork style
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(116.dp)
                    .shadow(8.dp, RoundedCornerShape(22.dp), spotColor = SocialAccentRose.copy(alpha = 0.28f))
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF281227)),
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
                                listOf(Color(0xEE1D0F1E), Color(0xBD1D1723), Color(0x281D0F1E))
                            )
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(shape = CircleShape, color = SocialAccentRose.copy(alpha = 0.28f)) {
                        Text(
                            text = if (isBn) "শুধু Instagram" else "Instagram Only",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFCEE6),
                        )
                    }
                    Column {
                        Text(
                            text = if (isBn) "লাইক ও ফলো করে পাতা আয় করুন" else "Like & Follow to Earn Leaves",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isBn) "কাজ যাচাইয়ের সময় স্বয়ংক্রিয়ভাবে চেক চলবে" else "Auto-verifies in background while you wait",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFF3E2EC),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else if (!enabled || !configured) {
                GlassCard(accentBorder = AmberGold, elevation = 6.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = AmberGold, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (!enabled) {
                                if (isBn) "সোশ্যাল টাস্ক এখন সাময়িকভাবে বন্ধ আছে।" else "Social tasks are currently disabled."
                            } else {
                                if (isBn) "সার্ভারে PR.Social API টোকেন সেটআপ করা হয়নি।" else "PR.Social API token is not configured on the server yet."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                // Status Banners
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

                val acct = account
                if (acct == null || showChangeAccount) {
                    GlassCard(accentBorder = SocialAccentRose, elevation = 7.dp) {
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
                                ) {
                                    Text(if (isBn) "বাতিল" else "Cancel")
                                }
                            }
                            Button(
                                onClick = {
                                    if (usernameInput.isBlank() || isBusy) return@Button
                                    scope.launch {
                                        isBusy = true
                                        errorMsg = null
                                        feedbackMsg = null
                                        val payload = JSONObject().put("username", usernameInput.trim())
                                        BackendApiClient.post("/api/social/link", payload)
                                            .onSuccess { json ->
                                                if (json.has("error")) {
                                                    errorMsg = json.optString("error")
                                                    val retry = json.optInt("retryAfter", 0).coerceIn(0, 300)
                                                    if (retry > 0) globalCooldownSec = maxOf(globalCooldownSec, retry)
                                                } else {
                                                    account = parseSocialAccount(json.optJSONObject("account"))
                                                    showChangeAccount = false
                                                    feedbackMsg = if (isBn) "Instagram অ্যাকাউন্ট লিংক হয়েছে!" else "Instagram account linked!"
                                                    if (services.isEmpty()) {
                                                        loadServices()
                                                    }
                                                }
                                            }
                                            .onFailure { err -> errorMsg = err.message }
                                        isBusy = false
                                    }
                                },
                                enabled = !isBusy && usernameInput.isNotBlank(),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SocialAccentRose),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("social_link_btn"),
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                } else {
                                    Text(if (isBn) "লিংক করুন" else "Link Account")
                                }
                            }
                        }
                    }
                } else {
                    // Linked Account Summary Card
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

                    GlassCard(accentBorder = statusColor, elevation = 6.dp) {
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
                                    text = if (isBn) {
                                        "সম্পন্ন: ${acct.totalCompleted} • মোট আয়: ${acct.totalLeavesEarned} পাতা"
                                    } else {
                                        "Done: ${acct.totalCompleted} • Earned: ${acct.totalLeavesEarned} leaves"
                                    },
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

                    // Active Order Card (ASSIGNED / EXAM / ON_CHECK)
                    val curOrder = acct.activeOrder
                    if (curOrder != null) {
                        val remainingAssignSec = ((curOrder.expiresAtMs - nowMs) / 1000L).coerceAtLeast(0L)
                        val isOnCheck = curOrder.status == "ON_CHECK"
                        GlassCard(
                            accentBorder = if (isOnCheck) AmberGold else SocialAccentRose,
                            elevation = 8.dp,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = when {
                                        curOrder.serviceType == "EXAM_POST" -> if (isBn) "অ্যাকাউন্ট কনফার্মেশন লাইক" else "Account Verification Like"
                                        curOrder.serviceType == "FOLLOW" -> if (isBn) "Instagram ফলো টাস্ক" else "Instagram Follow Task"
                                        else -> if (isBn) "Instagram লাইক টাস্ক" else "Instagram Like Task"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                if (curOrder.rewardLeaves > 0L) {
                                    CoinPill("+${curOrder.rewardLeaves}")
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            val targetMismatch = (curOrder.serviceType == "LIKE" || curOrder.serviceType == "EXAM_POST") && curOrder.targetKind == "PROFILE"
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
                                    Text(
                                        text = "#${curOrder.orderId}",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Surface(shape = CircleShape, color = (if (curOrder.targetKind == "POST") ElectricEmerald else AmberGold).copy(alpha = 0.16f)) {
                                    Text(
                                        text = if (curOrder.targetKind == "POST") {
                                            if (isBn) "পোস্ট / রিল লিংক" else "Post / Reel"
                                        } else {
                                            if (isBn) "প্রোফাইল লিংক" else "Profile Link"
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (curOrder.targetKind == "POST") ElectricEmerald else AmberGold,
                                    )
                                }
                            }
                            if (targetMismatch) {
                                Spacer(Modifier.height(8.dp))
                                Surface(shape = RoundedCornerShape(12.dp), color = RoseError.copy(alpha = 0.14f)) {
                                    Text(
                                        text = if (isBn) {
                                            "সতর্কতা: এটি লাইক টাস্ক হলেও লিংকটি প্রোফাইল দেখাচ্ছে! ফলো না করে 'ভাঙা লিংক' চাপুন যাতে PR.Social লিংকটি বাদ দিয়ে নতুন টাস্ক দেয়।"
                                        } else {
                                            "Warning: This Like task points to a profile URL! Tap Broken Link to report & skip it instead of following."
                                        },
                                        modifier = Modifier.padding(10.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RoseError,
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (isOnCheck) {
                                    if (isBn) "PR.Social আপনার কাজ যাচাই করছে। কনফার্ম হলেই পাতা অটো যোগ হবে।"
                                    else "PR.Social is verifying your action. Leaves credit automatically once confirmed."
                                } else {
                                    if (isBn) "Instagram খুলে কাজটি সম্পন্ন করুন, তারপর ফিরে এসে ভেরিফাই করুন। লিংক না খুললে 'ভাঙা লিংক' চাপুন।"
                                    else "Open Instagram, complete the exact action, then verify. Tap Broken Link if the link is dead."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(8.dp))
                            if (!isOnCheck && remainingAssignSec > 0L) {
                                Text(
                                    text = (if (isBn) "সময় বাকি: " else "Time left: ") + AppConstants.formatCountdown(remainingAssignSec),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberGold,
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            if (isOnCheck && autoRetryRemainingSec > 0) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.HourglassTop, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isBn) "স্বয়ংক্রিয়ভাবে চেক হবে ${autoRetryRemainingSec} সেকেন্ড পর..." else "Auto-checking in ${autoRetryRemainingSec}s...",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AmberGold,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                                    color = AmberGold,
                                )
                                Spacer(Modifier.height(10.dp))
                            }
                            Button(
                                onClick = { openExternalLink(curOrder.url) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SocialAccentRose),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("social_open_ig_btn"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (isBn) "Instagram খুলুন" else "Open Instagram")
                            }
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    autoCheckAttempts = 0
                                    scope.launch { runCheck(isAuto = false) }
                                },
                                enabled = !isChecking && !isBusy && (!isOnCheck || autoRetryRemainingSec == 0),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("social_verify_btn"),
                            ) {
                                if (isChecking) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (isBn) "চেক হচ্ছে..." else "Checking...")
                                } else {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        when {
                                            isOnCheck && autoRetryRemainingSec > 0 ->
                                                if (isBn) "যাচাই চলছে (${autoRetryRemainingSec}s)" else "Verifying (${autoRetryRemainingSec}s)"
                                            isOnCheck ->
                                                if (isBn) "এখনই চেক করুন" else "Check Now"
                                            else ->
                                                if (isBn) "কাজ শেষ — চেক ও রিওয়ার্ড নিন" else "Done — Verify & Claim"
                                        }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            isBusy = true
                                            BackendApiClient.post("/api/social/skip", JSONObject().put("reason", "ignore"))
                                                .onSuccess { json ->
                                                    account = parseSocialAccount(json.optJSONObject("account"))
                                                    autoRetryRemainingSec = 0
                                                    autoCheckAttempts = 0
                                                }
                                            isBusy = false
                                        }
                                    },
                                    enabled = !isBusy && !isChecking,
                                    modifier = Modifier.testTag("social_skip_btn"),
                                ) {
                                    Icon(Icons.Filled.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "স্কিপ করুন" else "Skip")
                                }
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            isBusy = true
                                            BackendApiClient.post("/api/social/skip", JSONObject().put("reason", "cancel"))
                                                .onSuccess { json ->
                                                    account = parseSocialAccount(json.optJSONObject("account"))
                                                    autoRetryRemainingSec = 0
                                                    autoCheckAttempts = 0
                                                    feedbackMsg = if (isBn) "ভাঙা লিংক PR.Social-এ রিপোর্ট করা হয়েছে। নতুন টাস্ক নিতে পারেন।" else "Broken link reported to PR.Social. Pick another task."
                                                }
                                            isBusy = false
                                        }
                                    },
                                    enabled = !isBusy && !isChecking,
                                    modifier = Modifier.testTag("social_broken_btn"),
                                ) {
                                    Icon(Icons.Filled.BrokenImage, contentDescription = null, modifier = Modifier.size(18.dp), tint = RoseError)
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "ভাঙা লিংক" else "Broken Link", color = RoseError)
                                }
                            }
                        }
                    } else {
                        // First-like Exam prompt if account isn't CONFIRMED yet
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
                                                        val retry = json.optInt("retryAfter", 0).coerceIn(0, 300)
                                                        if (retry > 0) globalCooldownSec = maxOf(globalCooldownSec, retry)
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

                        // Filter Chips for Instagram Likes vs Follows
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "ALL" to (if (isBn) "সব" else "All"),
                                "LIKE" to (if (isBn) "লাইক" else "Likes"),
                                "FOLLOW" to (if (isBn) "ফলো" else "Follows"),
                            ).forEach { (key, label) ->
                                FilterChip(
                                    selected = filterMode == key,
                                    onClick = { filterMode = key },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("social_filter_${key.lowercase()}"),
                                )
                            }
                        }

                        val shownServices = remember(services, filterMode, highlightedServiceId) {
                            val filtered = if (filterMode == "ALL") services else services.filter { it.serviceType == filterMode }
                            val hi = highlightedServiceId
                            if (hi == null) filtered else filtered.sortedByDescending { it.serviceId == hi }
                        }

                        if (shownServices.isEmpty()) {
                            GlassCard(elevation = 4.dp) {
                                Text(
                                    text = if (isBn) "এই মুহূর্তে কোনো Instagram টাস্ক নেই। একটু পরে রিফ্রেশ করুন।" else "No Instagram tasks available right now. Refresh shortly.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        } else {
                            shownServices.forEach { svc ->
                                val isLike = svc.serviceType == "LIKE"
                                val accent = if (isLike) SocialAccentRose else ElectricEmerald
                                val isHighlighted = svc.serviceId == highlightedServiceId
                                val hasSpots = svc.available > 0L
                                GlassCard(
                                    accentBorder = if (isHighlighted) AmberGold else accent.copy(alpha = 0.65f),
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
                                                    .background(accent.copy(alpha = 0.16f)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = if (isLike) Icons.Filled.Favorite else Icons.Filled.PersonAdd,
                                                    contentDescription = null,
                                                    tint = accent,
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
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Surface(shape = CircleShape, color = accent.copy(alpha = 0.14f)) {
                                                        Text(
                                                            text = if (isLike) (if (isBn) "লাইক" else "Like") else (if (isBn) "ফলো" else "Follow"),
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = accent,
                                                        )
                                                    }
                                                    Text(
                                                        text = "ID #${svc.serviceId}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        CoinPill("+${svc.rewardLeaves}")
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    // Clear task details row: Available Spots, Price (USD & Leaves), Delay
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
                                                    text = if (isBn) "খালি স্পট" else "Available",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Text(
                                                    text = if (hasSpots) "${svc.available}" else (if (isBn) "০ (নেই)" else "0 (Empty)"),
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
                                                    text = if (isBn) "প্রাইস / কাজ" else "Price / Task",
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
                                        if (svc.delaySec > 0L) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier.weight(0.85f),
                                            ) {
                                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                                    Text(
                                                        text = if (isBn) "বিরতি" else "Delay",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                    Text(
                                                        text = "${svc.delaySec}s",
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
                                                            if (retry > 0) globalCooldownSec = maxOf(globalCooldownSec, retry.coerceAtMost(60))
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
                                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("social_start_service_${svc.serviceId}"),
                                    ) {
                                        Text(
                                            when {
                                                !hasSpots -> if (isBn) "এখন কোনো স্পট নেই" else "No Spots Available"
                                                globalCooldownSec > 0 -> if (isBn) "${globalCooldownSec} সেকেন্ড অপেক্ষা করুন" else "Wait ${globalCooldownSec}s"
                                                else -> if (isBn) "এই টাস্ক নিন (+${svc.rewardLeaves} পাতা)" else "Take Task (+${svc.rewardLeaves} leaves)"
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
            Spacer(Modifier.height(18.dp))
        }
    }
}
