package io.github.solcott.activitytracker.app

import co.touchlab.kermit.Logger
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.club.ClubEvent
import io.github.solcott.activitytracker.app.club.ClubInvitesPresenter
import io.github.solcott.activitytracker.app.club.ClubInvitesScreen
import io.github.solcott.activitytracker.app.club.ClubPresenter
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.club.ClubSearchEvent
import io.github.solcott.activitytracker.app.club.ClubSearchPresenter
import io.github.solcott.activitytracker.app.club.ClubSearchScreen
import io.github.solcott.activitytracker.app.club.ClubsHomeEvent
import io.github.solcott.activitytracker.app.club.ClubsHomePresenter
import io.github.solcott.activitytracker.app.club.ClubsHomeScreen
import io.github.solcott.activitytracker.app.club.CreateClubEvent
import io.github.solcott.activitytracker.app.club.CreateClubPresenter
import io.github.solcott.activitytracker.app.club.CreateClubScreen
import io.github.solcott.activitytracker.app.club.HomeMode
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.GroupSessions
import io.github.solcott.activitytracker.data.clubs.testClubSessions
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feed.LocalLikes
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubMemberListVisibility
import io.github.solcott.activitytracker.lexicon.app.ClubRuleView
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.GetClub
import io.github.solcott.activitytracker.lexicon.app.GetClubs
import io.github.solcott.activitytracker.lexicon.app.SearchClubs
import io.github.solcott.activitytracker.lexicon.app.SearchPlaces
import io.github.solcott.uistate.errorOrNull
import io.github.solcott.uistate.hasLoaded
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest

/** The Clubs tab and a club's page, loaded from the AppView (clubs/club-page). */
class ClubPresenterTest {
    private var failing = false

    /** Whether the AppView has a geocoder; without one `searchPlaces` answers `PlaceSearchUnavailable`. */
    private var geocoder = true
    private val http =
        HttpClient(
            MockEngine { request ->
                val path = request.url.encodedPath
                if (request.url.host == "appview.test") queries += "$path?${request.url.encodedQuery}"
                if ("sports=run" in request.url.encodedQuery) searchedRun.complete(Unit)
                when {
                    failing -> respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    path.endsWith(GetClubs.method.nsid) ->
                        respond(
                            AtJson.encodeToString(GetClubs.Output.serializer(), GetClubs.Output(listOf(fakeClub()))),
                            HttpStatusCode.OK,
                            json,
                        )
                    path.endsWith(GetClub.method.nsid) ->
                        respond(AtJson.encodeToString(GetClub.Output.serializer(), GetClub.Output(fakeClubView())), HttpStatusCode.OK, json)
                    path.endsWith(SearchClubs.method.nsid) ->
                        respond(
                            AtJson.encodeToString(SearchClubs.Output.serializer(), SearchClubs.Output(listOf(fakeClub()))),
                            HttpStatusCode.OK,
                            json,
                        )
                    request.url.host == "host.test" && path.endsWith("describeServer") ->
                        respond("""{"did":"did:web:host.test","availableUserDomains":[".clubs.test"]}""", HttpStatusCode.OK, json)
                    request.url.host == "host.test" ->
                        respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    path.endsWith(SearchPlaces.method.nsid) && !geocoder ->
                        respond("""{"error":"${SearchPlaces.UNAVAILABLE}"}""", HttpStatusCode.ServiceUnavailable, json)
                    path.endsWith(SearchPlaces.method.nsid) ->
                        respond(
                            """{"attribution":"© OpenStreetMap contributors",""" +
                                """"places":[{"name":"Draper, Utah","lat":405246000,"lng":-1118638000}]}""",
                            HttpStatusCode.OK,
                            json,
                        )
                    path.endsWith("com.atproto.space.listWriters") -> respond("""{"repos":[]}""", HttpStatusCode.OK, json)
                    path.endsWith("getServiceAuth") -> respond("""{"token":"a.b.c"}""", HttpStatusCode.OK, json)
                    else -> respond("{}", HttpStatusCode.OK, json)
                }
            },
        ) {
            expectSuccess = false
        }

    private lateinit var feed: FeedRepository

    /** Every AppView query's path and query string, in order. */
    private val queries = CopyOnWriteArrayList<String>()

    /** Completes once a search for runs reaches the AppView. */
    private val searchedRun = CompletableDeferred<Unit>()

