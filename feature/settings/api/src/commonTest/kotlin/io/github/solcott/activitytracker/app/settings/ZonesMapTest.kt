package io.github.solcott.activitytracker.app.settings

import io.github.solcott.activitytracker.app.MapFrame
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.PrivacyZone
import io.github.solcott.activitytracker.location.TrackMath
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Privacy zones' map (profile/privacy-zones): the stored circles, labelled, fitted to every zone. */
class ZonesMapTest {
    private val home = PrivacyZone(latitudeE7 = 400_150_000, longitudeE7 = -1_052_700_000, radiusMeters = 400, label = "Home")
    private val work = PrivacyZone(latitudeE7 = 400_250_000, longitudeE7 = -1_052_800_000, radiusMeters = 250, label = "Work")

    @Test
    fun noZonesLeaveTheMapOut() {
        assertNull(ZonesMap.of(emptyList()))
    }

    @Test
    fun oneZonesBoundsHoldItsWholeCircle() {
        val map = ZonesMap.of(listOf(home))!!
        val circle = map.circles.single()
        assertEquals(40.015, circle.center.lat, 1e-9)
        assertEquals(-105.27, circle.center.lng, 1e-9)
        assertEquals(400, circle.radiusMeters)
        assertEquals(AppText.written("Home"), circle.label)
        // 400 m each way: about 0.0036° of latitude, more of longitude at 40° north.
        val tall = (map.bounds.north - map.bounds.south) / 2 * TrackMath.EARTH_RADIUS_M * PI / 180
        assertTrue(abs(tall - 400) < 2, "half its height is the radius: $tall")
        assertTrue(map.bounds.east - map.bounds.west > map.bounds.north - map.bounds.south)
    }

    @Test
    fun severalZonesAreFittedTogether() {
        val map = ZonesMap.of(listOf(home, work))!!
        assertEquals(2, map.circles.size)
        val bounds = map.bounds
        for (circle in map.circles) {
            for (point in circle.ring()) {
                assertTrue(point.lat in bounds.south..bounds.north && point.lng in bounds.west..bounds.east, "$point outside $bounds")
            }
        }
        // Framed on a card, both circles' centres fall on it.
        val frame = map.frame(360.0, 200.0)
        for (circle in map.circles) {
            val at = frame.project(circle.center, 360.0, 200.0)
            assertTrue(at.x in 0.0..360.0 && at.y in 0.0..200.0, "${circle.label} at $at")
        }
    }

    @Test
    fun anUnlabelledZoneIsNamedByItsPlace() {
        val map = ZonesMap.of(listOf(home, work.copy(label = null)))!!
        assertEquals(AppText.named("privacy_zones_unnamed", AppText.whole(2)), map.circles[1].label)
    }

    @Test
    fun aFramesCentreProjectsToTheMiddle() {
        val frame = MapFrame(40.0, -105.0, 12.0)
        val middle = frame.project(io.github.solcott.activitytracker.location.GeoPoint(40.0, -105.0), 300.0, 200.0)
        assertEquals(150.0, middle.x, 1e-6)
        assertEquals(100.0, middle.y, 1e-6)
    }
}
