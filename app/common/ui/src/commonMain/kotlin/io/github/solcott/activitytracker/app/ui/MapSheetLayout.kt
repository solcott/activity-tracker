package io.github.solcott.activitytracker.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShowsFooter
import io.github.solcott.activitytracker.app.ui.adaptive.StripMotion
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.map_sheet_handle
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Where a [MapSheetLayout]'s sheet rests: low with its top showing, halfway up the map, or over all of it. */
enum class MapSheetDetent {
    Peek,
    Middle,
    Full,
}

/** A [MapSheetLayout]'s sheet: where it rests, and a way to move it there. Kept across configuration changes. */
@Stable
class MapSheetState internal constructor(initial: MapSheetDetent) {
    internal val draggable = AnchoredDraggableState(initial)

    /** Where the sheet rests now, or last rested while a drag moves it. */
    val detent: MapSheetDetent
        get() = draggable.settledValue

    /** Moves the sheet to [detent], animated. */
    suspend fun moveTo(detent: MapSheetDetent) {
        if (draggable.anchors.hasPositionFor(detent)) draggable.animateTo(detent)
    }

    internal companion object {
        val Saver: Saver<MapSheetState, MapSheetDetent> = Saver(save = { it.detent }, restore = { MapSheetState(it) })
    }
}

/** A [MapSheetState] resting at [initial] until moved, its place saved with the screen's. */
@Composable
fun rememberMapSheetState(initial: MapSheetDetent = MapSheetDetent.Middle): MapSheetState =
    rememberSaveable(saver = MapSheetState.Saver) { MapSheetState(initial) }

/**
 * A phone's map with a sheet over it (segments/path-page), as Apple Maps draws one: the [map] fills the space and the [sheet] rests at one
 * of three heights ([MapSheetDetent]): its top alone showing, halfway up, or over the whole map. The sheet is dragged by its grabber or by
 * its content: a list in it first moves the sheet up to full height and then scrolls, and pulling down from the list's top moves the sheet
 * down again. [map] is given how much of its lower part the resting sheet hides, so it can frame what it shows above the sheet. The sheet
 * looks as Material's standard bottom sheet does: the theme's extra-large top corners, its container colour and elevation, and its handle.
 *
 * A place page (ui/card-pages) gives the sheet a [head], its place sign as a board: drawn at the sheet's top, the grabber in its top margin
 * (in [grabberColor] when given), staying put while [sheet] scrolls under it, and setting the lowest height to its own unless [peekHeight]
 * says otherwise, so the sign alone shows there. Its first card marked with [mapSheetLead] sets the middle height to the head and that
 * card, with the top of whatever follows it showing (ui/card-pages); until it's laid out, or with no card marked, the middle is half the
 * space. The map always keeps at least a quarter of it.
 *
 * A live capture screen (DESIGN.md "Live capture") sets its own heights: [peekHeight] for the lowest and [middleHeight] for the middle
 * (else half the space), and [bottom], its controls, drawn over the sheet at the bottom of the space so they stay under the thumb at every
 * height.
 *
 * Explore (places/explore) keeps [top], its search and chips over the map, clear of the sheet even at full height, and has a [card], which
 * takes the sheet in the list's place while it's shown: the sheet slides away and one as tall as the card rests at the bottom, pulled down
 * to close it. The list's sheet comes back where it was.
 *
 * [under] runs the sheet that far past the space's foot, for a page whose space ends above the shell's floating Add: the sheet's heights
 * stay clear of Add, and its ground shows behind it. The list leaves the same room at its end.
 */
