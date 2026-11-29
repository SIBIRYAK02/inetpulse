package com.v2ray.ang.handler

import android.content.Context
import android.os.Build
import android.provider.Settings
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import java.net.URI
import java.security.MessageDigest
import java.util.UUID

/**
 * Device identity for the pass's device limit. 3X-UI counts devices per subscription by the headers
 * Happ introduced (`x-hwid`, `x-device-os`, `x-ver-os`, `x-device-model`): one device is in the base
 * price, a second one is paid extra. The headers go only to our own subscription hosts
 * (R.string.inetpulse_sub_hosts), never to third-party subscription URLs.
 */
object InetPulseDevice {
    /** Old Android 2.2 builds returned this same ANDROID_ID on many phones — not an identity. */
    private const val BROKEN_ANDROID_ID = "9774d56d682e549c"

    /**
     * Stable id of this device: ANDROID_ID (from Android 8 it is per signing key and device user, and it
     * survives reinstalling the app, so a reinstall does not take a second device slot), hashed so the raw
     * value never leaves the phone. Kept in MMKV so a random fallback stays the same.
     */
    fun hwid(context: Context): String {
        MmkvManager.decodeSettingsString(AppConfig.PREF_INETPULSE_HWID)?.takeIf { it.isNotBlank() }?.let { return it }
        val androidId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        val seed = androidId?.takeIf { it.isNotBlank() && it != BROKEN_ANDROID_ID } ?: UUID.randomUUID().toString()
        val id = hashId(seed)
        MmkvManager.encodeSettings(AppConfig.PREF_INETPULSE_HWID, id)
        return id
    }

    /** Headers for a subscription request; empty for any host that is not ours. */
    fun headersFor(context: Context, url: String): Map<String, String> {
        if (!isOurHost(url, context.getString(R.string.inetpulse_sub_hosts))) return emptyMap()
        return headers(hwid(context), Build.VERSION.RELEASE.orEmpty(), Build.MODEL.orEmpty())
    }

    internal fun hashId(seed: String): String =
        MessageDigest.getInstance("SHA-256").digest("inetpulse:$seed".toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(32)

    internal fun headers(hwid: String, osVersion: String, model: String): Map<String, String> = linkedMapOf(
        "x-hwid" to hwid,
        "x-device-os" to "Android",
        "x-ver-os" to osVersion,
        "x-device-model" to model,
    ).filterValues { it.isNotBlank() }

    internal fun isOurHost(url: String, hosts: String): Boolean {
        val host = runCatching { URI(url.trim()).host }.getOrNull()?.lowercase() ?: return false
        return hosts.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
            .any { host == it || host.endsWith(".$it") }
    }

    /** Remember whether the last subscription update was refused because the pass has no free device slot. */
    fun setLimitReached(reached: Boolean) {
        MmkvManager.encodeSettings(AppConfig.PREF_INETPULSE_DEVICE_LIMIT, reached)
    }

    fun limitReached(): Boolean = MmkvManager.decodeSettingsBool(AppConfig.PREF_INETPULSE_DEVICE_LIMIT, false)
}
