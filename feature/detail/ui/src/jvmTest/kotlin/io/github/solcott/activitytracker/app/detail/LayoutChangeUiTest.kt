package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the activity page keeps when the window crosses 840dp (feed/activity-page-layout). */
@OptIn(ExperimentalTestApi::class)
class LayoutChangeUiTest {
    @Test
    fun theCombinationSheetStaysOpenAcrossTheBreakpoint() = runComposeUiTest {
        var width by mutableStateOf(WindowWidth.Expanded)
        val combined = ActivityDetailSamples.variants.getValue("combined")
        setContent { AppPreview(width = width) { ActivityDetailUi(combined) } }
        // It may be below the side pane's fold, where a lazy list hasn't drawn it.
        onNode(hasScrollToNodeAction() and hasAnyDescendant(hasTestTag(LogbookTags.STORY)))
            .performScrollToNode(hasContentDescription("Edit how this activity is combined"))
        onNodeWithContentDescription("Edit how this activity is combined").performClick()
        onNodeWithText("Edit combination").assertExists()
        width = WindowWidth.Medium
        waitForIdle()
        onNodeWithText("Edit combination").assertExists()
        width = WindowWidth.Expanded
        waitForIdle()
        onNodeWithText("Edit combination").assertExists()
    }

    /** The crag, routes and summits cards are items of their own, so a jump past them (All data, lifts) finds its place. */
    @Test
    fun theKeysListThePlacesCards() {
        val routes = ActivityDetailSamples.variants.getValue("routes").content.data as ActivityDetailPage
        val page = routes.copy(activity = routes.activity.copy(sitesReached = ActivityDetailSamples.summitsReached))
        val placeCards = listOf(CRAG_KEY, ROUTES_KEY, SITES_REACHED_KEY)
        val column = pageKeys(page, rows = emptyList(), medium = false, offersData = true)
        assertEquals(placeCards, column.filter { it in placeCards })
        assertEquals(PageJump.ALL_DATA, column.last())
        assertEquals(placeCards, cardsKeys(page).filter { it in placeCards })
    }

    @Test
    fun theColumnsTopItemOpensTheListItBelongsIn() {
        val page = ActivityDetailSamples.variants.getValue("ownRide").content.data as ActivityDetailPage
        val columnKeys = listOf(PageJump.OVERVIEW, PANEL_KEY, SOCIAL_KEY, TRAINING_LOAD_KEY, CARDS_KEY, PageJump.SEGMENTS)
        val carry = PageScrollCarry()
        carry.column(LazyListState(2, 40), columnKeys)
        val paneKeys = paneKeys(page.copy(segments = ActivityDetailSamples.nestedSegments), offersData = false)
        val cardsKeys = listOf(CARDS_KEY, PageJump.SEGMENTS)
        assertEquals(paneKeys.indexOf(SOCIAL_KEY), carry.intoPane(paneKeys, cardsKeys).firstVisibleItemIndex, "social is the pane's")
        assertEquals(40, carry.intoPane(paneKeys, cardsKeys).firstVisibleItemScrollOffset)
        assertEquals(0, carry.intoCards(cardsKeys).firstVisibleItemIndex, "the cards stay at their top")

        carry.column(LazyListState(5, 10), columnKeys)
        assertEquals(1, carry.intoCards(cardsKeys).firstVisibleItemIndex, "the segments are the cards pane's")
        assertEquals(0, carry.intoPane(paneKeys, cardsKeys).firstVisibleItemIndex)
    }

    @Test
    fun theCardsPositionWinsGoingBackToTheColumn() {
        // The medium column: the panel sits beside the mosaic in the overview's item.
        val columnKeys = listOf(PageJump.OVERVIEW, SOCIAL_KEY, TRAINING_LOAD_KEY, CARDS_KEY, PageJump.SEGMENTS)
        val paneKeys = listOf(REFRESH_KEY, MEDIA_KEY, PANEL_KEY, SOCIAL_KEY, TRAINING_LOAD_KEY)
        val cardsKeys = listOf(CARDS_KEY, PageJump.SEGMENTS)
        val carry = PageScrollCarry()
        carry.paned(LazyListState(3, 0), paneKeys, LazyListState(1, 25), cardsKeys)
        val column = carry.intoColumn(columnKeys)
        assertEquals(4, column.firstVisibleItemIndex)
        assertEquals(25, column.firstVisibleItemScrollOffset)

        // The cards at their top: the pane's panel, which the medium column has no item of its own for, gives way to social.
        carry.paned(LazyListState(2, 12), paneKeys, LazyListState(), cardsKeys)
        assertEquals(1, carry.intoColumn(columnKeys).firstVisibleItemIndex)
        assertEquals(0, carry.intoColumn(columnKeys).firstVisibleItemScrollOffset)
    }
}
