package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import org.locationtech.jts.geom.Envelope
import org.locationtech.jts.index.strtree.STRtree

/** A line's [points] and the [tag] its stretches carry. */
internal data class TaggedLine<T>(val tag: T, val points: List<GeoPoint>)

/** The stretch [a]→[b] of a line tagged [tag]. */
internal class Stretch<T>(val tag: T, val a: GeoPoint, val b: GeoPoint) {
    /** The stretch's box in degrees, longitude as x. */
    val envelope: Envelope
        get() = Envelope(a.lng, b.lng, a.lat, b.lat)
}

/**
 * The stretches of lines, each tagged with its line's [T], in an STR-tree by their boxes, so a point is compared only with the stretches
 * whose box comes within [nearM] of it ([NearBox]). Only the stretches [keep] keeps are indexed. Lookups give stretches in the order their
 * lines were given. The agency closure filter, the feature matcher, shared tread and the quality report's suspect lines share it.
 */
internal class StretchIndex<T>(lines: List<TaggedLine<T>>, private val nearM: Double, keep: (Stretch<T>) -> Boolean = { true }) {
    private val stretches: List<Stretch<T>> =
        lines.flatMap { (tag, points) -> points.zipWithNext { a, b -> Stretch(tag, a, b) } }.filter(keep)

    private val tree =
        STRtree().apply {
            stretches.forEachIndexed { i, stretch -> insert(stretch.envelope, i) }
            build()
        }

    fun isEmpty(): Boolean = stretches.isEmpty()

    /** Whether one of these stretches may come within [nearM] of a point of [stretch]: its box meets [stretch]'s widened by [nearM]. */
    fun reaches(stretch: Stretch<*>): Boolean {
        val box = NearBox.expand(stretch.envelope, nearM)
        return candidates(box).any { it.envelope.intersects(box) }
    }

    /** The stretches within [meters] of [point], in the order their lines were given. */
    fun within(point: GeoPoint, meters: Double): List<Stretch<T>> =
        candidates(NearBox.around(point, meters)).filter { SegmentGeometry.toSegmentMeters(point, it.a, it.b) <= meters }

    /** The tags of the lines with a stretch within [nearM] of [point] that [filter] keeps, once each. */
    fun near(point: GeoPoint, filter: (T) -> Boolean = { true }): Set<T> =
        candidates(NearBox.around(point, nearM))
            .filter { filter(it.tag) && SegmentGeometry.toSegmentMeters(point, it.a, it.b) <= nearM }
            .mapTo(LinkedHashSet()) { it.tag }

    /** The tag of the line with the nearest stretch to [point] within [nearM], the first by [tieBreak] on a tie; null when none is. */
    fun nearest(point: GeoPoint, tieBreak: Comparator<in T>): T? =
        candidates(NearBox.around(point, nearM))
            .map { it.tag to SegmentGeometry.toSegmentMeters(point, it.a, it.b) }
            .filter { it.second <= nearM }
            .minWithOrNull(compareBy<Pair<T, Double>> { it.second }.thenBy(tieBreak) { it.first })
            ?.first

    /** The stretches whose box may meet [box], in the order their lines were given. */
    private fun candidates(box: Envelope): List<Stretch<T>> = tree.query(box).map { it as Int }.sorted().map(stretches::get)
}
