package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.location.SegmentGeometry
import org.locationtech.jts.geom.Envelope
import org.locationtech.jts.index.quadtree.Quadtree

/**
 * Drops candidates that duplicate another of their sport group and kind by the AppView's test ([SegmentGeometry.duplicates]), keeping an
 * agency's over OSM's (the land manager's statement of allowed use, in the public domain), the dataset given first's over a later one's
 * ([DatasetPrecedence]), a route relation's over a named way's, a whole trail over a stretch, a trail of one name over a parent trail of
 * sections, then the lower id. Kept candidates are held in a quadtree by their start, and only those starting within the test's distance of
 * a candidate's start ([NearBox]) are compared with it, since a duplicate's ends lie within that distance of each other's. Each candidate's
 * line is prepared for the test once ([SegmentGeometry.DuplicateLine]), not again for every kept candidate near it.
 */
internal object CandidateDedup {
    fun dedup(candidates: List<Candidate>, precedence: DatasetPrecedence = DatasetPrecedence.NONE): List<Candidate> {
        val progress = ImportProgress.counter("Deduplicating candidates", candidates.size)
        return candidates
            .groupBy { it.group to it.segmentKind }
            .flatMap { (key, group) ->
                val kept = mutableListOf<Candidate>()
                val byStart = Quadtree()
                for (candidate in group.sortedWith(order(precedence))) {
                    progress.advance()
                    val start = candidate.points.first()
                    val line = SegmentGeometry.DuplicateLine(candidate.points)
                    val near = byStart.query(NearBox.around(start, SegmentGeometry.DUPLICATE_DISTANCE_M))
                    if (near.any { SegmentGeometry.duplicates(line, it as SegmentGeometry.DuplicateLine) }) continue
                    kept += candidate
                    byStart.insert(Envelope(start.lng, start.lng, start.lat, start.lat), line)
                }
                ImportProgress.detail {
                    val kind = key.second.takeIf { it != SegmentKind.RUN }?.let { " $it" }.orEmpty()
                    "Kept ${kept.size} of ${group.size} ${key.first}$kind candidates"
                }
                kept
            }
            .also { progress.finish() }
    }

    /** The order candidates are kept in, the one that wins a pair of duplicates first. */
    fun order(precedence: DatasetPrecedence): Comparator<Candidate> =
        compareBy(
            { it.source != SegmentSource.AGENCY },
            { precedence.rankOf(it.agencyFeatures.firstOrNull()?.substringBefore(':')) },
            { it.kind != TrailKind.RELATION },
            { !it.whole },
            { it.kind == TrailKind.PARENT },
            { it.id },
        )
}

/**
 * Which dataset wins when two duplicate each other (segments/trail-candidates, segments/path-import): the federal agencies' first, then the
 * mapped datasets, each in the order given, as a region preset lists them most specific first. A kind not listed, or none, ranks last.
 */
internal class DatasetPrecedence(private val kinds: List<String>) {
    fun rankOf(kind: String?): Int = kinds.indexOf(kind).takeIf { it >= 0 } ?: kinds.size

    companion object {
        val NONE = DatasetPrecedence(emptyList())

        fun of(datasets: List<AgencyDataset>): DatasetPrecedence =
            DatasetPrecedence(datasets.sortedBy { it.rules is MappedRules }.map { it.rules.kind }.distinct())
    }
}
