package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.lexicon.app.ClubArea
import io.github.solcott.activitytracker.location.TrackMath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** A club's home area as About's map draws it (clubs/club-page). */
class ClubHomeAreaTest {
    private val area = ClubArea(minLat = 404_700_000, minLng = -1_118_700_000, maxLat = 405_300_000, maxLng = -1_117_900_000)

    @Test
    fun theAreaIsAClosedBoxWithNoEndsMarked() {
        val points = TrackMath.decodePolyline(assertNotNull(ClubHomeArea.outline(area)))
        assertEquals(5, points.size)
        assertEquals(points.first(), points.last())
        assertEquals(40.47, points.minOf { it.lat }, 1e-5)
        assertEquals(-111.79, points.maxOf { it.lng }, 1e-5)
        val map = assertNotNull(ClubHomeArea.map(area))
        assertNull(map.start)
        assertNull(map.end)
    }

    @Test fun anEmptyAreaHasNoMap() = assertNull(ClubHomeArea.map(area.copy(maxLat = area.minLat)))
}
