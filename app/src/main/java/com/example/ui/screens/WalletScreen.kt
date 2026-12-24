package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CurrencyBitcoin
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AppConstants
import com.example.core.ProfitCalculator
import com.example.data.model.AppConfig
import com.example.data.model.UserProfile
import com.example.data.model.WithdrawMethod
import com.example.data.model.WithdrawRequest
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.WithdrawStatusBadge
import com.example.ui.theme.AmberLight
import com.example.ui.theme.BkashPink
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NagadOrange
import com.example.ui.theme.UsdtTeal
import java.util.Locale

@Composable
fun WalletScreen(
    user: UserProfile?,
    config: AppConfig,
    withdraws: List<WithdrawRequest>,
    isBusy: Boolean,
    onSubmitWithdraw: (WithdrawMethod, String, Long, () -> Unit) -> Unit,
) {
    // Only bKash, Nagad, and USDT (NO PayPal)
    var selectedMethod by remember { mutableStateOf(WithdrawMethod.BKASH) }
    var accountDetails by remember { mutableStateOf("") }
    var coinsInput by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val userCoins = user?.coins ?: 0L
    val parsedCoins = coinsInput.toLongOrNull() ?: 0L
    val previewAmount = if (selectedMethod == WithdrawMethod.USDT) {
        String.format(Locale.US, "$%.2f USDT", ProfitCalculator.coinsToUsd(parsedCoins, config))
    } else {
        String.format(Locale.US, "৳%.2f BDT", ProfitCalculator.coinsToBdt(parsedCoins, config))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = "ওয়ালেট ও রিডিম",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "বিকাশ, নগদ অথবা USDT-তে নিরাপদে উইথড্র করুন",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Balance Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(EmeraldDeep, EmeraldPrimary)))
                        .padding(20.dp),
                ) {
                    Column {
                        Text(
                            text = "উত্তোলনযোগ্য ব্যালেন্স",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "$userCoins Coins",
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = String.format(
                                Locale.US,
                                "৳%.2f  •  $%.2f USDT  (মিনিমাম %d কয়েন)",
                                ProfitCalculator.coinsToBdt(userCoins, config),
                                ProfitCalculator.coinsToUsd(userCoins, config),
                                config.minWithdrawCoins,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberLight,
                        )
                    }
                }
            }
        }

        // Method Selector (bKash / Nagad / USDT)
        item {
            Text(
                text = "পেমেন্ট মেথড নির্বাচন করুন",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WithdrawMethod.entries.forEach { method ->
                    val accent = when (method) {
                        WithdrawMethod.BKASH -> BkashPink
                        WithdrawMethod.NAGAD -> NagadOrange
                        WithdrawMethod.USDT -> UsdtTeal
                    }
                    val icon = if (method == WithdrawMethod.USDT) Icons.Rounded.CurrencyBitcoin else Icons.Rounded.PhoneAndroid
                    val isSelected = selectedMethod == method
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) accent else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(16.dp),
                            )
                            .clickable {
                                selectedMethod = method
                                accountDetails = ""
                                localError = null
                            }
                            .testTag("withdraw_method_${method.name.lowercase()}"),
                        color = if (isSelected) accent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(icon, contentDescription = method.label, tint = accent, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = when (method) {
                                    WithdrawMethod.BKASH -> "বিকাশ"
                                    WithdrawMethod.NAGAD -> "নগদ"
                                    WithdrawMethod.USDT -> "USDT"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = method.currency,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Withdraw Form
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = accountDetails,
                        onValueChange = {
                            accountDetails = it
                            localError = null
                        },
                        label = { Text(selectedMethod.label) },
                        placeholder = { Text(selectedMethod.hint) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (selectedMethod == WithdrawMethod.USDT) KeyboardType.Ascii else KeyboardType.Phone
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("withdraw_account_input"),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = coinsInput,
                        onValueChange = {
                            coinsInput = it.filter { ch -> ch.isDigit() }.take(9)
                            localError = null
                        },
                        label = { Text("কয়েনের পরিমাণ (সর্বনিম্ন ${config.minWithdrawCoins})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        supportingText = {
                            Text(if (parsedCoins > 0) "আনুমানিক পাবেন: $previewAmount" else "১০০০ কয়েন ≈ $${String.format(Locale.US, "%.2f", 1000.0 / config.coinsPerUsd.coerceAtLeast(1))}")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("withdraw_coins_input"),
                    )
                    if (localError != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = localError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            when {
                                parsedCoins < config.minWithdrawCoins ->
                                    localError = "সর্বনিম্ন ${config.minWithdrawCoins} কয়েন দিন।"
                                parsedCoins > userCoins ->
                                    localError = "আপনার ব্যালেন্সে পর্যাপ্ত কয়েন নেই।"
                                selectedMethod != WithdrawMethod.USDT && !AppConstants.isValidBdPhone(accountDetails) ->
                                    localError = "সঠিক ১১ ডিজিটের মোবাইল নম্বর দিন (01XXXXXXXXX)।"
                                selectedMethod == WithdrawMethod.USDT && !AppConstants.isValidUsdtAddress(accountDetails) ->
                                    localError = "সঠিক TRC20 (T...) বা BEP20 (0x...) অ্যাড্রেস দিন।"
                                else -> onSubmitWithdraw(selectedMethod, accountDetails, parsedCoins) {
                                    accountDetails = ""
                                    coinsInput = ""
                                    localError = null
                                }
                            }
                        },
                        enabled = !isBusy && user?.banned != true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("submit_withdraw_button"),
                    ) {
                        Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("উইথড্র রিকোয়েস্ট পাঠান")
                    }
                }
            }
        }

        // Withdrawal History
        item {
            Text(
                text = "উইথড্র হিস্ট্রি",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        if (withdraws.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "কোনো উইথড্র রিকোয়েস্ট নেই",
                    subtitle = "মিনিমাম কয়েন জমে গেলে এখান থেকে বিকাশ, নগদ বা USDT-তে রিকোয়েস্ট করতে পারবেন।",
                )
            }
        } else {
            items(withdraws, key = { it.id }) { req ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${req.resolvedMethod().label} • ${req.coins} Coins",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            WithdrawStatusBadge(req.resolvedStatus())
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${req.accountDetails}  •  ${String.format(Locale.US, "%.2f", req.fiatAmount)} ${req.currency}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (req.ownerNote.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "মন্তব্য: ${req.ownerNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = AppConstants.formatDateTime(req.createdAt?.toDate()),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(10.dp)) }
    }
}
