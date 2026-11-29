package com.v2ray.ang.handler

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.Base64

/** The admin's message (Announce header) reaches the app: plain or base64, trimmed to 200 chars. */
class InetPulseAnnounceParserTest {
    private val decode: (String) -> String = { String(Base64.getDecoder().decode(it), Charsets.UTF_8) }
    private fun b64(s: String) = "base64:" + Base64.getEncoder().encodeToString(s.toByteArray(Charsets.UTF_8))

    @Test
    fun announceAloneIsEnoughForInfo() {
        val info = SubscriptionInfoParser.parse(null, null, null, null, decode, announce = b64("🔴 Переезжаем на новый сервер"))
        assertNotNull(info)
        assertEquals("🔴 Переезжаем на новый сервер", info!!.announce)
    }

    @Test
    fun plainAnnounceIsKeptAndLongOneCut() {
        val info = SubscriptionInfoParser.parse("expire=1893456000", null, null, null, decode, announce = "  Works tonight  ")
        assertEquals("Works tonight", info!!.announce)
        val long = SubscriptionInfoParser.parse("expire=1", null, null, null, decode, announce = "x".repeat(500))
        assertEquals(200, long!!.announce!!.length)
    }

    @Test
    fun noAnnounceGivesNull() {
        assertNull(SubscriptionInfoParser.parse("expire=1", null, null, null, decode, announce = "  ")!!.announce)
        assertNull(SubscriptionInfoParser.parse(null, null, null, null, decode, announce = null))
    }
}