@OptIn(ExperimentalMaterial3Api::class) // BottomSheetDefaults: the standard sheet's shape, colour and elevation.
@Composable
fun MapSheetLayout(
    map: @Composable (coveredBottom: Dp) -> Unit,
    sheet: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    state: MapSheetState = rememberMapSheetState(),
    peekHeight: Dp? = null,
    middleHeight: Dp? = null,
    bottom: (@Composable () -> Unit)? = null,
    head: (@Composable () -> Unit)? = null,
    grabberColor: Color? = null,
    top: Dp = 0.dp,
    card: MapSheetCard = MapSheetCard.None,
    under: Dp = 0.dp,
) {
    val cardShown = card.shown
    // A full-window map: no site footer under it (ui/web-shell).
    CompositionLocalProvider(LocalShowsFooter provides false) {
        val draggable = state.draggable
        val density = LocalDensity.current
        val scope = rememberCoroutineScope()
        var headHeight by remember { mutableIntStateOf(0) }
        // How far the marked lead card's bottom is below the sheet body's top, while the list under the head is at its top.
        var leadBottom by remember { mutableIntStateOf(0) }
        var body by remember { mutableStateOf<LayoutCoordinates?>(null) }
        BoxWithConstraints(modifier.fillMaxSize()) {
            val height = with(density) { maxHeight.toPx() }
            val peek = peekPx(peekHeight, headHeight.takeIf { head != null && it > 0 }, density).coerceAtMost(height)
            val full = with(density) { top.toPx() }.coerceAtMost(height - peek)
            val middle =
                middlePx(middleHeight, headHeight.takeIf { head != null && leadBottom > 0 }?.plus(leadBottom), height, peek, density)
                    .coerceAtLeast(full)
            val anchors =
                remember(height, peek, middle, full) {
                    DraggableAnchors {
                        MapSheetDetent.Full at full
                        MapSheetDetent.Middle at middle
                        MapSheetDetent.Peek at height - peek
                    }
                }
            SideEffect { if (draggable.anchors != anchors) draggable.updateAnchors(anchors, draggable.targetValue) }
            // The resting sheet's top, not the dragged one's, so the map frames once the sheet settles, not on every frame of a drag.
            val restingTop = anchors.positionOf(draggable.settledValue)
            map(with(density) { (height - restingTop).toDp() })
            val fling = AnchoredDraggableDefaults.flingBehavior(draggable)
            val connection = remember(draggable, fling) { SheetScrollConnection(draggable, fling) }
            // How far the sheet has slid away for the card: none while the list shows, whole once the card has taken its place.
            val away by animateFloatAsState(if (cardShown) 1f else 0f, StripMotion.turn)
            Surface(
                // Past the space's foot by [under], where the sheet's ground shows behind the shell's Add.
                Modifier.wrapContentHeight(Alignment.Top, unbounded = true)
                    .fillMaxWidth()
                    .height(maxHeight - with(density) { full.toDp() } + under)
                    .offset {
                        val at = draggable.offset.takeUnless { it.isNaN() } ?: anchors.positionOf(draggable.targetValue)
                        IntOffset(0, (at + (height - at) * away).roundToInt())
                    }
                    .outOfReach(cardShown)
                    .nestedScroll(connection)
                    .anchoredDraggable(draggable, Orientation.Vertical, flingBehavior = fling),
                shape = BottomSheetDefaults.ExpandedShape,
                color = BottomSheetDefaults.ContainerColor,
                shadowElevation = BottomSheetDefaults.Elevation,
            ) {
                Column(Modifier.fillMaxSize()) {
                    SheetTop(
                        head = head,
                        grabberColor = grabberColor,
                        onHeadHeight = { headHeight = it },
                        onGrabber = { scope.launch { state.moveTo(next(draggable.settledValue)) } },
                    )
                    // Kept, so the sheet's content isn't recomposed for a new one (the local is static).
                    val onLead: (LayoutCoordinates) -> Unit = remember {
                        { lead ->
                            val within = body?.takeIf { it.isAttached && lead.isAttached }
                            val leadTop = within?.localPositionOf(lead, Offset.Zero)?.y
                            // A list scrolled away from its top moves the card; the middle keeps the height its top gave.
                            if (leadTop != null && leadTop >= 0f) leadBottom = (leadTop + lead.size.height).roundToInt()
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { body = it }) {
                        CompositionLocalProvider(LocalMapSheetLead provides onLead) { sheet() }
                    }
                }
            }
            CardSheet(card, Modifier.align(Alignment.BottomCenter))
            bottom?.let { Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) { it() } }
        }
    }
}

