package io.github.solcott.activitytracker.app.detail

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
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

/** The activity page's logbook panel (feed/activity-page-layout). */
@OptIn(ExperimentalTestApi::class)
class LogbookPanelUiTest {
    private fun stateOf(page: ActivityDetailPage) = ActivityDetailState(ContentStates.loaded(page), eventSink = {})

    @Test
    fun theAuthorsNameOpensTheirProfile() = runComposeUiTest {
        val events = mutableListOf<ActivityDetailEvent>()
        val page = ActivityDetailSamples.page.copy(eventSink = { events += it })
        setContent { AppPreview { ActivityDetailUi(stateOf(page)) } }
        onNodeWithTag(LogbookTags.AUTHOR).performClick()
        assertEquals(listOf<ActivityDetailEvent>(ActivityDetailEvent.OpenAuthor), events)
    }

    @Test
    fun theTitleIsThePagesHeading() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(stateOf(ActivityDetailSamples.page)) } }
        onNodeWithTag(LogbookTags.TITLE).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    fun nothingToTellLeavesNoStoryLine() = runComposeUiTest {
        val solo = ActivityDetailSamples.page.copy(segments = persistentListOf(), partners = persistentListOf())
        setContent { AppPreview { ActivityDetailUi(stateOf(solo)) } }
        onNodeWithTag(LogbookTags.PANEL).assertExists()
        onNodeWithTag(LogbookTags.STORY).assertDoesNotExist()
    }

    @Test
    fun aStoryItemScrollsToItsSection() = runComposeUiTest {
        val ride = ActivityDetailMosaicSamples.variants.getValue("photos")
        setContent { AppPreview { ActivityDetailUi(ride) } }
        onNodeWithText("2 segments").performClick()
        waitForIdle()
        // The panel has scrolled away and the effort's row is in view.
        onNodeWithText("Ridge Trail").assertIsDisplayed()
        onNodeWithTag(LogbookTags.TITLE).assertIsNotDisplayed()
    }

    @Test
    fun aMetGoalIsSaidAndNotTappable() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("metGoal")) } }
        onNodeWithText("Weekly distance goal met").assertIsDisplayed().assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
        onNodeWithText("1 PR").assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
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
