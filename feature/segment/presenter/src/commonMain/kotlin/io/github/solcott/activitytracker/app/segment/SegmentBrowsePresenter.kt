package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.MapSegmentLine
import io.github.solcott.activitytracker.app.MapViewport
import io.github.solcott.activitytracker.app.browse.BrowseAmenityKinds
import io.github.solcott.activitytracker.app.browse.areaAmenities
import io.github.solcott.activitytracker.app.browse.areaContent
import io.github.solcott.activitytracker.app.browse.nameResults
import io.github.solcott.activitytracker.app.browse.rememberMapBrowse
import io.github.solcott.activitytracker.app.browse.retry
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.data.amenities.AmenityRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.lexicon.app.SearchPathNames
import io.github.solcott.activitytracker.lexicon.app.SearchSegments
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.PlaceLocator
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.pointE7
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.dataresult.Outcome
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.Page
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlinx.collections.immutable.toImmutableList

@CircuitInject(SegmentBrowseScreen::class, SessionScope::class)
@Composable
fun SegmentBrowsePresenter(
    navigator: Navigator,
    segments: SegmentRepository,
    feed: FeedRepository,
    locator: PlaceLocator,
    units: UnitsRepository,
    amenities: AmenityRepository,
    clock: Clock,
): SegmentBrowseState {
    // Saveable, so the query (and with it the results) is still there on coming back from a segment.
    val query = rememberTextFieldState()
    val trimmed = query.text.trim().toString()
    // Where to open, once: the athlete's location, else where their latest activity with a map started, else nowhere.
    val browse = rememberMapBrowse(locator) { feed.latestOwnStart() }
    // The sport chip (null for All), the kind of snow under Ski & snowboard, and the surface under the sports that have one.
    var filter by rememberRetained { mutableStateOf(BrowseFilter()) }
    val surface = filter.surface
    val groups = filter.groups
    // The one sport group rows are narrowed to and rated by, when only one is browsed.
    val narrowed = groups?.singleOrNull()

    // The area's segments, while no name is searched and the map is close enough. A new area keeps the last one's lines until it answers;
    // new sport groups drop them (ui/content-loading). The surface only hides rows, so changing it loads nothing.
    val loadedArea =
        key(groups) {
            browse.areaContent(AreaRuns(), searching = trimmed.isNotEmpty(), groups) { request ->
                segments.areaSegments(request.toSearchBox(groups)).mapData {
                    // An AppView from before `sports` ignores it and serves every group: keep only the browsed ones.
                    val browsed = it.segments.filter { segment -> groups == null || segment.record.sport in groups }
                    areaRunsOf(browsed, request, it.capped, narrowed, it.paths)
                }
            }
        }
    val area =
        remember(loadedArea, surface) {
            loadedArea.mapContent { runs ->
                // A section's row says what its flow reads now (segments/segment-browse), asked when the rows are made.
                val now = clock.now()
                runs.copy(
                    rows =
                        runs.rows
                            .filter { surface == null || it.row.hasSurface(surface) }
                            .map { it.copy(row = it.row.withVerdict(now)) }
                            .toImmutableList(),
                )
            }
        }

    // Name results: a new query keeps the last results until it answers; a new scope, sport groups or surface drop them.
    val results =
        key(browse.scope, groups, surface) {
            browse.nameResults(trimmed, groups, surface, idOf = BrowseRow::key) { box, viewport, cursor ->
                // The AppView pages by result, a path or a segment group whole, so none spans two pages (segments/segment-paths).
                // The surface is filtered here, so a page it empties reads on, else the list would stop with nothing to scroll to.
                pageWithRows(cursor) { at ->
                    segments.pathNamesPage(nameParams(trimmed, box, groups, viewport, at)).mapData { page ->
                        val now = clock.now()
                        Page(
                            page.items.mapNotNull { rowOf(it, groups)?.withVerdict(now) }.filter { it.hasSurface(surface) },
                            page.meta,
                            page.next,
                        )
                    }
                }
            }
        }

    val searching = trimmed.isNotEmpty()
    val mapLines =
        remember(searching, results.state.items, area.data) {
            if (searching) {
                    results.state.items.flatMap { it.mapSegmentLines() }
                } else {
                    area.data.rows.flatMap { it.row.mapSegmentLines() } + area.data.lifts
                }
                .toImmutableList()
        }

    // The sport group a Trail page opens on: the one browsed, or of several, the first the trail has.
    fun openSport(uri: AtUri): String? =
        narrowed
            ?: groups?.let { browsed ->
                val row = (results.state.items + area.data.rows.map { it.row }).find { it.key == uri } as? BrowseRow.Path
                row?.path?.sports?.firstOrNull { it in browsed }
            }

    // The area's amenities at street zoom (places/amenities): marks only, never rows or counted in the heading.
    val unitSystem by units.units.collectAsState()
    // Rapids, put-ins, take-outs and portages only under All or Paddle (segments/segment-browse).
    val amenityKinds = remember(groups) { BrowseAmenityKinds.trailsAndRoads(groups) }
    val amenityRows = browse.areaAmenities(amenities, amenityKinds, unitSystem)

    return SegmentBrowseState(
        browse = browse.state(query, mapLines, amenityRows),
        sport = filter.sport,
        snow = filter.snow,
        surface = surface,
        area = area,
        results = results.state,
    ) { event ->
        when (event) {
            SegmentBrowseEvent.Back -> navigator.pop()
            is SegmentBrowseEvent.Open -> navigator.goTo(screenOf(event.uri, openSport(event.uri)))
            is SegmentBrowseEvent.TapRow ->
                browse.tapRow(
                    event.uri,
                    points = {
                        // Only a name result can lie off the map: every row an area lists crosses it.
                        val row = if (searching) results.state.items.find { it.key == event.uri } else null
                        row?.points()
                    },
                    open = { navigator.goTo(screenOf(event.uri, openSport(event.uri))) },
                )
            SegmentBrowseEvent.LoadMore -> results.loadMore()
            SegmentBrowseEvent.Retry -> browse.retry(searching, results)
            is SegmentBrowseEvent.SportChanged -> filter = filter.withSport(event.sport)
            is SegmentBrowseEvent.SnowChanged -> filter = filter.withSnow(event.snow)
            is SegmentBrowseEvent.SurfaceChanged -> filter = filter.withSurface(event.surface)
        }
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

/** The viewport's box, as `feed.searchSegments` asks for it. */
private fun MapViewport.toSearchBox(groups: List<String>?) =
    SearchSegments.Params(
        minLat = minLat,
        minLng = minLng,
        maxLat = maxLat,
        maxLng = maxLng,
        sport = groups?.singleOrNull(),
        sports = groups?.takeIf { it.size > 1 },
    )

/**
 * A name search's parameters: the [box] it covers (This area's, or none for everywhere), and the map's centre to order by when there is
 * one. Without a map (web), everywhere and by match alone.
 */
internal fun nameParams(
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
        // One group as `sport`, which every AppView knows; several as `sports`.
        sport = groups?.singleOrNull(),
        sports = groups?.takeIf { it.size > 1 },
        cursor = cursor,
    )

/**
 * The area's rows (segments/segment-browse): a trail or road ([paths]) for each one its runs lie on, and a row per segment group on none
 * (segments/segment-groups), each as near the viewport's centre as its nearest run, nearest first; and its lifts as map lines. A segment
 * group is shown as its first run of [sport] when one is chosen.
 */
internal fun areaRunsOf(
    found: List<SegmentView>,
    viewport: MapViewport,
    capped: Boolean,
    sport: String? = null,
    paths: List<PathView> = emptyList(),
): AreaRuns {
    val centre = pointE7(viewport.centerLat, viewport.centerLng)
    val (lifts, runs) = found.partition { SegmentKind.of(it.record.kind) == SegmentKind.LIFT }
    val away = runs.associate { it.uri to metersTo(it, centre) }
    fun nearest(row: BrowseRow): Int =
        when (row) {
            is BrowseRow.Path -> row.groups.minOfOrNull { group -> group.members.minOf { away.getValue(it.uri) } } ?: Int.MAX_VALUE
            is BrowseRow.Group -> row.group.members.minOf { away.getValue(it.uri) }
        }
    return AreaRuns(
        rows =
            runs
                .sortedWith(compareBy<SegmentView> { away.getValue(it.uri) }.thenBy { it.currentName })
                .let { BrowseRow.of(it, paths, sport) }
                .map { row -> BrowsedRow(row, nearest(row)) }
                .sortedWith(compareBy(BrowsedRow::metersAway).thenBy { it.row.sortName })
                .toImmutableList(),
        lifts = lifts.mapNotNull { it.mapSegmentLine() }.toImmutableList(),
        capped = capped,
    )
}

/** How close [segment]'s line comes to [centre], to its nearest point; unknown lines sort last. */
private fun metersTo(segment: SegmentView, centre: GeoPoint): Int =
    SegmentGeometry.decodePolyline(segment.record.line)?.minOfOrNull { SegmentGeometry.distanceMeters(it, centre) }?.roundToInt()
        ?: Int.MAX_VALUE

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

/** The page [uri] opens: a path's Trail page, narrowed to [sport], or a segment's page. */
private fun screenOf(uri: AtUri, sport: String?): Screen =
    if (uri.collection == Nsid.FEED_PATH) PathScreen(uri.value, sport) else SegmentScreen(uri.value)

/** What a row is ordered by among equally near ones. */
private val BrowseRow.sortName: String
    get() =
        when (this) {
            is BrowseRow.Path -> path.name
            is BrowseRow.Group -> group.shown.currentName
        }

/** [this] row's lines as the browse map draws them, each keyed by the row: a path's pieces, or a group's shown segment's line. */
internal fun BrowseRow.mapSegmentLines(): List<MapSegmentLine> =
    when (this) {
        is BrowseRow.Path ->
            path.lines.mapNotNull { piece ->
                mapLine(piece)?.let { MapSegmentLine(key.value, it, rating = rating, downstream = path.kind == PathKind.RIVER) }
            }
        is BrowseRow.Group -> listOfNotNull(group.shown.mapSegmentLine())
    }

/** Every position of [this] row's line, for framing it on the map. */
private fun BrowseRow.points(): List<GeoPoint>? =
    when (this) {
        is BrowseRow.Path -> path.lines.flatMap { SegmentGeometry.decodePolyline(it).orEmpty() }.takeIf { it.isNotEmpty() }
        is BrowseRow.Group -> SegmentGeometry.decodePolyline(group.shown.record.line)
    }

/** [this] segment as the browse map draws it; null when its line doesn't decode. */
internal fun SegmentView.mapSegmentLine(): MapSegmentLine? =
    mapLine(record.line)?.let {
        MapSegmentLine(uri.value, it, lift = SegmentKind.of(record.kind) == SegmentKind.LIFT, rating = TrailRating.of(this))
    }
