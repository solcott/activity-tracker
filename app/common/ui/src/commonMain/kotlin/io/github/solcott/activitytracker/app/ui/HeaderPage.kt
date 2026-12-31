package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppVerticalScrollbar
import io.github.solcott.activitytracker.app.ui.adaptive.CardsMaxWidth
import io.github.solcott.activitytracker.app.ui.adaptive.PageHeader
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.SidePaneWidth
import io.github.solcott.activitytracker.app.ui.adaptive.contentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.readableSpan
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf

// The page that opens on a coloured header (DESIGN.md "Activity header", "Club header"): what its bar shows of it, its picture beside its
// words, and its two columns in a wide window.

/**
 * From 840dp: the [head] across the page over two columns, the [lead] at most [leadMax] wide and a [SidePaneWidth] [trailing] one. The head
 * scrolls away with the page and the columns then scroll on their own, so the trailing one stays in view; on the web the site footer
 * follows both ([PanesThenFooter]). [head] gets how far the columns' content stands from the window's edges, for its words to start and its
 * picture to end there, and each column the padding of its list, [leadList] or [trailingList], which its scrollbar follows.
 */
@Composable
fun HeaderOverColumns(
    leadList: LazyListState,
    trailingList: LazyListState,
    contentPadding: PaddingValues,
    page: PanesScroll,
    head: @Composable (start: Dp, end: Dp) -> Unit,
    lead: @Composable BoxWithConstraintsScope.(PaddingValues) -> Unit,
    trailing: @Composable BoxScope.(PaddingValues) -> Unit,
    modifier: Modifier = Modifier,
    leadMax: Dp = CardsMaxWidth,
) {
    val gutter = PageRhythm.Gutter
    val foot = PaddingValues(bottom = contentPadding.calculateBottomPadding())
    val padding = foot + PaddingValues(start = gutter, end = gutter, bottom = gutter)
    PanesThenFooter(
        persistentListOf(trailingList, leadList),
        modifier.padding(top = contentPadding.calculateTopPadding()),
        page,
        head = {
            BoxWithConstraints {
                // The words on the columns' own edges.
                val span = readableSpan(maxWidth, contentAlignment(), SidePaneWidth + leadMax, inset = gutter)
                head(span.start + gutter, maxWidth - span.start - span.width + gutter)
            }
        },
    ) { panes ->
        // Under the web shell's heading and inside its row (ui/web-shell); elsewhere centred.
        Row(panes.readableWidth(SidePaneWidth + leadMax, inset = gutter)) {
            BoxWithConstraints(Modifier.weight(1f, fill = false).widthIn(max = leadMax).fillMaxHeight()) {
                lead(padding)
                AppVerticalScrollbar(leadList, Modifier.align(Alignment.CenterEnd).padding(foot).fillMaxHeight())
            }
            Box(Modifier.width(SidePaneWidth).fillMaxHeight()) {
                trailing(padding)
                AppVerticalScrollbar(trailingList, Modifier.align(Alignment.CenterEnd).padding(foot).fillMaxHeight())
            }
        }
    }
}

/**
 * A header's [words] on the leading side, [start] from its edge and [top] from its top, and its [picture] over the page's trailing column
 * ([SidePaneWidth], or less in a narrower window), [end] from the other edge and its foot [BesidePictureGap] clear of the header's. The
 * picture is asked to be as tall as the words, within [FRAME_HEIGHTS], so a long description doesn't stretch it.
 */
@Composable
fun BesidePicture(
    start: Dp,
    end: Dp,
    words: @Composable () -> Unit,
    picture: @Composable (height: Dp) -> Unit,
    modifier: Modifier = Modifier,
    top: Dp = BesidePictureGap,
) {
    SubcomposeLayout(modifier) { constraints ->
        val width = constraints.maxWidth
        val lead = start.roundToPx()
        val trail = end.roundToPx()
        val gap = COLUMN_GAP.roundToPx()
        val above = top.roundToPx()
        val room = (width - lead - trail).coerceAtLeast(0)
        val beside = minOf(TRAILING_WIDTH.roundToPx(), (room - gap).coerceAtLeast(0) / 2)
        val text = subcompose(0, words).map { it.measure(Constraints.fixedWidth((room - gap - beside).coerceAtLeast(0))) }
        val said = text.maxOfOrNull { it.height } ?: 0
        val drawn = subcompose(1) { picture(said.toDp().coerceIn(FRAME_HEIGHTS)) }.map { it.measure(Constraints.fixedWidth(beside)) }
        val height = above + maxOf(said, drawn.maxOfOrNull { it.height } ?: 0) + BesidePictureGap.roundToPx()
        layout(width, height) {
            text.forEach { it.placeRelative(lead, above) }
            drawn.forEach { it.placeRelative(width - trail - beside, above) }
        }
    }
}

/** A header's top and foot with its picture beside its words. */
val BesidePictureGap: Dp = 24.dp

/** The picture beside the words is over the trailing column's own content, and as far from the words as the columns are apart. */
private val TRAILING_WIDTH = SidePaneWidth - PageRhythm.Gutter * 2
private val COLUMN_GAP = PageRhythm.Gutter * 2

/** How tall a framed picture may be: never a sliver, nor stretched by a long description. */
private val FRAME_HEIGHTS = 270.dp..360.dp

/**
 * What the bar shows of a page that opens on a coloured header: its title once the header's own has scrolled away, and the header's colour
 * while the header is under it (feed/activity-page-layout). The page in view says, by its scroll; before it has loaded the bar is the
 * header's already.
 */
@Stable
class PageHeadline {
    private var titleGone: State<Boolean>? by mutableStateOf(null)
    private var headerGone: State<Boolean>? by mutableStateOf(null)
    private var underPhoto: State<Boolean>? by mutableStateOf(null)

    val gone: Boolean
        get() = titleGone?.value ?: false

    val header: PageHeader
        get() =
            when {
                headerGone?.value == true -> PageHeader.Gone
                underPhoto?.value == true -> PageHeader.UnderPhoto
                else -> PageHeader.UnderBar
            }

    /** Follows whether the header's [title] and the [header] itself have gone, and whether its [photo] is under the bar, if it has one. */
    fun follow(title: State<Boolean>, header: State<Boolean>, photo: State<Boolean>? = null) {
        titleGone = title
        headerGone = header
        underPhoto = photo
    }
}

/** Where the header's title ends in the page's first item, and the header itself: [item] marks the item's root, [header] the header. */
@Stable
class TitlePlace {
    private var root: LayoutCoordinates? = null

    /** Pixels from the item's top to the title's top; null until laid out. */
    var top: Int? by mutableStateOf(null)
        private set

    /** Pixels from the item's top to the title's bottom; null until laid out. */
    var bottom: Int? by mutableStateOf(null)
        private set

    /** Pixels from the item's top, which is the header's, to its foot. */
    var foot: Int? by mutableStateOf(null)
        private set

    val item: Modifier = Modifier.onPlaced { root = it }

    val header: Modifier = Modifier.onSizeChanged { foot = it.height }

    fun placed(title: LayoutCoordinates) {
        val item = root?.takeIf { it.isAttached } ?: return
        val y = item.localPositionOf(title, Offset.Zero).y
        top = y.roundToInt()
        bottom = (y + title.size.height).roundToInt()
    }
}
