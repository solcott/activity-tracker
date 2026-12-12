package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableList
import io.github.solcott.activitytracker.app.ui.adaptive.WebChromeFooter
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.adaptive.showsWebFooter
import io.github.solcott.uistate.ContentState

/**
 * A screen that is one list: an [AppTopBar] with [title], [subtitle], a back button ([onBack]) and [actions], which follows [listState]'s
 * list as it scrolls under it, over [items] in a [ReadableList] column padded [verticalPadding] above and below. [edgeToEdge] rows (people,
 * gear) reach the window's sides on a phone; others keep a 16dp margin. A [sidePane] (a month grid on a wide window) stands 400dp beside
 * the list. [bottomBar] stays fixed under the list, which leaves room for it, and a [header] (a board's choices) stays fixed under the bar,
 * taking the bar's colour while the list is scrolled under them. A paged list asks [onLoadMore] once its end is on screen while
 * [canLoadMore] ([LoadMoreAtEnd]).
 */
@Composable
fun ListScreen(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    subtitle: String? = null,
    edgeToEdge: Boolean = false,
    verticalPadding: Dp = 8.dp,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    header: (@Composable () -> Unit)? = null,
    sidePane: (@Composable () -> Unit)? = null,
    canLoadMore: Boolean = false,
    onLoadMore: () -> Unit = {},
    items: LazyListScope.() -> Unit,
) {
    LoadMoreAtEnd(listState, canLoadMore, onLoadMore)
    ListScaffold(title, onBack, subtitle, actions, bottomBar, header, modifier) { padding ->
        ListWithPane(listState, padding, edgeToEdge, verticalPadding, sidePane, items)
    }
}

/** The list, with a wide window's [sidePane] (DESIGN.md "Wide windows") 400dp beside it, scrolling on its own. */
@Composable
private fun ListWithPane(
    listState: LazyListState,
    padding: PaddingValues,
    edgeToEdge: Boolean,
    verticalPadding: Dp,
    sidePane: (@Composable () -> Unit)?,
    items: LazyListScope.() -> Unit,
) {
    if (sidePane == null) {
        ListBody(listState, padding, edgeToEdge, verticalPadding, items)
    } else {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { ListBody(listState, padding, edgeToEdge, verticalPadding, items) }
            Column(Modifier.width(SIDE_PANE).fillMaxHeight().verticalScroll(rememberScrollState()).padding(padding).padding(16.dp)) {
                sidePane()
            }
        }
    }
}

private val SIDE_PANE = 400.dp

/**
 * A [ListScreen] whose items come from [content] (ui/content-loading): until it first loads, a spinner or why it failed ([errorKind]) with
 * [onRetry], in [ContentStateLayout]; once it has, [items] of what it holds. Show its refreshes with a [RefreshStatus] item. A page whose
 * placeholder before the first load is null shows no list for it. [notFound], when set, says what the screen opened isn't there instead. A
 * paged list asks [onLoadMore] at its end while [canLoadMore], as the plain [ListScreen] does, and a [sidePane] of what it holds stands
 * beside the list as the plain one's does.
 */
