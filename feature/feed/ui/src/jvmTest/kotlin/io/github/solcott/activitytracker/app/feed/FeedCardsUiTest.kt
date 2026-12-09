package io.github.solcott.activitytracker.app.feed

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.activitylist.ActivityCardSamples
import io.github.solcott.activitytracker.app.activitylist.ActivityListEvent
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** The feed's activity cards (feed/feed-cards): the mosaic heads the card, its photos open the gallery there, and the action row's taps. */
@OptIn(ExperimentalTestApi::class)
class FeedCardsUiTest {
    private fun activityEvents(events: List<FeedEvent>) = events.filterIsInstance<FeedEvent.Activity>().map { it.event }

    @Test
    fun aMosaicPhotoOpensTheGalleryAtThatPhoto() = runComposeUiTest {
        val events = mutableListOf<FeedEvent>()
        setContent { AppPreview { FeedUi(FeedSamples.days.copy(eventSink = { events += it })) } }
        // The ride's second photo, the first stacked beside its route.
        onNodeWithTag(TestTags.cardMosaicPhoto(1), useUnmergedTree = true).performClick()
        val open = assertIs<ActivityListEvent.OpenMedia>(activityEvents(events).last())
        assertEquals(ActivityCardSamples.mosaic.uri, open.activity.uri)
        assertEquals(1, open.index)
        // "+1" on the last photo shown: three photos, two beside the route.
        onNodeWithText("+1").assertExists()
    }

    @Test
    fun theCommentCountOpensTheComments() = runComposeUiTest {
        val events = mutableListOf<FeedEvent>()
        setContent { AppPreview { FeedUi(FeedSamples.days.copy(eventSink = { events += it })) } }
        onAllNodesWithTag(TestTags.CARD_COMMENTS, useUnmergedTree = true).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        val open = assertIs<ActivityListEvent.OpenComments>(activityEvents(events).last())
        assertEquals(ActivityCardSamples.mosaic.uri, open.activity.uri)
    }

    @Test
    fun likeAndItsCountAreOneButton() = runComposeUiTest {
        val events = mutableListOf<FeedEvent>()
        setContent { AppPreview { FeedUi(FeedSamples.days.copy(eventSink = { events += it })) } }
        onNodeWithContentDescription("Like, 5 likes").assertExists()
        onNodeWithContentDescription("Show comments, 2 comments").assertExists()
        onAllNodesWithTag(TestTags.CARD_LIKE, useUnmergedTree = true).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(ActivityCardSamples.mosaic.uri, assertIs<ActivityListEvent.ToggleLike>(activityEvents(events).last()).activity.uri)
    }

    @Test
    fun dayHeadingsSitOverEachDaysFirstCard() = runComposeUiTest {
        setContent { AppPreview { FeedUi(FeedSamples.days) } }
        // The ride (May 31, the day before the preview's now) and the dive (May 30) each open a day; the strength session from May 31
        // listed after the dive stays under the dive's heading.
        onNodeWithText("Yesterday").assertExists()
        onNode(hasScrollAction()).performScrollToNode(hasText("May 30, 2026"))
        onNodeWithText("May 30, 2026").assertExists()
    }
}
