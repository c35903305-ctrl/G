package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhonelinkErase
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.AppConstants
import com.example.core.LocalStrings
import com.example.data.remote.BackendApiClient
import com.example.ui.components.AmbientGlassBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.SoftTextField
import com.example.ui.components.StatusChip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import org.json.JSONObject

fun openWhatsAppSupport(context: Context, rawNumber: String, message: String = "Hello Leaf Rewards Support") {
    val digits = rawNumber.filter { it.isDigit() }
    if (digits.length < 7) return
    val uri = Uri.parse("https://wa.me/$digits?text=${Uri.encode(message)}")
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
fun DeviceBlockedOverlay(
    linkedName: String,
    maskedEmail: String,
    whatsAppNumber: String,
    onBackToLogin: () -> Unit,
) {
    val strings = LocalStrings.current
    val isBn = strings.isBengali
    val context = LocalContext.current
    val accountLabel = linkedName.ifBlank { if (isBn) "অন্য একটি" else "another" }

    AmbientGlassBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            GlassCard(
                accentBorder = RoseError.copy(alpha = 0.65f),
                contentPadding = PaddingValues(26.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(RoseError.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhonelinkErase,
                            contentDescription = null,
                            tint = RoseError,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = if (isBn) {
                            "এই ডিভাইসটি $accountLabel অ্যাকাউন্টের সাথে রেজিস্টার করা আছে।"
                        } else {
                            "This device is already registered with $accountLabel account."
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    if (maskedEmail.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = if (isBn) "রেজিস্টার্ড ইমেইল" else "Registered email",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = maskedEmail,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("device_blocked_masked_email"),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = onBackToLogin,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("device_blocked_back_login_btn"),
                    ) {
                        Text(if (isBn) "লগইন পেজে ফিরে যান" else "Back to Login")
                    }
                    if (whatsAppNumber.filter { it.isDigit() }.length >= 7) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                openWhatsAppSupport(
                                    context,
                                    whatsAppNumber,
                                    "Hello Leaf Rewards Support, I need help with my device registration ($maskedEmail).",
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("device_blocked_whatsapp_btn"),
                        ) {
                            Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBn) "হোয়াটসঅ্যাপ সাপোর্ট" else "WhatsApp Support")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReferralCodeGateDialog(
    ownCode: String,
    isBusy: Boolean,
    errorMessage: String?,
    onApply: (String) -> Unit,
    onSkip: () -> Unit,
) {
    val strings = LocalStrings.current
    val isBn = strings.isBengali
    var input by remember { mutableStateOf("") }
    var showSkipConfirm by remember { mutableStateOf(false) }
    val cleanOwn = ownCode.trim().uppercase()
    val isSelf = cleanOwn.isNotEmpty() && input.trim().uppercase() == cleanOwn

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), contentPadding = PaddingValues(24.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CardGiftcard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (isBn) "রেফারেল কোড আছে?" else "Have a referral code?",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isBn) {
                            "আপনার বন্ধুর রেফারেল কোড থাকলে এখনই বসান। এটি একবারই দেওয়া যাবে।"
                        } else {
                            "Enter your friend's referral code now. This step is shown only once."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    SoftTextField(
                        value = input,
                        onValueChange = { input = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(16) },
                        label = if (isBn) "রেফারেল কোড" else "Referral Code",
                        placeholder = "CMAB12CD",
                        isError = isSelf || !errorMessage.isNullOrBlank(),
                        singleLine = true,
                        testTag = "ref_gate_input",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (isSelf) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isBn) "নিজের রেফারেল কোড ব্যবহার করা যাবে না" else "You cannot use your own code",
                            style = MaterialTheme.typography.labelSmall,
                            color = RoseError,
                        )
                    } else if (!errorMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = RoseError,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { onApply(input.trim()) },
                        enabled = input.trim().length >= 4 && !isSelf && !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ref_gate_apply_btn"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Text(if (isBn) "কোড সাবমিট করুন" else "Apply Code")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = { showSkipConfirm = true },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ref_gate_skip_btn"),
                    ) {
                        Text(
                            text = if (isBn) "স্কিপ করুন" else "Skip",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showSkipConfirm) {
        AlertDialog(
            onDismissRequest = { showSkipConfirm = false },
            title = { Text(if (isBn) "স্কিপ করবেন?" else "Skip referral code?") },
            text = {
                Text(
                    if (isBn) {
                        "এখন স্কিপ করলে পরে আর কখনো রেফারেল কোড বসাতে পারবেন না।"
                    } else {
                        "If you skip now, you will not be able to enter a referral code later."
                    },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSkipConfirm = false
                        onSkip()
                    },
                    modifier = Modifier.testTag("ref_gate_skip_confirm_btn"),
                ) {
                    Text(if (isBn) "হ্যাঁ, স্কিপ করুন" else "Yes, Skip")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSkipConfirm = false }) {
                    Text(if (isBn) "ফিরে যান" else "Cancel")
                }
            },
        )
    }
}

private data class InvitedRefRow(
    val uid: String,
    val maskedName: String,
    val earnedLeaves: Long,
    val minEarnedLeaves: Long,
    val earnedQualified: Boolean,
    val uniqueQualified: Boolean,
    val active: Boolean,
)

@Composable
fun ReferralProgressCard(refreshKey: Any = Unit) {
    val strings = LocalStrings.current
    val isBn = strings.isBengali
    var isLoading by remember { mutableStateOf(true) }
    var rows by remember { mutableStateOf<List<InvitedRefRow>>(emptyList()) }
    var activeCount by remember { mutableIntStateOf(0) }
    var inactiveCount by remember { mutableIntStateOf(0) }
    var minEarned by remember { mutableLongStateOf(100L) }

    LaunchedEffect(refreshKey) {
        if (!BackendApiClient.awaitConfigured(4000L)) {
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        BackendApiClient.post("/api/referral/my-stats", JSONObject())
            .onSuccess { json ->
                activeCount = json.optInt("activeCount", 0)
                inactiveCount = json.optInt("inactiveCount", 0)
                minEarned = json.optLong("minEarnedLeaves", 100L)
                val arr = json.optJSONArray("referrals")
                val parsed = mutableListOf<InvitedRefRow>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        parsed += InvitedRefRow(
                            uid = o.optString("uid"),
                            maskedName = o.optString("maskedName", "User"),
                            earnedLeaves = o.optLong("earnedLeaves", 0L),
                            minEarnedLeaves = o.optLong("minEarnedLeaves", minEarned),
                            earnedQualified = o.optBoolean("earnedQualified", false),
                            uniqueQualified = o.optBoolean("uniqueQualified", true),
                            active = o.optBoolean("active", false),
                        )
                    }
                }
                rows = parsed
            }
        isLoading = false
    }

    GlassCard(elevation = 6.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (isBn) "আমার রেফারেল লিস্ট" else "My Referrals",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusChip(
                    text = if (isBn) "সক্রিয় $activeCount" else "Active $activeCount",
                    color = ElectricEmerald,
                )
                StatusChip(
                    text = if (isBn) "অসক্রিয় $inactiveCount" else "Inactive $inactiveCount",
                    color = AmberGold,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (isBn) {
                "সক্রিয় রেফারেল হতে কমপক্ষে ${AppConstants.formatCoins(minEarned)} পাতা আয় এবং ইউনিক অ্যাকাউন্ট হতে হবে।"
            } else {
                "Active referrals require ${AppConstants.formatCoins(minEarned)}+ earned leaves and a valid unique account."
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            }
            rows.isEmpty() -> {
                Text(
                    text = if (isBn) "এখনও কাউকে রেফার করা হয়নি।" else "No invited friends yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.take(25).forEach { r ->
                        val frac = (r.earnedLeaves.toFloat() / r.minEarnedLeaves.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = r.maskedName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (r.active) Icons.Filled.CheckCircle else Icons.Filled.HourglassEmpty,
                                            contentDescription = null,
                                            tint = if (r.active) ElectricEmerald else AmberGold,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (r.active) {
                                                if (isBn) "সক্রিয়" else "Active"
                                            } else {
                                                if (isBn) "অপেক্ষমান" else "Pending"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (r.active) ElectricEmerald else AmberGold,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { frac },
                                    color = if (r.active) ElectricEmerald else MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surface,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${AppConstants.formatCoins(r.earnedLeaves)} / ${AppConstants.formatCoins(r.minEarnedLeaves)} ${strings.coinsLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
