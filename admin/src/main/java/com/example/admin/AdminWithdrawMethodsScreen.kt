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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.AppConstants
import com.example.data.model.AppConfig
import com.example.data.model.WithdrawOption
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
internal fun AdminWithdrawMethodsScreen(
    config: AppConfig,
    isBusy: Boolean,
    onSaveConfig: (AppConfig) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val methods = remember(config.withdrawOptions) {
        mutableStateListOf<WithdrawOption>().apply {
            addAll(config.withdrawOptions.ifEmpty { WithdrawOption.defaults() })
        }
    }

    var newLabel by remember { mutableStateOf("") }
    var newNetwork by remember { mutableStateOf("") }
    var newCurrency by remember { mutableStateOf("BDT") }
    var newMinCoins by remember { mutableStateOf("1000") }
    var newFirstMinCoins by remember { mutableStateOf("500") }
    var newNextMinCoins by remember { mutableStateOf("1000") }
    var newDescription by remember { mutableStateOf("") }

    var activeUploadId by remember { mutableStateOf<String?>(null) }
    var uploadMsg by remember { mutableStateOf<String?>(null) }
    var uploadIsError by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val targetId = activeUploadId
        if (uri == null || targetId == null) {
            activeUploadId = null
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
                activeUploadId = null
                return@launch
            }
            BackendApiClient.post(
                "/api/marketplace/upload-image",
                JSONObject().put("imageBase64", base64),
            ).onSuccess { resp ->
                val url = resp.optString("url").ifBlank { resp.optString("imageUrl") }
                if (url.startsWith("http")) {
                    val idx = methods.indexOfFirst { it.id == targetId }
                    if (idx >= 0) {
                        methods[idx] = methods[idx].copy(logoUrl = url)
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
            activeUploadId = null
        }
    }

    fun pickLogoFor(id: String) {
        activeUploadId = id
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Withdrawal Methods",
                subtitle = "Set logos, details, policy & toggle payout methods shown in the user app",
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

        itemsIndexed(methods, key = { _, m -> m.id }) { idx, opt ->
            WithdrawMethodEditorCard(
                option = opt,
                canDelete = methods.size > 1,
                uploading = activeUploadId == opt.id,
                onUpdate = { updated -> methods[idx] = updated },
                onPickImage = { pickLogoFor(opt.id) },
                onDelete = { if (methods.size > 1) methods.removeAt(idx) },
            )
        }

        item {
            GlassCard(accentBorder = ElectricEmerald.copy(alpha = 0.45f), elevation = 5.dp) {
                Text(
                    text = "Add New Withdrawal Method",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftTextField(
                        value = newLabel,
                        onValueChange = { newLabel = it.take(28) },
                        label = "Method Name",
                        placeholder = "Rocket / Binance",
                        modifier = Modifier.weight(1f),
                        testTag = "admin_wd_new_label",
                    )
                    SoftTextField(
                        value = newNetwork,
                        onValueChange = { newNetwork = it.take(28) },
                        label = "Network / Type",
                        placeholder = "Mobile Banking",
                        modifier = Modifier.weight(1f),
                        testTag = "admin_wd_new_network",
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftTextField(
                        value = newCurrency,
                        onValueChange = { newCurrency = it.uppercase().take(8) },
                        label = "Currency",
                        placeholder = "BDT / USDT",
                        modifier = Modifier.weight(1f),
                        testTag = "admin_wd_new_currency",
                    )
                    SoftTextField(
                        value = newMinCoins,
                        onValueChange = { newMinCoins = it.filter(Char::isDigit).take(7) },
                        label = "Fallback Min (Leaves)",
                        placeholder = "1000",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        testTag = "admin_wd_new_min",
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftTextField(
                        value = newFirstMinCoins,
                        onValueChange = { newFirstMinCoins = it.filter(Char::isDigit).take(7) },
                        label = "1st Time Min",
                        placeholder = "500",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        testTag = "admin_wd_new_first_min",
                    )
                    SoftTextField(
                        value = newNextMinCoins,
                        onValueChange = { newNextMinCoins = it.filter(Char::isDigit).take(7) },
                        label = "Next Time Min",
                        placeholder = "1000",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        testTag = "admin_wd_new_next_min",
                    )
                }
                Spacer(Modifier.height(8.dp))
                SoftTextField(
                    value = newDescription,
                    onValueChange = { newDescription = it.take(300) },
                    label = "Short Details (Optional)",
                    placeholder = "Instant payout within 24h",
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "admin_wd_new_desc",
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        val cleanLabel = newLabel.trim()
                        val cleanNet = newNetwork.trim()
                        if (cleanLabel.isNotBlank() && cleanNet.isNotBlank() && methods.size < 20) {
                            val rawId = AppConstants.sanitizeId("${cleanLabel.lowercase()}_${cleanNet.lowercase()}")
                            val uniqueId = if (methods.any { it.id == rawId }) "${rawId}_${System.currentTimeMillis() % 10000}" else rawId
                            val fallbackMin = (newMinCoins.toLongOrNull() ?: 1000L).coerceAtLeast(10L)
                            val firstMin = (newFirstMinCoins.toLongOrNull() ?: fallbackMin).coerceAtLeast(0L)
                            val nextMin = (newNextMinCoins.toLongOrNull() ?: fallbackMin).coerceAtLeast(0L)
                            methods.add(
                                WithdrawOption(
                                    id = uniqueId,
                                    label = cleanLabel,
                                    network = cleanNet,
                                    currency = newCurrency.trim().ifBlank { "BDT" },
                                    minCoins = fallbackMin,
                                    firstWithdrawMinCoins = firstMin,
                                    subsequentWithdrawMinCoins = nextMin,
                                    enabled = true,
                                    description = newDescription.trim(),
                                )
                            )
                            newLabel = ""
                            newNetwork = ""
                            newDescription = ""
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_wd_add_btn"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Method")
                }
            }
        }

        item {
            Button(
                onClick = {
                    val sanitized = methods
                        .filter { it.label.isNotBlank() && it.network.isNotBlank() }
                        .take(20)
                        .ifEmpty { WithdrawOption.defaults() }
                    onSaveConfig(config.copy(withdrawOptions = sanitized))
                },
                enabled = !isBusy && activeUploadId == null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("admin_wd_methods_save_btn"),
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save Withdrawal Methods", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun WithdrawMethodEditorCard(
    option: WithdrawOption,
    canDelete: Boolean,
    uploading: Boolean,
    onUpdate: (WithdrawOption) -> Unit,
    onPickImage: () -> Unit,
    onDelete: () -> Unit,
) {
    GlassCard(
        elevation = 5.dp,
        accentBorder = if (option.enabled) CyberCyan.copy(alpha = 0.4f) else RoseError.copy(alpha = 0.35f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (option.logoUrl.startsWith("http")) {
                    AsyncImage(
                        model = option.logoUrl,
                        contentDescription = option.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(Icons.Filled.Image, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${option.label} • ${option.currency}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                OutlinedButton(
                    onClick = onPickImage,
                    enabled = !uploading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp).testTag("admin_wd_pick_logo_${option.id}"),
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
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Switch(
                    checked = option.enabled,
                    onCheckedChange = { onUpdate(option.copy(enabled = it)) },
                    modifier = Modifier.testTag("admin_wd_toggle_${option.id}"),
                )
                if (canDelete) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("admin_wd_delete_${option.id}"),
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = "Remove ${option.label}", tint = RoseError)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        SoftTextField(
            value = option.logoUrl,
            onValueChange = { onUpdate(option.copy(logoUrl = it.take(600))) },
            label = "Logo Image URL",
            placeholder = "https://...",
            testTag = "admin_wd_logo_url_${option.id}",
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftTextField(
                value = option.label,
                onValueChange = { onUpdate(option.copy(label = it.take(28))) },
                label = "Method Name",
                testTag = "admin_wd_label_${option.id}",
                modifier = Modifier.weight(1f),
            )
            SoftTextField(
                value = option.network,
                onValueChange = { onUpdate(option.copy(network = it.take(28))) },
                label = "Network",
                testTag = "admin_wd_network_${option.id}",
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftTextField(
                value = option.currency,
                onValueChange = { onUpdate(option.copy(currency = it.uppercase().take(8))) },
                label = "Currency",
                testTag = "admin_wd_currency_${option.id}",
                modifier = Modifier.weight(1f),
            )
            SoftTextField(
                value = option.minCoins.toString(),
                onValueChange = { raw ->
                    val parsed = raw.filter(Char::isDigit).take(7).toLongOrNull() ?: 0L
                    onUpdate(option.copy(minCoins = parsed))
                },
                label = "Fallback Min",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                testTag = "admin_wd_min_${option.id}",
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftTextField(
                value = if (option.firstWithdrawMinCoins > 0L) option.firstWithdrawMinCoins.toString() else "",
                onValueChange = { raw ->
                    val parsed = raw.filter(Char::isDigit).take(7).toLongOrNull() ?: 0L
                    onUpdate(option.copy(firstWithdrawMinCoins = parsed))
                },
                label = "1st Time Min (Leaves)",
                placeholder = option.minCoins.toString(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                testTag = "admin_wd_first_min_${option.id}",
                modifier = Modifier.weight(1f),
            )
            SoftTextField(
                value = if (option.subsequentWithdrawMinCoins > 0L) option.subsequentWithdrawMinCoins.toString() else "",
                onValueChange = { raw ->
                    val parsed = raw.filter(Char::isDigit).take(7).toLongOrNull() ?: 0L
                    onUpdate(option.copy(subsequentWithdrawMinCoins = parsed))
                },
                label = "Next Time Min (Leaves)",
                placeholder = option.minCoins.toString(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                testTag = "admin_wd_next_min_${option.id}",
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        SoftTextField(
            value = option.description,
            onValueChange = { onUpdate(option.copy(description = it.take(300))) },
            label = "Details (shown on list card beside logo)",
            placeholder = "e.g., Personal number • Paid within 12–24h",
            singleLine = false,
            minLines = 1,
            maxLines = 3,
            testTag = "admin_wd_desc_${option.id}",
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        SoftTextField(
            value = option.policy,
            onValueChange = { onUpdate(option.copy(policy = it.take(2000))) },
            label = "Policy & Instructions (optional, shown on withdraw page)",
            placeholder = "Leave empty if none",
            singleLine = false,
            minLines = 2,
            maxLines = 4,
            testTag = "admin_wd_policy_${option.id}",
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
