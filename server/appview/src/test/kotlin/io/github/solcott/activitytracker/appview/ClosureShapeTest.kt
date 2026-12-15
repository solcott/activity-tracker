package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.segments.ClosureShape
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.toE7
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A closure feature's shape (sites/crags): rings read even-odd, a point's radius, and the box a stored feature is found by. */
class ClosureShapeTest {
    private fun square(west: Double, south: Double, east: Double, north: Double) =
        listOf(listOf(west, south), listOf(east, south), listOf(east, north), listOf(west, north), listOf(west, south))

    private val withHole = ClosureShape(rings = listOf(square(0.0, 0.0, 10.0, 10.0), square(4.0, 4.0, 6.0, 6.0)))

    @Test
    fun aRingHoldsWhatLiesInsideItAndAHoleStaysOpen() {
        assertTrue(withHole.holds(GeoPoint(2.0, 2.0), 0.0))
        assertFalse(withHole.holds(GeoPoint(5.0, 5.0), 0.0), "in the hole")
        assertFalse(withHole.holds(GeoPoint(11.0, 5.0), 0.0))
        assertTrue(withHole.holds(GeoPoint(0.0, 5.0), 0.0), "on the outer ring's edge")
    }

    @Test
    fun anUnclosedRingIsClosed() {
        val open = ClosureShape(rings = listOf(square(0.0, 0.0, 10.0, 10.0).dropLast(1)))
        assertTrue(open.holds(GeoPoint(5.0, 5.0), 0.0))
        assertFalse(open.holds(GeoPoint(5.0, 11.0), 0.0))
    }

    @Test
    fun aPointHoldsWhatLiesWithinItsRadius() {
        val point = ClosureShape(point = listOf(-111.0, 40.0))
        assertTrue(point.holds(GeoPoint(40.001, -111.0), 200.0))
        assertFalse(point.holds(GeoPoint(40.01, -111.0), 200.0))
    }

    @Test
    fun aRingsBoxIsItsExtent() {
        val box = withHole.box(500.0)
        assertEquals(0, box.south)
        assertEquals(0, box.west)
        assertEquals(10.0.toE7(), box.north)
        assertEquals(10.0.toE7(), box.east)
    }

    @Test
    fun aPointsBoxAcrossTheAntimeridianTakesEveryLongitude() {
        val box = ClosureShape(point = listOf(179.999, -16.5)).box(1_000.0)
        assertEquals((-180.0).toE7(), box.west)
        assertEquals(180.0.toE7(), box.east)
        assertTrue(box.south < (-16.5).toE7() && box.north > (-16.5).toE7())
        val near = ClosureShape(point = listOf(-111.0, 40.0)).box(1_000.0)
        assertTrue(near.west < (-111.0).toE7() && near.east > (-111.0).toE7() && near.east < (-110.9).toE7())
    }

    @Test
    fun storedJsonThatNoLongerDecodesIsNone() {
        assertNull(ClosureShape.decode("not json"))
        assertEquals(withHole, ClosureShape.decode(withHole.encode()))
    }
}
