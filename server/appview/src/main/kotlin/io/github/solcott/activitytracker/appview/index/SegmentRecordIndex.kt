@file:Suppress("TooManyFunctions") // Indexing segments: validation, the creation limit, statuses and duplicates, and deletes.

package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.api.SegmentPlace
import io.github.solcott.activitytracker.appview.api.TrailAttributesSanitizer
import io.github.solcott.activitytracker.appview.api.countCreation
import io.github.solcott.activitytracker.appview.db.BoxedLineTable
import io.github.solcott.activitytracker.appview.db.SegmentCellIndex
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.segments.FeatureKeys
import io.github.solcott.activitytracker.appview.segments.SegmentJobs
import io.github.solcott.activitytracker.appview.segments.applyPinsNaming
import io.github.solcott.activitytracker.appview.segments.deleteEfforts
import io.github.solcott.activitytracker.appview.segments.deleteSegmentNames
import io.github.solcott.activitytracker.appview.segments.deleteTrailDetails
import io.github.solcott.activitytracker.appview.segments.dropRecordFeatures
import io.github.solcott.activitytracker.appview.segments.isImporter
import io.github.solcott.activitytracker.appview.segments.recomputeCurrentName
import io.github.solcott.activitytracker.appview.segments.recordPriorStatus
import io.github.solcott.activitytracker.appview.segments.replaceRecordFeatures
import io.github.solcott.activitytracker.appview.segments.statusPinFor
import io.github.solcott.activitytracker.appview.segments.statusPinOf
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.MAX_METERS
import io.github.solcott.activitytracker.lexicon.app.OfficialFeatures
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SegmentTracks
import io.github.solcott.activitytracker.lexicon.app.isKnown
import io.github.solcott.activitytracker.lexicon.app.minMeters
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.graphemeCount
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentCells
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.toE7
import kotlin.math.roundToLong
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert

// Indexing of `feed.segment` records (segments/segment-records), from the repo only.

/** How many new or re-lined segments one creator may have indexed in any [CREATION_WINDOW_MS]. */
internal const val DAILY_SEGMENT_LIMIT = 10L
internal const val CREATION_WINDOW_MS = 24L * 60 * 60 * 1000

/** The statuses whose segments are matched, and that a new segment can duplicate. */
internal val LIVE_STATUSES = listOf(SegmentStatus.PROPOSED, SegmentStatus.ACTIVE)

/**
 * The status of [author]'s segment or dive site that duplicates nothing: `active` for the segment [importer]'s, whose public trails and
 * sites need no riders or divers to be listed (segments/segment-records, sites/site-records), else `proposed` until enough athletes ride or
 * dive it.
 */
internal fun liveStatus(author: String, importer: Did?): String =
    if (importer.isImporter(author)) SegmentStatus.ACTIVE else SegmentStatus.PROPOSED

internal const val MAX_NAME_LENGTH = 1000
internal const val MAX_TOKEN_LENGTH = 64
private const val MAX_LAT = 90.0
private const val MAX_LNG = 180.0

/**
 * A segment from [author]'s repo. Indexed only with a name, a known sport group and kind ([validKind]: a lift only alpine and only from the
 * segment importer) and a line of at least two valid positions whose length, computed here, is its group's minimum to 50 km; anything else
 * is dropped like an undecodable record, as is a new segment past its creator's [DAILY_SEGMENT_LIMIT] (new and re-lined ones in the last
 * day, deleted ones included), unless [author] is the segment [importer]. A new segment, or one whose line, sport or kind changed, loses
 * its efforts, gets its status again (duplicate of the earliest live segment it duplicates, else [liveStatus]) and, unless a duplicate, is
 * queued to be matched against past tracks; the segments that duplicated its old version are checked again, and its segment group is
 * derived again with any it named (segments/segment-groups). A rename keeps its status and changes only its original name: an adopted
 * community name in effect stays its current name. A blank or over-long attribution is left out of the stored record.
 */
