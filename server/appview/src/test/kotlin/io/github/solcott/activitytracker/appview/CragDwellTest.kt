package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.segments.CragDwell
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.TimedPoint
import kotlin.test.Test
import kotlin.test.assertEquals

/** The dwell rule (sites/crags) on its own: what it lists and picks among many crags. */
class CragDwellTest {
    @Test
    fun theCragATrackDweltInIsPickedEvenPastTheListedNearest() {
        // 60 crags 100 m apart along a line, the track passing each; it lingers 20 minutes at the last, which sorts last on a tie.
        val crags = (0 until 60).map { i -> CragDwell.Crag("at://crag/$i", GeoPoint(0.0, i * STEP), radius = 30.0, order = i.toLong()) }
        val walk = (0 until 60).map { i -> TimedPoint(0.0, i * STEP, t = i * 10.0) }
        val linger = (1..20).map { m -> TimedPoint(0.0, 59 * STEP, t = 590.0 + m * 60) }
        val placement = CragDwell.place(listOf(walk + linger), crags)
        assertEquals(CragDwell.MAX_NEAR, placement.near.size)
        assertEquals("at://crag/59", placement.chosen?.uri)
        assertEquals(60, placement.within.size, "a pick is checked against every crag within reach")
    }

    private companion object {
        /** About 100 m of longitude at the equator. */
        const val STEP = 0.0009
    }
}