    private suspend fun clubs(): ClubRepository {
        val test = signedInTestSession(http)
        feed = FeedRepository(test.db, test.clients, LocalLikes(), Logger)
        val config =
            AtprotoConfig(
                "http://plc.test",
                null,
                "http://appview.test",
                "did:web:appview.test",
                OAuthClientConfig.loopback("http://127.0.0.1/"),
                groupHostUrl = "http://host.test",
            )
        val identity = IdentityResolver(http, config)
        val oauth = OAuthClient(http, identity, config.oauth)
        val sessions = GroupSessions(test.manager.restore()!!, testClubSessions(test.db), oauth, http, Clock.System, Logger)
        return ClubRepository(test.clients, sessions, oauth, identity, http, test.db, Clock.System, config)
    }

    @Test
    fun theTabListsTheAthletesClubsAndOpensOne() = runTest {
        val repository = clubs()
        val navigator = FakeNavigator(ClubsHomeScreen)
        presenterTestOf({ ClubsHomePresenter(navigator, repository, feed) }) {
            val loaded = awaitUntil { it.clubs.isNotEmpty() }
            assertEquals(listOf("Lone Peak Riders"), loaded.clubs.map { it.displayName })
            loaded.eventSink(ClubsHomeEvent.Open(loaded.clubs.single().did.value))
            assertEquals(ClubScreen("did:plc:lonepeak"), navigator.awaitNextScreen())
        }
    }

    @Test
    fun theTabOpensSearchCreateAndInvites() = runTest {
        val repository = clubs()
        val navigator = FakeNavigator(ClubsHomeScreen)
        presenterTestOf({ ClubsHomePresenter(navigator, repository, feed) }) {
            val loaded = awaitUntil { it.clubs.isNotEmpty() }
            assertFalse(loaded.isNew)
            assertNull(loaded.invitesText, "no invites row with an empty inbox")
            loaded.eventSink(ClubsHomeEvent.Search)
            assertEquals(ClubSearchScreen, navigator.awaitNextScreen())
            loaded.eventSink(ClubsHomeEvent.Create)
            assertEquals(CreateClubScreen, navigator.awaitNextScreen())
            loaded.eventSink(ClubsHomeEvent.OpenInvites)
            assertEquals(ClubInvitesScreen, navigator.awaitNextScreen())
        }
    }

