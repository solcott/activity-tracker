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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Keyboard focus's one look on every control that isn't a text field: a [FocusRing.Width] ring in the primary colour (6.8:1 on the surface,
 * so it passes 3:1 as a focus indicator in either theme) drawn just inside the control's bounds in its [shape], shown while the control has
 * focus that should show ([LocalFocusVisibility]: after a key press, never after a click).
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
        FocusRingIndication(ripple(), shape ?: AppHighlight.shape, MaterialTheme.colorScheme.primary)

    /** The ring alone, for a control whose own ripple is drawn already. */
    @Composable fun ringOnly(shape: Shape): IndicationNodeFactory = FocusRingIndication(null, shape, MaterialTheme.colorScheme.primary)
}

/**
 * Adds the [FocusRing] to a Material control that takes an [InteractionSource] and draws its own ripple: pass the same [source] to the
 * control, `Button(onClick, modifier.focusRing(source, shape), interactionSource = source)`. The ring follows the control's outer bounds,
 * so on a touch screen it sits just outside the visible pill, in the minimum touch size's margin.
 */
@Composable fun Modifier.focusRing(source: InteractionSource, shape: Shape): Modifier = indication(source, FocusRing.ringOnly(shape))

/** A remembered source for [focusRing] and the control it rings. */
@Composable fun rememberFocusRingSource(): MutableInteractionSource = remember { MutableInteractionSource() }

@Stable
private class FocusRingIndication(private val ripple: IndicationNodeFactory?, private val shape: Shape, private val color: Color) :
    IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        FocusRingNode(interactionSource, ripple?.create(interactionSource), shape, color)

    override fun equals(other: Any?): Boolean =
        other is FocusRingIndication && other.ripple == ripple && other.shape == shape && other.color == color

    override fun hashCode(): Int = (ripple.hashCode() * 31 + shape.hashCode()) * 31 + color.hashCode()
}

private class FocusRingNode(
    private val source: InteractionSource,
    ripple: DelegatableNode?,
    private val shape: Shape,
    private val color: Color,
) : DelegatingNode(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private var focused by mutableStateOf(false)

    init {
        ripple?.let { delegate(it) }
    }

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
        drawContent()
        // Read in draw, so a key press after a click brings the ring back without recomposing.
        val shown = focused && (currentValueOf(LocalFocusVisibility)?.fromKeyboard ?: true)
        if (!shown) return
        val stroke = FocusRing.Width.toPx()
        val half = stroke / 2
        val inner = Size(size.width - stroke, size.height - stroke)
        if (inner.width <= 0f || inner.height <= 0f) return
        translate(half, half) {
            drawOutline(shape.createOutline(inner, layoutDirection, this), color, style = Stroke(stroke))
        }
    }
}
