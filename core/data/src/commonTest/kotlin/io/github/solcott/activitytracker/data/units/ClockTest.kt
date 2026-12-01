package io.github.solcott.activitytracker.data.units

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ClockTest {
    @Test
    fun minutesAndSecondsUnderAnHourThenHours() {
        assertEquals("0:00", formatClock(0))
        assertEquals("5:07", formatClock(307))
        assertEquals("59:59", formatClock(3_599))
        assertEquals("1:00:00", formatClock(3_600))
        assertEquals("12:03:09", formatClock(43_389))
    }

    @Test
    fun readsBackWhatItWrites() {
        listOf(0L, 307L, 3_599L, 3_600L, 43_389L).forEach { assertEquals(it, parseClock(formatClock(it))) }
        listOf(0L, 307L, 3_599L, 3_600L, 43_389L).forEach { assertEquals(it, parseClock(formatClock(it), strictParts = true)) }
    }

    @Test
    fun aDurationTakesPartsOfAnyWidthFromZero() {
        assertEquals(90L, parseClock("90"))
        assertEquals(65L, parseClock("1:5"))
        assertEquals(3_665L, parseClock(" 1:01:05 "))
        assertNull(parseClock(""))
        assertNull(parseClock(":30"))
        assertNull(parseClock("1:-5"))
        assertNull(parseClock("-1:30"))
        assertNull(parseClock("1:60"))
        assertNull(parseClock("1:2:3:4"))
        assertNull(parseClock("1:ab"))
        assertNull(parseClock("99999999999"))
    }

    @Test
    fun aPaceTakesTwoCharacterPartsAndABlankLead() {
        assertEquals(307L, parseClock("5:07", strictParts = true))
        assertEquals(45L, parseClock(":45", strictParts = true))
        assertEquals(3_907L, parseClock("1:05:07", strictParts = true))
        assertEquals(300L, parseClock("300", strictParts = true))
        assertNull(parseClock("5:7", strictParts = true))
        assertNull(parseClock("5:007", strictParts = true))
        assertNull(parseClock("5:60", strictParts = true))
        assertNull(parseClock("", strictParts = true))
        assertNull(parseClock("1:2:3:4", strictParts = true))
        // Signs are the caller's to check, on the total.
        assertEquals(-30L, parseClock("-1:30", strictParts = true))
    }
}
