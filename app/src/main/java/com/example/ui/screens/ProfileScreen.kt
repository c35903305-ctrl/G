package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.example.core.AppConstants
import com.example.core.AppLanguage
import com.example.core.LeafLevels
import com.example.core.LocalStrings
import com.example.core.ProfitCalculator
import com.example.core.ThemeMode
import com.example.ui.components.GlassCard
import com.example.ui.components.LeafLevelBadge
import com.example.ui.components.LeafLevelProgressBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShadowDropdownSelector
import com.example.ui.components.SoftTextField
import com.example.ui.components.StatusChip
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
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
    val dark = isAppDarkTheme()
    val user = state.user
    var editingName by remember { mutableStateOf(false) }
    var nameDraft by remember(user?.displayName) { mutableStateOf(user?.displayName.orEmpty()) }
    var refInput by remember { mutableStateOf("") }
    val ownCode = user?.referralCode.orEmpty().trim().uppercase()
    val isSelfRef = ownCode.isNotEmpty() && refInput.trim().uppercase() == ownCode

    val refIncomeCoins = user?.referralIncome ?: 0.0
    val refIncomeBdt = ProfitCalculator.round2(
        ProfitCalculator.coinsToBdt(refIncomeCoins, state.config.coinsPerUsd, state.usdtToBdtRate)
    )

    val levelProgress = LeafLevels.resolve(user?.totalEarned ?: 0.0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SectionHeader(title = strings.profileTitle)

        // User Card with current Leaf Level Badge
        GlassCard(accentBorder = levelProgress.current.primaryColor, elevation = 9.dp) {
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
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(user?.displayName ?: "Player", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text(user?.email.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                LeafLevelBadge(
                    level = levelProgress.current,
                    size = 56.dp,
                    unlocked = true,
                    modifier = Modifier.testTag("profile_level_badge"),
                )
                IconButton(onClick = { editingName = !editingName }, modifier = Modifier.testTag("profile_edit_name_btn")) {
                    Icon(Icons.Filled.Edit, contentDescription = strings.editName)
                }
            }
            Spacer(Modifier.height(12.dp))
            LeafLevelProgressBar(
                progress = levelProgress,
                isBengali = strings.isBengali,
                onDarkBackground = false,
            )
            if (editingName) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SoftTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it.take(80) },
                        label = strings.editName,
                        placeholder = strings.editName,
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

        // 10-Level Leaf Roadmap Card
        GlassCard(elevation = 7.dp, accentBorder = AmberGold) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (strings.isBengali) "পাতা লেভেল রোডম্যাপ (১০ টি)" else "Leaf Level Roadmap (10)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                StatusChip(
                    text = "Lv ${levelProgress.current.level}/10",
                    color = levelProgress.current.primaryColor,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LeafLevels.ALL.forEach { lvl ->
                    val unlocked = (user?.totalEarned ?: 0.0) >= lvl.requiredEarned.toDouble()
                    val isCurrent = levelProgress.current.level == lvl.level
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isCurrent) {
                            lvl.primaryColor.copy(alpha = if (dark) 0.25f else 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (unlocked) 0.65f else 0.35f)
                        },
                        modifier = Modifier
                            .width(102.dp)
                            .then(
                                if (isCurrent) {
                                    Modifier.border(1.5.dp, lvl.primaryColor, RoundedCornerShape(16.dp))
                                } else {
                                    Modifier
                                }
                            ),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            LeafLevelBadge(level = lvl, size = 50.dp, unlocked = unlocked)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = lvl.displayName(strings.isBengali),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                            Text(
                                text = AppConstants.formatCoins(lvl.requiredEarned, state.config.coinsPerUsd),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Referral Income Card (prominent total earned + count + self-referral guard)
        GlassCard(accentBorder = AmberGold, elevation = 8.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.GroupAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(strings.referralProgram, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.weight(1f),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = strings.referralsLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = AppConstants.formatCount(user?.referralCount ?: 0L),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (dark) Color(0xFF15382B) else Color(0xFFE3F0E7),
                    modifier = Modifier.weight(1.2f),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = strings.referralIncomeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (dark) Color(0xFF9AD9BE) else Color(0xFF176B4D),
                        )
                        Text(
                            text = AppConstants.formatCoins(refIncomeCoins, state.config.coinsPerUsd),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (dark) Color(0xFFD5F2E5) else Color(0xFF10543C),
                        )
                        Text(
                            text = "≈ ৳$refIncomeBdt",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (dark) Color(0xFF9AD9BE) else Color(0xFF176B4D),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusChip(
                    text = "${strings.referralCommissionLabel}: ${state.config.referralCommissionPercent}%",
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(strings.referralHint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = ownCode.ifBlank { "------" },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Leaf Rewards Code", ownCode))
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
                            putExtra(Intent.EXTRA_TEXT, "Join Leaf Rewards with my referral code: $ownCode")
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
            if (user?.referredBy.isNullOrBlank() && user?.referralLocked != true && user?.referralSkipped != true) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SoftTextField(
                        value = refInput,
                        onValueChange = { refInput = it.uppercase().take(16) },
                        label = strings.applyReferral,
                        placeholder = "AB12CD34",
                        isError = isSelfRef,
                        singleLine = true,
                        testTag = "referral_code_input",
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onApplyReferral(refInput.trim()) },
                        enabled = refInput.trim().length >= 4 && !isSelfRef && !state.isBusy,
                        modifier = Modifier.height(48.dp).testTag("referral_apply_btn"),
                    ) {
                        Text(strings.save)
                    }
                }
                if (isSelfRef) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = strings.selfReferralError,
                        style = MaterialTheme.typography.labelMedium,
                        color = RoseError,
                    )
                }
            }
        }

        // My Referrals List & Active/Inactive Progress Tracker
        ReferralProgressCard(refreshKey = user?.referralCount ?: 0L)

        // Theme & Language Dropdowns (replaces cluttered side-by-side chips)
        GlassCard(elevation = 7.dp) {
            ShadowDropdownSelector(
                label = strings.appearance,
                items = ThemeMode.entries,
                selectedItem = state.themeMode,
                itemLabel = { mode ->
                    when (mode) {
                        ThemeMode.SYSTEM -> strings.themeAuto
                        ThemeMode.LIGHT -> strings.themeLight
                        ThemeMode.DARK -> strings.themeDark
                    }
                },
                onSelect = onSetTheme,
                testTag = "profile_theme_dropdown",
            )
            Spacer(Modifier.height(12.dp))
            ShadowDropdownSelector(
                label = strings.language,
                items = AppLanguage.entries,
                selectedItem = state.language,
                itemLabel = { lang ->
                    when (lang) {
                        AppLanguage.AUTO -> strings.langAuto
                        AppLanguage.BN -> strings.langBn
                        AppLanguage.EN -> strings.langEn
                    }
                },
                onSelect = onSetLanguage,
                testTag = "profile_language_dropdown",
            )
        }

        // Push Notifications Toggle Card
        GlassCard(elevation = 6.dp) {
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
                            color = MaterialTheme.colorScheme.onSurface,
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
        GlassCard(accentBorder = if (state.securityReport.hasAnyIssue) RoseError else ElectricEmerald, elevation = 6.dp) {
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
                    Text(strings.securityStatus, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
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
