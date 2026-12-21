package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.MapSegmentLine
import io.github.solcott.activitytracker.app.Reload
import io.github.solcott.activitytracker.app.amenity.AmenityCard
import io.github.solcott.activitytracker.app.amenity.AmenityCards
import io.github.solcott.activitytracker.app.amenity.AmenityMark
import io.github.solcott.activitytracker.app.amenity.AmenityPlace
import io.github.solcott.activitytracker.app.amenity.AmenityRow
import io.github.solcott.activitytracker.app.amenity.rememberAmenityPicks
import io.github.solcott.activitytracker.app.amenity.rememberAmenityRows
import io.github.solcott.activitytracker.app.amenity.rememberPlaceAmenities
import io.github.solcott.activitytracker.app.browse.MapSelection
import io.github.solcott.activitytracker.app.club.ClubEventScreen
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.links.ShareLinks
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberRetainedExtra
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.amenities.Amenity
import io.github.solcott.activitytracker.data.amenities.AmenityRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.segments.TrailReports
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetPathConditions
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.textfield.clearText
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlin.time.Clock
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentSet

/**
 * The Trail page (segments/path-page) for a signed-in athlete: the page [rememberPathPage] builds from the session's reads, the athlete's
 * own reports laid over the trail's conditions ([TrailReports.pathConditions]). Rows, photos and clubs open their pages.
 */
@CircuitInject(PathScreen::class, SessionScope::class)
@Composable
fun PathPresenter(
    screen: PathScreen,
    navigator: Navigator,
    segments: SegmentRepository,
    units: UnitsRepository,
    reports: TrailReports,
    amenities: AmenityRepository,
    clock: Clock,
    shareLinks: ShareLinks,
): PathState {
    val unitSystem by units.units.collectAsState()
    val reload = rememberReload()
    // Retained, so coming back from a segment shows the page at once; a retry reloads under it.
    val loaded = produceRetainedContentState<GetPath.Output?>(null, screen.uri, reload.key) { segments.pathOutcome(AtUri(screen.uri)) }
    // The trail's conditions are extra (segments/trail-reports): the page shows without them, and no error, when they fail to load.
    val rollUp =
        rememberRetainedExtra(screen.uri, reload.key) { runSuspendCatching { reports.pathConditions(AtUri(screen.uri)) }.getOrNull() }
    val alongFound = rememberPlaceAmenities(amenities, AtUri(screen.uri), reload.key)
    return rememberPathPage(
        PathSources(screen.uri, screen.sport, loaded, rollUp, alongFound, unitSystem, reload),
        clock = clock,
        navigator = navigator,
        shareLink = shareLinks.of(PathScreen(screen.uri)),
    ) { event ->
        when (event) {
            // The viewer places the official photos it leads with itself (segments/path-media): a rider's photo opens by its own index.
            is PathEvent.OpenPhoto -> navigator.goTo(TrailPhotosScreen(path = screen.uri, start = event.index))
            PathEvent.OpenOfficialPhoto -> navigator.goTo(TrailPhotosScreen(path = screen.uri, official = true))
            // A section's official photo leads the trail's photos, before the trail's own (segments/path-media).
            is PathEvent.OpenSectionPhoto -> navigator.goTo(TrailPhotosScreen(path = screen.uri, section = event.name, official = true))
            is PathEvent.Open -> navigator.goTo(SegmentScreen(event.uri.value))
            is PathEvent.OpenClub -> navigator.goTo(ClubScreen(event.did))
            is PathEvent.OpenWorkday -> ClubEventScreen.of(event.uri)?.let(navigator::goTo)
            else -> Unit
        }
    }
}

/**
 * What the Trail page reads, wherever it comes from: the path [uri] browse opened with [sport], its [loaded] answer, the trail's conditions
 * [rollUp] and what's along it [alongFound] (both extra, null when missing), in [units], reloaded by [reload].
 */
internal data class PathSources(
    val uri: String,
    val sport: String?,
    val loaded: ContentState<GetPath.Output?>,
    val rollUp: GetPathConditions.Output?,
    val alongFound: ImmutableList<Amenity>?,
    val units: UnitSystem,
    val reload: Reload,
)

