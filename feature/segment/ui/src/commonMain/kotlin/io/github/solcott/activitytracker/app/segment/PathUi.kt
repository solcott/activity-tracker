package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.MapInsets
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MapBrowseHover
import io.github.solcott.activitytracker.app.ui.MapSheetDetent
import io.github.solcott.activitytracker.app.ui.MapSheetLayout
import io.github.solcott.activitytracker.app.ui.PlacePageLayout
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.SegmentsMap
import io.github.solcott.activitytracker.app.ui.SelectableRow
import io.github.solcott.activitytracker.app.ui.ShareLinkAction
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppChartPanel
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.adaptive.tabular
import io.github.solcott.activitytracker.app.ui.amenityCardItems
import io.github.solcott.activitytracker.app.ui.amenityItemKeys
import io.github.solcott.activitytracker.app.ui.amenityRowKey
import io.github.solcott.activitytracker.app.ui.bringToTop
import io.github.solcott.activitytracker.app.ui.chart.LineChartUi
import io.github.solcott.activitytracker.app.ui.mapBrowseHover
import io.github.solcott.activitytracker.app.ui.mapSheetLead
import io.github.solcott.activitytracker.app.ui.placeListRoom
import io.github.solcott.activitytracker.app.ui.reducesMotion
import io.github.solcott.activitytracker.app.ui.rememberMapBrowseHover
import io.github.solcott.activitytracker.app.ui.rememberMapSheetState
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.location.GeoPoint
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet

/**
 * The Trail page (segments/path-page): the path's sign (ui/card-pages) heading its list, which ends with its credit, its line with its
 * segments over it, and its segment groups, longest first. On a phone the list is a sheet over the map that drags between three heights
 * ([MapSheetLayout]), on a wider window it is beside the map, and on web, which has no map, the list alone. The map and the list share a
 * selection as browse's do, and the row or line under a mouse pointer is this UI's own. The search and filters (segments/path-filters) sit
 * in the header, over the list on every width.
 */
@CircuitInject(PathScreen::class, SessionScope::class)
@Composable
fun PathUi(state: PathState, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    val hover = rememberMapBrowseHover()
    // Where the profile's readout is along the chart, which the map marks (segments/path-profile); null while it isn't showing.
    var scrubbed by remember { mutableStateOf<Double?>(null) }
    val sheet = rememberMapSheetState()
    var wasDocked by remember { mutableStateOf(false) }
    // Keyed on the selection alone: collapsing or expanding another section leaves the list where it is. A selection that expands its
    // section changes both at once, so the row's index here is already the expanded one.
    val reduced = reducesMotion()
    LaunchedEffect(state.selected) {
        val selected = state.selected?.value ?: return@LaunchedEffect
        val index = visibleKeys(state).indexOf(selected)
        // A selection made on the map raises a phone's lowered sheet so its row shows.
        if (sheet.detent == MapSheetDetent.Peek) sheet.moveTo(MapSheetDetent.Middle)
        // The profile and header rows come first.
        if (index >= 0) listState.bringToTop(index + HEADER_ROWS, reduced = reduced)
    }
    // An amenity opened on the map raises the sheet and scrolls its row into view, as a segment row does (places/amenities).
    val amenity = state.rapids?.selectedRow ?: state.amenities?.selectedRow
    LaunchedEffect(amenity?.id) {
        val row = amenity ?: return@LaunchedEffect
        val index = visibleKeys(state).indexOf(amenityRowKey(row))
        if (sheet.detent == MapSheetDetent.Peek) sheet.moveTo(MapSheetDetent.Middle)
        if (index >= 0) listState.bringToTop(index + HEADER_ROWS, reduced = reduced)
    }
    AppScaffold(
        modifier = modifier,
        topBar = {
            // The sign names it (ui/card-pages); the bar keeps the name for screen readers.
            AppTopBar(
                title = (state.path?.name ?: PathTexts.title.string()),
                onBack = { state.eventSink(PathEvent.Back) },
                titleShown = false,
                actions = { ShareLinkAction(state.shareLink) },
            )
        },
    ) { padding ->
        val retry = { state.eventSink(PathEvent.Retry) }
        ContentStateLayout(state.content, UiError.Kind.LoadPath, onRetry = retry, contentPadding = padding) {
            // The profile (segments/path-profile): docked under the map beside the list when wide, else the list's first row, so
            // everything under a phone's map scrolls together.
            val profile = @Composable { PathProfileChart(state, hover, onScrub = { scrubbed = it }) }
            // The map sits beside the list from a medium width (segments/path-page: only a narrow window draws the sheet).
            PlacePageLayout(
                sign = state.sign(LocalUnitSystem.current),
                map = { m, covered -> PathMap(state, hover, state.profilePoint(scrubbed), covered, m) },
                list = { m, inSheet ->
                    // The page's first showing isn't a move, so a selection it opens on still scrolls to its row.
                    SideEffect(inSheet) {
                        if (inSheet && wasDocked) listState.openOnProfile()
                        wasDocked = !inSheet
                    }
                    if (inSheet) PathList(state, listState, hover, m, profile) else PathList(state, listState, hover, m)
                },
                modifier = Modifier.fillMaxSize().padding(padding),
                besideFrom = WindowWidth.Medium,
                sheetState = sheet,
                docked = profile,
            )
        }
    }
}

