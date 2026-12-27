package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.remote.BackendApiClient
import com.example.ui.components.GlassCard
import com.example.ui.components.SoftTextField
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToLong

@Composable
fun MarketplaceCreateCampaignForm(
    availableUsd: Double,
    gateways: MarketplaceGateways,
    isBn: Boolean,
    onCreated: (String) -> Unit,
    onOpenWallet: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    var logoUrl by remember { mutableStateOf("") }
    var videoUrl by remember { mutableStateOf("") }
    var mediaUrlsRaw by remember { mutableStateOf("") }
    var rewardText by remember { mutableStateOf("0.02") }
    var slotsText by remember { mutableStateOf("10") }
    var allowedCountries by remember { mutableStateOf("ALL") }
    var allowedDevices by remember { mutableStateOf("ALL") }
    var dailyLimitText by remember { mutableStateOf("0") }
    var durationDaysText by remember { mutableStateOf("30") }
    var proofType by remember { mutableStateOf("SINGLE_IMAGE") }
    var allowRepeat by remember { mutableStateOf(false) }
    var allowRecheck by remember { mutableStateOf(true) }
    val selectedTags = remember { mutableStateListOf("SIGNUP") }

    var uploadingLogo by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        uploadingLogo = true
        errorMsg = null
        scope.launch {
            uploadPickedImageToWorker(context, uri, "logo")
                .onSuccess { logoUrl = it }
                .onFailure { errorMsg = it.message ?: "Logo upload failed" }
            uploadingLogo = false
        }
    }

    val rewardUsd = rewardText.trim().toDoubleOrNull() ?: 0.0
    val totalSlots = slotsText.trim().toIntOrNull() ?: 0
    val budgetUsd = rewardUsd * totalSlots
    val netWorkerUsd = rewardUsd * (1.0 - gateways.commissionPercent / 100.0)
    val netWorkerLeaves = max(1L, (netWorkerUsd * gateways.coinsPerUsd).roundToLong())
    val enoughBalance = availableUsd + 0.00001 >= budgetUsd

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(elevation = 6.dp) {
            Text(
                text = if (isBn) "নতুন রেফারেল ক্যাম্পেইন" else "New Referral Campaign",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(10.dp))
            SoftTextField(
                value = name,
                onValueChange = { name = it.take(80) },
                label = if (isBn) "ক্যাম্পেইনের নাম *" else "Campaign Name *",
                placeholder = if (isBn) "যেমন: App Signup & Verify" else "e.g. App Signup & Verify",
                singleLine = true,
                testTag = "adv_cmp_name_input",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MarketplaceLogo(logoUrl = logoUrl, contentDescription = "Logo", size = 46.dp)
                SoftTextField(
                    value = logoUrl,
                    onValueChange = { logoUrl = it },
                    label = if (isBn) "লোগো URL (ঐচ্ছিক)" else "Logo URL (optional)",
                    placeholder = "https://...",
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            if (gateways.imgbbConfigured) {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !uploadingLogo,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (uploadingLogo) "Uploading..." else (if (isBn) "লোগো আপলোড করুন" else "Upload Logo Image"))
                }
            }
            Spacer(Modifier.height(10.dp))
            SoftTextField(
                value = description,
                onValueChange = { description = it.take(600) },
                label = if (isBn) "সংক্ষিপ্ত বিবরণ" else "Short Description",
                placeholder = if (isBn) "ক্যাম্পেইন সম্পর্কে সংক্ষেপে..." else "Brief summary of your offer...",
                singleLine = false,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            SoftTextField(
                value = instructions,
                onValueChange = { instructions = it.take(2000) },
                label = if (isBn) "বিস্তারিত টাস্ক নির্দেশনা *" else "Detailed Task Instructions *",
                placeholder = if (isBn) "১. লিংকে যান\n২. সাইনআপ করুন\n৩. স্ক্রিনশট দিন" else "1. Open link\n2. Sign up\n3. Upload screenshot",
                singleLine = false,
                testTag = "adv_cmp_instructions_input",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            SoftTextField(
                value = videoUrl,
                onValueChange = { videoUrl = it },
                label = if (isBn) "ভিডিও গাইড লিংক (ঐচ্ছিক)" else "Hosted Video Guide URL (optional)",
                placeholder = "https://youtube.com/...",
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            SoftTextField(
                value = mediaUrlsRaw,
                onValueChange = { mediaUrlsRaw = it },
                label = if (isBn) "নির্দেশনা ছবির লিংক (কমা দিয়ে)" else "Instruction Image URLs (comma-separated)",
                placeholder = "https://..., https://...",
                singleLine = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        GlassCard(elevation = 6.dp) {
            Text(if (isBn) "ট্যাগ নির্বাচন (সর্বোচ্চ ৫টি)" else "Campaign Tags (max 5)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MARKETPLACE_TAGS.forEach { tag ->
                    val sel = selectedTags.contains(tag)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (sel) CyberCyan else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .height(48.dp)
                            .clickable {
                                if (sel && selectedTags.size > 1) selectedTags.remove(tag)
                                else if (!sel && selectedTags.size < 5) selectedTags.add(tag)
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                            Text(tag, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftTextField(
                    value = rewardText,
                    onValueChange = { rewardText = it.filter { c -> c.isDigit() || c == '.' }.take(8) },
                    label = if (isBn) "প্রতি রেফারেল ($)" else "Reward / Ref ($)",
                    placeholder = "0.02",
                    singleLine = true,
                    testTag = "adv_cmp_reward_input",
                    modifier = Modifier.weight(1f),
                )
                SoftTextField(
                    value = slotsText,
                    onValueChange = { slotsText = it.filter { c -> c.isDigit() }.take(6) },
                    label = if (isBn) "মোট রেফারেল সংখ্যা" else "Total Slots",
                    placeholder = "10",
                    singleLine = true,
                    testTag = "adv_cmp_slots_input",
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = (if (enoughBalance) ElectricEmerald else RoseError).copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isBn) {
                            "মোট এসক্রো বাজেট: ${formatUsd(budgetUsd, 2)}  •  ব্যালেন্স: ${formatUsd(availableUsd, 2)}"
                        } else {
                            "Escrow Budget: ${formatUsd(budgetUsd, 2)}  •  Available: ${formatUsd(availableUsd, 2)}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (enoughBalance) ElectricEmerald else RoseError,
                    )
                    if (rewardUsd > 0) {
                        Text(
                            text = if (isBn) {
                                "ওয়ার্কার পাবে: ~$netWorkerLeaves Leaves (${gateways.commissionPercent}% প্ল্যাটফর্ম ফি বাদে)"
                            } else {
                                "Worker receives: ~$netWorkerLeaves Leaves (after ${gateways.commissionPercent}% platform fee)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (!enoughBalance && budgetUsd > 0) {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = onOpenWallet, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text(if (isBn) "অ্যাডভার্টাইজার ওয়ালেটে ডিপোজিট করুন" else "Deposit to Advertiser Wallet")
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftTextField(
                    value = allowedCountries,
                    onValueChange = { allowedCountries = it.take(120) },
                    label = if (isBn) "দেশ (ALL/BD,IN)" else "Countries",
                    placeholder = "ALL",
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                SoftTextField(
                    value = allowedDevices,
                    onValueChange = { allowedDevices = it.take(80) },
                    label = if (isBn) "ডিভাইস" else "Devices",
                    placeholder = "ALL",
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftTextField(
                    value = dailyLimitText,
                    onValueChange = { dailyLimitText = it.filter { c -> c.isDigit() }.take(5) },
                    label = if (isBn) "দৈনিক লিমিট (0=সীমাহীন)" else "Daily Limit (0=∞)",
                    placeholder = "0",
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                SoftTextField(
                    value = durationDaysText,
                    onValueChange = { durationDaysText = it.filter { c -> c.isDigit() }.take(3) },
                    label = if (isBn) "মেয়াদ দিন (0=সীমাহীন)" else "Days (0=∞)",
                    placeholder = "30",
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(if (isBn) "প্রুফের ধরন" else "Proof Type", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("TEXT", "SINGLE_IMAGE", "MULTI_IMAGE").forEach { pt ->
                    val sel = proofType == pt
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (sel) ElectricEmerald else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.weight(1f).height(48.dp).clickable { proofType = pt },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = when (pt) {
                                    "TEXT" -> "Text"
                                    "SINGLE_IMAGE" -> "1 Photo"
                                    else -> "Multi"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (isBn) "একই ইউজার বারবার করতে পারবে?" else "Allow repeat completions?", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = allowRepeat, onCheckedChange = { allowRepeat = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (isBn) "বাতিল হলে ১× রিচেক অনুমতি" else "Allow 1x worker recheck?", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = allowRecheck, onCheckedChange = { allowRecheck = it })
            }
        }

        errorMsg?.let { Text(it, color = RoseError, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold) }

        Button(
            onClick = {
                if (name.trim().length < 3 || instructions.trim().length < 5) {
                    errorMsg = if (isBn) "ক্যাম্পেইনের নাম এবং নির্দেশনা দিন।" else "Enter campaign name and instructions."
                    return@Button
                }
                if (rewardUsd < gateways.minRewardUsd || budgetUsd < gateways.minBudgetUsd) {
                    errorMsg = if (isBn) "সর্বনিম্ন রিওয়ার্ড $${gateways.minRewardUsd} এবং মোট বাজেট $${gateways.minBudgetUsd} হতে হবে।" else "Min reward is $${gateways.minRewardUsd} and min budget is $${gateways.minBudgetUsd}."
                    return@Button
                }
                if (!enoughBalance) {
                    errorMsg = if (isBn) "অ্যাডভার্টাইজার ওয়ালেটে পর্যাপ্ত ব্যালেন্স নেই।" else "Insufficient Advertiser Wallet balance."
                    return@Button
                }
                val mediaList = mediaUrlsRaw.split(",").map { it.trim() }.filter { it.startsWith("http") }
                submitting = true
                errorMsg = null
                scope.launch {
                    BackendApiClient.post(
                        "/api/marketplace/campaign/create",
                        JSONObject()
                            .put("name", name.trim())
                            .put("description", description.trim())
                            .put("instructions", instructions.trim())
                            .put("logoUrl", logoUrl.trim())
                            .put("videoUrl", videoUrl.trim())
                            .put("mediaUrls", JSONArray(mediaList))
                            .put("tags", JSONArray(selectedTags.toList()))
                            .put("rewardUsd", rewardUsd)
                            .put("totalSlots", totalSlots)
                            .put("dailyLimit", dailyLimitText.trim().toIntOrNull() ?: 0)
                            .put("durationDays", durationDaysText.trim().toIntOrNull() ?: 0)
                            .put("allowedCountries", allowedCountries.trim().ifBlank { "ALL" })
                            .put("allowedDevices", allowedDevices.trim().ifBlank { "ALL" })
                            .put("proofType", proofType)
                            .put("allowRepeat", allowRepeat)
                            .put("allowRecheck", allowRecheck),
                    ).onSuccess {
                        onCreated(if (isBn) "ক্যাম্পেইন চালু হয়েছে এবং বাজেট এসক্রোতে লক করা হয়েছে!" else "Campaign launched and budget locked in escrow!")
                    }.onFailure {
                        errorMsg = it.message ?: "Campaign creation failed"
                    }
                    submitting = false
                }
            },
            enabled = !submitting && !uploadingLogo,
            colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("adv_create_campaign_btn"),
        ) {
            if (submitting) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isBn) "ক্যাম্পেইন চালু করুন (${formatUsd(budgetUsd, 2)})" else "Launch Campaign (${formatUsd(budgetUsd, 2)})", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}
