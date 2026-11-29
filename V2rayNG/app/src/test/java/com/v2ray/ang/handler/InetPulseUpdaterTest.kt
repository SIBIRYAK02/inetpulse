package com.v2ray.ang.handler

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** «Обновить» takes the APK from our server first (arm64 build on arm64 phones), GitHub second. */
class InetPulseUpdaterTest {
    private val server = "https://inzuba.top:8443/app/apk"
    private val github = "https://github.com/SIBIRYAK02/inetpulse/releases/download/1.0.8/InetPulse-arm64-v8a.apk"

    @Test
    fun arm64PhoneGetsSmallBuildFromServerFirst() {
        assertEquals(listOf("$server/arm64", github), InetPulseUpdater.sources("$server/", github, "arm64-v8a"))
    }

    @Test
    fun otherAbiGetsUniversalBuild() {
        assertEquals(listOf(server, github), InetPulseUpdater.sources(server, github, "x86_64"))
        assertEquals(listOf(server), InetPulseUpdater.sources(server, null, "armeabi-v7a"))
        assertEquals(listOf(server), InetPulseUpdater.sources(server, "", null))
    }
}
