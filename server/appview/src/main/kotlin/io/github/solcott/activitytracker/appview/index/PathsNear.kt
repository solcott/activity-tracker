package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.PathCellIndex
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.segments.recordFeatures
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.PathCandidate
import io.github.solcott.activitytracker.location.PathOverlap
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

// Which of the paths near a segment it lies on (segments/segment-paths), read once for a batch of segments.

/** How many paths or cells one `IN` list carries. */
private const val NEAR_CHUNK = 1_000

/**
 * Paths near some segments, decoded for [PathOverlap], who published them and the mapped features each names: only the segment importer's
 * paths are indexed, so a segment by one of [authors] is the importer's own, held to its stricter test (segments/segment-paths).
 */
internal class PathsNear(
    val candidates: List<PathCandidate<String>>,
    val authors: Set<String>,
    val features: Map<String, Set<String>> = emptyMap(),
) {
    /**
     * The paths a run segment of [sport] along [line] lies on: by [PathOverlap], the importer's own ([imported]) held to its stricter test,
     * except on a path naming every one of its [features], which it need only follow as far as any segment must.
     */
    fun pathsUnder(line: List<GeoPoint>, sport: String, imported: Boolean, features: Set<String>): Set<String> {
        val strict = PathOverlap.pathsUnder(line, sport, candidates, imported)
        val named =
            if (!imported || features.isEmpty()) emptySet()
            else candidates.mapNotNullTo(mutableSetOf()) { path -> path.key.takeIf { this.features[it]?.containsAll(features) == true } }
        // Measured among all the paths near it, so the nearest still wins each stretch.
        val byFeatures =
            if (named.isEmpty()) emptySet() else PathOverlap.pathsUnder(line, sport, candidates, imported = false) intersect named
        return strict + byFeatures
    }
}

/** The paths with a cell among [cells]. */
internal fun JdbcTransaction.candidatesIn(cells: Set<Long>): PathsNear {
    val near =
        cells.chunked(NEAR_CHUNK).flatMapTo(mutableSetOf()) { chunk ->
            PathCellIndex.select(PathCellIndex.pathUri).where { PathCellIndex.cell inList chunk }.map { it[PathCellIndex.pathUri] }
        }
    val rows =
        near.chunked(NEAR_CHUNK).flatMap { chunk ->
            Paths.select(Paths.uri, Paths.authorDid, Paths.lines, Paths.sports).where { Paths.uri inList chunk }.toList()
        }
    return PathsNear(
        rows.map { row -> PathCandidate(row[Paths.uri], piecesOf(row[Paths.lines]), row[Paths.sports]?.split(',')?.toSet().orEmpty()) },
        rows.mapTo(mutableSetOf()) { it[Paths.authorDid] },
        recordFeatures(rows.map { it[Paths.uri] }),
    )
}
