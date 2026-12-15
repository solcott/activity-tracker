package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.lexicon.decodeOrNull
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.boxOf
import io.github.solcott.activitytracker.location.toE7
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import org.locationtech.jts.algorithm.RayCrossingCounter
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Location

/**
 * A closure feature's shape (sites/crags): polygon rings of `[lng, lat]` in degrees, read even-odd so holes stay open, or a point, which
 * closes what lies within a radius of it. Stored as its JSON in `site_closure_features.geometry`.
 */
@Serializable
internal data class ClosureShape(val rings: List<List<List<Double>>> = emptyList(), val point: List<Double>? = null) {
    /**
     * Whether [p] lies inside the rings, read even-odd (inside an odd number of them, so a hole stays open) or on one's edge, or within
     * [radius] metres of the point.
     */
    fun holds(p: GeoPoint, radius: Double): Boolean {
        point?.let {
            return SegmentGeometry.distanceMeters(GeoPoint(it[1], it[0]), p) <= radius
        }
        val at = Coordinate(p.lng, p.lat)
        val locations = rings.map { RayCrossingCounter.locatePointInRing(at, closed(it)) }
        return Location.BOUNDARY in locations || locations.count { it == Location.INTERIOR } % 2 == 1
    }

    /**
     * The box, in 1e-7 degrees, that holds every site this shape may close. A point's reach across the antimeridian takes in every
     * longitude, since a stored box can't wrap; [holds] still decides.
     */
    fun box(radius: Double): ClosureBox {
        val positions = point?.let { listOf(it) } ?: rings.flatten()
        val extent = boxOf(positions.map { GeoPoint(it[1], it[0]) })
        val box = if (point != null) extent.widenedBy(radius) else extent
        val (west, east) = if (box.crossesAntimeridian) -MAX_LNG to MAX_LNG else box.west to box.east
        return ClosureBox(box.south.toE7(), west.toE7(), box.north.toE7(), east.toE7())
    }

    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        private const val MIN_RING = 4
        private val json = Json { ignoreUnknownKeys = true }

        private const val MAX_LNG = 180.0
        private const val MAX_LAT = 90.0

        fun decode(text: String): ClosureShape? = json.decodeOrNull(serializer(), text)

        /** An ArcGIS JSON geometry in WGS 84 as a shape: a polygon's `rings` or a point's `x` and `y`; null for anything else or none. */
        fun ofEsri(geometry: JsonObject?): ClosureShape? = geometry?.let { pointOf(it) ?: ringsOf(it) }

        private fun pointOf(geometry: JsonObject): ClosureShape? {
            val x = (geometry["x"] as? JsonPrimitive)?.doubleOrNull
            val y = (geometry["y"] as? JsonPrimitive)?.doubleOrNull
            return if (x != null && y != null && valid(x, y)) ClosureShape(point = listOf(x, y)) else null
        }

        private fun ringsOf(geometry: JsonObject): ClosureShape? {
            val rings =
                (geometry["rings"] as? JsonArray)?.mapNotNull { ring ->
                    (ring as? JsonArray)
                        ?.mapNotNull { position ->
                            val pair = (position as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.doubleOrNull }
                            pair?.takeIf { it.size >= 2 && valid(it[0], it[1]) }?.take(2)
                        }
                        ?.takeIf { it.size >= MIN_RING }
                }
            return rings?.takeIf { it.isNotEmpty() }?.let { ClosureShape(rings = it) }
        }

        private fun valid(lng: Double, lat: Double) = lng in -MAX_LNG..MAX_LNG && lat in -MAX_LAT..MAX_LAT
    }
}

/** [ring]'s positions as JTS coordinates, its first repeated at the end when the ring doesn't close itself. */
private fun closed(ring: List<List<Double>>): Array<Coordinate> {
    val coordinates = ring.map { Coordinate(it[0], it[1]) }
    return (if (coordinates.first().equals2D(coordinates.last())) coordinates else coordinates + coordinates.first()).toTypedArray()
}

/** A closure feature's box in 1e-7 degrees: [south], [west], [north] and [east]. */
internal data class ClosureBox(val south: Int, val west: Int, val north: Int, val east: Int)
