package io.github.solcott.activitytracker.location

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import org.maplibre.spatialk.geojson.Position
import org.maplibre.spatialk.polyline.PolylineEncoding
import org.maplibre.spatialk.turf.transformation.circle
import org.maplibre.spatialk.units.extensions.meters

@Suppress("TooManyFunctions") // Distances, simplification and the polyline format, each with its helpers.
object TrackMath {
    /** The Earth's mean radius in meters, the one every distance and projection in the app and the servers uses. */
    const val EARTH_RADIUS_M = 6_371_000.0

    private const val DEGREES_PER_HALF_TURN = 180.0

    // Google encoded polyline format: 5 decimal digits, 5-bit chunks offset by '?' (63), 0x20 = "more chunks follow".
    private const val POLYLINE_PRECISION = 5
    private const val CONTINUATION_BIT = 0x20
    private const val ASCII_OFFSET = 63
    private const val MAX_CHUNK = 0x3f

    fun distanceMeters(a: LocationSample, b: LocationSample): Double = distanceMeters(a.latitude, a.longitude, b.latitude, b.longitude)

    fun distanceMeters(latA: Double, lonA: Double, latB: Double, lonB: Double): Double {
        val dLat = (latB - latA).toRadians()
        val dLon = (lonB - lonA).toRadians()
        val h = sin(dLat / 2).pow(2) + cos(latA.toRadians()) * cos(latB.toRadians()) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_M * asin(sqrt(h))
    }

    /**
     * Ramer–Douglas–Peucker simplification with a tolerance in meters (equirectangular projection, fine at activity scale). Keeps feed
     * polylines small enough for a record.
     */
    fun simplify(
        points: List<LocationSample>,
        toleranceMeters: Double = 5.0,
    ): List<LocationSample> {
        if (points.size <= 2) return points
        val keep =
            BooleanArray(points.size).also {
                it[0] = true
                it[points.lastIndex] = true
            }
        // Each point's longitude in radians and northing in meters, converted once: the loop below reads them for every point
        // of every split, which on a long winding track is hundreds of millions of times.
        val longitudes = DoubleArray(points.size) { points[it].longitude.toRadians() }
        val northings = DoubleArray(points.size) { points[it].latitude.toRadians() * EARTH_RADIUS_M }
        val stack = ArrayDeque<Pair<Int, Int>>().apply { add(0 to points.lastIndex) }
        while (stack.isNotEmpty()) {
            val (start, end) = stack.removeLast()
            val chord = Chord(longitudes, northings, start, end, cos(points[start].latitude.toRadians()))
            var maxDist = 0.0
            var index = -1
            for (i in start + 1 until end) {
                val d = chord.distanceMeters(i)
                if (d > maxDist) {
                    maxDist = d
                    index = i
                }
            }
            if (index >= 0 && maxDist > toleranceMeters) {
                keep[index] = true
                stack.add(start to index)
                stack.add(index to end)
            }
        }
        return points.filterIndexed { i, _ -> keep[i] }
    }

    /**
     * [pieces] each [simplify]d at one tolerance, starting at [toleranceMeters] and doubling until [encode] of the result is at most
     * [maxChars] long: as fine as a record's limit allows, and never more than twice as coarse as it needs to be. Stops at the pieces' ends
     * when even they don't fit.
     */
    fun simplifyToFit(
        pieces: List<List<LocationSample>>,
        toleranceMeters: Double,
        maxChars: Int,
        encode: (List<List<LocationSample>>) -> String,
    ): List<List<LocationSample>> = simplifyToFit(pieces, toleranceMeters) { encode(it).length <= maxChars }

    /**
     * [pieces] each [simplify]d at one tolerance, starting at [toleranceMeters] and doubling until [fits] accepts the result. Stops at the
     * pieces' ends when even they don't fit, so the caller checks [fits] again if it must.
     */
    fun simplifyToFit(
        pieces: List<List<LocationSample>>,
        toleranceMeters: Double,
        fits: (List<List<LocationSample>>) -> Boolean,
    ): List<List<LocationSample>> {
        var tolerance = toleranceMeters
        while (true) {
            val simplified = pieces.map { simplify(it, tolerance) }
            if (fits(simplified) || simplified.all { it.size <= 2 }) return simplified
            tolerance *= 2
        }
    }

