package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.lexicon.app.ClubArea
import io.github.solcott.activitytracker.location.TrackMath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a club header's mosaic holds (clubs/club-page, design D9). */
class ClubMosaicTest {
    private val area = ClubArea(minLat = 404_700_000, minLng = -1_118_700_000, maxLat = 405_300_000, maxLng = -1_117_900_000)

    @Test
    fun withNeitherACoverNorAnAreaTheHeaderIsPlain() {
        assertNull(ClubMosaic.of(null, null))
        assertNull(ClubMosaic.of(" ", null))
    }

    @Test
    fun theAreaIsAClosedBoxWithNoEndsMarked() {
        val mosaic = assertNotNull(ClubMosaic.of(null, area))
        val points = TrackMath.decodePolyline(assertNotNull(mosaic.outline))
        assertEquals(5, points.size)
        assertEquals(points.first(), points.last())
        assertEquals(40.47, points.minOf { it.lat }, 1e-5)
        assertEquals(-111.79, points.maxOf { it.lng }, 1e-5)
        val map = assertNotNull(mosaic.map)
        assertNull(map.start)
        assertNull(map.end)
        assertFalse(mosaic.both)
    }

    @Test fun aCoverAndAnAreaShareTheHeader() = assertTrue(assertNotNull(ClubMosaic.of("https://example.com/c.jpg", area)).both)

    @Test fun anEmptyAreaIsLeftOut() = assertNull(ClubMosaic.of(null, area.copy(maxLat = area.minLat)))
}
