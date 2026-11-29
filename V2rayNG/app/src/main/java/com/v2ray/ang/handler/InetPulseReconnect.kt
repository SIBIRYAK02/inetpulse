package com.v2ray.ang.handler

/**
 * InetPulse: when the bot moves friends to a new server (the old one got blocked), the hourly
 * subscription update swaps the selected profile to the new address, but a running tunnel keeps the
 * old outbound. This decides whether the running core must be restarted on the new endpoint.
 */
object InetPulseReconnect {
    data class Endpoint(val server: String, val port: String, val id: String)

    /** Endpoint of the selected profile, or null when nothing usable is selected. */
    fun selectedEndpoint(): Endpoint? {
        val guid = MmkvManager.getSelectServer() ?: return null
        val profile = MmkvManager.decodeServerConfig(guid) ?: return null
        val server = profile.server?.trim().orEmpty()
        if (server.isEmpty()) return null
        return Endpoint(server.lowercase(), profile.serverPort?.trim().orEmpty(), profile.password?.trim().orEmpty())
    }

    /** True only when a selected endpoint existed before the update and a different one exists after it. */
    fun needsRestart(before: Endpoint?, after: Endpoint?): Boolean =
        before != null && after != null && before != after
}
