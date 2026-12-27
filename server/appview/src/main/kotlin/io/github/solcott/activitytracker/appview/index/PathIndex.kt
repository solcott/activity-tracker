package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.api.TrailAttributesSanitizer
import io.github.solcott.activitytracker.appview.db.IN_LIST_CHUNK
import io.github.solcott.activitytracker.appview.db.PathCellIndex
import io.github.solcott.activitytracker.appview.db.PathMembers
import io.github.solcott.activitytracker.appview.db.PathSectionMedia
import io.github.solcott.activitytracker.appview.db.PathSectionSegments
import io.github.solcott.activitytracker.appview.db.PathSegments
import io.github.solcott.activitytracker.appview.db.PathTerrain
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.SegmentCellIndex
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.withCellAmong
import io.github.solcott.activitytracker.appview.segments.FeatureKeys
import io.github.solcott.activitytracker.appview.segments.SegmentJobs
import io.github.solcott.activitytracker.appview.segments.dropRecordFeatures
import io.github.solcott.activitytracker.appview.segments.isImporter
import io.github.solcott.activitytracker.appview.segments.recordFeatures
import io.github.solcott.activitytracker.appview.segments.replaceRecordFeatures
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.MAX_PIECE_CHARS
import io.github.solcott.activitytracker.lexicon.app.OfficialFeatures
import io.github.solcott.activitytracker.lexicon.app.PathCredit
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.PathRecord
import io.github.solcott.activitytracker.lexicon.app.RiverGauge
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.PathOverlap
import io.github.solcott.activitytracker.location.SegmentCells
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.math.roundToLong
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert

// Indexing of `feed.path` records (segments/segment-paths), from the segment importer's repo only, and which segments lie on each.

private const val MAX_LAT = 90.0
private const val MAX_LNG = 180.0

/**
 * A path from [author]'s repo, indexed only when [author] is the segment [importer], with a name, a known kind and 1 to
 * [PathRecord.MAX_LINES] valid line pieces; anything else is dropped like an undecodable record. Indexing it stores its cells and works out
 * again which run segments lie on it.
 */
@Suppress("LongParameterList") // The record, where it's from, and the queue its terrain is sampled through.
internal fun JdbcTransaction.upsertPath(
    json: JsonObject,
    author: Did,
    uri: AtUri,
    cid: String,
    jobs: SegmentJobs,
    now: Long,
    importer: Did?,
) {
    if (!importer.isImporter(author)) return
    val record = AtJson.decodeFromJsonElement(PathRecord.serializer(), json)
    val name = validName(record.name)
    require(record.kind in PathKind.all) { "unknown kind ${record.kind}" }
    val pieces = validPieces(record.lines)
    val attribution = runCatching { validAttribution(record.attribution) }.getOrNull()
    val all = pieces.flatten()
    // A river is open to paddle alone, whatever its record says (segments/whitewater-sections).
    val sports =
        if (record.kind == PathKind.RIVER) SegmentSportGroup.PADDLE
        else record.sports?.filter { sport -> sport in SegmentSportGroup.all }?.distinct()?.joinToString(",")?.ifEmpty { null }
    val river = RiverLinks.of(record)
    val old = Paths.select(Paths.lines, Paths.sports).where { Paths.uri eq uri.value }.firstOrNull()
    // Membership depends only on the line and the sports: a rename or a rewrite of the same line leaves it as it is.
    val moved = old == null || old[Paths.lines] != record.lines.joinToString("\n") || old[Paths.sports] != sports
    val relined = old == null || old[Paths.lines] != record.lines.joinToString("\n")
    Paths.upsert {
        it[Paths.uri] = uri.value
        it[Paths.cid] = cid
        it[authorDid] = author.value
        it[kind] = record.kind
        it[Paths.name] = name.take(MAX_NAME_LENGTH)
        it[lines] = record.lines.joinToString("\n")
        it[lengthM] = pieces.sumOf { piece -> SegmentGeometry.lengthMeters(piece) }.roundToLong()
        it.setBox(all, Paths)
        it[dataSource] = record.source.take(MAX_TOKEN_LENGTH)
        it[license] = record.license.take(MAX_TOKEN_LENGTH)
        it[Paths.attribution] = attribution
        it[Paths.sports] = sports
        it[Paths.trail] = TrailAttributesSanitizer.encoded(record.trail)
        it[credits] = PathCredits.encoded(record.credits, pieces.size)
        it[indexedAt] = now
        Paths.media.write(it, record.description?.let(::validDescription), record.photo?.let(::validPhoto))
        it[riverUsgsSite] = river?.usgsSite
        it[riverRunnableFromLps] = river?.runnableFromLps?.toLong()
        it[riverRunnableToLps] = river?.runnableToLps?.toLong()
    }
    replaceSections(uri, author, record.sections.orEmpty())
    val membersChanged = replaceMembers(uri, author, record.sections.orEmpty(), record.segments.orEmpty())
    val features = FeatureKeys.cleaned(record.features, OfficialFeatures.MAX_ON_PATH)
    val refeatured = replaceRecordFeatures(uri.value, features)
    if (relined) {
        // Its old profiles describe another line: they go now, and the job samples the new one (segments/path-profile).
        PathTerrain.deleteWhere { pathUri eq uri.value }
        Paths.update({ Paths.uri eq uri.value }) { it[terrainComplete] = false }
        jobs.enqueuePathElevation(uri.value, now)
    }
    repathAround(uri, pieces, moved, refeatured)
    // A segment it names, or stopped naming, may now lie on it or no longer (segments/segment-paths).
    repathSegments(membersChanged)
}

