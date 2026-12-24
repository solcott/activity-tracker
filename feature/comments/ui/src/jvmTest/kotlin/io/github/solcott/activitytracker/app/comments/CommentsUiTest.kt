package io.github.solcott.activitytracker.app.comments

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.interactions.CommentEvent
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.toImmutableList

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

    /** The page as opened at [landOn] of [count] threads, Bob's reply under the last; what it sends goes to [events]. */
    private fun openedAt(count: Int, landOn: AtUri, events: MutableList<CommentEvent>): CommentsScreenState {
        val state = withSink("landing", events)
        val page = state.page!!
        val last = page.comments.paging.items.first()
        val filler = page.comments.paging.items.last()
        val before =
            (1 until count).map {
                val uri = AtUri.of(Did("did:plc:carol"), Nsid.FEED_COMMENT, "3kf$it")
                filler.copy(uri = uri, root = filler.root!!.copy(uri = uri, text = "Comment $it"))
            }
        val paging = page.comments.paging.copy(items = (before + last).toImmutableList())
        return state.copy(
            content = state.content.copy(data = page.copy(comments = page.comments.copy(paging = paging, landOn = landOn))),
        )
    }

    @Test
    fun openedAtACommentItStartsThereWithTheOnesBeforeItAbove() = runComposeUiTest {
        val events = mutableListOf<CommentEvent>()
        val bobs = CommentsSamples.page.comments.paging.items.first().replies.single()
        setContent { AppPreview { CommentsUi(openedAt(70, bobs.uri, events)) } }
        waitForIdle()
        onNodeWithText(bobs.text).assertIsDisplayed()
        onNodeWithText("Comment 69").assertIsDisplayed()
        onNodeWithText("Comment 1").assertDoesNotExist()
        assertEquals(1, events.count { it == CommentEvent.Landed })
        onNode(isFocused()).assertExists("the screen reader starts from the comment")
        onNode(hasSetTextAction()).assertIsNotFocused()
    }

    @Test
    fun openedAtOneThatIsGoneItSaysSoOverTheRest() = runComposeUiTest {
        setContent { AppPreview { CommentsUi(CommentsSamples.variants.getValue("notThere")) } }
        onNodeWithText("This comment isn't available.").assertIsDisplayed()
        onNodeWithText("Legs were cooked by the top.").assertExists()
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
