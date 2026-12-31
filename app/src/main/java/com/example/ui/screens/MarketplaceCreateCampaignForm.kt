package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.data.remote.BackendApiClient
import com.example.ui.components.SoftTextField
import com.example.ui.components.isAppDarkTheme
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
    initialCampaign: MarketplaceCampaign? = null,
    relaunchCampaignId: String? = null,
    onCancelRelaunch: (() -> Unit)? = null,
    onCreated: (String) -> Unit,
    onOpenWallet: () -> Unit,
) {
    val isRelaunch = !relaunchCampaignId.isNullOrBlank()
    val dark = isAppDarkTheme()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var step by remember(relaunchCampaignId) { mutableIntStateOf(1) } // 1 = Info, 2 = Reward & Targeting, 3 = Proof & Launch

    // Step 1: Info
    var name by remember(relaunchCampaignId) { mutableStateOf(initialCampaign?.name.orEmpty()) }
    var taskUrl by remember(relaunchCampaignId) { mutableStateOf(initialCampaign?.taskUrl.orEmpty()) }
    var description by remember(relaunchCampaignId) { mutableStateOf(initialCampaign?.description.orEmpty()) }
    var instructions by remember(relaunchCampaignId) { mutableStateOf(initialCampaign?.instructions.orEmpty()) }
    var logoUrl by remember(relaunchCampaignId) { mutableStateOf(initialCampaign?.logoUrl.orEmpty()) }
    var videoUrl by remember(relaunchCampaignId) { mutableStateOf(initialCampaign?.videoUrl.orEmpty()) }
    var showLogoField by remember(relaunchCampaignId) { mutableStateOf(!initialCampaign?.logoUrl.isNullOrBlank()) }
    val selectedTags = remember(relaunchCampaignId) {
        mutableStateListOf<String>().apply {
            val initTags = initialCampaign?.tags?.filter { it.isNotBlank() }.orEmpty()
            addAll(if (initTags.isNotEmpty()) initTags else listOf("REFERRAL"))
        }
    }

    // Step 2: Reward & Structured Targeting (NO raw text inputs!)
    var rewardText by remember(relaunchCampaignId) {
        mutableStateOf(
            if (initialCampaign != null && initialCampaign.rewardUsd > 0.0) {
                initialCampaign.rewardUsd.toString()
            } else "0.02"
        )
    }
    var slotsText by remember(relaunchCampaignId) {
        mutableStateOf(
            if (initialCampaign != null && initialCampaign.totalSlots > 0) {
                initialCampaign.totalSlots.toString()
            } else "10"
        )
    }
    var countryMode by remember(relaunchCampaignId) {
        mutableStateOf(initialCampaign?.countryMode?.ifBlank { "ALL" } ?: "ALL")
    } // ALL | INCLUDE | EXCLUDE
    val selectedCountries = remember(relaunchCampaignId) {
        mutableStateListOf<String>().apply {
            addAll(initialCampaign?.countries.orEmpty())
        }
    }
    var showCountryPicker by remember(relaunchCampaignId) { mutableStateOf(false) }
    val selectedDevices = remember(relaunchCampaignId) {
        mutableStateListOf<String>().apply {
            val initDevs = initialCampaign?.devices?.filter { it.isNotBlank() }.orEmpty()
            addAll(if (initDevs.isNotEmpty()) initDevs else listOf("ALL"))
        }
    } // ["ALL"] or subset of ANDROID/IOS/DESKTOP
    var dailyLimitText by remember(relaunchCampaignId) { mutableStateOf((initialCampaign?.dailyLimit ?: 0).toString()) }
    var durationDaysText by remember(relaunchCampaignId) {
        mutableStateOf((initialCampaign?.durationDays ?: 30).let { if (it >= 0) it.toString() else "30" })
    }

    // Step 3: Proof, Limits & Launch
    val selectedProofTypes = remember(relaunchCampaignId) {
        mutableStateListOf<String>().apply {
            val initTypes = initialCampaign?.effectiveProofTypes().orEmpty()
            addAll(if (initTypes.isNotEmpty()) initTypes else listOf("SINGLE_IMAGE"))
        }
    }
    var mediaUrlsRaw by remember(relaunchCampaignId) {
        mutableStateOf(initialCampaign?.mediaUrls?.joinToString("\n").orEmpty())
    }
    var maxPerUserText by remember(relaunchCampaignId) {
        mutableStateOf((initialCampaign?.maxPerUser ?: 1).coerceAtLeast(1).toString())
    }
    var minSubmitMinutesText by remember(relaunchCampaignId) {
        mutableStateOf((initialCampaign?.minSubmitMinutes ?: 0).coerceAtLeast(0).toString())
    }
    var textProofLabel by remember(relaunchCampaignId) {
        mutableStateOf(initialCampaign?.textProofLabel.orEmpty())
    }
    var imageProofLabel by remember(relaunchCampaignId) {
        mutableStateOf(initialCampaign?.imageProofLabel.orEmpty())
    }

    var uploadingLogo by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        uploadingLogo = true
        errorMsg = null
        scope.launch {
            uploadPickedImageToWorker(context, uri, "logo")
                .onSuccess {
                    logoUrl = it
                    showLogoField = true
                }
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

    val cardColor = if (dark) Color(0xFF1D2824) else Color.White

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Header + New Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        isRelaunch && isBn -> "এডিট ও পুনরায় চালু করুন"
                        isRelaunch -> "Edit & Relaunch Task"
                        isBn -> "নতুন টাস্ক পোস্ট করুন"
                        else -> "Post a Task"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = when {
                        isRelaunch && isBn -> "তথ্য পরিবর্তন করে নতুন সক্রিয় টাস্ক হিসেবে চালু করুন"
                        isRelaunch -> "Edit any setting before launching a fresh active copy"
                        isBn -> "রেফারেল, সোশ্যাল বা যেকোনো টাস্ক তৈরি করুন"
                        else -> "Create a referral, social, or custom task"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isRelaunch && onCancelRelaunch != null) {
                TextButton(
                    onClick = onCancelRelaunch,
                    modifier = Modifier.testTag("adv_relaunch_edit_cancel_btn"),
                ) {
                    Text(if (isBn) "বাতিল" else "Cancel", color = RoseError, fontWeight = FontWeight.SemiBold)
                }
            } else {
                MpSoftTagChip(if (isBn) "নতুন" else "New", MpDeepEmerald)
            }
        }

        // Horizontal 1 --- 2 --- 3 Stepper
        WizardStepper(currentStep = step, onStepTap = { target ->
            if (target < step) {
                errorMsg = null
                step = target
            }
        })

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = cardColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (step) {
                    1 -> {
                        Text(
                            text = if (isBn) "১. টাস্কের তথ্য" else "1. Task Information",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        SoftTextField(
                            value = name,
                            onValueChange = { name = it.take(80) },
                            label = if (isBn) "টাস্কের নাম *" else "Task Name *",
                            placeholder = if (isBn) "যেমন: App Signup & Verify" else "Enter task name",
                            singleLine = true,
                            testTag = "adv_cmp_name_input",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SoftTextField(
                            value = taskUrl,
                            onValueChange = { taskUrl = it.trim().take(500) },
                            label = if (isBn) "টাস্ক / রেফারেল লিংক *" else "Task / Referral Link *",
                            placeholder = "https://example.com/ref/yourcode",
                            singleLine = true,
                            testTag = "adv_cmp_task_url_input",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SoftTextField(
                            value = description,
                            onValueChange = { description = it.take(600) },
                            label = if (isBn) "সংক্ষিপ্ত বিবরণ" else "Description",
                            placeholder = if (isBn) "ইউজারকে কী করতে হবে সংক্ষেপে লিখুন..." else "Tell users what to do...",
                            singleLine = false,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SoftTextField(
                            value = instructions,
                            onValueChange = { instructions = it.take(2000) },
                            label = if (isBn) "বিস্তারিত নির্দেশনা *" else "Step-by-Step Instructions *",
                            placeholder = if (isBn) "১. লিংকে যান\n২. কাজ সম্পন্ন করুন\n৩. স্ক্রিনশট দিন" else "1. Open the link\n2. Complete the action\n3. Upload screenshot proof",
                            singleLine = false,
                            testTag = "adv_cmp_instructions_input",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SoftTextField(
                            value = videoUrl,
                            onValueChange = { videoUrl = it.trim().take(500) },
                            label = if (isBn) "নির্দেশনা ভিডিও URL (ঐচ্ছিক)" else "Instruction Video URL (optional)",
                            placeholder = "https://youtube.com/watch?v=...",
                            singleLine = true,
                            testTag = "adv_cmp_video_url_input",
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Text(
                            if (isBn) "টাস্ক লোগো (ঐচ্ছিক)" else "Task Logo (Optional)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        DashedMediaCard(
                            label = if (logoUrl.isNotBlank()) (if (isBn) "লোগো যুক্ত হয়েছে" else "Logo Added") else (if (isBn) "লোগো যোগ করুন" else "Add Logo"),
                            icon = Icons.Filled.AddPhotoAlternate,
                            active = showLogoField || logoUrl.isNotBlank(),
                            onClick = { showLogoField = !showLogoField },
                            modifier = Modifier.fillMaxWidth().testTag("adv_toggle_logo_btn"),
                        )
                        if (showLogoField) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MarketplaceLogo(logoUrl = logoUrl, contentDescription = "Logo", size = 44.dp)
                                SoftTextField(
                                    value = logoUrl,
                                    onValueChange = { logoUrl = it },
                                    label = "Logo URL",
                                    placeholder = "https://...",
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (gateways.imgbbConfigured) {
                                OutlinedButton(
                                    onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    enabled = !uploadingLogo,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) {
                                    Text(if (uploadingLogo) "Uploading..." else (if (isBn) "গ্যালারি থেকে লোগো আপলোড" else "Upload Logo Image"))
                                }
                            }
                        }

                        Text(
                            if (isBn) "টাস্ক ট্যাগ (সর্বোচ্চ ৫টি)" else "Task Tags (max 5)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MARKETPLACE_TAGS.forEach { tag ->
                                val sel = selectedTags.contains(tag)
                                Surface(
                                    onClick = {
                                        if (sel && selectedTags.size > 1) selectedTags.remove(tag)
                                        else if (!sel && selectedTags.size < 5) selectedTags.add(tag)
                                    },
                                    shape = CircleShape,
                                    color = if (sel) MpDeepEmerald else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                        Text(tag, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        Text(
                            text = if (isBn) "২. রিওয়ার্ড ও টার্গেটিং" else "2. Reward & Targeting",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SoftTextField(
                                value = rewardText,
                                onValueChange = { rewardText = it.filter { c -> c.isDigit() || c == '.' }.take(8) },
                                label = if (isBn) "প্রতি টাস্ক ($)" else "Reward / Task ($)",
                                placeholder = "0.02",
                                singleLine = true,
                                testTag = "adv_cmp_reward_input",
                                modifier = Modifier.weight(1f),
                            )
                            SoftTextField(
                                value = slotsText,
                                onValueChange = { slotsText = it.filter { c -> c.isDigit() }.take(6) },
                                label = if (isBn) "মোট স্লট" else "Total Slots",
                                placeholder = "10",
                                singleLine = true,
                                testTag = "adv_cmp_slots_input",
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = (if (enoughBalance) MpDeepEmerald else RoseError).copy(alpha = 0.11f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (isBn) {
                                        "এসক্রো বাজেট: ${formatUsd(budgetUsd, 2)}  •  ব্যালেন্স: ${formatUsd(availableUsd, 2)}"
                                    } else {
                                        "Escrow Budget: ${formatUsd(budgetUsd, 2)}  •  Available: ${formatUsd(availableUsd, 2)}"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (enoughBalance) mpAccentText(dark) else RoseError,
                                )
                                if (rewardUsd > 0) {
                                    Text(
                                        text = if (isBn) {
                                            "ওয়ার্কার পাবে: ${AppConstants.formatUsd(netWorkerUsd)}"
                                        } else {
                                            "Worker earns ${AppConstants.formatUsd(netWorkerUsd)}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (!enoughBalance && budgetUsd > 0) {
                                    Spacer(Modifier.height(4.dp))
                                    OutlinedButton(onClick = onOpenWallet, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                        Text(if (isBn) "অ্যাডভার্টাইজার ওয়ালেটে ডিপোজিট করুন" else "Deposit to Advertiser Wallet")
                                    }
                                }
                            }
                        }

                        // Fixed Device Targeting (NO raw input!)
                        Text(if (isBn) "ডিভাইস টার্গেটিং (নির্বাচিত)" else "Allowed Devices", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val allDev = selectedDevices.contains("ALL")
                            DeviceFilterChip(
                                label = if (isBn) "সব ডিভাইস" else "All",
                                selected = allDev,
                                onClick = {
                                    selectedDevices.clear()
                                    selectedDevices.add("ALL")
                                },
                                testTag = "adv_dev_ALL",
                            )
                            MARKETPLACE_DEVICE_OPTIONS.forEach { (code, label) ->
                                val sel = !allDev && selectedDevices.contains(code)
                                DeviceFilterChip(
                                    label = label,
                                    selected = sel,
                                    onClick = {
                                        selectedDevices.remove("ALL")
                                        if (sel) selectedDevices.remove(code) else selectedDevices.add(code)
                                        if (selectedDevices.isEmpty()) selectedDevices.add("ALL")
                                    },
                                    testTag = "adv_dev_$code",
                                )
                            }
                        }

                        // Fixed Country Targeting (ALL / INCLUDE / EXCLUDE — NO raw input!)
                        Text(if (isBn) "দেশ টার্গেটিং" else "Country Targeting", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        MpSegmentedTabs(
                            tabs = listOf(
                                if (isBn) "সব দেশ" else "All",
                                if (isBn) "ইনক্লুড" else "Include",
                                if (isBn) "এক্সক্লুড" else "Exclude",
                            ),
                            selectedIndex = when (countryMode) {
                                "INCLUDE" -> 1
                                "EXCLUDE" -> 2
                                else -> 0
                            },
                            onSelect = { idx ->
                                countryMode = when (idx) {
                                    1 -> "INCLUDE"
                                    2 -> "EXCLUDE"
                                    else -> "ALL"
                                }
                            },
                            testTagPrefix = "adv_country_mode",
                        )

                        if (countryMode != "ALL") {
                            if (selectedCountries.isNotEmpty()) {
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    selectedCountries.forEach { code ->
                                        val cName = MARKETPLACE_COUNTRIES.firstOrNull { it.code == code }?.name ?: code
                                        Surface(
                                            onClick = { selectedCountries.remove(code) },
                                            shape = CircleShape,
                                            color = (if (countryMode == "EXCLUDE") RoseError else MpDeepEmerald).copy(alpha = 0.14f),
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text("$code · $cName", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                Icon(Icons.Filled.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = { showCountryPicker = true },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("adv_select_countries_btn"),
                            ) {
                                Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isBn) {
                                        if (countryMode == "EXCLUDE") "নিষিদ্ধ দেশ নির্বাচন করুন (${selectedCountries.size})"
                                        else "অনুমোদিত দেশ নির্বাচন করুন (${selectedCountries.size})"
                                    } else {
                                        if (countryMode == "EXCLUDE") "Select Excluded Countries (${selectedCountries.size})"
                                        else "Select Included Countries (${selectedCountries.size})"
                                    },
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SoftTextField(
                                value = dailyLimitText,
                                onValueChange = { dailyLimitText = it.filter { c -> c.isDigit() }.take(5) },
                                label = if (isBn) "দৈনিক লিমিট (0=∞)" else "Daily Limit (0=∞)",
                                placeholder = "0",
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            SoftTextField(
                                value = durationDaysText,
                                onValueChange = { durationDaysText = it.filter { c -> c.isDigit() }.take(3) },
                                label = if (isBn) "মেয়াদ দিন (0=∞)" else "Duration Days (0=∞)",
                                placeholder = "30",
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    else -> {
                        Text(
                            text = if (isBn) "৩. প্রুফ ও লঞ্চ" else "3. Proof & Launch",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (isBn) "প্রয়োজনীয় প্রুফের ধরন (একাধিক নির্বাচন করা যাবে)" else "Required Proof Types (multi-select)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MARKETPLACE_PROOF_OPTIONS.forEach { (pt, labels) ->
                                val sel = selectedProofTypes.contains(pt)
                                val lbl = if (isBn) labels.second else labels.first
                                Surface(
                                    onClick = {
                                        if (sel) {
                                            if (selectedProofTypes.size > 1) selectedProofTypes.remove(pt)
                                        } else {
                                            if (pt == "SINGLE_IMAGE") selectedProofTypes.remove("MULTI_IMAGE")
                                            if (pt == "MULTI_IMAGE") selectedProofTypes.remove("SINGLE_IMAGE")
                                            selectedProofTypes.add(pt)
                                        }
                                    },
                                    shape = CircleShape,
                                    color = if (sel) MpDeepEmerald else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.height(48.dp).testTag("adv_proof_type_$pt"),
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                        Text(
                                            text = lbl,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }

                        if (selectedProofTypes.contains("TEXT")) {
                            SoftTextField(
                                value = textProofLabel,
                                onValueChange = { textProofLabel = it.take(120) },
                                label = if (isBn) "টেক্সট প্রুফ লেবেল (কী তথ্য চাই?) *" else "Text Proof Label (What info?) *",
                                placeholder = if (isBn) "যেমন: তুমি এই তথ্যটি দিবা (ইমেইল / কোড)" else "e.g., Provide your registered email or code",
                                singleLine = true,
                                testTag = "adv_text_proof_label_input",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = if (isBn) {
                                    "এই লেখাটি ওয়ার্কারের টেক্সট প্রুফ বক্সের লেবেল হিসেবে দেখানো হবে।"
                                } else {
                                    "This exact text will be shown as the label of the worker's Text Proof box."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (selectedProofTypes.contains("SINGLE_IMAGE") || selectedProofTypes.contains("MULTI_IMAGE")) {
                            SoftTextField(
                                value = imageProofLabel,
                                onValueChange = { imageProofLabel = it.take(120) },
                                label = if (isBn) "ইমেজ প্রুফ লেবেল (কিসের স্ক্রিনশট চাই?) *" else "Image Proof Label (Which screenshot?) *",
                                placeholder = if (isBn) "যেমন: তুমি ওই জিনিসটার স্ক্রিনশট দেও" else "e.g., Upload screenshot of completed step",
                                singleLine = true,
                                testTag = "adv_image_proof_label_input",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = if (isBn) {
                                    "এই লেখাটি ওয়ার্কারের স্ক্রিনশট আপলোড বক্সের লেবেল হিসেবে দেখানো হবে।"
                                } else {
                                    "This exact text will be shown as the label of the worker's Screenshot Proof box."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        SoftTextField(
                            value = mediaUrlsRaw,
                            onValueChange = { mediaUrlsRaw = it },
                            label = if (isBn) "নির্দেশনা ছবির লিংক (কমা দিয়ে)" else "Instruction Image URLs (optional)",
                            placeholder = "https://..., https://...",
                            singleLine = false,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        // Max completions per user
                        val effMaxPerUser = (maxPerUserText.trim().toIntOrNull() ?: 1).coerceIn(1, 1000)
                        val effMinWait = (minSubmitMinutesText.trim().toIntOrNull() ?: 0).coerceIn(0, 120)

                        Text(
                            if (isBn) "একই ইউজার সর্বোচ্চ কতবার করতে পারবে?" else "Max Attempts Per User",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(1, 2, 3, 5, 10).forEach { count ->
                                val sel = effMaxPerUser == count && maxPerUserText == count.toString()
                                Surface(
                                    onClick = { maxPerUserText = count.toString() },
                                    shape = CircleShape,
                                    color = if (sel) MpDeepEmerald else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.height(48.dp).testTag("adv_max_user_$count"),
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                                        Text("${count}x", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                        SoftTextField(
                            value = maxPerUserText,
                            onValueChange = { maxPerUserText = it.filter { c -> c.isDigit() }.take(4) },
                            label = if (isBn) "কাস্টম লিমিট (১–১০০০)" else "Custom Max Per User (1–1000)",
                            placeholder = "1",
                            singleLine = true,
                            testTag = "adv_max_per_user_input",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = if (isBn) {
                                "ইউজার এই কয়বার সাবমিট করলে (বাতিল হলেও) টাস্কটি তার কাছ থেকে লুকিয়ে যাবে।"
                            } else {
                                "Once a user reaches this limit (including rejected attempts), the task is hidden from them."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        // Min submit wait timer (TimeWall / TimeBucks style)
                        Text(
                            if (isBn) "সাবমিটের আগে অপেক্ষার সময় (মিনিট)" else "Min Wait Before Submit (Minutes)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(0, 1, 2, 5, 10, 15, 30).forEach { mins ->
                                val sel = effMinWait == mins && minSubmitMinutesText == mins.toString()
                                Surface(
                                    onClick = { minSubmitMinutesText = mins.toString() },
                                    shape = CircleShape,
                                    color = if (sel) MpDeepEmerald else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.height(48.dp).testTag("adv_wait_min_$mins"),
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                        Text("${mins}m", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                        SoftTextField(
                            value = minSubmitMinutesText,
                            onValueChange = { minSubmitMinutesText = it.filter { c -> c.isDigit() }.take(3) },
                            label = if (isBn) "কাস্টম অপেক্ষার সময় (০–১২০ মি.)" else "Custom Wait Minutes (0–120)",
                            placeholder = "0",
                            singleLine = true,
                            testTag = "adv_min_submit_minutes_input",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = if (isBn) {
                                "টাস্ক Start করার পর ইউজারকে এই সময় অপেক্ষা করতে হবে, তারপর প্রুফ সাবমিট বাটন চালু হবে।"
                            } else {
                                "Workers must wait this duration after clicking Start before Submit Proof unlocks."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Text(
                            text = if (isBn) {
                                "নোট: কোনো প্রুফ রিজেক্ট করার সময় আপনি আলাদাভাবে ১× রিচেক অনুমতি দিতে পারবেন।"
                            } else {
                                "Note: When rejecting a submission, you can choose whether to allow a 1x worker recheck."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        // Escrow Launch Summary
                        val countrySummary = when {
                            countryMode == "ALL" || selectedCountries.isEmpty() -> if (isBn) "সব দেশ" else "Global (All)"
                            countryMode == "INCLUDE" -> "Only: ${selectedCountries.joinToString(", ")}"
                            else -> "Except: ${selectedCountries.joinToString(", ")}"
                        }
                        val deviceSummary = if (selectedDevices.contains("ALL")) (if (isBn) "সব ডিভাইস" else "All Devices") else selectedDevices.joinToString(", ")
                        val proofSummary = selectedProofTypes.joinToString(" + ") { it.replace("_", " ") }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MpDeepEmerald.copy(alpha = if (dark) 0.22f else 0.08f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(if (isBn) "এসক্রো সারাংশ" else "Launch Summary", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = mpAccentText(dark))
                                Text("• ${name.ifBlank { "Untitled" }}", style = MaterialTheme.typography.bodySmall)
                                if (taskUrl.isNotBlank()) {
                                    Text("• Link: ${taskUrl.take(48)}", style = MaterialTheme.typography.bodySmall)
                                }
                                Text("• ${formatUsd(rewardUsd, 3)}/task × $totalSlots = ${formatUsd(budgetUsd, 2)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text("• Max / user: ${effMaxPerUser}x • Wait: ${effMinWait}m", style = MaterialTheme.typography.bodySmall)
                                Text("• Devices: $deviceSummary", style = MaterialTheme.typography.bodySmall)
                                Text("• Countries: $countrySummary", style = MaterialTheme.typography.bodySmall)
                                Text("• Proof: $proofSummary", style = MaterialTheme.typography.bodySmall)
                                if (selectedProofTypes.contains("TEXT") && textProofLabel.isNotBlank()) {
                                    Text("• Text Proof: ${textProofLabel.trim()}", style = MaterialTheme.typography.bodySmall)
                                }
                                if ((selectedProofTypes.contains("SINGLE_IMAGE") || selectedProofTypes.contains("MULTI_IMAGE")) && imageProofLabel.isNotBlank()) {
                                    Text("• Image Proof: ${imageProofLabel.trim()}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        errorMsg?.let { Text(it, color = RoseError, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold) }

        // Step Navigation Buttons
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (step > 1) {
                OutlinedButton(
                    onClick = {
                        errorMsg = null
                        step -= 1
                    },
                    shape = CircleShape,
                    modifier = Modifier.height(52.dp).weight(0.36f),
                ) { Text(if (isBn) "পেছনে" else "Back", fontWeight = FontWeight.Bold) }
            }
            Button(
                onClick = {
                    errorMsg = null
                    when (step) {
                        1 -> {
                            val cleanUrl = taskUrl.trim()
                            val validTaskUrl = cleanUrl.startsWith("https://", ignoreCase = true) || cleanUrl.startsWith("http://", ignoreCase = true)
                            if (name.trim().length < 3 || instructions.trim().length < 5) {
                                errorMsg = if (isBn) "টাস্কের নাম ও নির্দেশনা দিন।" else "Enter task name and instructions."
                            } else if (!validTaskUrl) {
                                errorMsg = if (isBn) {
                                    "একটি বৈধ টাস্ক লিংক দেওয়া বাধ্যতামূলক (https://...)।"
                                } else {
                                    "A valid Task / Referral Link (https://...) is required."
                                }
                            } else step = 2
                        }
                        2 -> {
                            if (rewardUsd < gateways.minRewardUsd || budgetUsd < gateways.minBudgetUsd) {
                                errorMsg = if (isBn) "সর্বনিম্ন রিওয়ার্ড $${gateways.minRewardUsd} এবং মোট বাজেট $${gateways.minBudgetUsd}।" else "Min reward is $${gateways.minRewardUsd} and min budget is $${gateways.minBudgetUsd}."
                            } else if (countryMode != "ALL" && selectedCountries.isEmpty()) {
                                errorMsg = if (isBn) "কমপক্ষে একটি দেশ নির্বাচন করুন অথবা 'সব দেশ' রাখুন।" else "Select at least 1 country or choose All."
                            } else if (!enoughBalance) {
                                errorMsg = if (isBn) "অ্যাডভার্টাইজার ওয়ালেটে পর্যাপ্ত ব্যালেন্স নেই।" else "Insufficient Advertiser Wallet balance."
                            } else step = 3
                        }
                        else -> {
                            val needsTextProof = selectedProofTypes.contains("TEXT")
                            val needsImageProof = selectedProofTypes.contains("SINGLE_IMAGE") || selectedProofTypes.contains("MULTI_IMAGE")
                            if (needsTextProof && textProofLabel.trim().length < 3) {
                                errorMsg = if (isBn) {
                                    "টেক্সট প্রুফের জন্য কী তথ্য দিতে হবে তা লিখুন (কমপক্ষে ৩ অক্ষর)।"
                                } else {
                                    "Please specify what text proof is required (min 3 characters)."
                                }
                                return@Button
                            }
                            if (needsImageProof && imageProofLabel.trim().length < 3) {
                                errorMsg = if (isBn) {
                                    "ইমেজ প্রুফের জন্য কিসের স্ক্রিনশট দিতে হবে তা লিখুন (কমপক্ষে ৩ অক্ষর)।"
                                } else {
                                    "Please specify what screenshot proof is required (min 3 characters)."
                                }
                                return@Button
                            }
                            val mediaList = mediaUrlsRaw.split(",").map { it.trim() }.filter { it.startsWith("http") }
                            val effCountryMode = if (countryMode == "ALL" || selectedCountries.isEmpty()) "ALL" else countryMode
                            val effCountries = if (effCountryMode == "ALL") emptyList() else selectedCountries.toList()
                            val effDevices = if (selectedDevices.contains("ALL") || selectedDevices.isEmpty()) listOf("ALL") else selectedDevices.toList()
                            val allowedCountriesStr = if (effCountryMode == "ALL") "ALL" else "${if (effCountryMode == "EXCLUDE") "EXCEPT:" else ""}${effCountries.joinToString(",")}"
                            val allowedDevicesStr = effDevices.joinToString(",")
                            val effMaxPerUser = (maxPerUserText.trim().toIntOrNull() ?: 1).coerceIn(1, 1000)
                            val effMinWait = (minSubmitMinutesText.trim().toIntOrNull() ?: 0).coerceIn(0, 120)

                            submitting = true
                            scope.launch {
                                val primaryProof = when {
                                    selectedProofTypes.contains("MULTI_IMAGE") -> "MULTI_IMAGE"
                                    selectedProofTypes.contains("SINGLE_IMAGE") -> "SINGLE_IMAGE"
                                    selectedProofTypes.contains("VIDEO_LINK") -> "VIDEO_LINK"
                                    else -> "TEXT"
                                }
                                val endpoint = if (isRelaunch) "/api/marketplace/campaign/relaunch" else "/api/marketplace/campaign/create"
                                val payload = JSONObject()
                                    .put("name", name.trim())
                                    .put("taskUrl", taskUrl.trim())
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
                                    .put("countryMode", effCountryMode)
                                    .put("countries", JSONArray(effCountries))
                                    .put("allowedCountries", allowedCountriesStr)
                                    .put("devices", JSONArray(effDevices))
                                    .put("allowedDevices", allowedDevicesStr)
                                    .put("proofType", primaryProof)
                                    .put("proofTypes", JSONArray(selectedProofTypes.toList()))
                                    .put("textProofLabel", if (needsTextProof) textProofLabel.trim() else "")
                                    .put("imageProofLabel", if (needsImageProof) imageProofLabel.trim() else "")
                                    .put("maxPerUser", effMaxPerUser)
                                    .put("allowRepeat", effMaxPerUser > 1)
                                    .put("minSubmitMinutes", effMinWait)
                                if (isRelaunch) {
                                    payload.put("campaignId", relaunchCampaignId)
                                }
                                BackendApiClient.post(
                                    endpoint,
                                    payload,
                                ).onSuccess {
                                    val msg = if (isRelaunch) {
                                        if (isBn) "টাস্ক এডিট করে পুনরায় চালু হয়েছে!" else "Task updated and relaunched!"
                                    } else {
                                        if (isBn) "টাস্ক চালু হয়েছে এবং বাজেট এসক্রোতে লক করা হয়েছে!" else "Task posted and budget locked in escrow!"
                                    }
                                    onCreated(msg)
                                }.onFailure { errorMsg = it.message ?: if (isRelaunch) "Relaunch failed" else "Task creation failed" }
                                submitting = false
                            }
                        }
                    }
                },
                enabled = !submitting && !uploadingLogo,
                colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald),
                shape = CircleShape,
                modifier = Modifier.weight(if (step > 1) 0.64f else 1f).height(52.dp).testTag(if (step == 3) "adv_create_campaign_btn" else "adv_wizard_next_btn"),
            ) {
                if (submitting) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    if (step == 3) Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                    if (step == 3) Spacer(Modifier.width(8.dp))
                    Text(
                        text = when (step) {
                            1 -> if (isBn) "পরবর্তী: রিওয়ার্ড ও টার্গেটিং" else "Next: Reward & Targeting"
                            2 -> if (isBn) "পরবর্তী: প্রুফ ও লঞ্চ" else "Next: Proof & Launch"
                            else -> if (isRelaunch) {
                                if (isBn) "রিলঞ্চ করুন (${formatUsd(budgetUsd, 2)})" else "Relaunch (${formatUsd(budgetUsd, 2)})"
                            } else {
                                if (isBn) "পোস্ট করুন (${formatUsd(budgetUsd, 2)})" else "Post Task (${formatUsd(budgetUsd, 2)})"
                            }
                        },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (step < 3) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        MpAdvertiserPolicyCard(isBn = isBn, commissionPercent = gateways.commissionPercent)
        Spacer(Modifier.height(10.dp))
    }

    if (showCountryPicker) {
        CountryPickerDialog(
            isExclude = countryMode == "EXCLUDE",
            selected = selectedCountries.toSet(),
            isBn = isBn,
            onDismiss = { showCountryPicker = false },
            onToggle = { code ->
                if (selectedCountries.contains(code)) selectedCountries.remove(code)
                else selectedCountries.add(code)
            },
            onClear = { selectedCountries.clear() },
        )
    }
}

@Composable
private fun WizardStepper(currentStep: Int, onStepTap: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 1..3) {
            val active = i == currentStep
            val done = i < currentStep
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (active || done) MpDeepEmerald else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(enabled = done) { onStepTap(i) },
                contentAlignment = Alignment.Center,
            ) {
                if (done) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                } else {
                    Text(
                        text = "$i",
                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (i < 3) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .background(if (i < currentStep) MpDeepEmerald else MaterialTheme.colorScheme.surfaceVariant),
                )
            }
        }
    }
}

@Composable
private fun DashedMediaCard(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isAppDarkTheme()
    val accent = mpAccentText(dark)
    val strokeColor = if (active) accent else accent.copy(alpha = 0.55f)
    Box(
        modifier = modifier
            .height(78.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) MpDeepEmerald.copy(alpha = if (dark) 0.22f else 0.10f) else MpDeepEmerald.copy(alpha = if (dark) 0.12f else 0.04f))
            .drawBehind {
                drawRoundRect(
                    color = strokeColor,
                    cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
                )
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = accent, maxLines = 1)
        }
    }
}

@Composable
private fun DeviceFilterChip(label: String, selected: Boolean, onClick: () -> Unit, testTag: String) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MpDeepEmerald else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.height(48.dp).testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun CountryPickerDialog(
    isExclude: Boolean,
    selected: Set<String>,
    isBn: Boolean,
    onDismiss: () -> Unit,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val list = MARKETPLACE_COUNTRIES.filter {
        val q = query.trim()
        q.isBlank() || it.name.contains(q, ignoreCase = true) || it.code.contains(q, ignoreCase = true)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isExclude) (if (isBn) "নিষিদ্ধ দেশ নির্বাচন" else "Exclude Countries")
                else (if (isBn) "অনুমোদিত দেশ নির্বাচন" else "Include Countries"),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(if (isBn) "দেশ খুঁজুন..." else "Search country...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
                    items(list, key = { it.code }) { item ->
                        val checked = selected.contains(item.code)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggle(item.code) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked, onCheckedChange = { onToggle(item.code) })
                            Text("${item.name} (${item.code})", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald)) {
                Text(if (isBn) "সম্পন্ন (${selected.size})" else "Done (${selected.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onClear) { Text(if (isBn) "সব মুছুন" else "Clear") }
        },
    )
}
