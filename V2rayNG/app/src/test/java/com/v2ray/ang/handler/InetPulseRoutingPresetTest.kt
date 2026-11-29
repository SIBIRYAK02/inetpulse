package com.v2ray.ang.handler

import com.google.gson.JsonParser
import com.v2ray.ang.enums.RoutingType
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/** InetPulse starts with the Russian preset: Russian domains and IPs must be routed direct. */
class InetPulseRoutingPresetTest {
    private fun preset(type: RoutingType) =
        JsonParser.parseString(File("src/main/assets/${type.fileName}").readText()).asJsonArray.map { it.asJsonObject }

    @Test
    fun russianPresetSendsRussiaDirect() {
        val rules = preset(RoutingType.WHITE_RUSSIA)
        fun direct(field: String, value: String) = rules.any { r ->
            r.get("outboundTag")?.asString == "direct" && r.getAsJsonArray(field)?.any { it.asString == value } == true
        }
        assertTrue(direct("domain", "geosite:category-ru"))
        assertTrue(direct("ip", "geoip:ru"))
        assertTrue(direct("ip", "geoip:private"))
    }
}
