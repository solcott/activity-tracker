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
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubMemberView
import io.github.solcott.activitytracker.lexicon.app.ClubProfileRecord
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.GetClub
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.atgrp.AboutRecord
import io.github.solcott.activitytracker.lexicon.atgrp.AtgrpScopes
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.atgrp.RequestJoin
import io.github.solcott.dataresult.Outcome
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
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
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

    /** Calls (method, collection; "" for any) the host refuses with the named error. */
    private val failingWith = mutableMapOf<Pair<String, String>, String>()

    private val bob = ProfileViewBasic(Did("did:plc:bob"), Handle("bob.test"), "Bob")
    private var joinAnswer =
        """{"status":"admitted","membership":{"uri":"at:space/did:plc:club/org.atgrp.members/self/did:plc:club/org.atgrp.membership/did:plc:alice","cid":"bafy"}}"""
    private var joinRequests = """{"requests":[{"member":"$appView","createdAt":"2026-12-01T10:00:00Z"}]}"""

    /** Whether the AppView has indexed the club; [notifyIndexes] is what `notifyClub` sets it to. */
    private var clubIndexed = false

    /** Whether the host refuses the club session `listJoinRequests`, as it does someone who no longer acts as the club. */
    private var joinRequestsForbidden = false
    private var notifyIndexes = true

    /** The athlete's inbox's `listWriters` answer; null while the inbox doesn't exist. */
    private var inboxWriters: String? = null

    /** The club's records in the inbox: a live invite, a lapsed one and one with no expiry. */
    private val inboxInvites =
        """{"records":[""" +
            """{"collection":"org.atgrp.invite","rkey":"live","cid":"bafy","value":{"${'$'}type":"org.atgrp.invite",""" +
            """"createdAt":"2026-12-01T10:00:00Z","expiresAt":"2999-01-01T00:00:00Z","message":"Ride with us"}},""" +
            """{"collection":"org.atgrp.invite","rkey":"lapsed","cid":"bafy","value":{"${'$'}type":"org.atgrp.invite",""" +
            """"createdAt":"2026-01-01T10:00:00Z","expiresAt":"2026-01-02T00:00:00Z"}},""" +
            """{"collection":"org.atgrp.invite","rkey":"open","cid":"bafy","value":{"${'$'}type":"org.atgrp.invite",""" +
            """"createdAt":"2026-11-01T10:00:00Z"}}]}"""

    private val clubView =
        """{"club":{"basic":{"did":"${club.value}","handle":"lonepeak.clubs.test","displayName":"Lone Peak Riders",""" +
            """"sports":[],"kind":"club","joinPolicy":"invite","visibility":"public","memberCount":3,"access":"full"},""" +
            """"memberListVisibility":"members","rules":[]}}"""

    private val clubWrote =
        """{"repos":[{"${'$'}type":"com.atproto.space.defs#repoWrite","repo":"${club.value}","repoRev":"r","spaceRev":"s"}]}"""

    private val http = HttpClient(MockEngine { request -> handle(request) }) { expectSuccess = false }

    @Suppress("LongMethod") // One fake answering the PDS, the host and the AppView, a branch per call the repository makes.
    private fun MockRequestHandleScope.handle(request: HttpRequestData) = run {
        val host = request.url.host
        val path = request.url.encodedPath
        val method = path.removePrefix("/xrpc/")
        val body = bodyOf(request)
        calls += Triple(host, method, body.ifEmpty { request.url.encodedQuery })
        val collection =
            body
                .takeIf { it.startsWith("{") }
                ?.let { AtJson.parseToJsonElement(it).jsonObject["collection"]?.jsonPrimitive?.content }
                .orEmpty()
        when {
            refusal(method, collection) != null -> refused(refusal(method, collection).orEmpty())
            (method to collection) in failing || (method to "") in failing ->
                json("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError)
            host == "plc.test" && request.url.encodedPath.contains(alice.value) ->
                json(
                    """{"id":"${alice.value}","alsoKnownAs":["at://alice.test"],"verificationMethod":[],""" +
                        """"service":[{"id":"#atproto_pds","type":"AtprotoPersonalDataServer","serviceEndpoint":"http://pds.test"}]}""",
                )
            host == "plc.test" && request.url.encodedPath.contains(bob.did.value) ->
                json(
                    """{"id":"${bob.did.value}","alsoKnownAs":["at://bob.test"],"verificationMethod":[],""" +
                        """"service":[{"id":"#atproto_pds","type":"AtprotoPersonalDataServer","serviceEndpoint":"http://pds.test"}]}""",
                )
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
            method == "com.atproto.server.describeServer" -> json("""{"did":"did:web:$host","availableUserDomains":["clubs.test"]}""")
            method == Nsid.PLACE_SEARCH_PLACES ->
                json(
                    """{"attribution":"© OpenStreetMap contributors",""" +
                        """"places":[{"name":"Draper, Utah","lat":405246000,"lng":-1118638000}]}""",
                )
            method == "com.atproto.server.getServiceAuth" -> json("""{"token":"${jwt()}"}""")
            method == "org.atgrp.internal.checkAddress" -> {
                val address = request.url.parameters["address"].orEmpty()
                json("""{"address":"$address","available":${address != "taken.clubs.test"}}""")
            }
            method == "org.atgrp.internal.provisionGroup" ->
                json(
                    """{"did":"${club.value}","meta":"at:space/${club.value}/org.atgrp.meta/self",""" +
                        """"members":"at:space/${club.value}/org.atgrp.members/self","session":{"access_token":"club-at",""" +
                        """"token_type":"DPoP","refresh_token":"club-rt","expires_in":3600,"scope":"atproto","sub":"${club.value}"}}""",
                )
            method == "com.atproto.space.getSpace" ->
                json(
                    """{"space":"${request.url.parameters["space"]}","policy":{"${'$'}type":"org.atgrp.policy",""" +
                        """"grants":[{"role":"member","read":true}],"publicRead":true}}""",
                )
            method == "com.atproto.space.getRecord" && request.url.parameters["collection"] == Nsid.CLUB_PROFILE ->
                json(
                    """{"uri":"x","cid":"bafy","value":{"${'$'}type":"${Nsid.CLUB_PROFILE}","sports":["ride"],""" +
                        """"createdAt":"2026-12-01T10:00:00Z","cover":{"${'$'}type":"blob","ref":{"${'$'}link":"bafkreicover"},""" +
                        """"mimeType":"image/jpeg","size":3}}}""",
                )
            method == "com.atproto.space.getRecord" ->
                json(
                    """{"uri":"x","cid":"bafy","value":{"${'$'}type":"org.atgrp.about","displayName":"Lone Peak Riders",""" +
                        """"avatar":{"${'$'}type":"blob","ref":{"${'$'}link":"bafkreiavatar"},"mimeType":"image/jpeg","size":3}}}""",
                )
            method == "com.atproto.space.createSpace" -> json("""{"space":"at:space/${club.value}/${Nsid.SPACE_CLUB}/self"}""")
            method == "com.atproto.space.putRecord" -> json("""{"uri":"at:space/x/y/z/${club.value}/c/r","cid":"bafy"}""")
            method == "com.atproto.repo.uploadBlob" ->
                json("""{"blob":{"${'$'}type":"blob","ref":{"${'$'}link":"bafkreiclubphoto"},"mimeType":"image/jpeg","size":3}}""")
            method == "org.atgrp.listJoinRequests" && joinRequestsForbidden -> json("""{"error":"Forbidden"}""", HttpStatusCode.Forbidden)
            method == "org.atgrp.listJoinRequests" -> json(joinRequests)
            method == "org.atgrp.requestJoin" -> json(joinAnswer)
            method == Nsid.CLUB_GET_CLUB ->
                if (clubIndexed && request.url.parameters["club"] == club.value) json(clubView) else refused(GetClub.NOT_FOUND)
            method == Nsid.CLUB_NOTIFY_CLUB -> {
                clubIndexed = notifyIndexes
                json("{}")
            }
            method in inboxMethods -> inbox(method)
            else -> json("{}")
        }
    }

    private fun bodyOf(request: HttpRequestData) =
        (request.body as? TextContent)?.text ?: (request.body as? OutgoingContent.ByteArrayContent)?.bytes()?.decodeToString().orEmpty()

    private fun refusal(method: String, collection: String) = failingWith[method to collection] ?: failingWith[method to ""]

    /** The host refusing with [error]: a 404 for a `…NotFound`, else a 400. */
    private fun MockRequestHandleScope.refused(error: String) =
        json("""{"error":"$error"}""", if (error.endsWith("NotFound")) HttpStatusCode.NotFound else HttpStatusCode.BadRequest)

    private val inboxMethods =
        setOf(
            "com.atproto.space.getDelegationToken",
            "com.atproto.space.authorizeSpaceSync",
            "com.atproto.space.listRecords",
            "com.atproto.space.listWriters",
            Nsid.CLUB_GET_CLUB_VIEWS,
        )

    /** The athlete's inbox, read as its owner and, for each club's records in it, as a member. */
    private fun MockRequestHandleScope.inbox(method: String) =
        when (method) {
            "com.atproto.space.getDelegationToken" -> json("""{"token":"delegation"}""")
            "com.atproto.space.authorizeSpaceSync" -> json("""{"credential":"${jwt()}"}""")
            "com.atproto.space.listRecords" -> json(inboxInvites)
            "com.atproto.space.listWriters" ->
                inboxWriters?.let { json(it) } ?: json("""{"error":"SpaceNotFound"}""", HttpStatusCode.BadRequest)
            else ->
                json(
                    """{"clubs":[{"did":"${club.value}","handle":"lonepeak.clubs.test","displayName":"Lone Peak Riders","sports":[],""" +
                        """"kind":"club","joinPolicy":"invite","visibility":"public","memberCount":3,"access":"full"}]}""",
                )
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

    private suspend fun repository(scope: String = OAuthClientConfig.DEFAULT_SCOPE): ClubRepository {
        val test = signedInTestSession(http, did = alice, scope = scope)
        val config =
            AtprotoConfig(
                "http://plc.test",
                null,
                "http://appview.test",
                appView,
                OAuthClientConfig.loopback("http://127.0.0.1/"),
                groupHostUrl = "https://host.test",
            )
        val identity = IdentityResolver(http, config)
        val oauth = OAuthClient(http, identity, config.oauth)
        val account = test.manager.restore()!!
        sessions = GroupSessions(account, testClubSessions(test.db), oauth, http, Clock.System, Logger)
        return ClubRepository(test.clients, sessions, oauth, identity, http, test.db, Clock.System, config)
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
        val moderator =
            calls
                .filter { it.second == "com.atproto.space.putRecord" }
                .map { AtJson.parseToJsonElement(it.third).jsonObject }
                .single { it.str("collection") == Nsid.ATGRP_ROLE && it.str("rkey") == ClubRole.MODERATOR }
        assertEquals(
            listOf(AtgrpScopes.MANAGE_MEMBERS, AtgrpScopes.MODERATE),
            moderator.getValue("record").jsonObject.getValue("permissions").jsonArray.map { it.jsonPrimitive.content },
            "moderators approve, deny and invite as well as moderate",
        )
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
    fun photosAreUploadedAsTheClubAndNamedByItsRecords() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft.copy(avatar = byteArrayOf(1, 2, 3), cover = byteArrayOf(4, 5, 6)))
        val uploads = calls.filter { it.second == "com.atproto.repo.uploadBlob" }
        assertEquals(listOf("host.test", "host.test"), uploads.map { it.first }, "both uploaded to the club's host")
        val about = calls.last { it.second == "com.atproto.space.putRecord" && Nsid.ATGRP_ABOUT in it.third }.third
        assertTrue("bafkreiclubphoto" in about, about)
        val profile = calls.last { it.second == "com.atproto.space.putRecord" && Nsid.CLUB_PROFILE in it.third }.third
        assertTrue("\"cover\"" in profile && "bafkreiclubphoto" in profile, profile)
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
    fun aHostThatHasntAdmittedTheAthleteSaysSoAndMakesNothing() = runTest {
        val repository = repository()
        failingWith["org.atgrp.internal.provisionGroup" to ""] = "NotAllowed"
        assertFailsWith<ClubHostClosedException> { repository.create("https://host.test", draft) }
        assertTrue(calls.none { it.second == "com.atproto.space.createSpace" }, "nothing made after the refusal")
    }

    @Test
    fun aTakenHandleIsRefusedAsTakenAndMakesNothing() = runTest {
        val repository = repository()
        failingWith["org.atgrp.internal.provisionGroup" to ""] = "HandleNotAvailable"
        val refused = assertFailsWith<ClubHandleTakenException> { repository.create("https://host.test", draft) }
        assertEquals(draft.handle, refused.handle)
        assertTrue(calls.none { it.second == "com.atproto.space.createSpace" }, "nothing made after the refusal")
    }

    @Test
    fun theHostSaysWhetherAHandleIsFree() = runTest {
        val repository = repository()
        assertEquals(false, repository.clubHandleAvailable("taken.clubs.test"))
        assertEquals(true, repository.clubHandleAvailable("lone-peak.clubs.test"))
        failing += "org.atgrp.internal.checkAddress" to ""
        assertNull(repository.clubHandleAvailable("lone-peak.clubs.test"), "a host that can't say doesn't hold Create back")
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
    fun deletingTheClubAsksItsHostThenForgetsItHere() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        repository.invite(club, bob, "Come ride")
        repository.delete(club)
        assertTrue(calls.any { it.first == "host.test" && it.second == Nsid.ATGRP_DELETE_GROUP && club.value in it.third })
        assertFalse(repository.canActAs(club), "the session as the club goes with it")
        assertEquals(emptyList(), repository.sentInvites(club))
    }

    @Test
    fun aRefusedDeleteKeepsTheClubAsItWas() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        val sent = repository.invite(club, bob, "Come ride")
        failingWith[Nsid.ATGRP_DELETE_GROUP to ""] = "Forbidden"
        assertFails { repository.delete(club) }
        assertTrue(repository.canActAs(club))
        assertEquals(listOf(sent), repository.sentInvites(club))
    }

    @Test
    fun invitesGoIntoTheInviteesInboxAsTheClub() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        val uri = repository.invite(club, bob.did, "Come ride")
        assertTrue(uri.startsWith("at:space/did:plc:bob/${Nsid.ATGRP_INBOX}/self/${club.value}/${Nsid.ATGRP_INVITE}/"), uri)
        val put = AtJson.parseToJsonElement(calls.last { it.second == "com.atproto.space.putRecord" }.third).jsonObject
        assertEquals(club.value, put.str("repo"))
        assertEquals("host.test", calls.last { it.second == "com.atproto.space.putRecord" }.first)
    }

    @Test
    fun anInviteeWithNoInboxIsToldToOpenClubsFirst() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        // Their PDS has no inbox to give a credential for; the host would have taken the invite anyway and answered 200.
        failingWith["com.atproto.space.authorizeSpaceSync" to ""] = "SpaceNotFound"
        assertFailsWith<ClubInboxMissingException> { repository.invite(club, bob, "Come ride") }
        assertFalse(calls.any { it.second == "com.atproto.space.putRecord" && Nsid.ATGRP_INVITE in it.third }, "nothing written")
        assertEquals(emptyList(), repository.sentInvites(club), "nothing remembered for an invite never written")
    }

    @Test
    fun aSentInviteIsRememberedUntilRevoked() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        val sent = repository.invite(club, bob, "Come ride")
        assertEquals(listOf(sent), repository.sentInvites(club))
        repository.revokeInvite(club, sent)
        val delete = calls.last { it.second == "com.atproto.space.deleteRecord" }
        assertEquals("host.test", delete.first, "deleted as the club")
        assertTrue(sent.rkey in delete.third && Nsid.ATGRP_INBOX in delete.third, delete.third)
        assertEquals(emptyList(), repository.sentInvites(club))
    }

    @Test
    fun aHandOverMakesTheNewOwnerBeforeTheCallerStepsDown() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        calls.clear()
        repository.handOver(club, ClubMemberView(bob, listOf(ClubRole.MEMBER)), stayAdmin = true, owners = 1)
        val memberships = puts("host.test").filter { it.first == Nsid.ATGRP_MEMBERSHIP }.map { it.second }
        assertEquals(listOf("did:plc:bob", alice.value), memberships, "Bob is owner before Alice steps down")
        val alices = calls.last { it.second == "com.atproto.space.putRecord" && alice.value in it.third }.third
        assertTrue(""""admin"""" in alices && """"owner"""" !in alices, alices)
        assertFalse(sessions.has(club), "the session as the club goes last")
    }

    @Test
    fun aFailedPromotionLeavesTheCallerOwner() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        calls.clear()
        failing += "com.atproto.space.putRecord" to Nsid.ATGRP_MEMBERSHIP
        assertFailsWith<XrpcException> {
            repository.handOver(club, ClubMemberView(bob, listOf(ClubRole.MEMBER)), stayAdmin = false, owners = 1)
        }
        assertTrue(calls.none { it.second == "com.atproto.space.deleteRecord" }, "Alice wasn't removed")
        assertTrue(sessions.has(club), "and keeps her session")
    }

    @Test
    fun aFourthOwnerIsRefused() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        calls.clear()
        assertFailsWith<ClubHandOverRefusedException> {
            repository.handOver(club, ClubMemberView(bob, listOf(ClubRole.MEMBER)), stayAdmin = true, owners = 3)
        }
        assertTrue(puts("host.test").isEmpty(), "nothing written")
    }

    @Test
    fun theLastOwnerCantLeave() = runTest {
        val repository = repository()
        assertFailsWith<ClubHandOverRefusedException> { repository.refuseLastOwnerLeaving(owners = 1, isOwner = true) }
        repository.refuseLastOwnerLeaving(owners = 2, isOwner = true)
        repository.refuseLastOwnerLeaving(owners = 1, isOwner = false)
    }

    @Test
    fun aRequestIsRememberedUntilCancelledAndAGoneOneCountsAsCancelled() = runTest {
        val repository = repository()
        joinAnswer = """{"status":"pending","request":{"member":"${alice.value}","createdAt":"2026-12-01T10:00:00Z"}}"""
        repository.requestJoin(club)
        assertTrue(repository.hasRequested(club))
        failingWith["org.atgrp.cancelJoinRequest" to ""] = "RequestNotFound"
        repository.cancelJoinRequest(club)
        assertFalse(repository.hasRequested(club), "a denied request counts as cancelled")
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

    @Test
    fun theFirstVisitMakesTheInboxAndHasNoInvites() = runTest {
        val clubs = repository()
        assertEquals(emptyList(), clubs.invites())
        val created = calls.single { it.second == "com.atproto.space.createSpace" }.third
        assertTrue(Nsid.ATGRP_INBOX in created && "\"publicWrite\":true" in created, created)
    }

    @Test
    fun anInboxNoClubWroteToHasNoInvites() = runTest {
        inboxWriters = """{"repos":[]}"""
        val clubs = repository()
        assertEquals(emptyList(), clubs.invites())
        assertTrue(calls.none { it.second == "com.atproto.space.createSpace" || it.second == Nsid.CLUB_GET_CLUB_VIEWS })
    }

    @Test
    fun invitesListTheClubsLiveOnesNewestFirst() = runTest {
        inboxWriters = clubWrote
        val invites = repository().invites()
        assertEquals(listOf("live", "open"), invites.map { it.rkey })
        assertEquals("Ride with us", invites.first().message)
        assertEquals("Lone Peak Riders", invites.first().club.displayName)
        assertEquals("at:space/${alice.value}/${Nsid.ATGRP_INBOX}/self/${club.value}/${Nsid.ATGRP_INVITE}/live", invites.first().uri)
    }

    @Test
    fun acceptingJoinsWithTheInviteAndHidesIt() = runTest {
        inboxWriters = clubWrote
        val repository = repository()
        val invite = repository.invites().first()
        repository.acceptInvite(invite)
        val join = calls.single { it.second == "org.atgrp.requestJoin" }.third
        assertTrue(invite.uri in join, join)
        assertTrue(calls.any { it.second == "com.atproto.space.putRecord" && Nsid.ATGRP_CONFIRMATION in it.third })
        assertEquals(listOf("open"), repository.invites().map { it.rkey })
    }

    @Test
    fun anInviteTakenOnlyAsARequestLeavesTheAthleteRequested() = runTest {
        inboxWriters = clubWrote
        joinAnswer = """{"status":"pending","request":{"member":"${alice.value}","createdAt":"2026-12-01T10:00:00Z"}}"""
        val repository = repository()
        val invite = repository.invites().first()
        assertEquals(RequestJoin.Status.PENDING, repository.acceptInvite(invite))
        assertTrue(calls.none { it.second == "com.atproto.space.putRecord" && Nsid.ATGRP_CONFIRMATION in it.third }, "no lone confirmation")
        assertTrue(repository.hasRequested(club))
        // Answered: the club's page shows Requested rather than offering the invite again.
        assertTrue(repository.invites().none { it.rkey == invite.rkey })
    }

    @Test
    fun decliningHidesTheInviteOnlyHere() = runTest {
        inboxWriters = clubWrote
        val repository = repository()
        repository.declineInvite(repository.invites().first())
        assertEquals(listOf("open"), repository.invites().map { it.rkey })
        assertTrue(calls.none { it.second == "org.atgrp.requestJoin" || it.second == "com.atproto.space.deleteRecord" })
    }

    @Test
    fun aClubTheAppViewDoesNotKnowIsNotifiedThenLoaded() = runTest {
        val loaded = repository().clubOutcome(club.value).first { it !is Outcome.Loading }
        assertEquals("Lone Peak Riders", assertIs<Outcome.Data<ClubView>>(loaded).data.basic.displayName)
        assertTrue(calls.any { it.first == "appview.test" && it.second == Nsid.CLUB_NOTIFY_CLUB && club.value in it.third })
    }

    @Test
    fun aClubTheAppViewStillCannotReadLoadsAsUnavailable() = runTest {
        notifyIndexes = false
        val loaded = repository().clubOutcome(club.value).first { it !is Outcome.Loading }
        val basic = assertIs<Outcome.Data<ClubView>>(loaded).data.basic
        assertEquals(ClubAccess.UNAVAILABLE, basic.access)
        assertEquals(club, basic.did)
    }

    @Test
    fun aNameThatIsNoAccountStaysNotFound() = runTest {
        val loaded = repository().clubOutcome("nobody.example").first { it !is Outcome.Loading }
        assertIs<Outcome.Error>(loaded)
        assertTrue(calls.none { it.second == Nsid.CLUB_NOTIFY_CLUB })
    }

    @Test
    fun turningAppAccessBackOnInAnOpenClubGivesTheAppViewItsRole() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        calls.clear()
        repository.saveAppAccess(club, on = true, joinPolicy = JoinPolicy.OPEN)

        val configs = calls.filter { it.second == "com.atproto.space.putRecord" && Nsid.ATGRP_CONFIG in it.third }.map { it.third }
        assertEquals(2, configs.size, "approval while the AppView asks, then open again")
        assertTrue("\"approval\"" in configs.first())
        assertTrue("\"open\"" in configs.last())
        val notify = calls.single { it.second == Nsid.CLUB_NOTIFY_CLUB }.third
        assertTrue("\"join\":true" in notify, "asks the AppView to join again")
        val appMembership = calls.last { it.second == "com.atproto.space.putRecord" && appView in it.third }.third
        assertTrue("\"app\"" in appMembership)
    }

    @Test
    fun showingMembersToAnyoneKeepsTheMembersSpacesGrants() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        calls.clear()
        repository.saveMembersPublic(club, true)
        val update = AtJson.parseToJsonElement(calls.single { it.second == "com.atproto.space.updateSpace" }.third).jsonObject
        assertTrue(Nsid.ATGRP_MEMBERS in update.str("space"))
        val policy = update.getValue("policy").jsonObject
        assertEquals("true", policy.getValue("publicRead").toString())
        assertEquals(1, policy.getValue("grants").jsonArray.size, "the host's grants kept, not replaced")
    }

    @Test
    fun goingPrivateClosesBothSpacesAndKeepsTheirGrants() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        calls.clear()
        repository.saveVisibility(club, ClubVisibility.PRIVATE)
        val updates = calls.filter { it.second == "com.atproto.space.updateSpace" }.map { AtJson.parseToJsonElement(it.third).jsonObject }
        assertEquals(2, updates.size, "meta and the club space")
        updates.forEach { update ->
            val policy = update.getValue("policy").jsonObject
            assertNull(policy["publicRead"], "no longer read by anyone")
            assertEquals(1, policy.getValue("grants").jsonArray.size, "the host's grants kept")
        }
        val profile = calls.last { it.second == "com.atproto.space.putRecord" && Nsid.CLUB_PROFILE in it.third }.third
        assertFalse("\"unlisted\":true" in profile)
        assertTrue(calls.any { it.second == Nsid.CLUB_NOTIFY_CLUB })
    }

    @Test
    fun anEditedProfileKeepsItsPhotosUnlessReplaced() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        val read = repository.editableProfile(club)
        assertEquals("bafkreiavatar", read.about.avatar?.ref?.link)
        calls.clear()
        repository.saveProfile(club, read.about, read.profile!!.copy(sports = listOf("run")), avatar = null, cover = byteArrayOf(1))
        val profile = calls.last { it.second == "com.atproto.space.putRecord" && Nsid.CLUB_PROFILE in it.third }.third
        assertTrue("bafkreiclubphoto" in profile, "the new cover")
        assertTrue("\"run\"" in profile)
        val about = calls.last { it.second == "com.atproto.space.putRecord" && Nsid.ATGRP_ABOUT in it.third }.third
        assertTrue("bafkreiavatar" in about, "the avatar kept")
    }

    @Test
    fun aClubSessionGoesOnlyOnceTheHostRefusesIt() = runTest {
        val repository = repository()
        repository.create("https://host.test", draft)
        assertTrue(repository.canActAs(club))
        // The AppView may not list a new role yet: the host still takes the session, so it stays.
        repository.dropSessionIfSteppedDown(club, listOf(ClubRole.MEMBER))
        assertTrue(repository.canActAs(club))
        // Made a plain member elsewhere: the host refuses it, and this device forgets it.
        joinRequestsForbidden = true
        repository.dropSessionIfSteppedDown(club, listOf(ClubRole.MEMBER))
        assertFalse(repository.canActAs(club))
    }

    @Test
    fun aSessionFromBeforeClubsMustSignInAgain() = runTest {
        assertFalse(repository().needsSignIn)
        assertTrue(repository(scope = "atproto transition:generic").needsSignIn)
        // A PDS may grant the participation set's own scopes in its place.
        assertFalse(repository(scope = "atproto rpc:org.atgrp.requestJoin?aud=*").needsSignIn)
    }

    @Test fun newClubsTakeTheHostsHandleDomain() = runTest { assertEquals(".clubs.test", repository().clubHandleDomain()) }

    @Test
    fun placesAreAskedOfTheAppViewNeverAGeocoder() = runTest {
        val places = repository().searchPlaces("  draper ").places
        assertEquals(listOf("Draper, Utah"), places.map { it.name })
        val asked = calls.single { it.second == Nsid.PLACE_SEARCH_PLACES }
        assertEquals("appview.test", asked.first)
        assertTrue("q=draper" in asked.third, asked.third)
    }
}
