package io.github.solcott.activitytracker.data.clubs

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.crypto.DpopKey
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.atproto.space.OwnSpaces
import io.github.solcott.activitytracker.atproto.xrpc.XrpcClient
import io.github.solcott.activitytracker.atproto.xrpc.createHttpClient
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.NotifyClub
import io.github.solcott.activitytracker.lexicon.atgrp.ListJoinRequests
import io.github.solcott.activitytracker.lexicon.atgrp.MembershipRecord
import io.github.solcott.activitytracker.lexicon.atproto.GetServiceAuth
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Turning "Show this club in Activity Tracker" back on, against the local stack (clubs/club-hosting): a club made with `provisionGroup`
 * mints service auth as itself for `notifyClub`, and the AppView asks to join again only for that, never for a member's own notice. Skipped
 * unless `CLUB_REJOIN_LIVE` names a local account (such as `alice.test`, signed in with `TEST_ACCOUNT_PASSWORD`), with the AppView run from
 * this checkout:
 * ```
 * CLUB_REJOIN_LIVE=alice.test TEST_ACCOUNT_PASSWORD=… ./gradlew :core-data:jvmTest --tests "*.ClubRejoinLiveTest"
 * ```
 */
class ClubRejoinLiveTest {
    @Test
    fun onlyTheClubsOwnNoticeHasTheAppViewAskAgain() {
        val founder = System.getenv("CLUB_REJOIN_LIVE") ?: return
        val password = checkNotNull(System.getenv("TEST_ACCOUNT_PASSWORD")) { "TEST_ACCOUNT_PASSWORD signs the founder in" }
        runBlocking {
            val club = LiveClub.make(createHttpClient(), founder, password)
            try {
                // Creating the club: its own notice has the AppView ask, even once Jetstream showed it the club's declaration. The club
                // admits it (as `member`: this bare club defines no `app` role).
                club.notice(club.clubAuth(), join = true)
                assertTrue(eventually { club.appViewAsks() }, "the club's notice at creation has the AppView ask")
                club.admitAppView()
                // Access off: the owner removes the AppView.
                club.removeAppView()
                assertFalse(club.appViewAsks())

                // A member's own notice to join again is a plain notice.
                club.notice(club.founderAuth(), join = true)
                delay(3_000)
                assertFalse(club.appViewAsks(), "a member's notice doesn't bring the AppView back")

                // The club's own, as turning access back on sends.
                club.notice(club.clubAuth(), join = true)
                assertTrue(eventually { club.appViewAsks() }, "the club's own notice has the AppView ask again")
                println("PASS")
            } finally {
                club.delete()
            }
        }
    }

    private suspend fun eventually(check: suspend () -> Boolean): Boolean {
        repeat(20) {
            if (check()) return true
            delay(500)
        }
        return false
    }

