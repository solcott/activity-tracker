package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.login.LoginScreen
import io.github.solcott.activitytracker.app.login.SignInAsk
import io.github.solcott.activitytracker.app.login.SignInAsks
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.segment.PathEvent
import io.github.solcott.activitytracker.app.segment.ReportEvent
import io.github.solcott.activitytracker.app.segment.SegmentEvent
import io.github.solcott.activitytracker.app.segment.SharedPathPresenter
import io.github.solcott.activitytracker.app.segment.SharedPathScreen
import io.github.solcott.activitytracker.app.segment.SharedSegmentPresenter
import io.github.solcott.activitytracker.app.segment.SharedSegmentScreen
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.data.feed.AnonymousAppView
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetPaths
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetSegmentMayors
import io.github.solcott.activitytracker.lexicon.app.LeaderboardEntry
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.SegmentViewBasic
import io.github.solcott.uistate.LoadStatus
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** segments/signed-out-segment-pages: a segment and a trail shared with someone who isn't signed in. */
class SharedSegmentPresenterTest {
    private val bob = ProfileViewBasic(did = Did("did:plc:bob"), handle = Handle("bob.test"), displayName = "Bob")
    private val segmentUri = AtUri.of(bob.did, Nsid.FEED_SEGMENT, "3ksegment1")
    private val pathUri = AtUri.of(bob.did, Nsid.FEED_PATH, "3kpath1")

    /** What the AppView answers: the pages, the place not served, or a failure. */
    private var answer = "found"
    private val authorized = mutableListOf<String?>()
    private val asked = mutableListOf<String>()

    private val segment =
        SegmentView(
            uri = segmentUri,
            cid = Cid("bafysegment"),
            creator = bob,
            record =
                SegmentRecord(
                    name = "Ridge Trail",
                    sport = SegmentSportGroup.RIDE,
                    line = "_p~iF~ps|U_ulLnnqC",
                    source = SegmentSource.ATHLETE,
                    license = "CC0-1.0",
                    createdAt = Instant.parse("2026-01-01T00:00:00Z"),
                ),
            distanceMeters = 1_000,
            status = SegmentStatus.ACTIVE,
            paths = listOf(pathUri),
        )

    private val path =
        PathView(
            uri = pathUri,
            cid = Cid("bafypath"),
            kind = "trail",
            name = "Ridge Loop",
            lines = listOf("_p~iF~ps|U_ulLnnqC"),
            lengthMeters = 1_000,
            source = SegmentSource.ATHLETE,
            license = "CC0-1.0",
            groupCount = 1,
        )

    private val leader =
        LeaderboardEntry(
            1,
            athlete = bob,
            effort =
                EffortView(
                    SegmentViewBasic(segmentUri, name = "Ridge Trail", sport = SegmentSportGroup.RIDE, distanceMeters = 1_000),
                    activity = AtUri.of(bob.did, Nsid.FEED_ACTIVITY, "3kride"),
                    startOffset = 0,
                    elapsed = 252,
                    startedOn = "2026-05-31",
                ),
        )