/**
 * Works out again which segments lie on the path at [uri], of [pieces]: when it [moved], its cells and every segment near it or held by it;
 * else, when [featured] (its set of features changed), the segments near it, which may lie on it by those features
 * (segments/segment-paths). An unchanged rewrite leaves them: whichever of a path and a segment gains its features last repaths the pair,
 * since each record's first features after `record_features` began are a change.
 */
private fun JdbcTransaction.repathAround(uri: AtUri, pieces: List<List<GeoPoint>>, moved: Boolean, featured: Boolean) {
    val cells = pieces.flatMapTo(mutableSetOf()) { SegmentCells.cellsOf(it) }
    if (!moved) {
        if (featured) repathSegments(segmentsIn(cells))
        return
    }
    // The segments it held too, since a path that moved may no longer be nearest to them.
    val before =
        PathSegments.select(PathSegments.segmentUri)
            .where { PathSegments.pathUri eq uri.value }
            .mapTo(mutableSetOf()) { it[PathSegments.segmentUri] }
    replaceCells(PathCellIndex, PathCellIndex.pathUri, PathCellIndex.cell, uri.value, cells)
    PathSegments.deleteWhere { pathUri eq uri.value }
    // A new or moved path can take segments from a neighbour, or give them up, so each segment near it is worked out again.
    repathSegments(before + segmentsIn(cells))
}

/** [lines] decoded, if they're a valid path's pieces: 1 to [PathRecord.MAX_LINES], each bounded, of two or more positions in range. */
internal fun validPieces(lines: List<String>): List<List<GeoPoint>> {
    require(lines.size in 1..PathRecord.MAX_LINES) { "${lines.size} line pieces" }
    return lines.map { encoded ->
        require(encoded.length <= PathRecord.MAX_PIECE_CHARS) { "a line piece over ${PathRecord.MAX_PIECE_CHARS} characters" }
        val piece = requireNotNull(SegmentGeometry.decodePolyline(encoded)) { "a malformed line piece" }
        require(piece.size >= 2) { "a line piece of ${piece.size} positions" }
        require(piece.all { it.lat in -MAX_LAT..MAX_LAT && it.lng in -MAX_LNG..MAX_LNG }) { "a position out of range" }
        piece
    }
}

/** A deleted path: it, its cells and which segments lay on it go. */
internal fun JdbcTransaction.deletePath(uri: AtUri) = deletePaths(listOf(uri.value))

/** [author]'s paths, for a deleted account. */
internal fun JdbcTransaction.deletePathsBy(author: Did) =
    deletePaths(Paths.select(Paths.uri).where { Paths.authorDid eq author.value }.map { it[Paths.uri] })