/** While [hidden], out of sight, this is out of a screen reader's and the keyboard's way too. */
private fun Modifier.outOfReach(hidden: Boolean): Modifier =
    if (hidden) focusProperties { canFocus = false }.clearAndSetSemantics {} else this

/**
 * The sheet's top: the grabber alone, or [head] with the grabber in its top margin, telling [onHeadHeight] how tall the head is. A screen
 * reader's action on the grabber calls [onGrabber].
 */
@Composable
private fun SheetTop(head: (@Composable () -> Unit)?, grabberColor: Color?, onHeadHeight: (Int) -> Unit, onGrabber: () -> Unit) {
    val handle = stringResource(Res.string.map_sheet_handle)
    val grabber =
        Modifier.fillMaxWidth().semantics {
            contentDescription = handle
            // A tap target for a screen reader: each use moves the sheet to its next height, from low up to full and back.
            customActions =
                listOf(
                    CustomAccessibilityAction(handle) {
                        onGrabber()
                        true
                    },
                )
        }
    if (head == null) {
        Box(grabber.padding(vertical = GRABBER_PADDING), contentAlignment = Alignment.Center) { Grabber(grabberColor) }
    } else {
        // The head under the grabber, which sits in its top margin.
        Box(Modifier.fillMaxWidth().onSizeChanged { onHeadHeight(it.height) }) {
            head()
            Box(grabber.padding(top = HEAD_GRABBER_TOP), contentAlignment = Alignment.Center) { Grabber(grabberColor) }
        }
    }
}

/** The lowest sheet's height in pixels: [peekHeight] when the screen sets one, else the head's measured [headPx], else [PEEK]. */
private fun peekPx(peekHeight: Dp?, headPx: Int?, density: Density): Float =
    with(density) { peekHeight?.toPx() ?: headPx?.toFloat() ?: PEEK.toPx() }

/**
 * The middle sheet's top in pixels from the space's top: [middleHeight] when the screen sets one, else the head and its lead card
 * ([leadPx], the lead's bottom below the sheet's top) with [LEAD_GAP] of what follows, else [MIDDLE_SHARE] of the space. It stays at or
 * above the lowest height and leaves the map at least [MIN_MAP_SHARE], or [LIVE_MAP_SHARE] for a set height.
 */
private fun middlePx(middleHeight: Dp?, leadPx: Int?, height: Float, peek: Float, density: Density): Float =
    with(density) {
        when {
            // A live screen's set height leaves the map a larger share, so a phone on its side or a short window still shows where
            // the athlete is above Record's middle sheet.
            middleHeight != null ->
                (height - middleHeight.toPx()).coerceIn(height * LIVE_MAP_SHARE, (height - peek).coerceAtLeast(height * LIVE_MAP_SHARE))
            leadPx != null -> (height - leadPx - LEAD_GAP.toPx()).coerceIn(height * MIN_MAP_SHARE, mapFloor(height, peek))
            else -> height * MIDDLE_SHARE
        }
    }

/** The lowest the middle sheet's top goes: the lowest sheet's top, unless that would leave the map less than [MIN_MAP_SHARE]. */
private fun mapFloor(height: Float, peek: Float): Float = (height - peek).coerceAtLeast(height * MIN_MAP_SHARE)

/** Reports a lead card's place to the [MapSheetLayout] whose sheet holds it; null outside one (a wide window's pane). */
private val LocalMapSheetLead = staticCompositionLocalOf<((LayoutCoordinates) -> Unit)?> { null }

