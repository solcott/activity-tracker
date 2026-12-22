package io.github.solcott.activitytracker.app

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import co.touchlab.kermit.Logger
import com.slack.circuit.subcircuit.test.test
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.detail.BlueskyComposeEvent
import io.github.solcott.activitytracker.app.detail.BlueskyComposeOuterEvent
import io.github.solcott.activitytracker.app.detail.BlueskyComposePresenter
import io.github.solcott.activitytracker.app.detail.BlueskyComposeScreen
import io.github.solcott.activitytracker.data.activity.BlueskyPostDelete
import io.github.solcott.activitytracker.data.activity.BlueskyPostOperation
import io.github.solcott.activitytracker.data.activity.BlueskyPosting
import io.github.solcott.activitytracker.data.activity.LinkCards
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest

/**
 * The Bluesky composer (feed/bluesky-cross-post, design D2): the text seeded with the title and link, Post held back while it can't be
 * posted, one post for a double tap, and a session without the post scope asked to sign in again with its text kept (design D6).
 */
class BlueskyComposePresenterTest : ActivityTestBase() {
    private val link by lazy { TEST_SHARE_LINKS.of(ActivityDetailScreen(activityUri)) }

    private suspend fun presenter(
        scope: String = AppScopes.DEFAULT_SCOPE,
        title: String = "Lunch ride",
        previews: HttpClient = http,
    ): Pair<BlueskyComposePresenter, Repos> {
        val r = repos(scope)
        val posting =
            BlueskyPosting(
                r.clients,
                LinkCards(previews, Logger),
                BlueskyPostOperation(r.db, r.clients, Clock.System),
                BlueskyPostDelete(r.db, r.clients, Clock.System),
            )
        return BlueskyComposePresenter(BlueskyComposeScreen(activityUri, title), posting, TEST_SHARE_LINKS, r.auth) to r
    }

    private suspend fun Repos.queuedPosts() = db.outbox().pending(alice.value).count { it.operation == "bluesky-post" }

    @Test
    fun theTextStartsWithTheTitleAndTheLinkAndTheCardFallsBackToTheTitle() = runTest {
        val (presenter, _) = presenter()
        presenter.test {
            val state = awaitUntil { it.card != null }
            assertEquals("Lunch ride\n\n$link", state.text.text.toString())
            assertEquals("Lunch ride", state.card?.title, "the preview can't be read here, so the card is the title alone")
            assertEquals("appview.test", state.card?.host)
            assertTrue(state.canPost)
            assertFalse(state.needsSignIn)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Answers the activity's preview page, titled by its type, once [gate] opens. */
    private fun previews(gate: CompletableDeferred<Unit>) =
        HttpClient(
            MockEngine {
                gate.await()
                respond("""<head><meta property="og:title" content="Track Run"></head>""")
            },
        )

    @Test
    fun anUntitledActivityTakesItsPreviewsTitle() = runTest {
        val gate = CompletableDeferred<Unit>()
        val (presenter, _) = presenter(title = "", previews = previews(gate))
        presenter.test {
            assertEquals(link, awaitItem().text.text.toString(), "no blank lines over the link")
            gate.complete(Unit)
            val state = awaitUntil { it.card != null }
            assertEquals("Track Run\n\n$link", state.text.text.toString())
            assertEquals("Track Run", state.card?.title)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun thePreviewsTitleLeavesTypedTextAlone() = runTest {
        val gate = CompletableDeferred<Unit>()
        val (presenter, _) = presenter(title = "", previews = previews(gate))
        presenter.test {
            awaitItem().text.setTextAndPlaceCursorAtEnd("Mine $link")
            gate.complete(Unit)
            assertEquals("Mine $link", awaitUntil { it.card != null }.text.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anUntitledActivityWithNoPreviewPostsItsLinkUnderTheHost() = runTest {
        val (presenter, _) = presenter(title = "")
        presenter.test {
            val state = awaitUntil { it.card != null }
            assertEquals(link, state.text.text.toString())
            assertEquals("appview.test", state.card?.title)
            assertTrue(state.canPost)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anEmptyOrTooLongTextCantBePosted() = runTest {
        val (presenter, r) = presenter()
        presenter.test {
            var state = awaitUntil { it.card != null }
            state.text.setTextAndPlaceCursorAtEnd("   ")
            state = awaitUntil { it.graphemes == 0 }
            assertFalse(state.canPost)
            state.text.setTextAndPlaceCursorAtEnd("x".repeat(301))
            state = awaitUntil { it.graphemes == 301 }
            assertTrue(state.overLimit)
            assertFalse(state.canPost)
            state.eventSink(BlueskyComposeEvent.Post)
            testScheduler.runCurrent()
            assertEquals(0, r.queuedPosts())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aDoubleTapOnPostQueuesOnePostAndCloses() = runTest {
        val (presenter, r) = presenter()
        presenter.test {
            val state = awaitUntil { it.canPost }
            state.eventSink(BlueskyComposeEvent.Post)
            state.eventSink(BlueskyComposeEvent.Post)
            val posted = assertIs<BlueskyComposeOuterEvent.Posted>(outerEvents.awaitEvent())
            assertTrue(posted.post.startsWith("at://${alice.value}/app.bsky.feed.post/"))
            assertTrue(awaitUntil { it.posting }.posting)
            assertEquals(1, r.queuedPosts())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun cancelCloses() = runTest {
        val (presenter, _) = presenter()
        presenter.test {
            awaitItem().eventSink(BlueskyComposeEvent.Cancel)
            assertEquals(BlueskyComposeOuterEvent.Closed, outerEvents.awaitEvent())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSessionWithoutThePostScopeAsksToSignInAgainAndKeepsTheText() = runTest {
        val (presenter, r) = presenter(scope = "atproto")
        presenter.test {
            val state = awaitUntil { it.card != null }
            state.text.setTextAndPlaceCursorAtEnd("Big day out $link")
            assertTrue(state.needsSignIn)
            assertFalse(state.canPost)
            assertTrue(state.signInNotice != null)
            state.eventSink(BlueskyComposeEvent.Post)
            testScheduler.runCurrent()
            assertEquals(0, r.queuedPosts())
            assertEquals("Big day out $link", state.text.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
