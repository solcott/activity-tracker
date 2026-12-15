package io.github.solcott.activitytracker.location

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/**
 * A box in degrees, from [south] to [north] and from [west] east to [east]. Longitudes lie in -180..180; a box that crosses the
 * antimeridian has its [west] east of its [east] ([crossesAntimeridian]), and [parts] splits it into the two boxes either side of it, which
 * is what a query over stored positions takes.
 */
data class GeoBox(val south: Double, val west: Double, val north: Double, val east: Double) {
    /** Whether the box runs east across ±180°. */
    val crossesAntimeridian: Boolean
        get() = west > east

    /** The box as one or two boxes that don't cross ±180°, each with [west] no further east than [east]. */
    fun parts(): List<GeoBox> = if (crossesAntimeridian) listOf(copy(east = MAX_LNG), copy(west = -MAX_LNG)) else listOf(this)

    /** Whether [point] lies in the box, edges included. */
    operator fun contains(point: GeoPoint): Boolean =
        point.lat in south..north && if (crossesAntimeridian) point.lng >= west || point.lng <= east else point.lng in west..east

    /**
     * This box widened by [metres] each way: north and south by a degree of latitude's length, stopping at the poles, and east and west by
     * a degree of longitude's at the widened box's furthest latitude, so every point within [metres] of the box lies in it. Wider than the
     * globe, or past a pole, it runs all the way round.
     */
    fun widenedBy(metres: Double): GeoBox {
        val dLat = metres / METRES_PER_DEGREE
        val south = (south - dLat).coerceAtLeast(-MAX_LAT)
        val north = (north + dLat).coerceAtMost(MAX_LAT)
        val furthest = maxOf(abs(south), abs(north))
        val dLng = metres / (METRES_PER_DEGREE * cos(furthest * PI / HALF_TURN).coerceAtLeast(MIN_COS))
        val span = (if (crossesAntimeridian) east + FULL_TURN - west else east - west) + 2 * dLng
        if (span >= FULL_TURN || furthest >= MAX_LAT) return GeoBox(south, -MAX_LNG, north, MAX_LNG)
        return GeoBox(south, wrap(west - dLng), north, wrap(east + dLng))
    }

    private companion object {
        const val METRES_PER_DEGREE = 111_320.0
        const val HALF_TURN = 180.0
        const val FULL_TURN = 360.0
        const val MAX_LAT = 90.0
        const val MAX_LNG = 180.0

        /** Near the poles a degree of longitude is taken as no shorter than this share of one at the equator. */
        const val MIN_COS = 0.01

        /** [lng] brought into -180..180. */
        fun wrap(lng: Double): Double =
            when {
                lng > MAX_LNG -> lng - FULL_TURN
                lng < -MAX_LNG -> lng + FULL_TURN
                else -> lng
            }
    }
}

/** The box reaching [metres] each way of [lat] and [lng] in degrees ([GeoBox.widenedBy]). */
fun boxAround(lat: Double, lng: Double, metres: Double): GeoBox = GeoBox(lat, lng, lat, lng).widenedBy(metres)

/** The smallest box holding [points], which must not be empty; it never crosses the antimeridian. */
fun boxOf(points: Iterable<GeoPoint>): GeoBox =
    GeoBox(points.minOf { it.lat }, points.minOf { it.lng }, points.maxOf { it.lat }, points.maxOf { it.lng })
