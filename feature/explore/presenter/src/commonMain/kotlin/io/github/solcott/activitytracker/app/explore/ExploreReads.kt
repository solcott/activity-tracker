package io.github.solcott.activitytracker.app.explore

import io.github.solcott.activitytracker.app.MapViewport
import io.github.solcott.activitytracker.app.segment.BrowseRow
import io.github.solcott.activitytracker.app.segment.SegmentGroupRow
import io.github.solcott.activitytracker.app.segment.mapSegmentLine
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.lexicon.app.SearchPathNames
import io.github.solcott.activitytracker.lexicon.app.SearchSegments
import io.github.solcott.activitytracker.lexicon.app.SearchSiteNames
import io.github.solcott.activitytracker.lexicon.app.SearchSites
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.location.pointE7
import io.github.solcott.dataresult.Outcome
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.Page
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Explore's reads for one [kind] (null for All) and, under trails, the sport [groups] browsed (null for every one): trails and roads from
 * the segment queries and every other place from the site queries, side by side when both are wanted. When either fails the read has
 * failed, so a list never passes for the whole of an area it holds half of.
 */
internal class ExploreReads(
    private val segments: SegmentRepository,
    private val sites: SiteRepository,
    private val kind: ExploreKind?,
    private val groups: List<String>?,
) {
    private val readsTrails = kind == null || kind == ExploreKind.TRAILS
    private val siteKinds = kind?.siteKinds ?: SiteKind.all

    /** The places in [viewport], nearest its centre first. */
    suspend fun area(viewport: MapViewport): Outcome<ExploreArea> =
        both(
            trails = {
                segments.areaSegments(viewport.toSegmentBox(groups)).mapData {
                    // An AppView from before `sports` ignores it and serves every group: keep only the browsed ones.
                    val browsed = it.segments.filter { segment -> groups == null || segment.record.sport in groups }
                    trailArea(browsed, viewport, it.capped, groups?.singleOrNull(), it.paths)
                }
            },
            places = { sites.areaSites(viewport.toSiteBox(siteKinds)).mapData { siteArea(it.sites, viewport, it.capped) } },
        ) { trails, places ->
            when {
                trails == null -> places ?: ExploreArea()
                places == null -> trails
                else ->
                    ExploreArea(
                        (trails.places + places.places).nearestFirst().toImmutableList(),
                        trails.lifts,
                        trails.capped || places.capped,
                    )
            }
        }

    /**
     * A page of the places named like [q]: the next page of each search that has one, merged by how well each name matches, then by how
     * near it is to [viewport]'s centre. [row] narrows a trail's row, or leaves it out; a page that empties reads on.
     */
    suspend fun named(
        q: String,
        box: MapViewport?,
        viewport: MapViewport?,
        cursor: String?,
        row: (BrowseRow) -> BrowseRow?,
    ): Outcome<Page<ExplorePlace, Unit>> {
        val at = NameCursor.of(cursor)
        return both(
            wantsTrails = at.readsTrails,
            wantsPlaces = at.readsPlaces,
            trails = {
                // The AppView pages by result, a path or a segment group whole, so none spans two pages (segments/segment-paths).
                pageWithRows(at.trails) { from ->
                    segments.pathNamesPage(pathNameParams(q, box, groups, viewport, from)).mapData { page ->
                        Page(page.items.mapNotNull { rowOf(it, groups)?.let(row)?.let(ExplorePlace::Trail) }, page.meta, page.next)
                    }
                }
            },
            places = {
                sites.namesPage(siteNameParams(q, box, siteKinds, viewport, at.places)).mapData { page ->
                    Page(page.items.map(ExplorePlace::Site), page.meta, page.next)
                }
            },
        ) { trails, places ->
            val centre = viewport?.let { pointE7(it.centerLat, it.centerLng) }
            Page(
                mergeNamed(trails?.items.orEmpty(), places?.items.orEmpty(), q, centre),
                Unit,
                NameCursor.next(trails?.next, places?.next),
            )
        }
    }

    /** The reads this kind wants of [trails] and [places], together, then [merge]d; the first failure when either fails. */
    private suspend fun <A, B, R> both(
        trails: suspend () -> Outcome<A>,
        places: suspend () -> Outcome<B>,
        wantsTrails: Boolean = true,
        wantsPlaces: Boolean = true,
        merge: (A?, B?) -> R,
    ): Outcome<R> = coroutineScope {
        val first = if (readsTrails && wantsTrails) async { trails() } else null
        val second = if (siteKinds.isNotEmpty() && wantsPlaces) async { places() } else null
        val a = first?.await()
        val b = second?.await()
        when {
            a != null && a !is Outcome.Data -> a.mapData { merge(it, null) }
            b != null && b !is Outcome.Data -> b.mapData { merge(null, it) }
            a is Outcome.Data -> Outcome.Data(merge(a.data, (b as? Outcome.Data)?.data), a.origin)
            else -> checkNotNull(b) { "No places to read for $kind" }.mapData { merge(null, it) }
        }
    }
}

