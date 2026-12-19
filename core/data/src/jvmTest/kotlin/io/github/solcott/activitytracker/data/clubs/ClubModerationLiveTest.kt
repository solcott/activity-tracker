package io.github.solcott.activitytracker.data.clubs

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthSessionManager
import io.github.solcott.activitytracker.atproto.xrpc.createHttpClient
import io.github.solcott.activitytracker.data.activity.OutboxPacing
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.data.auth.AccountMarks
import io.github.solcott.activitytracker.data.auth.InMemorySecretCipher
import io.github.solcott.activitytracker.data.auth.RoomOAuthStore
import io.github.solcott.activitytracker.data.auth.parseRedirectParams
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubProfileRecord
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import io.github.solcott.activitytracker.lexicon.app.GetThreads
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.atgrp.AboutRecord
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.atgrp.ModEvent
import io.github.solcott.activitytracker.lexicon.atgrp.ModEventView
import io.github.solcott.activitytracker.lexicon.atgrp.ModReasonType
import io.github.solcott.activitytracker.lexicon.atproto.LabelValue
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.http.contentType
import io.ktor.http.setCookie
import kotlin.test.Test
import kotlin.test.assertEquals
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
 * A club takedown reversed on appeal, end to end on the local stack (reverse-club-appeals 4.2), through the app's own repositories over
 * real OAuth sessions: the founder makes a club, a member posts a thread, the founder takes it down on a report, the member appeals, and
 * the founder answers Reverse. The thread is then served to the founder again, the club's history reads `reverse`, and the member's own
 * history holds the label's deletion after their appeal with no label live, which is what their notice reads as reversed. Skipped unless
 * `CLUB_MODERATION_LIVE` names two fresh local accounts (founder, member) signed in with `TEST_ACCOUNT_PASSWORD`, with the AppView at
 * `CLUB_MODERATION_APPVIEW` (default `http://localhost:8081`):
 * ```
 * CLUB_MODERATION_LIVE=a.test,b.test TEST_ACCOUNT_PASSWORD=… ./gradlew :core-data:jvmTest --tests "*.ClubModerationLiveTest"
 * ```
 */
class ClubModerationLiveTest {
    @Test
    @Suppress("LongMethod") // One walk through the whole flow, in the order the spec tells it.
    fun reverseOnAppealEndToEnd() {
        val names = System.getenv("CLUB_MODERATION_LIVE")?.split(',')?.map { it.trim() } ?: return
        val password = checkNotNull(System.getenv("TEST_ACCOUNT_PASSWORD")) { "TEST_ACCOUNT_PASSWORD signs the accounts in" }
        val appViewUrl = System.getenv("CLUB_MODERATION_APPVIEW") ?: "http://localhost:8081"
        runBlocking {
            withTimeout(10.minutes) {
                val http = createHttpClient()
                val appViewDid = field(http, "$appViewUrl/.well-known/did.json", "id")
                val config = AtprotoConfig(PLC, PDS, appViewUrl, appViewDid, OAuthClientConfig.appLoopback(REDIRECT), groupHostUrl = HOST)
                val (founder, member) = names.map { Live.signIn(http, config, it, password) }

                // The founder makes a members-only club; the member joins and posts a thread.
                val club = founder.clubs.create(draft("mod${Clock.System.now().epochSeconds}.clubs.test"))
                assertTrue(eventually { founder.threads(club) != null }, "the AppView admits the founder to the club's threads")
                member.clubs.requestJoin(club)
                founder.clubs.approve(club, member.did)
                member.clubs.confirm(club)
                val thread = member.discussions.postThread(club, "Gravel loop", "Who's in for Sunday?", emptyList(), null)
                member.outbox.drain()
                assertTrue(eventually { founder.threads(club)?.any { it.uri == thread } == true }, "the founder sees the thread")
                val subject = ClubModerationRepository.discussionSubject(club, thread)

                // The founder reports it and takes it down: the founder sees it with the club's label and no title, its author as written.
                founder.moderation.report(club, subject, ModReasonType.SPAM)
                founder.moderation.answer(club, subject, member.did, ReviewAnswer.TAKE_DOWN)
                assertTrue(eventually { founder.thread(club, thread)?.takenDown() == true }, "the takedown blanks the thread")
                assertEquals("", founder.thread(club, thread)?.title, "members see no title")
                assertEquals("Gravel loop", member.thread(club, thread)?.title, "its author still sees it")
                val label = ClubModerationRepository.liveActionLabels(club, founder.moderation.history(club, subject).events).single()
                println("Took down $subject with ${label.uri}")

                // The member appeals: the report is open again, the appeal in the club's history.
                member.moderation.appeal(club, subject, "It's a ride invite, nothing more.")
                assertTrue(
                    eventually { founder.moderation.openReports(club).any { it.subject == subject } },
                    "the appeal reopens the subject",
                )

                // The founder reverses it: the label is deleted as the club, and the subject resolved with `reverse`.
                founder.moderation.answer(club, subject, member.did, ReviewAnswer.REVERSE)
                val history = founder.moderation.history(club, subject).events
                assertTrue(ClubModerationRepository.liveActionLabels(club, history).isEmpty(), "no label of the club's is live")
                val notes = history.mapNotNull { (it.event as? ModEvent.Status)?.note }
                println("The club's history notes: $notes")
                assertEquals("reverse", notes.last())
                assertTrue(founder.moderation.openReports(club).none { it.subject == subject }, "the subject is resolved")

                // Members see the thread again.
                assertTrue(eventually { founder.thread(club, thread)?.labels.isNullOrEmpty() }, "the reversal drops the club's label")
                assertEquals("Gravel loop", founder.thread(club, thread)?.title, "members see the thread again")

                // The author's own history: the label's deletion after their appeal, and nothing live, which reads Reversed.
                val own = member.moderation.selfHistory(club, subject)
                own.forEach { println("  self: ${it.createdAt} ${describe(it)}") }
                val appealedAt = own.last { it.event is ModEvent.Appeal }.createdAt
                val deletion = own.single { (it.event as? ModEvent.Label)?.deleted == true }
                assertEquals(label.uri, (deletion.event as ModEvent.Label).uri)
                assertTrue(deletion.createdAt > appealedAt, "the deletion follows the appeal")
                assertTrue(ClubModerationRepository.liveActionLabels(null, own).isEmpty(), "the author's history holds no live label")
                println("PASS")
            }
        }
    }

