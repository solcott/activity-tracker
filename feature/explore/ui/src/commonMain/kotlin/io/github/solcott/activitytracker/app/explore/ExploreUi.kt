package io.github.solcott.activitytracker.app.explore

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.browse.BrowseSelection
import io.github.solcott.activitytracker.app.sideListWidth
import io.github.solcott.activitytracker.app.ui.BrowseSelectionContent
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MapBrowseAreaList
import io.github.solcott.activitytracker.app.ui.MapBrowseHeading
import io.github.solcott.activitytracker.app.ui.MapBrowseHover
import io.github.solcott.activitytracker.app.ui.MapBrowseMap
import io.github.solcott.activitytracker.app.ui.MapBrowseNameResults
import io.github.solcott.activitytracker.app.ui.MapBrowseRows
import io.github.solcott.activitytracker.app.ui.MapSheetCard
import io.github.solcott.activitytracker.app.ui.MapSheetDetent
import io.github.solcott.activitytracker.app.ui.MapSheetLayout
import io.github.solcott.activitytracker.app.ui.MapSheetState
import io.github.solcott.activitytracker.app.ui.PlaceRow
import io.github.solcott.activitytracker.app.ui.SearchField
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.BarlessBack
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShowsFooter
import io.github.solcott.activitytracker.app.ui.adaptive.StripMotion
import io.github.solcott.activitytracker.app.ui.adaptive.WebPageTitle
import io.github.solcott.activitytracker.app.ui.adaptive.escapeFirst
import io.github.solcott.activitytracker.app.ui.mapBrowseAreaRows
import io.github.solcott.activitytracker.app.ui.rememberMapBrowseHover
import io.github.solcott.activitytracker.app.ui.rememberMapBrowseList
import io.github.solcott.activitytracker.app.ui.rememberMapSheetState
import io.github.solcott.activitytracker.app.ui.selectablePlace
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.nav_explore
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.stringResource

/**
 * Explore (places/explore): the map fills the page, and the search, the kind chips and the places float over it. On a phone and in a Medium
 * window the search and chips lie along the top and the places ride in a sheet; from Expanded they share a panel on the leading side; and
 * in a wide window too short for a sheet, a phone on its side, the places stand at the side and the search and chips over the rest. A
 * chosen place's card takes the list's place, or floats in the map's trailing corner beside the panel. The place under a mouse pointer, in
 * the list or on the map, is this UI's own: highlighted on the map and marked in the list while it's there.
 */
@CircuitInject(ExploreScreen::class, SessionScope::class)
@Composable
fun ExploreUi(state: ExploreState, modifier: Modifier = Modifier) {
    val browse = state.browse
    val hover = rememberMapBrowseHover()
    val listState =
        rememberMapBrowseList(
            browse,
            state.results,
            resultKey = { it.key },
            area = state.area.data.places,
            areaCapped = state.areaCapped,
            areaKey = { it.place.key },
        ) {
            state.eventSink(ExploreEvent.LoadMore)
        }
    val selection = state.selection(LocalUnitSystem.current)
    // Kept while its card leaves, so the card doesn't empty on its way out.
    var lastSelection by remember { mutableStateOf(selection) }
    if (selection != null) lastSelection = selection
    val card: @Composable (Modifier) -> Unit = { cardModifier -> lastSelection?.let { ExploreCard(state, it, cardModifier) } }
    // A chosen place answers the search, so the keyboard makes way for its card.
    val focus = LocalFocusManager.current
    SideEffect(selection != null) { if (selection != null) focus.clearFocus() }
    BarlessBack(enabled = selection != null) { state.closeCard() }

    WebPageTitle(stringResource(Res.string.nav_explore))
    // A full-window map: no site footer under it (ui/web-shell).
    CompositionLocalProvider(LocalShowsFooter provides false) {
        BoxWithConstraints(modifier.fillMaxSize().escapeFirst(selection != null) { state.closeCard() }) {
            // One map for every layout, so crossing a width keeps where it was panned and zoomed.
            val cover = remember { MapCover() }
            val layout = ExploreLayout.of(maxWidth, maxHeight)
            val sideWidth = sideListWidth(maxWidth.value.toDouble()).dp
            val sheetState = rememberMapSheetState()
            val density = LocalDensity.current
            val area = cover.area(layout, sheetState.detent, WindowInsets.safeDrawing, density, LocalLayoutDirection.current)
            Box(Modifier.fillMaxSize().onSizeChanged { cover.height = with(density) { it.height.toDp() } }) {
                MapBrowseMap(
                    browse,
                    hover,
                    Modifier.fillMaxSize(),
                    area = area,
                    covered = if (selection != null) cover.withCard(area, layout) else area,
                    placed = cover.measured(layout, cardShown = selection != null),
                )
                when (layout) {
                    ExploreLayout.Panel -> {
                        ExplorePanel(state, hover, listState)
                        CornerCard(selection != null, Modifier.onSizeChanged { cover.card = with(density) { it.height.toDp() } }, card)
                    }
                    ExploreLayout.Side ->
                        ExploreSide(state, hover, listState, cover, sideWidth, cardShown = selection != null) { card(Modifier) }
                    ExploreLayout.Sheet ->
                        ExploreSheet(
                            state,
                            hover,
                            listState,
                            sheetState,
                            cover,
                            MapSheetCard(selection != null, { state.closeCard() }, { cover.card = it }) { card(Modifier) },
                        )
                }
            }
        }
    }
}

