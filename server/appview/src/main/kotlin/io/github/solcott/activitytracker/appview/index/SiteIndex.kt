@file:Suppress(
    "TooManyFunctions",
) // Indexing sites: kinds, moves, validation, the creation limit, statuses and duplicates, visits, deletes.

package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.api.SitePlace
import io.github.solcott.activitytracker.appview.api.countCreation
import io.github.solcott.activitytracker.appview.db.Labels
import io.github.solcott.activitytracker.appview.db.SegmentJobFailures
import io.github.solcott.activitytracker.appview.db.SegmentMatchJobs
import io.github.solcott.activitytracker.appview.db.SegmentNameProposals
import io.github.solcott.activitytracker.appview.db.SiteCells
import io.github.solcott.activitytracker.appview.db.SiteCreations
import io.github.solcott.activitytracker.appview.db.SiteMoves
import io.github.solcott.activitytracker.appview.db.SiteVenueFacilities
import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.db.SubjectHandoffs
import io.github.solcott.activitytracker.appview.db.likeStartsWith
import io.github.solcott.activitytracker.appview.db.withCellAmong
import io.github.solcott.activitytracker.appview.segments.SegmentJobs
import io.github.solcott.activitytracker.appview.segments.deleteSegmentNames
import io.github.solcott.activitytracker.appview.segments.isImporter
import io.github.solcott.activitytracker.appview.segments.recomputeCurrentName
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.DiveSiteRecord
import io.github.solcott.activitytracker.lexicon.app.ELEVATIONS
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteAccess
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteVenue
import io.github.solcott.activitytracker.lexicon.app.SiteWater
import io.github.solcott.activitytracker.lexicon.app.asSite
import io.github.solcott.activitytracker.lexicon.app.isWater
import io.github.solcott.activitytracker.lexicon.app.showsElevation
import io.github.solcott.activitytracker.lexicon.community.CalendarLocation
import io.github.solcott.activitytracker.lexicon.community.latE7
import io.github.solcott.activitytracker.lexicon.community.lngE7
import io.github.solcott.activitytracker.lexicon.graphemeCount
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentCells
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.pointE7
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert

// Indexing of `feed.site` records, and of `feed.diveSite` records not yet moved as sites of kind dive (sites/site-records,
// sites/site-kinds, sites/site-moves), from the repo only.

/** How many new sites, of every kind, one creator may have indexed in any [CREATION_WINDOW_MS]; the segment importer isn't limited. */
internal const val DAILY_SITE_LIMIT = 10L

/** A site row's centre. */
internal fun ResultRow.siteCentre() = pointE7(this[Sites.latE7], this[Sites.lngE7])

/**
 * The site record in [json], from [collection]: a `feed.site` as written, or a `feed.diveSite` as a `feed.site` of kind dive with the same
 * fields. Throws for anything that doesn't decode.
 */
internal fun siteRecordOf(collection: String, json: JsonObject): SiteRecord =
    if (collection == Nsid.FEED_DIVE_SITE) AtJson.decodeFromJsonElement(DiveSiteRecord.serializer(), json).asSite()
    else AtJson.decodeFromJsonElement(SiteRecord.serializer(), json)

/**
 * The record stored in a site row ([Sites.record]): a `feed.site`. A row indexed before sites had kinds holds a `feed.diveSite`, read as
 * kind dive.
 */
internal fun storedSiteRecord(text: String): SiteRecord {
    val json = AtJson.parseToJsonElement(text).jsonObject
    return if ("kind" in json) AtJson.decodeFromJsonElement(SiteRecord.serializer(), json)
    else AtJson.decodeFromJsonElement(DiveSiteRecord.serializer(), json).asSite()
}

/**
 * A site's [access] as stored and served (cave-dive-sites): its operator trimmed, and dropped when blank or over the lexicon's limits, as
 * an over-long attribution is; null when nothing is left.
 */
internal fun validAccess(access: SiteAccess?): SiteAccess? {
    access ?: return null
    val operator =
        access.operator?.trim()?.takeIf {
            it.isNotEmpty() && it.length <= SiteAccess.MAX_OPERATOR_LENGTH && graphemeCount(it) <= SiteAccess.MAX_OPERATOR_GRAPHEMES
        }
    return access.copy(operator = operator).takeIf { it.fee != null || it.permit != null || it.operator != null }
}

