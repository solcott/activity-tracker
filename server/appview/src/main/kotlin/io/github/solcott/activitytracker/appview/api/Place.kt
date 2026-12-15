package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.ActivityTierRow
import io.github.solcott.activitytracker.appview.db.PathSegments
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.RouteCreations
import io.github.solcott.activitytracker.appview.db.RouteTicks
import io.github.solcott.activitytracker.appview.db.Routes
import io.github.solcott.activitytracker.appview.db.SegmentCreations
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.SiteCreations
import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.index.CREATION_WINDOW_MS
import io.github.solcott.activitytracker.appview.index.DAILY_ROUTE_LIMIT
import io.github.solcott.activitytracker.appview.index.DAILY_SEGMENT_LIMIT
import io.github.solcott.activitytracker.appview.index.DAILY_SITE_LIMIT
import io.github.solcott.activitytracker.appview.segments.isImporter
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.alias
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select

// The rules segments and sites share as places athletes create, ride or visit, and search lists (segments/segment-records,
// sites/site-records): which are served to a viewer, which search lists to them, and NotFound for one that isn't served.

/**
 * A log of each creator's new places, for the daily limit of [dailyLimit] per [CREATION_WINDOW_MS] ([countCreation]): the [author], the new
 * place's [place] URI and when it was indexed ([at]). A delete doesn't touch it, so deleting a place frees no slot; the segment importer
 * isn't limited. [noun] names the places in the error past the limit.
 */
internal class Creations(
    val author: Column<String>,
    val place: Column<String>,
    val at: Column<Long>,
    val dailyLimit: Long,
    val noun: String,
)

/**
 * A table of places and the columns the shared rules read. [uses] is its table of uses (efforts on a segment, visits to a site), each
 * naming its place in [usePlace]; [used] is whether an athlete has a use of the outer query's place, which lists a proposed place to them;
 * [notFound] is the error a place that isn't served answers; [creations] logs new ones for the daily limit. The table is [uri]'s.
 */
@Suppress("LongParameterList") // The columns and rules each kind of place supplies.
internal class Place(
    val uri: Column<String>,
    val cid: Column<String>,
    val author: Column<String>,
    val status: Column<String>,
    val uses: ActivityTierRow,
    val usePlace: Column<String>,
    val used: (athlete: String) -> Op<Boolean>,
    val notFound: () -> XrpcError,
    val creations: Creations,
) {
    val table: Table
        get() = uri.table
}

internal val SegmentPlace =
    Place(
        Segments.uri,
        Segments.cid,
        Segments.authorDid,
        Segments.status,
        SegmentEfforts,
        SegmentEfforts.segmentUri,
        used = { athlete ->
            exists(
                SegmentEfforts.select(SegmentEfforts.id).where {
                    (SegmentEfforts.segmentUri eq Segments.uri) and (SegmentEfforts.authorDid eq athlete)
                },
            )
        },
        notFound = { notFound("Segment not found") },
        creations =
            Creations(SegmentCreations.authorDid, SegmentCreations.segmentUri, SegmentCreations.createdAt, DAILY_SEGMENT_LIMIT, "segments"),
    )

internal val SitePlace =
    Place(
        Sites.uri,
        Sites.cid,
        Sites.authorDid,
        Sites.status,
        SiteVisits,
        SiteVisits.siteUri,
        used = { athlete ->
            exists(
                SiteVisits.select(SiteVisits.activityUri).where {
                    (SiteVisits.siteUri eq Sites.uri) and (SiteVisits.authorDid eq athlete)
                },
            )
        },
        notFound = { notFound("Site not found") },
        creations =
            Creations(
                SiteCreations.authorDid,
                SiteCreations.siteUri,
                SiteCreations.createdAt,
                DAILY_SITE_LIMIT,
                "sites",
            ),
    )

/**
 * Climbing routes (climbing/route-records): their uses are ticks, so a proposed route is listed to its creator and to athletes who ticked
 * it or a route duplicating it (whose ticks count for it), at any tier.
 */
internal val RoutePlace =
    Place(
        Routes.uri,
        Routes.cid,
        Routes.authorDid,
        Routes.status,
        RouteTicks,
        RouteTicks.routeUri,
        used = { athlete ->
            val duplicates = Routes.alias("ticked_duplicates")
            val duplicating =
                duplicates.select(duplicates[Routes.uri]).where {
                    (duplicates[Routes.status] eq SegmentStatus.DUPLICATE) and (duplicates[Routes.duplicateOf] eq Routes.uri)
                }
            exists(
                RouteTicks.select(RouteTicks.activityUri).where {
                    (RouteTicks.authorDid eq athlete) and
                        ((RouteTicks.routeUri eq Routes.uri) or (RouteTicks.routeUri inSubQuery duplicating))
                },
            )
        },
        notFound = { notFound("Route not found") },
        creations = Creations(RouteCreations.authorDid, RouteCreations.routeUri, RouteCreations.createdAt, DAILY_ROUTE_LIMIT, "routes"),
    )

