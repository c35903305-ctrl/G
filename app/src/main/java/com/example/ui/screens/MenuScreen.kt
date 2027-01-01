package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.core.AppLanguage
import com.example.core.DashboardMode
import com.example.core.LeafLevels
import com.example.core.LocalStrings
import com.example.core.ThemeMode
import com.example.ui.components.GlassCard
import com.example.ui.components.LeafLevelChip
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShadowDropdownSelector
import com.example.ui.components.StatusChip
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError
import com.example.ui.viewmodel.MainUiState

@Composable
fun MenuScreen(
    state: MainUiState,
    onOpenProfile: () -> Unit,
    onOpenActivities: () -> Unit,
    onOpenNews: () -> Unit,
    onOpenContests: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAirdrop: () -> Unit = {},
    onOpenRoadmap: () -> Unit = {},
    onSetTheme: (ThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetDashboardMode: (DashboardMode) -> Unit = {},
    onSignOut: () -> Unit,
) {
    val strings = LocalStrings.current
    val dark = isAppDarkTheme()
    val user = state.user
    val hasOpenTicket = state.tickets.any { it.status == "OPEN" || it.status == "REPLIED" }
    val levelProgress = LeafLevels.resolve(user?.totalEarned ?: 0.0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SectionHeader(
            title = strings.menuTitle,
            subtitle = strings.menuSubtitle,
        )

        // User Profile Summary Header (tapping jumps directly to Profile)
        GlassCard(
            accentBorder = ElectricEmerald,
            elevation = 9.dp,
            onClick = onOpenProfile,
            modifier = Modifier.testTag("menu_profile_header"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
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
                    Text(
                        text = user?.displayName?.ifBlank { "Player" } ?: "Player",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = user?.email.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${AppConstants.formatCoins(user?.coins ?: 0.0, state.config.coinsPerUsd)}  •  ${AppConstants.formatCount(user?.referralCount ?: 0L)} ${strings.referralsLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(6.dp))
                    LeafLevelChip(progress = levelProgress, isBengali = strings.isBengali)
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = strings.navProfile,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Dashboard Mode Switcher (Worker <-> Advertiser, persisted locally)
        GlassCard(
            accentBorder = if (state.dashboardMode == DashboardMode.ADVERTISER) CyberCyan else ElectricEmerald,
            elevation = 7.dp,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier.testTag("menu_dashboard_switcher"),
        ) {
            Text(
                text = if (strings.isBengali) "ড্যাশবোর্ড মোড পরিবর্তন করুন" else "Switch Dashboard",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val workerActive = state.dashboardMode == DashboardMode.WORKER
                Surface(
                    onClick = { onSetDashboardMode(DashboardMode.WORKER) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (workerActive) ElectricEmerald else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("menu_mode_worker_btn"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Work,
                            contentDescription = null,
                            tint = if (workerActive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (strings.isBengali) "ওয়ার্কার" else "Worker",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (workerActive) Color.White else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
                val advActive = state.dashboardMode == DashboardMode.ADVERTISER
                Surface(
                    onClick = { onSetDashboardMode(DashboardMode.ADVERTISER) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (advActive) CyberCyan else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("menu_mode_advertiser_btn"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Campaign,
                            contentDescription = null,
                            tint = if (advActive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (strings.isBengali) "অ্যাডভার্টাইজার" else "Advertiser",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (advActive) Color.White else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Primary Menu Navigation Links
        MenuLinkCard(
            icon = Icons.Filled.Person,
            tint = ElectricEmerald,
            title = strings.profileTitle,
            subtitle = if (strings.isBengali) "নাম, রেফারেল, লেভেল ও সিকিউরিটি" else "Name, referrals, levels & security",
            onClick = onOpenProfile,
            testTag = "menu_item_profile",
        )

        MenuLinkCard(
            icon = Icons.Filled.History,
            tint = CyberCyan,
            title = if (strings.isBengali) "কার্যক্রম (Activities)" else "Activities",
            subtitle = if (strings.isBengali) "আয়, অ্যাডজাস্টমেন্ট, উইথড্র ও রেফারেল" else "Earnings, adjustments, withdrawals & referrals",
            onClick = onOpenActivities,
            testTag = "menu_item_activities",
        )

        MenuLinkCard(
            icon = Icons.Filled.Article,
            tint = if (state.unreadNewsCount > 0) RoseError else ElectricEmerald,
            title = if (strings.isBengali) "নিউজ ও ঘোষণা" else "News & Announcements",
            subtitle = if (state.unreadNewsCount > 0) {
                if (strings.isBengali) "${state.unreadNewsCount}টি নতুন ঘোষণা" else "${state.unreadNewsCount} unread announcements"
            } else {
                if (strings.isBengali) "নতুন আপডেট, কনটেস্ট ও ঘোষণা" else "Latest updates, contests & announcements"
            },
            badgeText = if (state.unreadNewsCount > 0) "${state.unreadNewsCount}" else null,
            badgeColor = RoseError,
            showRedDot = state.unreadNewsCount > 0,
            onClick = onOpenNews,
            testTag = "menu_item_news",
        )

        if (state.dashboardMode != DashboardMode.ADVERTISER) {
            MenuLinkCard(
                icon = Icons.Filled.WorkspacePremium,
                tint = AmberGold,
                title = strings.navContests,
                subtitle = if (strings.isBengali) "লিফবোর্ড, ভিডিও ও রেফারেল কনটেস্ট" else "Leafboard, Video & Referral contests",
                onClick = onOpenContests,
                testTag = "menu_item_contests",
            )
        }

        MenuLinkCard(
            icon = Icons.Filled.SupportAgent,
            tint = CyberCyan,
            title = strings.supportTitle,
            subtitle = if (hasOpenTicket) {
                if (strings.isBengali) "আপনার একটি চালু টিকিট আছে" else "You have an active ticket"
            } else {
                strings.supportSubtitle
            },
            badgeText = if (hasOpenTicket) (if (strings.isBengali) "চালু" else "Active") else null,
            badgeColor = AmberGold,
            onClick = onOpenSupport,
            testTag = "menu_item_support",
        )

        MenuLinkCard(
            icon = Icons.Filled.GroupAdd,
            tint = AmberGold,
            title = strings.referralProgram,
            subtitle = if (strings.isBengali) {
                "আয়: ${AppConstants.formatCoins(user?.referralIncome ?: 0.0, state.config.coinsPerUsd)} • রেফারেল বোনাস"
            } else {
                "Earned: ${AppConstants.formatCoins(user?.referralIncome ?: 0.0, state.config.coinsPerUsd)} • Referral bonus"
            },
            onClick = onOpenProfile,
            testTag = "menu_item_referral",
        )

        MenuLinkCard(
            icon = Icons.Filled.AutoAwesome,
            tint = AmberGold,
            title = if (strings.isBengali) "ক্রিপ্টো এয়ারড্রপ" else "Crypto Airdrop",
            subtitle = if (strings.isBengali) "শীঘ্রই আসছে — বিস্তারিত দেখুন" else "Launching soon — preview & roadmap",
            badgeText = if (strings.isBengali) "শীঘ্রই" else "Soon",
            badgeColor = AmberGold,
            onClick = onOpenAirdrop,
            testTag = "menu_item_airdrop",
        )

        MenuLinkCard(
            icon = Icons.Filled.LocationOn,
            tint = ElectricEmerald,
            title = if (strings.isBengali) "রোডম্যাপ (Roadmap)" else "Roadmap",
            subtitle = if (strings.isBengali) "সামনে কী নতুন আসছে দেখুন" else "Discover what's coming next",
            onClick = onOpenRoadmap,
            testTag = "menu_item_roadmap",
        )

        MenuLinkCard(
            icon = Icons.Filled.EmojiEvents,
            tint = Color(0xFFD4A03E),
            title = strings.leaderboardTitle,
            subtitle = strings.leaderboardSubtitle,
            onClick = onOpenLeaderboard,
            testTag = "menu_item_leaderboard",
        )

        MenuLinkCard(
            icon = Icons.Filled.AccountBalanceWallet,
            tint = if (state.dashboardMode == DashboardMode.ADVERTISER) CyberCyan else ElectricEmerald,
            title = if (state.dashboardMode == DashboardMode.ADVERTISER) {
                if (strings.isBengali) "অ্যাডভার্টাইজার ওয়ালেট" else "Advertiser Wallet"
            } else {
                strings.walletTitle
            },
            subtitle = if (state.dashboardMode == DashboardMode.ADVERTISER) {
                if (strings.isBengali) "USD ডিপোজিট ও এসক্রো লেজার" else "USD deposit & escrow ledger"
            } else {
                if (strings.isBengali) "উইথড্র ও পেমেন্ট ইতিহাস" else "Withdraw & payout history"
            },
            onClick = onOpenWallet,
            testTag = "menu_item_wallet",
        )

        MenuLinkCard(
            icon = Icons.Filled.Notifications,
            tint = if (state.unreadNotifCount > 0) RoseError else CyberCyan,
            title = strings.notificationsTitle,
            subtitle = if (state.unreadNotifCount > 0) {
                if (strings.isBengali) "${state.unreadNotifCount}টি নতুন বার্তা" else "${state.unreadNotifCount} unread alerts"
            } else {
                if (strings.isBengali) "সব নোটিফিকেশন দেখুন" else "View all updates & alerts"
            },
            badgeText = if (state.unreadNotifCount > 0) state.unreadNotifCount.toString() else null,
            badgeColor = RoseError,
            onClick = onOpenNotifications,
            testTag = "menu_item_notifications",
        )

        // Theme & Auto-Language Preferences Card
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
                testTag = "menu_theme_dropdown",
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
                testTag = "menu_language_dropdown",
            )
        }

        // Security Status Quick Glance
        GlassCard(
            accentBorder = if (state.securityReport.hasAnyIssue) RoseError else ElectricEmerald,
            elevation = 5.dp,
            contentPadding = PaddingValues(14.dp),
            onClick = onOpenProfile,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = null,
                        tint = if (state.securityReport.hasAnyIssue) RoseError else ElectricEmerald,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = strings.securityStatus,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                StatusChip(
                    text = if (state.securityReport.hasAnyIssue) strings.securityIssue else strings.securitySafe,
                    color = if (state.securityReport.hasAnyIssue) RoseError else ElectricEmerald,
                )
            }
        }

        // Sign Out Button
        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("menu_sign_out_btn"),
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(strings.signOut, color = if (dark) Color.White else MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun MenuLinkCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    badgeText: String? = null,
    badgeColor: Color = ElectricEmerald,
    showRedDot: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
) {
    val dark = isAppDarkTheme()
    GlassCard(
        cornerRadius = 18.dp,
        elevation = 6.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = onClick,
        modifier = Modifier.testTag(testTag),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.size(44.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(tint.copy(alpha = if (dark) 0.22f else 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = tint,
                        modifier = Modifier.size(22.dp),
                    )
                }
                if (showRedDot) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(RoseError),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!badgeText.isNullOrBlank()) {
                Spacer(Modifier.width(6.dp))
                StatusChip(text = badgeText, color = badgeColor)
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
