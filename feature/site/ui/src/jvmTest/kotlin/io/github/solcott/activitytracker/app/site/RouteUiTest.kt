package io.github.solcott.activitytracker.app.site

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBarTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.RouteStyleCount
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentListOf

/** A crag's Routes card and page, the route page and the Add route form (climbing/route-records, sites/crags). */
@OptIn(ExperimentalTestApi::class)
class RouteUiTest {
    @Test
    fun aCragOfOneStyleShowsNoStyleChips() = runComposeUiTest {
        val sport = fakeCragRoutes().filter { it.record.style == ClimbingStyle.SPORT }
        val state =
            CragRoutesSamples.sport.copy(
                routes =
                    PagedStates.end(
                        sport,
                        CragRoutesSummary(persistentListOf(RouteStyleCount(ClimbingStyle.SPORT, count = 5)), total = 5),
                    ),
                style = null,
            )
        setContent { AppPreview { CragRoutesUi(state) } }
        onNodeWithText("Bathtub Mary").assertExists()
        onNodeWithTag(CragRoutesTags.CHIPS).assertDoesNotExist()
    }

    @Test
    fun twoStylesShowChipsAndAChipChoosesItsStyle() = runComposeUiTest {
        val events = mutableListOf<CragRoutesEvent>()
        setContent { AppPreview { CragRoutesUi(CragRoutesSamples.all.getValue("loaded").copy(eventSink = { events += it })) } }
        onNodeWithTag(CragRoutesTags.CHIPS).assertExists()
        onAllNodes(hasText("Trad", substring = true) and androidx.compose.ui.test.hasAnyAncestor(hasTestTag(CragRoutesTags.CHIPS)))
            .onFirst()
            .performClick()
        assertEquals(CragRoutesEvent.StyleChosen(ClimbingStyle.TRAD), events.last())
    }

    @Test
    fun anUngradedRouteShowsADash() = runComposeUiTest {
        setContent { AppPreview { CragRoutesUi(CragRoutesSamples.all.getValue("loaded")) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Unnamed Corner"))
        onAllNodes(hasText("–") and hasAnyAncestorTag(TestTags.GRADE_CHIP), useUnmergedTree = true).onFirst().assertExists()
    }

    @Test
    fun aCragWithRoutesShowsTheCardAndAllOpensThePage() = runComposeUiTest {
        val events = mutableListOf<SiteEvent>()
        setContent { AppPreview { SiteUi(SiteSamples.crag.copy(eventSink = { events += it })) } }
        onAllNodes(hasScrollAction()).onFirst().performTouchInput { swipeUp() }
        waitForIdle()
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag(CragRoutesTags.ALL))
        onNodeWithTag(CragRoutesTags.ALL).performClick()
        assertEquals(SiteEvent.OpenCragRoutes, events.last())
    }

    @Test
    fun aCragWithoutRoutesHasNoRoutesCard() = runComposeUiTest {
        setContent { AppPreview { SiteUi(SiteSamples.crag.copy(routes = null)) } }
        onNodeWithTag(CragRoutesTags.CARD).assertDoesNotExist()
    }

    @Test
    fun aDuplicateNameOffersTheRouteAndHoldsPublish() = runComposeUiTest {
        val events = mutableListOf<CreateRouteEvent>()
        setContent { AppPreview { CreateRouteUi(CreateRouteSamples.duplicate.copy(eventSink = { events += it })) } }
        onNodeWithText("Breakfast Burrito").assertExists()
        onNodeWithTag(AppSaveBarTags.SAVE).assertIsNotEnabled()
        onNodeWithTag(CreateRouteTags.TICK_INSTEAD).performClick()
        assertEquals(CreateRouteEvent.TickInstead(CreateRouteSamples.duplicate.duplicates.single()), events.last())
    }
}

private fun hasAnyAncestorTag(tag: String) = androidx.compose.ui.test.hasAnyAncestor(hasTestTag(tag)).or(hasTestTag(tag))
