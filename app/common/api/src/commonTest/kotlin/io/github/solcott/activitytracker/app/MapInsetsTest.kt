package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.location.GeoPoint
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a map does with what floats over it (places/explore, "The area is the part of the map in view"). */
class MapInsetsTest {
    private val burlington = GeoPoint(44.4759, -73.2121)

    private fun assertNear(expected: Double, actual: Double, within: Double = 0.5) =
        assertTrue(abs(expected - actual) <= within, "expected $expected, was $actual")

    @Test
    fun aPlaceIsCentredInTheOpenPart() {
        val insets = MapInsets(top = 150.0, bottom = 400.0)
        val at = MapCameraRequest(1, burlington.lat, burlington.lng).frame(390.0, 800.0, insets).project(burlington, 390.0, 800.0)
        assertNear(195.0, at.x)
        assertNear(275.0, at.y)
        val panel = MapInsets(left = 416.0)
        val beside = MapCameraRequest(1, burlington.lat, burlington.lng).frame(1200.0, 800.0, panel).project(burlington, 1200.0, 800.0)
        assertNear(808.0, beside.x)
        assertNear(400.0, beside.y)
    }

    @Test
    fun aBoxIsFramedInTheOpenPart() {
        val bounds = MapBounds(south = 44.4, west = -73.3, north = 44.5, east = -73.1)
        val insets = MapInsets(top = 100.0, bottom = 300.0, left = 416.0)
        val frame = MapFrame.fit(bounds, 1200.0, 800.0, insets)
        val corners = listOf(GeoPoint(44.4, -73.3), GeoPoint(44.5, -73.1)).map { frame.project(it, 1200.0, 800.0) }
        assertTrue(corners.all { it.x in 416.0..1200.0 && it.y in 100.0..500.0 }, "$corners")
    }

    @Test
    fun theAreaReportedIsTheOpenPart() {
        val insets = MapInsets(top = 150.0, bottom = 400.0)
        val frame = MapCameraRequest(1, burlington.lat, burlington.lng).frame(390.0, 800.0, insets)
        val open = frame.viewport(390.0, 800.0, insets)
        val whole = frame.viewport(390.0, 800.0)
        assertNear(444_759_000.0, open.centerLat.toDouble(), within = 200.0)
        assertNear(-732_121_000.0, open.centerLng.toDouble(), within = 200.0)
        assertEquals(whole.minLng, open.minLng)
        assertNear(250.0 / 800, (open.maxLat - open.minLat).toDouble() / (whole.maxLat - whole.minLat), within = 0.01)
    }

    @Test
    fun aQuarterOfTheMapAlwaysStaysOpen() {
        val within = MapInsets(top = 300.0, bottom = 600.0).within(390.0, 600.0)
        assertNear(450.0, within.top + within.bottom, within = 0.001)
        assertNear(150.0, within.top, within = 0.001)
    }

    @Test
    fun anAreaStopsAtTheAntimeridian() {
        val area = MapFrame(0.0, 179.99, 10.0).viewport(800.0, 800.0)
        assertTrue(area.minLng < area.maxLng)
        assertEquals(1_800_000_000, area.maxLng)
    }
}
