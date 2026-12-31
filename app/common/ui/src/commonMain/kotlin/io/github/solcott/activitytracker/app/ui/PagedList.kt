package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.PagedShown
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_retry
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.hasAnswer
import kotlinx.coroutines.flow.distinctUntilChanged
import org.jetbrains.compose.resources.stringResource

/**
 * Asks for the next page ([onLoadMore]) once [listState]'s last row is on screen, while [canLoadMore]. A last row taller than the screen (a
 * [pagedCard]'s one card of rows) counts only once its end is within a screen of showing. Only a new layout asks: the rows a page just
 * brought are judged once the list has laid them out, never against the layout from before they came (a loading row alone, which was the
 * last row), so a first page that fills the screen doesn't fetch the second at once.
 */
@Composable
fun LoadMoreAtEnd(listState: LazyListState, canLoadMore: Boolean, onLoadMore: () -> Unit) {
    // Read when a layout arrives, not observed: a change here alone, with no new layout, must not ask.
    val latest = remember { LoadMoreLatest() }
    SideEffect {
        latest.canLoadMore = canLoadMore
        latest.onLoadMore = onLoadMore
    }
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()
            val screen = info.viewportEndOffset - info.viewportStartOffset
            val atEnd = last != null && last.index >= info.totalItemsCount - 1 && last.offset + last.size <= info.viewportEndOffset + screen
            // The row count at the end, so each list length asks once however often it scrolls there.
            if (atEnd) info.totalItemsCount else NOT_AT_END
        }
            .distinctUntilChanged()
            .collect { endCount -> if (endCount != NOT_AT_END && latest.canLoadMore) latest.onLoadMore() }
    }
}

/** What [LoadMoreAtEnd] last composed with, read when a layout arrives. */
private class LoadMoreLatest {
    var canLoadMore: Boolean = false
    var onLoadMore: () -> Unit = {}
}

private const val NOT_AT_END = -1

/**
 * Opens a new search's results at their best match. While a new query loads, the last results stay under a refresh row; the list anchors on
 * the row that was first, so when the new results replace it the list keeps that row's offset and hides the first match above the fold.
 * [first] is the first result's id, null while nothing is searched. Coming back to the same results keeps where the list was, and so does
 * anything that comes while it is [held].
 */
@Composable
fun OpenNewResultsAtTop(listState: LazyListState, first: String?, held: Boolean = false) {
    var shown by rememberSaveable { mutableStateOf(first) }
    LaunchedEffect(first, held) {
        if (held) return@LaunchedEffect
        if (first != null && first != shown) listState.scrollToItem(0)
        shown = first
    }
}

/** [pagedRefreshStatus] of [state]. */
fun LazyListScope.pagedRefreshStatus(state: PagedState<*, *>, errorKind: UiError.Kind, onRetry: () -> Unit) =
    pagedRefreshStatus(state.hasAnswer, state.refresh, errorKind, onRetry)

/**
 * Above a paged list's items once it has answered (ui/content-loading): a spinner while it refreshes or a new key's first page loads, or
 * why that failed with [onRetry]. Nothing before the first answer, which [pagedFooter] shows.
 */
fun LazyListScope.pagedRefreshStatus(hasAnswer: Boolean, refresh: LoadStatus, errorKind: UiError.Kind, onRetry: () -> Unit) {
    // What shows is PagedShown's rule, shared with the native iOS UI.
    when (val above = PagedShown.of(hasAnswer, false, refresh, LoadStatus.Idle, false, errorKind).above) {
        is PagedShown.Status.Failure -> item(key = "paged-refresh") { FailedRow(above.error, onRetry) }
        PagedShown.Status.Progress -> item(key = "paged-refresh") { Spinner(small = true, TestTags.REFRESHING) }
        null -> Unit
    }
}

/** [pagedFooter] of [state]. */
fun LazyListScope.pagedFooter(state: PagedState<*, *>, errorKind: UiError.Kind, onRetry: () -> Unit, empty: @Composable () -> Unit) =
    pagedFooter(state.hasAnswer, state.items.isEmpty(), state.refresh, state.append, errorKind, onRetry, empty, state.endReached)

/**
 * Below a paged list's items (ui/content-loading). Before the first answer: a spinner, or why it failed with [onRetry], or nothing while
 * the list is disabled. Once answered: [empty] when it lists nothing, and a spinner while the next page loads, or why it failed with
 * [onRetry], which tries that page again. Once [endReached], an empty marker for tests ([TestTags.LIST_END]).
 */