/**
 * [record]'s community geo as stored and served (sites/site-records): kept only while it reads as degrees and lies within the site's radius
 * of its integer centre, which stays the one indexed and matched on; null otherwise, so a disagreeing one is ignored.
 */
internal fun validLocation(record: SiteRecord): CalendarLocation.Geo? {
    val location = record.location ?: return null
    val lat = location.latE7
    val lng = location.lngE7
    return location.takeIf {
        lat != null && lng != null && SegmentGeometry.distanceMeters(pointE7(lat, lng), pointE7(record.lat, record.lng)) <= record.radius
    }
}

/** The `feed.diveSite` URI a `feed.site` at [uri] moves from: the same author and rkey. */
internal fun diveSiteUriOf(uri: AtUri): String? = uri.rkey?.let { AtUri.of(Did(uri.authority), Nsid.FEED_DIVE_SITE, it).value }

/** The site URI [uri] names now: the `feed.site` a moved `feed.diveSite` moved to, else [uri] itself (sites/site-moves). */
internal fun JdbcTransaction.movedSiteUri(uri: String): String =
    SiteMoves.select(SiteMoves.newUri).where { SiteMoves.oldUri eq uri }.firstOrNull()?.get(SiteMoves.newUri) ?: uri

/** Whether [uri] is a `feed.diveSite` that was moved to a `feed.site`. */
internal fun JdbcTransaction.isMovedSite(uri: String): Boolean = SiteMoves.select(SiteMoves.oldUri).where { SiteMoves.oldUri eq uri }.any()

