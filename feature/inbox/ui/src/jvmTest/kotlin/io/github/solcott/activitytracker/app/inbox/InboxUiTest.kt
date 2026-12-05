package io.github.solcott.activitytracker.app.inbox

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.People
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Inbox (graph/people-inbox): the count, decision cards with one filled action each, and Declined folded. */
@OptIn(ExperimentalTestApi::class)
class InboxUiTest {
    @Test
    fun itLeadsWithTheCountThenRequestsThenInvites() = runComposeUiTest {
        val events = mutableListOf<InboxEvent>()
        setContent { AppPreview { InboxUi(InboxSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })) } }
        // Two requests, an invite, a club invite and Lone Peak's three reports.
        onNodeWithContentDescription("7 waiting").assertExists()
        onNodeWithText("Follow requests").assertExists()
        onAllNodesWithText("Wants to follow you").fetchSemanticsNodes().let { assertEquals(2, it.size) }
        onAllNodesWithText("Approve").onFirst().performClick()
        assertEquals(InboxEvent.Approve(People.follower.did), events.last())
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("View"))
        onNodeWithText("View").performClick()
        assertEquals(InboxEvent.View(InboxSamples.invites.pending.single().uri), events.last())
    }

    @Test
    fun aClubWithReportsIsOneCardThatOpensItsReview() = runComposeUiTest {
        val events = mutableListOf<InboxEvent>()
        setContent { AppPreview { InboxUi(InboxSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Club reports"))
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Review"))
        onNodeWithText("Review").performClick()
        assertEquals(InboxEvent.ReviewClub(InboxSamples.clubReports.single().club), events.last())
    }

    @Test
    fun aClubInviteSaysItsMessageAndExpiryAndIsAnswered() = runComposeUiTest {
        val events = mutableListOf<InboxEvent>()
        val invite = InboxSamples.clubInvites.pending.single()
        setContent { AppPreview { InboxUi(InboxSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Club invites"))
        onNodeWithText("Come ride with us on Saturday.").assertExists()
        onNodeWithText("Expires", substring = true).assertExists()
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Accept"))
        onNodeWithText("Accept").performClick()
        assertEquals(InboxEvent.AcceptClubInvite(invite.uri), events.last())
    }

    @Test
    fun aSessionFromBeforeClubsCanDeclineButNotAccept() = runComposeUiTest {
        setContent { AppPreview { InboxUi(InboxSamples.variants.getValue("clubNeedsSignIn")) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Club invites"))
        onNodeWithText("Accept").assertDoesNotExist()
        onNodeWithText("Come ride with us on Saturday.").assertExists()
    }

    @Test
    fun declinedIsFoldedWithItsCountAndOpens() = runComposeUiTest {
        setContent { AppPreview { InboxUi(InboxSamples.all.getValue(SampleKind.LOADED)) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Declined (3)"))
        onNodeWithText("Dave").assertDoesNotExist()
        onNodeWithText("Declined (3)").performClick()
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Dave"))
        onNodeWithText("Dave").assertExists()
    }

    @Test
    fun invitesOnlyHasNoFollowRequests() = runComposeUiTest {
        setContent { AppPreview { InboxUi(InboxSamples.variants.getValue("invitesOnly")) } }
        onNodeWithContentDescription("1 waiting").assertExists()
        onNodeWithText("Follow requests").assertDoesNotExist()
        onNodeWithText("Activity invites").assertExists()
    }

    @Test
    fun nothingWaitingSaysSo() = runComposeUiTest {
        setContent { AppPreview { InboxUi(InboxSamples.variants.getValue("nothingWaiting")) } }
        onNodeWithContentDescription("Nothing waiting").assertExists()
    }

    @Test
    fun aFailedSectionShowsItsFailureAndTheOtherStaysListed() = runComposeUiTest {
        setContent { AppPreview { InboxUi(InboxSamples.variants.getValue("invitesFailed")) } }
        onAllNodesWithText("Wants to follow you").onFirst().assertExists()
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Couldn't load activity invites", substring = true))
    }

    @Test
    fun aSessionThatMustSignInAgainOffersNoDecline() = runComposeUiTest {
        setContent { AppPreview { InboxUi(InboxSamples.variants.getValue("needsSignIn")) } }
        onNodeWithText("Sign in again").assertExists()
        onNodeWithText("Decline").assertDoesNotExist()
    }

    @Test
    fun aCardsAnswersWaitWhileOneIsWritten() = runComposeUiTest {
        setContent { AppPreview { InboxUi(InboxSamples.variants.getValue("answering")) } }
        onAllNodesWithText("Approve").onFirst().assertIsNotEnabled()
    }
}