/** A phone's and a Medium window's: the places in a sheet, or the chosen one's [card] in its place, under the search and chips. */
@Suppress("LongParameterList") // The screen's state and the parts it shares with the panel.
@Composable
private fun ExploreSheet(
    state: ExploreState,
    hover: MapBrowseHover,
    listState: LazyListState,
    sheetState: MapSheetState,
    cover: MapCover,
    card: MapSheetCard,
    modifier: Modifier = Modifier,
) {
    RaiseWhileTyping(state, sheetState)
    Box(modifier.fillMaxSize()) {
        MapSheetLayout(
            // The map lies under the whole page; the layout only says how much of it the sheet hides.
            map = { covered -> SideEffect(covered) { cover.sheet = covered } },
            sheet = {
                Column(Modifier.fillMaxSize().imePadding()) {
                    ExploreHeading(state)
                    ExploreList(state, hover, listState, Modifier.fillMaxWidth().weight(1f))
                }
            },
            state = sheetState,
            top = cover.top,
            card = card,
        )
        FloatingSearch(state, cover, WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
    }
}

/**
 * Raises the sheet as a name starts being typed on a touch screen, whose keyboard would cover a halfway one's results, and lowers it again
 * once the name is cleared.
 */
@Composable
private fun RaiseWhileTyping(state: ExploreState, sheetState: MapSheetState) {
    if (!LocalUiPlatform.current.isMobile) return
    val browse by rememberUpdatedState(state.browse)
    LaunchedEffect(sheetState) {
        // Not for the name already there on coming back to the page.
        snapshotFlow { browse.searchingNames }
            .drop(1)
            .collect { searching -> sheetState.moveTo(if (searching) MapSheetDetent.Full else MapSheetDetent.Middle) }
    }
}

/** A wide window's: the search, chips, heading and places in one rounded panel over the map's leading side. */
@Composable
private fun BoxScope.ExplorePanel(state: ExploreState, hover: MapBrowseHover, listState: LazyListState) {
    FloatingSurface(
        Modifier.align(Alignment.CenterStart)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(start = PANEL_MARGIN, top = PANEL_MARGIN, bottom = PANEL_MARGIN)
            .width(PANEL_WIDTH)
            .fillMaxHeight()
            .testTag(TestTags.EXPLORE_PANEL),
    ) {
        Column {
            SearchField(
                state.browse.query,
                ExploreTexts.searchLabel.string(),
                Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp).fillMaxWidth(),
            )
            ExploreChips(state, floating = false, sidePadding = 16.dp)
            // The heading names the list, not the chips over it.
            Spacer(Modifier.height(12.dp))
            ExploreHeading(state)
            ExploreList(state, hover, listState, Modifier.fillMaxWidth().weight(1f))
        }
    }
}

