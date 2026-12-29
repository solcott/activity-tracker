package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The widest a column of text and cards gets before it reads badly: a phone-like column, centred, on desktop and wide web windows. */
val ReadableMaxWidth = 720.dp

/**
 * Where a page's readable column stands in its width (ui/web-shell): [Center]ed, as everywhere but the web, or from the web shell's
 * [Start], under the page's heading.
 */
@Immutable
sealed interface ContentAlignment {
    @Immutable data object Center : ContentAlignment

    /**
     * Under the heading, from [ContentAlignment.START_MIN] wide: the column's left edge is the heading's, [margin] inside the shell's
     * [WebChromeMaxWidth], and the right of the page is left to a side column or empty. Narrower, centred.
     */
    @Immutable data class Start(val margin: Dp) : ContentAlignment

    companion object {
        /** From this wide a [Start] column stands under the heading: the expanded width (ui/window-layout). */
        val START_MIN: Dp = WindowWidth.EXPANDED_MIN
    }
}

/**
 * How a readable column stands: the web shell provides [ContentAlignment.Start]; everything else is centred. It applies only while the
 * shell frames the page ([LocalWebChrome]): a pane beside another (Settings' list and page) keeps its own centred layout.
 */
val LocalContentAlignment = staticCompositionLocalOf<ContentAlignment> { ContentAlignment.Center }

/** [LocalContentAlignment] where the web shell frames the page, else [ContentAlignment.Center]. */
@Composable
@ReadOnlyComposable
fun contentAlignment(): ContentAlignment = if (LocalWebChrome.current == null) ContentAlignment.Center else LocalContentAlignment.current

/**
 * Where a readable column of at most [max] stands in [width] under [alignment]: from [ContentAlignment.Start]'s edge when it applies, else
 * centred, with at least [minSide] each side. [reserve] keeps that much of the page right of the column for a side column (the web feed's),
 * narrowing the column rather than the side column. [inset] is how far the column's own content pads its cards in: under the heading the
 * span reaches out by it on each side, so the cards' edges, not the padding's, line up with the heading.
 */
@Suppress("LongParameterList") // The window, where it lines up, and what the column keeps, leaves and reaches out by.
fun readableSpan(
    width: Dp,
    alignment: ContentAlignment,
    max: Dp = ReadableMaxWidth,
    minSide: Dp = 0.dp,
    reserve: Dp = 0.dp,
    inset: Dp = 0.dp,
): ReadableSpan {
    if (alignment is ContentAlignment.Start && width >= ContentAlignment.START_MIN) {
        val page = minOf(width, WebChromeMaxWidth) - alignment.margin * 2
        val start = maxOf(0.dp, (width - WebChromeMaxWidth) / 2) + alignment.margin - inset
        return ReadableSpan(start.coerceAtLeast(0.dp), (minOf(max, page - reserve) + inset * 2).coerceAtLeast(0.dp))
    }
    val side = maxOf(minSide, (width - max) / 2)
    return ReadableSpan(side, (width - side * 2).coerceAtLeast(0.dp))
}

/**
 * The widest a list whose rows pad themselves by [PageRhythm.Gutter] gets: [ReadableMaxWidth], and in desktop's shell the rows' padding
 * past it on each side, so their text starts at the page's large title ([DesktopTopBar]) and not a gutter in from it. The web lines them up
 * by [readableSpan]'s inset instead, and Android's title is in its bar.
 */
@Composable
@ReadOnlyComposable
fun paddedRowsMaxWidth(): Dp = if (LocalDesktopChrome.current == null) ReadableMaxWidth else ReadableMaxWidth + PageRhythm.Gutter * 2

/** A readable column's left edge and width in its page ([readableSpan]). */
@Immutable data class ReadableSpan(val start: Dp, val width: Dp)

/**
 * Caps a non-lazy column at [max], centred, or under the heading where the web shell aligns content to it ([LocalContentAlignment]). Put it
 * inside any `verticalScroll`, so the whole width still scrolls.
 */
fun Modifier.readableWidth(max: Dp = ReadableMaxWidth, inset: Dp = 0.dp): Modifier = this then ReadableWidthElement(max, inset)

private data class ReadableWidthElement(val max: Dp, val inset: Dp) : ModifierNodeElement<ReadableWidthNode>() {
    override fun create() = ReadableWidthNode(max, inset)

    override fun update(node: ReadableWidthNode) {
        node.max = max
        node.inset = inset
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "readableWidth"
        properties["max"] = max
        properties["inset"] = inset
    }
}

