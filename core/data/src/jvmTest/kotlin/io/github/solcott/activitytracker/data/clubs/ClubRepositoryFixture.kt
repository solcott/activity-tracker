package io.github.solcott.activitytracker.data.clubs

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.data.GrantedWrites
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.data.di.TestSession
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.ClubProfileRecord
import io.github.solcott.activitytracker.lexicon.app.GetClub
import io.github.solcott.activitytracker.lexicon.app.GetInboxes
import io.github.solcott.activitytracker.lexicon.app.NotifyInbox
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.atgrp.AboutRecord
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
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
import java.util.Collections
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A fake PDS, AppView and group host for club writes as the athlete and as the club, and a [ClubRepository] over them. */
open class ClubRepositoryFixture {
    protected val alice = Did("did:plc:alice")
    protected val club = Did("did:plc:club")
    protected val appView = "did:web:appview.test"

    /** Every call, as (host, method, JSON body or query). */
    protected val calls: MutableList<Triple<String, String, String>> = Collections.synchronizedList(mutableListOf())

    /** Methods the host refuses with a 500 until cleared, as (method, collection or "") pairs. */
    protected val failing = mutableSetOf<Pair<String, String>>()

    /** Calls (method, collection; "" for any) the host refuses with the named error. */
    protected val failingWith = mutableMapOf<Pair<String, String>, String>()

    /** While set, the club's about and profile read back as last written (null once deleted), as a real host's do. */
    protected var clubRecords: Map<String, String?>? = null

    /** Collections whose `putRecord` the host takes and then fails to answer. */
    protected val answersLost = mutableSetOf<String>()

    /** Called with the collection of each record put, before it is answered. */
    protected var onPut: (String) -> Unit = {}

    /** Space types (such as [Nsid.SPACE_CLUB_DISCUSSION]) whose `createSpace` and `updateSpace` the host fails with a 500. */
    protected val failingSpaceTypes = mutableSetOf<String>()

    /** Space types the host has no space of: `getSpace` answers `SpaceNotFound`. */
    protected val missingSpaceTypes = mutableSetOf<String>()

    /** Each space type's `publicRead` as `getSpace` answers it; true when not named. */
    protected val publicReads = mutableMapOf<String, Boolean>()

    /** The club's `club.pin` records in its discussion space, as `listRecords` answers them. */
    protected var clubPins = """{"records":[]}"""

    /** Canned AppView answers by NSID, as JSON. */
    protected val appViewAnswers = mutableMapOf<String, String>()

    /** XRPC errors the AppView answers, by NSID, as a 400 naming the error. */
    protected val appViewErrors = mutableMapOf<String, String>()

    /** AppView answers by method and `club` parameter, ahead of [appViewAnswers]; a null answer fails that club's call with a 500. */
    protected val clubAnswers = mutableMapOf<Pair<String, String>, String?>()

    /** Canned group host answers by NSID, as JSON, ahead of the fixture's own (club moderation's `org.atgrp.mod.*`). */
    protected val hostAnswers = mutableMapOf<String, String>()

    /** The DIDs handles resolve to at their own `.well-known/atproto-did`, by handle. */
    protected val wellKnownDids = mutableMapOf<String, String>()

    /** Whether the PDS and the host answer `com.atproto.repo.putRecord` as one that wrote the record, rather than with `{}`. */
    protected var answersRepoPuts = false

    /** The scope the host grants the club session from `provisionGroup`. */
    protected var provisionScope = AppScopes.CLUB_SCOPE

    /** The club's `steward` role as the host lists it; null for none. */
    protected var stewardRole: String? = null

    /** The host asks provisionGroup for a DPoP nonce first, while set. */
    protected var provisionNeedsNonce = false

    protected val bob = ProfileViewBasic(did = Did("did:plc:bob"), handle = Handle("bob.test"), displayName = "Bob")
    protected var joinAnswer =
        """{"status":"admitted","membership":{"uri":"at:space/did:plc:club/org.atgrp.members/self/did:plc:club/org.atgrp.membership/did:plc:alice","cid":"bafyxxxx"}}"""
    protected var joinRequests = """{"requests":[{"member":"$appView","createdAt":"2026-12-01T10:00:00Z"}]}"""

