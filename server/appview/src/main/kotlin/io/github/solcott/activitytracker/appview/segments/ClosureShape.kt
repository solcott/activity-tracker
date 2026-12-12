package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

/**
 * A closure feature's shape (sites/crags): polygon rings of `[lng, lat]` in degrees, read even-odd so holes stay open, or a point, which
 * closes what lies within a radius of it. Stored as its JSON in `site_closure_features.geometry`.
 */
@Serializable
internal data class ClosureShape(val rings: List<List<List<Double>>> = emptyList(), val point: List<Double>? = null) {
    /** Whether [p] lies inside the rings, or within [radius] metres of the point. */
    fun holds(p: GeoPoint, radius: Double): Boolean {
        point?.let {
            return SegmentGeometry.distanceMeters(GeoPoint(it[1], it[0]), p) <= radius
        }
        var inside = false
        for (ring in rings) {
            for (i in ring.indices) {
                val a = ring[i]
                val b = ring[(i + ring.size - 1) % ring.size]
                if ((a[1] > p.lat) != (b[1] > p.lat) && p.lng < (b[0] - a[0]) * (p.lat - a[1]) / (b[1] - a[1]) + a[0]) inside = !inside
            }
        }
        return inside
    }

    /** The box, as south, west, north and east in 1e-7 degrees, that holds every site this shape may close. */
    fun box(radius: Double): IntArray {
        val positions = point?.let { listOf(it) } ?: rings.flatten()
        val lats = positions.map { it[1] }
        val lngs = positions.map { it[0] }
        val dLat = if (point != null) radius / METERS_PER_DEGREE else 0.0
        val dLng = if (point != null) radius / (METERS_PER_DEGREE * cos(Math.toRadians(lats.first()))) else 0.0
        return intArrayOf(e7(lats.min() - dLat), e7(lngs.min() - dLng), e7(lats.max() + dLat), e7(lngs.max() + dLng))
    }

    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        private const val METERS_PER_DEGREE = 111_320.0
        private const val MIN_RING = 4
        private val json = Json { ignoreUnknownKeys = true }

        private fun e7(degrees: Double) = (degrees * 1e7).roundToInt()

        fun decode(text: String): ClosureShape? = runCatching { json.decodeFromString(serializer(), text) }.getOrNull()

        /** An ArcGIS JSON geometry in WGS 84 as a shape: a polygon's `rings` or a point's `x` and `y`; null for anything else or none. */
        fun ofEsri(geometry: JsonObject?): ClosureShape? {
            if (geometry == null) return null
            val x = (geometry["x"] as? JsonPrimitive)?.doubleOrNull
            val y = (geometry["y"] as? JsonPrimitive)?.doubleOrNull
            if (x != null && y != null) return ClosureShape(point = listOf(x, y)).takeIf { valid(x, y) }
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

        private fun valid(lng: Double, lat: Double) = lng in -180.0..180.0 && lat in -90.0..90.0
    }
}
