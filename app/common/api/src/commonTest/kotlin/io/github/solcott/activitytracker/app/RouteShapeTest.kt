package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.math.PI
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Where a segment's line lands on a starred row's tile (segments/segment-favorites). */
class RouteShapeTest {
    private fun shape(vararg points: GeoPoint) =
        RouteShape.ofSegment(SegmentGeometry.encodePolyline(points.toList()), width = 88.0, height = 88.0, pad = 8.0)

    @Test
    fun aSegmentsLineKeepsItsProportionsNorthUp() {
        // Far enough north that longitudes shrink a lot: read at the wrong precision the latitude, and so the shrinking, would be wrong.
        val lat = 60.0
        val shape = assertNotNull(shape(GeoPoint(lat, 10.0), GeoPoint(lat + 0.01, 10.0), GeoPoint(lat + 0.01, 10.01)))
        val points = shape.pieces.single().points
        val width = points.maxOf { it.x } - points.minOf { it.x }
        val height = points.maxOf { it.y } - points.minOf { it.y }
        assertEquals(cos(lat * PI / 180), width / height, 0.02)
        assertEquals(72.0, height, 0.5)
        assertTrue(points.first().y > points.last().y, "north is up")
        assertTrue(points.first().x < points.last().x, "east is right")
        assertEquals(88.0, points.minOf { it.x } + points.maxOf { it.x }, 0.5, "centred across")
    }

    @Test
    fun aSegmentHasNoMarkersOrBreaks() {
        val shape = assertNotNull(shape(GeoPoint(40.0, -105.0), GeoPoint(40.01, -105.01)))
        assertNull(shape.start)
        assertNull(shape.end)
        assertTrue(shape.breaks.isEmpty())
    }

    @Test
    fun aLineThatCantBeReadHasNoShape() {
        assertNull(RouteShape.ofSegment("", 88.0, 88.0, 8.0))
        assertNull(RouteShape.ofSegment("_", 88.0, 88.0, 8.0))
        assertNull(shape(GeoPoint(40.0, -105.0)))
    }
}
