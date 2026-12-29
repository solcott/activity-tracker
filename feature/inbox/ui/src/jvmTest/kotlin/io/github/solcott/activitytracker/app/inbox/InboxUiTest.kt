package io.github.solcott.activitytracker.app.inbox

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ContentShown
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.People
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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
        scrollTo(hasText("Latest"))
        val new = hasContentDescription("New. Carol mentioned you", substring = true)
        scrollTo(new)
        onNode(new and hasContentDescription("On Dave's Dusk loop, 20 minutes ago", substring = true) and hasRole(Role.Button))
            .performClick()
        assertEquals(InboxEvent.OpenComment(InboxSamples.comments[0]), events.last())
        // Seen before, so not said to be new.
        onNodeWithContentDescription("Carol commented, Brutal climb up the ridge., On your Ridge loop", substring = true).assertExists()
        scrollTo(hasContentDescription("On Saturday's route, Lone Peak Riders", substring = true))
    }

    @Test
    fun whatOthersDidReadsAsOneButtonThatOpensIt() = runComposeUiTest {
        val events = mutableListOf<InboxEvent>()
        setContent { AppPreview { InboxUi(InboxSamples.variants.getValue("people").copy(eventSink = { events += it })) } }
        onNodeWithContentDescription("1 new").assertExists()
        InboxSamples.people
            .zip(
                listOf(
                    "New. Bob and 6 others liked your activity, Ridge loop, 5 minutes ago",
                    "New. Fay followed you, 40 minutes ago",
                    "Fay liked your comment, That last climb is a proper wall., On Dave's Dusk loop, 4 hours ago",
                    "Erin and 1 other reposted your post, 6 hours ago",
                    "Dave quoted your post, This is the line to ride., 9 hours ago",
                    "Carol liked your thread, Spare pumps, Lone Peak Riders",
                    "Gus approved your request to follow",
                    "Carol joined your activity, Ridge loop",
                ),
            )
            .forEach { (item, spoken) ->
                // A day and a time follow those of days before.
                val row = hasContentDescription(spoken, substring = true) and hasRole(Role.Button)
                scrollTo(row)
                onNode(row).performClick()
                assertEquals(InboxEvent.OpenComment(item), events.last())
            }
    }

    @Test
    fun yourClubsHasACardToOpenAndRowsThatOpenTheirEvents() = runComposeUiTest {
        val events = mutableListOf<InboxEvent>()
        setContent { AppPreview { InboxUi(InboxSamples.variants.getValue("yourClubs").copy(eventSink = { events += it })) } }
        onNodeWithContentDescription("1 waiting, 3 new").assertExists()
        onNodeWithText("Your clubs").assertExists()
        onNodeWithText("Approved your request to join").assertExists()
        onNodeWithText("Open").performClick()
        assertEquals(InboxEvent.OpenApprovedClub(InboxSamples.yourClubs.approved.single().did), events.last())
        val cancelled = hasContentDescription("New. Lone Peak Riders cancelled an event, Tuesday night ride, Tue, ", substring = true)
        scrollTo(cancelled)
        onNode(cancelled and hasContentDescription("and 4 more dates", substring = true) and hasRole(Role.Button)).performClick()
        assertEquals(InboxEvent.OpenEvent(InboxSamples.yourClubs.updates[0]), events.last())
        onNode(hasText("Cancelled"), useUnmergedTree = true).assertExists()
        scrollTo(hasContentDescription("Lone Peak Riders changed an event's time, Saturday dawn patrol", substring = true))
        onNode(hasText("Time changed"), useUnmergedTree = true).assertExists()
        scrollTo(hasText("Latest"))
    }

    @Test
    fun yourClubsFoldsItsCardAndRowsTogether() = runComposeUiTest {
        setContent { AppPreview { InboxUi(InboxSamples.variants.getValue("yourClubsFolded")) } }
        val moved = hasContentDescription("changed an event's time", substring = true)
        onNode(hasText("You're going"), useUnmergedTree = true).assertExists()
        onNode(moved).assertDoesNotExist()
        scrollTo(hasText("Show all 4"))
        onNodeWithText("Show all 4").performClick()
        onNode(moved).assertExists()
        onNodeWithText("Show all 4").assertDoesNotExist()
    }

    /** The title is cut before its club and the time, which go under it in a narrow window or large text. Each row still reads whole. */
    @Test
    fun aThreadsTitleIsCutBeforeItsClubAndTheTime() = runComposeUiTest {
        var scale by mutableFloatStateOf(1f)
        var width by mutableStateOf(400.dp)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                Box(Modifier.size(width, 900.dp)) { AppPreview(width = null) { InboxUi(InboxSamples.variants.getValue("clubs")) } }
            }
        }
        val thread = hasText("In Who has the code", substring = true)
        val club = hasText("Lone Peak Riders · 50", substring = true)
        fun bounds(of: SemanticsMatcher) = onAllNodes(of, useUnmergedTree = true).onFirst().fetchSemanticsNode().boundsInRoot
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Latest"))
        assertEquals(bounds(thread).top, bounds(club).top, "on one line")
        assertTrue(bounds(club).right <= 400f, "${bounds(club)}")
        assertTrue(bounds(thread).right <= bounds(club).left)

        width = 320.dp
        for (size in listOf(1f, 2f)) {
            scale = size
            waitForIdle()
            assertTrue(bounds(club).top >= bounds(thread).bottom, "${bounds(club)} under ${bounds(thread)}")
            assertTrue(bounds(club).right <= 320f, "${bounds(club)}")
        }
        val whole = hasContentDescription("In Who has the code for the upper gate this Saturday morning?", substring = true)
        onAllNodes(whole and hasRole(Role.Button)).onFirst().assertExists()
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
        scrollTo(hasText("Couldn't load the latest", substring = true))
        onNodeWithTag(TestTags.RETRY, useUnmergedTree = true).performScrollTo().performClick()
        assertEquals(InboxEvent.RetryComments, events.last())
    }

    @Test
    fun aSessionThatMayNotListThemSaysWhyOnceAndShowsNoSection() = runComposeUiTest {
        setContent { AppPreview { InboxUi(InboxSamples.variants.getValue("olderSession")) } }
        onAllNodesWithText("Sign in again").fetchSemanticsNodes().let { assertEquals(1, it.size) }
        scrollTo(hasText("Declined (3)"))
        onNodeWithText("Latest").assertDoesNotExist()
        onNodeWithText("new followers show here", substring = true).assertDoesNotExist()
    }

    @Test
    fun nothingSaidYetSaysWhatWillShow() = runComposeUiTest {
        setContent { AppPreview { InboxUi(InboxSamples.all.getValue(SampleKind.EMPTY)) } }
        onNodeWithText("Comments, mentions, likes and new followers show here.").assertExists()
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
