package io.github.solcott.activitytracker.app.explore

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.MapViewport
import io.github.solcott.activitytracker.app.browse.MapBrowse
import io.github.solcott.activitytracker.app.browse.areaAmenities
import io.github.solcott.activitytracker.app.browse.areaContent
import io.github.solcott.activitytracker.app.browse.nameResults
import io.github.solcott.activitytracker.app.browse.rememberMapBrowse
import io.github.solcott.activitytracker.app.browse.retry
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.app.segment.BrowseFilter
import io.github.solcott.activitytracker.app.segment.BrowseRow
import io.github.solcott.activitytracker.app.segment.BrowseSport
import io.github.solcott.activitytracker.app.segment.PathScreen
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.segment.SnowKind
import io.github.solcott.activitytracker.app.segment.SurfaceClass
import io.github.solcott.activitytracker.app.segment.withVerdict
import io.github.solcott.activitytracker.app.site.SiteScreen
import io.github.solcott.activitytracker.data.amenities.AmenityRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.location.PlaceLocator
import io.github.solcott.activitytracker.location.pointE7
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

@CircuitInject(ExploreScreen::class, SessionScope::class)
@Composable
fun ExplorePresenter(
    navigator: Navigator,
    segments: SegmentRepository,
    sites: SiteRepository,
    feed: FeedRepository,
    locator: PlaceLocator,
    units: UnitsRepository,
    amenities: AmenityRepository,
    clock: Clock,
): ExploreState {
    // Saveable, so the query (and with it the results) is still there on coming back from a place.
    val query = rememberTextFieldState()
    val trimmed = query.text.trim().toString()
    val searching = trimmed.isNotEmpty()
    // Where to open, once: the athlete's location, else where their latest activity with a map started, else nowhere.
    val browse = rememberMapBrowse(locator) { feed.latestOwnStart() }
    // As the query is: turning an Android phone keeps them.
    var kind by rememberSaveable { mutableStateOf<ExploreKind?>(null) }
    var filter by rememberSaveable(stateSaver = BrowseFilterSaver) { mutableStateOf(BrowseFilter()) }
    // The sport and surface are Trails & roads' alone: under any other kind they narrow nothing, and wait for the athlete to come back.
    val narrowing = if (kind == ExploreKind.TRAILS) filter else BrowseFilter()
    val groups = narrowing.groups
    val surface = narrowing.surface
    val reads = remember(segments, sites, kind, groups) { ExploreReads(segments, sites, kind, groups) }

    // The area's places, while no name is searched and the map is close enough. A new area keeps the last one's until it answers; a new
    // kind or sport drops them (ui/content-loading). The surface only hides rows, so changing it loads nothing.
    val loadedArea = key(kind, groups) { browse.areaContent(ExploreArea(), searching, kind, groups, load = reads::area) }
    // A section's row says what its flow reads now (segments/segment-browse), asked when the rows are made.
    val area = remember(loadedArea, surface) { loadedArea.mapContent { it.shownFor(surface, clock.now()) } }

    // Name results: a new query keeps the last results until it answers; a new scope, kind, sport or surface drops them.
    val results =
        key(browse.scope, kind, groups, surface) {
            browse.nameResults(trimmed, kind, groups, surface, idOf = ExplorePlace::key) { box, viewport, cursor ->
                val now = clock.now()
                reads.named(trimmed, box, viewport, cursor) { row -> row.withVerdict(now).takeIf { it.hasSurface(surface) } }
            }
        }

    // Typing lists something else, so the place chosen before it goes; not on coming back with the same query.
    var searched by rememberRetained { mutableStateOf(trimmed) }
    SideEffect(trimmed) {
        if (searched != trimmed) {
            searched = trimmed
            browse.clearSelection()
        }
    }

    val shown =
        remember(searching, results.state.items, area.data) {
            (if (searching) results.state.items else area.data.places.map { it.place }).toImmutableList()
        }
    val chosen = rememberChosen(browse, shown)
    val drawn = remember(shown, chosen) { shown.withChosen(chosen) }
    val mapLines =
        remember(drawn, searching, area.data) {
            (drawn.flatMap { it.mapLines() } + if (searching) emptyList() else area.data.lifts).toImmutableList()
        }
    val placeMarks = remember(drawn) { drawn.mapNotNull { it.mapMark() }.toImmutableList() }

    // The area's amenities at street zoom (places/amenities): marks only, never rows or counted in the heading.
    val unitSystem by units.units.collectAsState()
    val amenityKinds = remember(kind, groups) { ExploreAmenities.of(kind, groups) }
    val amenityRows = browse.areaAmenities(amenities, amenityKinds, unitSystem)

    fun open(uri: AtUri) {
        drawn.find { it.key == uri }?.let { navigator.goTo(it.page(groups)) }
    }

    fun narrow(change: () -> Unit) {
        change()
        browse.clearSelection()
    }

    return ExploreState(
        browse = browse.state(query, mapLines, amenityRows, placeMarks),
        kind = kind,
        filter = filter,
        area = area,
        results = results.state,
        chosen = chosen?.let { remember(it, searching, browse.viewport) { it.found(browse.viewport.takeUnless { searching }) } },
    ) { event ->
        when (event) {
            is ExploreEvent.Open -> open(event.uri)
            is ExploreEvent.TapRow ->
                browse.tapRow(
                    event.uri,
                    // Only a name result can lie off the map: every place an area lists is in it.
                    points = { if (searching) shown.find { it.key == event.uri }?.points() else null },
                    open = { open(event.uri) },
                )
            is ExploreEvent.KindChanged -> if (event.kind != kind) narrow { kind = event.kind }
            is ExploreEvent.SportChanged -> narrow { filter = filter.withSport(event.sport) }
            is ExploreEvent.SnowChanged -> narrow { filter = filter.withSnow(event.snow) }
            is ExploreEvent.SurfaceChanged -> narrow { filter = filter.withSurface(event.surface) }
            ExploreEvent.LoadMore -> results.loadMore()
            ExploreEvent.Retry -> browse.retry(searching, results)
        }
    }
}

