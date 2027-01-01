package io.github.solcott.activitytracker.app.host

import androidx.compose.runtime.Composable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.presenter.presenterOf
import io.github.solcott.activitytracker.app.MapViewport
import io.github.solcott.activitytracker.app.SessionTestFixture
import io.github.solcott.activitytracker.app.browse.MapBrowseEvent
import io.github.solcott.activitytracker.app.explore.ExploreEvent
import io.github.solcott.activitytracker.app.explore.ExplorePresenter
import io.github.solcott.activitytracker.app.explore.ExploreScreen
import io.github.solcott.activitytracker.app.explore.ExploreState
import io.github.solcott.activitytracker.app.fixtures.fakeSegment
import io.github.solcott.activitytracker.app.nav.TopLevelDestination
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.atproto.crypto.DpopKey
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.data.activity.WeekSummary
import io.github.solcott.activitytracker.data.amenities.AmenityRepository
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.inbox.InboxCounts
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.SearchSegments
import io.github.solcott.activitytracker.lexicon.app.SearchSites
import io.github.solcott.activitytracker.location.FakeLocationTracker
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.TrackerPlaceLocator
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest

/**
 * The real Explore presenter, over the shared session fixture, run by the presenter host as the Explore tab's root (dev/presenter-host,
 * places/explore), as the native tab runs it. What it opens goes on that tab.
 */
class ExploreThroughHostTest {
    @Test
    fun exploreRunsAsItsTabsRootAndOpensOnThatTab() = runTest {
        val fixture = SessionTestFixture()
        val repos = fixture.repos()
        val clients = signedInTestSession(places).clients
        val tracker = FakeLocationTracker()
        val host =
            sessionHostOf(
                session = sessionFor(fixture),
                factories =
                    setOf(
                        Presenter.Factory { screen, navigator, _ ->
                            when (screen) {
                                ExploreScreen ->
                                    presenterOf {
                                        ExplorePresenter(
                                            navigator,
                                            SegmentRepository(clients),
                                            SiteRepository(clients),
                                            repos.feed,
                                            TrackerPlaceLocator(tracker),
                                            repos.units,
                                            AmenityRepository(clients),
                                            kotlin.time.Clock.System,
                                        )
                                    }
                                else -> IdlePresenter
                            }
                        },
                    ),
                subFactories = emptySet(),
                steps = OpenSteps,
            )
        backgroundScope.launch { host.run(HostClock.Immediate) }
        host.select(TopLevelDestination.Explore)
        val explore = host.stack(TopLevelDestination.Explore)
        val root = explore.records.value.single()
        assertEquals(ExploreScreen, root.screen)
        assertEquals("ExploreScreen", root.screenName)
        val states = root.state.filterIsInstance<ExploreState>()

        val browse = states.first().browse
        browse.eventSink(
            MapBrowseEvent.ViewportChanged(
                MapViewport.ofDegrees(south = 40.6, west = -111.8, north = 40.7, east = -111.7, centerLat = 40.65, centerLng = -111.75),
            ),
        )
        val listed = states.first { it.areaPlaces.isNotEmpty() }
        listed.eventSink(ExploreEvent.Open(ridge.uri))
        explore.records.first { it.size == 2 }
        assertEquals(SegmentScreen(ridge.uri.value), explore.records.value.last().screen)
    }

    /** The one place the AppView holds. */
    private val ridge =
        fakeSegment("ridge").let {
            it.copy(
                record = it.record.copy(line = SegmentGeometry.encodePolyline(listOf(GeoPoint(40.65, -111.75), GeoPoint(40.66, -111.75)))),
            )
        }

    /** An AppView with [ridge] and nothing else. */
    private val places =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                when (request.url.encodedPath.removePrefix("/xrpc/")) {
                    "com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)
                    Nsid.FEED_SEARCH_SEGMENTS ->
                        respond(
                            AtJson.encodeToString(SearchSegments.Output.serializer(), SearchSegments.Output(listOf(ridge))),
                            headers = json,
                        )
                    Nsid.FEED_SEARCH_SITES ->
                        respond(AtJson.encodeToString(SearchSites.Output.serializer(), SearchSites.Output(emptyList())), headers = json)
                    else -> respond("", HttpStatusCode.NotFound)
                }
            },
        ) {
            expectSuccess = false
        }

    private object IdleState : CircuitUiState

    private object IdlePresenter : Presenter<IdleState> {
        @Composable override fun present(): IdleState = IdleState
    }

    private object OpenSteps : SessionSteps {
        override val leaving: Flow<Boolean> = flowOf(false)
        override val left = MutableStateFlow(false)

        override suspend fun resolveSpacesSupport() = Unit

        override val units = MutableStateFlow(UnitSystem.Metric)

        override suspend fun refreshUnits() = Unit

        override val week = MutableStateFlow<WeekSummary?>(null)

        override suspend fun runWeek() = Unit

        override val ownAvatar = MutableStateFlow<String?>(null)

        override suspend fun runAvatar() = Unit

        override suspend fun runCommentDeletes(foreground: Flow<Boolean>) = Unit

        override val inbox = MutableStateFlow(InboxCounts())

        override suspend fun runInbox(foreground: Flow<Boolean>) = Unit

        override suspend fun checkStillHere() = Unit

        override suspend fun runWork() = awaitCancellation()
    }

    private fun sessionFor(fixture: SessionTestFixture): OAuthSession =
        OAuthSession(
            did = fixture.did,
            handle = Handle("alice.test"),
            pdsUrl = "https://pds.test",
            issuer = "https://pds.test",
            tokenEndpoint = "https://pds.test/oauth/token",
            accessToken = "token",
            refreshToken = null,
            expiresAt = null,
            scope = "atproto",
            dpopKey = DpopKey.Serialized(privateKeyDer = "", publicKeyRaw = ""),
        )
}