    private val http =
        HttpClient(
            MockEngine { request ->
                authorized += request.headers[HttpHeaders.Authorization]
                val method = request.url.encodedPath.substringAfterLast('/')
                asked += method
                val json = headersOf(HttpHeaders.ContentType, "application/json")
                fun <T> ok(serializer: kotlinx.serialization.KSerializer<T>, value: T) =
                    respond(AtJson.encodeToString(serializer, value), headers = json)
                when {
                    answer == "broken" -> respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    answer == "hidden" -> respond("""{"error":"NotFound","message":"no"}""", HttpStatusCode.BadRequest, json)
                    method == GetSegment.NSID -> ok(GetSegment.Output.serializer(), GetSegment.Output(segment))
                    method == GetSegmentLeaderboard.NSID ->
                        ok(GetSegmentLeaderboard.Output.serializer(), GetSegmentLeaderboard.Output(listOf(leader)))
                    method == GetPaths.NSID -> ok(GetPaths.Output.serializer(), GetPaths.Output(listOf(path)))
                    method == GetPath.NSID -> ok(GetPath.Output.serializer(), GetPath.Output(path, segments = listOf(segment)))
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

    /** Runs [test] on a device set to [locale]. */
    private fun inRegion(locale: Locale, test: suspend TestScope.() -> Unit) {
        val before = Locale.getDefault()
        Locale.setDefault(locale)
        try {
            runTest { test() }
        } finally {
            Locale.setDefault(before)
        }
    }

    private val segmentScreen = SharedSegmentScreen(segmentUri.value)
    private val pathScreen = SharedPathScreen(pathUri.value)

    @Test
    fun theSegmentShowsItsLeaderAndTrailsWithNoMayorOrViewer() = runTest {
        val navigator = FakeNavigator(segmentScreen)
        presenterTestOf({
            SharedSegmentPresenter(segmentScreen, navigator, appView, asks, shareLinks = TEST_SHARE_LINKS, clock = Clock.System)
        }) {
            val state = awaitUntil { it.leaderboard?.leader != null && it.trails.isNotEmpty() }
            assertEquals(SignedOutViewer("Ridge Trail"), state.signedOut)
            assertEquals("https://appview.test/segment/did:plc:bob/3ksegment1", state.shareLink)
            assertNull(state.leaderboard?.viewer)
            assertTrue(state.showsBoards)
            assertFalse(state.showsMayor)
            assertFalse(state.showsEfforts)
            assertEquals("Ridge Loop", state.trails.single().name)
            // The trail opens signed out; the leaderboard asks.
            state.eventSink(SegmentEvent.OpenTrail(pathUri))
            assertEquals(SharedPathScreen(pathUri.value), navigator.awaitNextScreen())
            navigator.pop()
            navigator.awaitPop()
            state.eventSink(SegmentEvent.OpenLeaderboard)
            navigator.awaitAsked()
            assertEquals(SignInAsk(SignInReason.Leaderboard), asks.ask)
            // Report conditions shows, alone, and asks to sign in.
            val card = assertNotNull(state.reports.card)
            assertTrue(card.offersReport)
            assertFalse(card.offersAddPhotos)
            state.reports.eventSink(ReportEvent.Open)
            navigator.awaitAsked()
            assertEquals(SignInAsk(SignInReason.ReportConditions), asks.ask)
            cancelAndIgnoreRemainingEvents()
        }
        assertFalse(GetSegmentMayors.NSID in asked, "the Mayors board was asked for")
        assertTrue(authorized.all { it == null }, "a request carried Authorization")
    }

    @Test
    fun aSegmentNotServedSignedOutOpensTheFrontPage() = runTest {
        answer = "hidden"
        val navigator = FakeNavigator(segmentScreen)
        presenterTestOf({
            SharedSegmentPresenter(segmentScreen, navigator, appView, asks, shareLinks = TEST_SHARE_LINKS, clock = Clock.System)
        }) {
            assertEquals(LoginScreen, navigator.awaitResetRoot().newRoot)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSegmentFailureShowsRetryNotSignIn() = runTest {
        answer = "broken"
        val navigator = FakeNavigator(segmentScreen)
        presenterTestOf({
            SharedSegmentPresenter(segmentScreen, navigator, appView, asks, shareLinks = TEST_SHARE_LINKS, clock = Clock.System)
        }) {
            val failed = awaitUntil { it.content.status is LoadStatus.Failed }
            answer = "found"
            failed.eventSink(SegmentEvent.Retry)
            awaitUntil { it.segment != null }
            navigator.assertResetRootIsEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theTrailListsItsSegmentsWithNoViewerAndRowsOpenThemSignedOut() =
        inRegion(Locale.US) {
            val navigator = FakeNavigator(pathScreen)
            presenterTestOf({
                SharedPathPresenter(pathScreen, navigator, appView, asks, shareLinks = TEST_SHARE_LINKS, clock = Clock.System)
            }) {
                val state = awaitUntil { it.content.data.path != null }
                assertEquals(SignedOutViewer("Ridge Loop"), state.signedOut)
                assertEquals(UnitSystem.Imperial, state.units, "the device region's units")
                assertFalse(state.showsOwnPlace)
                assertEquals("https://appview.test/trail/did:plc:bob/3kpath1", state.shareLink)
                state.eventSink(PathEvent.Open(segmentUri))
                assertEquals(SharedSegmentScreen(segmentUri.value), navigator.awaitNextScreen())
                navigator.pop()
                navigator.awaitPop()
                state.eventSink(PathEvent.OpenPhoto(0))
                navigator.awaitAsked()
                assertEquals(SignInAsk(SignInReason.Open), asks.ask)
                cancelAndIgnoreRemainingEvents()
            }
            assertTrue(authorized.all { it == null }, "a request carried Authorization")
        }

    @Test
    fun aTrailNotServedSignedOutOpensTheFrontPage() = runTest {
        answer = "hidden"
        val navigator = FakeNavigator(pathScreen)
        presenterTestOf({
            SharedPathPresenter(pathScreen, navigator, appView, asks, shareLinks = TEST_SHARE_LINKS, clock = Clock.System)
        }) {
            assertEquals(LoginScreen, navigator.awaitResetRoot().newRoot)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
