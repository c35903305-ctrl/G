package com.example.admin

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassCard
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.RoseError

internal enum class AdminRoute(val label: String) {
    DASHBOARD("Overview"),
    MARKETPLACE("Tasks"),
    WITHDRAWS("Payouts"),
    MORE("More"),
    USERS("Users"),
    TICKETS("Support Tickets"),
    CONTESTS("Contests"),
    NEWS("News & Updates"),
    ROADMAP("Roadmap"),
    WITHDRAW_METHODS("Withdraw Methods"),
    PAYMENT_VERIFICATION("Payment Verification"),
    BROADCAST("Broadcast Push"),
    SETTINGS("System Settings"),
}

@Composable
internal fun AdminMoreScreen(
    totalUsers: Int,
    openTickets: Int,
    pendingContests: Int,
    newsCount: Int,
    roadmapCount: Int = 0,
    maintenance: Boolean,
    onNavigate: (AdminRoute) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                text = "Management Screens",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Each tool opens in its own dedicated screen for faster performance.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
        }
        item {
            AdminMenuTile(
                icon = Icons.Filled.Group,
                accent = ElectricEmerald,
                title = "Users Directory",
                subtitle = "$totalUsers registered players • Search, filter & adjust",
                badgeText = null,
                testTag = "admin_menu_users",
                onClick = { onNavigate(AdminRoute.USERS) },
            )
        }
        item {
            AdminMenuTile(
                icon = Icons.Filled.SupportAgent,
                accent = CyberCyan,
                title = "Support Tickets",
                subtitle = if (openTickets > 0) "$openTickets open awaiting reply" else "All caught up",
                badgeText = if (openTickets > 0) "$openTickets" else null,
                badgeColor = RoseError,
                testTag = "admin_menu_tickets",
                onClick = { onNavigate(AdminRoute.TICKETS) },
            )
        }
        item {
            AdminMenuTile(
                icon = Icons.Filled.EmojiEvents,
                accent = AmberGold,
                title = "Contests & Content",
                subtitle = if (pendingContests > 0) "$pendingContests submissions pending" else "Manage prizes & reviews",
                badgeText = if (pendingContests > 0) "$pendingContests" else null,
                badgeColor = AmberGold,
                testTag = "admin_menu_contests",
                onClick = { onNavigate(AdminRoute.CONTESTS) },
            )
        }
        item {
            AdminMenuTile(
                icon = Icons.Filled.Newspaper,
                accent = Color(0xFF8B5CF6),
                title = "News & Announcements",
                subtitle = "$newsCount published articles • Pin or push",
                badgeText = null,
                testTag = "admin_menu_news",
                onClick = { onNavigate(AdminRoute.NEWS) },
            )
        }
        item {
            AdminMenuTile(
                icon = Icons.Filled.LocationOn,
                accent = AmberGold,
                title = "Product Roadmap",
                subtitle = "$roadmapCount milestones • Add, edit or reorder",
                badgeText = null,
                testTag = "admin_menu_roadmap",
                onClick = { onNavigate(AdminRoute.ROADMAP) },
            )
        }
        item {
            AdminMenuTile(
                icon = Icons.Filled.Sms,
                accent = Color(0xFFE2136E),
                title = "Payment Verification (bKash / Nagad)",
                subtitle = "SMS monitoring, trusted senders, auto-match & manual entry",
                badgeText = null,
                testTag = "admin_menu_mfs_verify",
                onClick = { onNavigate(AdminRoute.PAYMENT_VERIFICATION) },
            )
        }
        item {
            AdminMenuTile(
                icon = Icons.Filled.AccountBalanceWallet,
                accent = ElectricEmerald,
                title = "Withdraw Methods (Logos & Details)",
                subtitle = "Upload logos, edit details, policy & toggle methods",
                badgeText = null,
                testTag = "admin_menu_withdraw_methods",
                onClick = { onNavigate(AdminRoute.WITHDRAW_METHODS) },
            )
        }
        item {
            AdminMenuTile(
                icon = Icons.Filled.Campaign,
                accent = ElectricEmerald,
                title = "Global Broadcast",
                subtitle = "Send push notification to all users",
                badgeText = null,
                testTag = "admin_menu_broadcast",
                onClick = { onNavigate(AdminRoute.BROADCAST) },
            )
        }
        item {
            AdminMenuTile(
                icon = Icons.Filled.Settings,
                accent = if (maintenance) RoseError else Color(0xFF64748B),
                title = "System Settings",
                subtitle = if (maintenance) "Maintenance Mode is ON" else "App config, rates & limits",
                badgeText = if (maintenance) "ON" else null,
                badgeColor = RoseError,
                testTag = "admin_menu_settings",
                onClick = { onNavigate(AdminRoute.SETTINGS) },
            )
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun AdminMenuTile(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    badgeText: String?,
    badgeColor: Color = RoseError,
    testTag: String,
    onClick: () -> Unit,
) {
    GlassCard(
        elevation = 4.dp,
        cornerRadius = 18.dp,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        modifier = Modifier.fillMaxWidth().testTag(testTag),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!badgeText.isNullOrBlank()) {
                Surface(shape = CircleShape, color = badgeColor) {
                    Text(
                        text = badgeText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