/**
 * A site from [author]'s repo. Indexed only of a known kind ([SiteKinds]), with a valid name, centre and radius (within its kind's bounds)
 * and a known source; anything else is dropped like an undecodable record, as is a new site past its creator's [DAILY_SITE_LIMIT] (new ones
 * of every kind in the last day, deleted ones included; a move isn't new), unless [author] is the segment [importer], and a `feed.diveSite`
 * already moved. A `feed.site` whose author and rkey match an indexed `feed.diveSite` is a move: the site takes the new URI with everything
 * it had ([moveSite]). A new, re-kinded or moved site gets its status again (duplicate of the earliest live site of its kind within its
 * kind's duplicate distance of its centre, else [liveStatus]: active for the importer's, proposed for anyone else's), and a new, moved or
 * re-sized one loses its visits, which are matched again with the activities near it; the sites that duplicated its old centre are checked
 * again. A rename keeps its status: an adopted community name in effect stays its current name.
 */
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // The record, and where it's from; then each part of indexing it.
internal fun JdbcTransaction.upsertSite(
    json: JsonObject,
    author: Did,
    uri: AtUri,
    cid: String,
    jobs: SegmentJobs,
    now: Long,
    importer: Did? = null,
) {
    val collection = requireNotNull(uri.collection) { "a site URI with no collection" }
    val record = siteRecordOf(collection, json)
    val settings = requireNotNull(SiteKinds.of(record.kind)) { "unknown site kind ${record.kind}" }
    if (uri.collection == Nsid.FEED_DIVE_SITE) require(!isMovedSite(uri.value)) { "a dive site moved to a site" }
    val name = validName(record.name)
    requireValidSite(record, settings)
    val attribution = runCatching { validAttribution(record.attribution) }.getOrNull()

    var old = Sites.selectAll().where { Sites.uri eq uri.value }.firstOrNull()
    if (old == null && uri.collection == Nsid.FEED_SITE) {
        val from = diveSiteUriOf(uri)
        if (from != null && Sites.select(Sites.uri).where { Sites.uri eq from }.any()) {
            moveSite(from, uri.value, now)
            old = Sites.selectAll().where { Sites.uri eq uri.value }.firstOrNull()
        }
    }
    // Crags come from the importer alone: an athlete's isn't indexed (sites/crags).
    require(record.kind != SiteKind.CRAG || importer.isImporter(author)) { "only the importer publishes crags" }
    // So do venues (sites/venues).
    require(record.kind != SiteKind.VENUE || importer.isImporter(author)) { "only the importer publishes venues" }
    if (old == null && !importer.isImporter(author)) countCreation(SitePlace, author, uri.value, now)
    val centre = pointE7(record.lat, record.lng)
    val moved = old == null || old[Sites.latE7] != record.lat || old[Sites.lngE7] != record.lng || old[Sites.kind] != record.kind
    val resized = moved || old[Sites.radiusM] != record.radius
    val firstIndexed = old?.get(Sites.firstIndexedAt) ?: now
    val original = if (moved) siteDuplicatesOf(centre, record.kind, before = IndexOrder(firstIndexed, uri.value)).firstOrNull() else null
    val (status, duplicate) =
        siteStatusAfter(
            old,
            moved,
            original,
            live = liveStatus(author.value, importer),
            republished = isHandoffRecord(uri, author, importer),
        )
    val venue = validVenue(record)
    val facilitiesBefore =
        SiteVenueFacilities.select(SiteVenueFacilities.facility)
            .where { SiteVenueFacilities.siteUri eq uri.value }
            .map {
                it[SiteVenueFacilities.facility]
            }
    Sites.upsert {
        it[Sites.uri] = uri.value
        it[Sites.cid] = cid
        it[authorDid] = author.value
        it[Sites.name] = name.take(MAX_NAME_LENGTH)
        it[currentName] = name.take(MAX_NAME_LENGTH)
        it[Sites.record] =
            AtJson.encodeToString(
                SiteRecord.serializer(),
                record.copy(
                    name = name,
                    attribution = attribution,
                    access = validAccess(record.access),
                    location = validLocation(record),
                    // Climbing is read only on crags (sites/crags).
                    climbing = record.climbing.takeIf { record.kind == SiteKind.CRAG },
                    // Water is read only on surf and swim spots, held to the lexicon's bounds (sites/water-spots).
                    water = validWater(record),
                    // Venue details are read only on venues, held to the lexicon's bounds (sites/venues).
                    venue = venue,
                ),
            )
        it[latE7] = record.lat
        it[lngE7] = record.lng
        it[radiusM] = record.radius
        it[dataSource] = record.source.take(MAX_TOKEN_LENGTH)
        it[license] = record.license.take(MAX_TOKEN_LENGTH)
        it[Sites.status] = status
        it[duplicateOf] = duplicate
        it[firstIndexedAt] = firstIndexed
        it[indexedAt] = now
        it[kind] = record.kind
        it[Sites.collection] = collection
        it[elevationM] = record.elevation?.takeIf { m -> SiteKind.showsElevation(record.kind) && m in SiteRecord.ELEVATIONS }
    }
    replaceVenueFacilities(uri.value, venue)
    recomputeCurrentName(uri.value)
    handoffOnIndex(uri, author, importer, duplicate.takeIf { status == SegmentStatus.DUPLICATE })
    if (!resized) {
        // A venue whose facilities changed may no longer admit a visit's sport: place each visiting activity again (sites/venues).
        if (facilitiesBefore.toSet() != venue?.facilities.orEmpty().toSet()) {
            SiteVisits.select(SiteVisits.activityUri)
                .where { SiteVisits.siteUri eq uri.value }
                .withDistinct()
                .forEach {
                    jobs.enqueueVenue(it[SiteVisits.activityUri], now)
                }
        }
        return
    }
    replaceSiteCells(uri.value, centre, record.radius)
    rematchVisitsOf(listOf(uri.value), jobs, now)
    if (original == null) jobs.enqueueSite(uri.value, now)
    if (old != null && moved) recheckSiteDuplicatesOf(listOf(uri.value), jobs, now, importer)
}

/**
 * Moves the site indexed at [from], a `feed.diveSite`, to [to], the `feed.site` its creator rewrote it as (sites/site-moves): its row,
 * cells, creation entry, visits, duplicates' links, name proposals (and so their votes and adopted names), a handoff it took over, its
 * queued jobs and the jobs that gave up on it all take the new URI, and [from] is kept in [SiteMoves] so lookups and later records naming
 * it resolve to [to].
 */
