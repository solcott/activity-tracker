package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import io.github.solcott.activitytracker.app.ui.adaptive.PaneEdge
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.runBlocking

/** How the web's split under one sky passes scrolls between the sky, its panes and the footer (ui/web-shell). */
@OptIn(ExperimentalMaterial3Api::class)
class SplitScrollTest {
    /** A pane's content, [length] pixels longer than the pane; scrolled to [at]. */
    private class Content(val length: Float, var at: Float = 0f) : ScrollableState {
        override val isScrollInProgress = false
        override val canScrollForward
            get() = at < length

        override val canScrollBackward
            get() = at > 0f

        /** Scrolls by [dy] in the nested-scroll sign (negative toward the end); what it took. */
        override fun dispatchRawDelta(delta: Float): Float {
            val old = at
            at = (at - delta).coerceIn(0f, length)
            return old - at
        }

        override suspend fun scroll(scrollPriority: MutatePriority, block: suspend ScrollScope.() -> Unit) = error("not used")
    }

    private val sky = TopAppBarState(initialHeightOffsetLimit = -200f, initialHeightOffset = 0f, initialContentOffset = 0f)
    private val list = PaneEdge()
    private val page = PaneEdge()
    private val split = SplitScroll(sky, persistentListOf(list, page)).apply { footerHeight = 300f }

    /** One step of a gesture over [pane], whose content is [content], as nested scroll passes it: the split, the pane, the split again. */
    private fun scroll(pane: PaneEdge, content: Content, dy: Float, fling: Boolean = false) {
        val source = if (fling) NestedScrollSource.SideEffect else NestedScrollSource.UserInput
        val pre = split.connection.onPreScroll(Offset(0f, dy), source).y
        val taken = content.dispatchRawDelta(dy - pre)
        val left = dy - pre - taken
        pane.connection.onPostScroll(Offset(0f, taken), Offset(0f, left), source)
        split.connection.onPostScroll(Offset(0f, taken), Offset(0f, left), source)
    }

    private fun fling(pane: PaneEdge, content: Content, dy: Float) = runBlocking {
        split.connection.onPreFling(Velocity(0f, dy))
        repeat(10) { scroll(pane, content, dy / 10, fling = true) }
    }

    // ui/web-shell "Scrolling the page": the sky goes first, then the page.
    @Test
    fun theSkyGoesBeforeThePageScrolls() {
        val pageContent = Content(1000f).also { page.scrollable = it }
        list.scrollable = Content(1000f)
        scroll(page, pageContent, -150f)
        assertEquals(-150f, sky.heightOffset)
        assertEquals(0f, pageContent.at)
        scroll(page, pageContent, -150f)
        assertEquals(-200f, sky.heightOffset, "the sky has gone")
        assertEquals(100f, pageContent.at, "and the page took the rest")
    }

    // ui/web-shell "Short list, long page": the footer rises once the page ends, since the list fits.
    @Test
    fun aShortListBesideALongPageLetsTheFooterRiseAtThePagesEnd() {
        list.scrollable = Content(0f)
        val pageContent = Content(500f).also { page.scrollable = it }
        scroll(page, pageContent, -200f)
        scroll(page, pageContent, -500f)
        assertEquals(0f, split.offset, "not yet: the page has only just ended")
        scroll(page, pageContent, -120f)
        assertEquals(120f, split.offset)
        scroll(page, pageContent, -1000f)
        assertEquals(300f, split.offset, "no further than the footer")
    }

    // ui/web-shell "Page not at its end": scrolling over the list leaves the footer away.
    @Test
    fun theFooterWaitsForThePageWhileTheListHasEnded() {
        val listContent = Content(100f).also { list.scrollable = it }
        page.scrollable = Content(800f)
        scroll(list, listContent, -1000f)
        scroll(list, listContent, -1000f)
        assertEquals(0f, split.offset)
    }

    @Test
    fun aFlingThatEndsAPaneLeavesTheFooterWhereItIs() {
        list.scrollable = Content(0f)
        val pageContent = Content(400f).also { page.scrollable = it }
        scroll(page, pageContent, -200f)
        fling(page, pageContent, -2000f)
        assertEquals(400f, pageContent.at, "the fling ended the page")
        assertEquals(0f, split.offset, "and stopped there")
        // A fling that starts at the end carries on into the footer.
        fling(page, pageContent, -2000f)
        assertEquals(300f, split.offset)
    }

    // ui/web-shell "Back up with the list scrolled": the sky stays away until the list is at its top too.
    @Test
    fun theSkyComesBackOnlyOnceBothPanesAreAtTheirTops() {
        val listContent = Content(600f).also { list.scrollable = it }
        val pageContent = Content(600f).also { page.scrollable = it }
        scroll(list, listContent, -500f)
        scroll(page, pageContent, -300f)
        scroll(page, pageContent, 1000f)
        assertEquals(0f, pageContent.at)
        assertEquals(-200f, sky.heightOffset, "the list is still scrolled")
        scroll(list, listContent, 1000f)
        assertEquals(0f, listContent.at)
        assertEquals(0f, sky.heightOffset)
    }

    @Test
    fun goingUpTheFooterLeavesBeforeThePageMoves() {
        list.scrollable = Content(0f)
        val pageContent = Content(100f).also { page.scrollable = it }
        scroll(page, pageContent, -600f)
        assertEquals(300f, split.offset)
        scroll(page, pageContent, 200f)
        assertEquals(100f, split.offset)
        assertEquals(100f, pageContent.at, "the page waits for the footer")
    }

    /** A pane with no reported scroll container learns its ends from what it leaves over. */
    @Test
    fun aPaneWithoutAReportLearnsItsEnds() {
        val fits = Content(0f)
        val longer = Content(300f)
        sky.heightOffset = -200f
        assertTrue(list.atTop)
        assertEquals(false, list.atEnd, "unknown until scrolled")
        scroll(list, fits, -10f)
        assertTrue(list.atEnd, "it fits")
        scroll(page, longer, -400f)
        assertEquals(false, page.atTop)
        assertTrue(page.atEnd)
        scroll(page, longer, 500f)
        assertEquals(false, page.atEnd, "it moved back up from its end")
        assertTrue(page.atTop)
    }
}
