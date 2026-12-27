@file:Suppress("TooManyFunctions") // Indexing routes and ticks: validation, the creation limit, statuses and duplicates, ticks, deletes.

package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.api.RoutePlace
import io.github.solcott.activitytracker.appview.api.countCreation
import io.github.solcott.activitytracker.appview.api.isMember
import io.github.solcott.activitytracker.appview.api.notRecording
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ListedTierRow
import io.github.solcott.activitytracker.appview.db.RouteTicks
import io.github.solcott.activitytracker.appview.db.Routes
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.db.dropListing
import io.github.solcott.activitytracker.appview.db.dropReplacedListing
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.segments.isImporter
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.GradeScale
import io.github.solcott.activitytracker.lexicon.app.RouteRecord
import io.github.solcott.activitytracker.lexicon.app.RouteSource
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.clampText
import io.github.solcott.activitytracker.lexicon.app.isSend
import io.github.solcott.activitytracker.lexicon.app.normalizedName
import io.github.solcott.activitytracker.lexicon.graphemeCount
import kotlin.time.Duration.Companion.days
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert

// Indexing of `feed.route` records from the repo only (climbing/route-records), and of the ticks activities and their details records
// list (climbing/route-ticks).

/** How many new routes one creator may have indexed in any [CREATION_WINDOW_MS]; the segment importer isn't limited. */
internal const val DAILY_ROUTE_LIMIT = 20L

/** How long an athlete's route may stay proposed before it is archived. */
internal val ROUTE_ARCHIVE_AFTER = 180.days

/** How many distinct climbers' ticks, of any visibility, make a proposed route active. */
internal const val ROUTE_ACTIVE_CLIMBERS = 2

private val KNOWN_ROUTE_SOURCES = setOf(RouteSource.ATHLETE, RouteSource.OSM)

private const val MAX_STYLE_LENGTH = 32

/**
 * A route from [author]'s repo. Indexed only with a valid name (trimmed, not empty, at most [RouteRecord.MAX_NAME_GRAPHEMES] graphemes), a
 * grade of at most [RouteRecord.MAX_GRADE_LENGTH] characters, a length and pitch count in range, a known source and a crag that is a
 * `feed.site`, not indexed as a site of another kind; anything else is dropped like an undecodable record, as is a new route past its
 * creator's [DAILY_ROUTE_LIMIT] unless [author] is the segment [importer]. A route whose crag isn't indexed (yet: a repo's routes may come
 * before its crags on a reindex) is kept but served only once the crag is. A new route, or one whose crag or name changed, gets its status
 * again: duplicate of the earliest live route at its crag with the same [RouteRecord.normalizedName], else active for the importer's and
 * proposed for anyone else's; the routes that duplicated it are checked again when it changed.
 */
@Suppress("LongParameterList") // The record and where it's from.
internal fun JdbcTransaction.upsertRoute(json: JsonObject, author: Did, uri: AtUri, cid: String, now: Long, importer: Did?) =
    rederivingHighlights {
        writeRoute(json, author, uri, cid, now, importer)
    }