internal fun JdbcTransaction.moveSite(from: String, to: String, now: Long) {
    Sites.update({ Sites.uri eq from }) { it[uri] = to }
    Sites.update({ Sites.duplicateOf eq from }) { it[duplicateOf] = to }
    SiteCells.update({ SiteCells.siteUri eq from }) { it[siteUri] = to }
    SiteCreations.update({ SiteCreations.siteUri eq from }) { it[siteUri] = to }
    SiteVisits.update({ SiteVisits.siteUri eq from }) { it[siteUri] = to }
    SegmentNameProposals.update({ SegmentNameProposals.segmentUri eq from }) { it[segmentUri] = to }
    SubjectHandoffs.update({ SubjectHandoffs.successorUri eq from }) { it[successorUri] = to }
    SiteMoves.update({ SiteMoves.newUri eq from }) { it[newUri] = to }
    copyLabels(from, to)
    val queued =
        SegmentMatchJobs.select(SegmentMatchJobs.kind)
            .where { SegmentMatchJobs.subjectUri eq from }
            .map { it[SegmentMatchJobs.kind] }
            .toSet()
    for (kind in queued) {
        SegmentMatchJobs.deleteWhere { (SegmentMatchJobs.kind eq kind) and (subjectUri eq from) }
        SegmentMatchJobs.upsert {
            it[SegmentMatchJobs.kind] = kind
            it[subjectUri] = to
            it[enqueuedAt] = now
            it[attempts] = 0
        }
    }
    rekeyJobFailures(from, to)
    SiteMoves.upsert {
        it[oldUri] = from
        it[newUri] = to
        it[movedAt] = now
    }
}

/** Moves the jobs that gave up on [from] ([SegmentJobFailures]) to [to], each replacing one of the same kind already there. */
private fun JdbcTransaction.rekeyJobFailures(from: String, to: String) {
    val failed =
        SegmentJobFailures.select(SegmentJobFailures.kind)
            .where { SegmentJobFailures.subjectUri eq from }
            .map {
                it[SegmentJobFailures.kind]
            }
    if (failed.isEmpty()) return
    SegmentJobFailures.deleteWhere { (subjectUri eq to) and (kind inList failed) }
    SegmentJobFailures.update({ SegmentJobFailures.subjectUri eq from }) { it[subjectUri] = to }
}

/**
 * Gives the site moved from [from] to [to] the labels its old record carries, so a take-down or `!hide` keeps applying after the move: at
 * any version, since the moved record has a new CID. A label that comes in later on the old URI follows it there too (`LabelStore`).
 */
private fun JdbcTransaction.copyLabels(from: String, to: String) {
    val labels = Labels.selectAll().where { Labels.uri eq from }.toList()
    for (label in labels) {
        Labels.upsert {
            it[src] = label[Labels.src]
            it[uri] = to
            it[value] = label[Labels.value]
            it[cid] = null
            it[cts] = label[Labels.cts]
            it[exp] = label[Labels.exp]
            it[indexedAt] = label[Labels.indexedAt]
        }
    }
}

/**
 * A site's status and the site it duplicates after an upsert: derived again for a new or [moved] one (duplicate of [original], else active
 * when it [republished] a handed-off site, sites/site-handoffs, else its author's [live] status), kept from [old] otherwise.
 */
private fun siteStatusAfter(
    old: ResultRow?,
    moved: Boolean,
    original: String?,
    live: String,
    republished: Boolean,
): Pair<String, String?> =
    when {
        old == null || moved ->
            when {
                original != null -> SegmentStatus.DUPLICATE
                republished -> SegmentStatus.ACTIVE
                else -> live
            } to original
        else -> old[Sites.status] to old[Sites.duplicateOf]
    }

/** Throws for a site indexing drops: a centre off the globe, a radius outside its kind's bounds, or an unknown source. */
private fun requireValidSite(record: SiteRecord, settings: SiteKindSettings) {
    require(validPositionE7(record.lat, record.lng)) { "a centre out of range" }
    require(record.radius in settings.radius) { "a radius of ${record.radius} m for a ${record.kind} site" }
    require(record.source in KNOWN_SOURCES) { "unknown source ${record.source}" }
}

private val KNOWN_SOURCES = setOf(SegmentSource.ATHLETE, SegmentSource.OSM, SegmentSource.AGENCY)

/**
 * The live ([LIVE_STATUSES]) sites of [kind] whose centre lies within its kind's duplicate distance of [centre], earliest first indexed
 * first. With [before], a site's own first-indexed time and URI, only those that came before it, so a site never duplicates itself or a
 * later one. None for a kind this AppView doesn't know.
 */
