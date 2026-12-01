package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.location.SegmentCells
import io.github.solcott.activitytracker.location.SegmentGeometry

/**
 * Drops candidates that duplicate another of their sport group and kind by the AppView's test ([SegmentGeometry.duplicates]), keeping an
 * agency's over OSM's (the land manager's statement of allowed use, in the public domain), the dataset given first's over a later one's
 * ([DatasetPrecedence]), a route relation's over a named way's, a whole trail over a stretch, a trail of one name over a parent trail of
 * sections, then the lower id. Only candidates whose ends share cells are compared, since a duplicate's ends lie within the test's distance
 * of each other's.
 */
internal object CandidateDedup {
    fun dedup(candidates: List<Candidate>, precedence: DatasetPrecedence = DatasetPrecedence.NONE): List<Candidate> =
        candidates
            .groupBy { it.group to it.segmentKind }
            .values
            .flatMap { group ->
                val kept = mutableListOf<Candidate>()
                val byEnds = mutableMapOf<Pair<Long, Long>, MutableList<Candidate>>()
                for (candidate in
                    group.sortedWith(
                        compareBy(
                            { it.source != SegmentSource.AGENCY },
                            { precedence.rankOf(it.agencyFeatures.firstOrNull()?.substringBefore(':')) },
                            { it.kind != TrailKind.RELATION },
                            { !it.whole },
                            { it.kind == TrailKind.PARENT },
                            { it.id },
                        ),
                    )) {
                    val start = candidate.points.first()
                    val end = candidate.points.last()
                    val near =
                        SegmentCells.cellsOf(start).flatMap { s -> SegmentCells.cellsOf(end).flatMap { e -> byEnds[s to e].orEmpty() } }
                    if (near.any { SegmentGeometry.duplicates(candidate.points, it.points) }) continue
                    kept += candidate
                    byEnds.getOrPut(SegmentCells.cellOf(start.lat, start.lng) to SegmentCells.cellOf(end.lat, end.lng)) {
                        mutableListOf()
                    } += candidate
                }
                kept
            }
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
