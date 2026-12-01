package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentCells
import io.github.solcott.activitytracker.location.SegmentGeometry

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
        stretchesAt(point)
            .filter { filter(it.tag) && SegmentGeometry.toSegmentMeters(point, it.a, it.b) <= nearM }
            .mapTo(LinkedHashSet()) { it.tag }

    /** The tag of the line with the nearest stretch to [point] within [nearM], the first by [tieBreak] on a tie; null when none is. */
    fun nearest(point: GeoPoint, tieBreak: Comparator<in T>): T? =
        stretchesAt(point)
            .map { it.tag to SegmentGeometry.toSegmentMeters(point, it.a, it.b) }
            .filter { it.second <= nearM }
            .minWithOrNull(compareBy<Pair<T, Double>> { it.second }.thenBy(tieBreak) { it.first })
            ?.first
}
