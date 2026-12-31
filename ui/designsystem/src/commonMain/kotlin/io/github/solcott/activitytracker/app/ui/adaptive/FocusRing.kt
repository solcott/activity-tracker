package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Keyboard focus's one look on every control that isn't a text field: a [FocusRing.Width] ring in the primary colour (6.8:1 on the surface,
 * so it passes 3:1 as a focus indicator in either theme) drawn just inside the control's bounds in its [shape], with a second ring of the
 * same width in the surface colour just inside it, shown while the control has focus that should show ([LocalFocusVisibility]: after a key
 * press, never after a click). The inner ring is what shows on a control filled with the primary colour (a filled button), where the outer
 * one matches the fill.
 *
 * [AppTheme][io.github.solcott.activitytracker.app.ui.theme.AppTheme] provides [FocusRing.indication] as the default indication, so every
 * `clickable`, `toggleable` and `selectable` that takes the default (a [highlight]ed row, a card, a strip) shows it over its ripple. A
 * Material control that draws its own ripple (a button, a chip) adds the ring with [focusRing].
 */
object FocusRing {
    /** The ring's stroke. */
    val Width: Dp = 2.dp

    /**
     * The ripple and, over it, the ring in [shape] (null: the theme's medium shape, a [highlight]'s, clipped to whatever the control
     * clipped itself to).
     */
    @Composable
    fun indication(shape: Shape? = null): IndicationNodeFactory =
        FocusRingIndication(ripple(), shape ?: AppHighlight.shape, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surface)

    /**
     * The ring alone, for a control whose own ripple is drawn already, or one on a ground of its own (the desktop panel's dusk) that passes
     * the [color] that reads on it and its ground as [inner]. With an [outset] the rings go round the control outside its bounds instead,
     * for a control too small to ring inside itself (a slider's thumb), the inner ring then the gap between the control and the outer one.
     */
    @Composable
    fun ringOnly(
        shape: Shape,
        color: Color = MaterialTheme.colorScheme.primary,
        inner: Color = MaterialTheme.colorScheme.surface,
        outset: Dp = 0.dp,
    ): IndicationNodeFactory = FocusRingIndication(null, shape, color, inner, outset)
}

/**
 * Adds the [FocusRing] to a Material control that takes an [InteractionSource] and draws its own ripple: pass the same [source] to the
 * control, `Button(onClick, modifier.focusRing(source, shape), interactionSource = source)`. The ring follows the control's outer bounds,
 * so on a touch screen it sits just outside the visible pill, in the minimum touch size's margin.
 */
@Composable fun Modifier.focusRing(source: InteractionSource, shape: Shape): Modifier = indication(source, FocusRing.ringOnly(shape))

/**
 * A rounded container that clips the controls inside it to its [corner]s ([AppTile]). A ring whose control reaches one of the container's
 * corners (a control spanning a tile, at its top or bottom) takes that corner, concentric with it, where its own shape's smaller corner
 * would be cut off by the clip; its other corners keep the control's shape.
 */
@Stable
internal class FocusRingClip(val corner: Dp) {
    /** Where the container is, set as it is placed. */
    internal var coordinates: LayoutCoordinates? = null
}

/** The [FocusRingClip] the controls in this content are clipped by, if any. */
internal val LocalFocusRingClip = staticCompositionLocalOf<FocusRingClip?> { null }

/** A remembered source for [focusRing] and the control it rings. */
@Composable fun rememberFocusRingSource(): MutableInteractionSource = remember { MutableInteractionSource() }

@Stable
private class FocusRingIndication(
    private val ripple: IndicationNodeFactory?,
    private val shape: Shape,
    private val color: Color,
    private val inner: Color,
    private val outset: Dp = 0.dp,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        FocusIndicationNode(interactionSource, ripple, shape, color, inner, outset)

    override fun equals(other: Any?): Boolean =
        other is FocusRingIndication &&
            other.ripple == ripple &&
            other.shape == shape &&
            other.color == color &&
            other.inner == inner &&
            other.outset == outset

    override fun hashCode(): Int =
        (((ripple.hashCode() * 31 + shape.hashCode()) * 31 + color.hashCode()) * 31 + inner.hashCode()) * 31 + outset.hashCode()
}

/**
 * The ripple with the ring over it, as two delegates of a node that draws nothing itself: Compose doesn't look inside a node that draws for
 * what it delegates to draw, so a ring drawing here would leave the ripple undrawn. Both delegates are asked to draw, in the order they
 * were delegated: the ripple draws the content with itself over it, then the ring draws only its outline, or the content would be drawn
 * twice. With no ripple the ring draws the content.
 */
