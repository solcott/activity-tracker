package io.github.solcott.activitytracker.app.segment

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A trail organization's word on the Trail and Segment pages (segments/trail-updates): the steward line, one stop opening the club, and the
 * Conditions card led by its status and source, the notice, and the work day with Help out.
 */
@OptIn(ExperimentalTestApi::class)
class TrailStewardUiTest {
    private fun SemanticsNodeInteractionsProvider.scrollToCard() =
        onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(CONDITIONS_CARD_TAG))

    @Test
    fun theStewardLineIsOneStopOpeningTheClub() = runComposeUiTest {
        val events = mutableListOf<SegmentEvent>()
        val state = TrailReportSamples.stewardClosed.copy(eventSink = { events += it })
        setContent { AppPreview { SegmentUi(state) } }
        onNodeWithContentDescription("Looked after by Draper Trail Alliance, verified domain drapertrails.org").performClick()
        assertEquals(SegmentEvent.OpenClub("did:plc:dta"), events.last())
    }

    @Test
    fun aStewardsClosureLeadsTheCardWithItsNoticeAndWorkDay() = runComposeUiTest {
        val events = mutableListOf<SegmentEvent>()
        val state = TrailReportSamples.stewardClosed.copy(eventSink = { events += it })
        setContent { AppPreview { SegmentUi(state) } }
        scrollToCard()
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Closed until", substring = true))
        onNodeWithText("Closed until", substring = true).assertExists()
        onNodeWithText("Per Draper Trail Alliance", substring = true).assertExists()
        onNodeWithText("Bridge rebuild at the creek crossing. Use Ghost Falls to get around it.").assertExists()
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Help out"))
        onNodeWithText("Help out").performClick()
        assertTrue(events.last() is SegmentEvent.OpenWorkday)
    }

    @Test
    fun aDisagreementShowsBothLinesTheStricterFirst() = runComposeUiTest {
        setContent { AppPreview { SegmentUi(TrailReportSamples.stewardDisagrees) } }
        scrollToCard()
        onNodeWithText("Closed, per Draper City").assertExists()
        onNodeWithText("Open, per Draper Trail Alliance").assertExists()
    }

    @Test
    fun theTrailPageShowsItsStewardLineAndCard() = runComposeUiTest {
        val events = mutableListOf<PathEvent>()
        val state = PathSamples.stewarded.copy(eventSink = { events += it })
        setContent { AppPreview { PathUi(state) } }
        onNodeWithContentDescription("Looked after by Draper Trail Alliance, verified domain drapertrails.org").performClick()
        assertEquals(PathEvent.OpenClub("did:plc:dta"), events.last())
    }

    @Test
    fun theRaceOrganizersLineIsBetweenTheLandManagersAndTheStewards() = runComposeUiTest {
        val events = mutableListOf<SegmentEvent>()
        val state = TrailReportSamples.raceOrganizer.copy(eventSink = { events += it })
        setContent { AppPreview { SegmentUi(state) } }
        val land = onNodeWithContentDescription("Managed by Draper City", substring = true).getBoundsInRoot()
        val race = onNodeWithContentDescription("Closed for a race until", substring = true)
        val steward = onNodeWithContentDescription("Looked after by Draper Trail Alliance", substring = true).getBoundsInRoot()
        val raceBounds = race.getBoundsInRoot()
        assertTrue(land.top < raceBounds.top && raceBounds.top < steward.top, "land manager, race organizer, then steward")
        // Members-only club: no race name, "for a race", per the organizer.
        race.assertContentDescriptionContains("per Wasatch Trail Series", substring = true)
        race.performClick()
        assertEquals(SegmentEvent.OpenClub("did:plc:wts"), events.last())
    }

    @Test
    fun aScheduledClosureSaysWhenAheadOfIt() = runComposeUiTest {
        setContent { AppPreview { SegmentUi(TrailReportSamples.scheduledClosure) } }
        scrollToCard()
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Closes ", substring = true))
        onNodeWithText("Closes ", substring = true).assertExists()
    }
}