/**
 * Opens a list at its top on its profile once a narrowed window has moved the profile into it from under the map. Its row there was empty,
 * so the list rested on the header, and would keep the header at the top with the profile scrolled off above it.
 */
private fun LazyListState.openOnProfile() {
    if (firstVisibleItemIndex < HEADER_ROWS && firstVisibleItemScrollOffset == 0) requestScrollToItem(0)
}

/**
 * The trail's elevation profile (segments/path-profile), its listed rows' stretches marked under it and the selected or hovered one shaded;
 * nothing without a profile. [onScrub] hears where its readout is, for the map's marker.
 */
@Composable
private fun PathProfileChart(state: PathState, hover: MapBrowseHover, onScrub: (Double?) -> Unit) {
    val hovered = hover.uri
    val chart = remember(state.profileChart, state.profileBase, hovered) { state.profileChart(hovered) } ?: return
    // More room below than above, so the distance labels don't sit on the pane's edge, and a gap under the title, so the top height
    // label doesn't touch it.
    Column(
        Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp).testTag(TestTags.PATH_PROFILE),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppGroupHeader(state.profileTitle.string(), top = 0.dp, inset = 0.dp)
        // How much it climbs, which the sign leaves to the profile (segments/path-profile).
        state.climb(LocalUnitSystem.current)?.let {
            Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AppChartPanel { LineChartUi(chart, height = PROFILE_HEIGHT, onScrub = onScrub) }
    }
}

@Composable
private fun PathMap(state: PathState, hover: MapBrowseHover, marker: GeoPoint?, coveredBottom: Dp, modifier: Modifier = Modifier) {
    SegmentsMap(
        state.mapLines,
        selected = state.selected?.value,
        camera = state.camera,
        onViewport = { state.eventSink(PathEvent.ViewportChanged(it)) },
        onSelect = { uri -> state.eventSink(state.selectEvent(uri)) },
        modifier = modifier,
        hovered = hover.uri,
        onHover = { hover.uri = it },
        hoveredLines = state.sections.find { it.key == hover.uri }?.lineUris?.toImmutableSet() ?: persistentSetOf(),
        marker = marker,
        covered = MapInsets(bottom = coveredBottom.value.toDouble()),
        // What's along the trail (places/amenities): a tap on a disc opens its row.
        marks = state.amenityMarks,
        onMark = state::selectMark,
    )
}

