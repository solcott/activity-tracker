package io.github.solcott.activitytracker.traildatasets

import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.Polygon

/**
 * GeoJSON polygons to and from JTS (clubs/organization-accounts), shared by the segment importer, which reads and writes jurisdiction
 * boundaries, and the AppView, which reads them back, so both read a boundary alike. Only `Polygon` and `MultiPolygon` are read; positions
 * are `[lng, lat]` in degrees. Validity is left to the caller.
 */
object GeoJsonPolygons {
    private val FACTORY = GeometryFactory()

    /** Positions written to 6 decimals, about 0.1 m. */
    const val DECIMALS = 6

    /**
     * The polygons of [geoJson], a bare `Polygon` or `MultiPolygon` or a `Feature` holding one, or null when it is neither or is malformed
     * (a ring under 4 positions or not closed, a position without two numbers).
     */
    fun read(geoJson: String): Geometry? = runCatching {
        val root = Json.parseToJsonElement(geoJson).jsonObject
        if (root.type == "Feature") root.getValue("geometry").jsonObject else root
    }
        .getOrNull()
        ?.let(::read)

    /**
     * The polygons of [geometry], a GeoJSON geometry object: a `Polygon`, or a `MultiPolygon`, or null for any other or a malformed one.
     */
    fun read(geometry: JsonObject): Geometry? = runCatching {
        val coordinates = geometry.getValue("coordinates").jsonArray
        when (geometry.type) {
            "Polygon" -> polygon(coordinates)
            "MultiPolygon" -> FACTORY.createMultiPolygon(coordinates.map { polygon(it.jsonArray) }.toTypedArray())
            else -> null
        }
    }
        .getOrNull()

    /** [shape]'s non-empty polygons as GeoJSON, positions to [DECIMALS] decimals: a `Polygon` for one, a `MultiPolygon` for several. */
    fun write(shape: Geometry): String {
        val polygons = (0 until shape.numGeometries).map { shape.getGeometryN(it) }.filterIsInstance<Polygon>().filter { !it.isEmpty }
        fun ring(coordinates: Array<Coordinate>) = coordinates.joinToString(",", "[", "]") { "[${number(it.x)},${number(it.y)}]" }
        fun rings(p: Polygon) =
            (listOf(ring(p.exteriorRing.coordinates)) + (0 until p.numInteriorRing).map { ring(p.getInteriorRingN(it).coordinates) })
                .joinToString(",", "[", "]")
        return if (polygons.size == 1) """{"type":"Polygon","coordinates":${rings(polygons.single())}}"""
        else """{"type":"MultiPolygon","coordinates":${polygons.joinToString(",", "[", "]") { rings(it) }}}"""
    }

    private val JsonObject.type: String?
        get() = get("type")?.jsonPrimitive?.contentOrNull

    private fun polygon(rings: JsonArray): Polygon {
        val linear = rings.map { ring ->
            val coordinates =
                ring.jsonArray.map { p -> p.jsonArray.let { Coordinate(it[0].jsonPrimitive.double, it[1].jsonPrimitive.double) } }
            // JTS takes a closed ring of 3 positions; GeoJSON's (RFC 7946 3.1.6) needs 4.
            require(coordinates.size >= MIN_RING_POSITIONS) { "A ring needs at least $MIN_RING_POSITIONS positions" }
            FACTORY.createLinearRing(coordinates.toTypedArray())
        }
        return FACTORY.createPolygon(linear.first(), linear.drop(1).toTypedArray())
    }

    private const val MIN_RING_POSITIONS = 4

    private fun number(value: Double): String = "%.${DECIMALS}f".format(Locale.ROOT, value).trimEnd('0').trimEnd('.')
}
