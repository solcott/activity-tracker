package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppPullToRefresh
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.ContentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.LocalDesktopChrome
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableList
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableMaxWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WebChromeFooter
import io.github.solcott.activitytracker.app.ui.adaptive.contentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.paddedRowsMaxWidth
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.adaptive.showsWebFooter
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.feed_refresh
import io.github.solcott.uistate.ContentState
import org.jetbrains.compose.resources.stringResource

/**
 * A screen that is one list: an [AppTopBar] with [title], [subtitle], a back button ([onBack], none when null) and [actions], which follows
 * [listState]'s list as it scrolls under it, over [items] in a [ReadableList] column padded [verticalPadding] above and below. [edgeToEdge]
 * rows (people, gear) reach the window's sides on a phone; others keep a 16dp margin. Items that pad their own cards in say by how much
 * ([inset]), so a capped column's cards line up with the page's edge. A [sidePane] (a month grid on a wide window) stands 400dp beside the
 * list. A [bottomBar], when given, stays fixed under the list, which leaves room for it, and covers the shell's floating Add; a [header] (a
 * board's choices) stays fixed under the bar, taking the bar's colour while the list is scrolled under them. A paged list asks [onLoadMore]
 * once its end is on screen while [canLoadMore] ([LoadMoreAtEnd]). With a [refresh] the list pulls to refresh on a phone or tablet, and has
 * a Refresh button after its [actions] where there's a pointer.
 */
@Composable
fun ListScreen(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    subtitle: String? = null,
    edgeToEdge: Boolean = false,
    inset: Dp = 0.dp,
    verticalPadding: Dp = 8.dp,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: (@Composable () -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
    sidePane: (@Composable () -> Unit)? = null,
    canLoadMore: Boolean = false,
    onLoadMore: () -> Unit = {},
    refresh: ListRefresh? = null,
    items: LazyListScope.() -> Unit,
) {
    LoadMoreAtEnd(listState, canLoadMore, onLoadMore)
    val platform = LocalUiPlatform.current
    val barActions: @Composable RowScope.() -> Unit = {
        actions()
        if (refresh != null && platform.hasPointer) {
            AppIconButton(AppIcon.Refresh, stringResource(Res.string.feed_refresh), refresh.onRefresh)
        }
    }
    ListScaffold(title, onBack, subtitle, barActions, bottomBar, header, modifier, besidePane = sidePane != null) { padding ->
        if (refresh != null && platform.isMobile) {
            AppPullToRefresh(refresh.isRefreshing, refresh.onRefresh, Modifier.fillMaxSize(), padding) {
                ListWithPane(listState, padding, edgeToEdge, inset, verticalPadding, sidePane, items)
            }
        } else {
            ListWithPane(listState, padding, edgeToEdge, inset, verticalPadding, sidePane, items)
        }
    }
}

/** How a [ListScreen] loads again when asked: whether it is doing so, and what asks. */
@Immutable class ListRefresh(val isRefreshing: Boolean, val onRefresh: () -> Unit)

/**
 * The list, with a wide window's [sidePane] (DESIGN.md "Wide windows") beside it ([WithSidePane]). Under the web shell's heading the two
 * share the shell's row instead ([WebSideColumn]), so the list starts at the heading's edge and the pane ends at the row's.
 */
@Composable
private fun ListWithPane(
    listState: LazyListState,
    padding: PaddingValues,
    edgeToEdge: Boolean,
    inset: Dp,
    verticalPadding: Dp,
    sidePane: (@Composable () -> Unit)?,
    items: LazyListScope.() -> Unit,
) {
    val webSide = sidePane?.takeIf { contentAlignment() is ContentAlignment.Start }
    val appSide = sidePane.takeIf { webSide == null }
    val placement = remember { SidePlacement() }
    Box(Modifier.fillMaxSize()) {
        WithSidePane(padding, appSide?.let { pane -> { pane() } }) {
            val reserve = if (webSide != null) WebSideReserve else 0.dp
            ListBody(listState, padding, edgeToEdge, inset, verticalPadding, reserve, placement, items)
        }
        if (webSide != null) {
            WebSideColumn(listState, placement, top = padding.calculateTopPadding() + verticalPadding, content = webSide)
        }
    }
}

/**
 * A [ListScreen] whose items come from [content] (ui/content-loading): until it first loads, a spinner or why it failed ([errorKind]) with
 * [onRetry], in [ContentStateLayout]; once it has, [items] of what it holds. Show its refreshes with a [RefreshStatus] item. A page whose
 * placeholder before the first load is null shows no list for it. [notFound], when set, says what the screen opened isn't there instead. A
 * paged list asks [onLoadMore] at its end while [canLoadMore], as the plain [ListScreen] does, and a [sidePane] of what it holds stands
 * beside the list as the plain one's does. A page whose list opens with its own headline passes [titleShown] false until that has scrolled
 * away, as [AppTopBar] says.
 */
@Composable
fun <T> ListScreen(
    title: String,
    onBack: (() -> Unit)?,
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
    bottomBar: (@Composable () -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
    canLoadMore: Boolean = false,
    onLoadMore: () -> Unit = {},
    sidePane: (@Composable (T & Any) -> Unit)? = null,
    titleShown: Boolean = true,
    items: LazyListScope.(T & Any) -> Unit,
) {
    LoadMoreAtEnd(listState, canLoadMore && notFound == null, onLoadMore)
    ListScaffold(title, onBack, subtitle, actions, bottomBar, header, modifier, titleShown, besidePane = sidePane != null) { padding ->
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
                    ListWithPane(listState, padding, edgeToEdge, 0.dp, verticalPadding, pane) { items(loaded) }
                }
            }
        }
    }
}

