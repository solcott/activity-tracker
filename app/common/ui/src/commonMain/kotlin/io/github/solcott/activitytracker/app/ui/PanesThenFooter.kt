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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.WebChromeFooter
import io.github.solcott.activitytracker.app.ui.adaptive.showsWebFooter

/**
 * A page of panes that each scroll on their own (the activity page's, a wide profile's or club's), in the web shell (ui/web-shell):
 * [panes], given a window's height, with the site footer full width under both, reached once a column scrolls past its end. Scrolling back
 * up hides the footer before either column moves. Outside the web shell, [panes] alone.
 */
@Composable
fun PanesThenFooter(panes: @Composable (Modifier) -> Unit) {
    if (!showsWebFooter()) {
        panes(Modifier.fillMaxSize())
        return
    }
    val page = rememberScrollState()
    val footerFirst = remember(page) { FooterRetractsFirst(page) }
    BoxWithConstraints(Modifier.fillMaxSize().nestedScroll(footerFirst)) {
        val height = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(page)) {
            panes(Modifier.fillMaxWidth().height(height))
            WebChromeFooter()
        }
    }
}

/** Takes a scroll back up from the page's footer first, so the columns move only once the footer has gone below the window. */
private class FooterRetractsFirst(private val page: ScrollState) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (available.y <= 0f || page.value == 0) return Offset.Zero
        return Offset(0f, -page.dispatchRawDelta(-available.y))
    }
}

/** These paddings with none at the bottom: a list the web footer closes ([webFooterItem]) leaves no gap under it. */
fun PaddingValues.withoutBottom(direction: LayoutDirection): PaddingValues =
    PaddingValues(
        start = calculateStartPadding(direction),
        top = calculateTopPadding(),
        end = calculateEndPadding(direction),
        bottom = 0.dp,
    )