private fun JdbcTransaction.deletePaths(uris: List<String>) {
    if (uris.isEmpty()) return
    // The segments on the deleted paths may now lie on a neighbour; others weren't won by them, so their paths stand.
    val held =
        PathSegments.select(PathSegments.segmentUri)
            .where { PathSegments.pathUri inList uris }
            .mapTo(mutableSetOf()) { it[PathSegments.segmentUri] }
    PathSegments.deleteWhere { pathUri inList uris }
    PathSectionSegments.deleteWhere { pathUri inList uris }
    PathMembers.deleteWhere { pathUri inList uris }
    PathSectionMedia.deleteWhere { pathUri inList uris }
    PathCellIndex.deleteWhere { pathUri inList uris }
    PathTerrain.deleteWhere { pathUri inList uris }
    dropRecordFeatures(uris)
    Paths.deleteWhere { Paths.uri inList uris }
    repathSegments(held)
}

/** The segments with a cell among [cells]. */
private fun JdbcTransaction.segmentsIn(cells: Collection<Long>): Set<String> =
    withCellAmong(SegmentCellIndex.segmentUri, SegmentCellIndex.cell, cells)

/**
 * Works out again which paths each of [uris] lies on, a batch at a time: the paths near a batch are read and decoded once, then each run
 * segment in it lies on those [PathOverlap] picks among them (a lift on none).
 */
internal fun JdbcTransaction.repathSegments(uris: Set<String>) {
    // In URI order, each segment's row locked before its paths are rewritten: two transactions repathing one segment (a path's indexing,
    // a segment's, the path-repath one-off) then take turns, and the second deletes what the first inserted instead of colliding with it.
    for (chunk in uris.sorted().chunked(IN_LIST_CHUNK)) {
        val segments =
            Segments.select(Segments.uri, Segments.authorDid, Segments.kind, Segments.sport, Segments.line)
                .where { (Segments.uri inList chunk) and (Segments.kind eq SegmentKind.RUN) }
                .orderBy(Segments.uri)
                .forUpdate()
                .toList()
        PathSegments.deleteWhere { segmentUri inList chunk }
        // Each segment is tested only against the paths sharing one of its own cells, as [repathSegment] tests one: a batch spread over
        // a region would otherwise test every segment against every path in it.
        val cellsOf =
            if (segments.isEmpty()) emptyMap()
            else
                SegmentCellIndex.select(SegmentCellIndex.segmentUri, SegmentCellIndex.cell)
                    .where { SegmentCellIndex.segmentUri inList segments.map { it[Segments.uri] } }
                    .groupBy({ it[SegmentCellIndex.segmentUri] }, { it[SegmentCellIndex.cell] })
        val allCells = cellsOf.values.flatMapTo(mutableSetOf()) { it }
        val near = if (allCells.isEmpty()) PathsNear(emptyList(), emptySet()) else candidatesIn(allCells)
        val byCell = if (allCells.isEmpty()) emptyMap() else pathsByCell(allCells)
        val features = recordFeatures(segments.map { it[Segments.uri] })
        val naming = pathsNaming(segments.map { it[Segments.uri] })
        val on = segments.flatMap { row ->
            val line = SegmentGeometry.decodePolyline(row[Segments.line]) ?: return@flatMap emptyList()
            val local = near.among(cellsOf[row[Segments.uri]].orEmpty().flatMapTo(mutableSetOf()) { byCell[it].orEmpty() })
            if (local.candidates.isEmpty()) return@flatMap emptyList()
            val imported = row[Segments.authorDid] in near.authors
            val own = features[row[Segments.uri]].orEmpty()
            val named = if (imported) naming[row[Segments.uri]].orEmpty() else emptySet()
            local.pathsUnder(line, row[Segments.sport], imported, own, named).map { it to row[Segments.uri] }
        }
        PathSegments.batchInsert(on) { (path, segment) ->
            this[PathSegments.pathUri] = path
            this[PathSegments.segmentUri] = segment
        }
    }
}

/**
 * Works out again which paths the segment at [uri], by [author] and of [sport], lies on, after its line, kind or sport changed: a run on
 * the paths sharing a cell with [line] that [PathOverlap] picks (nearest wins each stretch, only paths open to [sport], the importer's own
 * segments held to its stricter test); a lift on none.
 */
