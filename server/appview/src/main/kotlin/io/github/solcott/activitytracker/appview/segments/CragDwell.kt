package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.TimedPoint
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * The dwell rule (sites/crags, `VisitRule.DWELL`): which crags lie near a track, and which one its time picks. Pure, so the matcher and its
 * tests share it.
 */
internal object CragDwell {
    /** The least time, in seconds, inside a crag's radius that gives a visit; a track shorter than this in all falls back to its start. */
    const val FLOOR_S = 600.0

    /** How near a crag's centre comes to a track, in metres, to be listed for it or to be picked for it. */
    const val NEAR_M = 2000.0

    /** The most crags listed near one track. */
    const val MAX_NEAR = 50

    private const val METERS_PER_DEGREE = 111_320.0

    /** A live crag: its [uri], centre and radius in metres, and [order], which breaks a tie in distance as the matcher's other rules do. */
    class Crag(val uri: String, val centre: GeoPoint, val radius: Double, val order: Long = 0)

    /** A crag near a track: its [crag], and whole metres from its centre to the nearest point of the track. */
    class Near(val crag: Crag, val distance: Int)

    /** The crags near a track, nearest first, and the one its time picks, if any. */
    class Placement(val near: List<Near>, val chosen: Crag?)

    /** The box around [pieces], widened by [NEAR_M], as south, west, north and east in degrees; null for a track with no positions. */
    fun searchBox(pieces: List<List<TimedPoint>>): DoubleArray? {
        val points = pieces.flatten()
        if (points.isEmpty()) return null
        val south = points.minOf { it.lat }
        val north = points.maxOf { it.lat }
        val dLat = NEAR_M / METERS_PER_DEGREE
        val widest = maxOf(kotlin.math.abs(south - dLat), kotlin.math.abs(north + dLat)).coerceAtMost(MAX_LAT)
        val dLng = NEAR_M / (METERS_PER_DEGREE * cos(Math.toRadians(widest)))
        return doubleArrayOf(south - dLat, points.minOf { it.lng } - dLng, north + dLat, points.maxOf { it.lng } + dLng)
    }

    /** Where [pieces] place among [crags]: those within [NEAR_M], and the rule's choice. */
    fun place(pieces: List<List<TimedPoint>>, crags: List<Crag>): Placement {
        val lines = pieces.filter { it.isNotEmpty() }.map { piece -> piece.map { GeoPoint(it.lat, it.lng) } }
        if (lines.isEmpty()) return Placement(emptyList(), null)
        val near =
            crags
                .map { crag -> crag to lines.minOf { SegmentGeometry.distanceToLineMeters(crag.centre, it) } }
                .filter { (_, distance) -> distance <= NEAR_M }
                .sortedWith(compareBy({ it.second }, { it.first.order }, { it.first.uri }))
                .take(MAX_NEAR)
        val distances = near.associate { (crag, distance) -> crag.uri to distance }
        val nearer = compareBy<Crag>({ distances.getValue(it.uri) }, { it.order }, { it.uri })
        val points = pieces.flatten()
        val duration = points.maxOf { it.t } - points.minOf { it.t }
        val candidates = near.map { it.first }
        val chosen =
            if (duration < FLOOR_S) {
                val start = lines.first().first()
                candidates
                    .filter { SegmentGeometry.distanceMeters(it.centre, start) <= it.radius }
                    .minWithOrNull(compareBy({ SegmentGeometry.distanceMeters(it.centre, start) }, { it.order }, { it.uri }))
            } else {
                candidates
                    .map { it to dwellSeconds(pieces, it) }
                    .filter { (_, dwell) -> dwell >= FLOOR_S }
                    .sortedWith(compareByDescending<Pair<Crag, Double>> { it.second }.thenBy(nearer) { it.first })
                    .firstOrNull()
                    ?.first
            }
        return Placement(near.map { (crag, distance) -> Near(crag, distance.roundToInt()) }, chosen)
    }

    /** The seconds [pieces] spent inside [crag]'s radius: the time between consecutive positions of a piece both inside it. */
    fun dwellSeconds(pieces: List<List<TimedPoint>>, crag: Crag): Double = pieces.sumOf { piece ->
        piece
            .map { it to (SegmentGeometry.distanceMeters(crag.centre, GeoPoint(it.lat, it.lng)) <= crag.radius) }
            .zipWithNext()
            .sumOf { (a, b) -> if (a.second && b.second) (b.first.t - a.first.t).coerceAtLeast(0.0) else 0.0 }
    }

    private const val MAX_LAT = 89.0
}
