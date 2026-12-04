package io.github.solcott.activitytracker.location

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.test.Test
import kotlin.test.assertEquals

class DegreeGridTest {
    @Test
    fun aCellsCornerIsWhereItStarts() {
        val grid = DegreeGrid(20)
        for (point in listOf(GeoPoint(40.52, -111.83), GeoPoint(-33.91, 18.42), GeoPoint(-0.01, -0.01))) {
            val corner = grid.cornerOf(grid.cellOf(point.lat, point.lng))
            assertEquals(GeoPoint(floor(point.lat * 20) / 20, floor(point.lng * 20) / 20), corner)
        }
    }

    @Test
    fun wrappingCellsCrossTheAntimeridian() {
        val wrapping = DegreeGrid(20, wrapsLongitude = true)
        val corners = wrapping.cellsOf(GeoPoint(-17.8, 179.995), margin = 1_000.0).map { wrapping.cornerOf(it).lng }.toSet()
        assertEquals(setOf(179.95, -180.0), corners)
        val plain = DegreeGrid(20)
        assertEquals(setOf(179.95, 180.0), plain.cellsOf(GeoPoint(-17.8, 179.995), margin = 1_000.0).map { plain.cornerOf(it).lng }.toSet())
    }

    @Test
    fun segmentCellsAreUnchanged() {
        val point = GeoPoint(40.5495, -111.8005)
        // The three-index neighbourhood the AppView's stored cells were made with.
        val index = { d: Double -> floor(d * 100).toLong() }
        val d = 30.0 / 111_320.0
        val dLng = 30.0 / (111_320.0 * cos(point.lat * PI / 180))
        val expected = buildSet {
            for (la in setOf(index(point.lat - d), index(point.lat), index(point.lat + d))) {
                for (ln in setOf(index(point.lng - dLng), index(point.lng), index(point.lng + dLng))) add(la * 100_000 + ln)
            }
        }
        assertEquals(expected, SegmentCells.cellsOf(point))
    }
}
