package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.detail.ActivityDetailEvent
import io.github.solcott.activitytracker.app.detail.ActivityDetailPage
import io.github.solcott.activitytracker.app.detail.ActivityDetailState
import io.github.solcott.activitytracker.app.detail.SharedActivityPresenter
import io.github.solcott.activitytracker.app.detail.SharedActivityScreen
import io.github.solcott.activitytracker.app.login.LoginScreen
import io.github.solcott.activitytracker.app.login.SignInAsk
import io.github.solcott.activitytracker.app.login.SignInAsks
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.profile.SharedProfileScreen
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.data.feed.AnonymousAppView
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.uistate.LoadStatus
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/** feed/signed-out-pages: a shared activity's page for someone who isn't signed in. */
class SharedActivityPresenterTest {
    private val alice = Did("did:plc:alice")
    private val uri = AtUri.of(alice, Nsid.FEED_ACTIVITY, "3kride")
    private val screen = SharedActivityScreen(uri.value)

    /** What the AppView answers for the activity: it, `NotFound`, or a failure. */
    private var answer = "found"
    private val authorized = mutableListOf<String?>()

    private val view =
        ActivityView(
            uri = uri,
            cid = Cid("bafyride"),
            author = ProfileViewBasic(did = alice, handle = Handle("alice.test"), displayName = "Alice Reyes"),
            record =
                ActivityRecord(
                    "ride",
                    startedAt = Instant.parse("2026-12-12T08:00:00Z"),
                    elapsedTime = 3600,
                    createdAt = Instant.parse("2026-12-12T09:00:00Z"),
                    distance = 30_000,
                ),
            likeCount = 3,
            commentCount = 0,
            indexedAt = Instant.parse("2026-12-12T09:00:00Z"),
        )

    private val http =
        HttpClient(
            MockEngine { request ->
                authorized += request.headers[HttpHeaders.Authorization]
                val json = headersOf(HttpHeaders.ContentType, "application/json")
                val notFound = """{"error":"NotFound","message":"Activity not found"}"""
                when {
                    answer == "broken" -> respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    request.url.encodedPath.endsWith(GetActivity.NSID) && answer == "found" ->
                        respond(AtJson.encodeToString(GetActivity.Output.serializer(), GetActivity.Output(view)), headers = json)
                    else -> respond(notFound, HttpStatusCode.BadRequest, json)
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

    private suspend fun app.cash.turbine.ReceiveTurbine<ActivityDetailState>.awaitPage(): ActivityDetailPage =
        awaitUntil { it.content.data != null }.content.data!!

    /** The front page went over the page; Back returns to it, as the browser's Back does. */
    private suspend fun FakeNavigator.awaitAsked() {
        assertEquals(LoginScreen, awaitNextScreen())
        pop()
        awaitPop()
    }

    @Test
    fun aPublicRideShowsWithoutAnythingOfASession() = runTest {
        presenterTestOf({ SharedActivityPresenter(screen, FakeNavigator(screen), appView, asks, shareLinks = TEST_SHARE_LINKS) }) {
            val page = awaitPage()
            assertEquals(uri, page.activity.uri)
            // Signed-out pages share too (ui/share-link): the canonical link on the AppView's host.
            val at = page.activity.uri
            assertEquals("https://appview.test/profile/${at.authority}/activity/${at.rkey}", page.shareLink)
            assertEquals(SignedOutViewer("Alice Reyes"), page.signedOut)
            assertEquals(SignedOutViewer.NO_ONE, page.viewerDid)
            assertFalse(page.isOwn)
            assertNull(page.manage)
            assertNull(page.likesList)
            assertNull(page.export)
            assertTrue(page.segments.isEmpty())
            assertTrue(page.partners.isEmpty())
            assertFalse(page.reporting.available)
            assertFalse(page.canAddPeople)
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(authorized.all { it == null }, "a request carried Authorization")
    }

    @Test
    fun everyActAsksToSignInWithWhy() = runTest {
        val navigator = FakeNavigator(screen)
        presenterTestOf({ SharedActivityPresenter(screen, navigator, appView, asks, shareLinks = TEST_SHARE_LINKS) }) {
            val page = awaitPage()
            page.eventSink(ActivityDetailEvent.ToggleLike)
            navigator.awaitAsked()
            assertEquals(SignInAsk(SignInReason.Like), asks.ask)
            // The author and anyone the page lists open their signed-out profiles, asking nothing.
            page.eventSink(ActivityDetailEvent.OpenAuthor)
            assertEquals(SharedProfileScreen(page.activity.author.did.value), navigator.awaitNextScreen())
            navigator.pop()
            navigator.awaitPop()
            page.eventSink(ActivityDetailEvent.OpenProfile(Did("did:plc:bob")))
            assertEquals(SharedProfileScreen("did:plc:bob"), navigator.awaitNextScreen())
            navigator.pop()
            navigator.awaitPop()
            page.eventSink(ActivityDetailEvent.OpenComments(focus = true))
            navigator.awaitAsked()
            assertEquals(SignInAsk(SignInReason.Comment), asks.ask)
            page.eventSink(ActivityDetailEvent.OpenMap)
            navigator.awaitAsked()
            assertEquals(SignInAsk(SignInReason.Open), asks.ask)
            page.eventSink(ActivityDetailEvent.AskSignIn(SignInReason.MoreFrom("Alice Reyes"), createAccount = true))
            navigator.awaitAsked()
            assertEquals(SignInAsk(SignInReason.MoreFrom("Alice Reyes"), createAccount = true), asks.ask)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anActivityNotServedSignedOutOpensTheFrontPage() = runTest {
        answer = "missing"
        asks.ask = SignInAsk(SignInReason.Like)
        val navigator = FakeNavigator(screen)
        presenterTestOf({ SharedActivityPresenter(screen, navigator, appView, asks, shareLinks = TEST_SHARE_LINKS) }) {
            assertEquals(LoginScreen, navigator.awaitResetRoot().newRoot)
            // The front page names the link alone, as for any link waiting for sign-in.
            assertNull(asks.ask)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailureShowsRetryNotSignIn() = runTest {
        answer = "broken"
        val navigator = FakeNavigator(screen)
        presenterTestOf({ SharedActivityPresenter(screen, navigator, appView, asks, shareLinks = TEST_SHARE_LINKS) }) {
            val failed = awaitUntil { it.content.status is LoadStatus.Failed }
            answer = "found"
            failed.eventSink(ActivityDetailEvent.Retry)
            awaitPage()
            navigator.assertResetRootIsEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
