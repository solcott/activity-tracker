package io.github.solcott.activitytracker.app.inbox

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ContentShown
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.People
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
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
        onNodeWithContentDescription("7 waiting, 2 new").assertExists()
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
    fun everythingFailingIsSaidOnceForTheInbox() {
        val failed = InboxSamples.all.getValue("failed").pageShown
        assertEquals(UiError.Kind.LoadInbox, (failed as ContentShown.Failure).error.kind)
        assertEquals(UiError.Kind.LoadInbox, InboxSamples.all.getValue("refreshFailed").pageRefreshError?.kind)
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

    private fun ComposeUiTest.scrollTo(matcher: SemanticsMatcher) = onAllNodes(hasScrollAction()).onFirst().performScrollToNode(matcher)

    @Test
    fun commentsAreLastEachReadAsOneButtonThatOpensIt() = runComposeUiTest {
        val events = mutableListOf<InboxEvent>()
        setContent { AppPreview { InboxUi(InboxSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })) } }
        scrollTo(hasText("Comments and mentions"))
        val new = hasContentDescription("New. Carol mentioned you", substring = true)
        scrollTo(new)
        onNode(new and hasContentDescription("On Dave's Dusk loop, 20 minutes ago", substring = true) and hasRole(Role.Button))
            .performClick()
        assertEquals(InboxEvent.OpenComment(InboxSamples.comments[0]), events.last())
        // Seen before, so not said to be new.
        onNodeWithContentDescription("Carol commented, Brutal climb up the ridge., On your Ridge loop", substring = true).assertExists()
        onNodeWithContentDescription("In Saturday's route, Lone Peak Riders", substring = true).assertExists()
    }

    @Test
    fun aLongSectionFoldsToThreeCardsAndOpens() = runComposeUiTest {
        setContent { AppPreview { InboxUi(InboxSamples.variants.getValue("folded")) } }
        // Every one still counts: eight requests, an invite, a club invite and three reports.
        onNodeWithContentDescription("13 waiting, 2 new").assertExists()
        onAllNodesWithText("Wants to follow you").fetchSemanticsNodes().let { assertEquals(3, it.size) }
        onNodeWithText("Show all 8").performClick()
        onAllNodesWithText("Wants to follow you").fetchSemanticsNodes().let { assertEquals(8, it.size) }
        onNodeWithText("Show all 8").assertDoesNotExist()
    }

    @Test
    fun onlyNewSaysHowManyWithNothingWaiting() = runComposeUiTest {
        setContent { AppPreview { InboxUi(InboxSamples.variants.getValue("onlyNew")) } }
        onNodeWithContentDescription("100+ new").assertExists()
        onNodeWithText("Follow requests").assertDoesNotExist()
    }

    @Test
    fun commentsThatFailedLeaveTheRestAndTryAgainAlone() = runComposeUiTest {
        val events = mutableListOf<InboxEvent>()
        setContent { AppPreview { InboxUi(InboxSamples.variants.getValue("commentsFailed").copy(eventSink = { events += it })) } }
        onNodeWithContentDescription("7 waiting").assertExists()
        scrollTo(hasText("Couldn't load comments and mentions", substring = true))
        onNodeWithTag(TestTags.RETRY, useUnmergedTree = true).performClick()
        assertEquals(InboxEvent.RetryComments, events.last())
    }

    @Test
    fun aSessionThatMayNotListThemSaysWhyOnceAndShowsNoSection() = runComposeUiTest {
        setContent { AppPreview { InboxUi(InboxSamples.variants.getValue("olderSession")) } }
        onAllNodesWithText("Sign in again").fetchSemanticsNodes().let { assertEquals(1, it.size) }
        scrollTo(hasText("Declined (3)"))
        onNodeWithText("Comments and mentions").assertDoesNotExist()
        onNodeWithText("mentions of you show here", substring = true).assertDoesNotExist()
    }

    @Test
    fun nothingSaidYetSaysWhatWillShow() = runComposeUiTest {
        setContent { AppPreview { InboxUi(InboxSamples.all.getValue(SampleKind.EMPTY)) } }
        onNodeWithText("Comments on your activities, replies to you and mentions of you show here.").assertExists()
    }

    @Test
    fun aPointerRefreshesWithAButton() = runComposeUiTest {
        val events = mutableListOf<InboxEvent>()
        setContent {
            AppPreview(platform = UiPlatform.Desktop) {
                InboxUi(InboxSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it }))
            }
        }
        onNodeWithContentDescription("Refresh").performClick()
        assertEquals(InboxEvent.Retry, events.last())
    }
}

private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)
