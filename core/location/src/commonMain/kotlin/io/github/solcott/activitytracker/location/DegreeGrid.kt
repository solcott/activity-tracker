package io.github.solcott.activitytracker.location

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor

/**
 * A grid of cells [cellsPerDegree] to a degree each way, each packed into one `Long` as `latCell * 100_000 + lngCell`: the AppView's
 * segment cells ([SegmentCells]) and the tiles Record loads live segments by. With [wrapsLongitude], cells past ±180° are the ones across
 * the antimeridian, so every cell names a box that exists; without it they run on past it, as the cells the AppView has stored do.
 */
class DegreeGrid(val cellsPerDegree: Int, private val wrapsLongitude: Boolean = false) {
    fun cellOf(lat: Double, lng: Double): Long = pack(index(lat), wrap(index(lng)))

    /** The cell of [point] and of each neighbour within [margin] meters of it. */
    fun cellsOf(point: GeoPoint, margin: Double): Set<Long> {
        val dLat = margin / METERS_PER_DEGREE
        val dLng = margin / (METERS_PER_DEGREE * cos(point.lat * PI / DEGREES_PER_HALF_TURN).coerceAtLeast(MIN_COS))
        val lats = index(point.lat - dLat)..index(point.lat + dLat)
        val lngs = index(point.lng - dLng)..index(point.lng + dLng)
        return buildSet { for (la in lats) for (ln in lngs) add(pack(la, wrap(ln))) }
    }

    /** Every cell a box in degrees covers. */
    fun cellsIn(minLat: Double, minLng: Double, maxLat: Double, maxLng: Double): List<Long> = buildList {
        for (la in index(minLat)..index(maxLat)) for (ln in index(minLng)..index(maxLng)) add(pack(la, wrap(ln)))
    }

    /** The south-west corner of [cell], in degrees; the cell runs [cellsPerDegree]'s inverse north and east of it. */
    fun cornerOf(cell: Long): GeoPoint {
        val la = (cell + LAT_FACTOR / 2).floorDiv(LAT_FACTOR)
        val ln = cell - la * LAT_FACTOR
        return GeoPoint(la.toDouble() / cellsPerDegree, ln.toDouble() / cellsPerDegree)
    }

    private fun index(degrees: Double): Long = floor(degrees * cellsPerDegree).toLong()

    private fun wrap(lngCell: Long): Long {
        if (!wrapsLongitude) return lngCell
        val turn = FULL_TURN_DEGREES * cellsPerDegree
        return (lngCell + turn / 2).mod(turn) - turn / 2
    }

    private fun pack(latCell: Long, lngCell: Long): Long = latCell * LAT_FACTOR + lngCell

    private companion object {
        const val LAT_FACTOR = 100_000L
        const val METERS_PER_DEGREE = 111_320.0
        const val DEGREES_PER_HALF_TURN = 180.0
        const val FULL_TURN_DEGREES = 360L

        /** Near the poles a degree of longitude is taken as no shorter than this share of one at the equator. */
        const val MIN_COS = 0.01
    }
}
