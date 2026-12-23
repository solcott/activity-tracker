package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.SegmentBoardEfforts
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.appview.segments.CourseGrantDecisions
import io.github.solcott.activitytracker.appview.segments.StewardshipDecision
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetSegmentMayors
import io.github.solcott.activitytracker.lexicon.app.LeaderboardEntry
import io.github.solcott.activitytracker.lexicon.app.MayorPeriod
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/**
 * Race efforts on the boards (segments/segment-leaderboards): efforts started inside the window of a race whose course grant was approved
 * count on every board as any effort does, are marked on the leaderboard for viewers who may see their start time, and a viewer of a raced
 * segment's leaderboard may hide them.
 *
 * Carol's segment `3ks` is the course of Wasatch Trail Series' race two days ago, 06:00 to 10:00 UTC. Activities on race day start at
 * 07:00; everyday ones a week before.
 */
class RaceEffortsTest : SegmentTestBase() {
    private val dave = "did:plc:davy"
    private val erin = "did:plc:erin"
    private val club = "did:plc:wasatch"
    private val raceDay: LocalDate = LocalDate.now(ZoneOffset.UTC).minusDays(2)
    private val windowStart = Instant.parse("${raceDay}T06:00:00Z")
    private val windowEnd = Instant.parse("${raceDay}T10:00:00Z")
    private val event = raceEventOf(club)
    private val course = segmentUri("3ks", carol)
    private val grants = CourseGrantDecisions(db, ClubDomains.ANY, MutableClock(windowStart - 1.days))

    private fun series() = runBlocking { db.tx { raceClub(club) } }

    private fun race(status: String? = null) = runBlocking {
        db.tx { raceAskingForAGrant(club, listOf(course), windowStart, windowEnd, indexer.segmentJobs, status = status) }
    }

    private fun approveRace() = runBlocking {
        val seen = grants.entry(event)?.seen
        assertEquals(StewardshipDecision.Done, grants.approve(event, "did:plc:operator", seen))
    }

    /** [did]'s activity [rkey], run at [speed] m/s, on race day inside the window, or a week before. */
    private fun effort(did: String, rkey: String, speed: Double, raced: Boolean, tier: String = Visibility.PUBLIC) {
        matching(true, did)
        val day = if (raced) raceDay else raceDay.minusDays(7)
        activity(rkey, tier = tier, did = did, startedAt = "${day}T07:00:00Z")
        track(rkey, did = did, speed = speed)
    }

    private fun matchActive() {
        match()
        runBlocking { db.tx { Segments.update({ Segments.uri eq course }) { it[status] = SegmentStatus.ACTIVE } } }
    }

    private fun ApplicationTestBuilder.start() = application { appView(config, db, verifier) }

    private suspend fun HttpClient.board(viewer: String? = null, hidden: Boolean = false, segment: String = course) =
        xrpcOk(
            GetSegmentLeaderboard.method,
            mapOf("segment" to segment) + (if (hidden) mapOf("raceEfforts" to "hidden") else emptyMap()),
            viewer,
        )

    private val List<LeaderboardEntry>.places
        get() = map { it.athlete.did.value to it.rank }

    private val List<LeaderboardEntry>.marked
        get() = filter { it.race == true }.map { it.athlete.did.value }

    /** Maya (alice) races fastest and has a slower everyday time; bob, carol and dave have only everyday times between. */
    private fun field() {
        segment("3ks", did = carol)
        series()
        race()
        effort(alice, "3kr", speed = 8.0, raced = true)
        effort(alice, "3ke", speed = 4.5, raced = false)
        effort(bob, "3kb", speed = 7.0, raced = false)
        effort(carol, "3kc", speed = 6.0, raced = false)
        effort(dave, "3kd", speed = 5.0, raced = false)
    }

    @Test
    fun raceEffortsCountOnEveryBoardAreMarkedAndCanBeHidden() = testApplication {
        start()
        field()
        approveRace()
        matchActive()

        client.board(bob).let {
            assertEquals(listOf(alice to 1, bob to 2, carol to 3, dave to 4), it.entries.places, "Race day counts")
            assertEquals(true, it.raced, "Raced segment")
            assertEquals(listOf(alice), it.entries.marked, "Marked, naming no race")
        }
        client.board(bob, hidden = true).let {
            assertEquals(listOf(bob to 1, carol to 2, dave to 3, alice to 4), it.entries.places, "Hiding: Maya 4th, the others move up")
            assertEquals(emptyList(), it.entries.marked)
        }
        assertEquals(alice to 4, client.board(alice, hidden = true).viewer?.let { it.athlete.did.value to it.rank }, "her own place too")
        assertEquals(
            listOf(alice, bob, carol, dave).toSet(),
            client
                .xrpcOk(
                    GetSegmentMayors.method,
                    mapOf("segment" to course, "period" to MayorPeriod.LAST_90_DAYS),
                    bob,
                )
                .entries
                .map { it.athlete.did.value }
                .toSet(),
            "Mayors count race efforts",
        )
        assertEquals(
            HttpStatusCode.BadRequest,
            client.get("/xrpc/${GetSegmentLeaderboard.NSID}?segment=${course.encodeURLParameter()}&raceEfforts=x").status,
        )
    }

