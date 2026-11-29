package com.v2ray.ang.ui.mobile.main.component

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** «Продлить» and «Поддержка» open the bot with the pass id so it binds a browser-invited friend. */
class InetPulseBotLinkTest {
    private val bot = "https://t.me/INetPulse_bot"
    private val hosts = "inzuba.top"

    @Test
    fun addsPassIdForOurSubscription() {
        val sub = "https://inzuba.top:2096/f20t0y4cj3ivvtdi/d1m0nSub2026abcd"
        assertEquals("$bot?start=r_d1m0nSub2026abcd", inetPulseBotLink(bot, sub, hosts, 'r'))
        assertEquals("$bot?start=h_d1m0nSub2026abcd", inetPulseBotLink(bot, "$sub/?x=1", hosts, 'h'))
        assertEquals("$bot?start=d_d1m0nSub2026abcd", inetPulseBotLink(bot, sub, hosts, 'd'))
    }

    @Test
    fun plainBotLinkOtherwise() {
        assertEquals(bot, inetPulseBotLink(bot, null, hosts, 'r'))
        assertEquals(bot, inetPulseBotLink(bot, "https://evil.example/sub/abcdef", hosts, 'r'))
        assertEquals(bot, inetPulseBotLink(bot, "https://inzuba.top:2096/x/a b", hosts, 'r'))
        assertEquals(bot, inetPulseBotLink(bot, "https://inzuba.top:2096/x/ab", hosts, 'r'))
    }
}
