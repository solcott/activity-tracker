package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.browse.MapBrowseEvent
import io.github.solcott.activitytracker.app.browse.MapBrowseState
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.PagedState
import kotlinx.collections.immutable.ImmutableList

// The lists a map browse screen shows under its header (segments/segment-browse, sites/site-browse), and where they're scrolled.

/**
 * The [area]'s list once loaded: why its last refresh failed over the screen's [rows] of it (ui/content-loading). A refresh's progress is
 * the heading's ([MapBrowseHeading]), so the rows don't move each time the map does.
 */
@Composable
fun <A> MapBrowseAreaList(
    area: ContentState<A>,
    errorKind: UiError.Kind,
    onRetry: () -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    rows: LazyListScope.(A) -> Unit,
) {
    ContentStateLayout(area, errorKind, onRetry, modifier) { loaded ->
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 8.dp)) {
            item(key = "refresh") { RefreshStatus(area, errorKind, onRetry, Modifier.padding(horizontal = 16.dp), showProgress = false) }
            rows(loaded)
        }
    }
}

/**
 * An area's [items], nearest first, each [row] keyed by [key] with a divider under it: under [cappedText] when the area holds more than
 * were read ([capped]), or [noneText] when it holds none. [MapBrowseListPosition] counts the rows above them ([areaRowsBefore]).
 */
@Suppress("LongParameterList") // The items and their key and row, and the two notes around them.
fun <T : Any> LazyListScope.mapBrowseAreaRows(
    items: List<T>,
    capped: Boolean,
    cappedText: AppText,
    noneText: AppText,
    key: (T) -> Any,
    row: @Composable (T) -> Unit,
) {
    if (capped) item(key = "capped") { ListNote(cappedText.string()) }
    // One card of place rows (DESIGN.md "Place row", Card rows).
    itemsIndexed(items, key = { _, item -> key(item) }) { index, item ->
        Box(Modifier.lazyCardRow(first = index == 0, last = index == items.lastIndex)) { row(item) }
    }
    if (items.isEmpty()) item(key = "none") { EmptyListText(noneText.string()) }
}

/** The rows above an area's first item in [MapBrowseAreaList]: its refresh status, and the cap notice when shown. */
fun areaRowsBefore(capped: Boolean): Int = if (capped) 2 else 1

/** Name [results] page by page, each [row] keyed by [key]; with none, [noResults] and, when [browse] offers it, Search everywhere. */
@Composable
fun <T : Any> MapBrowseNameResults(
    browse: MapBrowseState,
    results: PagedState<T, Unit>,
    errorKind: UiError.Kind,
    onRetry: () -> Unit,
    noResults: AppText,
    listState: LazyListState,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    row: @Composable (T) -> Unit,
) {
    LazyColumn(modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 8.dp)) {
        pagedRefreshStatus(results, errorKind, onRetry)
        // One card of place rows, as an area's (DESIGN.md "Place row").
        itemsIndexed(results.items, key = { _, item -> key(item) }) { index, item ->
            Box(Modifier.lazyCardRow(first = index == 0, last = index == results.items.lastIndex)) { row(item) }
        }
        pagedFooter(
            results,
            errorKind,
            onRetry,
            empty = {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyListText(noResults.string())
                    if (browse.offersSearchEverywhere) {
                        AppTextButton(onClick = { browse.eventSink(MapBrowseEvent.SearchEverywhere) }) {
                            Text(MapBrowseTexts.searchEverywhere.string())
                        }
                    }
                }
            },
        )
    }
}

/**
 * Where the list is scrolled: the selected item is brought into view (never the hovered one), at the index [indexOf] gives for it (-1 when
 * it isn't listed), and new results open at their first: a search's best match or a new area's nearest, whose key is [first] (null with
 * none). While an item is selected the list stays where it is.
 */
@Composable
fun MapBrowseListPosition(browse: MapBrowseState, listState: LazyListState, first: String?, indexOf: (AtUri) -> Int) {
    val currentIndexOf by rememberUpdatedState(indexOf)
    val reduced = reducesMotion()
    LaunchedEffect(browse.selected) {
        val selected = browse.selected ?: return@LaunchedEffect
        val index = currentIndexOf(selected)
        if (index >= 0) listState.bringToTop(index, reduced = reduced)
    }
    OpenNewResultsAtTop(listState, first, held = browse.selected != null)
}

/**
 * The list Explore shows in its sheet or panel, with its glue: it asks for the location when [browse] wants it, loads the next name page at
 * the end ([onLoadMore], while [results] can), and scrolls to the selected row, found by [resultKey] among the name [results] or by
 * [areaKey] among the [area] rows under their heading lines ([areaCapped]).
 */
@Composable
@Suppress("LongParameterList") // The browse, both lists with how a row is found in each, and the next page.
fun <R : Any, A> rememberMapBrowseList(
    browse: MapBrowseState,
    results: PagedState<R, Unit>,
    resultKey: (R) -> AtUri,
    area: ImmutableList<A>,
    areaCapped: Boolean,
    areaKey: (A) -> AtUri,
    onLoadMore: () -> Unit,
): LazyListState {
    MapBrowseLocationRequest(browse)
    val listState = rememberLazyListState()
    LoadMoreAtEnd(listState, browse.searchingNames && results.canLoadMore, onLoadMore)
    MapBrowseListPosition(
        browse,
        listState,
        // The cap notice stands over the area's first row, so an area that gains or loses it opens at its top too.
        first =
            if (browse.searchingNames) results.items.firstOrNull()?.let(resultKey)?.value
            else area.firstOrNull()?.let { "${areaKey(it).value} $areaCapped" },
    ) { selected ->
        if (browse.searchingNames) results.items.indexOfFirst { resultKey(it) == selected }
        else area.indexOfFirst { areaKey(it) == selected }.takeIf { it >= 0 }?.let { it + areaRowsBefore(areaCapped) } ?: -1
    }
    return listState
}