/**
 * The Trail page (segments/path-page) over [sources], for a signed-in athlete and a viewer who isn't signed in alike: shows the path and
 * the segments on it, lists them one row per segment group, longest first, narrowed to the browse filter it was opened with until the
 * athlete shows every sport, and shares a selection between the map and the list as browse does ([MapSelection]). Rows in one of the path's
 * sections fold under it, expanded until the athlete collapses it; selecting a row's line expands its section. The search, filters and sort
 * (segments/path-filters) narrow and order the list and the map's lines; they're retained, so they last while the page is open, and a new
 * visit starts without them.
 */
@Composable
@Suppress("CyclomaticComplexMethod", "LongMethod") // One branch per page event; the choices are PathChoices'.
internal fun rememberPathPage(
    sources: PathSources,
    clock: Clock,
    navigator: Navigator,
    shareLink: String?,
    signedOut: SignedOutViewer? = null,
    /** Takes what leaves the page: a segment, a photo, a club, a work day and a sign-in ask. */
    leave: (PathEvent) -> Unit,
): PathState {
    val choices = rememberRetained { PathChoices(sources.sport) }
    val sport = choices.sport
    val filter = choices.filter
    val query = choices.query
    val unitSystem = sources.units
    val reload = sources.reload
    val selection = rememberRetained { MapSelection() }
    var collapsed by rememberRetained { mutableStateOf(persistentSetOf<String>()) }
    // Retained, not saved: a new visit opens with the Trail details folded (segments/trail-attributes).
    var detailsExpanded by rememberRetained { mutableStateOf(false) }
    // Retained, not saved: a new visit opens with the description folded (segments/path-media).
    var descriptionExpanded by rememberRetained { mutableStateOf(false) }
    var sectionTextsExpanded by rememberRetained { mutableStateOf(persistentSetOf<String>()) }
    // A new sport filter only regroups what loaded, so it never asks again.
    val loaded = sources.loaded
    val content =
        remember(loaded, sport) { ContentState(loaded.data?.let { contentOf(it, sport) } ?: PathContent(), loaded.origin, loaded.status) }

    // Once loaded, frame the whole path, once per path.
    val path = content.data.path
    var framed by rememberRetained { mutableStateOf<String?>(null) }
    SideEffect {
        if (path != null && framed != path.uri.value) {
            framed = path.uri.value
            selection.frame(path.lines.flatMap { SegmentGeometry.decodePolyline(it).orEmpty() })
        }
    }

    val options = remember(content.data, sport, unitSystem) { PathFilter.options(content.data, sport, unitSystem) }
    // Read in composition, so typing publishes a new state.
    val typed = query.text.toString()
    val shown = remember(content.data, filter, typed, sport, unitSystem) { filter.apply(content.data, typed, sport, unitSystem) }

    val zone = remember { TimeZones.device() }
    val rollUp = sources.rollUp
    val official = path?.officialStatus
    // The steward's word (segments/trail-updates) comes with the path, so it shows even while the roll-up is missing.
    val stewardship = path?.let { TrailStewardTexts.leading(it.landManager, it.stewardship, clock.now(), it.raceOrganizer) }
    val workday = path?.nextWorkday
    // A section's official status leads its card over the flow even without reports (segments/path-page, "Closed section").
    val sectionStatus = path?.kind == PathKind.RIVER && official != null
    val conditions =
        remember(rollUp, official, stewardship, workday, sectionStatus) {
            (rollUp ?: NO_REPORTS.takeIf { stewardship != null || workday != null || sectionStatus })?.let {
                PathConditionsTexts.card(it, clock.now(), zone, official, stewardship, workday)
            }
        }
    val closed = remember(conditions) { conditions?.segments.orEmpty().filter { it.closed }.map { it.uri }.toSet() }

    // A section's own line carries the downstream chevrons (segments/path-page; BrowseRow.mapSegmentLines), its segments drawn over it.
    val mapLines =
        remember(content.data.path, shown, closed) {
            (content.data.path?.let { BrowseRow.Path(it).mapSegmentLines() }.orEmpty().map { it.muted() } +
                    shown.groups.mapNotNull {
                        it.shown.mapSegmentLine()?.let { line -> if (line.uri in closed) line.copy(closed = true) else line }
                    })
                .toImmutableList()
        }

    // The profile's chart is built once per unit system; its stretches follow what the list shows and the selection.
    val profile = content.data.profile
    val profileBase = remember(profile, unitSystem) { profile?.chart(unitSystem) }
    val profileChart =
        remember(profileBase, shown, selection.selected, unitSystem) {
            profileBase?.let { base -> profile?.marked(base, shown.groups, selection.selected?.value, unitSystem) }
        }

    // A row the search or a filter hides is no longer selected; and a choice no row has any more, after the sport changed, drops.
    SideEffect {
        val selected = selection.selected
        if (selected != null && content.data.path != null && shown.groups.none { it.shown.uri == selected }) selection.selected = null
        val pruned = filter.pruned(options)
        if (content.data.path != null && pruned != filter) choices.filter = pruned
    }

    // What's along the trail is extra too (places/amenities): no card, and no error, until it loads or when it fails.
    val alongFound = sources.alongFound
    val amenityRows = rememberAmenityRows(alongFound, AmenityPlace.Trail, unitSystem, path?.lengthMeters?.toDouble())
    val picks = rememberAmenityPicks()
    // One selection with the segment rows: opening an amenity clears a selected row, and the page's own camera frames its mark. A paddle
    // line's rapids make their own card, sharing it (segments/path-page).
    val cards = remember(amenityRows) { AmenityCards.of(amenityRows) }
    val onAmenity = { row: AmenityRow? ->
        if (row != null) {
            selection.selected = null
            selection.reveal(row.point, AmenityMark.FOCUS_ZOOM)
        }
    }
    val rapidList = picks.list(cards.rapids, AmenityCard.Rapids, cardFocus = false, onSelected = onAmenity)
    val amenityList = picks.list(cards.along, AmenityCard.AlongTheWay, cardFocus = false, onSelected = onAmenity)

    fun open(uri: AtUri) = leave(PathEvent.Open(uri))

    /** Shows the row of [uri]: its section, when collapsed, expands. */
    fun reveal(uri: AtUri?) {
        val section = shown.sections.find { s -> s.rows.any { it.shown.uri == uri } }
        if (section != null) collapsed = collapsed.removing(section.name)
    }

    return PathState(
        content = content,
        sport = sport,
        filtered = shown.takeUnless { it === content.data },
        query = query,
        filter = filter,
        options = options,
        units = unitSystem,
        mapLines = mapLines,
        selected = selection.selected,
        camera = selection.camera,
        collapsed = collapsed,
        detailsExpanded = detailsExpanded,
        descriptionExpanded = descriptionExpanded,
        sectionTextsExpanded = sectionTextsExpanded,
        profileBase = profileBase,
        profileChart = profileChart,
        conditions = conditions,
        amenities = amenityList,
        raceOrganizer = path?.raceOrganizer?.let { TrailStewardTexts.raceOrganizerLine(it, clock.now(), zone) },
        rapids = rapidList,
        shareLink = shareLink,
        signedOut = signedOut,
    ) { event ->
        if (choices.on(event)) return@PathState
        // Selecting a segment row closes an open amenity (places/amenities).
        if ((event is PathEvent.Select && event.uri != null) || event is PathEvent.TapRow) picks.clear()
        when (event) {
            PathEvent.Back -> navigator.pop()
            PathEvent.Retry -> reload.retry()
            is PathEvent.ViewportChanged -> selection.viewportChanged(event.viewport)
            is PathEvent.Select -> {
                reveal(event.uri)
                selection.selected = event.uri
            }
            is PathEvent.ToggleSection ->
                collapsed = if (event.name in collapsed) collapsed.removing(event.name) else collapsed.adding(event.name)
            is PathEvent.SetAllSections ->
                collapsed = if (event.expanded) persistentSetOf() else shown.sections.map { it.name }.toPersistentSet()
            PathEvent.ToggleDetails -> detailsExpanded = !detailsExpanded
            PathEvent.ToggleDescription -> descriptionExpanded = !descriptionExpanded
            is PathEvent.ToggleSectionDescription ->
                sectionTextsExpanded =
                    if (event.name in sectionTextsExpanded) sectionTextsExpanded.removing(event.name)
                    else sectionTextsExpanded.adding(event.name)
            is PathEvent.TapRow ->
                if (event.uri == selection.selected) {
                    open(event.uri)
                } else {
                    val row = shown.groups.find { it.shown.uri == event.uri }
                    selection.selectRow(event.uri, row?.let { SegmentGeometry.decodePolyline(it.shown.record.line) })
                }
            else -> leave(event)
        }
    }
}