@Composable
private fun ListScaffold(
    title: String,
    onBack: (() -> Unit)?,
    subtitle: String?,
    actions: @Composable RowScope.() -> Unit,
    bottomBar: (@Composable () -> Unit)?,
    header: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    titleShown: Boolean = true,
    besidePane: Boolean = false,
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    // Desktop's large title stands over the list's column, left of the side pane (its bar is only that title).
    val titleModifier = if (besidePane && LocalDesktopChrome.current != null) Modifier.padding(end = SidePaneWidth) else Modifier
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            Column {
                AppTopBar(
                    title = title,
                    onBack = onBack,
                    modifier = titleModifier,
                    subtitle = subtitle,
                    scrollBehavior = scrollBehavior,
                    titleShown = titleShown,
                    actions = actions,
                )
                if (header != null) {
                    // The bar's own colours, so the two read as one while the list is scrolled under them.
                    val barState = scrollBehavior.state
                    val scrolledUnder by remember(barState) { computedStateOf { barState.overlappedFraction > SCROLLED_UNDER } }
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

/** The web footer's item key ([webFooterItem]), apart from any page's own, so a page can find where its footer is. */
const val WEB_FOOTER_KEY = "web-shell-footer"

@Composable
private fun ListBody(
    listState: LazyListState,
    padding: PaddingValues,
    edgeToEdge: Boolean,
    inset: Dp,
    verticalPadding: Dp,
    reserve: Dp,
    placement: SidePlacement,
    items: LazyListScope.() -> Unit,
) {
    val footer = showsWebFooter()
    ReadableList(
        listState,
        placement.list.fillMaxSize(),
        padding,
        minSidePadding = if (edgeToEdge) 0.dp else 16.dp,
        reserve = reserve,
        // Edge-to-edge rows pad themselves, so under the web's heading the list reaches out by it and their text lines up with the title.
        inset = if (edgeToEdge) PageRhythm.Gutter else inset,
        max = if (edgeToEdge) paddedRowsMaxWidth() else ReadableMaxWidth,
    ) { listPadding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            // In the web shell the site's footer closes the list, so no gap under it (ui/web-shell).
            contentPadding = listPadding + PaddingValues(top = verticalPadding, bottom = if (footer) 0.dp else verticalPadding),
        ) {
            items()
            if (footer) {
                webFooterItem(listState, verticalPadding, listPadding, placement)
            }
        }
    }
}

/**
 * Ends a lazy list with the web shell's site footer ([ListFooter]). Add it only where [showsWebFooter], and leave the list no bottom
 * padding under it. [listPadding] is the list's content padding, whose sides the footer reaches across so it still spans the window (the
 * two sides differ once the column stands under the heading). [side] is the page's [WebSideColumn], when it has one.
 */
fun LazyListScope.webFooterItem(listState: LazyListState, minGap: Dp, listPadding: PaddingValues, side: SidePlacement? = null) {
    item(key = WEB_FOOTER_KEY) {
        val direction = LocalLayoutDirection.current
        ListFooter(listState, minGap, listPadding.calculateStartPadding(direction), listPadding.calculateEndPadding(direction), side)
    }
}

/**
 * The web footer closing a list (ui/web-shell): after the last row, or at the window's foot when the rows are shorter than the window. The
 * gap above it is what the window has left once the rows and the footer are laid out, read from [listState]'s last layout, and at least
 * [minGap]; a list longer than the window keeps [minGap]. Beside a [side] column taller than the rows, the footer waits below the column.
 */
@Composable
private fun ListFooter(listState: LazyListState, minGap: Dp, startPadding: Dp, endPadding: Dp, side: SidePlacement?) {
    val density = LocalDensity.current
    // The rows' height, unknown until the footer is in view at the list's top, where its item's offset is all of it. An empty first row
    // drops out of the visible ones there, so a list starting at a later row counts too, unless it would shrink what is known: that one is
    // scrolled.
    var rowsHeight by remember { mutableIntStateOf(Int.MAX_VALUE) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo }
            .collect { rows ->
                val first = rows.firstOrNull()?.takeIf { it.offset == 0 } ?: return@collect
                val end = rows.last().takeIf { it.key == WEB_FOOTER_KEY }?.offset ?: Int.MAX_VALUE
                if (first.index == 0 || rowsHeight == Int.MAX_VALUE || end > rowsHeight) rowsHeight = end
            }
    }
    val besideColumn = side?.let { (it.columnHeight - rowsHeight.toLong()).coerceAtLeast(0).toInt() } ?: 0
    var footerHeight by remember { mutableIntStateOf(0) }
    val gap by remember {
        computedStateOf {
            val info = listState.layoutInfo
            val item = info.visibleItemsInfo.lastOrNull()?.takeIf { it.key == WEB_FOOTER_KEY }
            if (item == null || footerHeight == 0) {
                0
            } else {
                // The room under the footer's offset, whatever the scroll: on a list that fits, its offset is everything before it; on a
                // scrolled one the footer already reaches the window's foot, so this is never more than the gap it has. Never ask whether
                // the list is scrolled: an empty first row (a settled refresh status) counts as scrolled past once the gap fills the
                // window, which took the gap away and brought it back each frame.
                val room = info.viewportEndOffset - info.afterContentPadding
                (room - item.offset - footerHeight).coerceAtLeast(0)
            }
        }
    }
    Column {
        Spacer(Modifier.height(maxOf(minGap, with(density) { maxOf(gap, besideColumn).toDp() })))
        WebChromeFooter(
            Modifier.onSizeChanged {
                footerHeight = it.height
                side?.footerHeight = it.height
            },
            startPadding = startPadding,
            endPadding = endPadding,
        )
    }
}