internal fun JdbcTransaction.siteDuplicatesOf(centre: GeoPoint, kind: String, before: IndexOrder? = null): List<String> {
    val meters = SiteKinds.of(kind)?.duplicateMeters ?: return emptyList()
    val near = SegmentCells.cellsOf(centre, meters.toDouble())
    val inCells = withCellAmong(SiteCells.siteUri, SiteCells.cell, near)
    return if (inCells.isEmpty()) {
        emptyList()
    } else {
        Sites.selectAll()
            .where { (Sites.uri inList inCells) and (Sites.kind eq kind) and (Sites.status inList LIVE_STATUSES) }
            .orderBy(Sites.firstIndexedAt to SortOrder.ASC, Sites.uri to SortOrder.ASC)
            .filter { row -> before == null || earlier(IndexOrder(row[Sites.firstIndexedAt], row[Sites.uri]), before) }
            .filter { SegmentGeometry.distanceMeters(it.siteCentre(), centre) <= meters }
            .map { it[Sites.uri] }
    }
}

/**
 * Checks again each site marked duplicate of one of [originals], which was deleted, archived or moved, earliest first indexed first, so
 * each in turn sees the ones before it settled. One that duplicates no other live site becomes live ([liveStatus]: active for the
 * [importer]'s, else proposed) and is matched with the activities near it. Returns, for each of [originals] one of its duplicates became
 * live in place of, the earliest such duplicate.
 */
internal fun JdbcTransaction.recheckSiteDuplicatesOf(
    originals: List<String>,
    jobs: SegmentJobs,
    now: Long,
    importer: Did?,
): Map<String, String> {
    if (originals.isEmpty()) return emptyMap()
    val promoted = mutableMapOf<String, String>()
    val duplicates =
        Sites.selectAll()
            .where { (Sites.status eq SegmentStatus.DUPLICATE) and (Sites.duplicateOf inList originals) }
            .orderBy(Sites.firstIndexedAt to SortOrder.ASC, Sites.uri to SortOrder.ASC)
            .toList()
    for (row in duplicates) {
        val uri = row[Sites.uri]
        val original =
            siteDuplicatesOf(row.siteCentre(), row[Sites.kind], before = IndexOrder(row[Sites.firstIndexedAt], uri)).firstOrNull()
        Sites.update({ Sites.uri eq uri }) {
            it[status] = if (original != null) SegmentStatus.DUPLICATE else liveStatus(row[Sites.authorDid], importer)
            it[duplicateOf] = original
        }
        if (original == null) {
            jobs.enqueueSite(uri, now)
            row[Sites.duplicateOf]?.let { promoted.putIfAbsent(it, uri) }
        }
    }
    return promoted
}

/**
 * Drops the visits to [sites] and queues their activities' tracks to be matched again, since each may now visit another site that places
 * it.
 */
internal fun JdbcTransaction.rematchVisitsOf(sites: List<String>, jobs: SegmentJobs, now: Long) {
    if (sites.isEmpty()) return
    val tracks = SiteVisits.select(SiteVisits.trackUri).where { SiteVisits.siteUri inList sites }.map { it[SiteVisits.trackUri] }
    rederivingHighlights {
        touchVisits { siteUri inList sites }
        SiteVisits.deleteWhere { siteUri inList sites }
    }
    tracks.distinct().forEach { jobs.enqueueTrack(it, now) }
}

/**
 * A deleted site: it, its cells, its visits and its name proposals, their votes and history go; its duplicates are checked again. An active
 * one the [importer] didn't create is handed off first (sites/site-handoffs), keeping its adopted names and the move it came from, if any.
 * The delete of a moved `feed.diveSite`, the second half of its move, removes nothing and hands nothing off (sites/site-moves).
 */
internal fun JdbcTransaction.deleteSite(uri: AtUri, jobs: SegmentJobs, now: Long, importer: Did? = null) {
    if (isMovedSite(uri.value)) return
    deleteSites(listOf(uri.value), jobs, now, importer)
}

/**
 * [author]'s sites, for a deleted account, and the moves they made, but for the moves of sites that were handed off: their old URIs keep
 * resolving through the move to the handoff's successor (sites/site-handoffs).
 */