/**
 * The keys of the list's items below its header, in order, as [PathList] lays them out: the rapids' and amenities' cards, the details, the
 * refresh status, then the rows, a collapsed section's rows left out.
 */
private fun visibleKeys(state: PathState): List<String> =
    amenityItemKeys(state.rapids) +
        amenityItemKeys(state.amenities) +
        listOf(DETAILS_KEY, REFRESH_KEY) +
        state.items.flatMap { item ->
            when (item) {
                is PathListItem.Group -> listOf(item.key)
                is PathListItem.Section ->
                    listOf(item.key) + if (state.isExpanded(item)) item.rows.map { it.shown.uri.value } else emptyList()
            }
        }

@Composable
private fun PathList(
    state: PathState,
    listState: LazyListState,
    hover: MapBrowseHover,
    modifier: Modifier = Modifier,
    profile: (@Composable () -> Unit)? = null,
) {
    val units = LocalUnitSystem.current
    // What follows the header sits right under the sign when nothing comes before it, else a group's gap below.
    val opens = state.headerIsEmpty && (profile == null || state.profileChart == null)
    LazyColumn(modifier, state = listState, contentPadding = PaddingValues(bottom = placeListRoom(inSheet = profile != null))) {
        // Always a row, empty while the profile is docked under the map, so the rows after it keep their indexes (HEADER_ROWS).
        // The middle sheet shows the sign and the conditions card, or the profile without one (ui/card-pages).
        item(key = "profile") { Box(if (!state.showsConditions) Modifier.mapSheetLead() else Modifier) { profile?.invoke() } }
        item(key = "header") { PathHeader(state) }
        // A section's rapids down the river (segments/path-page), then what's along the way (places/amenities), after the description
        // and before Trail details, a row at a time.
        amenityCardItems(state.rapids, top = if (opens) FIRST_TOP else PageRhythm.SectionGap)
        amenityCardItems(state.amenities, top = if (opens && state.rapids == null) FIRST_TOP else PageRhythm.SectionGap)
        item(key = DETAILS_KEY) { DetailsAndFilters(state, first = opens && state.rapids == null && state.amenities == null) }
        item(key = REFRESH_KEY) { RefreshStatus(state.content, UiError.Kind.LoadPath, { state.eventSink(PathEvent.Retry) }) }
        segmentRows(state, hover, units)
        if (state.empty) item(key = "none") { EmptyListText(PathTexts.noneHere.string()) }
        if (state.noMatches) {
            item(key = "noMatches") {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyListText(PathTexts.noMatches.string())
                    AppTextButton(onClick = { state.eventSink(PathEvent.ClearFilters) }, Modifier.testTag(TestTags.PATH_CLEAR_FILTERS)) {
                        Text(PathTexts.clearFilters.string())
                    }
                }
            }
        }
        // The data credit ends the sheet, as a segment page's does (segments/path-page): the path's own source, then its pieces' others.
        creditItem(state.credits)
    }
}

/** Over the first group under the sign, below the header row's own padding. */
private val FIRST_TOP = 8.dp

/** The path's segments, under their sections when it has any, a collapsed section's rows left out. */
private fun LazyListScope.segmentRows(state: PathState, hover: MapBrowseHover, units: UnitSystem) {
    state.shown.items.forEachIndexed { index, entry ->
        val first = index == 0
        when (entry) {
            is PathListItem.Group -> item(key = entry.key) { GroupRow(state, entry.group, first, hover, units) }
            is PathListItem.Section -> {
                val expanded = state.isExpanded(entry)
                item(key = entry.key) { SectionRow(state, entry, first, expanded, hover, units) }
                // The land manager's photo and description of the section, over its rows (segments/path-page).
                if (expanded && entry.hasMedia) item(key = "${entry.key}:media") { SectionMedia(state, entry, SECTION_INDENT) }
                if (expanded) {
                    items(entry.rows, key = { it.shown.uri.value }, contentType = { "segment" }) { group ->
                        GroupRow(state, group, first = false, hover, units, indent = SECTION_INDENT)
                    }
                }
            }
        }
    }
}