@Suppress("LongParameterList") // A paged list's statuses, taken apart for lists that lay their own items over the pages.
fun LazyListScope.pagedFooter(
    hasAnswer: Boolean,
    isEmpty: Boolean,
    refresh: LoadStatus,
    append: LoadStatus,
    errorKind: UiError.Kind,
    onRetry: () -> Unit,
    empty: @Composable () -> Unit,
    endReached: Boolean = false,
    // Tells its rows apart from another paged list's in the same list.
    key: String = "paged",
) {
    // What shows is PagedShown's rule, shared with the native iOS UI.
    val shown = PagedShown.of(hasAnswer, isEmpty, refresh, append, endReached, errorKind)
    if (shown.showsEmpty) item(key = "$key-empty") { empty() }
    when (val below = shown.below) {
        is PagedShown.Status.Failure -> item(key = "$key-footer") { FailedColumn(below.error, onRetry, firstPage = shown.firstPage) }
        PagedShown.Status.Progress ->
            item(key = "$key-footer") {
                if (shown.firstPage) Spinner(small = false, TestTags.LOADING) else Spinner(small = true, TestTags.PAGE_LOADING)
            }
        null -> if (shown.atEnd) item(key = "$key-end") { Spacer(Modifier.testTag(TestTags.LIST_END)) }
    }
}

/**
 * A paged list's rows (ui/content-loading): its [pagedRefreshStatus], each item's [row] keyed by [key] with a hairline over all but the
 * first, then its [pagedFooter] with [empty], or no footer when [empty] is null (a list the screen explains itself, such as one it can't
 * load yet).
 */
@Suppress("LongParameterList") // A paged list's state, its error and retry, and the three pieces a screen fills in.
fun <T : Any> LazyListScope.pagedRows(
    state: PagedState<T, *>,
    errorKind: UiError.Kind,
    onRetry: () -> Unit,
    key: (T) -> Any,
    empty: (@Composable () -> Unit)?,
    row: @Composable (T) -> Unit,
) {
    pagedRefreshStatus(state, errorKind, onRetry)
    itemsIndexed(state.items, key = { _, item -> key(item) }, contentType = { _, _ -> "row" }) { index, item ->
        AppGroupRow(first = index == 0, inset = 0.dp) { row(item) }
    }
    if (empty != null) pagedFooter(state, errorKind, onRetry, empty)
}

/**
 * A paged list whose items are one card of rows split by hairlines (DESIGN.md "Card rows"), as a club's threads and leaderboard and a block
 * list's people are: its [pagedRefreshStatus], then, once it has items, the one lazy item [key] that [card] draws them in, then its
 * [pagedFooter] with [empty].
 */
@Suppress("LongParameterList") // A paged list's state, its error and retry, and the pieces a screen fills in.
fun <T> LazyListScope.pagedCard(
    state: PagedState<T, *>,
    errorKind: UiError.Kind,
    onRetry: () -> Unit,
    key: String,
    empty: @Composable () -> Unit,
    card: @Composable (items: List<T>) -> Unit,
) {
    pagedRefreshStatus(state, errorKind, onRetry)
    if (state.items.isNotEmpty()) item(key = key, contentType = key) { card(state.items) }
    pagedFooter(state, errorKind, onRetry, empty)
}

@Composable
private fun Spinner(small: Boolean, tag: String) {
    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
        AppProgressIndicator(Modifier.testTag(tag), small = small)
    }
}

@Composable
private fun FailedColumn(error: UiError, onRetry: () -> Unit, firstPage: Boolean) {
    Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            errorText(error),
            Modifier.testTag(if (firstPage) TestTags.LOAD_ERROR else TestTags.PAGE_ERROR),
            color = MaterialTheme.colorScheme.error,
        )
        AppTextButton(onClick = onRetry, Modifier.testTag(if (firstPage) TestTags.RETRY else TestTags.PAGE_RETRY)) {
            Text(stringResource(Res.string.action_retry))
        }
    }
}

@Composable
private fun FailedRow(error: UiError, onRetry: () -> Unit) {
    ErrorRetryRow(error, onRetry, Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag(TestTags.REFRESH_ERROR))
}