private class FocusIndicationNode(
    source: InteractionSource,
    ripple: IndicationNodeFactory?,
    shape: Shape,
    color: Color,
    inner: Color,
    outset: Dp,
) : DelegatingNode() {
    init {
        ripple?.let { delegate(it.create(source)) }
        delegate(FocusRingNode(source, shape, color, inner, outset, drawsContent = ripple == null))
    }
}

private class FocusRingNode(
    private val source: InteractionSource,
    private val shape: Shape,
    private val color: Color,
    private val inner: Color,
    private val outset: Dp,
    private val drawsContent: Boolean,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private var focused by mutableStateOf(false)

    override fun onAttach() {
        coroutineScope.launch {
            var count = 0
            source.interactions.collect {
                when (it) {
                    is FocusInteraction.Focus -> count++
                    is FocusInteraction.Unfocus -> count--
                }
                val now = count > 0
                if (now != focused) {
                    focused = now
                    invalidateDraw()
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        if (drawsContent) drawContent()
        // Read in draw, so a key press after a click brings the ring back without recomposing.
        val shown = focused && (currentValueOf(LocalFocusVisibility)?.fromKeyboard ?: true)
        if (!shown) return
        val stroke = FocusRing.Width.toPx()
        val clip = currentValueOf(LocalFocusRingClip)
        val corners = clip?.let { cornersReached(it) }
        val clipCorner = clip?.corner?.toPx() ?: 0f
        // Each stroke's centre line: the outer ring's half a stroke in from the bounds (or from the outset), the inner ring's one stroke
        // further.
        val outerInset = stroke / 2 - outset.toPx()
        ring(outerInset, stroke, color, corners, clipCorner)
        ring(outerInset + stroke, stroke, inner, corners, clipCorner)
    }

    /** Which of the [clip]'s corners this control reaches, or null when it reaches none or either isn't placed. */
    private fun cornersReached(clip: FocusRingClip): CornersReached? {
        val container = clip.coordinates?.takeIf { it.isAttached }
        val self = requireLayoutCoordinates()
        if (container == null || !self.isAttached) return null
        val bounds = container.localBoundingBoxOf(self, clipBounds = false)
        val left = bounds.left <= EDGE_TOLERANCE
        val top = bounds.top <= EDGE_TOLERANCE
        val right = bounds.right >= container.size.width - EDGE_TOLERANCE
        val bottom = bounds.bottom >= container.size.height - EDGE_TOLERANCE
        val reached = CornersReached(left && top, right && top, right && bottom, left && bottom)
        return reached.takeIf { it.any }
    }

    /**
     * A [width] stroke in [shape] whose centre line is [inset] inside the bounds, its corners in [corners] concentric with the clip's
     * [clipCorner] instead.
     */
    private fun ContentDrawScope.ring(inset: Float, width: Float, ringColor: Color, corners: CornersReached?, clipCorner: Float) {
        val ringSize = Size(size.width - inset * 2, size.height - inset * 2)
        if (ringSize.width <= 0f || ringSize.height <= 0f) return
        val outline = shape.createOutline(ringSize, layoutDirection, this)
        translate(inset, inset) {
            drawOutline(corners?.let { outline.within(it, clipCorner - inset) } ?: outline, ringColor, style = Stroke(width))
        }
    }
}

/** How far, in pixels, a control's edge may sit from its container's and still reach it. */
private const val EDGE_TOLERANCE = 1f

/** Which of a container's corners a control reaches: top left, top right, bottom right, bottom left. */
private class CornersReached(val topLeft: Boolean, val topRight: Boolean, val bottomRight: Boolean, val bottomLeft: Boolean) {
    val any: Boolean
        get() = topLeft || topRight || bottomRight || bottomLeft
}

/** This outline with the [corners] reached rounded by [radius], or null when its shape has no corners to change. */
private fun Outline.within(corners: CornersReached, radius: Float): Outline? {
    val rect =
        when (this) {
            is Outline.Rounded -> roundRect
            is Outline.Rectangle -> RoundRect(rect)
            is Outline.Generic -> return null
        }
    val clipped = CornerRadius(radius.coerceAtLeast(0f))
    return Outline.Rounded(
        RoundRect(
            rect.left,
            rect.top,
            rect.right,
            rect.bottom,
            topLeftCornerRadius = if (corners.topLeft) clipped else rect.topLeftCornerRadius,
            topRightCornerRadius = if (corners.topRight) clipped else rect.topRightCornerRadius,
            bottomRightCornerRadius = if (corners.bottomRight) clipped else rect.bottomRightCornerRadius,
            bottomLeftCornerRadius = if (corners.bottomLeft) clipped else rect.bottomLeftCornerRadius,
        ),
    )
}
