package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The club page's Discussions, the New thread sheet and a thread's page (clubs/club-discussions). */
@OptIn(ExperimentalTestApi::class)
class ClubDiscussionsUiTest {
    private fun show(content: @Composable () -> Unit, checks: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { AppPreview { content() } }
        checks()
    }

    @Test
    fun aMemberSeesTheAnnouncementFirstWithItsBadgeAndOpensNewThreadOrAThread() {
        val events = mutableListOf<ClubEvent>()
        val state = ClubDiscussionSamples.discussions.getValue(SampleKind.LOADED).copy(eventSink = { events += it })
        show({ ClubUi(state) }) {
            onNodeWithText("Discussions").assertExists()
            // Each row reads as one element: its title, unread, its badge, who wrote it, its replies and when it last moved (design D9).
            onNodeWithContentDescription("Club kit order closes Friday, Announcement, Alice", substring = true).assertExists()
            onNodeWithContentDescription(", unread, ", substring = true).assertExists()
            onNodeWithText("Threads (", substring = true).assertExists()
            onNodeWithText("New thread").performClick()
            val tire = hasContentDescription("Tire pressure for the loose stuff", substring = true)
            onNode(hasScrollToIndexAction()).performScrollToNode(tire)
            onNode(tire).performClick()
        }
        assertTrue(ClubEvent.NewThread in events)
        assertTrue(events.last() is ClubEvent.OpenThread)
    }

    @Test
    fun noThreadsSaysSo() {
        show({ ClubUi(ClubDiscussionSamples.discussions.getValue(SampleKind.EMPTY)) }) { onNodeWithText("No threads yet").assertExists() }
    }

    @Test
    fun aMemberIsToldDiscussionsArentOnAndAnOwnerIsOfferedToTurnThemOn() {
        show({ ClubUi(ClubDiscussionSamples.variants.getValue("off")) }) {
            onNodeWithText("Discussions aren't on for this club yet").assertExists()
            onNodeWithText("Turn on discussions").assertDoesNotExist()
            onNodeWithText("New thread").assertDoesNotExist()
        }
        val events = mutableListOf<ClubEvent>()
        show({ ClubUi(ClubDiscussionSamples.variants.getValue("turnOn").copy(eventSink = { events += it })) }) {
            onNodeWithText("Turn on discussions").performClick()
        }
        assertEquals(ClubEvent.TurnOnDiscussions, events.last())
    }

    @Test
    fun theControlCountsNewThreadsFromAnotherTab() {
        show({ ClubUi(ClubDiscussionSamples.variants.getValue("unreadOnFeed")) }) { onNodeWithText("Discussions · 2").assertExists() }
    }

    @Test
    fun postIsEnabledWithinTheLimitsAndARefusalOffersSignInAgain() {
        val events = mutableListOf<ClubThreadDraftEvent>()
        val draft = ClubDiscussionSamples.draft().copy(eventSink = { events += it })
        show({ ClubUi(ClubDiscussionSamples.variants.getValue("compose").copy(compose = draft)) }) {
            onNodeWithText("Post").assertIsEnabled().performClick()
        }
        assertEquals(ClubThreadDraftEvent.Post, events.last())

        show({ ClubUi(ClubDiscussionSamples.variants.getValue("composeTooLong")) }) {
            onNodeWithText("Post").assertIsNotEnabled()
            onNodeWithText("125/120").assertExists()
        }

        val refused = ClubDiscussionSamples.draft(error = UiError(UiError.Kind.SignInAgain)).copy(eventSink = { events += it })
        show({ ClubUi(ClubDiscussionSamples.variants.getValue("compose").copy(compose = refused)) }) {
            // What was typed stays in the field.
            onNode(hasSetTextAction() and hasText("Saturday dawn patrol?")).assertExists()
            onNodeWithText("Sign in again").performClick()
        }
        assertEquals(ClubThreadDraftEvent.SignInAgain, events.last())
    }

