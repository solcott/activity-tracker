package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.PathCredit
import io.github.solcott.activitytracker.lexicon.app.PathRecord
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry

/**
 * The stretches of folded agency paths that the path standing for them gains (segments/path-import, "A path takes the stretches of the
 * paths it stands for"): each stretch of an absorbed path that neither it nor any other path follows, of at least [MIN_METERS], run on to
 * the kept path's line at each end where that is within [SegmentGeometry.CORRIDOR_M], credited to its own source when that differs.
 */
internal object PathStretches {
    /** The shortest stretch a path gains, in meters, so slivers where two lines part near a junction are left out. */
    const val MIN_METERS = 50.0

    /** How far apart the points an absorbed path is tested at lie, in meters. */
    private const val STEP_M = 5.0

    /** A path's piece with its box, so points far from it skip it. */
    private class Piece(val points: List<GeoPoint>, val box: PathBox)

    private class Stretch(val points: List<GeoPoint>, val meters: Double, val from: PathEntry)

    /**
     * [path] with the stretches of [absorbed] (in id order) that neither its line, nor the stretches taken before them, nor any of
     * [others]' lines follow; [lines] holds every path's decoded pieces and [boxes] their boxes, by id. Unchanged when none is long enough.
     */
    fun extended(
        path: PathEntry,
        absorbed: List<PathEntry>,
        others: List<PathEntry>,
        lines: (String) -> List<List<GeoPoint>>,
        boxes: (String) -> PathBox,
    ): PathEntry {
        if (absorbed.isEmpty()) return path
        val own = lines(path.id).filter { it.size >= 2 }.map(::pieceOf).toMutableList()
        val stretches = mutableListOf<Stretch>()
        for (dropped in absorbed.sortedBy { it.id }) {
            val box = boxes(dropped.id)
            val near =
                others
                    .filter { it.id != path.id && boxes(it.id).near(box, SegmentGeometry.CORRIDOR_M) }
                    .flatMap { lines(it.id).filter { piece -> piece.size >= 2 }.map(::pieceOf) }
            for (piece in lines(dropped.id).filter { it.size >= 2 }) {
                val found = stretchesOf(piece, own, near).map { Stretch(it, SegmentGeometry.lengthMeters(it), dropped) }
                stretches += found
                own += found.map { pieceOf(it.points) }
            }
        }
        return withStretches(path, stretches)
    }

    /**
     * [path] gaining [stretches] as pieces, the longest ones while the record has room, with their credits and its new length. Each stretch
     * is cut into pieces as a path's own line is ([PathPieces]), so none is too long for a record.
     */
    private fun withStretches(path: PathEntry, stretches: List<Stretch>): PathEntry {
        if (stretches.isEmpty()) return path
        var room = (PathRecord.MAX_LINES - path.lines.size).coerceAtLeast(0)
        val piecesOf = mutableMapOf<Stretch, List<String>>()
        for (stretch in stretches.sortedByDescending { it.meters }) {
            val pieces = PathPieces.of(stretch.points)
            if (pieces.isEmpty() || pieces.size > room) continue
            piecesOf[stretch] = pieces
            room -= pieces.size
        }
        if (piecesOf.size < stretches.size) {
            println("Path ${path.name}: kept ${piecesOf.size} of ${stretches.size} stretches of trails folded into it, for want of room")
        }
        // In the order they were found, each stretch's pieces after the path's own.
        val added = stretches.mapNotNull { stretch -> piecesOf[stretch]?.let { stretch to it } }
        val lines = path.lines + added.flatMap { (_, pieces) -> pieces }
        val credits =
            added
                .flatMap { (stretch, pieces) -> pieces.map { stretch.from } }
                .mapIndexed { i, from -> path.lines.size + i to from }
                .filterNot { (_, from) -> sameCredit(from, path) }
                .groupBy({ (_, from) -> Triple(from.source, from.license, from.attribution) }, { it.first })
                .map { (credit, pieces) -> PathCredit(pieces, source = credit.first, license = credit.second, attribution = credit.third) }
        return path.copy(
            lines = lines,
            lengthMeters = PathPieces.lengthOf(lines),
            credits = (path.credits.orEmpty() + credits).ifEmpty { null },
        )
    }

    private fun sameCredit(a: PathEntry, b: PathEntry): Boolean =
        a.source == b.source && a.license == b.license && a.attribution == b.attribution

    /**
     * The stretches of [piece] that none of [own] and [others] follow, of at least [MIN_METERS], each run on at either end to the nearest
     * point of [own] when that is within the corridor.
     */
    private fun stretchesOf(piece: List<GeoPoint>, own: List<Piece>, others: List<Piece>): List<List<GeoPoint>> {
        val points = SegmentGeometry.resample(piece, STEP_M)
        val all = own + others
        val free = points.map { p -> all.none { followed(p, it) } }
        return runsOf(free)
            .map { run -> run to points.subList(run.first, run.last + 1) }
            .filter { (_, stretch) -> SegmentGeometry.lengthMeters(stretch) >= MIN_METERS }
            .map { (run, stretch) ->
                val before = points.getOrNull(run.first - 1)?.let { joinTo(it, own) }
                val after = points.getOrNull(run.last + 1)?.let { joinTo(it, own) }
                listOfNotNull(before) + stretch + listOfNotNull(after)
            }
    }

    /** The index ranges of [free]'s runs of true. */
    private fun runsOf(free: List<Boolean>): List<IntRange> {
        val runs = mutableListOf<IntRange>()
        var start = -1
        for (i in 0..free.size) {
            val on = i < free.size && free[i]
            if (on && start < 0) start = i
            if (!on && start >= 0) {
                runs += start until i
                start = -1
            }
        }
        return runs
    }

    /** The nearest point of [own] to [p], when [p] is within the corridor of it; null otherwise. */
    private fun joinTo(p: GeoPoint, own: List<Piece>): GeoPoint? =
        own.filter { followed(p, it) }
            .mapNotNull { piece -> SegmentGeometry.nearestAlong(p, piece.points)?.let { it to piece } }
            .minByOrNull { (along, _) -> along.offMeters }
            ?.let { (along, piece) -> SegmentGeometry.pointAlong(piece.points, along.alongMeters) }

    private fun followed(p: GeoPoint, piece: Piece): Boolean =
        piece.box.near(PathBox(p.lat, p.lng, p.lat, p.lng), SegmentGeometry.CORRIDOR_M) &&
            SegmentGeometry.distanceToLineMeters(p, piece.points) <= SegmentGeometry.CORRIDOR_M

    private fun pieceOf(points: List<GeoPoint>) = Piece(points, PathBox.of(points))
}