@Suppress("LongParameterList", "LongMethod") // The record, and where it's from; then each part of indexing it.
internal fun JdbcTransaction.upsertSegment(
    json: JsonObject,
    author: Did,
    uri: AtUri,
    cid: String,
    jobs: SegmentJobs,
    now: Long,
    importer: Did? = null,
) {
    val record = AtJson.decodeFromJsonElement(SegmentRecord.serializer(), json)
    val name = validName(record.name)
    val kind = validKind(record.sport, record.kind, fromImporter = importer.isImporter(author), trackType = record.trackType)
    val line = validLine(record.sport, record.line, kind)
    val trackType = record.trackType.takeIf { kind == SegmentKind.TRACK }
    // Only a credit: an out-of-bounds one is dropped, not the segment.
    val attribution = runCatching { validAttribution(record.attribution) }.getOrNull()

    val old =
        Segments.select(
                Segments.line,
                Segments.sport,
                Segments.kind,
                Segments.trackType,
                Segments.status,
                Segments.duplicateOf,
                Segments.firstIndexedAt,
            )
            .where { Segments.uri eq uri.value }
            .firstOrNull()
    val relined = old == null || old[Segments.line] != record.line
    // A re-lined segment is matched afresh like a new one, so it counts the same; deleting one frees nothing (SegmentCreations).
    if (relined && !importer.isImporter(author)) countCreation(SegmentPlace, author, uri.value, now)
    val changed = relined || !old.sameMatching(record.sport, kind, trackType)
    val firstIndexed = old?.get(Segments.firstIndexedAt) ?: now
    val placed =
        if (changed) placeChanged(uri.value, author.value, record.sport, kind, line, IndexOrder(firstIndexed, uri.value), importer)
        else StatusPlacement(old[Segments.status], old[Segments.duplicateOf])
    val newStatus = placed.status
    val newDuplicateOf = placed.duplicateOf
    Segments.upsert {
        it[Segments.uri] = uri.value
        it[Segments.cid] = cid
        it[authorDid] = author.value
        it[Segments.name] = name.take(MAX_NAME_LENGTH)
        it[sport] = record.sport
        it[Segments.kind] = kind
        it[Segments.trackType] = trackType
        it[Segments.line] = record.line
        // Only the importer's trail attributes are ever served, so no one else's is kept (segments/trail-attributes).
        val trail = if (importer.isImporter(author)) TrailAttributesSanitizer.clean(record.trail) else null
        it[Segments.record] =
            AtJson.encodeToString(SegmentRecord.serializer(), record.copy(name = name, attribution = attribution, trail = trail))
        it[distanceM] = SegmentGeometry.lengthMeters(line).roundToLong()
        it.setBox(line, Segments)
        it[dataSource] = record.source.take(MAX_TOKEN_LENGTH)
        it[license] = record.license.take(MAX_TOKEN_LENGTH)
        it[indexedAt] = now
        it[firstIndexedAt] = firstIndexed
        it[status] = newStatus
        it[duplicateOf] = newDuplicateOf
        // The record's name until an adopted community name in effect replaces it, just below (segments/segment-names).
        it[currentName] = name.take(MAX_NAME_LENGTH)
    }
    recomputeCurrentName(uri.value)
    // Only the importer's mapped features are honoured (segments/official-trail-status).
    val refeatured =
        replaceRecordFeatures(
            uri.value,
            if (importer.isImporter(author)) FeatureKeys.cleaned(record.features, OfficialFeatures.MAX_ON_SEGMENT) else emptyList(),
        )
    handoffOnIndex(uri, author, importer, newDuplicateOf.takeIf { newStatus == SegmentStatus.DUPLICATE })
    if (!changed) {
        // Its features may put it on the paths naming them, or take it off (segments/segment-paths).
        if (refeatured) repathSegment(uri.value, author.value, kind, record.sport, line)
        return
    }
    deleteEfforts { segmentUri eq uri.value }
    resampleTerrain(uri.value, jobs, now)
    replaceSegmentCells(uri.value, line)
    repathSegment(uri.value, author.value, kind, record.sport, line)
    if (newStatus in LIVE_STATUSES) jobs.enqueueSegment(uri.value, now)
    if (old != null) recheckDuplicatesOf(listOf(uri.value), jobs, now, importer)
    regroup(uri.value)
    applyPinsNaming(uri.value, jobs, now, importer)
}

/** A segment's status as indexing leaves it, and the segment it duplicates when that's `duplicate`. */
private data class StatusPlacement(val status: String, val duplicateOf: String?)

/**
 * The status of [author]'s new or changed segment [uri] of [sport] and [kind] along [line]: `duplicate` of the earliest live segment it
 * duplicates before [order], else [liveStatus]; unless an operator's status pin applies, which wins, keeping what was derived as where
 * unpinning starts (segments/segment-pins).
 */
