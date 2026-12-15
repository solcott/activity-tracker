package io.github.solcott.activitytracker.location

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GeoBoxTest {
    @Test
    fun aBoxAroundAPointReachesItsMetresEachWay() {
        val box = boxAround(40.0, -111.0, 1_113.2)
        assertEquals(39.99, box.south, 1e-9)
        assertEquals(40.01, box.north, 1e-9)
        assertFalse(box.crossesAntimeridian)
        assertEquals(listOf(box), box.parts())
        // Its east edge lies the same distance east along its northern edge.
        val east = TrackMath.distanceMeters(40.01, -111.0, 40.01, box.east)
        assertEquals(1_113.2, east, 5.0)
    }

    @Test
    fun aBoxAcrossTheAntimeridianSplitsIntoBothSides() {
        val box = boxAround(-16.5, 179.99, 5_000.0)
        assertTrue(box.crossesAntimeridian)
        assertTrue(box.west in 179.9..180.0, "${box.west}")
        assertTrue(box.east in -180.0..-179.9, "${box.east}")
        val (west, east) = box.parts()
        assertEquals(GeoBox(box.south, box.west, box.north, 180.0), west)
        assertEquals(GeoBox(box.south, -180.0, box.north, box.east), east)
        assertTrue(GeoPoint(-16.5, -179.98) in box, "across the line, 3 km east")
        assertTrue(GeoPoint(-16.5, 179.97) in box)
        assertFalse(GeoPoint(-16.5, 0.0) in box)
        assertFalse(GeoPoint(-16.5, -179.0) in box)
    }

    @Test
    fun aBoxFromTheWestSideOfTheLineCrossesItToo() {
        val box = boxAround(65.0, -179.995, 2_000.0)
        assertTrue(box.crossesAntimeridian)
        assertTrue(GeoPoint(65.0, 179.99) in box)
    }

    @Test
    fun aBoxNearAPoleRunsAllTheWayRound() {
        val box = boxAround(89.99, 10.0, 5_000.0)
        assertEquals(90.0, box.north)
        assertEquals(-180.0, box.west)
        assertEquals(180.0, box.east)
        assertFalse(box.crossesAntimeridian)
    }

    @Test
    fun aBoxOfPointsIsTheirExtent() {
        val box = boxOf(listOf(GeoPoint(1.0, 2.0), GeoPoint(-1.0, 5.0), GeoPoint(0.5, 3.0)))
        assertEquals(GeoBox(-1.0, 2.0, 1.0, 5.0), box)
    }
}
