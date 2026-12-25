package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * What lies over the foot of a scrolling page or sheet for a while, as the suggestions of an @ do (feed/mentions), and how the page makes
 * way for it: [coveredByFoot] on what scrolls, whose content ends [room] higher, and [staysAboveFoot] on a field, whose line being written
 * then scrolls clear of it. Nothing in the page changes size.
 */
@Stable
class FootCover {
    /** Where what lies over the foot starts, in the root; null for nothing. */
    private var top: Float? by mutableStateOf(null)

    /** Where the scrolling part is, in the root. */
    var viewport: Rect? by mutableStateOf(null)
        internal set

    /** Where a bar at the page's foot starts over the scrolling part, in the root; the foot itself without one. */
    val bar: Float?
        get() = viewport?.let { it.bottom - barHeight }

    internal var barHeight by mutableFloatStateOf(0f)

    /** How much of the scrolling part's left and right its content keeps clear of, in pixels: a camera or a navigation bar beside it. */
    var leftInset by mutableFloatStateOf(0f)
        internal set

    var rightInset by mutableFloatStateOf(0f)
        internal set

    /** How tall the scrolling part was with nothing over it. A sheet's is as tall as its content, which must not grow under the cover. */
    internal var openHeight = 0

    /** How much of the scrolling part's foot is under it, in pixels; none for 0. */
    val room: Int by derivedStateOf {
        val from = top
        val scrolls = viewport
        if (from == null || scrolls == null) 0 else (scrolls.bottom - from).roundToInt().coerceAtLeast(0)
    }

    internal val covered: Boolean
        get() = top != null

    /** Says where the cover is laid out: on it, while it shows. */
    fun placed(at: LayoutCoordinates?) {
        top = at?.positionInRoot()?.y
    }
}

/** The page's [FootCover]; null for a page nothing lies over. */
val LocalFootCover = staticCompositionLocalOf<FootCover?> { null }

/**
 * On what scrolls in a page or sheet under a [FootCover]: before its `verticalScroll`. [page] is what the page around it takes of it: at
 * its foot the bar that lies over it, and at its sides what its content keeps clear of.
 */
@Composable
fun Modifier.coveredByFoot(page: PaddingValues = PaddingValues()): Modifier {
    val cover = LocalFootCover.current ?: return this
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val barHeight = with(density) { page.calculateBottomPadding().toPx() }
    val left = with(density) { page.calculateLeftPadding(direction).toPx() }
    val right = with(density) { page.calculateRightPadding(direction).toPx() }
    return onGloballyPositioned {
        cover.viewport = it.boundsInRoot()
        cover.barHeight = barHeight
        cover.leftInset = left
        cover.rightInset = right
    }
        .layout { measurable, constraints ->
            val kept = cover.openHeight.takeIf { cover.covered && it > 0 } ?: Constraints.Infinity
            val placeable =
                measurable.measure(constraints.copy(maxHeight = maxOf(constraints.minHeight, minOf(constraints.maxHeight, kept))))
            if (!cover.covered) cover.openHeight = placeable.height
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }
}

/** On a field: keeps its line being written above a [FootCover], as it opens and as the text goes on. */
@Composable
fun Modifier.staysAboveFoot(): Modifier {
    val cover = LocalFootCover.current ?: return this
    val line = remember(cover) { LastSeen() }
    val withRoom = remember(cover) { { asked: Rect -> asked.copy(bottom = asked.bottom + cover.room) } }
    val room = cover.room
    LaunchedEffect(line, room) { if (room > 0) line.showAgain() }
    return this then SeenWithRoom(line, "staysAboveFoot", withRoom)
}

/** What last asked to be seen in a [SeenWithRoom], which can ask again. */
private class LastSeen {
    var node: SeenWithRoomNode? = null

    suspend fun showAgain() {
        node?.showAgain()
    }
}

/** Asks for whatever is asked into view with [room] around it, so what scrolls brings it clear of what hides that much. */
private data class SeenWithRoom(val last: LastSeen, val name: String, val room: (Rect) -> Rect) : ModifierNodeElement<SeenWithRoomNode>() {
    override fun create() = SeenWithRoomNode(last, room)

    override fun update(node: SeenWithRoomNode) {
        node.last = last
        node.room = room
        last.node = node
    }

    override fun InspectorInfo.inspectableProperties() {
        name = this@SeenWithRoom.name
    }
}

private class SeenWithRoomNode(var last: LastSeen, var room: (Rect) -> Rect) : Modifier.Node(), BringIntoViewModifierNode {
    private var asked: (() -> Rect?)? = null

    override fun onAttach() {
        last.node = this
    }

    override fun onDetach() {
        if (last.node === this) last.node = null
        asked = null
    }

    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) {
        asked = { boundsHere(childCoordinates, boundsProvider) }
        showAgain()
    }

    suspend fun showAgain() {
        val bounds = asked ?: return
        bringIntoView { bounds()?.let(room) }
    }
}

/**
 * What [child] asks to be seen, [bounds], where this node has it; null once either has left the screen, since what scrolls asks again on
 * later frames, by when a section may have closed over the field.
 */
private fun Modifier.Node.boundsHere(child: LayoutCoordinates, bounds: () -> Rect?): Rect? {
    if (!isAttached || !child.isAttached) return null
    return bounds()?.translate(requireLayoutCoordinates().localPositionOf(child))
}

/**
 * On the content of what scrolls under a page's bars, [page] being what they take of it: a field being written in, or anything else asked
 * into view, comes clear of them, and does so again as they grow (the keyboard under a save bar). A [FootCover] over the foot has its own
 * room ([staysAboveFoot]).
 */
@Composable
internal fun Modifier.staysClearOfBars(page: PaddingValues): Modifier {
    val density = LocalDensity.current
    val top = with(density) { page.calculateTopPadding().toPx() }
    val bottom = with(density) { (page.calculateBottomPadding() + CLEAR_OF_FOOT).toPx() }
    val cover = LocalFootCover.current
    val bars = remember { Bars() }
    bars.top = top
    bars.foot = { if ((cover?.room ?: 0) > 0) 0f else bottom }
    LaunchedEffect(bars, bottom) {
        if (bottom > bars.shown) bars.last.showAgain()
        bars.shown = bottom
    }
    return this then SeenWithRoom(bars.last, "staysClearOfBars", bars.clear)
}

/** Room left between the line being written and the foot's bar, for the edge of its field. */
private val CLEAR_OF_FOOT = 16.dp

/** What a page's bars hide of what scrolls under them, in pixels, and how much its foot hid when last laid out. */
private class Bars {
    var top = 0f
    var foot: () -> Float = { 0f }
    var shown = 0f
    val last = LastSeen()
    val clear: (Rect) -> Rect = { it.copy(top = it.top - top, bottom = it.bottom + foot()) }
}
