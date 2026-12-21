package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.activitylist.ActivityListEvent
import io.github.solcott.activitytracker.app.detail.SharedActivityScreen
import io.github.solcott.activitytracker.app.login.LoginScreen
import io.github.solcott.activitytracker.app.login.SignInAsk
import io.github.solcott.activitytracker.app.login.SignInAsks
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.profile.ProfileEvent
import io.github.solcott.activitytracker.app.profile.ProfileTab
import io.github.solcott.activitytracker.app.profile.SharedProfilePresenter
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
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetAuthorPosts
import io.github.solcott.activitytracker.lexicon.app.GetProfile
import io.github.solcott.activitytracker.lexicon.app.ProfileView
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
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/** profile/signed-out-profile: a shared profile for someone who isn't signed in. */
class SharedProfilePresenterTest {
    private val alice = Did("did:plc:alice")
    private val screen = SharedProfileScreen("alice.test")

    /** What the AppView answers for the profile: it, the account not served, or a failure. */
    private var answer = "found"
    private val authorized = mutableListOf<String?>()
    private val asked = mutableListOf<String>()

    private val profile = ProfileView(did = alice, handle = Handle("alice.test"), displayName = "Alice Reyes")

    private val ride =
        ActivityView(
            uri = AtUri.of(alice, Nsid.FEED_ACTIVITY, "3kride"),
            cid = Cid("bafyride"),
            author = ProfileViewBasic(did = alice, handle = Handle("alice.test"), displayName = "Alice Reyes"),
            record =
                ActivityRecord(
                    "ride",
                    startedAt = Instant.parse("2026-12-12T08:00:00Z"),
                    elapsedTime = 3600,
                    createdAt = Instant.parse("2026-12-12T09:00:00Z"),
                ),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Instant.parse("2026-12-12T09:00:00Z"),
        )

    private val http =
        HttpClient(
            MockEngine { request ->
                authorized += request.headers[HttpHeaders.Authorization]
                val path = request.url.encodedPath
                asked += path.substringAfterLast('/')
                val json = headersOf(HttpHeaders.ContentType, "application/json")
                when {
                    answer == "broken" -> respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    answer == "hidden" -> respond("""{"error":"ProfileNotFound","message":"no"}""", HttpStatusCode.BadRequest, json)
                    path.endsWith(GetProfile.NSID) -> respond(AtJson.encodeToString(ProfileView.serializer(), profile), headers = json)
                    path.endsWith(GetAuthorActivities.NSID) ->
                        respond(
                            AtJson.encodeToString(GetAuthorActivities.Output.serializer(), GetAuthorActivities.Output(listOf(ride))),
                            headers = json,
                        )
                    path.endsWith(GetAuthorPosts.NSID) ->
                        respond(
                            AtJson.encodeToString(GetAuthorPosts.Output.serializer(), GetAuthorPosts.Output(emptyList())),
                            headers = json,
                        )
                    else -> respond("""{"error":"NotFound","message":"no"}""", HttpStatusCode.BadRequest, json)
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

    /** The front page went over the page; Back returns to it, as the browser's Back does. */
    private suspend fun FakeNavigator.awaitAsked() {
        assertEquals(LoginScreen, awaitNextScreen())
        pop()
        awaitPop()
    }

    @Test
    fun theProfileShowsItsPublicActivitiesAndFollowAsksWithItsName() = runTest {
        val navigator = FakeNavigator(screen)
        presenterTestOf({ SharedProfilePresenter(screen, navigator, appView, asks, shareLinks = TEST_SHARE_LINKS) }) {
            val state = awaitUntil { it.profile != null && it.activityList.isNotEmpty() }
            assertEquals(SignedOutViewer("Alice Reyes"), state.signedOut)
            assertEquals("https://appview.test/profile/${alice.value}", state.shareLink)
            assertEquals(listOf(ProfileTab.Activities, ProfileTab.Posts), state.tabs.map { it.tab })
            state.eventSink(ProfileEvent.ToggleFollow)
            navigator.awaitAsked()
            assertEquals(SignInAsk(SignInReason.Follow("Alice Reyes")), asks.ask)
            // The card opens the activity's signed-out page; its like asks.
            state.eventSink(ProfileEvent.Activity(ActivityListEvent.Open(ride)))
            assertEquals(SharedActivityScreen(ride.uri.value), navigator.awaitNextScreen())
            navigator.pop()
            navigator.awaitPop()
            state.eventSink(ProfileEvent.Activity(ActivityListEvent.ToggleLike(ride)))
            navigator.awaitAsked()
            assertEquals(SignInAsk(SignInReason.Like), asks.ask)
            // Posts load once chosen.
            state.eventSink(ProfileEvent.SelectTab(ProfileTab.Posts))
            awaitUntil { it.tab == ProfileTab.Posts && it.posts.items.isEmpty() && GetAuthorPosts.NSID in asked }
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(authorized.all { it == null }, "a request carried Authorization")
    }

    @Test
    fun aProfileNotServedSignedOutOpensTheFrontPage() = runTest {
        answer = "hidden"
        val navigator = FakeNavigator(screen)
        presenterTestOf({ SharedProfilePresenter(screen, navigator, appView, asks, shareLinks = TEST_SHARE_LINKS) }) {
            assertEquals(LoginScreen, navigator.awaitResetRoot().newRoot)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailureShowsRetryNotSignIn() = runTest {
        answer = "broken"
        val navigator = FakeNavigator(screen)
        presenterTestOf({ SharedProfilePresenter(screen, navigator, appView, asks, shareLinks = TEST_SHARE_LINKS) }) {
            val failed = awaitUntil { it.content.status is LoadStatus.Failed }
            answer = "found"
            failed.eventSink(ProfileEvent.Retry)
            awaitUntil { it.profile != null }
            navigator.assertResetRootIsEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