    /**
     * The line from point [start] to point [end], projected equirectangularly at [start]'s latitude (its cosine is [eastingScale]), and
     * what [distanceMeters] needs of it worked out once for all the points between them.
     */
    private class Chord(
        private val longitudes: DoubleArray,
        private val northings: DoubleArray,
        start: Int,
        end: Int,
        private val eastingScale: Double,
    ) {
        private val startX = easting(start)
        private val startY = northings[start]
        private val dx = easting(end) - startX
        private val dy = northings[end] - startY
        private val length = sqrt(dx * dx + dy * dy)
        private val endXStartY = easting(end) * startY
        private val endYStartX = northings[end] * startX

        private fun easting(i: Int) = longitudes[i] * eastingScale * EARTH_RADIUS_M

        /** How far point [i] is from the line, or from [start] when the line has no length. */
        fun distanceMeters(i: Int): Double {
            val x = easting(i)
            val y = northings[i]
            if (length == 0.0) return sqrt((x - startX).pow(2) + (y - startY).pow(2))
            return abs(dy * x - dx * y + endXStartY - endYStartX) / length
        }
    }

    /** Google encoded polyline, precision 5. */
    fun encodePolyline(points: List<LocationSample>): String =
        PolylineEncoding.encode(points.map { Position(longitude = it.longitude, latitude = it.latitude) }, POLYLINE_PRECISION)

    /** Google encoded polyline of [points], precision 5, as routes are served. */
    fun encodePoints(points: List<GeoPoint>): String = encodePolyline(points, POLYLINE_PRECISION)

    /** [encoded]'s points at precision 5; throws on a malformed one, which [decodePolylineOrNull] answers with null. */
    fun decodePolyline(encoded: String): List<GeoPoint> = checkNotNull(decodePolylineOrNull(encoded)) { "malformed polyline" }

    /**
     * [encoded]'s points at precision 5, or null when it's malformed (cut off mid-value, or a character outside the format): for polylines
     * from records, which are untrusted.
     */
    fun decodePolylineOrNull(encoded: String): List<GeoPoint>? = decodePolyline(encoded, POLYLINE_PRECISION)

    /** An encoded polyline of [points] at [precision] decimal places (5, or 6 for segment lines). */
    internal fun encodePolyline(points: List<GeoPoint>, precision: Int): String =
        PolylineEncoding.encode(points.map { Position(longitude = it.lng, latitude = it.lat) }, precision)

    /** [encoded]'s points at [precision], or null when it's malformed: cut off mid-value, or with a character outside the format. */
    internal fun decodePolyline(encoded: String, precision: Int): List<GeoPoint>? {
        // The library only notices a value cut off at the end; a character outside the format would decode as a wrong value.
        if (!wellFormed(encoded)) return null
        return PolylineEncoding.decodeOrNull(encoded, precision)?.map { GeoPoint(it.latitude, it.longitude) }
    }

    /** Every character is a chunk of the format, and the chunks end a whole number of lat/lon pairs. */
    private fun wellFormed(encoded: String): Boolean {
        val chunks = encoded.map { it.code - ASCII_OFFSET }
        return chunks.all { it in 0..MAX_CHUNK } &&
            (chunks.isEmpty() || chunks.last() < CONTINUATION_BIT) &&
            chunks.count { it < CONTINUATION_BIT } % 2 == 0
    }

    /**
     * A circle of [radiusMeters] on the ground around [center] as [steps] points (four or more), the first repeated last so a line through
     * them closes: turf's circle, for the small circles maps draw (a privacy zone, a dive site). A circle of no radius is its center.
     */
    fun circleRing(center: GeoPoint, radiusMeters: Double, steps: Int): List<GeoPoint> {
        if (radiusMeters <= 0) return List(steps + 1) { center }
        // Turf's ring repeats its closing point once more; keep one copy.
        return circle(Position(longitude = center.lng, latitude = center.lat), radiusMeters.meters, steps)
            .coordinates
            .single()
            .take(steps + 1)
            .map { GeoPoint(it.latitude, it.longitude) }
    }

    private fun Double.toRadians() = this * kotlin.math.PI / DEGREES_PER_HALF_TURN
}