@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // As [upsertRoute].
private fun JdbcTransaction.writeRoute(json: JsonObject, author: Did, uri: AtUri, cid: String, now: Long, importer: Did?) {
    val record = AtJson.decodeFromJsonElement(RouteRecord.serializer(), json)
    val name = record.name.trim()
    require(name.isNotEmpty()) { "an empty route name" }
    require(graphemeCount(name) <= RouteRecord.MAX_NAME_GRAPHEMES) { "a route name over ${RouteRecord.MAX_NAME_GRAPHEMES} graphemes" }
    val grade = record.grade?.trim()?.ifEmpty { null }
    require(grade == null || grade.length <= RouteRecord.MAX_GRADE_LENGTH) { "a grade over ${RouteRecord.MAX_GRADE_LENGTH} characters" }
    require(record.length == null || record.length in 1..RouteRecord.MAX_LENGTH) { "a length of ${record.length} m" }
    require(record.pitches == null || record.pitches in 1..RouteRecord.MAX_PITCHES) { "${record.pitches} pitches" }
    require(record.source in KNOWN_ROUTE_SOURCES) { "unknown source ${record.source}" }
    val crag = record.crag.uri
    require(crag.collection == Nsid.FEED_SITE && crag.rkey != null && crag.value.length <= MAX_URI_LENGTH) { "a crag that isn't a site" }
    val cragKind = Sites.select(Sites.kind).where { Sites.uri eq crag.value }.firstOrNull()?.get(Sites.kind)
    require(cragKind == null || cragKind == SiteKind.CRAG) { "a route under a $cragKind site" }

    val old = Routes.selectAll().where { Routes.uri eq uri.value }.firstOrNull()
    if (old == null && !importer.isImporter(author)) countCreation(RoutePlace, author, uri.value, now)
    val key = RouteRecord.normalizedName(name)
    val changed = old == null || old[Routes.cragUri] != crag.value || old[Routes.nameKey] != key
    val firstIndexed = old?.get(Routes.firstIndexedAt) ?: now
    val original = if (changed) routeDuplicatesOf(crag.value, key, IndexOrder(firstIndexed, uri.value)).firstOrNull() else null
    val status =
        when {
            !changed -> old[Routes.status]
            original != null -> SegmentStatus.DUPLICATE
            else -> liveStatus(author.value, importer)
        }
    val gradeSystem = record.gradeSystem?.take(MAX_STYLE_LENGTH)
    val (lat, lng) = record.lat to record.lng
    val placed = lat != null && lng != null && validPositionE7(lat, lng)
    val credit =
        record.credit?.trim()?.takeIf {
            it.isNotEmpty() && it.length <= RouteRecord.MAX_CREDIT_LENGTH && graphemeCount(it) <= RouteRecord.MAX_CREDIT_GRAPHEMES
        }
    Routes.upsert {
        it[Routes.uri] = uri.value
        it[Routes.cid] = cid
        it[authorDid] = author.value
        it[cragUri] = crag.value
        it[cragCid] = record.crag.cid.value.take(MAX_CID_LENGTH)
        it[Routes.name] = name.take(MAX_NAME_LENGTH)
        it[nameKey] = key.take(MAX_NAME_LENGTH)
        it[style] = record.style.take(MAX_STYLE_LENGTH)
        it[Routes.grade] = grade
        it[Routes.gradeSystem] = gradeSystem
        it[gradeIndex] = GradeScale.index(gradeSystem, grade)
        it[lengthM] = record.length
        it[pitches] = record.pitches
        it[Routes.status] = status
        it[duplicateOf] = if (changed) original else old[Routes.duplicateOf]
        it[Routes.record] =
            AtJson.encodeToString(
                RouteRecord.serializer(),
                record.copy(
                    name = name,
                    grade = grade,
                    gradeSystem = gradeSystem,
                    style = record.style.take(MAX_STYLE_LENGTH),
                    license = record.license.take(RouteRecord.MAX_LICENSE_LENGTH),
                    credit = credit,
                    lat = record.lat.takeIf { placed },
                    lng = record.lng.takeIf { placed },
                ),
            )
        it[firstIndexedAt] = firstIndexed
        it[indexedAt] = now
    }
    // Its grade is what sends of it, and of the routes duplicating it, are judged by (feed/activity-highlights).
    if (changed || old[Routes.grade] != grade || old[Routes.gradeSystem] != gradeSystem) touchSendsOf(listOf(uri.value))
    if (old != null && changed) recheckRouteDuplicatesOf(listOf(uri.value), importer)
}

private const val MAX_CID_LENGTH = 255

/**
 * The live ([LIVE_STATUSES]) routes at [crag] whose normalized name is [key], earliest first indexed first; with [before], only those that
 * came before it, so a route never duplicates itself or a later one. None for an empty key.
 */
internal fun JdbcTransaction.routeDuplicatesOf(crag: String, key: String, before: IndexOrder? = null): List<String> {
    if (key.isEmpty()) return emptyList()
    return Routes.select(Routes.uri, Routes.firstIndexedAt)
        .where { (Routes.cragUri eq crag) and (Routes.nameKey eq key) and (Routes.status inList LIVE_STATUSES) }
        .orderBy(Routes.firstIndexedAt to SortOrder.ASC, Routes.uri to SortOrder.ASC)
        .filter { row -> before == null || earlier(IndexOrder(row[Routes.firstIndexedAt], row[Routes.uri]), before) }
        .map { it[Routes.uri] }
}

/**
 * Checks again each route marked duplicate of one of [originals], which was deleted, archived or renamed, earliest first indexed first, so
 * each in turn sees the ones before it settled: one that duplicates no other live route becomes live ([liveStatus]).
 */
internal fun JdbcTransaction.recheckRouteDuplicatesOf(originals: List<String>, importer: Did?) {
    if (originals.isEmpty()) return
    rederivingHighlights { recheckDuplicates(originals, importer) }
}

