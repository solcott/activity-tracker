package io.github.solcott.activitytracker.data.clubs

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.SpaceScopes
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthSessionManager
import io.github.solcott.activitytracker.atproto.space.OwnSpaces
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.atproto.xrpc.createHttpClient
import io.github.solcott.activitytracker.data.activity.ActivityPlaces
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.ActivityZonesStore
import io.github.solcott.activitytracker.data.activity.NewPhoto
import io.github.solcott.activitytracker.data.activity.OutboxPacing
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.PdsActivityDevicesStore
import io.github.solcott.activitytracker.data.activity.PdsActivitySourceStore
import io.github.solcott.activitytracker.data.activity.PdsActivityStreamsStore
import io.github.solcott.activitytracker.data.activity.PdsActivityTrackStore
import io.github.solcott.activitytracker.data.activity.PrivacyZones
import io.github.solcott.activitytracker.data.activity.RouteTrimmer
import io.github.solcott.activitytracker.data.auth.AccountMarks
import io.github.solcott.activitytracker.data.auth.InMemorySecretCipher
import io.github.solcott.activitytracker.data.auth.RoomOAuthStore
import io.github.solcott.activitytracker.data.auth.parseRedirectParams
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feed.LocalLikes
import io.github.solcott.activitytracker.data.feed.asSubject
import io.github.solcott.activitytracker.data.sport.RecentActivityTypes
import io.github.solcott.activitytracker.data.testSegments
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubPinKind
import io.github.solcott.activitytracker.lexicon.app.ClubProfileRecord
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.GetThread
import io.github.solcott.activitytracker.lexicon.app.GetThreads
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.atgrp.AboutRecord
import io.github.solcott.activitytracker.lexicon.atgrp.AtgrpScopes
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.atgrp.RoleRecord
import io.github.solcott.activitytracker.lexicon.atproto.GetServiceAuth
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.http.contentType
import io.ktor.http.setCookie
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Club discussions end to end on the local stack (add-club-discussions 7.1), through the app's own repositories over real OAuth sessions:
 * the founder creates a members-only club (which gets its discussion space), a second member posts a thread with a photo and comments, the
 * founder pins it as an announcement, a non-member is refused until the club shows its members to anyone, and a club made without
 * discussions turns them on. Each account signs in through its PDS's own authorization pages, driven as a browser would, so the scope
 * printed is the one the PDS grants. Skipped unless `CLUB_DISCUSSIONS_LIVE` names four local accounts (founder, member, outsider, old
 * club's founder) signed in with `TEST_ACCOUNT_PASSWORD`, with the AppView at `CLUB_DISCUSSIONS_APPVIEW` (default `http://localhost:8081`):
 * ```
 * CLUB_DISCUSSIONS_LIVE=a.test,b.test,c.test,d.test TEST_ACCOUNT_PASSWORD=… \
 *   ./gradlew :core-data:jvmTest --tests "*.ClubDiscussionsLiveTest"
 * ```
 */
class ClubDiscussionsLiveTest {
    @Test
    @Suppress("LongMethod") // One walk through the whole flow, in the order the spec tells it.
    fun discussionsEndToEnd() {
        val names = System.getenv("CLUB_DISCUSSIONS_LIVE")?.split(',')?.map { it.trim() } ?: return
        val password = checkNotNull(System.getenv("TEST_ACCOUNT_PASSWORD")) { "TEST_ACCOUNT_PASSWORD signs the accounts in" }
        val appViewUrl = System.getenv("CLUB_DISCUSSIONS_APPVIEW") ?: "http://localhost:8081"
        runBlocking {
            withTimeout(15.minutes) {
                val http = createHttpClient()
                val appViewDid = field(http, "$appViewUrl/.well-known/did.json", "id")
                val config = AtprotoConfig(PLC, PDS, appViewUrl, appViewDid, OAuthClientConfig.loopback(REDIRECT), groupHostUrl = HOST)
                val (founder, member, outsider, oldFounder) = names.map { Live.signIn(http, config, it, password) }

                // (a) The user scope the PDS granted for club discussions.
                val granted = founder.scope
                println("Granted user scope: $granted")
                val discussionGrants = granted.split(' ').filter { it.startsWith("space:${Nsid.SPACE_CLUB_DISCUSSION}") }
                println("  its club discussion grants: $discussionGrants")
                assertTrue(founder.clients.canWriteToClubDiscussions(Nsid.CLUB_THREAD), "the session may write threads")

                // Create a members-only club: it gets its discussion space, and (b) the club session's scope covers it.
                val handle = "disc${Clock.System.now().epochSeconds}.clubs.test"
                val club = founder.clubs.create(draft(handle, membersPublic = false))
                val clubScope = checkNotNull(founder.sessions.scope(club))
                println("Made $club; the club session was granted: $clubScope")
                assertTrue(SpaceScopes.canCreate(clubScope, Nsid.SPACE_CLUB_DISCUSSION), "the club session may create its discussion space")
                assertTrue(SpaceScopes.canWrite(clubScope, Nsid.SPACE_CLUB_DISCUSSION, Nsid.CLUB_PIN), "and pin as the club")
                assertTrue(founder.discussions.hasDiscussions(club), "the club has a discussion space")
                assertTrue(eventually { founder.threads(club) != null }, "the AppView admits the founder to the club's threads")

                // The second member joins, posts a thread with a photo, and comments on it.
                member.clubs.requestJoin(club)
                founder.clubs.approve(club, member.did)
                member.clubs.confirm(club)
                val thread =
                    member.discussions.postThread(club, "Saturday dawn ride", "Meet at the trailhead, 6:30.", listOf(photo()), null)
                member.outbox.drain()
                val listed = eventuallyNotNull { member.threads(club)?.firstOrNull { it.uri == thread } }
                println("The AppView lists ${listed.uri} with ${listed.images?.size} photo(s)")
                assertEquals(1, listed.images?.size)
                val photoUrl = Url(listed.images!!.single().fullsize)
                val fetched = http.get("$appViewUrl${photoUrl.encodedPathAndQuery}")
                assertEquals(200, fetched.status.value, "the member's signed photo URL is served")
                assertTrue(fetched.bodyAsBytes().isNotEmpty())
                member.activities.comment(listed.asSubject(), "I'll bring the spare tubes.")
                member.outbox.drain()
                val withComment = eventuallyNotNull {
                    member.threads(club)?.firstOrNull { it.uri == thread }?.takeIf { it.replyCount == 1L }
                }
                assertTrue(withComment.lastActivity >= listed.lastActivity)
                val comments = member.clients.appView.query(GetComments.method, GetComments.Params(thread)).comments
                assertEquals(listOf("I'll bring the spare tubes."), comments.map { it.text })

                // The founder pins it as an announcement.
                founder.discussions.pin(club, StrongRef(listed.uri, listed.cid), ClubPinKind.ANNOUNCEMENT)
                val pinned = eventuallyNotNull { founder.threads(club)?.firstOrNull()?.takeIf { it.pin == ClubPinKind.ANNOUNCEMENT } }
                assertEquals(thread, pinned.uri)

                // A non-member of a members-only club is refused; showing members to anyone lets them read.
                val refused = assertFailsWith<XrpcException> { outsider.threadsOrThrow(club) }
                assertEquals("NotAllowed", refused.error)
                assertFailsWith<XrpcException> { outsider.clients.appView.query(GetThread.method, GetThread.Params(thread)) }
                // Group host 0.10.0 keeps a members space members-only ("MembersSpaceFixed"), so the save fails whole: neither space
                // changes and the outsider stays refused. A host that takes it lets them read.
                val shown = runCatching { founder.clubs.saveMembersPublic(club, true) }
                val fixed = (shown.exceptionOrNull() as? XrpcException)?.error
                println("Showing members to anyone: ${fixed ?: "saved"}")
                if (fixed == MEMBERS_SPACE_FIXED) {
                    assertTrue(!founder.clubs.reconcileDiscussionVisibility(club), "the discussion space kept the members space's choice")
                    assertEquals("NotAllowed", assertFailsWith<XrpcException> { outsider.threadsOrThrow(club) }.error)
                } else {
                    shown.getOrThrow()
                    val read = eventuallyNotNull { outsider.threads(club)?.firstOrNull { it.uri == thread } }
                    assertEquals(ClubPinKind.ANNOUNCEMENT, read.pin)
                    println("The outsider reads ${read.uri} once members show to anyone")
                }

                // A club made without discussions (as before them) turns them on.
                val old = oldFounder.oldClub(http, "old${Clock.System.now().epochSeconds}.clubs.test")
                assertTrue(!oldFounder.discussions.hasDiscussions(old), "the old club has no discussion space")
                assertTrue(oldFounder.clubs.canTurnOnDiscussions(old))
                oldFounder.clubs.turnOnDiscussions(old)
                assertTrue(oldFounder.discussions.hasDiscussions(old), "turning on made its discussion space")
                val oldThread = oldFounder.discussions.postThread(old, "First thread", null, emptyList(), null)
                oldFounder.outbox.drain()
                eventuallyNotNull { oldFounder.threads(old)?.firstOrNull { it.uri == oldThread } }
                println("The old club ($old) lists $oldThread after turning discussions on")
                println("PASS")
            }
        }
    }

    /** One signed-in account and the app's repositories over it. */
    @Suppress("LongParameterList") // Each repository the steps call.
    private class Live(
        val did: Did,
        /** The scope the PDS granted at sign-in. */
        val scope: String,
        val clients: SessionClients,
        val sessions: GroupSessions,
        val clubs: ClubRepository,
        val discussions: ClubDiscussionRepository,
        val activities: ActivityRepository,
        val outbox: OutboxProcessor,
        private val oauth: OAuthClient,
    ) {
        /** The club's first page of threads as this account reads it, or null while the AppView refuses or doesn't know the club. */
        suspend fun threads(club: Did): List<ClubThreadView>? = runCatching { threadsOrThrow(club) }.getOrNull()

        suspend fun threadsOrThrow(club: Did): List<ClubThreadView> =
            clients.appView.query(GetThreads.method, GetThreads.Params(club)).threads

        /**
         * A club made as clubs were before discussions: provisioned, roles, the club space and its profile, the AppView admitted and the
         * founder confirmed, but no discussion space. Its session has today's club scope, as after the admin signs in as the club again.
         */
        suspend fun oldClub(http: HttpClient, handle: String): Did {
            val hostDid = field(http, "$HOST/xrpc/com.atproto.server.describeServer", "did")
            val request = buildJsonObject {
                put("handle", handle)
                put("displayName", "Old Riders")
                put("joinPolicy", JoinPolicy.APPROVAL)
                put("metaPublic", true)
            }
            val auth = suspend {
                clients.pds.query(GetServiceAuth.method, GetServiceAuth.Params(hostDid, lxm = "org.atgrp.internal.provisionGroup")).token
            }
            val club =
                oauth.provisionGroup(HOST, auth, request, OAuthClientConfig.CLUB_SCOPE).session.let { session ->
                    sessions.save(session.did, session)
                    session.did
                }
            clubs.setAbout(club, AboutRecord("Old Riders"))
            // The roles create writes (ClubRepository.writeRoles): the discussion space's policy names each.
            clubs.setRole(
                club,
                ClubRole.OWNER,
                RoleRecord(displayName = "Owner", permissions = OWNER_PERMISSIONS, canAssign = listOf(RoleRecord.ASSIGN_ALL)),
            )
            clubs.setMembership(club, did, listOf(ClubRole.OWNER))
            clubs.setRole(
                club,
                ClubRole.MODERATOR,
                RoleRecord(displayName = "Moderator", permissions = listOf(AtgrpScopes.MANAGE_MEMBERS, AtgrpScopes.MODERATE)),
            )
            clubs.setRole(club, ClubRole.APP, RoleRecord(displayName = "Activity Tracker"))
            clubs.setRole(
                club,
                ClubRole.ADMIN,
                RoleRecord(
                    displayName = "Admin",
                    permissions = listOf(AtgrpScopes.MANAGE_BASIC, AtgrpScopes.MANAGE_MEMBERS, AtgrpScopes.MODERATE),
                ),
            )
            sessions.call(club) { OwnSpaces(club, it).createSpace(Nsid.SPACE_CLUB, "self", clubSpacePolicy(true)) }
            val profile = AtJson.encodeToJsonElement(ClubProfileRecord.serializer(), profile())
            sessions.call(club) {
                OwnSpaces(club, it).putRecord(SpaceUri.of(club, Nsid.SPACE_CLUB, "self"), Nsid.CLUB_PROFILE, "self", profile)
            }
            clubs.saveAppAccess(club, on = true, joinPolicy = JoinPolicy.APPROVAL)
            clubs.confirm(club)
            check(eventually { threads(club) != null || runCatching { clubs.club(club.value) }.isSuccess })
            return club
        }

        companion object {
            /** Signs [handle] in through its PDS's authorization pages, as the app's loopback client, and builds its repositories. */
            suspend fun signIn(http: HttpClient, config: AtprotoConfig, handle: String, password: String): Live {
                val identity = IdentityResolver(http, config)
                val oauth = OAuthClient(http, identity, config.oauth)
                val request = oauth.startAuthorization(handle)
                val session = oauth.completeAuthorization(request.pending, BrowserSignIn(handle, password).authorize(request.authorizeUrl))
                val db = inMemoryDatabase()
                val store = RoomOAuthStore(db, Clock.System, InMemorySecretCipher(), Logger)
                store.saveSession(session)
                val manager = OAuthSessionManager(oauth, store).apply { restore() }
                val clients = SessionClients(session, http, manager, config, identity, Clock.System, OutboxPacing(), AccountMarks(db))
                val account = checkNotNull(manager.restore())
                val sessions = GroupSessions(account, testClubSessions(db), oauth, http, Clock.System, Logger)
                val outbox = OutboxProcessor(db, clients, Logger)
                val writer = OutboxWriter(db, clients, Clock.System)
                val likes = LocalLikes()
                val feed = FeedRepository(db, clients, likes, Logger)
                val zones = ActivityZonesStore(db, writer, outbox, clients, Clock.System, Logger)
                val tracks = PdsActivityTrackStore(db, writer, clients, Clock.System)
                val privacy = PrivacyZones(clients, Clock.System, Logger)
                val segments = testSegments(db, clients, writer, outbox, privacy, tracks)
                val activities =
                    ActivityRepository(
                        db,
                        clients,
                        outbox,
                        writer,
                        PdsActivityStreamsStore(writer, clients, Clock.System, zones),
                        tracks,
                        PdsActivitySourceStore(db, writer, clients, Clock.System),
                        PdsActivityDevicesStore(db, writer, clients, Clock.System),
                        zones,
                        ActivityPlaces(clients, Clock.System, Logger),
                        privacy,
                        RouteTrimmer(db, clients, writer, outbox, privacy, tracks, feed, Clock.System, Logger),
                        feed,
                        likes,
                        RecentActivityTypes(db, clients, feed),
                        Clock.System,
                        segments.tracks,
                        segments.sweeper,
                    )
                return Live(
                    session.did,
                    session.scope,
                    clients,
                    sessions,
                    ClubRepository(clients, sessions, oauth, identity, http, db, Clock.System, config),
                    ClubDiscussionRepository(clients, sessions, writer, outbox, feed, db, Clock.System),
                    activities,
                    outbox,
                    oauth,
                )
            }
        }
    }

    /**
     * The PDS's authorization pages as a browser walks them: load the page (its device and CSRF cookies), sign in with the account's
     * password, then consent, which answers the redirect carrying the code.
     */
    private class BrowserSignIn(private val handle: String, private val password: String) {
        private val http = HttpClient {
            followRedirects = false
            expectSuccess = false
        }
        private val cookies = mutableMapOf<String, String>()

        suspend fun authorize(authorizeUrl: String): Map<String, String> {
            val page =
                http.get(authorizeUrl) {
                    header("sec-fetch-mode", "navigate")
                    header("sec-fetch-dest", "document")
                    header("sec-fetch-site", "cross-site")
                }
            keep(page)
            check(page.status.value == 200) { "authorize page: ${page.status} ${page.bodyAsText().take(300)}" }
            val origin =
                Url(authorizeUrl).let { "${it.protocol.name}://${it.host}" + (if (it.specifiedPort > 0) ":${it.specifiedPort}" else "") }
            val signIn =
                api(origin, authorizeUrl, "sign-in") {
                    put("locale", "en")
                    put("identifier", handle)
                    put("password", password)
                    put("remember", true)
                }
            val did = signIn.getValue("account").jsonObject.getValue("did").jsonPrimitive.content
            val consent = api(origin, authorizeUrl, "consent") { put("did", did) }
            val redirect = Url(consent.getValue("url").jsonPrimitive.content)
            return parseRedirectParams(REDIRECT + "?" + redirect.encodedQuery).filterKeys { it in setOf("code", "state", "iss") }
        }

        private suspend fun api(
            origin: String,
            referer: String,
            endpoint: String,
            body: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit,
        ) =
            http
                .post("$origin/@atproto/oauth-provider/~api/$endpoint") {
                    header(HttpHeaders.Origin, origin)
                    header(HttpHeaders.Referrer, referer)
                    header("sec-fetch-mode", "same-origin")
                    header("sec-fetch-site", "same-origin")
                    header("x-csrf-token", cookies["csrf-token"].orEmpty())
                    header(HttpHeaders.Cookie, cookies.entries.joinToString("; ") { "${it.key}=${it.value}" })
                    contentType(ContentType.Application.Json)
                    setBody(buildJsonObject(body).toString())
                }
                .let { response ->
                    keep(response)
                    val text = response.bodyAsText()
                    check(response.status.value == 200) { "$endpoint: ${response.status} ${text.take(300)}" }
                    AtJson.parseToJsonElement(text).jsonObject
                }

        private fun keep(response: HttpResponse) {
            response.setCookie().forEach { cookies[it.name] = it.value }
        }
    }

    private companion object {
        const val PDS = "http://localhost:2583"
        const val PLC = "http://localhost:2582"
        const val HOST = "http://localhost:2600"
        const val REDIRECT = "http://127.0.0.1:8766/callback"
        const val MEMBERS_SPACE_FIXED = "MembersSpaceFixed"

        fun profile() = ClubProfileRecord(listOf(SegmentSportGroup.RIDE), Instant.parse("2026-12-04T10:00:00Z"))

        fun draft(handle: String, membersPublic: Boolean) =
            ClubDraft(
                handle = handle,
                about = AboutRecord("Discussion Riders", description = "Dawn rides"),
                joinPolicy = JoinPolicy.APPROVAL,
                metaPublic = true,
                membersPublic = membersPublic,
                profile = profile(),
            )

        /** A small JPEG, as the app's photo picker hands over. */
        fun photo(): ThreadPhoto {
            val image = BufferedImage(64, 48, BufferedImage.TYPE_INT_RGB)
            for (x in 0 until 64) for (y in 0 until 48) image.setRGB(x, y, (x * 4 shl 16) or (y * 5 shl 8) or 0x40)
            val bytes = ByteArrayOutputStream().also { ImageIO.write(image, "jpg", it) }.toByteArray()
            return ThreadPhoto(NewPhoto(bytes, "image/jpeg", 64, 48), "Trailhead")
        }

        suspend fun field(http: HttpClient, url: String, name: String): String =
            AtJson.parseToJsonElement(http.get(url).bodyAsText()).jsonObject.getValue(name).jsonPrimitive.content

        suspend fun eventually(check: suspend () -> Boolean): Boolean {
            repeat(ATTEMPTS) {
                if (check()) return true
                delay(2_000)
            }
            return false
        }

        suspend fun <T : Any> eventuallyNotNull(read: suspend () -> T?): T {
            repeat(ATTEMPTS) {
                read()?.let { value ->
                    return value
                }
                delay(2_000)
            }
            return assertNotNull(read(), "not served within ${ATTEMPTS * 2} s")
        }

        const val ATTEMPTS = 60
    }
}

/** ClubRepository's owner powers, which an old club is given as create gives them. */
private val OWNER_PERMISSIONS =
    listOf(
        AtgrpScopes.MANAGE_ADMIN,
        "space:*?collection=com.atproto.label.record",
        "space:*?manage=update",
        "space:*?manage=create&manage=delete",
        "space:*?collection=*",
        "repo:*",
    )