/** Where a merged name search reads on: each search's own cursor, null for its first page, and whether it has more. */
internal data class NameCursor(val trails: String?, val places: String?, val readsTrails: Boolean, val readsPlaces: Boolean) {
    companion object {
        private const val SEPARATOR = '\n'

        /** [cursor] as [next] wrote it; the first page of both for null. */
        fun of(cursor: String?): NameCursor {
            if (cursor == null) return NameCursor(null, null, readsTrails = true, readsPlaces = true)
            val trails = cursor.substringBefore(SEPARATOR).ifEmpty { null }
            val places = cursor.substringAfter(SEPARATOR).ifEmpty { null }
            return NameCursor(trails, places, readsTrails = trails != null, readsPlaces = places != null)
        }

        /** The cursor after pages whose own next ones are [trails] and [places]; null once neither has more. */
        fun next(trails: String?, places: String?): String? =
            if (trails == null && places == null) null else "${trails.orEmpty()}$SEPARATOR${places.orEmpty()}"
    }
}

/**
 * The page at [cursor] from [read], or while a page holds no rows but has a next, the next one, up to [MAX_EMPTY_PAGES] pages: a page the
 * client's filter empties shows nothing, so nothing would scroll to the end and ask for more.
 */
internal suspend fun <T, M> pageWithRows(cursor: String?, read: suspend (String?) -> Outcome<Page<T, M>>): Outcome<Page<T, M>> {
    var outcome = read(cursor)
    var reads = 1
    while (reads < MAX_EMPTY_PAGES) {
        val next = (outcome as? Outcome.Data)?.data?.takeIf { it.items.isEmpty() }?.next ?: break
        outcome = read(next)
        reads++
    }
    return outcome
}

/** The most name pages one read goes through while the surface filter leaves them empty. */
private const val MAX_EMPTY_PAGES = 5

/** The viewport's box, as `feed.searchSegments` asks for it: one group as `sport`, which every AppView knows; several as `sports`. */
private fun MapViewport.toSegmentBox(groups: List<String>?) =
    SearchSegments.Params(
        minLat = minLat,
        minLng = minLng,
        maxLat = maxLat,
        maxLng = maxLng,
        sport = groups?.singleOrNull(),
        sports = groups?.takeIf { it.size > 1 },
    )

/** The viewport's box, as `feed.searchSites` asks for it. */
private fun MapViewport.toSiteBox(kinds: List<String>) =
    SearchSites.Params(minLat = minLat, minLng = minLng, maxLat = maxLat, maxLng = maxLng, kinds = kinds)

/**
 * A path name search's parameters: the [box] it covers (This area's, or none for everywhere), and the map's centre to order by when there
 * is one.
 */