    /** One signed-in account and the app's club repositories over it. */
    private class Live(
        val did: Did,
        val clients: SessionClients,
        val clubs: ClubRepository,
        val discussions: ClubDiscussionRepository,
        val moderation: ClubModerationRepository,
        val outbox: OutboxProcessor,
    ) {
        /** The club's first page of threads as this account reads it, or null while the AppView refuses or doesn't know the club. */
        suspend fun threads(club: Did) = runCatching {
            clients.appView.query(GetThreads.method, GetThreads.Params(club)).threads
        }
            .getOrNull()

        /** [thread] as this account reads it in [club]'s list, or null while it isn't listed. */
        suspend fun thread(club: Did, thread: AtUri): ClubThreadView? = threads(club)?.firstOrNull { it.uri == thread }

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
                val sessions = GroupSessions(checkNotNull(manager.restore()), testClubSessions(db), oauth, http, Clock.System, Logger)
                val outbox = OutboxProcessor(db, clients, Logger)
                val writer = OutboxWriter(db, clients, Clock.System)
                val feed = FeedRepository(db, clients, LocalLikes(), Logger)
                val clubs = ClubRepository(clients, sessions, oauth, identity, http, db, Clock.System, config)
                return Live(
                    session.did,
                    clients,
                    clubs,
                    ClubDiscussionRepository(clients, sessions, writer, outbox, feed, db, Clock.System),
                    ClubModerationRepository(clients, sessions, clubs, Clock.System),
                    outbox,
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
        const val ATTEMPTS = 60

        fun draft(handle: String) =
            ClubDraft(
                handle = handle,
                about = AboutRecord("Moderated Riders", description = "Gravel on Sundays"),
                joinPolicy = JoinPolicy.APPROVAL,
                metaPublic = true,
                profile = ClubProfileRecord(listOf(SegmentSportGroup.RIDE), createdAt = Instant.parse("2026-12-06T10:00:00Z")),
            )

        fun ClubThreadView.takenDown() = labels.orEmpty().any { it.value == LabelValue.TAKEDOWN }

        fun describe(view: ModEventView): String =
            when (val event = view.event) {
                is ModEvent.Label -> "label ${event.value}${if (event.deleted == true) " deleted" else ""}"
                else -> event::class.simpleName.orEmpty()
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
    }
}
