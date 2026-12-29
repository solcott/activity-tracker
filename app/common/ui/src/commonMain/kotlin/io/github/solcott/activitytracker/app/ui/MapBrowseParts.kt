package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.MapInsets
import io.github.solcott.activitytracker.app.browse.BrowseList
import io.github.solcott.activitytracker.app.browse.MapBrowseEvent
import io.github.solcott.activitytracker.app.browse.MapBrowseState
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.record.rememberLocationPermissionRequest
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm

// What Explore (places/explore) and the Trail page share of a map beside its list: the map, the row under a pointer, the heading and what
// the list shows.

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
 * its amenities' discs from street zoom (places/amenities), and its sites' marks. [area] is what of its edges doesn't count as the area
 * browsed, and [covered] what its camera and controls keep clear of. Until it is [placed] (both known) it neither moves nor reports.
 */
@Composable
fun MapBrowseMap(
    browse: MapBrowseState,
    hover: MapBrowseHover,
    modifier: Modifier = Modifier,
    area: MapInsets = MapInsets(),
    covered: MapInsets = area,
    placed: Boolean = true,
) {
    SegmentsMap(
        browse.mapLines,
        selected = browse.selected?.value,
        camera = browse.camera.takeIf { placed },
        onViewport = { if (placed) browse.eventSink(MapBrowseEvent.ViewportChanged(it)) },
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
        places = browse.placeMarks,
        area = area,
        covered = covered,
    )
}

/**
 * The list's [heading] ("In this area · 12", "Results"), with the screen's filter [chips] trailing on its line and wrapping under it when
 * they don't fit; nothing without a heading or chips. While what it heads is [refreshing] a spinner follows its words, where it moves
 * nothing.
 */
@Composable
fun MapBrowseHeading(
    heading: AppText?,
    modifier: Modifier = Modifier,
    refreshing: Boolean = false,
    chips: @Composable FlowRowScope.() -> Unit = {},
) {
    FlowRow(
        modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (heading != null) {
            // One line: when the chips don't fit beside it they wrap under it, never the heading's own words.
            Row(
                Modifier.heightIn(min = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    heading.string(),
                    Modifier.semantics { heading() },
                    style = PageRhythm.heading,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
                if (refreshing) AppProgressIndicator(Modifier.testTag(TestTags.REFRESHING), small = true)
            }
            Spacer(Modifier.weight(1f))
        }
        chips()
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
