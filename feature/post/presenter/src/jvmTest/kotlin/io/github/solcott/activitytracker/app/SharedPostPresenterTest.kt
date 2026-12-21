package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.login.LoginScreen
import io.github.solcott.activitytracker.app.login.SignInAsk
import io.github.solcott.activitytracker.app.login.SignInAsks
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.post.PostPage
import io.github.solcott.activitytracker.app.post.PostPageEvent
import io.github.solcott.activitytracker.app.post.PostPageState
import io.github.solcott.activitytracker.app.post.SharedPostPresenter
import io.github.solcott.activitytracker.app.post.SharedPostScreen
import io.github.solcott.activitytracker.app.posts.PostEvent
import io.github.solcott.activitytracker.app.profile.SharedProfileScreen
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.data.feed.AnonymousAppView
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetPost
import io.github.solcott.uistate.LoadStatus
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** feed/signed-out-pages: a shared post's page for someone who isn't signed in. */
class SharedPostPresenterTest {
    private val uri = AtUri("at://did:plc:alice/${Nsid.FEED_POST}/3kpost")
    private val screen = SharedPostScreen(uri.value)

    /** What the AppView answers for the post: it, `NotFound`, or a failure. */
    private var answer = "found"
    private val authorized = mutableListOf<String?>()

    /** A Public post sharing alice's name proposal for a segment, liked twice. */
    private val postJson =
        """{"${'$'}type":"${Nsid.FEED_DEFS}#postView","uri":"${uri.value}","cid":"bafypost",""" +
            """"author":{"did":"did:plc:alice","handle":"alice.test","displayName":"Alice Reyes"},"text":"Why",""" +
            """"embed":{"${'$'}type":"${Nsid.FEED_DEFS}#postProposalEmbedView",""" +
            """"proposal":{"uri":"at://did:plc:alice/${Nsid.FEED_SEGMENT_NAME_PROPOSAL}/3kpost","cid":"bafyqxxx"},""" +
            """"name":"Wiggly Woods",""" +
            """"status":"open","openedAt":"2026-12-12T09:00:00Z","up":1,"down":0,""" +
            """"segment":{"uri":"at://did:plc:importer/${Nsid.FEED_SEGMENT}/osm-1","name":"Trail 214",""" +
            """"sport":"ride","distanceMeters":1200}},""" +
            """"createdAt":"2026-12-12T09:00:00Z","indexedAt":"2026-12-12T09:00:00Z","likeCount":2,"commentCount":0}"""

    private val http =
        HttpClient(
            MockEngine { request ->
                authorized += request.headers[HttpHeaders.Authorization]
                val json = headersOf(HttpHeaders.ContentType, "application/json")
                when {
                    answer == "broken" -> respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    request.url.encodedPath.endsWith(GetPost.NSID) && answer == "found" -> respond("""{"post":$postJson}""", headers = json)
                    else -> respond("""{"error":"NotFound","message":"Post not found"}""", HttpStatusCode.BadRequest, json)
                }
            },
        )

    private val appView =
        AnonymousAppView(
            http,
            AtprotoConfig(
                "http://plc.test",
                null,
                "http://appview.test",
                "did:web:appview.test",
                OAuthClientConfig.appLoopback("http://127.0.0.1/"),
            ),
        )

    private val asks =
        object : SignInAsks {
            override var ask: SignInAsk? = null
        }

    private suspend fun app.cash.turbine.ReceiveTurbine<PostPageState>.awaitPage(): PostPage =
        awaitUntil { it.content.data != null }.content.data!!

    /** The front page went over the page; Back returns to it, as the browser's Back does. */
    private suspend fun FakeNavigator.awaitAsked() {
        assertEquals(LoginScreen, awaitNextScreen())
        pop()
        awaitPop()
    }

    @Test
    fun aPublicPostShowsWithEveryActAskingToSignIn() = runTest {
        val navigator = FakeNavigator(screen)
        presenterTestOf({ SharedPostPresenter(screen, navigator, appView, asks, shareLinks = TEST_SHARE_LINKS) }) {
            val state = awaitUntil { it.content.data != null }
            val page = state.content.data!!
            val at = page.post.uri
            assertEquals("https://appview.test/profile/${at.authority}/post/${at.rkey}", page.shareLink)
            assertEquals(SignedOutViewer("Alice Reyes"), page.signedOut)
            assertNull(page.likesList)
            state.eventSink(PostPageEvent.Post(PostEvent.Like(page.post)))
            navigator.awaitAsked()
            assertEquals(SignInAsk(SignInReason.Like), asks.ask)
            state.eventSink(PostPageEvent.Post(PostEvent.Repost(page.post)))
            navigator.awaitAsked()
            assertEquals(SignInAsk(SignInReason.Repost), asks.ask)
            // The author opens their signed-out profile, asking nothing; a liker's too.
            state.eventSink(PostPageEvent.Post(PostEvent.OpenAuthor(page.post)))
            assertEquals(SharedProfileScreen("did:plc:alice"), navigator.awaitNextScreen())
            navigator.pop()
            navigator.awaitPop()
            state.eventSink(PostPageEvent.OpenProfile(Did("did:plc:bob")))
            assertEquals(SharedProfileScreen("did:plc:bob"), navigator.awaitNextScreen())
            navigator.pop()
            navigator.awaitPop()
            state.eventSink(PostPageEvent.OpenComments(focus = true))
            navigator.awaitAsked()
            assertEquals(SignInAsk(SignInReason.Comment), asks.ask)
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(authorized.all { it == null }, "a request carried Authorization")
    }

    @Test
    fun aPostNotServedSignedOutOpensTheFrontPage() = runTest {
        answer = "missing"
        val navigator = FakeNavigator(screen)
        presenterTestOf({ SharedPostPresenter(screen, navigator, appView, asks, shareLinks = TEST_SHARE_LINKS) }) {
            assertEquals(LoginScreen, navigator.awaitResetRoot().newRoot)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailureShowsRetryNotSignIn() = runTest {
        answer = "broken"
        val navigator = FakeNavigator(screen)
        presenterTestOf({ SharedPostPresenter(screen, navigator, appView, asks, shareLinks = TEST_SHARE_LINKS) }) {
            val failed = awaitUntil { it.content.status is LoadStatus.Failed }
            answer = "found"
            failed.eventSink(PostPageEvent.Retry)
            awaitPage()
            navigator.assertResetRootIsEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
