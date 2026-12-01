package io.github.solcott.activitytracker.app

import co.touchlab.kermit.Logger
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.club.ClubEvent
import io.github.solcott.activitytracker.app.club.ClubPresenter
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.club.ClubsHomeEvent
import io.github.solcott.activitytracker.app.club.ClubsHomePresenter
import io.github.solcott.activitytracker.app.club.ClubsHomeScreen
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.GroupSessions
import io.github.solcott.activitytracker.data.clubs.testClubSessions
import io.github.solcott.activitytracker.data.di.signedInTestSession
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
import io.github.solcott.uistate.errorOrNull
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.time.Clock
import kotlinx.coroutines.test.runTest

/** The Clubs tab and a club's page, loaded from the AppView (clubs/club-page). */
class ClubPresenterTest {
    private var failing = false
    private val http =
        HttpClient(
            MockEngine { request ->
                val path = request.url.encodedPath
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
                    path.endsWith("getServiceAuth") -> respond("""{"token":"a.b.c"}""", HttpStatusCode.OK, json)
                    else -> respond("{}", HttpStatusCode.OK, json)
                }
            },
        ) {
            expectSuccess = false
        }

    private suspend fun clubs(): ClubRepository {
        val test = signedInTestSession(http)
        val config =
            AtprotoConfig(
                "http://plc.test",
                null,
                "http://appview.test",
                "did:web:appview.test",
                OAuthClientConfig.loopback("http://127.0.0.1/"),
            )
        val identity = IdentityResolver(http, config)
        val oauth = OAuthClient(http, identity, config.oauth)
        val sessions = GroupSessions(test.manager.restore()!!, testClubSessions(test.db), oauth, http, Clock.System, Logger)
        return ClubRepository(test.clients, sessions, oauth, identity, http, test.db, Clock.System)
    }

    @Test
    fun theTabListsTheAthletesClubsAndOpensOne() = runTest {
        val repository = clubs()
        val navigator = FakeNavigator(ClubsHomeScreen)
        presenterTestOf({ ClubsHomePresenter(navigator, repository) }) {
            val loaded = awaitUntil { it.clubs.isNotEmpty() }
            assertEquals(listOf("Lone Peak Riders"), loaded.clubs.map { it.displayName })
            loaded.eventSink(ClubsHomeEvent.Open(loaded.clubs.single().did.value))
            assertEquals(ClubScreen("did:plc:lonepeak"), navigator.awaitNextScreen())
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
        presenterTestOf({ ClubsHomePresenter(FakeNavigator(ClubsHomeScreen), repository) }) {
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