/**
 * The place [browse] has selected: the one among [shown], as the latest answer has it, else as it was when last shown, so its card stays
 * while the map moves off it or the area loads again. Null with none selected, or one never shown.
 */
@Composable
private fun rememberChosen(browse: MapBrowse, shown: ImmutableList<ExplorePlace>): ExplorePlace? {
    var kept by rememberRetained { mutableStateOf<ExplorePlace?>(null) }
    val selected = browse.selected
    val chosen = remember(selected, shown, kept) { selected?.let { uri -> shown.find { it.key == uri } ?: kept?.takeIf { it.key == uri } } }
    SideEffect(chosen) { kept = chosen }
    return chosen
}

private val BrowseFilterSaver =
    listSaver<BrowseFilter, String?>(
        save = { listOf(it.sport?.name, it.snow?.name, it.surface?.name) },
        restore = { (sport, snow, surface) ->
            BrowseFilter(sport?.let(BrowseSport::valueOf), snow?.let(SnowKind::valueOf), surface?.let(SurfaceClass::valueOf))
        },
    )

/** This area with only the places [surface] lets through, each whitewater section's flow judged as of [now]. */
private fun ExploreArea.shownFor(surface: SurfaceClass?, now: Instant): ExploreArea =
    copy(
        places =
            places
                .filter { it.place.hasSurface(surface) }
                .map { it.copy(place = it.place.mapRow { row -> row.withVerdict(now) }) }
                .toImmutableList(),
    )

/** These with the [chosen] place, which stays drawn while the map is somewhere it isn't listed. */
private fun ImmutableList<ExplorePlace>.withChosen(chosen: ExplorePlace?): ImmutableList<ExplorePlace> =
    if (chosen == null || any { it.key == chosen.key }) this else (this + chosen).toImmutableList()

/** This place as chosen, with how far it is from the middle of [viewport], or with no distance for a name result. */
private fun ExplorePlace.found(viewport: MapViewport?): FoundPlace =
    FoundPlace(this, viewport?.let { metersTo(pointE7(it.centerLat, it.centerLng)) })

/** The page this place opens, a trail's on the sport browsed. */
private fun ExplorePlace.page(groups: List<String>?): Screen =
    when (this) {
        is ExplorePlace.Site -> SiteScreen(key.value)
        is ExplorePlace.Trail ->
            when (val row = row) {
                is BrowseRow.Path -> PathScreen(key.value, openSport(row, groups))
                is BrowseRow.Group -> SegmentScreen(key.value)
            }
    }

/** The sport group a Trail page opens on: the one browsed, or of several, the first the trail has. */
private fun openSport(row: BrowseRow.Path, groups: List<String>?): String? =
    groups?.singleOrNull() ?: groups?.let { browsed -> row.path.sports.firstOrNull { it in browsed } }
