package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ProfitCalculator
import com.example.data.model.AppConfig
import com.example.data.model.UserProfile
import com.example.ui.components.CoinPill
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.AmberLight
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.MintSoft
import com.example.ui.viewmodel.SocialTaskUiState

@Composable
fun SocialTasksScreen(
    user: UserProfile?,
    config: AppConfig,
    uiState: SocialTaskUiState,
    healthStatus: String?,
    selectedNetwork: String,
    isApiKeyConfigured: Boolean,
    isOwner: Boolean,
    onSelectNetwork: (String) -> Unit,
    onSaveUsername: (String) -> Unit,
    onFetchOrder: (String) -> Unit,
    onVerifyOrder: (com.example.data.repository.SocialOrder, String) -> Unit,
    onSkipOrder: (com.example.data.repository.SocialOrder, String) -> Unit,
    onRefreshHealth: () -> Unit,
) {
    val context = LocalContext.current
    var usernameInput by remember(user?.socialUsername) {
        mutableStateOf(user?.socialUsername.orEmpty())
    }
    val networks = listOf("all" to "সব", "instagram" to "Instagram", "telegram" to "Telegram", "youtube" to "YouTube", "tiktok" to "TikTok")
    val defaultSplit = ProfitCalculator.computeSplit(config.prSocialBaseCoins, config.ownerMarginPercent)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PR.SOCIAL টাস্ক",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "সোশ্যাল কাজ করে সরাসরি কয়েন জমান (কোনো অ্যাড নেই)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusBadge(
                    text = "Ad-Free",
                    containerColor = MintSoft,
                    contentColor = EmeraldDeep,
                )
            }
        }

        // Server Status + API Key Hint (only warn owner/developer cleanly if secret not configured)
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDone,
                            contentDescription = "সার্ভার স্ট্যাটাস",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = healthStatus ?: "সার্ভার স্ট্যাটাস যাচাই হচ্ছে...",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    OutlinedButton(
                        onClick = onRefreshHealth,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "রিফ্রেশ", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("চেক")
                    }
                }
            }
        }

        if (!isApiKeyConfigured) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AmberLight),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = AmberDeep,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "PR.SOCIAL API Key সংযুক্ত করা হয়নি",
                                style = MaterialTheme.typography.titleSmall,
                                color = AmberDeep,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (isOwner) {
                                    "লাইভ অর্ডার চালু করতে AI Studio-এর Secrets প্যানেলে PR_SOCIAL_API_KEY নামে আপনার কী বসান।"
                                } else {
                                    "সোশ্যাল টাস্ক সার্ভার এখন কনফিগার হচ্ছে। অনুগ্রহ করে পরে আবার দেখুন।"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberDeep,
                            )
                        }
                    }
                }
            }
        }

        // Username Setup Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "১. আপনার সোশ্যাল ইউজারনেম সেভ করুন",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = { usernameInput = it },
                        label = { Text("Instagram / Telegram / YouTube হ্যান্ডেল") },
                        placeholder = { Text("@your_username") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("social_username_input"),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        networks.forEach { (key, label) ->
                            FilterChip(
                                selected = selectedNetwork == key,
                                onClick = { onSelectNetwork(key) },
                                label = { Text(label) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onSaveUsername(usernameInput) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_social_username_button"),
                        ) {
                            Text("সেভ করুন")
                        }
                        Button(
                            onClick = {
                                onSaveUsername(usernameInput)
                                onFetchOrder(usernameInput)
                            },
                            enabled = uiState !is SocialTaskUiState.Fetching && uiState !is SocialTaskUiState.Verifying,
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("fetch_social_order_button"),
                        ) {
                            Text("নতুন টাস্ক আনুন")
                        }
                    }
                }
            }
        }

        // Profit-Aware Reward Info (shows transparent reward to user; exact margin to owner only)
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isOwner) {
                                "ওনার মার্জিন: ${config.ownerMarginPercent}% (প্রফিট: ~${defaultSplit.ownerProfitCoins} কয়েন/টাস্ক)"
                            } else {
                                "প্রতি সফল টাস্কে আনুমানিক রিওয়ার্ড (কোনো অ্যাড নেই)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    CoinPill(coins = defaultSplit.userCoins.toLong(), prefix = "~+")
                }
            }
        }

        // Active Task State Card
        item {
            when (uiState) {
                SocialTaskUiState.Idle -> {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "কোনো চালু টাস্ক নেই",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "ইউজারনেম দিয়ে \"নতুন টাস্ক আনুন\" বাটনে চাপ দিলে PR.SOCIAL থেকে লাইভ কাজ আসবে।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                SocialTaskUiState.Fetching -> {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("PR.SOCIAL থেকে টাস্ক আনা হচ্ছে...")
                        }
                    }
                }
                is SocialTaskUiState.OrderReady -> {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusBadge(
                                    text = "${uiState.order.network.uppercase()} • ${uiState.order.action.uppercase()}",
                                    containerColor = MintSoft,
                                    contentColor = EmeraldDeep,
                                )
                                CoinPill(coins = uiState.expectedUserCoins.toLong(), prefix = "+")
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "অর্ডার আইডি: #${uiState.order.orderId}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = uiState.order.link,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uiState.order.link)))
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("open_social_task_link"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("টাস্ক লিঙ্ক খুলুন")
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = { onSkipOrder(uiState.order, usernameInput) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("স্কিপ")
                                }
                                Button(
                                    onClick = { onVerifyOrder(uiState.order, usernameInput) },
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .testTag("verify_social_order_button"),
                                ) {
                                    Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Verify & Claim")
                                }
                            }
                        }
                    }
                }
                is SocialTaskUiState.Verifying -> {
                    Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("PR.SOCIAL সার্ভারে যাচাই করা হচ্ছে...")
                        }
                    }
                }
                is SocialTaskUiState.Credited -> {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MintSoft),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldDeep),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MintSoft)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "সফল! +${uiState.userCoins} কয়েন যুক্ত হয়েছে",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldDeep,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "কোনো অ্যাড ছাড়াই অর্ডার #${uiState.orderId} সম্পন্ন।",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldDeep,
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { onFetchOrder(usernameInput) }) {
                                Text("পরবর্তী টাস্ক নিন")
                            }
                        }
                    }
                }
                is SocialTaskUiState.Error -> {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = uiState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(onClick = { onFetchOrder(usernameInput) }) {
                                Text("আবার চেষ্টা করুন")
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}
