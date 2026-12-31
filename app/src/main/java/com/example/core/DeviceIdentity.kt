package com.example.core

import android.annotation.SuppressLint
import android.content.Context
import android.media.MediaDrm
import android.provider.Settings
import java.util.UUID

data class UniqueDeviceIds(
    val androidId: String,
    val drmId: String,
)

/**
 * Collects ONLY hardware/install-scoped unique device identifiers.
 * Intentionally NEVER includes device model, brand, name, or IP/Wi-Fi
 * so two genuine users with the same phone model or same Wi-Fi are never collided.
 */
object DeviceIdentity {
    private val WIDEVINE_UUID = UUID(-0x121074568629b532L, -0x5c37d8232ae2de13L)

    @SuppressLint("HardwareIds")
    fun collect(context: Context): UniqueDeviceIds {
        val rawAndroidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().trim().lowercase()

        val androidId = if (isDummy(rawAndroidId)) "" else rawAndroidId
        val drmId = readWidevineId()
        return UniqueDeviceIds(androidId = androidId, drmId = drmId)
    }

    private fun readWidevineId(): String {
        var drm: MediaDrm? = null
        return try {
            drm = MediaDrm(WIDEVINE_UUID)
            val bytes = drm.getPropertyByteArray(MediaDrm.PROPERTY_DEVICE_UNIQUE_ID)
            if (bytes.isEmpty()) return ""
            val hex = bytes.joinToString("") { "%02x".format(it) }.lowercase()
            if (isDummy(hex)) "" else hex
        } catch (_: Throwable) {
            ""
        } finally {
            runCatching { drm?.close() }
        }
    }

    private fun isDummy(value: String): Boolean {
        if (value.length < 10) return true
        if (value == "9774d56d682e549c") return true
        if (value.all { it == '0' } || value.all { it == 'f' }) return true
        return false
    }
}
