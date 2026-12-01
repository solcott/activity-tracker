package io.github.solcott.activitytracker.data.clubs

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubProfileRecord
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.atgrp.AboutRecord
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.atgrp.RequestJoin
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Club writes as the athlete and as the club (clubs/club-hosting, clubs/club-membership), against fake PDS, AppView and group host. */
class ClubRepositoryTest {
    private val alice = Did("did:plc:alice")
    private val club = Did("did:plc:club")
    private val appView = "did:web:appview.test"

    /** Every call, as (host, method, JSON body or query). */
    private val calls = mutableListOf<Triple<String, String, String>>()

    /** Methods the host refuses with a 500 until cleared, as (method, collection or "") pairs. */
    private val failing = mutableSetOf<Pair<String, String>>()
    private var joinAnswer = """{"status":"admitted","membership":{"uri":"at://did:plc:club/org.atgrp.membership/x","cid":"bafy"}}"""
    private var joinRequests = """{"requests":[{"member":"$appView","createdAt":"2026-12-01T10:00:00Z"}]}"""

    private val http = HttpClient(MockEngine { request -> handle(request) }) { expectSuccess = false }

    private fun MockRequestHandleScope.handle(request: HttpRequestData) = run {
        val host = request.url.host
        val path = request.url.encodedPath
        val method = path.removePrefix("/xrpc/")
        val body =
            (request.body as? TextContent)?.text ?: (request.body as? OutgoingContent.ByteArrayContent)?.bytes()?.decodeToString().orEmpty()
        calls += Triple(host, method, body.ifEmpty { request.url.encodedQuery })
        val collection =
            body
                .takeIf { it.startsWith("{") }
                ?.let { AtJson.parseToJsonElement(it).jsonObject["collection"]?.jsonPrimitive?.content }
                .orEmpty()
        when {
            (method to collection) in failing || (method to "") in failing ->
                json("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError)
            host == "plc.test" ->
                json(
                    """{"id":"${club.value}","alsoKnownAs":["at://lonepeak.clubs.test"],"verificationMethod":[],""" +
                        """"service":[{"id":"#atproto_pds","type":"AtprotoPersonalDataServer","serviceEndpoint":"https://host.test"}]}""",
                )
            path == "/.well-known/did.json" ->
                json(
                    """{"id":"$appView","service":[{"id":"#activitytracker_space","type":"AtprotoSpaceService",""" +
                        """"serviceEndpoint":"http://appview.test"}]}""",
                )
            path == "/.well-known/oauth-protected-resource" ->
                json("""{"resource":"https://host.test","authorization_servers":["https://host.test"]}""")
            path == "/.well-known/oauth-authorization-server" ->
                json(
                    """{"issuer":"https://host.test","authorization_endpoint":"https://host.test/oauth/authorize",""" +
                        """"token_endpoint":"https://host.test/oauth/token",""" +
                        """"pushed_authorization_request_endpoint":"https://host.test/oauth/par",""" +
                        """"revocation_endpoint":"https://host.test/oauth/revoke"}""",
                )
            method == "com.atproto.server.describeServer" -> json("""{"did":"did:web:$host","availableUserDomains":[]}""")
            method == "com.atproto.server.getServiceAuth" -> json("""{"token":"${jwt()}"}""")
            method == "org.atgrp.internal.provisionGroup" ->
                json(
                    """{"did":"${club.value}","meta":"at:space/${club.value}/org.atgrp.meta/self",""" +
                        """"members":"at:space/${club.value}/org.atgrp.members/self","session":{"access_token":"club-at",""" +
                        """"token_type":"DPoP","refresh_token":"club-rt","expires_in":3600,"scope":"atproto","sub":"${club.value}"}}""",
                )
            method == "com.atproto.space.createSpace" -> json("""{"space":"at:space/${club.value}/${Nsid.SPACE_CLUB}/self"}""")
            method == "com.atproto.space.putRecord" -> json("""{"uri":"at:space/x/y/z/${club.value}/c/r","cid":"bafy"}""")
            method == "org.atgrp.listJoinRequests" -> json(joinRequests)
            method == "org.atgrp.requestJoin" -> json(joinAnswer)
            else -> json("{}")
        }
    }

    private fun MockRequestHandleScope.json(body: String, status: HttpStatusCode = HttpStatusCode.OK) =
        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))

    private fun jwt(): String {
        val b64 = Base64.getUrlEncoder().withoutPadding()
        val now = Clock.System.now().epochSeconds
        return b64.encodeToString("""{"alg":"ES256K"}""".toByteArray()) +
            "." +
            b64.encodeToString("""{"iat":$now,"exp":${now + 60}}""".toByteArray()) +
            ".c2ln"
    }

    private suspend fun repository(): ClubRepository {
        val test = signedInTestSession(http, did = alice)
        val config = AtprotoConfig("http://plc.test", null, "http://appview.test", appView, OAuthClientConfig.loopback("http://127.0.0.1/"))
        val identity = IdentityResolver(http, config)
        val oauth = OAuthClient(http, identity, config.oauth)
        val account = test.manager.restore()!!
        sessions = GroupSessions(account, testClubSessions(test.db), oauth, http, Clock.System, Logger)
        return ClubRepository(test.clients, sessions, oauth, identity, http, test.db, Clock.System)
    }

    private lateinit var sessions: GroupSessions

    private val draft =
        ClubDraft(
            handle = "lonepeak.clubs.test",
            about = AboutRecord("Lone Peak Riders", description = "Dawn rides"),
            joinPolicy = JoinPolicy.INVITE,
            metaPublic = true,
            membersPublic = false,
            profile = ClubProfileRecord(listOf(SegmentSportGroup.RIDE), Instant.parse("2026-12-01T10:00:00Z")),
        )

    /** The records written at [host], in order, as (collection, rkey). */
    private fun puts(host: String): List<Pair<String, String>> =
        calls
            .filter { it.first == host && it.second == "com.atproto.space.putRecord" }
            .map { AtJson.parseToJsonElement(it.third).jsonObject.let { o -> o.str("collection") to o.str("rkey") } }

    private fun JsonObject.str(key: String) = getValue(key).jsonPrimitive.content

    @Test
    fun createBuildsTheOwnerTierAdmitsTheAppViewAndConfirms() = runTest {
        val repository = repository()
        assertEquals(club, repository.create("https://host.test", draft))

        val provision = AtJson.parseToJsonElement(calls.single { it.second == "org.atgrp.internal.provisionGroup" }.third).jsonObject
        assertEquals(JoinPolicy.APPROVAL, provision.str("joinPolicy"), "approval first, so the AppView can ask")
        assertEquals(OAuthClientConfig.CLUB_SCOPE, provision.str("scope"))
        assertTrue(sessions.has(club))

        val roles = puts("host.test").filter { it.first == Nsid.ATGRP_ROLE }.map { it.second }
        assertEquals(listOf(ClubRole.OWNER, ClubRole.MODERATOR, ClubRole.APP, ClubRole.ADMIN), roles, "admin narrowed last")
        val memberships = puts("host.test").filter { it.first == Nsid.ATGRP_MEMBERSHIP }.map { it.second }
        assertEquals(listOf(alice.value, appView), memberships, "the creator as owner, then the AppView admitted")
        val appMembership =
            calls
                .last { it.second == "com.atproto.space.putRecord" && appView in it.third }
                .third
                .let { AtJson.parseToJsonElement(it).jsonObject }
        assertEquals(
            listOf("app", "member"),
            appMembership.getValue("record").jsonObject.getValue("roles").jsonArray.map { it.jsonPrimitive.content },
        )

        assertTrue(Nsid.CLUB_PROFILE to "self" in puts("host.test"))
        val config = calls.last { it.second == "com.atproto.space.putRecord" && Nsid.ATGRP_CONFIG in it.third }.third
        assertTrue("\"invite\"" in config, "the chosen policy once the AppView is in")
        // The creator's own half, on their own PDS, and the AppView told.
        assertEquals(listOf(Nsid.ATGRP_CONFIRMATION to "self"), puts("pds.test"))
        assertTrue(calls.any { it.first == "appview.test" && it.second == Nsid.CLUB_NOTIFY_CLUB })
    }

    @Test
    fun aFailedCreateRetriesTheSameClub() = runTest {
        val repository = repository()
        failing += "com.atproto.space.putRecord" to Nsid.CLUB_PROFILE
        assertFailsWith<XrpcException> { repository.create("https://host.test", draft) }

        failing.clear()
        assertEquals(club, repository.create("https://host.test", draft))
        assertEquals(1, calls.count { it.second == "org.atgrp.internal.provisionGroup" }, "never a second club")
        assertTrue(Nsid.CLUB_PROFILE to "self" in puts("host.test"))
    }

    @Test
    fun joiningConfirmsOnlyOnceAdmitted() = runTest {
        val repository = repository()
        joinAnswer = """{"status":"pending","request":{"member":"${alice.value}","createdAt":"2026-12-01T10:00:00Z"}}"""
        assertEquals(RequestJoin.Status.PENDING, repository.requestJoin(club).status)
        assertTrue(puts("pds.test").isEmpty())
        // Asked of the club's host, with service auth from the athlete's PDS.
        assertTrue(calls.any { it.first == "host.test" && it.second == "org.atgrp.requestJoin" })
        assertTrue(
            calls.any { it.first == "pds.test" && it.second == "com.atproto.server.getServiceAuth" && "did%3Aweb%3Ahost.test" in it.third },
        )

        joinAnswer = """{"status":"admitted"}"""
        assertEquals(RequestJoin.Status.ADMITTED, repository.requestJoin(club).status)
        assertEquals(listOf(Nsid.ATGRP_CONFIRMATION to "self"), puts("pds.test"))
    }

    @Test
    fun leavingDeletesTheConfirmationToo() = runTest {
        val repository = repository()
        repository.leave(club)
        assertTrue(calls.any { it.first == "host.test" && it.second == "org.atgrp.leaveGroup" })
        assertTrue(
            calls.any { it.first == "pds.test" && it.second == "com.atproto.space.deleteRecord" && Nsid.ATGRP_CONFIRMATION in it.third },
        )
    }

    @Test
    fun invitesGoIntoTheInviteesInboxAsTheClub() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        val uri = repository.invite(club, Did("did:plc:bob"), "Come ride")
        assertTrue(uri.startsWith("at:space/did:plc:bob/${Nsid.ATGRP_INBOX}/self/${club.value}/${Nsid.ATGRP_INVITE}/"), uri)
        val put = AtJson.parseToJsonElement(calls.last { it.second == "com.atproto.space.putRecord" }.third).jsonObject
        assertEquals(club.value, put.str("repo"))
        assertEquals("host.test", calls.last { it.second == "com.atproto.space.putRecord" }.first)
    }

    @Test
    fun theInboxIsMadeOnTheAthletesOwnPds() = runTest {
        repository().ensureInbox()
        val create = calls.single { it.second == "com.atproto.space.createSpace" }
        assertEquals("pds.test", create.first)
        assertTrue("\"publicWrite\":true" in create.third, create.third)
    }

    @Test
    fun joinRequestsAreReadLiveAndDenied() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        joinRequests = """{"requests":[{"member":"did:plc:bob","createdAt":"2026-12-01T10:00:00Z","message":"hi"}]}"""
        assertEquals(listOf(Did("did:plc:bob")), repository.joinRequests(club).map { it.member })
        repository.denyJoinRequest(club, Did("did:plc:bob"))
        assertTrue(calls.any { it.second == "org.atgrp.denyJoinRequest" && "did:plc:bob" in it.third })
    }
}