@Suppress("LongParameterList") // The segment as indexed.
internal fun JdbcTransaction.repathSegment(uri: String, author: String, kind: String, sport: String, line: List<GeoPoint>) {
    // Its row locked first, as [repathSegments] locks them, so a concurrent repath of it waits rather than colliding.
    val _ = Segments.select(Segments.uri).where { Segments.uri eq uri }.forUpdate().toList()
    PathSegments.deleteWhere { segmentUri eq uri }
    if (kind != SegmentKind.RUN) return
    val near = candidatesIn(SegmentCells.cellsOf(line))
    if (near.candidates.isEmpty()) return
    val imported = author in near.authors
    val features = if (imported) recordFeatures(listOf(uri))[uri].orEmpty() else emptySet()
    val named = if (imported) pathsNaming(listOf(uri))[uri].orEmpty() else emptySet()
    PathSegments.batchInsert(near.pathsUnder(line, sport, imported, features, named)) {
        this[PathSegments.pathUri] = it
        this[PathSegments.segmentUri] = uri
    }
}

/** A deleted segment no longer lies on any path. */
internal fun JdbcTransaction.unpathSegments(uris: List<String>) {
    if (uris.isNotEmpty()) PathSegments.deleteWhere { segmentUri inList uris }
}

/** A [Paths.lines] value as its pieces; a piece that no longer decodes is left out. */
internal fun piecesOf(lines: String): List<List<GeoPoint>> =
    lines.split('\n').mapNotNull { SegmentGeometry.decodePolyline(it)?.takeIf { p -> p.size >= 2 } }

/** A path's credits for pieces from other sources (segments/segment-paths), as [Paths.credits] stores them. */
internal object PathCredits {
    private val serializer = ListSerializer(PathCredit.serializer())

    /**
     * [credits] cleaned for a path of [pieces] line pieces: each kept only when every piece it names is one of them and no earlier credit
     * names it, its licence bounded and its attribution dropped when out of bounds, as the path's own; encoded, or null when none is left.
     */
    fun encoded(credits: List<PathCredit>?, pieces: Int): String? {
        val named = mutableSetOf<Int>()
        val kept =
            credits.orEmpty().mapNotNull { credit ->
                val own = credit.pieces.toSet()
                val valid = own.isNotEmpty() && own.size == credit.pieces.size && own.all { it in 0 until pieces && it !in named }
                if (!valid) return@mapNotNull null
                named += own
                credit.copy(
                    source = credit.source.take(MAX_TOKEN_LENGTH),
                    license = credit.license.take(MAX_TOKEN_LENGTH),
                    // Kept without an attribution that doesn't fit, as the path's own is, so its pieces stay credited to their source.
                    attribution = runCatching { validAttribution(credit.attribution) }.getOrNull(),
                )
            }
        return kept.ifEmpty { null }?.let { AtJson.encodeToString(serializer, it) }
    }

    /** The credits [encoded] stored; empty for none, or for a value that no longer reads. */
    fun decoded(stored: String?): List<PathCredit> =
        stored?.let { runCatching { AtJson.decodeFromString(serializer, it) }.getOrNull() }.orEmpty()
}

/** A river path's gauge as indexed (segments/whitewater-sections). */
internal object RiverLinks {
    /** A USGS monitoring location id: the agency, a dash and its site number. */
    private val SITE = Regex("USGS-[0-9]{8,15}")

    /**
     * [record]'s gauge when it is a river naming a well-formed USGS site, with its runnable range only when both ends are given and the low
     * is below the high; null for any other path, so a republish that drops the gauge clears it.
     */
    fun of(record: PathRecord): RiverGauge? {
        val gauge = record.river?.takeIf { record.kind == PathKind.RIVER && SITE.matches(it.usgsSite) } ?: return null
        val from = gauge.runnableFromLps
        val to = gauge.runnableToLps
        val ranged = from != null && to != null && from >= 0 && to > from
        return if (ranged) gauge else RiverGauge(gauge.usgsSite)
    }
}
