package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.TrackMath
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import org.locationtech.jts.geom.Envelope

/**
 * Boxes in degrees (x longitude, y latitude) that hold every point within some metres of a point or box, by both of
 * [io.github.solcott.activitytracker.location.SegmentGeometry]'s metrics: the haversine distance and the equirectangular one about the
 * point measured from. The spatial indexes query them as a prefilter, so they err wide: the exact distance test always follows.
 */
internal object NearBox {
    /** The box holding every point within [meters] of [point]. */
    fun around(point: GeoPoint, meters: Double): Envelope = expand(Envelope(point.lng, point.lng, point.lat, point.lat), meters)

    /** [box] widened to hold every point within [meters] of a point in it. */
    fun expand(box: Envelope, meters: Double): Envelope {
        val angle = meters / TrackMath.EARTH_RADIUS_M
        val dLat = angle * SLACK
        val cosMax = cos(min(HALF_PI, max(abs(box.minY), abs(box.maxY)) * RADIANS + dLat))
        val ratio = sin(angle / 2) / cosMax
        // Haversine: sin(dλ/2) ≤ sin(θ/2)/cos φ for both points' φ; equirectangular about a point: dλ ≤ θ/cos φ.
        val dLng = if (cosMax <= MIN_COS || ratio >= 1.0) FULL_TURN else max(2 * asin(ratio), angle / cosMax) * SLACK
        return Envelope(box).apply { expandBy(dLng / RADIANS + EPSILON_DEGREES, dLat / RADIANS + EPSILON_DEGREES) }
    }

    private const val HALF_PI = PI / 2
    private const val RADIANS = PI / 180.0

    /** A box this near a pole spans every longitude. */
    private const val MIN_COS = 1e-9
    private const val FULL_TURN = 2 * PI

    /** Widening for rounding, relative and absolute: far below any distance the importer tests. */
    private const val SLACK = 1.000_001
    private const val EPSILON_DEGREES = 1e-9
}