@Composable
fun <T> ListScreen(
    title: String,
    onBack: () -> Unit,
    content: ContentState<T>,
    errorKind: UiError.Kind,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    subtitle: String? = null,
    edgeToEdge: Boolean = false,
    verticalPadding: Dp = 8.dp,
    actions: @Composable RowScope.() -> Unit = {},
    notFound: String? = null,
    bottomBar: @Composable () -> Unit = {},
    header: (@Composable () -> Unit)? = null,
    canLoadMore: Boolean = false,
    onLoadMore: () -> Unit = {},
    sidePane: (@Composable (T & Any) -> Unit)? = null,
    items: LazyListScope.(T & Any) -> Unit,
) {
    LoadMoreAtEnd(listState, canLoadMore && notFound == null, onLoadMore)
    ListScaffold(title, onBack, subtitle, actions, bottomBar, header, modifier) { padding ->
        if (notFound != null) {
            Text(
                notFound,
                Modifier.fillMaxSize().padding(padding).padding(24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            ContentStateLayout(content, errorKind, onRetry, contentPadding = padding) { loaded ->
                if (loaded != null) {
                    val pane: (@Composable () -> Unit)? = if (sidePane != null) ({ sidePane(loaded) }) else null
                    ListWithPane(listState, padding, edgeToEdge, verticalPadding, pane) { items(loaded) }
                }
            }
        }
    }
}

@Composable
private fun ListScaffold(
    title: String,
    onBack: () -> Unit,
    subtitle: String?,
    actions: @Composable RowScope.() -> Unit,
    bottomBar: @Composable () -> Unit,
    header: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            Column {
                AppTopBar(title = title, onBack = onBack, subtitle = subtitle, scrollBehavior = scrollBehavior, actions = actions)
                if (header != null) {
                    // The bar's own colours, so the two read as one while the list is scrolled under them.
                    val scrolledUnder = scrollBehavior.state.overlappedFraction > SCROLLED_UNDER
                    val colors = MaterialTheme.colorScheme
                    Box(Modifier.fillMaxWidth().background(if (scrolledUnder) colors.surfaceContainer else colors.surface)) { header() }
                }
            }
        },
        bottomBar = bottomBar,
        content = content,
    )
}

/** How far the list must be under the bar before the header takes the bar's scrolled colour, as Material's bar does. */
private const val SCROLLED_UNDER = 0.01f

/** The web footer's item key, apart from any page's own. */
private const val WEB_FOOTER = "web-shell-footer"

@Composable
private fun ListBody(
    listState: LazyListState,
    padding: PaddingValues,
    edgeToEdge: Boolean,
    verticalPadding: Dp,
    items: LazyListScope.() -> Unit,
) {
    val footer = showsWebFooter()
    ReadableList(listState, Modifier.fillMaxSize(), padding, minSidePadding = if (edgeToEdge) 0.dp else 16.dp) { listPadding ->
        val direction = LocalLayoutDirection.current
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            // In the web shell the site's footer closes the list, so no gap under it (ui/web-shell).
            contentPadding = listPadding + PaddingValues(top = verticalPadding, bottom = if (footer) 0.dp else verticalPadding),
        ) {
            items()
            if (footer) webFooterItem(listState, verticalPadding, listPadding.calculateStartPadding(direction))
        }
    }
}

/**
 * Ends a lazy list with the web shell's site footer ([ListFooter]). Add it only where [showsWebFooter], and leave the list no bottom
 * padding under it. [sidePadding] is how far the list insets its items on each side, so the footer still spans the window.
 */
fun LazyListScope.webFooterItem(listState: LazyListState, minGap: Dp, sidePadding: Dp) {
    item(key = WEB_FOOTER) { ListFooter(listState, minGap, sidePadding) }
}

/**
 * The web footer closing a list (ui/web-shell): after the last row, or at the window's foot when the rows are shorter than the window. The
 * gap above it is what the window has left once the rows and the footer are laid out, read from [listState]'s last layout, and at least
 * [minGap]; a list longer than the window keeps [minGap].
 */
@Composable
private fun ListFooter(listState: LazyListState, minGap: Dp, sidePadding: Dp) {
    val density = LocalDensity.current
    var footerHeight by remember { mutableIntStateOf(0) }
    val gap by remember {
        computedStateOf {
            val info = listState.layoutInfo
            val item = info.visibleItemsInfo.lastOrNull()?.takeIf { it.key == WEB_FOOTER }
            // Only while the list starts at its first row is the footer's offset the height of everything before it.
            if (item == null || footerHeight == 0 || listState.firstVisibleItemIndex != 0) {
                0
            } else {
                val before = item.offset + listState.firstVisibleItemScrollOffset
                val room = info.viewportEndOffset - info.afterContentPadding
                (room - before - footerHeight).coerceAtLeast(0)
            }
        }
    }
    Column {
        Spacer(Modifier.height(maxOf(minGap, with(density) { gap.toDp() })))
        WebChromeFooter(Modifier.onSizeChanged { footerHeight = it.height }, sidePadding = sidePadding)
    }
}
