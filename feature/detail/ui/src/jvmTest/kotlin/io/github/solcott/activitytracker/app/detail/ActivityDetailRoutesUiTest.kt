package io.github.solcott.activitytracker.app.detail

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The activity page's Routes card (climbing/route-ticks, feed/activity-page-layout). */
@OptIn(ExperimentalTestApi::class)
class ActivityDetailRoutesUiTest {
    private fun page(name: String) = ActivityDetailSamples.variants.getValue(name).content.data as ActivityDetailPage

    private fun stateOf(page: ActivityDetailPage) = ActivityDetailState(ContentStates.loaded(page), eventSink = {})

    @Test
    fun theRoutesCardFollowsTheCragCardHardestFirst() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("routes")) } }
        onNode(hasScrollToKeyAction()).performScrollToKey(CRAG_KEY)
        onNodeWithTag(CRAG_KEY).assertExists()
        onNode(hasScrollToKeyAction()).performScrollToKey(ROUTES_KEY)
        onNodeWithTag(ROUTES_KEY).assertExists()
        onNodeWithText("Hardest send").assertExists()
        val crag = onNodeWithTag(CRAG_KEY).fetchSemanticsNode().boundsInRoot.top
        val routes = onNodeWithTag(ROUTES_KEY).fetchSemanticsNode().boundsInRoot.top
        assertTrue(crag < routes, "the Crag card comes first")
        val first = onNodeWithText("Return of Chris Snyder").fetchSemanticsNode().boundsInRoot.top
        val last = onNodeWithText("Bathtub Mary").fetchSemanticsNode().boundsInRoot.top
        assertTrue(first < last, "hardest first")
        onNodeWithText("2nd go · felt 5.11b · “Clipped the chains at last”").assertExists()
    }

    @Test
    fun mapNarrowerThanTicksShowsRoutesWithoutTheCrag() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("routesNoCrag")) } }
        onNode(hasScrollToKeyAction()).performScrollToKey(ROUTES_KEY)
        onNodeWithTag(ROUTES_KEY).assertExists()
        onNodeWithTag(CRAG_KEY).assertDoesNotExist()
    }

    @Test
    fun ticksNotServedShowNoRoutesCard() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("crag")) } }
        onNode(hasScrollToKeyAction()).performScrollToKey(CRAG_KEY)
        onNodeWithTag(CRAG_KEY).assertExists()
        onNodeWithTag(ROUTES_KEY).assertDoesNotExist()
    }

    @Test
    fun aRowOpensItsRoute() = runComposeUiTest {
        val events = mutableListOf<ActivityDetailEvent>()
        val shown = page("routesNoCrag").let { it.copy(eventSink = { e -> events += e }) }
        setContent { AppPreview { ActivityDetailUi(stateOf(shown)) } }
        onNode(hasScrollToKeyAction()).performScrollToKey(ROUTES_KEY)
        onNodeWithText("Breakfast Burrito").performClick()
        val burrito = shown.activity.ticks!!.first { it.route.name == "Breakfast Burrito" }.route.uri
        assertEquals(listOf<ActivityDetailEvent>(ActivityDetailEvent.OpenRoute(burrito)), events)
    }

    @Test
    fun theOwnerSeesTheTicksAudienceMark() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("ownRoutes")) } }
        onNode(hasScrollToKeyAction()).performScrollToKey(ROUTES_KEY)
        onNodeWithText("Ticks · Followers", substring = true).assertExists()
    }
}
