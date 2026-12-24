package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.LocalStrings
import com.example.core.ThemeMode
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import com.example.ui.viewmodel.MainUiState

@Composable
fun ProfileScreen(
    state: MainUiState,
    onSetTheme: (ThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onTogglePush: (Boolean) -> Unit,
    onRecheckSecurity: () -> Unit,
    onUpdateName: (String) -> Unit,
    onApplyReferral: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val user = state.user
    var editingName by remember { mutableStateOf(false) }
    var nameDraft by remember(user?.displayName) { mutableStateOf(user?.displayName.orEmpty()) }
    var refInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SectionHeader(title = strings.profileTitle)

        // User Card
        GlassCard(accentBorder = ElectricEmerald.copy(alpha = 0.45f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(ElectricEmerald, CyberCyan))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = (user?.displayName?.firstOrNull() ?: 'U').uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(user?.displayName ?: "Player", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(user?.email.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { editingName = !editingName }, modifier = Modifier.testTag("profile_edit_name_btn")) {
                    Icon(Icons.Filled.Edit, contentDescription = strings.editName)
                }
            }
            if (editingName) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it.take(80) },
                        label = { Text(strings.editName) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onUpdateName(nameDraft.trim())
                            editingName = false
                        },
                        enabled = nameDraft.trim().length >= 2 && !state.isBusy,
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text(strings.save)
                    }
                }
            }
        }

        // Theme Toggle (Auto / Light / Dark)
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(strings.appearance, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.themeMode == ThemeMode.SYSTEM,
                    onClick = { onSetTheme(ThemeMode.SYSTEM) },
                    label = { Text(strings.themeAuto) },
                    modifier = Modifier.weight(1f).testTag("theme_chip_auto"),
                )
                FilterChip(
                    selected = state.themeMode == ThemeMode.LIGHT,
                    onClick = { onSetTheme(ThemeMode.LIGHT) },
                    label = { Text(strings.themeLight) },
                    modifier = Modifier.weight(1f).testTag("theme_chip_light"),
                )
                FilterChip(
                    selected = state.themeMode == ThemeMode.DARK,
                    onClick = { onSetTheme(ThemeMode.DARK) },
                    label = { Text(strings.themeDark) },
                    modifier = Modifier.weight(1f).testTag("theme_chip_dark"),
                )
            }
        }

        // Language Toggle (Auto by country / বাংলা / English)
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Language, contentDescription = null, tint = CyberCyan)
                Spacer(Modifier.width(8.dp))
                Text(strings.language, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.language == AppLanguage.AUTO,
                    onClick = { onSetLanguage(AppLanguage.AUTO) },
                    label = { Text(strings.langAuto) },
                    modifier = Modifier.weight(1f).testTag("lang_chip_auto"),
                )
                FilterChip(
                    selected = state.language == AppLanguage.BN,
                    onClick = { onSetLanguage(AppLanguage.BN) },
                    label = { Text(strings.langBn) },
                    modifier = Modifier.weight(1f).testTag("lang_chip_bn"),
                )
                FilterChip(
                    selected = state.language == AppLanguage.EN,
                    onClick = { onSetLanguage(AppLanguage.EN) },
                    label = { Text(strings.langEn) },
                    modifier = Modifier.weight(1f).testTag("lang_chip_en"),
                )
            }
        }

        // Push Notifications Toggle Card
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (strings.isBengali) "পুশ নোটিফিকেশন" else "Push Notifications",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (strings.isBengali) "উইথড্র, সাপোর্ট ও আপডেট অ্যালার্ট" else "Withdraw, support & update alerts",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = state.pushEnabled,
                    onCheckedChange = onTogglePush,
                    modifier = Modifier.testTag("profile_push_switch"),
                )
            }
        }

        // Security Status Card
        GlassCard(accentBorder = (if (state.securityReport.hasAnyIssue) RoseError else ElectricEmerald).copy(alpha = 0.45f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (state.securityReport.hasAnyIssue) Icons.Filled.Warning else Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = if (state.securityReport.hasAnyIssue) RoseError else ElectricEmerald,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(strings.securityStatus, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                StatusChip(
                    text = if (state.securityReport.hasAnyIssue) strings.securityIssue else strings.securitySafe,
                    color = if (state.securityReport.hasAnyIssue) RoseError else ElectricEmerald,
                )
            }
            if (state.securityReport.issues.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                state.securityReport.issues.forEach { issue ->
                    Text(
                        text = "• ${if (strings.isBengali) issue.titleBn else issue.titleEn}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = RoseError,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onRecheckSecurity,
                enabled = !state.isCheckingSecurity,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("profile_security_recheck_btn"),
            ) {
                Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.recheckSecurity)
            }
        }

        // Referral Program Card
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.GroupAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(strings.referralProgram, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Text(strings.referralHint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            val code = user?.referralCode.orEmpty()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = code.ifBlank { "------" },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("CoinMint Code", code))
                    },
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = strings.copyCode, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.copyCode)
                }
                Button(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "Join CoinMint with my referral code: $code")
                        }
                        context.startActivity(Intent.createChooser(sendIntent, strings.shareCode))
                    },
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Filled.Share, contentDescription = strings.shareCode, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.shareCode)
                }
            }
            if (user?.referredBy.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = refInput,
                        onValueChange = { refInput = it.uppercase().take(16) },
                        label = { Text(strings.applyReferral) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onApplyReferral(refInput.trim()) },
                        enabled = refInput.trim().length >= 4 && !state.isBusy,
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text(strings.save)
                    }
                }
            }
        }

        // Sign Out Button
        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("profile_sign_out_btn"),
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(strings.signOut)
        }
        Spacer(Modifier.height(16.dp))
    }
}
