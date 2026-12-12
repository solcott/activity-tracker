package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.WebChromeFooter
import io.github.solcott.activitytracker.app.ui.adaptive.showsWebFooter
import kotlinx.collections.immutable.ImmutableList

/**
 * A page of panes that each scroll on their own (the activity page's, a wide profile's or club's), in the web shell (ui/web-shell): [panes]
 * with the site footer full width under them all. When every one of [lists] fits, the panes leave the footer's height free so it sits at
 * the window's foot; otherwise they take the window's height and the footer follows once the page ends: a scroll moves the page only when
 * no list can scroll on, and a scroll back up hides the footer before any list moves. Outside the web shell, [panes] alone.
 */
@Composable
fun PanesThenFooter(lists: ImmutableList<LazyListState>, panes: @Composable (Modifier) -> Unit) {
    if (!showsWebFooter()) {
        panes(Modifier.fillMaxSize())
        return
    }
    val page = rememberScrollState()
    val connection = remember(page, lists) { PageEndsLast(page, lists) }
    var footerHeight by remember { mutableIntStateOf(0) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val window = constraints.maxHeight
        val room = (window - footerHeight).coerceAtLeast(0)
        // Each list's whole height against the room left above the footer, never its current viewport, so the choice can't flip back.
        val fit by remember(lists, room) { computedStateOf { lists.all { list -> list.contentHeight()?.let { it <= room } ?: false } } }
        val panesHeight = if (fit && footerHeight > 0) room else window
        val density = LocalDensity.current
        Column(Modifier.fillMaxSize().verticalScroll(page)) {
            panes(Modifier.fillMaxWidth().height(with(density) { panesHeight.toDp() }).nestedScroll(connection))
            WebChromeFooter(Modifier.onSizeChanged { footerHeight = it.height })
        }
    }
}

/**
 * This list's whole height in pixels, padding included, from its last layout while every row was laid out and it was at its top; null while
 * some row is out of view, when it doesn't fit its viewport anyway.
 */
private fun LazyListState.contentHeight(): Int? {
    val info = layoutInfo
    if (info.totalItemsCount == 0) return info.beforeContentPadding + info.afterContentPadding
    val first = info.visibleItemsInfo.firstOrNull() ?: return null
    val last = info.visibleItemsInfo.last()
    if (first.index != 0 || last.index != info.totalItemsCount - 1 || firstVisibleItemScrollOffset != 0) return null
    return info.beforeContentPadding + last.offset + last.size + info.afterContentPadding
}

/**
 * Between the page and its panes' lists: a scroll down moves the page (bringing the footer up) only once no list can scroll on, and a
 * scroll back up takes the page's footer away first, so the lists move only once it has gone below the window.
 */
private class PageEndsLast(private val page: ScrollState, private val lists: ImmutableList<LazyListState>) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (available.y <= 0f || page.value == 0) return Offset.Zero
        return Offset(0f, -page.dispatchRawDelta(-available.y))
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        if (available.y < 0f && lists.any { it.canScrollForward }) Offset(0f, available.y) else Offset.Zero

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
        if (available.y < 0f && lists.any { it.canScrollForward }) Velocity(0f, available.y) else Velocity.Zero
}

/** These paddings with none at the bottom: a list the web footer closes ([webFooterItem]) leaves no gap under it. */
fun PaddingValues.withoutBottom(direction: LayoutDirection): PaddingValues =
    PaddingValues(
        start = calculateStartPadding(direction),
        top = calculateTopPadding(),
        end = calculateEndPadding(direction),
        bottom = 0.dp,
    )
