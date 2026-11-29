package com.v2ray.ang.handler

import com.v2ray.ang.handler.InetPulseReconnect.Endpoint
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** After a server move the running tunnel is restarted on the new address — and only then. */
class InetPulseReconnectTest {
    private val old = Endpoint("217.60.6.5", "443", "uuid-1")

    @Test
    fun movedServerRestarts() {
        assertTrue(InetPulseReconnect.needsRestart(old, old.copy(server = "94.103.1.2")))
        assertTrue(InetPulseReconnect.needsRestart(old, old.copy(port = "8443")))
        assertTrue(InetPulseReconnect.needsRestart(old, old.copy(id = "uuid-2")))
    }

    @Test
    fun sameOrMissingEndpointDoesNothing() {
        assertFalse(InetPulseReconnect.needsRestart(old, old.copy()))
        assertFalse(InetPulseReconnect.needsRestart(null, old))
        assertFalse(InetPulseReconnect.needsRestart(old, null))
        assertFalse(InetPulseReconnect.needsRestart(null, null))
    }
}
