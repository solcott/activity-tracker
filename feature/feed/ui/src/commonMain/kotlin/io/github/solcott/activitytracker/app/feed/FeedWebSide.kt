package io.github.solcott.activitytracker.app.feed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.WEB_FOOTER_KEY

/** The web feed's side column's width (ui/web-shell): what the 1040dp page leaves beside the 720dp cards and the gap. */
internal val WEB_SIDE_WIDTH = 296.dp

/** The gap between the web feed's cards and its side column. */
internal val WEB_SIDE_GAP = 24.dp

/** How far above the site footer the column stops, once the footer has scrolled up to it. */
private val ABOVE_FOOTER = 16.dp

/**
 * Where the web feed's list and the box over it stand on screen, so the side column can keep clear of the site footer as it scrolls up
 * under it ([WebSideColumn]).
 */
@Stable
internal class SidePlacement {
    var boxTop by mutableFloatStateOf(0f)
    var listTop by mutableFloatStateOf(0f)

    /** On the box the column is drawn in. */
    val box: Modifier = Modifier.onGloballyPositioned { boxTop = it.positionInRoot().y }

    /** On the list. */
    val list: Modifier = Modifier.onGloballyPositioned { listTop = it.positionInRoot().y }
}

/**
 * The web feed's side column (ui/web-shell) over the right of the page, [start] from its left: its top [top] under the sky, so it rises
 * with the sky as the page scrolls and then stays under the header, scrolling on its own when taller than the window. Once the site footer
 * scrolls up to it, it moves up with the footer rather than covering it.
 */
@Composable
internal fun WebSideColumn(
    state: FeedState,
    listState: LazyListState,
    placement: SidePlacement,
    top: Dp,
    start: Dp,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    var height by remember { mutableIntStateOf(0) }
    // Read by the lift as they are now: the remembered computation would otherwise keep the first composition's values.
    val topPx by rememberUpdatedState(with(density) { top.toPx() })
    val gapPx by rememberUpdatedState(with(density) { ABOVE_FOOTER.toPx() })
    val lift by remember {
        computedStateOf {
            val info = listState.layoutInfo
            val footer = info.visibleItemsInfo.firstOrNull { it.key == WEB_FOOTER_KEY } ?: return@computedStateOf 0f
            // The footer's top in the box: the list's place in it, then the footer's in the list.
            val footerTop = placement.listTop - placement.boxTop + footer.offset - info.viewportStartOffset
            minOf(0f, footerTop - gapPx - (topPx + height))
        }
    }
    Box(modifier.fillMaxHeight()) {
        FeedSideColumn(
            state,
            web = true,
            Modifier.offset(x = start)
                .width(WEB_SIDE_WIDTH)
                .graphicsLayer { translationY = lift }
                .padding(top = top)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp)
                .onSizeChanged { height = it.height },
        )
    }
}