    @Test
    fun searchRunsForANameAndASportAndOpensAClub() = runTest {
        val repository = clubs()
        val navigator = FakeNavigator(ClubSearchScreen)
        presenterTestOf({ ClubSearchPresenter(navigator, repository, feed) }) {
            val blank = awaitItem()
            assertFalse(blank.searching)
            assertFalse(blank.offersNearMe, "no mapped activity, so no Near me")
            blank.query.edit { append("peak") }
            val found = awaitUntil { it.results.items.isNotEmpty() }
            assertTrue(queries.any { SearchClubs.method.nsid in it && "q=peak" in it }, queries.toString())
            found.eventSink(ClubSearchEvent.SportChosen("run"))
            awaitUntil { it.sport == "run" }
            searchedRun.await()
            found.eventSink(ClubSearchEvent.Open(found.results.items.single().did.value))
            assertEquals(ClubScreen("did:plc:lonepeak"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anEmptyInboxHasNoInvites() = runTest {
        val repository = clubs()
        presenterTestOf({ ClubInvitesPresenter(FakeNavigator(ClubInvitesScreen), repository) }) {
            val loaded = awaitUntil { it.content.hasLoaded }
            assertTrue(loaded.invites.isEmpty())
        }
    }

    @Test
    fun createWaitsForANameAndASportAndTheHandleFollowsTheName() = runTest {
        val repository = clubs()
        presenterTestOf({ CreateClubPresenter(FakeNavigator(CreateClubScreen), repository) }) {
            val blank = awaitUntil { it.domain != null }
            assertEquals(".clubs.test", blank.domain)
            assertFalse(blank.canCreate)
            blank.name.edit { append("Lone Peak Riders") }
            val named = awaitUntil { it.handle.text.toString() == "lone-peak-riders" }
            assertFalse(named.canCreate, "no sport yet")
            named.eventSink(CreateClubEvent.ToggleSport("ride"))
            val ready = awaitUntil { it.sports.isNotEmpty() }
            assertTrue(ready.canCreate)
            assertEquals("lone-peak-riders.clubs.test", ready.fullHandle)
            // An edited handle stops following the name.
            ready.handle.edit { replace(0, length, "lpr") }
            ready.name.edit { append(" Club") }
            awaitUntil { it.name.text.endsWith("Club") }
            assertEquals("lpr", ready.handle.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedCreateKeepsEverythingAndSaysSo() = runTest {
        val repository = clubs()
        presenterTestOf({ CreateClubPresenter(FakeNavigator(CreateClubScreen), repository) }) {
            val blank = awaitUntil { it.domain != null }
            blank.name.edit { append("Lone Peak Riders") }
            blank.eventSink(CreateClubEvent.ToggleSport("ride"))
            val ready = awaitUntil { it.canCreate }
            ready.eventSink(CreateClubEvent.Create)
            val failed = awaitUntil { it.error != null }
            assertEquals(UiError.Kind.CreateClub, failed.error?.kind)
            assertEquals("Lone Peak Riders", failed.name.text.toString())
            assertEquals(listOf("ride"), failed.sports)
            assertTrue(failed.canCreate, "a retry is offered")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSearchedPlaceBecomesTheHome() = runTest {
        val repository = clubs()
        presenterTestOf({ CreateClubPresenter(FakeNavigator(CreateClubScreen), repository) }) {
            val blank = awaitItem()
            blank.placeQuery.edit { append("draper") }
            val found = awaitUntil { it.places.isNotEmpty() }
            assertEquals("© OpenStreetMap contributors", found.placeAttribution)
            found.eventSink(CreateClubEvent.PlaceChosen(0))
            assertEquals("Draper, Utah", awaitUntil { it.home != null }.home?.name)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun withNoGeocoderTheHomeIsPinned() = runTest {
        geocoder = false
        val repository = clubs()
        presenterTestOf({ CreateClubPresenter(FakeNavigator(CreateClubScreen), repository) }) {
            val blank = awaitItem()
            blank.placeQuery.edit { append("draper") }
            val pinOnly = awaitUntil { it.placeSearchUnavailable }
            assertEquals(HomeMode.Pin, pinOnly.homeMode)
            assertNull(pinOnly.error, "an unavailable search isn't a failure")
            pinOnly.eventSink(CreateClubEvent.PinMoved(405_212_345, -1_118_654_321))
            pinOnly.pinName.edit { append("Corner Canyon") }
            val placed = awaitUntil { it.canUsePin }
            placed.eventSink(CreateClubEvent.UsePin)
            val home = awaitUntil { it.home != null }.home
            assertEquals("Corner Canyon", home?.name)
            assertEquals(405_212_345, home?.lat, "rounded only when created")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aClubPageLoadsAndGoesBack() = runTest {
        val repository = clubs()
        val navigator = FakeNavigator(ClubScreen("did:plc:lonepeak"))
        presenterTestOf({ ClubPresenter(ClubScreen("did:plc:lonepeak"), navigator, repository) }) {
            val loaded = awaitUntil { it.view != null }
            assertEquals(listOf("No drop", "Lights after dusk"), loaded.rules.map { it.title })
            loaded.eventSink(ClubEvent.Back)
            navigator.awaitPop()
        }
    }

    @Test
    fun aFailedLoadSaysSo() = runTest {
        failing = true
        val repository = clubs()
        presenterTestOf({ ClubsHomePresenter(FakeNavigator(ClubsHomeScreen), repository, feed) }) {
            assertNotNull(awaitUntil { it.content.errorOrNull != null }.content.errorOrNull)
        }
    }

    private companion object {
        val json = headersOf(HttpHeaders.ContentType, "application/json")

        fun fakeClub() =
            ClubViewBasic(
                did = Did("did:plc:lonepeak"),
                handle = Handle("lonepeak.clubs.test"),
                displayName = "Lone Peak Riders",
                sports = listOf("ride"),
                kind = ClubKind.CLUB,
                joinPolicy = "approval",
                visibility = ClubVisibility.PUBLIC,
                memberCount = 37,
                access = ClubAccess.FULL,
            )

        fun fakeClubView() =
            ClubView(
                fakeClub(),
                ClubMemberListVisibility.MEMBERS,
                listOf(ClubRuleView("r1", "No drop", "We regroup."), ClubRuleView("r2", "Lights after dusk", "Front and rear.")),
            )
    }
}
