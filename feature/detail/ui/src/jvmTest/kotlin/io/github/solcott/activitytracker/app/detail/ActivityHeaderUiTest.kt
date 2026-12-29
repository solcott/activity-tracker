package io.github.solcott.activitytracker.app.detail

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.LinkAnnotation
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentListOf

/** The activity page's header (feed/activity-page-layout). */
@OptIn(ExperimentalTestApi::class)
class ActivityHeaderUiTest {
    private fun stateOf(page: ActivityDetailPage) = ActivityDetailState(ContentStates.loaded(page), eventSink = {})

    @Test
    fun theAuthorsNameOpensTheirProfile() = runComposeUiTest {
        val events = mutableListOf<ActivityDetailEvent>()
        val page = ActivityDetailSamples.page.copy(eventSink = { events += it })
        setContent { AppPreview { ActivityDetailUi(stateOf(page)) } }
        onNodeWithTag(HeaderTags.AUTHOR).performClick()
        assertEquals(listOf<ActivityDetailEvent>(ActivityDetailEvent.OpenAuthor), events)
    }

    @Test
    fun theTitleIsThePagesHeading() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(stateOf(ActivityDetailSamples.page)) } }
        onNodeWithTag(HeaderTags.TITLE).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    fun nothingToTellLeavesNoStoryLine() = runComposeUiTest {
        val solo = ActivityDetailSamples.page.copy(segments = persistentListOf(), partners = persistentListOf())
        setContent { AppPreview { ActivityDetailUi(stateOf(solo)) } }
        onNodeWithTag(HeaderTags.HEADER).assertExists()
        onNodeWithTag(HeaderTags.STORY).assertDoesNotExist()
    }

    @Test
    fun aStoryItemScrollsToItsSection() = runComposeUiTest {
        val ride = ActivityDetailMosaicSamples.variants.getValue("photos")
        setContent { AppPreview { ActivityDetailUi(ride) } }
        onNodeWithText("2 segments").performClick()
        waitForIdle()
        // The panel has scrolled away and the effort's row is in view.
        onNodeWithText("Ridge Trail").assertIsDisplayed()
        onNodeWithTag(HeaderTags.TITLE).assertIsNotDisplayed()
    }

    @Test
    fun aMetGoalIsSaidAndNotTappable() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("metGoal")) } }
        onNodeWithText("Weekly distance goal met").assertIsDisplayed().assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
        onNodeWithText("1 segment PR").assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
    }

    @Test
    fun aHardestSendIsMarkedOnItsRouteAndScrollsToIt() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("hardestSend")) } }
        onNode(hasText("New hardest send") and hasClickAction() and hasAnyAncestor(hasTestTag(HeaderTags.STORY))).performClick()
        waitForIdle()
        onNodeWithTag(ROUTES_KEY).assertIsDisplayed()
        onNode(hasText("New hardest send") and hasAnyAncestor(hasTestTag(ROUTES_KEY)), useUnmergedTree = true).assertExists()
    }

    @Test
    fun aFirstSummitScrollsToItsCardWhereItAloneIsMarked() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("firstSummit")) } }
        onNodeWithText("First time on Mount Olympus").performClick()
        waitForIdle()
        onNodeWithTag(SITES_REACHED_KEY).assertIsDisplayed()
        onAllNodes(hasText("First time") and hasAnyAncestor(hasTestTag(SITES_REACHED_KEY)), useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun aDistancePrIsSaidAndNotTappable() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("distancePrs")) } }
        onNodeWithText("5 km and 1 mile PRs").assertIsDisplayed().assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    /** feed/mentions: each mention in the description is a link to its page. */
    @Test
    fun aMentionInTheDescriptionOpensItsPage() = runComposeUiTest {
        val events = mutableListOf<ActivityDetailEvent>()
        val page = ActivityDetailSamples.variants.getValue("mentions").content.data!!.copy(eventSink = { events += it })
        setContent { AppPreview { ActivityDetailUi(stateOf(page)) } }
        val description = onNodeWithText("dry all the way", substring = true)
        description.performFirstLinkClick()
        description.performFirstLinkClick { (it.item as LinkAnnotation.Clickable).tag == "did:plc:winnie" }
        val opened = events.map { (it as ActivityDetailEvent.OpenMention).target }
        assertEquals(2, opened.size)
        assertEquals("did:plc:winnie", opened.last())
        assertEquals("woods", opened.first().substringAfterLast('/'))
    }
}
