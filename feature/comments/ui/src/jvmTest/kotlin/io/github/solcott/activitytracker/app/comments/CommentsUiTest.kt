package io.github.solcott.activitytracker.app.comments

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.interactions.CommentEvent
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Comments screen (feed/comments): the threads, the field at the foot, and the focus it takes. */
@OptIn(ExperimentalTestApi::class)
class CommentsUiTest {
    @Test
    fun showsTheThreadsTheCountAndTheField() = runComposeUiTest {
        setContent { AppPreview { CommentsUi(CommentsSamples.all.getValue("loaded")) } }
        onNodeWithText("Comments").assertExists() // The bar's title; the list says only the count.
        onNodeWithText("Ridge loop").assertExists()
        onNodeWithText("3 comments").assertExists()
        onNodeWithText("Legs were cooked by the top.").assertExists()
        onNodeWithText("Add a comment").assertExists()
    }

    @Test
    fun theFieldTakesFocusWhenOpenedToComment() = runComposeUiTest {
        setContent { AppPreview { CommentsUi(CommentsSamples.all.getValue("loaded").copy(focus = true)) } }
        waitForIdle()
        onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun replySendsItsEvent() = runComposeUiTest {
        val events = mutableListOf<CommentEvent>()
        val state = CommentsSamples.all.getValue("loaded")
        val page = state.page!!
        val sink = state.copy(content = state.content.copy(data = page.copy(comments = page.comments.copy(eventSink = { events += it }))))
        setContent { AppPreview { CommentsUi(sink) } }
        onAllNodesWithContentDescription("Reply")[0].performClick()
        assertEquals(CommentEvent.ReplyTo(page.comments.paging.items.first().uri), events.single())
    }

    @Test
    fun likeShowsEachCommentsCountAndSendsItsEvent() = runComposeUiTest {
        val events = mutableListOf<CommentEvent>()
        val state = CommentsSamples.all.getValue("loaded")
        val page = state.page!!
        val sink = state.copy(content = state.content.copy(data = page.copy(comments = page.comments.copy(eventSink = { events += it }))))
        setContent { AppPreview { CommentsUi(sink) } }
        // Carol's comment, which Alice liked; Bob's reply and the question, which she hasn't.
        onNodeWithContentDescription("Like, 3 likes").assertIsSelected()
        onNodeWithContentDescription("Like, 1 like").assertIsNotSelected()
        onNodeWithContentDescription("Like").assertIsNotSelected()
        onNodeWithContentDescription("Like, 3 likes").performClick()
        assertEquals(CommentEvent.Like(page.comments.paging.items.first().uri), events.single())
    }

    @Test
    fun theViewersOwnCommentShowsItsCountButNoButton() = runComposeUiTest {
        val state = CommentsSamples.all.getValue("loaded")
        val page = state.page!!
        val list = page.comments
        val alices = list.copy(viewerDid = list.paging.items.first().root!!.author.did)
        setContent { AppPreview { CommentsUi(state.copy(content = state.content.copy(data = page.copy(comments = alices)))) } }
        onNodeWithContentDescription("3 likes").assertExists()
        onAllNodesWithContentDescription("Unlike comment").assertCountEquals(0)
    }

    private fun withSink(name: String, events: MutableList<CommentEvent>): CommentsScreenState {
        val state = CommentsSamples.variants.getValue(name)
        val page = state.page!!
        return state.copy(content = state.content.copy(data = page.copy(comments = page.comments.copy(eventSink = { events += it }))))
    }

    @Test
    fun aReplyInProgressListsTheSentReplyInItsThreadAndTheSentCommentAfter() = runComposeUiTest {
        setContent { AppPreview { CommentsUi(CommentsSamples.variants.getValue("replying")) } }
        onNodeWithText("Down the creek.").assertExists()
        onNodeWithText("Thanks all!").assertExists()
        onNodeWithText("Replying to", substring = true).assertExists()
    }

    @Test
    fun moreRepliesAtTheThreadsEndLoadsThemAndAFailedPageRetries() = runComposeUiTest {
        val events = mutableListOf<CommentEvent>()
        val state = withSink("moreReplies", events)
        val threads = state.page!!.comments.paging.items
        setContent { AppPreview { CommentsUi(state) } }
        onNodeWithText("View 3 more replies").performClick()
        assertEquals(CommentEvent.LoadMoreReplies(threads.first().uri), events.last())
        onNodeWithText("Comment unavailable").assertExists()
        onAllNodesWithText("Retry").onFirst().performClick()
        assertEquals(CommentEvent.LoadMoreReplies(threads.last().uri), events.last())
    }

    @Test
    fun aHiddenCommentOnTheirOwnRideSaysSo() = runComposeUiTest {
        setContent { AppPreview { CommentsUi(CommentsSamples.variants.getValue("ownHidden")) } }
        onNodeWithText("This route is silly.").assertExists()
    }

    @Test
    fun noCommentsKeepsTheField() = runComposeUiTest {
        setContent { AppPreview { CommentsUi(CommentsSamples.variants.getValue("empty")) } }
        onNodeWithText("Add a comment").assertExists()
    }

    @Test
    fun aFailedPageSaysWhyAndRetries() = runComposeUiTest {
        val events = mutableListOf<CommentEvent>()
        setContent { AppPreview { CommentsUi(withSink("commentsFailed", events)) } }
        onAllNodesWithText("Retry").onFirst().performClick()
        assertEquals(CommentEvent.Retry, events.last())
    }
}
