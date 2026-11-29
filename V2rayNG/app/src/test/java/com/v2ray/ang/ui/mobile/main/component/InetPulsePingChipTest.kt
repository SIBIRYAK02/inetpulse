package com.v2ray.ang.ui.mobile.main.component

import com.v2ray.ang.dto.ConnectionTestResult
import com.v2ray.ang.ui.mobile.main.MainStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** The round ping button opens only with the answer to the tap, never with a result left from before. */
class InetPulsePingChipTest {
    private val old = MainStatus.ConnectionTest(ConnectionTestResult(delayMillis = 120))

    @Test
    fun opensWithTheNewAnswer() {
        val fresh = MainStatus.ConnectionTest(ConnectionTestResult(delayMillis = 95))
        assertEquals(95L, pingResultToShow(old, true, fresh)?.delayMillis)
        assertEquals(-1L, pingResultToShow(MainStatus.Connected, true, MainStatus.ConnectionTest(ConnectionTestResult(-1)))?.delayMillis)
    }

    @Test
    fun sameValuesFromANewCheckStillCount() {
        val again = MainStatus.ConnectionTest(ConnectionTestResult(delayMillis = 120))
        assertEquals(120L, pingResultToShow(old, true, again)?.delayMillis)
    }

    @Test
    fun staysClosedOtherwise() {
        assertNull(pingResultToShow(old, true, old), "result left from the earlier check")
        assertNull(pingResultToShow(old, true, MainStatus.Testing), "still measuring")
        assertNull(pingResultToShow(null, true, old), "nobody tapped")
        assertNull(pingResultToShow(old, false, MainStatus.ConnectionTest(ConnectionTestResult(80))), "VPN is off")
    }

    @Test
    fun answerStaysForFiveSeconds() {
        assertEquals(5_000L, PING_SHOW_MS)
    }
}
