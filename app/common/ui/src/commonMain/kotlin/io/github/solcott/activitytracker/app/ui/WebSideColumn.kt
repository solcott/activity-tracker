package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.WebChromeMaxWidth
import io.github.solcott.activitytracker.app.ui.adaptive.webChromeMargin

/** A web page's side column's width (ui/web-shell): what the 1040dp page leaves beside a 720dp list and the gap. */
internal val WEB_SIDE_WIDTH = 296.dp

/** The gap between a web page's list and its side column. */
internal val WEB_SIDE_GAP = 24.dp

/** What a list keeps free on its right for a [WebSideColumn] (`ReadableList`'s `reserve`). */
val WebSideReserve: Dp = WEB_SIDE_WIDTH + WEB_SIDE_GAP

/**
 * Where a web page's list and the box over it stand on screen, so the side column can keep clear of the site footer as it scrolls up under
 * it ([WebSideColumn]).
 */
@Stable
class SidePlacement {
    internal var boxTop by mutableFloatStateOf(0f)
    internal var listTop by mutableFloatStateOf(0f)

    /**
     * The column's height as shown, with the gap it keeps above the footer: a shorter list leaves the footer below it ([webFooterItem]).
     */
    internal var columnHeight by mutableIntStateOf(0)

    /** The footer's own height, without the gap its list item opens above it. */
    internal var footerHeight by mutableIntStateOf(0)

    /** On the list. */
    val list: Modifier = Modifier.onGloballyPositioned { listTop = it.positionInRoot().y }
}

/**
 * A web page's side column (ui/web-shell) over the right of the page, ending where the shell's row does: its top [top] under the sky, so it
 * rises with the sky as the page scrolls and then stays under the header, scrolling on its own when taller than the window. Once the site
 * footer ([webFooterItem], in [listState]'s list) scrolls up to it, it moves up with the footer rather than covering it. The list keeps
 * [WebSideReserve] free for it.
 */
@Composable
fun WebSideColumn(
    listState: LazyListState,
    placement: SidePlacement,
    top: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    // Read by the lift as it is now: the remembered computation would otherwise keep the first composition's value.
    val topPx by rememberUpdatedState(with(density) { top.toPx() })
    val lift by remember {
        computedStateOf {
            val info = listState.layoutInfo
            val footer = info.visibleItemsInfo.firstOrNull { it.key == WEB_FOOTER_KEY } ?: return@computedStateOf 0f
            // The footer's top in the box: the list's place in it, then the footer's in the list.
            val footerTop =
                placement.listTop - placement.boxTop + footer.offset + footer.size - placement.footerHeight - info.viewportStartOffset
            minOf(0f, footerTop - (topPx + placement.columnHeight))
        }
    }
    Box(modifier.fillMaxSize().onGloballyPositioned { placement.boxTop = it.positionInRoot().y }, contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = WebChromeMaxWidth).fillMaxWidth().padding(horizontal = webChromeMargin(compact = false))) {
            Box(
                Modifier.align(Alignment.TopEnd)
                    .width(WEB_SIDE_WIDTH)
                    .graphicsLayer { translationY = lift }
                    .padding(top = top)
                    // The height it shows, not its content's: a column taller than the window scrolls.
                    .onSizeChanged { placement.columnHeight = it.height }
                    .verticalScroll(rememberScrollState())
                    // Also the gap it keeps above the footer.
                    .padding(bottom = 16.dp),
                propagateMinConstraints = true,
            ) {
                content()
            }
        }
    }
}