/**
 * The Trail page's sport, search and filter choices (segments/path-filters), retained with the page: they last while it's open, and a new
 * visit starts with none but the [sport] browse opened it with.
 */
@Stable
private class PathChoices(sport: String?) {
    var sport by mutableStateOf(sport)
    var filter by mutableStateOf(PathFilter())
    val query = textFieldStateOf("")

    /** Takes [event] when it's a choice: true when it was one. */
    fun on(event: PathEvent): Boolean {
        when (event) {
            is PathEvent.SportChanged -> sport = event.sport
            is PathEvent.ToggleLevel -> filter = filter.toggled(event.level.rating)
            is PathEvent.ToggleWay -> filter = filter.toggled(event.way)
            is PathEvent.ToggleLength -> filter = filter.toggled(event.length.band)
            is PathEvent.SortChanged -> filter = filter.copy(sort = event.sort.sort)
            PathEvent.ClearFilters -> {
                filter = filter.cleared()
                query.clearText()
            }
            else -> return false
        }
        return true
    }
}

/**
 * [output] as the page lists it: its segments as segment groups of [sport] (or every group), longest first, then by name, with the groups
 * whose shown segment is in one of the path's sections folded under it when it holds two or more (segments/path-page). Sections and the
 * other rows run together by their longest row, then by name.
 */