    /** Whether the AppView has indexed the club; [notifyIndexes] is what `notifyClub` sets it to. */
    protected var clubIndexed = false

    /** Whether the host refuses the club session `listJoinRequests`, as it does someone who no longer acts as the club. */
    protected var joinRequestsForbidden = false
    protected var notifyIndexes = true

    /** Whether the club's stored profile shows its members to non-members. */
    protected var profileMembersShown = false

    private val membersShownField
        get() = if (profileMembersShown) ""","membersShown":true""" else ""

    /** Whether the AppView fails `club.notifyInbox`. */
    protected var notifyInboxFails = false

    /** The athletes `club.getInboxes` says have an inbox; it fails when null. */
    protected var withInboxes: Set<String>? = emptySet()

    /** The athlete's inbox's `listWriters` answer; null while the inbox doesn't exist. */
    protected var inboxWriters: String? = null

    /** The club's records in the inbox: a live invite, a lapsed one and one with no expiry. */
    protected val inboxInvites =
        """{"records":[""" +
            """{"collection":"org.atgrp.invite","rkey":"live","cid":"bafyxxxx","value":{"${'$'}type":"org.atgrp.invite",""" +
            """"createdAt":"2026-12-01T10:00:00Z","expiresAt":"2999-01-01T00:00:00Z","message":"Ride with us"}},""" +
            """{"collection":"org.atgrp.invite","rkey":"lapsed","cid":"bafyxxxx","value":{"${'$'}type":"org.atgrp.invite",""" +
            """"createdAt":"2026-01-01T10:00:00Z","expiresAt":"2026-01-02T00:00:00Z"}},""" +
            """{"collection":"org.atgrp.invite","rkey":"open","cid":"bafyxxxx","value":{"${'$'}type":"org.atgrp.invite",""" +
            """"createdAt":"2026-11-01T10:00:00Z"}}]}"""

    protected val clubView =
        """{"club":{"basic":{"did":"${club.value}","handle":"lonepeak.clubs.test","displayName":"Lone Peak Riders",""" +
            """"sports":[],"kind":"club","joinPolicy":"invite","visibility":"public","memberCount":3,"access":"full"},""" +
            """"memberListVisibility":"members","rules":[]}}"""

    protected val clubWrote =
        """{"repos":[{"${'$'}type":"com.atproto.space.defs#repoWrite","repo":"${club.value}","repoRev":"r","spaceRev":"s"}]}"""

    protected val http = HttpClient(MockEngine { request -> handle(request) }) { expectSuccess = false }

    /**
     * What a session may write at [host] (auth/permission-sets): the club's at its group host, else the athlete's at their PDS. Each is the
     * narrowest sign-in's, with the permission sets, unless a test signs in with a scope of its own.
     */
    private fun grantAt(host: String): GrantedWrites =
        if (host == "host.test") GrantedWrites(provisionScope.takeIf { it != AppScopes.CLUB_SCOPE } ?: AppScopes.club(true), club.value)
        else GrantedWrites(athleteScope.takeIf { it != AppScopes.DEFAULT_SCOPE } ?: AppScopes.athlete(appView, true), alice.value)

    private var athleteScope = AppScopes.DEFAULT_SCOPE