    @Test
    fun anOrdinarySegmentAndARaceWithNoGrantMarkNothing() = testApplication {
        start()
        field()
        matchActive()
        client.board(bob).let {
            assertNull(it.raced, "Ordinary segment: no chip")
            assertEquals(emptyList(), it.entries.marked, "No grant")
        }
        assertEquals(listOf(alice to 1, bob to 2, carol to 3, dave to 4), client.board(bob, hidden = true).entries.places)
    }

    @Test
    fun aRevokedGrantOrACancelledRaceUnmarksItsEfforts() = testApplication {
        start()
        field()
        approveRace()
        matchActive()
        race(status = CalendarEventStatus.CANCELLED)
        assertEquals(emptyList(), client.board(bob).entries.marked, "cancelled")
        race()
        assertEquals(listOf(alice), client.board(bob).entries.marked)
        runBlocking { grants.revoke(event, "did:plc:operator", grants.entry(event)?.seen) }
        assertEquals(emptyList(), client.board(bob).entries.marked, "Grant revoked")
        assertTrue(runBlocking { db.tx { SegmentBoardEfforts.selectAll().all { it[SegmentBoardEfforts.raceTier] == null } } })
    }

    @Test
    fun aRaceEffortWhoseStartTimeIsHiddenIsAnOrdinaryEffortToOthers() = testApplication {
        start()
        segment("3ks", did = carol)
        series()
        race()
        approveRace()
        effort(erin, "3kx", speed = 8.0, raced = true)
        // Erin's Start time is Only me: the exact start lives in her self tier's details record.
        put(
            erin,
            Nsid.FEED_ACTIVITY_DETAILS,
            "3kx",
            """{"activity":"${activityUri("3kx", erin)}","startedAt":"${raceDay}T07:00:00Z","createdAt":"2026-10-05T08:00:00Z"}""",
            Visibility.SELF,
        )
        effort(bob, "3kb", speed = 7.0, raced = false)
        matchActive()
        client.board(bob).let {
            assertEquals(listOf(erin to 1, bob to 2), it.entries.places)
            assertEquals(emptyList(), it.entries.marked, "Start time hidden: unmarked")
        }
        assertEquals(listOf(erin to 1, bob to 2), client.board(bob, hidden = true).entries.places, "and kept when hidden")
        assertEquals(listOf(erin), client.board(erin).entries.marked, "Erin knows her own")
        assertNull(client.board().entries.marked.firstOrNull(), "signed out, unmarked")
    }

    /** When [did]'s efforts are stored as started, on her segment efforts and on the board rows race boards read. */
    private fun startsOf(did: String): Set<Instant> = runBlocking {
        db.tx {
            (SegmentEfforts.selectAll().where { SegmentEfforts.authorDid eq did }.map { it[SegmentEfforts.startedAt] } +
                    SegmentBoardEfforts.selectAll()
                        .where { SegmentBoardEfforts.authorDid eq did }
                        .map { it[SegmentBoardEfforts.startedAt] })
                .map(Instant::fromEpochMilliseconds)
                .toSet()
        }
    }

    @Test
    fun anEffortsStartFollowsTheRecordsWhenStartTimeIsHiddenOrShownAgain() {
        segment("3ks", did = carol)
        effort(erin, "3kx", speed = 8.0, raced = true)
        matchActive()
        val shown = startsOf(erin)
        assertTrue(shown.isNotEmpty() && shown.all { it >= windowStart && it < windowEnd }, "$shown in the window")

        // Start time to Only me: the exact start moves to her self tier, and her record keeps the local day's midnight (UTC+2).
        put(
            erin,
            Nsid.FEED_ACTIVITY_DETAILS,
            "3kx",
            """{"activity":"${activityUri("3kx", erin)}","startedAt":"${raceDay}T07:00:00Z","createdAt":"2026-10-05T08:00:00Z"}""",
            Visibility.SELF,
        )
        activity("3kx", did = erin, startedAt = "${raceDay.minusDays(1)}T22:00:00Z")
        match()
        val hidden = startsOf(erin)
        assertTrue(hidden.isNotEmpty() && hidden.all { it < windowStart }, "$hidden no longer tells when she started")

        activity("3kx", did = erin, startedAt = "${raceDay}T07:00:00Z")
        match()
        assertEquals(shown, startsOf(erin), "shown again")
    }

    @Test
    fun effortsStoredAtAnotherStartAreRedatedOnStart() {
        segment("3ks", did = carol)
        effort(erin, "3kx", speed = 8.0, raced = true)
        effort(dave, "3ky", speed = 7.0, raced = true)
        matchActive()
        val right = startsOf(erin)
        val daves = startsOf(dave)
        val fetches = fetched.size
        runBlocking { matcher.redateEfforts() }
        match()
        assertEquals(fetches, fetched.size, "nothing to match again while every start is right")

        // As left by a Start time hidden before that matched the activity again.
        runBlocking {
            db.tx {
                SegmentEfforts.update({ SegmentEfforts.authorDid eq erin }) { it[startedAt] = 0L }
                SegmentBoardEfforts.update({ SegmentBoardEfforts.authorDid eq erin }) { it[startedAt] = 0L }
            }
            matcher.redateEfforts()
        }
        match()
        assertEquals(right, startsOf(erin))
        assertEquals(daves, startsOf(dave))
        assertEquals(fetches + 1, fetched.size, "only hers is matched again")
    }
}