/**
 * Paths (trails and roads, segments/segment-paths) that are served: indexed only from the segment importer's repo and public, so the same
 * for every viewer, as [servedToAll] decides, the account served and the path record not taken down. Path search, path views, the paths a
 * segment lies on and the media redirect of a path's or section's photo all go through it.
 */
internal fun pathServed(): Op<Boolean> = servedToAll(Paths.authorDid, Paths.uri, Paths.cid)

/** The served paths ([pathServed]) each of [segments] lies on. */
internal fun servedPathsOf(segments: List<String>): Map<String, List<String>> =
    segments
        .inChunks { chunk ->
            PathSegments.join(Paths, JoinType.INNER, PathSegments.pathUri, Paths.uri)
                .select(PathSegments.segmentUri, PathSegments.pathUri)
                .where { (PathSegments.segmentUri inList chunk) and pathServed() }
                .map { it[PathSegments.segmentUri] to it[PathSegments.pathUri] }
        }
        .groupBy({ it.first }, { it.second })

/** Places served to [viewer]: not of an account that isn't served, nor taken down ([served]). */
internal fun Place.servedTo(viewer: Did?): Op<Boolean> = served(viewer, author, uri, cid)

/**
 * Uses of this kind of place ([Place.uses], joined to their activity in `activities`) that [viewer] may see on a board, a list or a count
 * (segments/segment-efforts, segment-leaderboards, sites/site-visits): admitted to the use's tier and to its activity's row ([visibleTo]),
 * neither the activity nor its athlete hidden from them by a label ([unhidden], as feeds leave them out; their own excepted), on a place
 * served to them ([servedTo]). Every effort, leaderboard, Mayors board, Regulars board and visit list or count goes through it;
 * [viewerSets] checks the viewer's follows and blocks as sets ([visibleTo]).
 */
internal fun Place.usesVisibleTo(viewer: Did?, viewerSets: Boolean = false): Op<Boolean> =
    uses.rowsVisibleTo(viewer, viewerSets) and
        listedActivityRows(viewer, viewerSets) and
        exists(table.select(uri).where { (uri eq usePlace) and servedTo(viewer) })

/**
 * Places search lists to [viewer] (a route page opens by the in-memory twin, `RouteViews.openTo`, which differs on purpose for duplicates
 * and archived routes; `RoutesTest` pins both): active ones, and proposed ones they created or have used ([Place.used]).
 */
internal fun Place.listedTo(viewer: Did?): Op<Boolean> {
    val active = status eq SegmentStatus.ACTIVE
    if (viewer == null) return active
    return active or ((status eq SegmentStatus.PROPOSED) and ((author eq viewer.value) or used(viewer.value)))
}

/**
 * Places a search or list shows [viewer]: served to them ([servedTo]), not hidden from them by a label ([unhidden]) and listed to them
 * ([listedTo]). Every place search, name search and segment group list goes through it.
 */
internal fun Place.shownInSearch(viewer: Did?): Op<Boolean> = servedTo(viewer) and unhidden(viewer, author, uri) and listedTo(viewer)

/** The status of the place at [place] when it's served to [viewer] ([servedTo]); [Place.notFound] when it isn't. */
internal fun JdbcTransaction.requireServedPlace(target: Place, viewer: Did?, place: String): String =
    target.table.select(target.status).where { (target.uri eq place) and target.servedTo(viewer) }.firstOrNull()?.get(target.status)
        ?: throw target.notFound()

/**
 * How many places [author] had indexed new (or, for segments, re-lined) in the [CREATION_WINDOW_MS] before [now], deleted ones included.
 */
internal fun JdbcTransaction.createdSince(target: Place, author: Did, now: Long): Long {
    val log = target.creations
    return log.author.table.select(log.at).where { (log.author eq author.value) and (log.at greater now - CREATION_WINDOW_MS) }.count()
}

/** Counts [author]'s new place at [uri] against their daily allowance, pruning entries past the window; throws once it's used up. */
internal fun JdbcTransaction.countCreation(target: Place, author: Did, uri: String, now: Long) {
    val log = target.creations
    require(createdSince(target, author, now) < log.dailyLimit) { "over the daily limit of new ${log.noun}" }
    log.author.table.deleteWhere { (log.author eq author.value) and (log.at lessEq now - CREATION_WINDOW_MS) }
    log.author.table.insert {
        it[log.author] = author.value
        it[log.place] = uri
        it[log.at] = now
    }
}

/** How many more new places [creator] may create today: always the whole allowance for the segment [importer]. */
internal fun JdbcTransaction.remainingCreations(target: Place, creator: Did, importer: Did?, now: Long): Int {
    val created = if (importer.isImporter(creator)) 0 else createdSince(target, creator, now)
    return (target.creations.dailyLimit - created).coerceAtLeast(0).toInt()
}