internal fun pathNameParams(
    q: String,
    box: MapViewport?,
    groups: List<String>?,
    viewport: MapViewport?,
    cursor: String?,
): SearchPathNames.Params =
    SearchPathNames.Params(
        q = q,
        minLat = box?.minLat,
        minLng = box?.minLng,
        maxLat = box?.maxLat,
        maxLng = box?.maxLng,
        nearLat = viewport?.centerLat,
        nearLng = viewport?.centerLng,
        sport = groups?.singleOrNull(),
        sports = groups?.takeIf { it.size > 1 },
        cursor = cursor,
    )

/** A site name search's parameters for [kinds], as [pathNameParams]. */
internal fun siteNameParams(
    q: String,
    box: MapViewport?,
    kinds: List<String>,
    viewport: MapViewport?,
    cursor: String?,
): SearchSiteNames.Params =
    SearchSiteNames.Params(
        q = q,
        minLat = box?.minLat,
        minLng = box?.minLng,
        maxLat = box?.maxLat,
        maxLng = box?.maxLng,
        nearLat = viewport?.centerLat,
        nearLng = viewport?.centerLng,
        kinds = kinds,
        cursor = cursor,
    )

/**
 * The area's trails and roads (segments/segment-browse): a row for each of [paths] its runs lie on, and one per segment group on none
 * (segments/segment-groups), each as near the viewport's centre as its nearest run, nearest first; and its lifts as map lines. A segment
 * group is shown as its first run of [sport] when one is chosen.
 */
internal fun trailArea(
    found: List<SegmentView>,
    viewport: MapViewport,
    capped: Boolean,
    sport: String? = null,
    paths: List<PathView> = emptyList(),
): ExploreArea {
    val centre = pointE7(viewport.centerLat, viewport.centerLng)
    val (lifts, runs) = found.partition { SegmentKind.of(it.record.kind) == SegmentKind.LIFT }
    val away = runs.associate { it.uri to it.metersTo(centre) }
    fun nearest(row: BrowseRow): Int =
        when (row) {
            is BrowseRow.Path -> row.groups.minOfOrNull { group -> group.members.minOf { away.getValue(it.uri) } } ?: Int.MAX_VALUE
            is BrowseRow.Group -> row.group.members.minOf { away.getValue(it.uri) }
        }
    return ExploreArea(
        places =
            // Nearest first before they're grouped, which shows each group as its first run.
            BrowseRow.of(runs.sortedWith(compareBy({ away.getValue(it.uri) }, { it.currentName })), paths, sport)
                .map { FoundPlace(ExplorePlace.Trail(it), nearest(it)) }
                .nearestFirst()
                .toImmutableList(),
        lifts = lifts.mapNotNull { it.mapSegmentLine() }.toImmutableList(),
        capped = capped,
    )
}

/** The area's sites, nearest the viewport's centre first. */
internal fun siteArea(found: List<SiteView>, viewport: MapViewport, capped: Boolean): ExploreArea {
    val centre = pointE7(viewport.centerLat, viewport.centerLng)
    return ExploreArea(
        places = found.map { FoundPlace(ExplorePlace.Site(it), it.metersTo(centre)) }.nearestFirst().toImmutableList(),
        capped = capped,
    )
}

/**
 * A name result as a row: a path, narrowed to the browsed group when there is one, or a segment group on none; null when it has none of
 * [groups], as an AppView from before `sports` may serve.
 */
private fun rowOf(result: SearchPathNames.Result, groups: List<String>?): BrowseRow? {
    val sport = groups?.singleOrNull()
    val path = result.path?.takeIf { path -> groups == null || path.sports.isEmpty() || path.sports.any { it in groups } }
    val members = result.group?.filter { groups == null || it.record.sport in groups }?.takeIf { it.isNotEmpty() }
    return path?.let { BrowseRow.Path(it, sport = sport) } ?: members?.let { BrowseRow.Group(SegmentGroupRow.groupOf(it, sport)) }
}