/**
 * Marks a place page's first card in a [MapSheetLayout]'s sheet, so the sheet's middle height shows the head and this card (ui/card-pages).
 * Outside a map sheet it does nothing.
 */
fun Modifier.mapSheetLead(): Modifier = this then MapSheetLeadElement

/** [mapSheetLead] when [lead], for a page whose first card depends on what it shows. */
fun Modifier.mapSheetLead(lead: Boolean): Modifier = if (lead) mapSheetLead() else this

private data object MapSheetLeadElement : ModifierNodeElement<MapSheetLeadNode>() {
    override fun create() = MapSheetLeadNode()

    override fun update(node: MapSheetLeadNode) = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "mapSheetLead"
    }
}

private class MapSheetLeadNode : Modifier.Node(), GlobalPositionAwareModifierNode, CompositionLocalConsumerModifierNode {
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        currentValueOf(LocalMapSheetLead)?.invoke(coordinates)
    }
}

/** The height after [detent], going up and then wrapping back to the lowest. */
private fun next(detent: MapSheetDetent): MapSheetDetent =
    when (detent) {
        MapSheetDetent.Peek -> MapSheetDetent.Middle
        MapSheetDetent.Middle -> MapSheetDetent.Full
        MapSheetDetent.Full -> MapSheetDetent.Peek
    }

/**
 * Shares a drag between the sheet and a list in it, as Material's bottom sheet does: a drag up moves the sheet until it's at full height
 * before the list scrolls, and what a drag down leaves over once the list is at its top moves the sheet down. A fling does the same.
 */
private class SheetScrollConnection(private val sheet: AnchoredDraggableState<MapSheetDetent>, private val fling: FlingBehavior) :
    NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val delta = available.y
        return if (delta < 0 && source == NestedScrollSource.UserInput) Offset(0f, sheet.dispatchRawDelta(delta)) else Offset.Zero
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        if (source == NestedScrollSource.UserInput) Offset(0f, sheet.dispatchRawDelta(available.y)) else Offset.Zero

    override suspend fun onPreFling(available: Velocity): Velocity {
        val up = available.y
        val top = sheet.anchors.minPosition()
        return if (up < 0 && sheet.requireOffset() > top) {
            fling(up)
            available
        } else {
            Velocity.Zero
        }
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        fling(available.y)
        return available
    }

    /** Flings the sheet at [velocity] with its own fling behaviour, which lands it at the height the fling carries it to. */
    private suspend fun fling(velocity: Float) {
        sheet.anchoredDrag {
            val scroll =
                object : ScrollScope {
                    override fun scrollBy(pixels: Float): Float {
                        val from = sheet.requireOffset()
                        val to = (from + pixels).coerceIn(sheet.anchors.minPosition(), sheet.anchors.maxPosition())
                        dragTo(to)
                        return to - from
                    }
                }
            with(fling) { scroll.performFling(velocity) }
        }
    }
}

/** The lowest sheet's height showing: the grabber and a row's worth of what's under it. */
private val PEEK = 112.dp

/**
 * How much of what follows a lead card the middle height shows: the list's 12dp gap and as much again of the next card, whose top edge says
 * there is more.
 */
private val LEAD_GAP = 24.dp

/** The least share of the space the map keeps above a middle sheet sized to its lead card. */
private const val MIN_MAP_SHARE = 0.25f

/** The least of the space a live capture screen's map keeps above its middle sheet (Record's, in a short window). */
private const val LIVE_MAP_SHARE = 0.45f

/** How far down the map the sheet's middle height comes, as a share of the space: half, the map above and the list below. */
private const val MIDDLE_SHARE = 0.5f

private val GRABBER_PADDING = 22.dp

/** How far below the sheet's top edge the grabber sits over a [MapSheetLayout]'s head, in the top margin it leaves for it. */
private val HEAD_GRABBER_TOP = 8.dp
