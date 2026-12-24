package com.example.core

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetAddress
import java.net.NetworkInterface
import java.security.MessageDigest
import java.util.Locale

data class SecurityIssue(
    val code: String,
    val titleEn: String,
    val titleBn: String,
    val blocking: Boolean,
)

data class SecurityReport(
    val vpnDetected: Boolean = false,
    val adBlockDetected: Boolean = false,
    val rootDetected: Boolean = false,
    val modDetected: Boolean = false,
    val clockTampered: Boolean = false,
    val issues: List<SecurityIssue> = emptyList(),
    val signatureSha256: String = "",
) {
    val hasBlockingIssue: Boolean get() = issues.any { it.blocking }
    val hasAnyIssue: Boolean get() = issues.isNotEmpty()
}

object SecurityGuard {
    private val rootPaths = listOf(
        "/system/app/Superuser.apk",
        "/sbin/su",
        "/system/bin/su",
        "/system/xbin/su",
        "/data/local/xbin/su",
        "/data/local/bin/su",
        "/system/sd/xbin/su",
        "/system/bin/failsafe/su",
        "/data/local/su",
        "/su/bin/su",
        "/system/xbin/magisk",
    )

    private val rootPackages = listOf(
        "com.topjohnwu.magisk",
        "eu.chainfire.supersu",
        "com.koushikdutta.superuser",
        "com.noshufou.android.su",
        "com.thirdparty.superuser",
        "de.robv.android.xposed.installer",
    )

    private val adBlockDnsKeywords = listOf(
        "adguard", "nextdns", "controld", "rethinkdns", "mullvad",
        "cleanbrowsing", "adblock", "pihole", "dnsforge", "ahadns", "blahdns", "ad-free",
    )

    private val adHosts = listOf(
        "pagead2.googlesyndication.com",
        "doubleclick.net",
        "googleadservices.com",
    )

    suspend fun inspect(
        context: Context,
        enforceVpn: Boolean = true,
        enforceAdBlock: Boolean = true,
        enforceRoot: Boolean = true,
        enforceMod: Boolean = true,
    ): SecurityReport = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val vpn = detectVpn(appCtx)
        val adBlock = detectAdBlocker(appCtx)
        val root = detectRoot(appCtx)
        val sig = readSignatureSha256(appCtx)
        val mod = detectAppMod(appCtx)
        val clockTamper = ServerTimeProvider.isClockTampered()

        val issues = mutableListOf<SecurityIssue>()
        if (vpn) {
            issues.add(SecurityIssue("VPN", "VPN / Proxy detected", "VPN বা প্রক্সি চালু আছে", blocking = enforceVpn))
        }
        if (adBlock) {
            issues.add(SecurityIssue("ADBLOCK", "Ad blocker / Private DNS detected", "অ্যাড ব্লকার বা প্রাইভেট DNS চালু আছে", blocking = enforceAdBlock))
        }
        if (root) {
            issues.add(SecurityIssue("ROOT", "Rooted device detected", "রুট করা ডিভাইস শনাক্ত হয়েছে", blocking = enforceRoot))
        }
        if (mod) {
            issues.add(SecurityIssue("MOD", "Modified app detected", "মডিফাইড অ্যাপ শনাক্ত হয়েছে", blocking = enforceMod))
        }
        if (clockTamper) {
            issues.add(SecurityIssue("CLOCK", "Device clock is inaccurate", "ফোনের সময় সঠিক নয়", blocking = false))
        }

        SecurityReport(
            vpnDetected = vpn,
            adBlockDetected = adBlock,
            rootDetected = root,
            modDetected = mod,
            clockTampered = clockTamper,
            issues = issues,
            signatureSha256 = sig,
        )
    }

    private fun detectVpn(context: Context): Boolean {
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            if (cm != null) {
                @Suppress("DEPRECATION")
                val networks = cm.allNetworks
                for (network in networks) {
                    val caps = cm.getNetworkCapabilities(network) ?: continue
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return true
                }
            }
        } catch (_: Exception) {
        }
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return false
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                val name = iface.name.lowercase(Locale.US)
                if (name.startsWith("tun") || name.startsWith("ppp") || name.startsWith("pptp") || name.startsWith("tap") || name.startsWith("wg")) {
                    return true
                }
            }
        } catch (_: Exception) {
        }
        return false
    }

    /**
     * Accurate, low-false-positive Ad Blocker check:
     * 1) Explicit Private DNS hostname matching known ad-block providers
     * 2) /etc/hosts explicitly sinkholing ad domains to 127.0.0.1 / 0.0.0.0
     * 3) Active DNS resolution returning a sinkhole IP (NEVER flags on transient DNS failure/timeout!)
     */
    private fun detectAdBlocker(context: Context): Boolean {
        // 1. Private DNS hostname check
        try {
            val resolver = context.contentResolver
            val mode = Settings.Global.getString(resolver, "private_dns_mode")?.lowercase(Locale.US).orEmpty()
            val host = Settings.Global.getString(resolver, "private_dns_specifier")?.lowercase(Locale.US).orEmpty()
            if (mode == "hostname" && host.isNotBlank() && adBlockDnsKeywords.any { host.contains(it) }) {
                return true
            }
        } catch (_: Exception) {
        }

        // 2. Local /etc/hosts sinkhole check (only triggers if explicitly edited on rooted/modded hosts file)
        try {
            val hostsFile = File("/etc/hosts")
            if (hostsFile.exists() && hostsFile.canRead()) {
                val lines = hostsFile.readLines()
                for (raw in lines) {
                    val line = raw.substringBefore("#").trim().lowercase(Locale.US)
                    if (line.isBlank()) continue
                    if ((line.startsWith("127.0.0.1") || line.startsWith("0.0.0.0") || line.startsWith("::1")) &&
                        adHosts.any { line.contains(it) }
                    ) {
                        return true
                    }
                }
            }
        } catch (_: Exception) {
        }

        // 3. DNS sinkhole resolution check — only flag if host explicitly resolves to sinkhole IP
        if (!isOnline(context)) return false
        return try {
            val adAddr = InetAddress.getByName("pagead2.googlesyndication.com")
            val ip = adAddr.hostAddress.orEmpty()
            ip == "0.0.0.0" ||
                ip == "127.0.0.1" ||
                ip == "::" ||
                ip == "::1" ||
                adAddr.isLoopbackAddress ||
                adAddr.isAnyLocalAddress
        } catch (_: Exception) {
            // Never assume ad blocker on DNS timeout / restricted network / UnknownHostException
            false
        }
    }

    private fun isOnline(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            false
        }
    }

    private fun detectRoot(context: Context): Boolean {
        if (Build.TAGS?.contains("test-keys") == true) return true
        if (rootPaths.any { path -> try { File(path).exists() } catch (_: Exception) { false } }) return true
        val pm = context.packageManager
        for (pkg in rootPackages) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                return true
            } catch (_: Exception) {
            }
        }
        return false
    }

    private fun detectAppMod(context: Context): Boolean {
        if (context.packageName != "com.aistudio.coinmint.qxrkmz") return true
        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (!BuildConfig.DEBUG && isDebuggable) return true
        return false
    }

    private fun readSignatureSha256(context: Context): String {
        return try {
            val pm = context.packageManager
            val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                info.signatures?.firstOrNull()?.toByteArray()
            } ?: return ""
            val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
            digest.joinToString(":") { "%02X".format(it) }
        } catch (_: Exception) {
            ""
        }
    }
}
