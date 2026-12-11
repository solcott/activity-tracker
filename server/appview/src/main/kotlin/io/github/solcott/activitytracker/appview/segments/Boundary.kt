package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.location.GeoPoint
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.Polygon
import org.locationtech.jts.geom.prep.PreparedGeometry
import org.locationtech.jts.geom.prep.PreparedGeometryFactory

/**
 * A land manager's jurisdiction (clubs/organization-accounts): a polygon, or several, in degrees, from GeoJSON. A trail is within it when
 * its whole line is ([holds]), as a steward's box holds a trail's whole box.
 */
class Boundary private constructor(private val geometry: Geometry) {
    private val prepared: PreparedGeometry = PreparedGeometryFactory.prepare(geometry)

    /** Its bounding box in 1e-7 degrees, which the stored area columns hold for a quick first test. */
    val box: StewardBox
        get() {
            val envelope = geometry.envelopeInternal
            return StewardBox(
                minLat = (envelope.minY * E7).toInt(),
                minLng = (envelope.minX * E7).toInt(),
                maxLat = Math.ceil(envelope.maxY * E7).toInt(),
                maxLng = Math.ceil(envelope.maxX * E7).toInt(),
            )
        }

    /** Whether every point of [line] lies inside, edges included. One point is held when it lies inside. */
    fun holds(line: List<GeoPoint>): Boolean {
        if (line.isEmpty()) return false
        val coordinates = line.map { Coordinate(it.lng, it.lat) }.toTypedArray()
        val shape = if (coordinates.size == 1) FACTORY.createPoint(coordinates[0]) else FACTORY.createLineString(coordinates)
        return prepared.covers(shape)
    }

    /**
     * Its outer rings as an SVG path's `d`, fitted into [size] square units with north up (longitude scaled by the cosine of its middle
     * latitude), for the admin site's picker to draw with no map. Holes are left out: the outline is only for recognising the shape.
     */
    fun outline(size: Int): String {
        val envelope = geometry.envelopeInternal
        val xScale = Math.cos(Math.toRadians((envelope.minY + envelope.maxY) / 2))
        val width = envelope.width * xScale
        val scale = size / maxOf(width, envelope.height, MIN_SPAN)
        val xOffset = (size - width * scale) / 2
        val yOffset = (size - envelope.height * scale) / 2
        return (0 until geometry.numGeometries).joinToString(" ") { index ->
            val ring = (geometry.getGeometryN(index) as Polygon).exteriorRing.coordinates
            ring.joinToString(" ", postfix = " Z") { c ->
                val x = xOffset + (c.x - envelope.minX) * xScale * scale
                val y = yOffset + (envelope.maxY - c.y) * scale
                "${if (c === ring.first()) "M" else "L"}${"%.1f".format(java.util.Locale.ROOT, x)},${"%.1f".format(java.util.Locale.ROOT, y)}"
            }
        }
    }

    companion object {
        private const val E7 = 1e7
        private const val MIN_SPAN = 1e-9
        private val FACTORY = GeometryFactory()

        /**
         * A GeoJSON `Polygon` or `MultiPolygon` (a bare geometry, or a `Feature` holding one), or null when it is neither, has no ring of
         * at least 4 positions, or isn't valid.
         */
        fun of(geoJson: String): Boundary? = runCatching {
            val root = AtJson.parseToJsonElement(geoJson).jsonObject
            val shape = if (root.type == "Feature") root.getValue("geometry").jsonObject else root
            val coordinates = shape.getValue("coordinates").jsonArray
            val polygons =
                when (shape.type) {
                    "Polygon" -> listOf(polygon(coordinates))
                    "MultiPolygon" -> coordinates.map { polygon(it.jsonArray) }
                    else -> return null
                }
            val geometry = if (polygons.size == 1) polygons.single() else FACTORY.createMultiPolygon(polygons.toTypedArray())
            geometry.takeIf { it.isValid && !it.isEmpty }?.let(::Boundary)
        }
            .getOrNull()

        private val JsonObject.type: String?
            get() = get("type")?.jsonPrimitive?.content

        private fun polygon(rings: JsonArray): Polygon {
            val linear = rings.map { ring ->
                FACTORY.createLinearRing(
                    ring.jsonArray
                        .map { position -> position.jsonArray.let { Coordinate(it[0].jsonPrimitive.double, it[1].jsonPrimitive.double) } }
                        .toTypedArray(),
                )
            }
            return FACTORY.createPolygon(linear.first(), linear.drop(1).toTypedArray())
        }
    }
}