internal fun JdbcTransaction.deleteSitesBy(author: Did, jobs: SegmentJobs, now: Long, importer: Did? = null) {
    deleteSites(
        Sites.select(Sites.uri).where { Sites.authorDid eq author.value }.map { it[Sites.uri] },
        jobs,
        now,
        importer,
    )
    val byAuthor = SiteMoves.oldUri like likeStartsWith("at://${author.value}/")
    val handedOff = handedOff(SiteMoves.select(SiteMoves.newUri).where { byAuthor }.map { it[SiteMoves.newUri] })
    SiteMoves.deleteWhere { byAuthor and not(newUri inList handedOff) }
}

private fun JdbcTransaction.deleteSites(uris: List<String>, jobs: SegmentJobs, now: Long, importer: Did?) {
    if (uris.isEmpty()) return
    val staged = stageSiteHandoffs(uris, importer, now)
    releaseHandoffsOf(uris, staged)
    rematchVisitsOf(uris, jobs, now)
    val keep = staged + handedOff(uris)
    deleteSegmentNames(uris.filterNot { it in keep })
    SiteCells.deleteWhere { siteUri inList uris }
    SiteVenueFacilities.deleteWhere { siteUri inList uris }
    Sites.deleteWhere { Sites.uri inList uris }
    // A handed-off site's move stays, so its old URI still finds the handoff (sites/site-moves, sites/site-handoffs).
    val dropMoves = uris.filterNot { it in keep }
    if (dropMoves.isNotEmpty()) SiteMoves.deleteWhere { newUri inList dropMoves }
    val promoted = recheckSiteDuplicatesOf(uris, jobs, now, importer)
    linkPromoted(promoted)
}

private fun JdbcTransaction.replaceSiteCells(uri: String, centre: GeoPoint, radius: Int) =
    replaceCells(SiteCells, SiteCells.siteUri, SiteCells.cell, uri, SegmentCells.cellsOf(centre, radius.toDouble()))

/** [record]'s water details when it is a surf or swim spot, held to the lexicon's bounds: at most 4 sports, each token at most 32 long. */
private fun validWater(record: SiteRecord): SiteWater? =
    record.water
        ?.takeIf { SiteKind.isWater(record.kind) }
        ?.let { water ->
            SiteWater(
                sports = water.sports?.take(SiteWater.MAX_SPORTS)?.map { it.take(MAX_WATER_TOKEN) },
                `break` = water.`break`?.take(MAX_WATER_TOKEN),
                water = water.water?.take(MAX_WATER_TOKEN),
            )
        }

private const val MAX_WATER_TOKEN = 32

/**
 * [record]'s venue details when it is a venue, held to the lexicon's bounds: 1 to 5 distinct facilities, each token at most 32 long, and a
 * pool length of 10 to 100 m, else none. A venue listing no facility keeps none, and admits nothing.
 */
private fun validVenue(record: SiteRecord): SiteVenue? =
    record.venue
        ?.takeIf { record.kind == SiteKind.VENUE }
        ?.let { venue ->
            val facilities = venue.facilities.map { it.take(MAX_WATER_TOKEN) }.distinct().take(SiteVenue.MAX_FACILITIES)
            SiteVenue(facilities = facilities, poolLength = venue.poolLength?.takeIf { it in MIN_POOL_LENGTH..SiteVenue.MAX_POOL_LENGTH })
        }
        ?.takeIf { it.facilities.isNotEmpty() }

/** The shortest pool length a venue may carry, in centimetres: the lexicon's `poolLength` minimum, which no generated constant states. */
private const val MIN_POOL_LENGTH = 1000

/** Replaces the facilities indexed for the site at [uri] with [venue]'s, for site search (sites/venues). */
private fun JdbcTransaction.replaceVenueFacilities(uri: String, venue: SiteVenue?) {
    SiteVenueFacilities.deleteWhere { siteUri eq uri }
    val facilities = venue?.facilities.orEmpty()
    if (facilities.isNotEmpty()) {
        SiteVenueFacilities.batchInsert(facilities, shouldReturnGeneratedValues = false) {
            this[SiteVenueFacilities.siteUri] = uri
            this[SiteVenueFacilities.facility] = it
        }
    }
}