/** Fills the width it's given and lays its content [readableSpan] wide and in its place. */
private class ReadableWidthNode(var max: Dp, var inset: Dp) : Modifier.Node(), LayoutModifierNode, CompositionLocalConsumerModifierNode {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        if (!constraints.hasBoundedWidth) {
            val placeable = measurable.measure(constraints.copy(maxWidth = minOf(constraints.maxWidth, max.roundToPx())))
            return layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }
        val width = constraints.maxWidth
        val alignment = if (currentValueOf(LocalWebChrome) == null) ContentAlignment.Center else currentValueOf(LocalContentAlignment)
        val span = readableSpan(width.toDp(), alignment, max, inset = inset)
        val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = minOf(span.width.roundToPx(), width)))
        // Under the heading from its edge; otherwise centred, as `wrapContentWidth` centred it.
        val underHeading = alignment is ContentAlignment.Start && width.toDp() >= ContentAlignment.START_MIN
        return layout(width, placeable.height) {
            if (underHeading) {
                placeable.placeRelative(span.start.roundToPx(), 0)
            } else {
                placeable.place(Alignment.CenterHorizontally.align(placeable.width, width, layoutDirection), 0)
            }
        }
    }
}

/**
 * Hosts a full-width list whose items sit in a [ReadableMaxWidth] column, centred or under the heading ([LocalContentAlignment]). [content]
 * gets the padding to use as its `contentPadding`: [contentPadding] (a `Scaffold`'s, so the list starts below the bars but scrolls under
 * them) plus the side margins, so the margins still scroll the list. On desktop and web a scrollbar runs down the right edge, clear of the
 * bars.
 */
@Composable
fun ReadableList(
    state: LazyListState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    minSidePadding: Dp = 16.dp,
    /** Room kept right of the column for a side column ([readableSpan]); only where the column stands under the heading. */
    reserve: Dp = 0.dp,
    /** How far the items pad their cards in ([readableSpan]), so the cards' edges line up with the heading. */
    inset: Dp = 0.dp,
    /** The widest the column gets; a page whose heading is part of its header lets it reach the heading's edges. */
    max: Dp = ReadableMaxWidth,
    content: @Composable (contentPadding: PaddingValues) -> Unit,
) {
    ReportPaneScroll(state)
    val alignment = contentAlignment()
    BoxWithConstraints(modifier) {
        val span = readableSpan(maxWidth, alignment, max, minSide = minSidePadding, reserve = reserve, inset = inset)
        val end = maxOf(minSidePadding, maxWidth - span.start - span.width)
        val bleed = LocalPageBleed.current ?: if (maxWidth < WindowWidth.MEDIUM_MIN) PageRhythm.Gutter else 0.dp
        CompositionLocalProvider(LocalPageBleed provides bleed) {
            content(contentPadding + PaddingValues(start = span.start, end = end))
        }
        AppVerticalScrollbar(state, Modifier.align(Alignment.CenterEnd).padding(contentPadding).fillMaxHeight())
    }
}

/**
 * A column scrolled by [state], with a scrollbar on desktop and web. Pad the scrolled column by [contentPadding] (a `Scaffold`'s) inside
 * its `verticalScroll`, so it scrolls under the bars; the scrollbar stays clear of them.
 */
@Composable
fun ScrollbarBox(
    state: ScrollState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    content: @Composable () -> Unit,
) {
    ReportPaneScroll(state)
    Box(modifier) {
        content()
        AppVerticalScrollbar(state, Modifier.align(Alignment.CenterEnd).padding(contentPadding).fillMaxHeight())
    }
}

/**
 * A screen's scrolling column of text and cards: [content] in a [readableWidth] column with a 16dp margin, padded by [contentPadding] (a
 * `Scaffold`'s) inside the scroll so it scrolls under the bars, and a [ScrollbarBox] scrollbar. Under a [FootCover] its last rows can
 * scroll above it too. A field being written in stays clear of the bars, the keyboard under them included. [max] widens the column for a
 * page that lays more than its text in it (a web form beside its side pane).
 */
@Composable
fun ReadableScrollColumn(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    state: ScrollState = rememberScrollState(),
    max: Dp = paddedRowsMaxWidth(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val cover = LocalFootCover.current
    val hidden = with(LocalDensity.current) { (cover?.room ?: 0).toDp() } - contentPadding.calculateBottomPadding()
    ScrollbarBox(state, modifier.coveredByFoot(contentPadding), contentPadding) {
        // The web shell's site footer, across the window under the column or at its foot (ui/web-shell).
        FooterAtFoot(contentPadding = contentPadding, state = state) {
            Column(
                Modifier.staysClearOfBars(contentPadding)
                    .readableWidth(max, inset = 16.dp)
                    .padding(16.dp)
                    .padding(bottom = hidden.coerceAtLeast(0.dp)),
                verticalArrangement = verticalArrangement,
                content = content,
            )
        }
    }
}

/** A scrollbar for a lazy list on desktop and web. Phones have none: their lists show a transient indicator of their own, or none. */
@Composable expect fun AppVerticalScrollbar(state: LazyListState, modifier: Modifier = Modifier)

/** A scrollbar for a lazy grid on desktop and web; nothing on phones. */
@Composable expect fun AppVerticalScrollbar(state: LazyGridState, modifier: Modifier = Modifier)

/** A scrollbar for a scrolling column on desktop and web; nothing on phones. */
@Composable expect fun AppVerticalScrollbar(state: ScrollState, modifier: Modifier = Modifier)

/** The hand cursor web pages show over links and buttons. Pointerless platforms ignore it. */
fun Modifier.handCursor(): Modifier = pointerHoverIcon(PointerIcon.Hand)