private fun JdbcTransaction.recheckDuplicates(originals: List<String>, importer: Did?) {
    val duplicates =
        Routes.selectAll()
            .where { (Routes.status eq SegmentStatus.DUPLICATE) and (Routes.duplicateOf inList originals) }
            .orderBy(Routes.firstIndexedAt to SortOrder.ASC, Routes.uri to SortOrder.ASC)
            .toList()
    for (row in duplicates) {
        val uri = row[Routes.uri]
        val original =
            routeDuplicatesOf(row[Routes.cragUri], row[Routes.nameKey], IndexOrder(row[Routes.firstIndexedAt], uri)).firstOrNull()
        Routes.update({ Routes.uri eq uri }) {
            it[status] = if (original != null) SegmentStatus.DUPLICATE else liveStatus(row[Routes.authorDid], importer)
            it[duplicateOf] = original
        }
    }
    touchSendsOf(duplicates.map { it[Routes.uri] })
}

/** A deleted route: it goes, and the routes that duplicated it are checked again. Its ticks stay on their activities. */
internal fun JdbcTransaction.deleteRoute(uri: AtUri, importer: Did?) = deleteRoutes(listOf(uri.value), importer)

/** [author]'s routes, for a deleted account. */
internal fun JdbcTransaction.deleteRoutesBy(author: Did, importer: Did?) =
    deleteRoutes(Routes.select(Routes.uri).where { Routes.authorDid eq author.value }.map { it[Routes.uri] }, importer)

private fun JdbcTransaction.deleteRoutes(uris: List<String>, importer: Did?) {
    if (uris.isEmpty()) return
    rederivingHighlights {
        touchSendsOf(uris)
        uris.inChunks { chunk ->
            Routes.deleteWhere { Routes.uri inList chunk }
            emptyList<Unit>()
        }
        recheckRouteDuplicatesOf(uris, importer)
    }
}

/**
 * The route status pass (climbing/route-records), beside the sites': promotes every proposed route ticked by at least
 * [ROUTE_ACTIVE_CLIMBERS] distinct athletes (ticks of every visibility, on activities that take ticks, its duplicates' counting for it),
 * revealing nothing but the status; then archives those still proposed [ROUTE_ARCHIVE_AFTER] after they were first indexed and checks again
 * the routes that duplicated them.
 */
internal fun JdbcTransaction.updateRouteStatuses(now: Long, importer: Did?) {
    val proposed = Routes.select(Routes.uri).where { Routes.status eq SegmentStatus.PROPOSED }.map { it[Routes.uri] }
    if (proposed.isNotEmpty()) {
        val countsFor = duplicatesResolving(proposed)
        val climbers = mutableMapOf<String, MutableSet<String>>()
        countsFor.keys
            .inChunks { chunk ->
                RouteTicks.join(Activities, JoinType.INNER, RouteTicks.activityUri, Activities.uri)
                    .select(RouteTicks.routeUri, RouteTicks.authorDid)
                    .where { (RouteTicks.routeUri inList chunk) and ticksCounted() }
                    .withDistinct()
                    .map { it[RouteTicks.routeUri] to it[RouteTicks.authorDid] }
            }
            .forEach { (route, author) -> climbers.getOrPut(countsFor.getValue(route)) { mutableSetOf() } += author }
        val promoted = climbers.filterValues { it.size >= ROUTE_ACTIVE_CLIMBERS }.keys.toList()
        promoted.inChunks { chunk ->
            Routes.update({ (Routes.uri inList chunk) and (Routes.status eq SegmentStatus.PROPOSED) }) {
                it[status] = SegmentStatus.ACTIVE
            }
            emptyList<Unit>()
        }
    }
    val stale =
        Routes.select(Routes.uri)
            .where {
                (Routes.status eq SegmentStatus.PROPOSED) and (Routes.firstIndexedAt less now - ROUTE_ARCHIVE_AFTER.inWholeMilliseconds)
            }
            .map { it[Routes.uri] }
    if (stale.isEmpty()) return
    stale.inChunks { chunk ->
        Routes.update({ Routes.uri inList chunk }) { it[status] = SegmentStatus.ARCHIVED }
        emptyList<Unit>()
    }
    recheckRouteDuplicatesOf(stale, importer)
}