@Suppress("LongParameterList") // The segment as indexed, and the importer whose segments start active.
/** Whether this stored segment is matched as one of [sport], [kind] and [trackType] would be: a change to any matches it afresh. */
private fun ResultRow.sameMatching(sport: String, kind: String, trackType: String?): Boolean =
    this[Segments.sport] == sport && this[Segments.kind] == kind && this[Segments.trackType] == trackType

private fun JdbcTransaction.placeChanged(
    uri: String,
    author: String,
    sport: String,
    kind: String,
    line: List<GeoPoint>,
    order: IndexOrder,
    importer: Did?,
): StatusPlacement {
    val original = duplicatesOf(sport, kind, line, before = order).firstOrNull()
    val derived = StatusPlacement(if (original != null) SegmentStatus.DUPLICATE else liveStatus(author, importer), original)
    recordPriorStatus(uri, derived.status)
    return statusPinFor(uri, sport, kind)?.let { StatusPlacement(it.status, it.duplicateOf) } ?: derived
}

/** [name] trimmed, if it's a valid segment name: not empty, and at most [SegmentRecord.MAX_NAME_GRAPHEMES] graphemes. Throws otherwise. */
internal fun validName(name: String): String {
    val trimmed = name.trim()
    require(trimmed.isNotEmpty()) { "an empty name" }
    require(graphemeCount(trimmed) <= SegmentRecord.MAX_NAME_GRAPHEMES) { "a name over ${SegmentRecord.MAX_NAME_GRAPHEMES} graphemes" }
    return trimmed
}

/**
 * [attribution] trimmed, if it's a valid credit: null when absent or blank, and at most [SegmentRecord.MAX_NAME_GRAPHEMES] graphemes in
 * [MAX_NAME_LENGTH] characters. Throws [IllegalArgumentException] for a longer one.
 */
internal fun validAttribution(attribution: String?): String? {
    val trimmed = attribution?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    require(trimmed.length <= MAX_NAME_LENGTH) { "an attribution over $MAX_NAME_LENGTH characters" }
    require(graphemeCount(trimmed) <= SegmentRecord.MAX_NAME_GRAPHEMES) {
        "an attribution over ${SegmentRecord.MAX_NAME_GRAPHEMES} graphemes"
    }
    return trimmed
}

/**
 * [kind] as indexed ([SegmentKind.of]), if it's a valid kind for a segment of [sport]: a known one, a lift only in
 * [SegmentSportGroup.ALPINE] and only [fromImporter], the segment importer's account (segments/segment-lifts), and a track only
 * [fromImporter] with a [trackType] paired with [sport] (segments/lap-tracks); a [SegmentSportGroup.MOTOR] segment only a track. Throws
 * [IllegalArgumentException] naming what's wrong otherwise.
 */
internal fun validKind(sport: String, kind: String?, fromImporter: Boolean, trackType: String? = null): String {
    require(SegmentKind.isKnown(kind)) { "unknown kind $kind" }
    val known = SegmentKind.of(kind)
    if (known == SegmentKind.LIFT) {
        require(sport == SegmentSportGroup.ALPINE) { "a lift outside the alpine group" }
        require(fromImporter) { "a lift not from the segment importer" }
    }
    if (known == SegmentKind.TRACK) {
        require(fromImporter) { "a track not from the segment importer" }
        require(SegmentTracks.isPaired(trackType, sport)) { "a track of type $trackType in the $sport group" }
    }
    require(sport != SegmentSportGroup.MOTOR || known == SegmentKind.TRACK) { "a motor segment that isn't a track" }
    return known
}

/**
 * [encoded] decoded, if it's a valid line for a segment of [sport] and [kind]: a known group, at least two positions in range, and a length
 * from the group's minimum (a track's own, [SegmentTracks.MIN_METERS]) to [SegmentSportGroup.MAX_METERS]; a track's must also end within
 * [SegmentTracks.CLOSE_METERS] of where it starts. Throws [IllegalArgumentException] naming what's wrong otherwise.
 */
