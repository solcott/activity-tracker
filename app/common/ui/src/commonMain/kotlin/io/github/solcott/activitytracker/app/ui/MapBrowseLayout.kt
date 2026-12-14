package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.browse.BrowseList
import io.github.solcott.activitytracker.app.browse.MapBrowseEvent
import io.github.solcott.activitytracker.app.browse.MapBrowseState
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.browse.NameScope
import io.github.solcott.activitytracker.app.record.rememberLocationPermissionRequest
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppSegmentedControl
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShowsFooter
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import kotlinx.collections.immutable.toImmutableList

/**
 * A map browse screen's layout (segments/segment-browse, sites/site-browse; DESIGN.md "Map browse"): on a phone, and in a Medium window,
 * the [header] over the [map], about two fifths of the height, over the [heading], the pinned [selection] and the [rows]; from Expanded
 * ([WindowWidth.Expanded], so never a phone on its side) the header, heading, selection and rows in a 400dp pane beside the map; on web,
 * which has no map, the pane's content alone. The selection sits outside the scrolling rows, so it stays while they scroll. The map and the
 * rows are given the modifier that sizes them. The map moves between the branches rather than starting again, so crossing a width keeps
 * where it was panned and zoomed.
 */
// One branch runs at a time, so each slot is placed once; crossing into Expanded rebuilds all but the map.
@Suppress("ContentSlotReused")
@Composable
fun MapBrowseLayout(
    header: @Composable () -> Unit,
    map: @Composable (Modifier) -> Unit,
    rows: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    heading: @Composable () -> Unit = {},
    selection: @Composable () -> Unit = {},
) {
    // A full-window map: no site footer under it (ui/web-shell).
    CompositionLocalProvider(LocalShowsFooter provides false) {
        val movableMap = rememberMovable(map)
        WithWindowWidth(modifier.fillMaxSize()) { width ->
            if (width == WindowWidth.Expanded) {
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.width(LIST_PANE_WIDTH).fillMaxHeight()) {
                        header()
                        heading()
                        selection()
                        rows(Modifier.weight(1f))
                    }
                    movableMap(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                PhoneColumn(header, movableMap, rows, heading, selection)
            }
        }
    }
}

/**
 * A phone's column: the header, the map at [MAP_FRACTION] of the height, the heading, the pinned card and the rows. A card that would leave
 * the rows less than [MIN_ROWS] shrinks the map (to no less than [MIN_MAP], or half of what's left), so the card is never cut off.
 */
@Suppress("ContentSlotReused")
@Composable
private fun PhoneColumn(
    header: @Composable () -> Unit,
    map: @Composable (Modifier) -> Unit,
    rows: @Composable (Modifier) -> Unit,
    heading: @Composable () -> Unit,
    selection: @Composable () -> Unit,
) {
    Layout(
        contents = listOf(header, { map(Modifier.fillMaxSize()) }, heading, selection, { rows(Modifier.fillMaxSize()) }),
        modifier = Modifier.fillMaxSize(),
    ) { (headerSlot, mapSlot, headingSlot, selectionSlot, rowsSlot), constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val loose = Constraints(maxWidth = width, maxHeight = height)
        val top = headerSlot.map { it.measure(loose) }
        val middle = (headingSlot + selectionSlot).map { it.measure(loose) }
        val fixed = (top + middle).sumOf { it.height }
        val available = (height - fixed).coerceAtLeast(0)
        val floor = minOf(MIN_MAP.roundToPx(), available / 2)
        val mapHeight = minOf((height * MAP_FRACTION).toInt(), available - MIN_ROWS.roundToPx()).coerceAtLeast(floor)
        val rowsHeight = (available - mapHeight).coerceAtLeast(0)
        val maps = mapSlot.map { it.measure(Constraints.fixed(width, mapHeight)) }
        val lists = rowsSlot.map { it.measure(Constraints.fixed(width, rowsHeight)) }
        layout(width, height) {
            var y = 0
            for (placeable in top + maps + middle + lists) {
                placeable.placeRelative(0, y)
                y += placeable.height
            }
        }
    }
}

/** Asks for the location permission once [browse] asks, where there's a map to place, and sends the answer. */
@Composable
fun MapBrowseLocationRequest(browse: MapBrowseState) {
    if (browse.askLocation) {
        val request = rememberLocationPermissionRequest { browse.eventSink(MapBrowseEvent.PermissionResult(it)) }
        SideEffect(Unit) { request() }
    }
}

