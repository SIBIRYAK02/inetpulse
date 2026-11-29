package com.v2ray.ang.handler

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Device identity for the pass's device limit: stable, hashed, sent only to our own subscription host. */
class InetPulseDeviceTest {
    @Test
    fun idIsStableHashedAndLongEnoughForThePanel() {
        val a = InetPulseDevice.hashId("a1b2c3d4e5f60718")
        assertEquals(a, InetPulseDevice.hashId("a1b2c3d4e5f60718"))
        assertNotEquals(a, InetPulseDevice.hashId("a1b2c3d4e5f60719"))
        assertEquals(32, a.length)
        assertTrue(a.matches(Regex("[0-9a-f]{32}")))
        assertFalse(a.contains("a1b2c3d4e5f60718"), "raw ANDROID_ID must not leave the phone")
    }

    @Test
    fun headersFollowTheHappConvention() {
        val h = InetPulseDevice.headers("0123456789abcdef", "15", "Pixel 8")
        assertEquals(listOf("x-hwid", "x-device-os", "x-ver-os", "x-device-model"), h.keys.toList())
        assertEquals("Android", h["x-device-os"])
        assertEquals(listOf("x-hwid", "x-device-os"), InetPulseDevice.headers("0123456789abcdef", "", " ").keys.toList())
    }

    @Test
    fun onlyOurHostsGetTheDeviceId() {
        assertTrue(InetPulseDevice.isOurHost("https://inzuba.top:2096/f20t0y4cj3ivvtdi/abcdef", "inzuba.top"))
        assertTrue(InetPulseDevice.isOurHost("https://sub.inzuba.top/x", "inzuba.top"))
        assertFalse(InetPulseDevice.isOurHost("https://evil-inzuba.top/x", "inzuba.top"))
        assertFalse(InetPulseDevice.isOurHost("https://example.com/sub", "inzuba.top"))
        assertFalse(InetPulseDevice.isOurHost("not a url", "inzuba.top"))
    }
}