/** The chosen place's card in the map's trailing bottom corner, beside the panel. */
@Composable
private fun BoxScope.CornerCard(shown: Boolean, modifier: Modifier = Modifier, card: @Composable (Modifier) -> Unit) {
    AnimatedVisibility(
        shown,
        modifier.align(Alignment.BottomEnd),
        enter = slideInVertically(StripMotion.slide) { it / 2 } + fadeIn(),
        exit = slideOutVertically(StripMotion.slide) { it / 2 } + fadeOut(),
    ) {
        FloatingSurface(
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.End))
                .padding(end = PANEL_MARGIN, bottom = PANEL_MARGIN)
                .width(CARD_WIDTH),
        ) {
            card(Modifier)
        }
    }
}

/** The card's words and figures, its close and its one action. */
@Composable
private fun ExploreCard(state: ExploreState, selection: BrowseSelection, modifier: Modifier = Modifier) {
    BrowseSelectionContent(
        selection,
        onClear = { state.closeCard() },
        onOpen = { state.openSelectedEvent?.let(state.eventSink) },
        // Clear of the window's bottom edge where no bar is under it.
        modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).padding(top = 8.dp),
    )
}

/** Closes the card, an amenity's or a place's. */
private fun ExploreState.closeCard() = browse.eventSink(browse.clearSelectionEvent)

/** The list's heading ("In this area · 12", "Results") with, under Trails & roads, the Sport chip and the one its sport adds. */
@Composable
internal fun ExploreHeading(state: ExploreState) {
    MapBrowseHeading(state.heading, refreshing = state.areaRefreshing) { state.filterMenus.forEach { FilterMenu(state, it) } }
}

/** What the list shows: the area's places, those named like the query, or why there are none. */
@Composable
internal fun ExploreList(state: ExploreState, hover: MapBrowseHover, listState: LazyListState, modifier: Modifier = Modifier) {
    val browse = state.browse
    val retry = { state.eventSink(ExploreEvent.Retry) }
    MapBrowseRows(
        browse,
        message = ExploreTexts::message,
        names = {
            MapBrowseNameResults(
                browse,
                state.results,
                UiError.Kind.SearchPlaces,
                onRetry = retry,
                noResults = ExploreTexts.noResults(state),
                listState = listState,
                key = { it.key.value },
            ) { place ->
                ExploreRow(state, hover, place, metersAway = null)
            }
        },
        area = {
            MapBrowseAreaList(state.area, UiError.Kind.LoadAreaPlaces, retry, listState) { area ->
                mapBrowseAreaRows(
                    area.places,
                    area.capped,
                    ExploreTexts.capped,
                    ExploreTexts.noneHere(state.kind),
                    key = { it.place.key.value },
                ) { found ->
                    ExploreRow(state, hover, found.place, found.metersAway)
                }
            }
        },
        modifier = modifier,
    )
}

/** A place's row (DESIGN.md "Place row"), chosen, hovered and opened by its key ([selectablePlace]). */
@Composable
private fun ExploreRow(state: ExploreState, hover: MapBrowseHover, place: ExplorePlace, metersAway: Int?) {
    val units = LocalUnitSystem.current
    PlaceRow(
        ExploreTexts.name(place),
        ExploreTexts.line(place, units),
        Modifier.selectablePlace(
            key = place.key.value,
            selected = state.isSelected(place),
            hover = hover,
            onTap = { state.eventSink(state.tapRowEvent(place)) },
            onOpen = { state.eventSink(state.openEvent(place)) },
        ),
        mark = ExploreTexts.mark(place),
        value = ExploreTexts.value(place, metersAway, units),
        lineEnd = ExploreTexts.lineEnd(place),
        showUnrated = true,
    )
}

/** The panel over a wide window's map, as every side pane is wide (DESIGN.md "Wide windows"), and its margin from the page's edges. */
internal val PANEL_WIDTH: Dp = 400.dp
internal val PANEL_MARGIN: Dp = 16.dp
private val CARD_WIDTH: Dp = 360.dp
