package io.github.solcott.activitytracker.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withCompositionLocals
import com.slack.circuit.retained.LocalRetainedStateRegistry
import com.slack.circuit.retained.RetainedStateRegistry
import io.github.solcott.activitytracker.app.comments.CommentsScreen
import io.github.solcott.activitytracker.app.comments.CommentsScreenState
import io.github.solcott.activitytracker.app.interactions.CommentEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** The Comments screen opened at one comment (feed/comments "A comment has a link of its own"). */
class CommentsOpenedAtOneTest : CommentsTestBase() {
    private fun at(did: String, rkey: String) = CommentsScreen(activityUri, comment = commentUri(did, rkey))

    private val carols = "did:plc:carol"

    /** Bob's comment `3kroot` with [count] of carol's replies, `3kr00`…, oldest first. */
    private fun bobsThread(count: Int) =
        listOf(comment(bob, "did:plc:bob", "3kroot")) +
            (0 until count).map {
                comment(carol, carols, "3kr" + it.toString().padStart(2, '0'), root = commentUri("did:plc:bob", "3kroot"))
            }

    @Test
    fun oneOnTheFirstPageIsLandedOnOnce() = runTest {
        commentsFromAppView = manyComments(45)
        val r = repos()
        presenterTestOf(presenterOf(r, on = at(carols, "3kc005"))) {
            val opened = awaitUntil { it.loaded() != null }.loaded()!!
            assertEquals("3kc005", opened.landOn?.rkey, "the page first shows once the comment is there to scroll to")
            assertEquals(5, opened.landingThread)
            assertTrue(!opened.notThere)

            opened.eventSink(CommentEvent.Landed)
            assertNull(awaitUntil { it.loaded()?.landOn == null }.loaded()!!.landOn)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun oneOnTheThirdPageComesWithEveryCommentBeforeIt() = runTest {
        commentsFromAppView = manyComments(290)
        val r = repos()
        presenterTestOf(presenterOf(r, on = at(carols, "3kc250"))) {
            val opened = awaitUntil { it.loaded() != null }.loaded()!!
            assertEquals("3kc250", opened.landOn?.rkey)
            assertEquals((0..250).map { "3kc" + it.toString().padStart(3, '0') }, opened.comments.roots.map { it.uri.rkey }.take(251))
            assertEquals(listOf(null, "100", "200"), pageRequests, "as many at a time as the AppView gives")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aReplyPastTheFirstOnesOpensItsThreadUpToIt() = runTest {
        commentsFromAppView = bobsThread(12)
        val r = repos()
        presenterTestOf(presenterOf(r, on = at(carols, "3kr08"))) {
            val opened = awaitUntil { it.loaded() != null }.loaded()!!
            assertEquals("3kr08", opened.landOn?.rkey)
            assertEquals(0, opened.landingThread)
            val replies = opened.comments.items.single().replies.map { it.uri.rkey }
            assertEquals((0..8).map { "3kr0$it" }, replies.take(9))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun oneThatIsGoneLeavesTheRestFromTheStart() = runTest {
        commentsFromAppView = manyComments(45)
        val r = repos()
        presenterTestOf(presenterOf(r, on = at(carols, "3kgone"))) {
            val opened = awaitUntil { it.loaded()?.notThere == true && it.loaded()?.comments?.roots?.isNotEmpty() == true }.loaded()!!
            assertNull(opened.landOn)
            assertEquals("3kc000", opened.comments.roots.first().uri.rkey)
            assertEquals(listOf<String?>(null), pageRequests)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun repliesThatFailOnTheWayShowWhatThereIsAndRetryGoesOn() = runTest {
        commentsFromAppView = bobsThread(12)
        failReplies = true
        val r = repos()
        presenterTestOf(presenterOf(r, on = at(carols, "3kr08"))) {
            val stopped = awaitUntil { it.loaded() != null }.loaded()!!
            assertNull(stopped.landOn)
            val thread = stopped.comments.items.single()
            assertEquals(3, thread.replies.size, "what's listed shows")

            failReplies = false
            stopped.eventSink(CommentEvent.LoadMoreReplies(thread.uri))
            assertEquals("3kr08", awaitUntil { it.loaded()?.landOn != null }.loaded()!!.landOn?.rkey)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun commentsThatFailCanBeTriedAgainAndStillLand() = runTest {
        commentsFromAppView = manyComments(45)
        failComments = true
        val r = repos()
        presenterTestOf(presenterOf(r, on = at(carols, "3kc040"))) {
            val failed = awaitUntil { it.loaded()?.comments?.error != null }.loaded()!!
            assertEquals(UiError.Kind.LoadComments, failed.comments.error?.kind)
            assertTrue(!failed.notThere, "not known to be gone")
            failComments = false
            failed.eventSink(CommentEvent.Retry)
            assertEquals("3kc040", awaitUntil { it.loaded()?.landOn != null }.loaded()!!.landOn?.rkey)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun comingBackDoesntLandAgain() = runTest {
        commentsFromAppView = manyComments(45)
        val r = repos()
        val registry = RetainedStateRegistry()
        var shown by mutableStateOf(true)
        val presenter = presenterOf(r, on = at(carols, "3kc040"))
        presenterTestOf({
            withCompositionLocals(LocalRetainedStateRegistry provides registry) { if (shown) presenter() else CommentsScreenState() }
        }) {
            awaitUntil { it.loaded()?.landOn != null }.loaded()!!.eventSink(CommentEvent.Landed)
            awaitUntil { it.loaded() != null && it.loaded()?.landOn == null }
            registry.saveAll()
            shown = false
            awaitUntil { it.page() == null }
            shown = true
            val back = assertNotNull(awaitItem().loaded(), "no loading state in between")
            assertNull(back.landOn)
            assertEquals(45, back.comments.roots.size)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
