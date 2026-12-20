package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.RangeSliderState
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * A slider with two thumbs choosing a range within [valueRange], such as a stretch along a route. Material's on every platform, coloured by
 * `AppTheme`: a thumb drags, a tap moves the nearer thumb, and a focused thumb steps with the arrow keys. [onValueChangeFinished] fires
 * when a drag ends. With [labels], each thumb reads to a screen reader by its own name and value, and its adjust action moves only that
 * thumb.
 *
 * With [precision], a drag slows as the pointer moves below the track (feed/activity-trim): [precision] gives the share of full speed for
 * the distance below the track's centre, and [onPrecisionChange] hears each new share while it changes and null when the drag ends. A drag
 * that starts on neither thumb and goes mostly up or down is left to the page, so it still scrolls.
 *
 * Controlled, like [AppSlider]: the thumbs show [value], and a drag only reaches [onValueChange].
 */
@Composable
fun AppRangeSlider(
    value: ClosedFloatingPointRange<Float>,
    onValueChange: (ClosedFloatingPointRange<Float>) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    labels: RangeSliderLabels? = null,
    precision: ((below: Dp) -> Float)? = null,
    onPrecisionChange: (Float?) -> Unit = {},
) {
    // Controlled: Material's state-taking slider only reports a drag through onValueChange, so the state follows value.
    val state = remember(valueRange) { RangeSliderState(value.start, value.endInclusive, trackRange = valueRange) }
    state.startValue = value.start
    state.endValue = value.endInclusive
    // Material's thumbs take focus and step with the arrow keys but show no focus of their own, so each is ringed (ui/accessibility).
    val startInteractions = rememberFocusRingSource()
    val endInteractions = rememberFocusRingSource()
    if (labels == null && precision == null) {
        RangeSlider(
            state = state,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            onValueChangeFinished = onValueChangeFinished,
            startThumbInteractionSource = startInteractions,
            endThumbInteractionSource = endInteractions,
            startThumb = { RingedThumb(startInteractions, enabled) },
            endThumb = { RingedThumb(endInteractions, enabled) },
        )
        return
    }
    Box(modifier) {
        // Material insets its track by half its thumb's measured width, so the drag below maps over the same track from this width.
        val thumbWidth = remember { mutableIntStateOf(0) }
        RangeSlider(
            state = state,
            onValueChange = onValueChange,
            // Material's thumbs read as "Range start" with a percentage; the two nodes below say what they are instead.
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
            enabled = enabled,
            onValueChangeFinished = onValueChangeFinished,
            startThumbInteractionSource = startInteractions,
            endThumbInteractionSource = endInteractions,
            startThumb = { RingedThumb(startInteractions, enabled, Modifier.onSizeChanged { size -> thumbWidth.intValue = size.width }) },
            endThumb = { RingedThumb(endInteractions, enabled) },
        )
        if (labels != null) RangeSliderSemantics(value, onValueChange, valueRange, enabled, onValueChangeFinished, labels)
        if (precision != null) {
            val drag =
                PrecisionDrag(
                    rememberUpdatedState(value),
                    valueRange,
                    rememberUpdatedState(onValueChange),
                    rememberUpdatedState(onValueChangeFinished),
                    rememberUpdatedState(precision),
                    rememberUpdatedState(onPrecisionChange),
                    thumbWidth,
                )
            // Over the slider, so Material's own drag never sees the pointer: this one takes the drag, or leaves it to the page.
            Box(Modifier.matchParentSize().pointerInput(enabled, valueRange) { if (enabled) with(drag) { run() } })
        }
    }
}

/**
 * Material's thumb with the [FocusRing] round it while it has keyboard focus, outside the thumb, in the gap Material leaves in the track
 * either side of it.
 */
@Composable
private fun RingedThumb(source: MutableInteractionSource, enabled: Boolean, modifier: Modifier = Modifier) {
    SliderDefaults.Thumb(
        interactionSource = source,
        modifier = modifier.indication(source, FocusRing.ringOnly(CircleShape, outset = THUMB_RING_OUTSET)),
        enabled = enabled,
    )
}

/** How far outside a thumb its ring goes: the inner ring touching it, the outer ring one stroke further. */
private val THUMB_RING_OUTSET = FocusRing.Width * 2

