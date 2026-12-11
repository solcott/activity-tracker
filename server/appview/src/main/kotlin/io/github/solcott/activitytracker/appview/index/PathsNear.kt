package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.PathCellIndex
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.db.withCellAmong
import io.github.solcott.activitytracker.appview.segments.recordFeatures
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.PathCandidate
import io.github.solcott.activitytracker.location.PathOverlap
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

// Which of the paths near a segment it lies on (segments/segment-paths), read once for a batch of segments.

/**
 * Paths near some segments, decoded for [PathOverlap], who published them and the mapped features each names: only the segment importer's
 * paths are indexed, so a segment by one of [authors] is the importer's own, held to its stricter test (segments/segment-paths).
 */
internal class PathsNear(
    val candidates: List<PathCandidate<String>>,
    val authors: Set<String>,
    val features: Map<String, Set<String>> = emptyMap(),
) {
    /** Only the paths keyed in [keys]: those near one segment of a batch. */
    fun among(keys: Set<String>): PathsNear = PathsNear(candidates.filter { it.key in keys }, authors, features)

    /**
     * The paths a run segment of [sport] along [line] lies on: by [PathOverlap], the importer's own ([imported]) held to its stricter test,
     * except on a path naming one of its [features] when every one of them is named by that path or by another the segment follows for some
     * stretch, whatever its sports, so a junction end along a neighbouring trail is excused: there it need only follow the path as far as
     * any segment must. The same holds on the paths [named] that name the segment among their members.
     */
    fun pathsUnder(
        line: List<GeoPoint>,
        sport: String,
        imported: Boolean,
        features: Set<String>,
        named: Set<String> = emptySet(),
    ): Set<String> {
        val strict = PathOverlap.pathsUnder(line, sport, candidates, imported)
        val byFeatures = if (!imported || features.isEmpty()) emptySet() else namingPaths(line, features)
        val lenient = if (imported) byFeatures + named else emptySet()
        // Measured among all the paths near it, so the nearest still wins each stretch.
        val followed =
            if (lenient.isEmpty()) emptySet() else PathOverlap.pathsUnder(line, sport, candidates, imported = false) intersect lenient
        return strict + followed
    }

    /** The paths naming one of [features], when the paths [line] follows for some stretch name every one of them between them. */
    private fun namingPaths(line: List<GeoPoint>, features: Set<String>): Set<String> {
        val followed = PathOverlap.overlaps(line, candidates).filterValues { it > 0.0 }.keys
        val explained = followed.flatMapTo(mutableSetOf()) { this.features[it].orEmpty() }
        if (!explained.containsAll(features)) return emptySet()
        return candidates.mapNotNullTo(mutableSetOf()) { path -> path.key.takeIf { this.features[it].orEmpty().any(features::contains) } }
    }
}

/** The paths with a cell among [cells], by cell. */
internal fun JdbcTransaction.pathsByCell(cells: Set<Long>): Map<Long, Set<String>> =
    cells
        .inChunks { chunk ->
            PathCellIndex.select(PathCellIndex.cell, PathCellIndex.pathUri).where { PathCellIndex.cell inList chunk }.toList()
        }
        .groupBy({ it[PathCellIndex.cell] }, { it[PathCellIndex.pathUri] })
        .mapValues { (_, paths) -> paths.toSet() }

/** The paths with a cell among [cells]. */
internal fun JdbcTransaction.candidatesIn(cells: Set<Long>): PathsNear {
    val near = withCellAmong(PathCellIndex.pathUri, PathCellIndex.cell, cells)
    val rows = near.inChunks { chunk ->
        Paths.select(Paths.uri, Paths.authorDid, Paths.lines, Paths.sports).where { Paths.uri inList chunk }.toList()
    }
    return PathsNear(
        rows.map { row -> PathCandidate(row[Paths.uri], piecesOf(row[Paths.lines]), row[Paths.sports]?.split(',')?.toSet().orEmpty()) },
        rows.mapTo(mutableSetOf()) { it[Paths.authorDid] },
        recordFeatures(rows.map { it[Paths.uri] }),
    )
}