    /** A club made on the local group host for the test, as its founder ([pds]) and as itself ([sessions]). */
    private class LiveClub(
        private val http: HttpClient,
        private val pds: XrpcClient,
        private val host: String,
        private val did: Did,
        private val sessions: GroupSessions,
        private val appView: Did,
    ) {
        private val members = SpaceUri.of(did, Nsid.ATGRP_MEMBERS, "self")

        suspend fun appViewAsks(): Boolean =
            sessions.call(did) { c -> c.query(ListJoinRequests.method, ListJoinRequests.Params()).requests.any { it.member == appView } }

        suspend fun notice(serviceAuth: String, join: Boolean?) =
            XrpcClient(http, { APPVIEW }, extraHeaders = mapOf(HttpHeaders.Authorization to "Bearer $serviceAuth"))
                .procedure(NotifyClub.method, NotifyClub.Input(did, join = join))

        suspend fun founderAuth(): String = pdsAuth(appView.value, NotifyClub.method.nsid)

        /** The club's own, minted at its host under the club scope's rpc permission. */
        suspend fun clubAuth(): String =
            sessions.call(did) { it.query(GetServiceAuth.method, GetServiceAuth.Params(appView.value, lxm = NotifyClub.method.nsid)).token }

        suspend fun admitAppView() {
            val membership = MembershipRecord(listOf("member"), createdAt = Clock.System.now())
            val record = AtJson.encodeToJsonElement(MembershipRecord.serializer(), membership)
            sessions.call(did) { OwnSpaces(did, it).putRecord(members, Nsid.ATGRP_MEMBERSHIP, appView.value, record) }
        }

        suspend fun removeAppView() {
            sessions.call(did) { OwnSpaces(did, it).deleteRecord(members, Nsid.ATGRP_MEMBERSHIP, appView.value) }
        }

        suspend fun delete() {
            val token = pdsAuth(host, "org.atgrp.internal.deleteGroup")
            http.post("$HOST/xrpc/org.atgrp.internal.deleteGroup") {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody("""{"group":"${did.value}"}""")
            }
        }

        private suspend fun pdsAuth(aud: String, lxm: String): String =
            pds.query(GetServiceAuth.method, GetServiceAuth.Params(aud, lxm = lxm)).token

        companion object {
            /** Signs [founder] in on the PDS and provisions a club as the app does, with the app's client id and club scope. */
            suspend fun make(http: HttpClient, founder: String, password: String): LiveClub {
                val pds =
                    XrpcClient(
                        http,
                        { PDS },
                        extraHeaders = mapOf(HttpHeaders.Authorization to "Bearer ${signIn(http, founder, password)}"),
                    )
                val host = field(http, "$HOST/xrpc/com.atproto.server.describeServer", "did")
                val clientId = field(http, "$APPVIEW/oauth/client-metadata.json", "client_id")
                val oauth =
                    OAuthClient(
                        http,
                        IdentityResolver(http, "http://localhost:2582", PDS),
                        OAuthClientConfig(clientId, "unused:/callback", AppScopes.CLUB_SCOPE),
                    )
                val request = buildJsonObject {
                    put("handle", "rejoin${Clock.System.now().epochSeconds}.clubs.test")
                    put("displayName", "Rejoin Riders")
                    put("joinPolicy", "approval")
                }
                val provisionAuth = suspend {
                    pds.query(GetServiceAuth.method, GetServiceAuth.Params(host, lxm = "org.atgrp.internal.provisionGroup")).token
                }
                val provisioned = oauth.provisionGroup(HOST, provisionAuth, request, AppScopes.CLUB_SCOPE)
                val did = provisioned.session.did
                println("Made $did; granted ${provisioned.session.scope}")
                val account = OAuthSession(did, Handle(founder), "", "", "", null, "", null, null, "", DpopKey.generate().serialize())
                val sessions = GroupSessions(account, testClubSessions(inMemoryDatabase()), oauth, http, Clock.System, Logger)
                sessions.save(did, provisioned.session)
                return LiveClub(http, pds, host, did, sessions, Did(field(http, "$APPVIEW/.well-known/did.json", "id")))
            }

            private suspend fun field(http: HttpClient, url: String, name: String): String =
                AtJson.parseToJsonElement(http.get(url).bodyAsText()).jsonObject.getValue(name).jsonPrimitive.content

            private suspend fun signIn(http: HttpClient, identifier: String, password: String): String {
                val body = buildJsonObject {
                    put("identifier", identifier)
                    put("password", password)
                }
                val answer =
                    http
                        .post("$PDS/xrpc/com.atproto.server.createSession") {
                            contentType(ContentType.Application.Json)
                            setBody(body.toString())
                        }
                        .bodyAsText()
                return AtJson.parseToJsonElement(answer).jsonObject.getValue("accessJwt").jsonPrimitive.content
            }
        }
    }

    private companion object {
        const val PDS = "http://localhost:2583"
        const val HOST = "http://localhost:2600"
        const val APPVIEW = "http://localhost:8081"
    }
}
