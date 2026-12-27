package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.theme.LocalDarkTheme
import io.github.solcott.activitytracker.data.layout.SkyPalette
import io.github.solcott.activitytracker.data.layout.SkyRanges
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * The heights a tab's ranges last showed (ui/phone-sky), kept with the page's saved state, so a week that changed while the page was
 * covered moves from what the athlete last saw.
 */
@Stable
internal class SkyMemory(shares: SkyShares? = null) {
    var shares: SkyShares? by mutableStateOf(shares)

    companion object {
        val Saver: Saver<SkyMemory, Any> =
            listSaver(
                save = { memory -> memory.shares?.let { it.thisWeek + it.lastWeek }.orEmpty() },
                restore = { all -> SkyMemory(all.takeIf { it.isNotEmpty() }?.let { SkyShares(it.take(DAYS), it.drop(DAYS)) }) },
            )
    }
}

@Composable internal fun rememberSkyMemory(): SkyMemory = rememberSaveable(saver = SkyMemory.Saver) { SkyMemory() }

/**
 * Remembers the heights now shown, and when today's has grown since the athlete last saw it (an activity saved or synced) shows today's
 * label over its new summit for a moment, with one confirming tap.
 */
@Composable
internal fun SkyLanding(memory: SkyMemory, shares: SkyShares, week: SkyWeek, pointer: SkyPointer) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(shares) {
        if (shares.thisWeek.isEmpty()) return@LaunchedEffect
        val before = memory.shares
        memory.shares = shares
        val today = week.today
        if (before == null || shares.thisWeek[today] <= before.thisWeek[today]) return@LaunchedEffect
        delay(GROW_MILLIS.toLong())
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        pointer.landed = today
        try {
            delay(LANDED_MILLIS)
        } finally {
            pointer.landed = null
        }
    }
}

/**
 * A finger on the ranges: a tap shows its day and a sideways slide each day it crosses. A slide that starts up or down is the page's scroll
 * and shows nothing.
 */
internal fun Modifier.skyTouch(compact: Boolean, pointer: SkyPointer, current: () -> SkyWeek): Modifier =
    pointerInput(compact) {
        fun show(x: Float) {
            val day = SkySpan.of(size.width.toFloat(), compact, this).dayAt(x) ?: return
            if (current().thisWeek.getOrNull(day)?.toCome == false) pointer.hovered = day
        }
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.type != PointerType.Touch) return@awaitEachGesture
            val slide = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
            if (slide == null) {
                // Lifted in place: a tap. Taken by the page's scroll: nothing.
                val end = currentEvent.changes.firstOrNull { it.id == down.id }
                if (end != null && end.changedToUp()) {
                    show(end.position.x)
                    pointer.lifted = true
                }
                return@awaitEachGesture
            }
            pointer.lifted = false
            show(slide.position.x)
            horizontalDrag(slide.id) { change ->
                change.consume()
                show(change.position.x)
            }
            pointer.lifted = true
        }
    }

/** A tick as the finger's day changes, and its label gone a moment after the finger lifts. */
@Composable
internal fun SkyTouches(pointer: SkyPointer) {
    val haptics = LocalHapticFeedback.current
    val day = pointer.hovered
    SideEffect(day) { if (day != null) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) }
    LaunchedEffect(pointer.lifted, day) {
        if (!pointer.lifted) return@LaunchedEffect
        delay(LIFTED_MILLIS)
        pointer.hovered = null
        pointer.lifted = false
    }
}

/** Where the ranges' ground is: a share of their height, or with the days [named] under them, over a foot deep enough for the initials. */
internal fun Density.groundOf(height: Float, named: Boolean): Float = if (named) height - NAMED_FOOT.toPx() else height * GROUND

/** Today's own peak, its summit rounded as the near range's, or null before today has any time. */
internal fun todayPeak(week: SkyWeek, shares: List<Float>, span: SkySpan, height: Float, ground: Float): Path? {
    val today = week.thisWeek.indexOfFirst { it.today }
    val share = shares.getOrNull(today)?.takeIf { it > 0f } ?: return null
    val left = Offset(span.start + today * span.dayWidth, ground)
    val top = Offset(span.dayX(today), SkyRanges.peakY(share, NEAR_TOP, height, ground))
    val right = Offset(left.x + span.dayWidth, ground)
    val up = top + (left - top) * EASE
    val down = top + (right - top) * EASE
    // Straight down to the day's edges: the near range's valleys round up over them, so the white tapers out inside its own slopes.
    return Path().apply {
        moveTo(left.x, left.y)
        lineTo(up.x, up.y)
        quadraticTo(top.x, top.y, down.x, down.y)
        lineTo(right.x, right.y)
        close()
    }
}

/** The weekdays' initials along the ranges' foot, each under its peak, today's bold. The ranges' own words say them. */
@Composable
internal fun DayInitials(week: SkyWeek, compact: Boolean) {
    val ink = Color(SkyPalette.of(LocalDarkTheme.current).onNearRange)
    Layout(
        content = {
            Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
                week.thisWeek.forEach { day ->
                    Text(
                        day.initial,
                        Modifier.weight(1f),
                        style =
                            MaterialTheme.typography.labelSmall.copy(fontWeight = if (day.today) FontWeight.Bold else FontWeight.Medium),
                        color = ink,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val span = SkySpan.of(constraints.maxWidth.toFloat(), compact, this)
        val row = measurables.single().measure(Constraints.fixedWidth((span.end - span.start).roundToInt()))
        val foot = NAMED_FOOT.roundToPx()
        layout(constraints.maxWidth, constraints.maxHeight) {
            row.place(span.start.roundToInt(), constraints.maxHeight - foot + (foot - row.height) / 2)
        }
    }
}

private const val DAYS = 7

/** How long a day's label stays after the finger lifts, and today's after its peak has grown. */
private const val LIFTED_MILLIS = 1_500L
private const val LANDED_MILLIS = 2_500L

/** The near range's foot under the days, which holds their initials. */
private val NAMED_FOOT = 24.dp