/** Each of [routes] and every route duplicating one of them, mapped to the one of [routes] it counts for. */
internal fun JdbcTransaction.duplicatesResolving(routes: Collection<String>): Map<String, String> {
    val counted = routes.associateWith { it }.toMutableMap()
    routes
        .toList()
        .inChunks { chunk ->
            Routes.select(Routes.uri, Routes.duplicateOf)
                .where { (Routes.status eq SegmentStatus.DUPLICATE) and (Routes.duplicateOf inList chunk) }
                .map { it[Routes.uri] to checkNotNull(it[Routes.duplicateOf]) }
        }
        .forEach { (duplicate, original) -> counted[duplicate] = original }
    return counted
}

/**
 * Ticks that count anywhere, over [RouteTicks] joined to their activity's row: on an activity that takes ticks (an outdoor climb,
 * [ActivityRecord.takesTicks]), never a recording shown under another activity or a member of a combined activity.
 */
internal fun ticksCounted(): Op<Boolean> =
    (Activities.sport eq Sport.CLIMB) and
        (Activities.subSport.isNull() or (Activities.subSport neq SubSport.INDOOR)) and
        notRecording() and
        not(isMember())

/**
 * Replaces the ticks [activity] lists in its [listing] record ([RouteTicks.SOURCE_RECORD] or [RouteTicks.SOURCE_DETAILS]) from
 * [placement]'s origin with [ticks] (climbing/route-ticks); null when the activity takes none. Untrusted: at most
 * [ActivityRecord.MAX_TICKS], each naming a `feed.route` URI that fits its column, with a result, its felt grade and note held to the
 * lexicon's limits. The activity record has one copy indexed, so its ticks replace every origin's, as its best efforts do.
 */
internal fun JdbcTransaction.replaceTicks(
    activity: AtUri,
    author: Did,
    placement: Placement,
    listing: String,
    ticks: List<Tick>?,
) {
    dropReplacedListing(RouteTicks, activity, placement, listing)
    val kept = boundedTicks(ticks).orEmpty().withIndex().filter { (_, tick) -> tick.result.isNotBlank() && namesRoute(tick) }
    RouteTicks.batchInsert(kept) { (position, tick) ->
        this[RouteTicks.activityUri] = activity.value
        this[RouteTicks.origin] = placement.origin
        this[RouteTicks.listedIn] = listing
        this[RouteTicks.tickIndex] = position
        this[RouteTicks.authorDid] = author.value
        this[RouteTicks.routeUri] = tick.route.uri.value
        this[RouteTicks.routeCid] = tick.route.cid.value.take(MAX_CID_LENGTH)
        this[RouteTicks.result] = tick.result
        this[RouteTicks.isSend] = TickResult.isSend(tick.result)
        this[RouteTicks.feltGrade] = tick.feltGrade
        this[RouteTicks.note] = tick.note
        this[RouteTicks.visibility] = placement.visibility
    }
}

private fun namesRoute(tick: Tick): Boolean =
    tick.route.uri.collection == Nsid.FEED_ROUTE && tick.route.uri.rkey != null && tick.route.uri.value.length <= MAX_URI_LENGTH

/** Drops the ticks [activity]'s details record at [origin] listed. */
internal fun JdbcTransaction.deleteDetailsTicks(activity: AtUri, origin: String) {
    dropListing(RouteTicks, activity, ListedTierRow.DETAILS, origin)
}

/**
 * A record's ticks held to the lexicon's limits, as stored and served: at most [ActivityRecord.MAX_TICKS], a result of at most 32
 * characters, a felt grade of at most [Tick.MAX_FELT_GRADE_LENGTH] (blank dropped) and a note of at most [Tick.MAX_NOTE_GRAPHEMES]
 * graphemes (blank dropped); null when none.
 */
internal fun boundedTicks(ticks: List<Tick>?): List<Tick>? =
    ticks
        ?.take(ActivityRecord.MAX_TICKS)
        ?.map { tick ->
            tick.copy(
                result = tick.result.take(MAX_RESULT_LENGTH),
                feltGrade = tick.feltGrade?.trim()?.ifEmpty { null }?.take(Tick.MAX_FELT_GRADE_LENGTH),
                note =
                    tick.note
                        ?.trim()
                        ?.ifEmpty { null }
                        ?.let { ActivityRecord.clampText(it, Tick.MAX_NOTE_GRAPHEMES).take(Tick.MAX_NOTE_LENGTH) },
            )
        }
        ?.ifEmpty { null }

private const val MAX_RESULT_LENGTH = 32

/** A route row's resolved URI: the route it duplicates, when it is a duplicate, else its own. */
internal fun ResultRow.resolvedRouteUri(): String =
    this[Routes.duplicateOf]?.takeIf { this[Routes.status] == SegmentStatus.DUPLICATE } ?: this[Routes.uri]