/** Each thumb as its own adjustable node, named by [labels]. Semantics only: no pointer input, so touches reach the slider beneath. */
@Composable
private fun BoxScope.RangeSliderSemantics(
    value: ClosedFloatingPointRange<Float>,
    onValueChange: (ClosedFloatingPointRange<Float>) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChangeFinished: (() -> Unit)?,
    labels: RangeSliderLabels,
) {
    Box(
        Modifier.matchParentSize().semantics {
            contentDescription = labels.start
            stateDescription = labels.startValue
            progressBarRangeInfo = ProgressBarRangeInfo(value.start, valueRange.start..value.endInclusive)
            if (!enabled) disabled()
            setProgress { target ->
                onValueChange(target.coerceIn(valueRange.start, value.endInclusive)..value.endInclusive)
                onValueChangeFinished?.invoke()
                true
            }
        },
    )
    Box(
        Modifier.matchParentSize().semantics {
            contentDescription = labels.end
            stateDescription = labels.endValue
            progressBarRangeInfo = ProgressBarRangeInfo(value.endInclusive, value.start..valueRange.endInclusive)
            if (!enabled) disabled()
            setProgress { target ->
                onValueChange(value.start..target.coerceIn(value.start, valueRange.endInclusive))
                onValueChangeFinished?.invoke()
                true
            }
        },
    )
}

/**
 * The slider's own drag when it slows below the track: the nearer thumb at the press, moved by the pointer's sideways travel times the
 * share [precision] gives for how far below the track it is. Both thumbs at one place are told apart by the drag's direction, left the
 * start and right the end, so the one chosen can always move that way. Each new share starts from where the thumb is, so it never jumps. A
 * press that lifts without moving moves the nearer thumb there, as Material's does. Values map along Material's track, which is inset by
 * half its measured thumb at each end, so a full-speed drag keeps the thumb under the pointer.
 */
@Suppress("LongParameterList") // The slider's current state, each held so a running gesture reads the latest.
private class PrecisionDrag(
    private val value: State<ClosedFloatingPointRange<Float>>,
    private val valueRange: ClosedFloatingPointRange<Float>,
    private val onValueChange: State<(ClosedFloatingPointRange<Float>) -> Unit>,
    private val onFinished: State<(() -> Unit)?>,
    private val precision: State<(Dp) -> Float>,
    private val onPrecision: State<(Float?) -> Unit>,
    private val thumbWidth: State<Int>,
) {
    private val span: Float
        get() = valueRange.endInclusive - valueRange.start

    // One gesture: choosing to take it, then following it.
    @Suppress("CyclomaticComplexMethod", "LongMethod", "LoopWithTooManyJumpStatements")
    suspend fun PointerInputScope.run() = awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val inset = (thumbWidth.value / 2f).coerceAtMost(size.width / 2f)
        val track = (size.width - 2 * inset).coerceAtLeast(1f)
        val centre = size.height / 2f
        fun x(v: Float) = inset + (v - valueRange.start) / span.coerceAtLeast(Float.MIN_VALUE) * track
        fun valueAt(x: Float) = valueRange.start + ((x - inset) / track).coerceIn(0f, 1f) * span
        val current = value.value
        val merged = current.start == current.endInclusive
        var start = abs(down.position.x - x(current.start)) <= abs(down.position.x - x(current.endInclusive))
        val onThumb = abs(down.position.x - x(if (start) current.start else current.endInclusive)) <= THUMB_REACH.toPx()
        var taken = false
        var anchorValue = 0f
        var anchorX = 0f
        var factor = 1f
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
                if (!taken && !change.isConsumed) {
                    val to = valueAt(change.position.x)
                    // A tap beside both thumbs at one place moves the one on that side.
                    set(if (merged) to < current.start else start, to)
                    onFinished.value?.invoke()
                }
                break
            }
            val moved = change.position - down.position
            if (!taken) {
                if (change.isConsumed) break
                if (moved.getDistance() < viewConfiguration.touchSlop) continue
                if (!onThumb && abs(moved.y) > abs(moved.x)) break
                taken = true
                if (merged) start = moved.x < 0
                anchorValue = if (start) value.value.start else value.value.endInclusive
                // From the press, so the travel within the touch slop isn't lost.
                anchorX = down.position.x
            }
            val below = ((change.position.y - centre).coerceAtLeast(0f)).toDp()
            val now = precision.value(below)
            if (now != factor) {
                factor = now
                anchorValue = if (start) value.value.start else value.value.endInclusive
                anchorX = change.position.x
                onPrecision.value(now)
            }
            set(start, anchorValue + (change.position.x - anchorX) / track * span * factor)
            change.consume()
        }
        if (taken) {
            onPrecision.value(null)
            onFinished.value?.invoke()
        }
    }

    private fun set(start: Boolean, to: Float) {
        val current = value.value
        onValueChange.value(
            if (start) to.coerceIn(valueRange.start, current.endInclusive)..current.endInclusive
            else current.start..to.coerceIn(current.start, valueRange.endInclusive),
        )
    }
}

/** How near a thumb a press counts as on it, so a drag from there is the slider's whichever way it goes. */
private val THUMB_REACH = 24.dp
