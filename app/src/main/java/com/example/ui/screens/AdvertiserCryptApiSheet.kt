package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.remote.BackendApiClient
import com.example.ui.components.SoftTextField
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.RoseError
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale
import kotlin.math.max

@Composable
fun AdvertiserCryptApiPage(
    gateways: MarketplaceGateways,
    bep20FlagEnabled: Boolean,
    polygonFlagEnabled: Boolean,
    erc20FlagEnabled: Boolean,
    initialDeposit: MarketplaceDeposit?,
    isBn: Boolean,
    onBack: () -> Unit,
    onVerified: () -> Unit,
    onOpenSupport: () -> Unit,
) {
    val dark = isAppDarkTheme()
    val cardColor = if (dark) Color(0xFF1D2824) else Color.White
    val cardContentColor = MaterialTheme.colorScheme.onSurface
    val accentText = mpAccentText(dark)
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var networks by remember {
        mutableStateOf(
            defaultCryptApiNetworks(
                gw = gateways,
                bep20Flag = bep20FlagEnabled,
                polygonFlag = polygonFlagEnabled,
                erc20Flag = erc20FlagEnabled,
            )
        )
    }
    var loadingInfo by remember { mutableStateOf(false) }
    var selectedNetKey by remember { mutableStateOf("BEP20") }
    var amountText by remember { mutableStateOf("5") }
    var wantExactReceive by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var activeDeposit by remember(initialDeposit?.id) { mutableStateOf(initialDeposit) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var copiedAddr by remember { mutableStateOf(false) }
    var verifiedNotified by remember { mutableStateOf(false) }

    fun loadInfos() {
        loadingInfo = true
        scope.launch {
            BackendApiClient.post("/api/marketplace/deposit/cryptapi-info", JSONObject())
                .onSuccess { res ->
                    val arr = res.optJSONArray("networks")
                    if (arr != null && arr.length() > 0) {
                        val parsed = mutableListOf<CryptApiNetworkInfo>()
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            val netKey = o.optString("network").uppercase()
                            val localFlag = when (netKey) {
                                "BEP20" -> bep20FlagEnabled
                                "POLYGON" -> polygonFlagEnabled
                                "ERC20" -> erc20FlagEnabled
                                else -> true
                            }
                            parsed += CryptApiNetworkInfo(
                                network = netKey,
                                ticker = o.optString("ticker"),
                                provider = o.optString("provider"),
                                label = o.optString("label", "USDT ($netKey)"),
                                chainName = o.optString("chainName", netKey),
                                enabled = localFlag && o.optBoolean("enabled", true),
                                configured = o.optBoolean("configured", false),
                                minimumCoin = o.optDouble("minimumCoin", 1.0).coerceAtLeast(0.1),
                                estimatedFeeUsd = o.optDouble("estimatedFeeUsd", 0.05).coerceAtLeast(0.0),
                                serviceFeePercent = o.optDouble("serviceFeePercent", 1.0).coerceIn(0.0, 5.0),
                                live = o.optBoolean("live", false),
                            )
                        }
                        if (parsed.isNotEmpty()) {
                            networks = parsed
                            if (parsed.none { it.network == selectedNetKey && it.enabled && it.configured }) {
                                parsed.firstOrNull { it.enabled && it.configured }?.let {
                                    selectedNetKey = it.network
                                }
                            }
                        }
                    }
                }
            loadingInfo = false
        }
    }

    fun checkDepositStatus(orderId: String, silent: Boolean = false) {
        if (!silent) checking = true
        scope.launch {
            BackendApiClient.post(
                "/api/marketplace/deposit/cryptapi-status",
                JSONObject().put("orderId", orderId),
            ).onSuccess { res ->
                val depObj = res.optJSONObject("deposit")
                if (depObj != null) {
                    val fresh = parseMarketplaceDeposit(depObj)
                    activeDeposit = fresh
                    if (fresh.status == "VERIFIED" && !verifiedNotified) {
                        verifiedNotified = true
                        onVerified()
                    }
                }
            }.onFailure {
                if (!silent) errorMsg = it.message ?: (if (isBn) "স্ট্যাটাস চেক করা যায়নি" else "Could not check status")
            }
            if (!silent) checking = false
        }
    }

    LaunchedEffect(Unit) {
        if (activeDeposit == null) {
            loadInfos()
        } else if (activeDeposit?.status != "VERIFIED") {
            activeDeposit?.id?.let { checkDepositStatus(it, silent = true) }
        }
    }

    // Auto-poll every 12s while waiting for blockchain confirmation
    val activeId = activeDeposit?.id
    val activeStatus = activeDeposit?.status
    LaunchedEffect(activeId, activeStatus) {
        if (!activeId.isNullOrBlank() && (activeStatus == "PENDING" || activeStatus == "DETECTED")) {
            while (true) {
                delay(12_000L)
                checkDepositStatus(activeId, silent = true)
            }
        }
    }

    BackHandler {
        if (activeDeposit != null && initialDeposit == null) {
            activeDeposit = null
            errorMsg = null
            copiedAddr = false
        } else {
            onBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    if (activeDeposit != null && initialDeposit == null) {
                        activeDeposit = null
                        errorMsg = null
                        copiedAddr = false
                    } else {
                        onBack()
                    }
                },
                modifier = Modifier.testTag("adv_cryptapi_back_btn"),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isBn) "Crypto USDT (অটো)" else "Crypto USDT (Auto)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (isBn) "স্বয়ংক্রিয় ব্লকচেইন ভেরিফিকেশন" else "Automatic blockchain verification",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MpSoftTagChip(
                text = if (activeDeposit != null) {
                    marketplaceStatusLabel(activeDeposit?.status.orEmpty(), isBn)
                } else {
                    if (isBn) "অটো" else "Auto"
                },
                color = if (activeDeposit != null) {
                    marketplaceStatusColor(activeDeposit?.status.orEmpty())
                } else {
                    MpDeepEmerald
                },
            )
        }

        // ACTIVE PAYMENT SCREEN (QR + Address + Live Status)
        val currentDep = activeDeposit
        if (currentDep != null) {
            val netLabel = currentDep.displayProvider()
            val qrBitmap = remember(currentDep.qrCodeBase64) {
                decodeBase64Bitmap(currentDep.qrCodeBase64)
            }

            // Status Banner
            val (bannerColor, bannerIcon, bannerTitle, bannerBody) = when (currentDep.status) {
                "VERIFIED" -> StatusBannerSpec(
                    MpDeepEmerald,
                    Icons.Filled.CheckCircle,
                    if (isBn) "ডিপোজিট সফল ও ক্রেডিটেড!" else "Deposit Verified & Credited!",
                    if (isBn) {
                        "${formatUsd(currentDep.amountUsd, 2)} নেট আপনার অ্যাডভার্টাইজার ওয়ালেটে যোগ হয়েছে।"
                    } else {
                        "${formatUsd(currentDep.amountUsd, 2)} net has been added to your Advertiser Wallet."
                    },
                )
                "DETECTED" -> StatusBannerSpec(
                    CyberCyan,
                    Icons.Filled.CurrencyExchange,
                    if (isBn) "পেমেন্ট শনাক্ত হয়েছে!" else "Payment Detected!",
                    if (isBn) {
                        "ব্লকচেইন কনফার্মেশন চলছে (${currentDep.confirmations}). কনফার্ম হলেই ব্যালেন্স অটো যোগ হবে।"
                    } else {
                        "Waiting for blockchain confirmations (${currentDep.confirmations}). Balance will credit automatically."
                    },
                )
                else -> StatusBannerSpec(
                    AmberGold,
                    Icons.Filled.Info,
                    if (isBn) "পেমেন্টের অপেক্ষায়" else "Awaiting Payment",
                    if (isBn) {
                        "নিচের অ্যাড্রেসে সঠিক নেটওয়ার্কে USDT পাঠান। অ্যাপ বন্ধ রাখলেও কনফার্ম হলেই অটো যোগ হবে।"
                    } else {
                        "Send USDT on the exact network below. Even if you close the app, funds credit automatically."
                    },
                )
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = bannerColor.copy(alpha = if (dark) 0.18f else 0.11f),
                border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().testTag("adv_cryptapi_status_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(bannerIcon, contentDescription = null, tint = bannerColor, modifier = Modifier.size(26.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(bannerTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cardContentColor)
                        Text(bannerBody, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (currentDep.status != "VERIFIED") {
                // Network Warning Banner
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = RoseError.copy(alpha = if (dark) 0.18f else 0.10f),
                    border = BorderStroke(1.dp, RoseError.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = RoseError, modifier = Modifier.size(20.dp))
                        Text(
                            text = if (isBn) {
                                "সতর্কতা: শুধুমাত্র $netLabel পাঠান। অন্য নেটওয়ার্ক ব্যবহার করলে ফান্ড চিরতরে হারাতে পারে!"
                            } else {
                                "Warning: Send ONLY $netLabel. Sending on another network may permanently lose your funds!"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cardContentColor,
                        )
                    }
                }

                // QR Code + Address Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = cardColor,
                    contentColor = cardContentColor,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = "$netLabel • ${if (isBn) "QR স্ক্যান করুন" else "Scan QR Code"}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )

                        // Always keep QR background pure white for reliable camera scanning in dark mode
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE1ECE4)),
                            shadowElevation = 1.dp,
                        ) {
                            Box(
                                modifier = Modifier.size(224.dp).padding(12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (qrBitmap != null) {
                                    Image(
                                        bitmap = qrBitmap,
                                        contentDescription = "$netLabel Deposit QR Code",
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(color = MpDeepEmerald, modifier = Modifier.size(28.dp))
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = if (isBn) "অ্যাড্রেস কপি করে পাঠান" else "Copy address below to send",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF42574A),
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }

                        // Deposit Address Box
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MpDeepEmerald.copy(alpha = if (dark) 0.22f else 0.08f),
                            border = BorderStroke(1.dp, MpDeepEmerald.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = if (isBn) "ডিপোজিট অ্যাড্রেস ($netLabel)" else "Deposit Address ($netLabel)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentText,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = currentDep.addressIn,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                    fontWeight = FontWeight.SemiBold,
                                    color = cardContentColor,
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (currentDep.addressIn.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(currentDep.addressIn))
                                    copiedAddr = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (copiedAddr) Color(0xFF229B62) else MpDeepEmerald,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("adv_cryptapi_copy_addr_btn"),
                        ) {
                            Icon(
                                if (copiedAddr) Icons.Filled.CheckCircle else Icons.Filled.ContentCopy,
                                contentDescription = "Copy Address",
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (copiedAddr) {
                                    if (isBn) "অ্যাড্রেস কপি হয়েছে!" else "Address Copied!"
                                } else {
                                    if (isBn) "অ্যাড্রেস কপি করুন" else "Copy Deposit Address"
                                },
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Order Summary Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = cardColor,
                contentColor = cardContentColor,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBn) "লেনদেনের বিবরণ" else "Order Summary",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    SummaryRow(if (isBn) "নেটওয়ার্ক" else "Network", netLabel)
                    SummaryRow(if (isBn) "টার্গেট পরিমাণ" else "Planned Amount", "${fmtUsdt(currentDep.requestedUsd)} USDT")
                    if (currentDep.minimumCoin > 0.0) {
                        SummaryRow(if (isBn) "সর্বনিম্ন ডিপোজিট" else "Minimum Required", "${fmtUsdt(currentDep.minimumCoin)} USDT")
                    }
                    if (currentDep.status == "VERIFIED") {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        if (currentDep.receivedCoin > 0.0) {
                            SummaryRow(if (isBn) "প্রাপ্ত USDT" else "Received on Chain", "${fmtUsdt(currentDep.receivedCoin, 4)} USDT")
                        }
                        if (currentDep.feeCoin > 0.0) {
                            SummaryRow(if (isBn) "সার্ভিস ও নেটওয়ার্ক ফি" else "Service & Network Fee", "-${fmtUsdt(currentDep.feeCoin, 4)} USDT")
                        }
                        SummaryRow(
                            label = if (isBn) "ওয়ালেটে যোগ হয়েছে (নেট)" else "Net Credited to Wallet",
                            value = formatUsd(currentDep.amountUsd, 2),
                            valueColor = accentText,
                            bold = true,
                        )
                    } else if (currentDep.receivedCoin > 0.0) {
                        SummaryRow(if (isBn) "শনাক্ত হওয়া পরিমাণ" else "Detected Amount", "${fmtUsdt(currentDep.receivedCoin, 4)} USDT")
                    }
                    if (currentDep.txidIn.isNotBlank()) {
                        SummaryRow("TxID", currentDep.txidIn.take(10) + "…" + currentDep.txidIn.takeLast(6))
                    }
                }
            }

            if (errorMsg != null) {
                Text(errorMsg!!, color = RoseError, style = MaterialTheme.typography.bodySmall)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { checkDepositStatus(currentDep.id) },
                    enabled = !checking,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("adv_cryptapi_check_status_btn"),
                ) {
                    if (checking) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = "Check Status", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "স্ট্যাটাস দেখুন" else "Check Status", maxLines = 1)
                    }
                }
                Button(
                    onClick = {
                        if (currentDep.status == "VERIFIED") {
                            onBack()
                        } else {
                            activeDeposit = null
                            copiedAddr = false
                            errorMsg = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("adv_cryptapi_done_btn"),
                ) {
                    Text(
                        text = if (currentDep.status == "VERIFIED") {
                            if (isBn) "ওয়ালেটে ফিরুন" else "Back to Wallet"
                        } else {
                            if (isBn) "নতুন ডিপোজিট" else "New Deposit"
                        },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }

            TextButton(
                onClick = onOpenSupport,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("adv_cryptapi_support_btn"),
            ) {
                Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isBn) "সমস্যা হচ্ছে? সাপোর্টে যোগাযোগ করুন" else "Need help with your transfer? Contact support.",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(14.dp))
            return@Column
        }

        // SETUP SCREEN (Choose Network + Transparent Fee Calculator)
        val selectedNet = networks.firstOrNull { it.network == selectedNetKey } ?: networks.first()
        val parsedInput = amountText.trim().toDoubleOrNull() ?: 0.0
        val serviceRate = selectedNet.serviceFeePercent / 100.0
        val estSendAmount = if (wantExactReceive && parsedInput > 0.0) {
            (parsedInput + selectedNet.estimatedFeeUsd) / max(0.5, 1.0 - serviceRate)
        } else {
            parsedInput
        }
        val estServiceFee = estSendAmount * serviceRate
        val estTotalFee = if (estSendAmount > 0.0) estServiceFee + selectedNet.estimatedFeeUsd else 0.0
        val estNetCredit = max(0.0, estSendAmount - estTotalFee)
        val isNetAvailable = selectedNet.enabled && selectedNet.configured
        val meetsMin = estSendAmount + 0.0001 >= selectedNet.minimumCoin && estSendAmount <= 5000.0

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (isBn) "নেটওয়ার্ক নির্বাচন করুন" else "Select Network",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            if (loadingInfo) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MpDeepEmerald)
            }
        }

        networks.forEach { net ->
            val selected = net.network == selectedNetKey
            val avail = net.enabled && net.configured
            val badgeText = when (net.network) {
                "BEP20" -> if (isBn) "জনপ্রিয় • কম ফি" else "Popular • Low Fee"
                "POLYGON" -> if (isBn) "সর্বনিম্ন মিনিমাম" else "Lowest Min"
                else -> if (isBn) "বেশি গ্যাস ফি" else "Higher Gas"
            }
            val badgeColor = when (net.network) {
                "BEP20" -> MpDeepEmerald
                "POLYGON" -> CyberCyan
                else -> AmberGold
            }
            Surface(
                onClick = {
                    selectedNetKey = net.network
                    errorMsg = null
                },
                shape = RoundedCornerShape(18.dp),
                color = if (selected) {
                    MpDeepEmerald.copy(alpha = if (dark) 0.24f else 0.08f)
                } else {
                    cardColor
                },
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MpDeepEmerald else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                ),
                modifier = Modifier.fillMaxWidth().testTag("adv_cryptapi_net_${net.network.lowercase()}"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(badgeColor.copy(alpha = if (dark) 0.28f else 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = when (net.network) {
                                "BEP20" -> "BSC"
                                "POLYGON" -> "POL"
                                else -> "ETH"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (dark) Color(0xFFDDF8E9) else badgeColor,
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(net.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cardContentColor)
                            if (avail) {
                                MpSoftTagChip(badgeText, badgeColor)
                            } else {
                                MpSoftTagChip(if (isBn) "বন্ধ" else "Unavailable", AmberGold)
                            }
                        }
                        Text(
                            text = "${net.chainName} • Min $${fmtUsdt(net.minimumCoin)} • Est. Fee ~$${fmtUsdt(net.estimatedFeeUsd)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (selected) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = accentText, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }

        if (!isNetAvailable) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = AmberGold.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth().testTag("adv_cryptapi_unavailable_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (isBn) {
                            "এই ডিপোজিট মেথডটি এখন বন্ধ আছে। ম্যানুয়াল ডিপোজিটের জন্য সাপোর্টে যোগাযোগ করুন।"
                        } else {
                            "Deposit method unavailable? Contact support for manual."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cardContentColor,
                    )
                }
            }
        }

        // Amount & Transparent Calculator Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = cardColor,
            contentColor = cardContentColor,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isBn) "ডিপোজিট পরিমাণ (USDT)" else "Deposit Amount (USDT)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )

                // Calculator mode switcher
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ModePill(
                        label = if (isBn) "পাঠানোর পরিমাণ" else "I will send",
                        selected = !wantExactReceive,
                        onClick = { wantExactReceive = false },
                        testTag = "adv_cryptapi_mode_send",
                        modifier = Modifier.weight(1f),
                    )
                    ModePill(
                        label = if (isBn) "ওয়ালেটে পাবো" else "I want to receive",
                        selected = wantExactReceive,
                        onClick = { wantExactReceive = true },
                        testTag = "adv_cryptapi_mode_receive",
                        modifier = Modifier.weight(1f),
                    )
                }

                SoftTextField(
                    value = amountText,
                    onValueChange = { raw -> amountText = raw.filter { it.isDigit() || it == '.' }.take(8) },
                    label = if (wantExactReceive) {
                        if (isBn) "ওয়ালেটে যা পেতে চান (USD)" else "Target net credit (USD)"
                    } else {
                        if (isBn) "যত USDT পাঠাবেন (Min $${fmtUsdt(selectedNet.minimumCoin)})" else "Amount to send (Min $${fmtUsdt(selectedNet.minimumCoin)})"
                    },
                    placeholder = "5.00",
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    testTag = "adv_cryptapi_amount_input",
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("1", "5", "10", "25", "50").forEach { preset ->
                        val active = amountText == preset
                        Surface(
                            onClick = { amountText = preset },
                            shape = CircleShape,
                            color = if (active) MpDeepEmerald else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.height(48.dp).testTag("adv_cryptapi_preset_$preset"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                                Text(
                                    text = "$$preset",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                // Transparent Fee & Net Credit Breakdown
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MpDeepEmerald.copy(alpha = if (dark) 0.22f else 0.08f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SummaryRow(
                            label = if (isBn) "আপনার পাঠাতে হবে" else "Send via ${selectedNet.network}",
                            value = "${fmtUsdt(estSendAmount)} USDT",
                        )
                        SummaryRow(
                            label = if (isBn) "প্রসেসিং ফি (~${selectedNet.serviceFeePercent}%)" else "Processing fee (~${selectedNet.serviceFeePercent}%)",
                            value = "-${fmtUsdt(estServiceFee)} USDT",
                        )
                        SummaryRow(
                            label = if (isBn) "আনুমানিক নেটওয়ার্ক ফি" else "Est. network forwarding fee",
                            value = "-${fmtUsdt(selectedNet.estimatedFeeUsd)} USDT",
                        )
                        HorizontalDivider(color = MpDeepEmerald.copy(alpha = 0.22f))
                        SummaryRow(
                            label = if (isBn) "আনুমানিক নেট ক্রেডিট" else "Est. net wallet credit",
                            value = "≈ ${formatUsd(estNetCredit, 2)}",
                            valueColor = accentText,
                            bold = true,
                        )
                        Text(
                            text = if (isBn) {
                                "ব্লকচেইন ফি কাটার পর প্রাপ্ত সঠিক নেট USDT স্বয়ংক্রিয়ভাবে আপনার ওয়ালেটে যোগ হবে।"
                            } else {
                                "The exact net USDT received after network & processing fees is credited automatically."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, color = RoseError, style = MaterialTheme.typography.bodySmall)
                }

                Button(
                    onClick = {
                        errorMsg = null
                        if (!meetsMin) {
                            errorMsg = if (isBn) {
                                "${selectedNet.label}-এর জন্য সর্বনিম্ন ডিপোজিট $${fmtUsdt(selectedNet.minimumCoin)} USDT।"
                            } else {
                                "Minimum deposit for ${selectedNet.label} is $${fmtUsdt(selectedNet.minimumCoin)} USDT."
                            }
                            return@Button
                        }
                        creating = true
                        scope.launch {
                            BackendApiClient.post(
                                "/api/marketplace/deposit/cryptapi-init",
                                JSONObject()
                                    .put("network", selectedNet.network)
                                    .put("amountUsd", estSendAmount),
                            ).onSuccess { res ->
                                if (res.optBoolean("ok", false)) {
                                    val depObj = res.optJSONObject("deposit")
                                    if (depObj != null) {
                                        activeDeposit = parseMarketplaceDeposit(depObj)
                                        copiedAddr = false
                                        verifiedNotified = false
                                    } else {
                                        errorMsg = if (isBn) "পেমেন্ট অ্যাড্রেস তৈরি হয়নি। আবার চেষ্টা করুন।" else "Could not load payment address."
                                    }
                                } else {
                                    errorMsg = res.optString("error").ifBlank {
                                        if (isBn) "ডিপোজিট মেথড বন্ধ আছে। সাপোর্টে যোগাযোগ করুন।" else "Deposit method unavailable? Contact support for manual."
                                    }
                                }
                            }.onFailure {
                                errorMsg = it.message ?: (if (isBn) "নেটওয়ার্ক ত্রুটি হয়েছে" else "Could not start deposit. Try again.")
                            }
                            creating = false
                        }
                    },
                    enabled = isNetAvailable && meetsMin && !creating,
                    colors = ButtonDefaults.buttonColors(containerColor = MpDeepEmerald, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("adv_cryptapi_create_btn"),
                ) {
                    if (creating) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text(
                            text = if (isBn) "ডিপোজিট অ্যাড্রেস ও QR নিন" else "Generate Deposit Address & QR",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        TextButton(
            onClick = onOpenSupport,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("adv_cryptapi_setup_support_btn"),
        ) {
            Text(
                text = if (isBn) {
                    "ডিপোজিট মেথড পাওয়া যাচ্ছে না? ম্যানুয়াল ডিপোজিটের জন্য সাপোর্টে যোগাযোগ করুন।"
                } else {
                    "Deposit method unavailable? Contact support for manual."
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.height(14.dp))
    }
}

private data class StatusBannerSpec(
    val color: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val body: String,
)

@Composable
private fun ModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MpDeepEmerald else MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier.height(48.dp).testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor,
        )
    }
}

private fun defaultCryptApiNetworks(
    gw: MarketplaceGateways,
    bep20Flag: Boolean,
    polygonFlag: Boolean,
    erc20Flag: Boolean,
): List<CryptApiNetworkInfo> = listOf(
    CryptApiNetworkInfo(
        network = "BEP20",
        ticker = "bep20/usdt",
        provider = "CRYPTAPI_BEP20",
        label = "USDT (BEP20)",
        chainName = "BNB Smart Chain",
        enabled = bep20Flag && gw.cryptApiBep20Enabled,
        configured = gw.cryptApiBep20Configured,
        minimumCoin = 1.0,
        estimatedFeeUsd = 0.05,
        serviceFeePercent = 1.0,
    ),
    CryptApiNetworkInfo(
        network = "POLYGON",
        ticker = "polygon/usdt",
        provider = "CRYPTAPI_POLYGON",
        label = "USDT (Polygon)",
        chainName = "Polygon PoS",
        enabled = polygonFlag && gw.cryptApiPolygonEnabled,
        configured = gw.cryptApiPolygonConfigured,
        minimumCoin = 0.5,
        estimatedFeeUsd = 0.03,
        serviceFeePercent = 1.0,
    ),
    CryptApiNetworkInfo(
        network = "ERC20",
        ticker = "erc20/usdt",
        provider = "CRYPTAPI_ERC20",
        label = "USDT (ERC20)",
        chainName = "Ethereum Mainnet",
        enabled = erc20Flag && gw.cryptApiErc20Enabled,
        configured = gw.cryptApiErc20Configured,
        minimumCoin = 2.0,
        estimatedFeeUsd = 1.25,
        serviceFeePercent = 1.0,
    ),
)

private fun fmtUsdt(amount: Double, decimals: Int = 2): String =
    String.format(Locale.US, "%.${decimals}f", amount.coerceAtLeast(0.0))

private fun decodeBase64Bitmap(raw: String) = runCatching {
    val clean = raw.substringAfter("base64,", raw).trim()
    if (clean.isBlank()) return@runCatching null
    val bytes = Base64.decode(clean, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
}.getOrNull()
