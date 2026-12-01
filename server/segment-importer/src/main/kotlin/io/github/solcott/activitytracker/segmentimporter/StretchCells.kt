package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentCells
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.TrackMath
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sqrt

/** A line's [points] and the [tag] its stretches carry. */
internal data class TaggedLine<T>(val tag: T, val points: List<GeoPoint>)

/** The stretch [a]→[b] of a line tagged [tag]. */
internal class Stretch<T>(val tag: T, val a: GeoPoint, val b: GeoPoint)

/**
 * The stretches of lines, each tagged with its line's [T], indexed by the [SegmentCells] cells within [nearM] of them, so a point is
 * compared only with the stretches in its own cell. Only the cells [keepCell] keeps are indexed. The agency closure filter, the feature
 * matcher, shared tread and the quality report's suspect lines share it.
 */
internal class StretchCells<T>(lines: List<TaggedLine<T>>, private val nearM: Double, keepCell: (Long) -> Boolean = { true }) {
    private val cells: Map<Long, List<Stretch<T>>> =
        buildMap<Long, MutableList<Stretch<T>>> {
            for ((tag, points) in lines) {
                for ((a, b) in points.zipWithNext()) {
                    val stretch = Stretch(tag, a, b)
                    // The cells are found from points every REFERENCE_SPACING_M along the stretch, so widen the margin by half that.
                    for (cell in SegmentCells.cellsOf(listOf(a, b), nearM + SegmentGeometry.REFERENCE_SPACING_M / 2)) {
                        if (keepCell(cell)) getOrPut(cell) { mutableListOf() } += stretch
                    }
                }
            }
        }

    fun isEmpty(): Boolean = cells.isEmpty()

    /** Whether any stretch is indexed in [cell]. */
    fun hasCell(cell: Long): Boolean = cell in cells

    /** The stretches indexed in [point]'s cell, in the order their lines were given; some may be farther than [nearM]. */
    fun stretchesAt(point: GeoPoint): List<Stretch<T>> = cells[SegmentCells.cellOf(point.lat, point.lng)].orEmpty()

    /** The tags of the lines with a stretch within [nearM] of [point] that [filter] keeps, once each. */
    fun near(point: GeoPoint, filter: (T) -> Boolean = { true }): Set<T> =
        stretchesAt(point).filter { filter(it.tag) && metersTo(point, it.a, it.b) <= nearM }.mapTo(LinkedHashSet()) { it.tag }

    /** The tag of the line with the nearest stretch to [point] within [nearM], the first by [tieBreak] on a tie; null when none is. */
    fun nearest(point: GeoPoint, tieBreak: Comparator<in T>): T? =
        stretchesAt(point)
            .map { it.tag to metersTo(point, it.a, it.b) }
            .filter { it.second <= nearM }
            .minWithOrNull(compareBy<Pair<T, Double>> { it.second }.thenBy(tieBreak) { it.first })
            ?.first

    companion object {
        private const val DEGREES_PER_HALF_TURN = 180.0

        /** Distance from [p] to the stretch a→b, in meters east and north of [p] (equirectangular, fine at this scale). */
        fun metersTo(p: GeoPoint, a: GeoPoint, b: GeoPoint): Double {
            val scale = PI / DEGREES_PER_HALF_TURN * TrackMath.EARTH_RADIUS_M
            val east = cos(p.lat * PI / DEGREES_PER_HALF_TURN) * scale
            val ax = (a.lng - p.lng) * east
            val ay = (a.lat - p.lat) * scale
            val dx = (b.lng - a.lng) * east
            val dy = (b.lat - a.lat) * scale
            val length2 = dx * dx + dy * dy
            val f = if (length2 == 0.0) 0.0 else (-(ax * dx + ay * dy) / length2).coerceIn(0.0, 1.0)
            val x = ax + dx * f
            val y = ay + dy * f
            return sqrt(x * x + y * y)
        }
    }
}
