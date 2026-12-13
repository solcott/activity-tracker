package io.github.solcott.activitytracker.app.nav

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import io.github.solcott.activitytracker.app.ui.adaptive.PaneEdge
import kotlinx.collections.immutable.ImmutableList

/**
 * How a split under one sky scrolls on the web (ui/web-shell): the sky ([heading], the heading's scroll-away state), then both panes, each
 * scrolling on its own, then the footer, which the page moves up by [offset]. Scrolls follow the nested-scroll sign: negative moves the
 * content up, toward its end.
 * - **Down** (toward the end): the sky goes first, whichever pane is scrolled. What a pane leaves over then moves the footer up, but only
 *   once every pane is at its end ([PaneEdge.atEnd]), and from a fling only if they all were before it began, so a fling that ends a pane
 *   doesn't throw the footer into view.
 * - **Up**: the footer goes back down first, then the pane scrolls, then the sky comes back, but only once every pane is at its top.
 *
 * The sky and the footer themselves scroll through [scrollable], by the same rules.
 */
@Stable
internal class SplitScroll(private val heading: TopAppBarState, private val panes: ImmutableList<PaneEdge>) {
    /** How far the footer has moved up into view, in pixels, at most [footerHeight]. */
    var offset by mutableFloatStateOf(0f)
        private set

    /** The footer's height: how far [offset] can go. */
    var footerHeight by mutableFloatStateOf(0f)

    /** Whether a fling now may move the footer up: every pane was at its end as it began. */
    private var flingReachesFooter = false

    private val allAtEnd: Boolean
        get() = panes.all { it.atEnd }

    private val allAtTop: Boolean
        get() = panes.all { it.atTop }

    /** Moves the sky by [dy] within its range; what it moved. */
    private fun moveSky(dy: Float): Float {
        val old = heading.heightOffset
        heading.heightOffset = old + dy
        return heading.heightOffset - old
    }

    /** Moves the footer by [dy] (negative brings it up); what it moved. */
    private fun moveFooter(dy: Float): Float {
        val old = offset
        offset = (old - dy).coerceIn(0f, footerHeight)
        return old - offset
    }

    /** What the split takes before a pane scrolls by [dy]: going down, the sky; going up, the footer. */
    fun preScroll(dy: Float): Float =
        when {
            dy < 0f -> moveSky(dy)
            dy > 0f -> moveFooter(dy)
            else -> 0f
        }

    /** What the split takes of [dy] a pane left over: the footer going down once every pane has ended, the sky going up at every top. */
    fun postScroll(dy: Float, fling: Boolean): Float =
        when {
            dy < 0f && allAtEnd && (!fling || flingReachesFooter) -> moveFooter(dy)
            dy > 0f && allAtTop -> moveSky(dy)
            else -> 0f
        }

    /** Between the panes and the page. */
    val connection: NestedScrollConnection =
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset = Offset(0f, preScroll(available.y))

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                Offset(0f, postScroll(available.y, fling = source != NestedScrollSource.UserInput))

            override suspend fun onPreFling(available: Velocity): Velocity {
                flingReachesFooter = allAtEnd
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                settleSky()
                return Velocity.Zero
            }
        }

    /** The sky and the footer scrolled directly (a wheel or drag over them): the same order, as if a pane at both ends passed it on. */
    val scrollable: ScrollableState = ScrollableState { dy ->
        val pre = preScroll(dy)
        val rest = dy - pre
        pre +
            when {
                rest < 0f && allAtEnd -> moveFooter(rest)
                rest > 0f && allAtTop -> moveSky(rest)
                else -> 0f
            }
    }

    /** A sky left part-way, once a fling has ended: on to gone, or back if the panes allow it and most of it shows. */
    suspend fun settleSky() {
        val limit = heading.heightOffsetLimit
        val now = heading.heightOffset
        if (limit >= 0f || now <= limit || now >= 0f) return
        val target = if (allAtTop && now > limit / 2) 0f else limit
        animate(now, target) { value, _ -> heading.heightOffset = value }
    }
}