    @Test
    fun theSharePickerGroupsActivitiesSegmentsAndDiveSitesAndLeavesOutKindsWithNone() {
        val events = mutableListOf<ClubThreadDraftEvent>()
        val draft = ClubDiscussionSamples.draft().copy(eventSink = { events += it })
        // A draft already sharing something opens with its picker showing.
        show({ ClubUi(ClubDiscussionSamples.variants.getValue("compose").copy(compose = draft)) }) {
            onNodeWithText("Your recent activities").assertExists()
            onNodeWithText("Your starred segments").assertExists()
            onNodeWithText("Sites of your recent dives").assertExists()
            onNodeWithText("Clark's Trail").performScrollTo().performClick()
            onNodeWithText("Blue Hole").performScrollTo().performClick()
        }
        val segment = draft.embedChoices.single { it.key.contains("3kclark") }
        val site = draft.embedChoices.single { it is ClubThreadEmbedChoice.DiveSite }
        assertEquals(
            listOf<ClubThreadDraftEvent>(ClubThreadDraftEvent.ChooseEmbed(segment.key), ClubThreadDraftEvent.ChooseEmbed(site.key)),
            events,
        )

        show({ ClubUi(ClubDiscussionSamples.variants.getValue("composeNothingToShare")) }) {
            onNodeWithText("Share").performScrollTo().performClick()
            onAllNodesWithText("None").onFirst().assertExists()
            onNodeWithText("Your recent activities").assertDoesNotExist()
            onNodeWithText("Your starred segments").assertDoesNotExist()
            onNodeWithText("Sites of your recent dives").assertDoesNotExist()
        }
    }

    @Test
    fun aThreadShowsItsBodyAndCommentsAndItsAuthorMayDeleteIt() {
        val events = mutableListOf<ClubThreadEvent>()
        val state = ClubThreadSamples.variants.getValue("own").copy(eventSink = { events += it })
        show({ ClubThreadUi(state) }) {
            onNodeWithText("Meeting at the Corner Canyon trailhead at 6:30. Lights for the first half hour.").assertExists()
            onNodeWithText("Ghost Falls dawn loop").assertExists()
            onNodeWithText("I'm in. Bringing the spare light.").assertExists()
            onNodeWithContentDescription("Thread options").performClick()
            onNodeWithText("Delete thread").performClick()
        }
        assertEquals(ClubThreadEvent.Menu(ClubThreadMenuItem.Delete), events.last())
    }

    @Test
    fun anOwnerPinsAndAReaderNeitherLikesNorComments() {
        val events = mutableListOf<ClubThreadEvent>()
        val state = ClubThreadSamples.variants.getValue("announcement").copy(eventSink = { events += it })
        show({ ClubThreadUi(state) }) {
            onNodeWithText("Announcement").assertExists()
            onNodeWithContentDescription("Thread options").performClick()
            onNodeWithText("Mark as announcement").assertDoesNotExist()
            onNodeWithText("Unpin").performClick()
        }
        assertEquals(ClubThreadEvent.Menu(ClubThreadMenuItem.Unpin), events.last())

        show({ ClubThreadUi(ClubThreadSamples.variants.getValue("reader")) }) {
            onAllNodes(hasContentDescription("Like", substring = true) and hasClickAction()).assertCountEquals(0)
            onNodeWithContentDescription("Thread options").assertDoesNotExist()
        }
        show({ ClubThreadUi(ClubThreadSamples.all.getValue(SampleKind.LOADED)) }) {
            onAllNodes(hasContentDescription("Like", substring = true) and hasClickAction()).onFirst().assertExists()
        }
    }

    @Test
    fun aReadersCommentsOfferNoReplyLikeOrField() {
        show({ ClubThreadUi(ClubThreadSamples.variants.getValue("reader")) }) {
            onNodeWithText("I'm in. Bringing the spare light.").assertExists()
            onNodeWithContentDescription("Reply").assertDoesNotExist()
            onNodeWithText("Reply to", substring = true).assertDoesNotExist()
        }
        show({ ClubThreadUi(ClubThreadSamples.all.getValue(SampleKind.LOADED)) }) {
            // The author's person line carries their role in the club (design D6).
            onNodeWithText("Owner").assertExists()
            onAllNodesWithContentDescription("Reply").onFirst().assertExists()
            onAllNodes(hasContentDescription("Like", substring = true) and hasClickAction()).onFirst().assertExists()
            // The field names the thread it answers (design D6).
            onNodeWithText("'s thread", substring = true).assertExists()
        }
    }

    @Test
    fun anEmbedTheViewerMayNotSeeReadsUnavailable() {
        show({ ClubThreadUi(ClubThreadSamples.variants.getValue("unavailable")) }) { onNodeWithText("Unavailable").assertExists() }
    }
}
