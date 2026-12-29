package com.example.admin

import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.AppConfig
import com.example.data.remote.BackendApiClient
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SoftTextField
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
internal fun AdminEarnItemsScreen(
    config: AppConfig,
    isBusy: Boolean,
    onSaveConfig: (AppConfig) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var checkInLogo by remember(config.earnCheckInLogoUrl) { mutableStateOf(config.earnCheckInLogoUrl) }
    var checkInPolicy by remember(config.earnCheckInPolicy) { mutableStateOf(config.earnCheckInPolicy) }

    var socialLogo by remember(config.earnSocialLogoUrl) { mutableStateOf(config.earnSocialLogoUrl) }
    var socialPolicy by remember(config.earnSocialPolicy) { mutableStateOf(config.earnSocialPolicy) }

    var offerwallLogo by remember(config.earnOfferwallLogoUrl) { mutableStateOf(config.earnOfferwallLogoUrl) }
    var offerwallPolicy by remember(config.earnOfferwallPolicy) { mutableStateOf(config.earnOfferwallPolicy) }

    var tasksLogo by remember(config.earnTasksLogoUrl) { mutableStateOf(config.earnTasksLogoUrl) }
    var tasksPolicy by remember(config.earnTasksPolicy) { mutableStateOf(config.earnTasksPolicy) }

    var watchAdsLogo by remember(config.earnWatchAdsLogoUrl) { mutableStateOf(config.earnWatchAdsLogoUrl) }
    var watchAdsPolicy by remember(config.earnWatchAdsPolicy) { mutableStateOf(config.earnWatchAdsPolicy) }

    var activeUploadKey by remember { mutableStateOf<String?>(null) }
    var uploadMsg by remember { mutableStateOf<String?>(null) }
    var uploadIsError by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val key = activeUploadKey
        if (uri == null || key == null) {
            activeUploadKey = null
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            uploadMsg = "Uploading logo..."
            uploadIsError = false
            val base64 = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val bytes = stream.readBytes()
                        if (bytes.size > 4 * 1024 * 1024) return@use null
                        Base64.encodeToString(bytes, Base64.NO_WRAP)
                    }
                }.getOrNull()
            }
            if (base64.isNullOrBlank()) {
                uploadMsg = "Could not read image (max 4 MB)."
                uploadIsError = true
                activeUploadKey = null
                return@launch
            }
            BackendApiClient.post(
                "/api/marketplace/upload-image",
                JSONObject().put("imageBase64", base64),
            ).onSuccess { resp ->
                val url = resp.optString("url").ifBlank { resp.optString("imageUrl") }
                if (url.startsWith("http")) {
                    when (key) {
                        "checkin" -> checkInLogo = url
                        "social" -> socialLogo = url
                        "offerwall" -> offerwallLogo = url
                        "tasks" -> tasksLogo = url
                        "watch_ads" -> watchAdsLogo = url
                    }
                    uploadMsg = "Logo uploaded! Tap Save below."
                    uploadIsError = false
                } else {
                    uploadMsg = resp.optString("error").ifBlank { "Upload failed. Paste an image URL instead." }
                    uploadIsError = true
                }
            }.onFailure { err ->
                uploadMsg = err.message ?: "Upload failed. Paste an image URL instead."
                uploadIsError = true
            }
            activeUploadKey = null
        }
    }

    fun pickLogoFor(key: String) {
        activeUploadKey = key
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Earn Items (Logos & Policies)",
                subtitle = "Upload logos via Photo Picker or URL, and add optional per-item policy",
            )
        }

        if (!uploadMsg.isNullOrBlank()) {
            item {
                GlassCard(
                    accentBorder = if (uploadIsError) RoseError else ElectricEmerald,
                    elevation = 3.dp,
                    contentPadding = PaddingValues(12.dp),
                ) {
                    Text(
                        text = uploadMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uploadIsError) RoseError else ElectricEmerald,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        item {
            EarnItemEditorCard(
                key = "checkin",
                title = "Daily Check-In",
                logoUrl = checkInLogo,
                policy = checkInPolicy,
                uploading = activeUploadKey == "checkin",
                onLogoUrlChange = { checkInLogo = it },
                onPolicyChange = { checkInPolicy = it },
                onPickImage = { pickLogoFor("checkin") },
            )
        }
        item {
            EarnItemEditorCard(
                key = "social",
                title = "Social (Instagram)",
                logoUrl = socialLogo,
                policy = socialPolicy,
                uploading = activeUploadKey == "social",
                onLogoUrlChange = { socialLogo = it },
                onPolicyChange = { socialPolicy = it },
                onPickImage = { pickLogoFor("social") },
            )
        }
        item {
            EarnItemEditorCard(
                key = "offerwall",
                title = "Offerwall (Offers)",
                logoUrl = offerwallLogo,
                policy = offerwallPolicy,
                uploading = activeUploadKey == "offerwall",
                onLogoUrlChange = { offerwallLogo = it },
                onPolicyChange = { offerwallPolicy = it },
                onPickImage = { pickLogoFor("offerwall") },
            )
        }
        item {
            EarnItemEditorCard(
                key = "tasks",
                title = "Tasks Marketplace",
                logoUrl = tasksLogo,
                policy = tasksPolicy,
                uploading = activeUploadKey == "tasks",
                onLogoUrlChange = { tasksLogo = it },
                onPolicyChange = { tasksPolicy = it },
                onPickImage = { pickLogoFor("tasks") },
            )
        }
        item {
            EarnItemEditorCard(
                key = "watch_ads",
                title = "Watch & Earn (Video Ads)",
                logoUrl = watchAdsLogo,
                policy = watchAdsPolicy,
                uploading = activeUploadKey == "watch_ads",
                onLogoUrlChange = { watchAdsLogo = it },
                onPolicyChange = { watchAdsPolicy = it },
                onPickImage = { pickLogoFor("watch_ads") },
            )
        }

        item {
            Button(
                onClick = {
                    onSaveConfig(
                        config.copy(
                            earnCheckInLogoUrl = checkInLogo.trim(),
                            earnCheckInPolicy = checkInPolicy.trim(),
                            earnSocialLogoUrl = socialLogo.trim(),
                            earnSocialPolicy = socialPolicy.trim(),
                            earnOfferwallLogoUrl = offerwallLogo.trim(),
                            earnOfferwallPolicy = offerwallPolicy.trim(),
                            earnTasksLogoUrl = tasksLogo.trim(),
                            earnTasksPolicy = tasksPolicy.trim(),
                            earnWatchAdsLogoUrl = watchAdsLogo.trim(),
                            earnWatchAdsPolicy = watchAdsPolicy.trim(),
                        )
                    )
                },
                enabled = !isBusy && activeUploadKey == null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("admin_earn_items_save_btn"),
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save Earn Logos & Policies", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun EarnItemEditorCard(
    key: String,
    title: String,
    logoUrl: String,
    policy: String,
    uploading: Boolean,
    onLogoUrlChange: (String) -> Unit,
    onPolicyChange: (String) -> Unit,
    onPickImage: () -> Unit,
) {
    GlassCard(elevation = 5.dp, accentBorder = CyberCyan.copy(alpha = 0.35f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (logoUrl.startsWith("http")) {
                    AsyncImage(
                        model = logoUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(Icons.Filled.Image, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedButton(
                    onClick = onPickImage,
                    enabled = !uploading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp).testTag("admin_earn_pick_logo_$key"),
                ) {
                    if (uploading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Pick Logo", maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        SoftTextField(
            value = logoUrl,
            onValueChange = { onLogoUrlChange(it.take(600)) },
            label = "Logo Image URL",
            placeholder = "https://...",
            testTag = "admin_earn_logo_url_$key",
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        SoftTextField(
            value = policy,
            onValueChange = { onPolicyChange(it.take(2000)) },
            label = "Policy & Rules (Optional — shown on item detail page)",
            placeholder = "Leave empty if no extra policy",
            singleLine = false,
            minLines = 2,
            maxLines = 5,
            testTag = "admin_earn_policy_$key",
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