internal fun validLine(sport: String, encoded: String, kind: String = SegmentKind.RUN): List<GeoPoint> {
    require(sport in SegmentSportGroup.all) { "unknown sport group $sport" }
    // Bounded before decoding: every search and match resamples the whole line, and thousands of zero-length steps stay under 50 km.
    require(encoded.length <= SegmentRecord.MAX_LINE_LENGTH) { "a line over ${SegmentRecord.MAX_LINE_LENGTH} characters" }
    val line = requireNotNull(SegmentGeometry.decodePolyline(encoded)) { "a malformed line" }
    require(line.size >= 2) { "a line of ${line.size} positions" }
    require(line.all { it.lat in -MAX_LAT..MAX_LAT && it.lng in -MAX_LNG..MAX_LNG }) { "a position out of range" }
    val length = SegmentGeometry.lengthMeters(line)
    val min = SegmentSportGroup.minMeters(sport, kind)
    require(length >= min && length <= SegmentSportGroup.MAX_METERS) {
        "a line of ${length.roundToLong()} m, outside $min to ${SegmentSportGroup.MAX_METERS} m"
    }
    if (kind == SegmentKind.TRACK) {
        require(SegmentGeometry.distanceMeters(line.first(), line.last()) <= SegmentTracks.CLOSE_METERS) { "a track that doesn't close" }
    }
    return line
}

/**
 * The live ([LIVE_STATUSES]) segments of [sport] and [kind] that [line] duplicates ([SegmentGeometry.duplicates]), earliest first indexed
 * first. With [before], a segment's own first-indexed time and URI, only those that came before it, so a segment never duplicates itself or
 * a later one. Candidates must have cells at both of the line's ends, since a duplicate's ends lie within its distance of them.
 */
internal fun JdbcTransaction.duplicatesOf(
    sport: String,
    kind: String,
    line: List<GeoPoint>,
    before: IndexOrder? = null,
): List<String> {
    fun near(point: GeoPoint) =
        SegmentCellIndex.select(SegmentCellIndex.segmentUri)
            .where { SegmentCellIndex.cell eq SegmentCells.cellOf(point.lat, point.lng) }
            .map { it[SegmentCellIndex.segmentUri] }
            .toSet()
    val nearBoth = near(line.first()) intersect near(line.last())
    if (nearBoth.isEmpty()) return emptyList()
    return Segments.select(Segments.uri, Segments.line, Segments.firstIndexedAt)
        .where {
            (Segments.uri inList nearBoth) and
                (Segments.sport eq sport) and
                (Segments.kind eq kind) and
                (Segments.status inList LIVE_STATUSES)
        }
        .orderBy(Segments.firstIndexedAt to SortOrder.ASC, Segments.uri to SortOrder.ASC)
        .filter { row -> before == null || earlier(IndexOrder(row[Segments.firstIndexedAt], row[Segments.uri]), before) }
        .filter { row -> SegmentGeometry.decodePolyline(row[Segments.line])?.let { SegmentGeometry.duplicates(line, it) } == true }
        .map { it[Segments.uri] }
}

/** Where a segment or dive site comes in the order duplicate checks settle ties by: when it was [firstIndexedAt], then its [uri]. */
internal data class IndexOrder(val firstIndexedAt: Long, val uri: String)

/** Whether [a] came before [b] in [IndexOrder]. */
internal fun earlier(a: IndexOrder, b: IndexOrder) =
    a.firstIndexedAt < b.firstIndexedAt || (a.firstIndexedAt == b.firstIndexedAt && a.uri < b.uri)

/**
 * Checks again each segment marked duplicate of one of [originals], which was deleted, archived or changed, earliest first indexed first,
 * so each in turn sees the ones before it settled. One that duplicates no other live segment becomes live ([liveStatus]: active for the
 * segment [importer]'s, else proposed) and is queued to be matched. Returns, for each of [originals] one of its duplicates became live in
 * place of, the earliest such duplicate.
 */