    @Suppress(
        "LongMethod",
        "CyclomaticComplexMethod",
    ) // One fake answering the PDS, the host and the AppView, a branch per call the repository makes.
    protected fun MockRequestHandleScope.handle(request: HttpRequestData) = run {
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
        val missingScope =
            body.takeIf { collection.isNotEmpty() }?.let { grantAt(host).missingFor(method, AtJson.parseToJsonElement(it).jsonObject) }
        if (method == "com.atproto.space.putRecord") onPut(collection)
        when {
            missingScope != null ->
                json("""{"error":"ScopeMissingError","message":"Missing required scope \"$missingScope\""}""", HttpStatusCode.Forbidden)
            // As the group host does, an upload its session's scope doesn't name the type of.
            host == "host.test" && method == "com.atproto.repo.uploadBlob" && !grantAt(host).allowsBlob("image/jpeg") ->
                json("""{"error":"ScopeMissing"}""", HttpStatusCode.Forbidden)
            refusal(method, collection) != null -> refused(refusal(method, collection).orEmpty())
            // As the group host does: everyone in the group holds `member`, and someone is put out by deleting their membership.
            host == "host.test" &&
                collection == Nsid.ATGRP_MEMBERSHIP &&
                method == "com.atproto.space.putRecord" &&
                "\"member\"" !in body.substringAfter("\"roles\"").substringBefore(']') -> refused("MemberRole")
            host == "appview.test" && (method to request.url.parameters["club"].orEmpty()) in clubAnswers ->
                clubAnswers[method to request.url.parameters["club"].orEmpty()]?.let { json(it) }
                    ?: json("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError)
            host == "appview.test" && method in appViewAnswers -> json(appViewAnswers.getValue(method))
            host == "appview.test" && method in appViewErrors ->
                json("""{"error":"${appViewErrors.getValue(method)}"}""", HttpStatusCode.BadRequest)
            host == "host.test" && method in hostAnswers -> json(hostAnswers.getValue(method))
            (method == "com.atproto.space.createSpace" || method == "com.atproto.space.updateSpace") &&
                failingSpaceTypes.any { it in body } -> json("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError)
            method == "com.atproto.space.getSpace" && missingSpaceTypes.any { it in request.url.parameters["space"].orEmpty() } ->
                json("""{"error":"SpaceNotFound"}""", HttpStatusCode.BadRequest)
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
            path == "/.well-known/atproto-did" && host in wellKnownDids -> respond(wellKnownDids.getValue(host))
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
            method == "org.atgrp.internal.provisionGroup" && provisionNeedsNonce -> {
                provisionNeedsNonce = false
                respond(
                    """{"error":"use_dpop_nonce"}""",
                    HttpStatusCode.Unauthorized,
                    headersOf(HttpHeaders.ContentType to listOf("application/json"), "DPoP-Nonce" to listOf("host-nonce")),
                )
            }
            method == "org.atgrp.internal.provisionGroup" ->
                json(
                    """{"did":"${club.value}","meta":"at:space/${club.value}/org.atgrp.meta/self",""" +
                        """"members":"at:space/${club.value}/org.atgrp.members/self","session":{"access_token":"club-at",""" +
                        """"token_type":"DPoP","refresh_token":"club-rt","expires_in":3600,"scope":"$provisionScope",""" +
                        """"sub":"${club.value}"}}""",
                )
            method == "com.atproto.space.getSpace" -> {
                val space = request.url.parameters["space"].orEmpty()
                val public = publicReads.entries.firstOrNull { "/${it.key}/" in space }?.value ?: true
                json(
                    """{"space":"$space","policy":{"${'$'}type":"org.atgrp.policy",""" +
                        """"grants":[{"role":"member","read":true}],"publicRead":$public}}""",
                )
            }
            method == Nsid.ATGRP_LIST_SPACE_RECORDS && request.url.parameters["collection"] in clubRecords.orEmpty() -> {
                val asked = request.url.parameters["collection"].orEmpty()
                clubRecords?.get(asked)?.let { spaceRecords(request, asked, it) } ?: json("""{"records":[]}""")
            }
            method == Nsid.ATGRP_LIST_SPACE_RECORDS && request.url.parameters["collection"] == Nsid.ATGRP_ROLE ->
                stewardRole?.let { spaceRecords(request, Nsid.ATGRP_ROLE, it, rkey = "steward") } ?: json("""{"records":[]}""")
            method == Nsid.ATGRP_LIST_SPACE_RECORDS && request.url.parameters["collection"] == Nsid.CLUB_PROFILE ->
                spaceRecords(
                    request,
                    Nsid.CLUB_PROFILE,
                    """{"${'$'}type":"${Nsid.CLUB_PROFILE}","sports":["ride"],"createdAt":"2026-12-01T10:00:00Z",""" +
                        """"cover":{"${'$'}type":"blob","ref":{"${'$'}link":"bafkreicover"},"mimeType":"image/jpeg","size":3}""" +
                        """$membersShownField}""",
                )
            method == Nsid.ATGRP_LIST_SPACE_RECORDS ->
                spaceRecords(
                    request,
                    "org.atgrp.about",
                    """{"${'$'}type":"org.atgrp.about","displayName":"Lone Peak Riders",""" +
                        """"avatar":{"${'$'}type":"blob","ref":{"${'$'}link":"bafkreiavatar"},"mimeType":"image/jpeg","size":3}}""",
                )
            method == "com.atproto.space.createSpace" -> json("""{"space":"at:space/${club.value}/${Nsid.SPACE_CLUB}/self"}""")
            method == "com.atproto.repo.putRecord" && answersRepoPuts -> json("""{"uri":"at://${club.value}/c/r","cid":"bafyxxxx"}""")
            method == "com.atproto.space.deleteRecord" && clubRecords != null -> {
                clubRecords = clubRecords.orEmpty() + (collection to null)
                json("{}")
            }
            method == "com.atproto.space.putRecord" && clubRecords != null -> {
                clubRecords =
                    clubRecords.orEmpty() + (collection to AtJson.parseToJsonElement(body).jsonObject.getValue("record").toString())
                if (collection in answersLost) json("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError)
                else json("""{"uri":"at:space/x/y/z/${club.value}/c/r","cid":"bafyxxxx"}""")
            }
            method == "com.atproto.space.putRecord" -> json("""{"uri":"at:space/x/y/z/${club.value}/c/r","cid":"bafyxxxx"}""")
            method == "com.atproto.repo.uploadBlob" ->
                json("""{"blob":{"${'$'}type":"blob","ref":{"${'$'}link":"bafkreiclubphoto"},"mimeType":"image/jpeg","size":3}}""")
            method == "org.atgrp.listJoinRequests" && joinRequestsForbidden -> json("""{"error":"Forbidden"}""", HttpStatusCode.Forbidden)
            method == "org.atgrp.listJoinRequests" -> json(joinRequests)
            method == "org.atgrp.requestJoin" -> json(joinAnswer)
            method == Nsid.CLUB_GET_CLUB ->
                if (clubIndexed && request.url.parameters["club"] == club.value) json(clubView) else refused(GetClub.CLUB_NOT_FOUND)
            method == Nsid.CLUB_NOTIFY_CLUB -> {
                clubIndexed = notifyIndexes
                json("{}")
            }
            // As the group host does, the club's own session reads nothing in its spaces without a member's credential.
            method == "com.atproto.space.listRecords" &&
                request.url.parameters["collection"] == Nsid.CLUB_PIN &&
                request.headers[HttpHeaders.Authorization]?.startsWith("Atproto-Space-Credential ") != true ->
                json("""{"error":"InvalidRequest","message":"missing space credential"}""", HttpStatusCode.BadRequest)
            method == "com.atproto.space.listRecords" && request.url.parameters["collection"] == Nsid.CLUB_PIN -> json(clubPins)
            method == NotifyInbox.NSID ->
                if (notifyInboxFails) json("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError) else json("{}")
            method == GetInboxes.NSID -> {
                val asked = request.url.parameters.getAll("actors").orEmpty()
                withInboxes?.let { have -> json("""{"inboxes":[${asked.filter { it in have }.joinToString { "\"$it\"" }}]}""") }
                    ?: json("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError)
            }
            method in inboxMethods -> inbox(method)
            else -> json("{}")
        }
    }

    /** A `listSpaceRecords` answer holding the club's own `self` record in [collection], as the host lists it. */
    private fun MockRequestHandleScope.spaceRecords(request: HttpRequestData, collection: String, value: String, rkey: String = "self") =
        json(
            """{"records":[{"uri":"${request.url.parameters["space"]}/${club.value}/$collection/$rkey","cid":"bafyxxxx",""" +
                """"repo":"${club.value}","value":$value,"createdAt":"2026-12-01T10:00:00Z"}]}""",
        )

    protected fun bodyOf(request: HttpRequestData) =
        (request.body as? TextContent)?.text ?: (request.body as? OutgoingContent.ByteArrayContent)?.bytes()?.decodeToString().orEmpty()

    protected fun refusal(method: String, collection: String) = failingWith[method to collection] ?: failingWith[method to ""]

    /** The host refusing with [error]: a 404 for a `…NotFound`, else a 400. */
    protected fun MockRequestHandleScope.refused(error: String) =
        json("""{"error":"$error"}""", if (error.endsWith("NotFound")) HttpStatusCode.NotFound else HttpStatusCode.BadRequest)

    protected val inboxMethods =
        setOf(
            "com.atproto.space.getDelegationToken",
            "com.atproto.space.authorizeSpaceSync",
            "com.atproto.space.listRecords",
            "com.atproto.space.listWriters",
            Nsid.CLUB_GET_CLUB_VIEWS,
        )

    /** The athlete's inbox, read as its owner and, for each club's records in it, as a member. */
    protected fun MockRequestHandleScope.inbox(method: String) =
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

    protected fun MockRequestHandleScope.json(body: String, status: HttpStatusCode = HttpStatusCode.OK) =
        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))

    protected fun jwt(): String {
        val b64 = Base64.getUrlEncoder().withoutPadding()
        val now = Clock.System.now().epochSeconds
        return b64.encodeToString("""{"alg":"ES256K"}""".toByteArray()) +
            "." +
            b64.encodeToString("""{"iat":$now,"exp":${now + 60}}""".toByteArray()) +
            ".c2ln"
    }

    protected suspend fun repository(scope: String = AppScopes.DEFAULT_SCOPE): ClubRepository {
        athleteScope = scope
        test = signedInTestSession(http, did = alice, scope = scope)
        val config =
            AtprotoConfig(
                "http://plc.test",
                null,
                "http://appview.test",
                appView,
                OAuthClientConfig.appLoopback("http://127.0.0.1/"),
                groupHostUrl = "https://host.test",
            )
        val identity = IdentityResolver(http, config)
        val oauth = OAuthClient(http, identity, config.oauth)
        val account = test.manager.restore()!!
        sessions = GroupSessions(account, testClubSessions(test.db), oauth, http, Clock.System, Logger)
        return ClubRepository(test.clients, sessions, oauth, identity, http, test.db, Clock.System, config)
    }

    protected lateinit var sessions: GroupSessions

    /** The athlete's session [repository] signed in. */
    protected lateinit var test: TestSession

    /** Club discussions over the same session and club sessions as [repository], which must be made first. */
    protected fun discussions(): ClubDiscussionRepository {
        val writer = OutboxWriter(test.db, test.clients, Clock.System)
        val outbox = OutboxProcessor(test.db, test.clients, Logger)
        val feed = FeedRepository(test.db, test.clients, LocalLikes(), Logger)
        return ClubDiscussionRepository(test.clients, sessions, writer, outbox, feed, test.db, Clock.System)
    }

    protected val draft =
        ClubDraft(
            handle = "lonepeak.clubs.test",
            about = AboutRecord("Lone Peak Riders", description = "Dawn rides"),
            joinPolicy = JoinPolicy.INVITE,
            metaPublic = true,
            profile = ClubProfileRecord(listOf(SegmentSportGroup.RIDE), createdAt = Instant.parse("2026-12-01T10:00:00Z")),
        )

    /** The records written at [host], in order, as (collection, rkey). */
    protected fun puts(host: String): List<Pair<String, String>> =
        calls
            .filter { it.first == host && it.second == "com.atproto.space.putRecord" }
            .map { AtJson.parseToJsonElement(it.third).jsonObject.let { o -> o.str("collection") to o.str("rkey") } }

    protected fun JsonObject.str(key: String) = getValue(key).jsonPrimitive.content
}
