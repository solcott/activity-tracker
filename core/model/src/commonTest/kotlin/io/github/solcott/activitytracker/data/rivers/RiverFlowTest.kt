package io.github.solcott.activitytracker.data.rivers

import io.github.solcott.activitytracker.lexicon.app.RiverView
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class RiverFlowTest {
    private val now = Instant.parse("2026-12-15T18:00:00Z")

    /** Westwater Canyon's range, 1,500 to 12,000 cfs, in litres per second. */
    private val range = FlowRange(cfs(1_500), cfs(12_000))

    private fun cfs(value: Int) = FlowUnits.cfsToLps(value.toDouble()).roundToInt()

    @Test
    fun belowTheRange() {
        val flow = RiverFlow(cfs(1_120), now - 20.minutes, range)
        assertEquals(RiverVerdict.Low, flow.verdict(now))
    }

    @Test
    fun inAndAboveTheRange() {
        assertEquals(RiverVerdict.Runnable, RiverFlow(cfs(4_860), now - 25.minutes, range).verdict(now))
        assertEquals(RiverVerdict.Runnable, RiverFlow(range.fromLps, now, range).verdict(now), "its ends are in it")
        assertEquals(RiverVerdict.Runnable, RiverFlow(range.toLps, now, range).verdict(now))
        assertEquals(RiverVerdict.High, RiverFlow(cfs(13_000), now, range).verdict(now))
    }

    @Test
    fun stale() {
        val flow = RiverFlow(cfs(4_860), now - 7.hours, range)
        assertNull(flow.verdict(now))
        assertNull(RiverFlow(cfs(4_860), now - 3.hours, range).verdict(now), "three hours old is stale")
        assertEquals(RiverVerdict.Runnable, RiverFlow(cfs(4_860), now - 3.hours + 1.minutes, range).verdict(now))
    }

    @Test
    fun noRange() {
        assertNull(RiverFlow(cfs(4_860), now - 25.minutes).verdict(now))
        assertNull(FlowRange.of(cfs(3_000), cfs(800)), "an upside-down range is none")
        assertNull(FlowRange.of(null, cfs(800)))
    }

    @Test
    fun conversionsBothWays() {
        // 1 cfs is 28.316846592 L/s; the lexicon's figures round to whole litres.
        assertEquals(137_620, FlowUnits.cfsToLps(4_860.0).roundToInt())
        assertEquals(396_436, FlowUnits.cfsToLps(14_000.0).roundToInt())
        assertEquals(4_860, FlowUnits.lpsToCfs(137_620.0).roundToInt())
        assertEquals(1.0, FlowUnits.lpsToCfs(FlowUnits.cfsToLps(1.0)), 1e-12)
        assertEquals(137.62, FlowUnits.lpsToCubicMetres(137_620.0), 1e-9)
        assertEquals(137_620.0, FlowUnits.cubicMetresToLps(137.62), 1e-6)
    }

    @Test
    fun readFromTheView() {
        val view =
            RiverView(
                usgsSite = "USGS-09163500",
                runnableFromLps = range.fromLps,
                runnableToLps = range.toLps,
                flowLps = 137_620,
                observedAt = now - 25.minutes,
                trend = "rising",
            )
        assertEquals(RiverFlow(137_620, now - 25.minutes, range, FlowTrend.Rising), RiverFlow.of(view))
        assertNull(RiverFlow.of(view.copy(flowLps = null, observedAt = null)), "not read yet")
        assertNull(RiverFlow.of(view.copy(trend = "surging"))?.trend, "an unknown trend is none")
        assertNull(RiverFlow.of(RiverView(rapidCount = 11)), "a section with no gauge")
    }

    @Test
    fun classInRomanNumerals() {
        assertEquals("III", WhitewaterClass.written(3, null))
        assertEquals("III (IV)", WhitewaterClass.written(3, 4))
        assertEquals("III", WhitewaterClass.written(3, 3), "a hardest no harder isn't written")
        assertNull(WhitewaterClass.written(null, 4))
        assertEquals("VI", WhitewaterClass.roman(6))
        assertNull(WhitewaterClass.roman(0))
        assertNull(WhitewaterClass.roman(7))
    }
}