internal fun contentOf(output: GetPath.Output, sport: String?): PathContent {
    val listed = output.segments.filter { sport == null || it.record.sport == sport }
    val groups =
        SegmentGroupRow.of(listed, sport)
            .sortedWith(compareByDescending<SegmentGroupRow> { it.shown.distanceMeters }.thenBy { it.shown.currentName })
    val path = output.path
    val credit = creditOf(path.source, path.license, path.attribution)
    return PathContent(
        path,
        groups.toImmutableList(),
        credit,
        itemsOf(groups, output.sections, sport),
        PathProfile.of(output.profile, path.lines),
        output.leaders.toImmutableList(),
        // Each other source once, after the path's own (segments/path-page).
        path.credits
            .orEmpty()
            .mapNotNull { creditOf(it.source, it.license, it.attribution) }
            .distinct()
            .filter { it != credit }
            .toImmutableList(),
    )
}

/**
 * [groups], longest first, as list items: those in one of [sections] with another row folded under it, or with the section's media
 * (segments/path-page), the rest as rows.
 */
private fun itemsOf(groups: List<SegmentGroupRow>, sections: List<GetPath.SectionView>, sport: String?): ImmutableList<PathListItem> {
    val byName = sections.associateBy { it.name }
    val sectionOf = sections.flatMap { section -> section.segments.map { it to section.name } }.toMap()
    val bySection = groups.groupBy { sectionOf[it.shown.uri] }
    val items = groups.mapNotNull { group ->
        val section = sectionOf[group.shown.uri]?.let(byName::get)
        val rows = section?.let { bySection.getValue(it.name) }
        val media = section != null && (section.description != null || section.photo != null)
        when {
            rows == null || (rows.size < 2 && !media) -> PathListItem.Group(group)
            // A section is placed where its longest row would be.
            rows.first() === group ->
                PathListItem.Section(
                    section.name,
                    rows.toImmutableList(),
                    SegmentGroupRow.groupOf(rows.flatMap { it.members }, sport),
                    section.description,
                    section.photo,
                )
            else -> null
        }
    }
    return items.toImmutableList()
}

/** Path lines are drawn muted under the segments, as lifts are on browse, so they're never selected or highlighted. */
private fun MapSegmentLine.muted(): MapSegmentLine = copy(lift = true, rating = null)

/** A trail with no reports yet, so its steward's word still makes a card. */
private val NO_REPORTS = GetPathConditions.Output(segments = emptyList(), segmentCount = 0, photoCount = 0)
