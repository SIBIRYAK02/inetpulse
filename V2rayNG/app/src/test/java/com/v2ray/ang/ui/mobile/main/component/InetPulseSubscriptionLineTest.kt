package com.v2ray.ang.ui.mobile.main.component

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Calendar

/** The one-line subscription term shows the year only when the term ends in another year. */
class InetPulseSubscriptionLineTest {
    private fun at(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance().apply { clear(); set(year, month, day, 12, 0) }.timeInMillis

    @Test
    fun sameYearWithoutYear() {
        assertEquals("dMMMM", subscriptionDateSkeleton(at(2026, Calendar.DECEMBER, 1), at(2026, Calendar.NOVEMBER, 29)))
    }

    @Test
    fun nextYearWithYear() {
        assertEquals("dMMMMy", subscriptionDateSkeleton(at(2027, Calendar.JANUARY, 5), at(2026, Calendar.NOVEMBER, 29)))
    }
}