/**
 * The row under a mouse pointer, in the list or as its line on the map (by its key, the line's URI): a UI's own state, highlighted on the
 * map and marked in the list while it's there.
 */
@Stable
class MapBrowseHover {
    var uri: String? by mutableStateOf(null)
}

@Composable fun rememberMapBrowseHover(): MapBrowseHover = remember { MapBrowseHover() }

/**
 * The map of [browse]'s lines, with the selected and [hover]ed ones highlighted, and no legend: each row's swatch carries the level; and
 * its amenities' discs from street zoom (places/amenities).
 */
@Composable
fun MapBrowseMap(browse: MapBrowseState, hover: MapBrowseHover, modifier: Modifier = Modifier) {
    SegmentsMap(
        browse.mapLines,
        selected = browse.selected?.value,
        camera = browse.camera,
        onViewport = { browse.eventSink(MapBrowseEvent.ViewportChanged(it)) },
        onSelect = { browse.eventSink(browse.selectEvent(it)) },
        modifier = modifier,
        hovered = hover.uri,
        onHover = { hover.uri = it },
        legend = false,
        selectionHalo = true,
        onRecenter = if (browse.offersRecenter) ({ browse.eventSink(MapBrowseEvent.Recenter) }) else null,
        recenterLabel = MapBrowseTexts.recenter.string(),
        // The area's amenities at street zoom (places/amenities), never listed: a tap pins the card's amenity form.
        marks = browse.amenityMarks,
        onMark = { browse.eventSink(browse.selectAmenityEvent(it)) },
    )
}

/**
 * The list's [heading] ("In this area · 12", "Results"), with the screen's filter [chips] trailing on its line and wrapping under it when
 * they don't fit; nothing without a heading or chips.
 */
@Composable
fun MapBrowseHeading(heading: AppText?, modifier: Modifier = Modifier, chips: @Composable FlowRowScope.() -> Unit = {}) {
    FlowRow(
        modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (heading != null) {
            // One line: when the chips don't fit beside it they wrap under it, never the heading's own words.
            Text(
                heading.string(),
                Modifier.heightIn(min = 32.dp).wrapContentHeight(Alignment.CenterVertically).semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.weight(1f))
        }
        chips()
    }
}

/** The search box labelled [searchLabel], the scope switch while a name is searched over a map, then the screen's own [extra] controls. */
@Composable
fun MapBrowseHeader(
    browse: MapBrowseState,
    searchLabel: AppText,
    modifier: Modifier = Modifier,
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SearchField(browse.query, searchLabel.string(), Modifier.fillMaxWidth())
        if (browse.offersScope) {
            AppSegmentedControl(
                NameScope.entries.map { MapBrowseTexts.scope(it).string() }.toImmutableList(),
                selected = browse.scope.ordinal,
                onSelect = { browse.eventSink(MapBrowseEvent.ScopeChanged(NameScope.entries[it])) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        extra()
    }
}

/**
 * What the list shows ([MapBrowseState.listShows]): the [names] results while a name is searched, the [area]'s items, a spinner while
 * browsing finds where to open, or the screen's [message] for why there's nothing to list yet. Every branch fills the box, so the list
 * keeps the share of the screen the layout gave it, loaded or not.
 */
@Composable
fun MapBrowseRows(
    browse: MapBrowseState,
    message: (BrowseList) -> AppText?,
    names: @Composable () -> Unit,
    area: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        when (val shows = browse.listShows()) {
            BrowseList.Names -> names()
            BrowseList.Locating -> Locating()
            BrowseList.Area -> area()
            else -> message(shows)?.let { Message(it.string()) }
        }
    }
}

@Composable
private fun Locating(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AppProgressIndicator()
        EmptyListText(MapBrowseTexts.locating.string())
    }
}

@Composable
private fun Message(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.TopCenter) { EmptyListText(text) }
}

/** The map's share of a phone's height under the header, the heading, any pinned card and the list taking the rest. */
private const val MAP_FRACTION = 0.4f

/** The least a pinned card leaves the rows on a phone before the map gives way. */
private val MIN_ROWS = 120.dp

/** The least the map shrinks to for a pinned card on a phone. */
private val MIN_MAP = 96.dp

/** The shared side pane's width (DESIGN.md "Wide windows"). */
private val LIST_PANE_WIDTH = 400.dp