internal fun JdbcTransaction.recheckDuplicatesOf(
    originals: List<String>,
    jobs: SegmentJobs,
    now: Long,
    importer: Did?,
): Map<String, String> {
    if (originals.isEmpty()) return emptyMap()
    val promoted = mutableMapOf<String, String>()
    val duplicates =
        Segments.selectAll()
            .where { (Segments.status eq SegmentStatus.DUPLICATE) and (Segments.duplicateOf inList originals) }
            .orderBy(Segments.firstIndexedAt to SortOrder.ASC, Segments.uri to SortOrder.ASC)
            .toList()
            // A duplicate pin in effect holds it (segments/segment-pins); one whose target is gone leaves it to be checked like any other.
            .filter { statusPinOf(it[Segments.uri]) == null }
    for (row in duplicates) {
        val uri = row[Segments.uri]
        val line = SegmentGeometry.decodePolyline(row[Segments.line]) ?: continue
        val original =
            duplicatesOf(row[Segments.sport], row[Segments.kind], line, before = IndexOrder(row[Segments.firstIndexedAt], uri))
                .firstOrNull()
        Segments.update({ Segments.uri eq uri }) {
            it[status] = if (original != null) SegmentStatus.DUPLICATE else liveStatus(row[Segments.authorDid], importer)
            it[duplicateOf] = original
        }
        if (original == null) {
            jobs.enqueueSegment(uri, now)
            row[Segments.duplicateOf]?.let { promoted.putIfAbsent(it, uri) }
        }
    }
    return promoted
}

/**
 * A deleted segment: it, its cells, every effort on it and its name proposals and their votes go, and the segments that duplicated it are
 * checked again. An active one the [importer] didn't create is handed off first (segments/segment-handoffs), keeping its adopted names.
 */
internal fun JdbcTransaction.deleteSegment(uri: AtUri, jobs: SegmentJobs, now: Long, importer: Did?) =
    deleteSegments(listOf(uri.value), jobs, now, importer)

/** [author]'s segments, for a deleted account. */
internal fun JdbcTransaction.deleteSegmentsBy(author: Did, jobs: SegmentJobs, now: Long, importer: Did?) =
    deleteSegments(Segments.select(Segments.uri).where { Segments.authorDid eq author.value }.map { it[Segments.uri] }, jobs, now, importer)

private fun JdbcTransaction.deleteSegments(uris: List<String>, jobs: SegmentJobs, now: Long, importer: Did?) {
    if (uris.isEmpty()) return
    val staged = stageSegmentHandoffs(uris, importer, now)
    releaseHandoffsOf(uris, staged)
    deleteEfforts { segmentUri inList uris }
    val keep = staged + handedOff(uris)
    deleteSegmentNames(uris.filterNot { it in keep })
    deleteTrailDetails(uris.filterNot { it in keep })
    SegmentCellIndex.deleteWhere { segmentUri inList uris }
    dropRecordFeatures(uris)
    unpathSegments(uris)
    Segments.deleteWhere { Segments.uri inList uris }
    val promoted = recheckDuplicatesOf(uris, jobs, now, importer)
    linkPromoted(promoted)
    rederiveGroups(uris)
}

/**
 * Forgets a new or changed segment's terrain elevation and queues it to be sampled again (segments/segment-elevation): its line may have
 * changed, and sampling an unchanged one again gives the same values.
 */
private fun JdbcTransaction.resampleTerrain(uri: String, jobs: SegmentJobs, now: Long) {
    Segments.update({ Segments.uri eq uri }) {
        it[terrainGainM] = null
        it[terrainLossM] = null
    }
    jobs.enqueueElevation(uri, now)
}

private fun JdbcTransaction.replaceSegmentCells(uri: String, line: List<GeoPoint>) =
    replaceCells(SegmentCellIndex, SegmentCellIndex.segmentUri, SegmentCellIndex.cell, uri, SegmentCells.cellsOf(line))

/**
 * Replaces [key]'s rows in the cell table [table] ([owner] its key column, [cell] its 0.01° cell) with one per [cells]: the cells a
 * segment, a path, a dive site or a segment track passes through, so lookups by cell find it without reading every line.
 */
internal fun JdbcTransaction.replaceCells(table: Table, owner: Column<String>, cell: Column<Long>, key: String, cells: Iterable<Long>) {
    table.deleteWhere { owner eq key }
    table.batchInsert(cells) {
        this[cell] = it
        this[owner] = key
    }
}

/** Sets [line]'s bounding box, in degrees × 10^7, on [table]'s four columns that hold it: a segment's, a path's or a staged candidate's. */
internal fun UpdateBuilder<*>.setBox(line: List<GeoPoint>, table: BoxedLineTable) {
    this[table.minLatE7] = line.minOf { it.lat }.toE7()
    this[table.maxLatE7] = line.maxOf { it.lat }.toE7()
    this[table.minLngE7] = line.minOf { it.lng }.toE7()
    this[table.maxLngE7] = line.maxOf { it.lng }.toE7()
}
