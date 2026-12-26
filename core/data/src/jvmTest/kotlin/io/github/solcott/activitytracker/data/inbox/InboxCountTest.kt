package io.github.solcott.activitytracker.data.inbox

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.crypto.DpopKey
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.data.FakeAthletePds
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.testClubModerationRepository
import io.github.solcott.activitytracker.data.clubs.testClubRepository
import io.github.solcott.activitytracker.data.clubs.testClubSessions
import io.github.solcott.activitytracker.data.di.TestSession
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.invites.ActivityInvitesRepository
import io.github.solcott.activitytracker.data.profile.FollowRequestsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.ClubEventChange
import io.github.solcott.activitytracker.lexicon.app.ClubEventUpdate
import io.github.solcott.activitytracker.lexicon.app.CommentView
import io.github.solcott.activitytracker.lexicon.app.NotificationItem
import io.github.solcott.activitytracker.lexicon.app.NotificationReason
import io.github.solcott.activitytracker.lexicon.app.NotificationSubject
import io.github.solcott.activitytracker.lexicon.app.NotifyClub
import io.github.solcott.activitytracker.lexicon.app.NotifyInbox
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/**
 * The session's count of the Inbox (graph/people-inbox, graph/inbox-updates): two follow requests, an activity invite, a club invite, two
 * open reports in a club Alice moderates and three new comments, each read on its own.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class InboxCountTest {
    private val alice = Did("did:plc:alice")
    private val club = Did("did:plc:club")

    /** Methods answered with a server error, and how often each was asked. */
    private val failing: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val asked = CopyOnWriteArrayList<String>()
    private var unread = """{"count":3,"any":true}"""
    private val reports = 2

    private fun http(dispatcher: CoroutineDispatcher) =
        HttpClient(
            MockEngine(
                MockEngineConfig().apply {
                    this.dispatcher = dispatcher
                    addHandler { request ->
                        val method = request.url.encodedPath.removePrefix("/xrpc/")
                        asked += method
                        val json = headersOf("Content-Type", "application/json")
                        if (method in failing)
                            return@addHandler respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                        val body = answer(method, request.url.parameters["collection"])
                        if (body == null) respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                        else respond(body, headers = json)
                    }
                },
            ),
        )

    private fun answer(method: String, collection: String?): String? =
        when (method) {
            "com.atproto.server.getServiceAuth" -> """{"token":"service-jwt"}"""
            Nsid.GRAPH_GET_FOLLOW_REQUESTS ->
                """{"requests":[{"did":"did:plc:bob","handle":"bob.test"},{"did":"did:plc:carol","handle":"carol.test"}]}"""
            Nsid.FEED_GET_ACTIVITY_INVITES -> """{"invites":[$INVITE]}"""
            "com.atproto.space.listWriters" -> """{"repos":[$WRITER]}"""
            "com.atproto.space.getDelegationToken" -> """{"token":"delegation"}"""
            "com.atproto.space.authorizeSpaceSync" -> """{"credential":"${jwt()}"}"""
            NotifyInbox.NSID,
            NotifyClub.NSID -> "{}"
            "com.atproto.space.listRecords" ->
                if (collection == Nsid.ATGRP_INVITE) """{"records":[$CLUB_INVITE]}""" else """{"records":[]}"""
            Nsid.CLUB_GET_CLUB_VIEWS -> """{"clubs":[${clubView(club.value)}]}"""
            Nsid.ATGRP_MOD_QUERY_SUBJECTS ->
                """{"subjects":[${List(reports) { """{"subject":"at://did:plc:x/y/$it","status":"open",$AT}""" }.joinToString(",")}]}"""
            Nsid.NOTIFICATION_GET_UNREAD_COUNT -> unread
            Nsid.NOTIFICATION_LIST_NOTIFICATIONS ->
                """{"items":[],"seenAt":"2026-12-22T00:00:00Z","clubs":{"updates":[],"approved":[${clubView(club.value)},""" +
                    """${clubView("did:plc:bird")}]}}"""
            "com.atproto.space.deleteRecord" -> "{}"
            "com.atproto.space.putRecord" -> """{"uri":"at://did:plc:alice/x/self","cid":"bafyx"}"""
            else -> if (method.startsWith("/did:plc:")) didDocument(method.removePrefix("/")) else null
        }

    private fun clubView(did: String) =
        """{"did":"$did","handle":"club.test","displayName":"Lone Peak Riders","sports":[],"kind":"club",""" +
            """"joinPolicy":"invite","visibility":"public","memberCount":3,"access":"full"}"""

    private fun didDocument(did: String) =
        """{"id":"$did","alsoKnownAs":["at://x.test"],"verificationMethod":[],"service":[{"id":"#atproto_pds",""" +
            """"type":"AtprotoPersonalDataServer","serviceEndpoint":"http://${if (did == club.value) "host" else "pds"}.test"}]}"""

    private fun jwt(): String {
        val b64 = Base64.getUrlEncoder().withoutPadding()
        val now = Clock.System.now().epochSeconds
        val claims = b64.encodeToString("""{"iat":$now,"exp":${now + 3600}}""".toByteArray())
        return "${b64.encodeToString("""{"alg":"ES256K"}""".toByteArray())}.$claims.c2ln"
    }

    private lateinit var session: TestSession
    private lateinit var requests: FollowRequestsRepository
    private lateinit var clubs: ClubRepository

    private suspend fun TestScope.count(): InboxCount {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val http = http(dispatcher)
        session = signedInTestSession(http, did = alice, queryContext = dispatcher)
        val sessions = testClubSessions(session.db)
        sessions.save(alice, club, clubSession())
        clubs = testClubRepository(session, http, sessions = sessions)
        val clients = session.clients
        requests = FollowRequestsRepository(clients, OutboxWriter(session.db, clients, Clock.System), Clock.System)
        val over = FakeAthletePds.athleteSession(session.db, clients)
        return InboxCount(
            requests,
            ActivityInvitesRepository(session.db, clients, over.activities, over.feed, Clock.System, Logger),
            clubs,
            testClubModerationRepository(session, http, sessions = sessions, clubs = clubs),
            InboxRepository(session.db, clients, over.inboxSeen),
            Logger,
        )
    }

    private suspend fun clubSession() =
        OAuthSession(
            did = club,
            handle = Handle("club.test"),
            pdsUrl = "http://host.test",
            issuer = "http://host.test",
            tokenEndpoint = "http://host.test/oauth/token",
            accessToken = "club-at",
            refreshToken = "club-rt",
            expiresAt = Clock.System.now() + 1.hours,
            scope = AppScopes.CLUB_SCOPE,
            dpopKey = DpopKey.generate().serialize(),
        )

    private fun TestScope.settle() {
        advanceTimeBy(1.seconds)
        runCurrent()
    }

    private fun item(at: Instant, isNew: Boolean = true) =
        NotificationItem(
            reason = NotificationReason.MENTION,
            comment =
                CommentView(
                    uri = AtUri("at://did:plc:bob/${Nsid.FEED_COMMENT}/3kc"),
                    cid = Cid("bafycomment"),
                    author = ProfileViewBasic(did = Did("did:plc:bob"), handle = Handle("bob.test")),
                    text = "Nice @alice",
                    createdAt = at,
                ),
            subject =
                NotificationSubject.Post(
                    AtUri("at://$alice/${Nsid.FEED_POST}/3kp"),
                    author = ProfileViewBasic(did = alice, handle = Handle("alice.test")),
                ),
            at = at,
            isNew = isNew,
        )

    @Test
    fun everyPartIsCountedAndAnswersAndSeeingChangeItAtOnce() = runTest {
        val count = count()
        backgroundScope.launch { count.run(MutableStateFlow(true)) }
        settle()
        val all = InboxCounts(followRequests = 2, activityInvites = 1, clubInvites = 1, clubReports = 2, new = 3, anyListed = true)
        assertEquals(all, count.counts.value)
        assertEquals(6, count.counts.value.waiting)
        assertEquals(9, count.counts.value.total)

        requests.approve(Did("did:plc:bob"))
        runCurrent()
        assertEquals(all.copy(followRequests = 1), count.counts.value)

        count.seen(listOf(item(Instant.parse("2026-12-23T12:00:00Z"))))
        runCurrent()
        assertEquals(all.copy(followRequests = 1, new = 0), count.counts.value)
        assertEquals(Instant.parse("2026-12-23T12:00:00Z").toEpochMilliseconds(), session.db.inboxSeen().get(alice.value)?.seenAt)
    }

    @Test
    fun seeingNothingNewWritesNothing() = runTest {
        val count = count()
        count.seen(emptyList())
        count.seen(listOf(item(Instant.parse("2026-12-23T12:00:00Z"), isNew = false)))
        assertEquals(null, session.db.inboxSeen().get(alice.value))
    }

    @Test
    fun aPartThatFailsLeavesTheOthersAndStaysAsItWas() = runTest {
        val parts =
            mapOf(
                Nsid.GRAPH_GET_FOLLOW_REQUESTS to InboxCounts(followRequests = 2),
                Nsid.FEED_GET_ACTIVITY_INVITES to InboxCounts(activityInvites = 1),
                Nsid.CLUB_GET_CLUB_VIEWS to InboxCounts(clubInvites = 1),
                Nsid.ATGRP_MOD_QUERY_SUBJECTS to InboxCounts(clubReports = 2),
                Nsid.NOTIFICATION_GET_UNREAD_COUNT to InboxCounts(new = 3),
            )
        for ((method, part) in parts) {
            failing.clear()
            failing += method
            val foreground = MutableStateFlow(true)
            val count = count()
            val running = backgroundScope.launch { count.run(foreground) }
            settle()
            assertEquals(9 - part.total, count.counts.value.total, "$method failed")

            failing.clear()
            foreground.value = false
            settle()
            foreground.value = true
            settle()
            assertEquals(9, count.counts.value.total, "read again on return")

            failing += parts.keys
            advanceTimeBy(InboxCount.EVERY)
            settle()
            assertEquals(9, count.counts.value.total, "everything stays as last read")
            running.cancel()
        }
    }

    @Test
    fun aClubThatApprovedThemWaitsUntilItsOpened() = runTest {
        unread = """{"count":1,"any":true,"waitingClubs":2}"""
        val count = count()
        backgroundScope.launch { count.run(MutableStateFlow(true)) }
        settle()
        assertEquals(2, count.counts.value.approvedClubs)
        assertEquals(8, count.counts.value.waiting)

        count.openedApprovedClub()
        runCurrent()
        assertEquals(1, count.counts.value.approvedClubs)

        count.approvedClubs(0)
        count.openedApprovedClub()
        runCurrent()
        assertEquals(0, count.counts.value.approvedClubs, "never below none")
    }

    /** The AppView counts a club until it has read that they joined, wherever they did. */
    @Test
    fun aClubJoinedHereIsntCountedWhileTheAppViewStillDoes() = runTest {
        unread = """{"count":1,"any":true,"waitingClubs":2}"""
        val count = count()
        backgroundScope.launch { count.run(MutableStateFlow(true)) }
        settle()
        assertEquals(2, count.counts.value.approvedClubs)

        clubs.confirm(club)
        settle()
        assertEquals(1, count.counts.value.approvedClubs)
        advanceTimeBy(InboxCount.EVERY)
        settle()
        assertEquals(1, count.counts.value.approvedClubs, "read again")
    }

    /** The AppView may read that their confirmation went before it reads that the club let them go. */
    @Test
    fun aClubLeftHereIsntCountedAsApproved() = runTest {
        unread = """{"count":1,"any":true,"waitingClubs":2}"""
        val count = count()
        backgroundScope.launch { count.run(MutableStateFlow(true)) }
        settle()
        clubs.unconfirm(club)
        settle()
        assertEquals(1, count.counts.value.approvedClubs)
    }

    @Test
    fun aClubOpenedButNotJoinedWaitsAgain() = runTest {
        val count = count()
        backgroundScope.launch { count.run(MutableStateFlow(true)) }
        settle()
        count.approvedClubs(2)
        count.openedApprovedClub()
        count.approvedClubsWaitAgain(2)
        runCurrent()
        assertEquals(2, count.counts.value.approvedClubs)
        count.approvedClubs(3)
        count.approvedClubsWaitAgain(2)
        runCurrent()
        assertEquals(3, count.counts.value.approvedClubs, "more were counted since")
    }

    @Test
    fun aClubsUpdateIsSeenWithTheList() = runTest {
        val count = count()
        val noon = Instant.parse("2026-12-23T12:00:00Z")
        val update =
            ClubEventUpdate(
                ClubEventChange.CANCELLED,
                uri = AtUri("at://$club/${Nsid.CALENDAR_EVENT}/3ke"),
                club = club,
                clubName = "Lone Peak Riders",
                name = "Dawn patrol",
                startsAt = noon + 20.hours,
                endsAt = noon + 21.hours,
                timeZone = "America/Denver",
                at = noon,
                isNew = true,
            )
        count.seen(listOf(item(noon - 1.hours, isNew = false)), listOf(update))
        assertEquals(noon.toEpochMilliseconds(), session.db.inboxSeen().get(alice.value)?.seenAt)
    }

    @Test
    fun itReadsEveryFiveMinutesInFrontAndNeverBehind() = runTest {
        val count = count()
        val foreground = MutableStateFlow(true)
        fun reads() = asked.count { it == Nsid.NOTIFICATION_GET_UNREAD_COUNT }
        backgroundScope.launch { count.run(foreground) }
        settle()
        assertEquals(1, reads())
        advanceTimeBy(5.minutes)
        settle()
        assertEquals(2, reads())

        foreground.value = false
        advanceTimeBy(60.minutes)
        settle()
        assertEquals(2, reads())

        unread = """{"count":100,"more":true,"any":true}"""
        foreground.value = true
        advanceTimeBy(1.milliseconds)
        settle()
        assertEquals(3, reads())
        assertEquals(true, count.counts.value.more)
    }

    private companion object {
        const val AT = """"createdAt":"2026-12-20T08:00:00Z","updatedAt":"2026-12-20T08:00:00Z""""
        const val WRITER = """{"${'$'}type":"com.atproto.space.defs#repoWrite","repo":"did:plc:club","repoRev":"3k","spaceRev":"3k"}"""
        const val CLUB_INVITE =
            """{"collection":"org.atgrp.invite","rkey":"3kinvite","cid":"bafyinvite","value":{"${'$'}type":"org.atgrp.invite","createdAt":"2026-12-20T08:00:00Z"}}"""
        val INVITE =
            """{"uri":"at://did:plc:dan/${Nsid.FEED_ACTIVITY_INVITE}/3kd","activity":"at://did:plc:dan/${Nsid.FEED_ACTIVITY}/3kd",""" +
                """"inviter":{"did":"did:plc:dan","handle":"dan.test"},"createdAt":"2026-12-20T08:00:00Z",""" +
                """"record":{"${'$'}type":"${Nsid.FEED_ACTIVITY}","sport":"ride","startedAt":"2026-12-20T07:00:00Z",""" +
                """"elapsedTime":3600,"createdAt":"2026-12-20T08:00:00Z"}}"""
    }
}
