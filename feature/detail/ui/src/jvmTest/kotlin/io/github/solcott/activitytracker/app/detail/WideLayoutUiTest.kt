package io.github.solcott.activitytracker.app.detail

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/**
 * A wide window sets the page's summary in a pane beside its cards only while something may fill them (feed/activity-page-layout): an
 * activity whose charts and segments answered with nothing is one centred column.
 */
@OptIn(ExperimentalTestApi::class)
class WideLayoutUiTest {
    private fun page(name: String) = ActivityDetailSamples.variants.getValue(name).content.data as ActivityDetailPage

    private val noCards = page("noCards")

    @Test
    fun aPageThatMayStillGetCardsKeepsItsPane() {
        assertTrue(noCards.copy(cardsSettled = false).panesCards, "until the loads end it assumes cards, so it never flips")
    }

    @Test
    fun aPageWithNothingForTheCardsColumnDropsThePane() {
        assertFalse(noCards.panesCards)
    }

    @Test
    fun anyCardsSegmentsOrLiftsKeepThePane() {
        val ride = page("ownRide")
        assertTrue(ride.copy(cardsSettled = true).panesCards, "charts")
        assertTrue(noCards.copy(segments = ActivityDetailSamples.nestedSegments).panesCards, "segments")
        assertTrue(noCards.copy(lifts = ActivityDetailSamples.liftRides).panesCards, "lifts")
        assertFalse(noCards.copy(segments = persistentListOf(), lifts = persistentListOf()).panesCards)
    }

    @Test
    fun aWideWindowWithNoCardsIsOneList() = runComposeUiTest {
        setContent { AppPreview(width = WindowWidth.Expanded) { ActivityDetailUi(ActivityDetailSamples.variants.getValue("noCards")) } }
        assertEquals(1, onAllNodes(hasScrollAction()).fetchSemanticsNodes().size, "one column, no pane")
    }

    @Test
    fun aWideWindowWithCardsKeepsTheTrailingColumnBesideThem() = runComposeUiTest {
        val ride = ActivityDetailSamples.variants.getValue("ownRide")
        setContent { AppPreview(width = WindowWidth.Expanded) { ActivityDetailUi(ride) } }
        assertEquals(2, onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().size, "the cards and the trailing column")
    }
}