/** The data credits that end the sheet, one after another, when there are any. */
private fun LazyListScope.creditItem(credits: List<SegmentCredit>) {
    if (credits.isEmpty()) return
    item(key = "credit") {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            credits.forEach { CreditLines(SegmentCreditTexts.lines(it).toImmutableList()) }
        }
    }
}

@Composable
private fun GroupRow(
    state: PathState,
    group: SegmentGroupRow,
    first: Boolean,
    hover: MapBrowseHover,
    units: UnitSystem,
    indent: Dp = 0.dp,
) {
    val leader = state.leaderOf(group)
    Column {
        if (!first) AppStripDivider(Modifier.padding(horizontal = PageRhythm.Gutter))
        SelectableRow(
            key = group.shown.uri.value,
            name = PathTexts.name(group),
            details = PathTexts.details(group, units),
            selected = state.isSelected(group),
            hover = hover,
            onTap = { state.eventSink(state.tapRowEvent(group)) },
            onOpen = { state.eventSink(state.openEvent(group)) },
            rating = group.rating,
            indent = indent,
            extra = leader?.takeIf { state.showsOwnPlace }?.let(PathTexts::yours),
            trailing = leader?.let { { LeaderColumn(it) } },
            closed = state.conditions?.closedLine(group.shown.uri.value),
        )
    }
}

/**
 * A row's leader at its end (segments/path-page): the fastest time, heavier than the row's text and in even-width digits so times line up
 * down the list, and who holds it under it, cut short when long.
 */
@Composable
private fun LeaderColumn(leader: GetPath.SegmentLeader) {
    Column(Modifier.widthIn(max = LEADER_WIDTH).testTag(TestTags.PATH_LEADER), horizontalAlignment = Alignment.End) {
        Text(
            PathTexts.leaderTime(leader).string(),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold).tabular(),
        )
        Text(
            PathTexts.leaderName(leader).string(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The widest a row's leader column grows, so a long name is cut short rather than squeezing the row's own name. */
private val LEADER_WIDTH = 112.dp

/**
 * A section's row (segments/path-page): a chevron, its name and what it covers. A tap collapses or expands it, and a mouse pointer over it
 * highlights its rows' lines on the map, as [hover] under the section's key.
 */
@Composable
private fun SectionRow(
    state: PathState,
    section: PathListItem.Section,
    first: Boolean,
    expanded: Boolean,
    hover: MapBrowseHover,
    units: UnitSystem,
) {
    Column {
        if (!first) AppStripDivider(Modifier.padding(horizontal = PageRhythm.Gutter))
        Row(
            Modifier.fillMaxWidth()
                .highlight(hovered = hover.uri == section.key, placement = HighlightPlacement.Gutter)
                .mapBrowseHover(hover, section.key)
                .clickable(role = Role.Button, onClickLabel = PathTexts.toggleLabel(section, expanded).string()) {
                    state.eventSink(state.toggleEvent(section))
                }
                .testTag(TestTags.PATH_SECTION)
                .highlightInset(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlatformIcon(if (expanded) AppIcon.ChevronDown else AppIcon.Chevron, null)
            Column(Modifier.padding(start = 8.dp)) {
                Text(PathTexts.name(section).string(), style = MaterialTheme.typography.titleMedium)
                Text(
                    PathTexts.details(section, units).string(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** How far a section's rows sit in from its own. */
private val SECTION_INDENT = 24.dp

/** The rows above [visibleKeys]' first: the profile and the header. */
private const val HEADER_ROWS = 2

private const val DETAILS_KEY = "details"
private const val REFRESH_KEY = "refresh"

/** The profile chart's height, short enough to leave a phone room for the map and the list. */
private val PROFILE_HEIGHT = 110.dp
