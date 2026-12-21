package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.labels.LabelStore
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetActivitySegments
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLeaderboard
import io.github.solcott.activitytracker.lexicon.app.LeaderboardEntry
import io.github.solcott.activitytracker.lexicon.app.LeaderboardPeriod
import io.github.solcott.activitytracker.lexicon.app.NotRanked
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.client.HttpClient
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.update

/**
 * `getSegmentLeaderboard`, and ranks on `getActivitySegments` (segments/segment-leaderboards, segments/segment-efforts): one best effort
 * per athlete, ranked over the whole board, only among the efforts each viewer may see, without athletes who hide, excluded activities or
 * implausibly fast efforts.
 */
class SegmentLeaderboardsTest : SegmentTestBase() {
    private val dave = "did:plc:davy"

    /** [did]'s activity [rkey] at [tier], ridden along [straight] at [speed] m/s and matched later: 1000 / [speed] seconds. */
    @Suppress("LongParameterList") // The fields a test varies.
    private fun effort(
        did: String,
        rkey: String,
        speed: Double = 5.0,
        tier: String = Visibility.PUBLIC,
        sport: String = "run",
        subSport: String? = null,
        startedAt: String = "2026-10-05T23:30:00Z",
        excluded: Boolean = false,
    ) {
        matching(true, did)
        activity(rkey, tier = tier, sport = sport, subSport = subSport, did = did, startedAt = startedAt)
        track(rkey, did = did, speed = speed, excluded = excluded)
    }

    /** Matches what's queued, then marks [rkey] (Carol's) active, whoever rode it. */
    private fun matchActive(rkey: String = "3ks", did: String = carol) {
        match()
        runBlocking { db.tx { Segments.update({ Segments.uri eq segmentUri(rkey, did) }) { it[status] = SegmentStatus.ACTIVE } } }
    }

    private fun ApplicationTestBuilder.start() = application { appView(config, db, verifier) }

    private suspend fun HttpClient.board(viewer: String? = null, vararg params: Pair<String, String>) =
        xrpcOk(GetSegmentLeaderboard.method, mapOf("segment" to segmentUri("3ks", carol)) + params, viewer)

    /** [did]'s leaderboard brackets, as their client writes them to `self` once they choose bracket boards. */
    private fun brackets(did: String, age: String? = null, weight: String? = null, gender: String? = null) =
        spaceWrite(
            self(did),
            Nsid.ACTOR_LEADERBOARD_BRACKETS,
            "self",
            """{"${'$'}type":"${Nsid.ACTOR_LEADERBOARD_BRACKETS}",""" +
                age?.let { """"ageGroup":"$it",""" }.orEmpty() +
                weight?.let { """"weightClass":"$it",""" }.orEmpty() +
                gender?.let { """"gender":"$it",""" }.orEmpty() +
                """"updatedAt":"2026-10-22T12:00:00Z"}""",
        )

    private val List<LeaderboardEntry>.places
        get() = map { it.athlete.did.value to it.rank }

    /** A trail along [straight], so the segments on it are listed on its Trail page. */
    private fun trail() =
        commit(
            importer,
            Nsid.FEED_PATH,
            "anns",
            """{"name":"Ann's","kind":"trail","lines":["${lineOf(straight)}"],"source":"osm","license":"ODbL-1.0",""" +
                """"createdAt":"2026-10-01T00:00:00Z"}""",
        )

    /** The leaders `getPath` gives [viewer] on the trail, by segment URI. */
    private suspend fun HttpClient.leaders(viewer: String? = null) =
        xrpcOk(GetPath.method, mapOf("uri" to "at://$importer/${Nsid.FEED_PATH}/anns"), viewer).leaders.associateBy { it.segment.value }

    @Test
    fun aTrailsLeadersAreItsBoardsFirstAndTheViewersOwn() = testApplication {
        start()
        trail()
        segment("3ks", did = carol)
        effort(carol, "3kc", speed = 8.0)
        effort(alice, "3ka", speed = 5.0)
        effort(bob, "3kb", speed = 4.0)
        block(bob, carol)
        matchActive()

        for (viewer in listOf(null, alice, bob, carol)) {
            val board = client.board(viewer)
            val leader = client.leaders(viewer).getValue(segmentUri("3ks", carol))
            assertEquals(board.board, leader.board, "to $viewer")
            assertEquals(board.entries.first(), leader.leader, "to $viewer")
            assertEquals(board.viewer, leader.viewer, "to $viewer")
        }
        assertEquals(
            alice,
            client.leaders(bob).getValue(segmentUri("3ks", carol)).leader.athlete.did.value,
            "Carol blocked, so Alice leads",
        )
        assertEquals(alice to 2, client.leaders(alice).getValue(segmentUri("3ks", carol)).viewer?.let { it.athlete.did.value to it.rank })
        assertNull(client.leaders().getValue(segmentUri("3ks", carol)).viewer, "signed out")
    }

    @Test
    fun aTrailsLeaderSkipsWhoHidesAndExcludedEfforts() = testApplication {
        start()
        trail()
        segment("3ks", did = carol)
        effort(alice, "3ka", speed = 8.0)
        effort(bob, "3kb", speed = 7.0, excluded = true)
        effort(dave, "3kd", speed = 5.0)
        spaceWrite(
            self(alice),
            Nsid.ACTOR_SEGMENT_PREFS,
            "self",
            """{"matching":true,"hideFromLeaderboards":true,"updatedAt":"2026-10-15T12:00:00Z"}""",
        )
        matchActive()

        val leader = client.leaders(alice).getValue(segmentUri("3ks", carol))
        assertEquals(dave to 1, leader.leader.athlete.did.value to leader.leader.rank)
        assertNull(leader.viewer, "hidden from her own board too")
    }

    /** A signed-out segment or trail page (segments/signed-out-segment-pages) ranks only what a stranger may see. */
    @Test
    fun signedOutBoardsAndTrailLeadersRankPublicEffortsOfServedAthletes() = testApplication {
        start()
        trail()
        segment("3ks", did = carol)
        effort(alice, "3ka", speed = 9.0, tier = Visibility.FOLLOWERS)
        effort(bob, "3kb", speed = 8.0)
        effort(dave, "3kd", speed = 5.0)
        follow(carol, alice)
        commit(bob, Nsid.ACTOR_PROFILE, "self", """{"displayName":"b","hideWhenSignedOut":true}""")
        matchActive()

        assertEquals(listOf(dave to 1), client.board().entries.places, "Alice's is Followers, Bob opted out")
        val leader = client.leaders().getValue(segmentUri("3ks", carol))
        assertEquals(dave, leader.leader.athlete.did.value)
        assertNull(leader.viewer)
        assertEquals(listOf(alice to 1, bob to 2, dave to 3), client.board(carol).entries.places, "signed in, nothing changes")
    }

    @Test
    fun aProposedSegmentOnATrailHasNoLeader() = testApplication {
        start()
        trail()
        segment("3ks", did = carol)
        effort(alice, "3ka")
        match()

        assertEquals(emptyMap(), client.leaders(alice))
    }

    @Test
    fun oneBestPerAthleteFastestFirstWithSharedRanks() = testApplication {
        start()
        segment("3ks", did = carol)
        effort(carol, "3kc", speed = 8.0)
        effort(alice, "3ka", speed = 5.0)
        effort(alice, "3kb", speed = 4.0)
        // Bob ties Alice, a day earlier, so he's listed first.
        effort(bob, "3kb", speed = 5.0, startedAt = "2026-10-04T23:30:00Z")
        effort(dave, "3kd", speed = 4.0)
        matchActive()

        val board = client.board()
        assertEquals(listOf(carol to 1, bob to 2, alice to 2, dave to 4), board.entries.places)
        assertEquals(activityUri("3ka"), board.entries[2].effort.activity.value, "Alice's fastest")
        assertEquals("2026-10-06", board.entries[2].effort.startedOn)
        assertNull(board.viewer)
        assertNull(board.cursor)
        assertEquals(alice to 2, client.board(alice).viewer?.let { it.athlete.did.value to it.rank })
    }

    @Test
    fun pagesKeepCountingRanksAndTheViewersPlace() = testApplication {
        start()
        segment("3ks", did = carol)
        effort(carol, "3kc", speed = 8.0)
        effort(bob, "3kb", speed = 5.0)
        effort(alice, "3ka", speed = 5.0)
        effort(dave, "3kd", speed = 4.0)
        matchActive()

        val first = client.board(null, "limit" to "2")
        assertEquals(2, first.entries.size)
        assertEquals(1, first.entries[0].rank)
        val second = client.board(null, "limit" to "2", "cursor" to first.cursor!!)
        assertEquals(listOf(2, 4), second.entries.map { it.rank }, "a tie split across pages keeps its rank")
        val firstDids = first.entries.map { it.athlete.did.value }.toSet()
        assertEquals(setOf(alice, bob, dave) - firstDids, second.entries.map { it.athlete.did.value }.toSet())

        val carols = client.board(carol, "limit" to "1")
        assertEquals(carol to 1, carols.viewer?.let { it.athlete.did.value to it.rank })
        val alices = client.board(alice, "limit" to "1")
        assertEquals(listOf(carol), alices.entries.map { it.athlete.did.value })
        assertEquals(alice to 2, alices.viewer?.let { it.athlete.did.value to it.rank }, "her place, off the page")
    }

    @Test
    fun onlyActiveSegmentsHaveBoards() = testApplication {
        start()
        segment("3ks", did = carol)
        effort(alice, "3ka")
        match()

        assertEquals(emptyList(), client.board(alice).entries, "proposed")
        assertNull(client.board(alice).viewer)
        assertEquals(
            "NotFound",
            client.xrpcError(GetSegmentLeaderboard.method, mapOf("segment" to segmentUri("3kz", carol))),
        )
    }

    @Test
    fun badRequestsAreRefused() = testApplication {
        start()
        segment("3ks", did = carol)
        matchActive()
        val segment = segmentUri("3ks", carol)
        val method = GetSegmentLeaderboard.method
        assertEquals("InvalidRequest", client.xrpcError(method, mapOf("segment" to segment, "scope" to "following")))
        assertEquals("InvalidRequest", client.xrpcError(method, mapOf("segment" to segment, "period" to "decade"), alice))
        assertEquals("InvalidRequest", client.xrpcError(method, mapOf("segment" to segment, "scope" to "club"), alice))
        assertEquals("InvalidRequest", client.xrpcError(method, mapOf("segment" to segment, "ageGroup" to "40-49")))
        assertEquals("InvalidRequest", client.xrpcError(method, mapOf("segment" to segment, "weightClass" to "60-70")))
        assertEquals("InvalidRequest", client.xrpcError(method, mapOf("segment" to segment, "gender" to "other")))
        assertEquals("InvalidRequest", client.xrpcError(method, mapOf("segment" to segment, "board" to "road")))
    }

    @Test
    fun theFollowingScopeHoldsTheViewerAndWhoTheyFollow() = testApplication {
        start()
        segment("3ks", did = carol)
        effort(carol, "3kc", speed = 8.0)
        effort(alice, "3ka", speed = 5.0)
        effort(bob, "3kb", speed = 4.0)
        follow(bob, alice)
        // Dave asks for approval; Bob's follow of him is pending.
        commit(dave, Nsid.ACTOR_PROFILE, "self", """{"followPolicy":"approve","createdAt":"2026-10-01T09:00:00Z"}""")
        follow(bob, dave)
        effort(dave, "3kd", speed = 9.0)
        matchActive()

        val board = client.board(bob, "scope" to "following")
        assertEquals(listOf(alice to 1, bob to 2), board.entries.places)
        assertEquals(bob to 2, board.viewer?.let { it.athlete.did.value to it.rank })
    }

    @Test
    fun bracketBoardsListOnlyAthletesInEveryBracket() = testApplication {
        start()
        segment("3ks", did = carol)
        effort(carol, "3kc", speed = 9.0)
        effort(alice, "3ka", speed = 8.0)
        effort(dave, "3kd", speed = 6.0)
        effort(bob, "3kb", speed = 5.0)
        brackets(alice, age = "35-44", weight = "55-64", gender = "female")
        brackets(dave, age = "45-54", gender = "female")
        brackets(bob, age = "35-44", weight = "75-84", gender = "male")
        matchActive()

        assertEquals(listOf(carol to 1, alice to 2, dave to 3, bob to 4), client.board().entries.places, "unfiltered: everyone")
        assertEquals(listOf(alice to 1, bob to 2), client.board(null, "ageGroup" to "35-44").entries.places, "Carol has no brackets")
        assertEquals(listOf(alice to 1, dave to 2), client.board(null, "gender" to "female").entries.places)
        assertEquals(listOf(alice to 1), client.board(null, "gender" to "female", "weightClass" to "55-64").entries.places)
        assertEquals(emptyList(), client.board(null, "weightClass" to "65-74").entries.places, "Dave gave no weight")

        val bobs = client.board(bob, "ageGroup" to "35-44", "limit" to "1")
        assertEquals(bob to 2, bobs.viewer?.let { it.athlete.did.value to it.rank }, "ranked within the bracket")
        assertNull(client.board(bob, "gender" to "female").viewer, "not in the bracket")

        // Turning brackets off takes Alice off every filtered board.
        runBlocking { indexer.spaceDelete(self(alice), Nsid.ACTOR_LEADERBOARD_BRACKETS, "self") }
        assertEquals(listOf(bob to 1), client.board(null, "ageGroup" to "35-44").entries.places)
    }

    @Test
    fun eachActivityTypeHasItsOwnBoard() = testApplication {
        start()
        segment("3ks", did = carol, sport = "ride")
        effort(alice, "3ka", speed = 9.0, sport = "ride", subSport = SubSport.E_MOUNTAIN)
        effort(bob, "3kb", speed = 7.0, sport = "ride")
        effort(bob, "3kc", speed = 6.0, sport = "ride")
        effort(dave, "3kd", speed = 8.0, sport = "handcycle")
        matchActive()

        val default = client.board()
        assertEquals(listOf(bob to 1), default.entries.places, "the busiest type, ride")
        assertEquals("ride", default.board)
        assertEquals(listOf("ride", "eBike", "handcycle"), default.boards, "most first, ties by token")
        assertEquals(listOf(alice to 1), client.board(null, "board" to "eBike").entries.places)
        assertEquals(listOf(dave to 1), client.board(null, "board" to "handcycle").entries.places)
    }

    /** Running a section (segments/whitewater-sections): a whitewater activity gets an effort on a paddle segment, on its own board. */
    @Test
    fun runningASection() = testApplication {
        start()
        segment("3ks", did = carol, sport = "paddle")
        effort(alice, "3ka", speed = 3.0, sport = "whitewater")
        effort(bob, "3kb", speed = 2.5, sport = "kayak")
        matchActive()

        assertEquals(setOf(activityUri("3ka"), activityUri("3kb", bob)), efforts().map { it.activity }.toSet())
        val whitewater = client.board(null, "board" to "whitewater")
        assertEquals(listOf(alice to 1), whitewater.entries.places)
        assertEquals(setOf("whitewater", "kayak"), whitewater.boards.toSet())
    }

    @Test
    fun theTypeListIgnoresPeriodScopeAndBrackets() = testApplication {
        start()
        segment("3ks", did = carol)
        effort(alice, "3ka")
        effort(bob, "3kb", sport = "walk")
        matchActive()

        val filtered = client.board(alice, "scope" to "following", "ageGroup" to "35-44", "board" to "walk")
        assertEquals(emptyList(), filtered.entries)
        assertEquals("walk", filtered.board)
        assertEquals(listOf("run", "walk"), filtered.boards)
    }

    @Test
    fun aRequestedTypeWithNoEffortsIsServedAndListed() = testApplication {
        start()
        segment("3ks", did = carol)
        effort(alice, "3ka")
        matchActive()

        val hike = client.board(null, "board" to "hike")
        assertEquals(emptyList(), hike.entries)
        assertEquals("hike", hike.board)
        assertEquals(listOf("run", "hike"), hike.boards)
    }

    @Test
    fun anEmptySegmentNamesNoBoard() = testApplication {
        start()
        segment("3ks", did = carol)
        matchActive()

        val empty = client.board()
        assertEquals(emptyList(), empty.entries)
        assertNull(empty.board)
        assertEquals(emptyList(), empty.boards)
    }

    @Test
    fun viewersSeeOnlyTheEffortsTheyMaySee() = testApplication {
        start()
        segment("3ks", did = carol)
        follow(bob, alice)
        effort(alice, "3ka", speed = 8.0, tier = Visibility.FOLLOWERS)
        effort(alice, "3kb", speed = 4.0)
        effort(carol, "3kc", speed = 5.0, tier = Visibility.SELF)
        matchActive()

        assertEquals(listOf(alice to 1), client.board(bob).entries.places)
        assertEquals(250, client.board(null).entries.single().effort.elapsed, "the slower, public one")
        assertEquals(listOf(carol to 1, alice to 2), client.board(carol).entries.places, "Carol sees her Only me effort")
        assertEquals(125, client.board(bob).entries.single().effort.elapsed)

        // An activity narrowed after matching drops at once.
        activity("3kb", tier = Visibility.SELF)
        remove(alice, Nsid.FEED_ACTIVITY, "3kb")
        assertEquals(emptyList(), client.board(null).entries)
    }

    @Test
    fun blocksHideAthletesBothWays() = testApplication {
        start()
        segment("3ks", did = carol)
        effort(alice, "3ka")
        effort(carol, "3kc", speed = 6.0)
        effort(bob, "3kb", speed = 4.0)
        block(alice, carol)
        matchActive()

        assertEquals(listOf(carol, bob), client.board(carol).entries.map { it.athlete.did.value })
        assertEquals(listOf(alice, bob), client.board(alice).entries.map { it.athlete.did.value })
        assertEquals(3, client.board(bob).entries.size)
    }

    @Test
    fun anAthleteWhoHidesIsOnNoBoardButKeepsTheirEfforts() = testApplication {
        start()
        segment("3ks", did = carol)
        effort(alice, "3ka", speed = 8.0)
        effort(bob, "3kb")
        spaceWrite(
            self(alice),
            Nsid.ACTOR_SEGMENT_PREFS,
            "self",
            """{"matching":true,"hideFromLeaderboards":true,"updatedAt":"2026-10-15T12:00:00Z"}""",
        )
        matchActive()

        for (viewer in listOf(null, alice, bob)) assertEquals(listOf(bob to 1), client.board(viewer).entries.places, "to $viewer")
        assertNull(client.board(alice).viewer)
        val own = client.xrpcOk(GetActivitySegments.method, mapOf("activity" to activityUri("3ka")), alice).efforts.single()
        assertEquals(true, own.best)
        assertNull(own.rank)
        assertEquals(NotRanked.HIDDEN, own.notRanked)
        assertNull(client.xrpcOk(GetActivitySegments.method, mapOf("activity" to activityUri("3ka")), bob).efforts.single().notRanked)

        matching(true)
        assertEquals(listOf(alice to 1, bob to 2), client.board().entries.places, "back on")
    }

    @Test
    fun anExcludedActivityFallsBackToTheNextBest() = testApplication {
        start()
        segment("3ks", did = carol)
        effort(alice, "3ka", speed = 8.0)
        effort(alice, "3kb", speed = 4.0)
        matchActive()
        assertEquals(125, client.board().entries.single().effort.elapsed)

        track("3ka", speed = 8.0, excluded = true)
        val entry = client.board().entries.single()
        assertEquals(activityUri("3kb"), entry.effort.activity.value)
        assertEquals(250, entry.effort.elapsed)
        val own = client.xrpcOk(GetActivitySegments.method, mapOf("activity" to activityUri("3ka")), alice).efforts.single()
        assertEquals(NotRanked.EXCLUDED, own.notRanked)
        assertEquals(true, own.best, "still her PR")
        assertNull(own.rank)
        val boardEntry = client.xrpcOk(GetActivitySegments.method, mapOf("activity" to activityUri("3kb")), carol).efforts.single()
        assertEquals(1, boardEntry.rank, "her board entry carries the rank, though it isn't her PR")
    }

    @Test
    fun implausiblyFastEffortsAreNotRanked() = testApplication {
        start()
        segment("3ks", did = carol)
        // The run cap is 11.111 m/s: 10.5 is ranked, 12 isn't.
        effort(alice, "3ka", speed = 12.0)
        effort(bob, "3kb", speed = 10.5)
        matchActive()

        assertEquals(listOf(bob to 1), client.board().entries.places)
        val own = client.xrpcOk(GetActivitySegments.method, mapOf("activity" to activityUri("3ka")), alice).efforts.single()
        assertEquals(NotRanked.IMPLAUSIBLE, own.notRanked)
    }

    @Test
    fun periodsFollowTheEffortsLocalDate() = testApplication {
        start()
        segment("3ks", did = carol)
        val today = LocalDate.now(ZoneOffset.UTC)
        val lastMonth = today.withDayOfMonth(1).minusDays(1)
        effort(alice, "3ka", speed = 8.0, startedAt = "${today.minusYears(1)}T09:30:00Z")
        effort(alice, "3kb", speed = 4.0, startedAt = "${today}T09:30:00Z")
        effort(bob, "3kc", speed = 5.0, startedAt = "${lastMonth}T09:30:00Z")
        matchActive()

        assertEquals(listOf(alice to 1, bob to 2), client.board().entries.places)
        assertEquals(125, client.board().entries[0].effort.elapsed)
        assertEquals(listOf(alice to 1), client.board(null, "period" to "month").entries.places)
        assertEquals(250, client.board(null, "period" to "month").entries[0].effort.elapsed, "this month's effort")
        val year = client.board(null, "period" to "year").entries.places
        if (lastMonth.year == today.year) assertEquals(listOf(bob to 1, alice to 2), year) else assertEquals(listOf(alice to 1), year)
        assertEquals(year, client.board(null, "period" to LeaderboardPeriod.THIS_YEAR).entries.places, "an older client's year")
        assertEquals(listOf(alice to 1), client.board(null, "period" to LeaderboardPeriod.TODAY).entries.places)
        assertEquals(listOf(bob to 1), client.board(null, "period" to LeaderboardPeriod.LAST_MONTH).entries.places, "last month ends")
    }

    @Test
    fun lastWeekHasAnEnd() = testApplication {
        start()
        segment("3ks", did = carol)
        val monday = LocalDate.now(ZoneOffset.UTC).with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        effort(alice, "3ka", speed = 8.0, startedAt = "${monday}T09:30:00Z")
        effort(bob, "3kb", speed = 5.0, startedAt = "${monday.minusDays(3)}T09:30:00Z")
        matchActive()

        assertEquals(listOf(bob to 1), client.board(null, "period" to LeaderboardPeriod.LAST_WEEK).entries.places)
        assertEquals(listOf(alice to 1), client.board(null, "period" to LeaderboardPeriod.THIS_WEEK).entries.places)
    }

    @Test
    fun anAccountThatIsntServedLeavesTheBoard() = testApplication {
        val labeler = "did:plc:labeler"
        application { appView(config.copy(labeler = AppViewConfig.Labeler(labeler, "http://labeler.test")), db, verifier) }
        segment("3ks", did = carol)
        effort(alice, "3ka")
        effort(bob, "3kb")
        matchActive()
        runBlocking { LabelStore(db, labeler, null).apply(labeler, 1, listOf(testLabel(labeler, alice, "!takedown"))) }

        assertEquals(listOf(bob), client.board(carol).entries.map { it.athlete.did.value })
    }

    @Test
    fun signedOutBoardsDropWhoKeepsOffAndTakenDownEfforts() = testApplication {
        val labeler = "did:plc:labeler"
        application { appView(config.copy(labeler = AppViewConfig.Labeler(labeler, "http://labeler.test")), db, verifier) }
        startApplication()
        segment("3ks", did = carol)
        effort(alice, "3ka", speed = 9.0)
        effort(bob, "3kb", speed = 8.0)
        effort(dave, "3kd", speed = 6.0)
        effort(dave, "3ke", speed = 5.0)
        spaceWrite(
            self(alice),
            Nsid.ACTOR_SEGMENT_PREFS,
            "self",
            """{"matching":true,"hideFromLeaderboards":true,"updatedAt":"2026-10-15T12:00:00Z"}""",
        )
        matchActive()
        runBlocking {
            LabelStore(db, labeler, null)
                .apply(labeler, 1, listOf(testLabel(labeler, bob, "!takedown"), testLabel(labeler, activityUri("3kd", dave), "!takedown")))
        }

        // Alice keeps off leaderboards, bob's account and dave's fastest activity are taken down: signed out, dave's next best alone.
        assertEquals(listOf(dave to 1), client.board().entries.places)
        assertEquals(activityUri("3ke", dave), client.board().entries.single().effort.activity.value)
        assertNull(client.board().viewer)
    }

    @Test
    fun athletesAndActivitiesHiddenByALabelLeaveTheBoard() = testApplication {
        val labeler = "did:plc:labeler"
        application { appView(config.copy(labeler = AppViewConfig.Labeler(labeler, "http://labeler.test")), db, verifier) }
        // The labeler applies labels only once the AppView runs, which is when it learns whom it trusts (segments/BoardEfforts.kt).
        startApplication()
        segment("3ks", did = carol)
        effort(alice, "3ka", speed = 6.0)
        effort(bob, "3kb", speed = 5.5)
        effort(bob, "3kc", speed = 5.0)
        effort(dave, "3kd", speed = 4.0)
        matchActive()
        runBlocking {
            LabelStore(db, labeler, null)
                .apply(labeler, 1, listOf(testLabel(labeler, alice, "!hide"), testLabel(labeler, activityUri("3kb", bob), "!hide")))
        }

        // As feeds leave them out: alice's account and bob's fastest activity; bob's next best stands.
        assertEquals(listOf(bob to 1, dave to 2), client.board(carol).entries.places)
        assertEquals(activityUri("3kc", bob), client.board(carol).entries.first().effort.activity.value)
        assertEquals(listOf(alice to 1, bob to 2, dave to 3), client.board(alice).entries.places, "alice still sees her own")
    }

    @Test
    fun anActivitysBestEffortCarriesItsTopTenRank() = testApplication {
        start()
        segment("3ks", did = carol)
        follow(bob, alice)
        val others = (0 until 10).map { "did:plc:r$it" }
        others.forEachIndexed { i, did -> effort(did, "3kr", speed = 6.0 + i * 0.1) }
        effort(alice, "3ka", speed = 5.0)
        effort(alice, "3kb", speed = 4.0)
        // Faster, but only Bob may see it.
        effort(alice, "3kc", speed = 10.0, tier = Visibility.FOLLOWERS)
        matchActive()

        suspend fun effortOn(activity: String, viewer: String?) =
            client.xrpcOk(GetActivitySegments.method, mapOf("activity" to activity), viewer).efforts.single()
        assertNull(effortOn(activityUri("3ka"), carol).rank, "11th to Carol")
        assertNull(effortOn(activityUri("3kb"), carol).rank, "not her best")
        assertEquals(1, effortOn(activityUri("3kc"), bob).rank)
        assertNull(effortOn(activityUri("3ka"), bob).rank, "not her best Bob may see")
        assertEquals(3, effortOn(activityUri("3kr", others[7]), carol).rank)
        assertNull(effortOn(activityUri("3ka"), carol).notRanked, "only to the athlete")
    }

    @Test
    fun anEffortIsRankedAmongItsOwnType() = testApplication {
        start()
        segment("3ks", did = carol, sport = "ride")
        val riders = (0 until 5).map { "did:plc:r$it" }
        riders.forEachIndexed { i, did -> effort(did, "3kr", speed = 10.0 + i, sport = "ride") }
        effort(alice, "3ka", speed = 6.0, sport = "handcycle")
        effort(bob, "3kb", speed = 20.0, sport = "ride", subSport = SubSport.E_BIKE)
        matchActive()

        suspend fun rank(activity: String) =
            client.xrpcOk(GetActivitySegments.method, mapOf("activity" to activity), carol).efforts.single().rank
        assertEquals(1, rank(activityUri("3ka")), "6th of all, 1st of the handcycles")
        assertEquals(1, rank(activityUri("3kb", bob)), "the e-bike board")
        assertEquals(5, rank(activityUri("3kr", riders[0])), "behind four faster rides, not the e-bike")
    }

    @Test
    fun eachOfAnActivitysSegmentsRanksItOnItsOwnBoard() = testApplication {
        start()
        segment("3ks", did = carol)
        segment("3kt", path = listOf(0.0 to 0.0, 0.0 to 500.0), did = carol)
        effort(alice, "3ka", speed = 6.0)
        effort(bob, "3kb", speed = 5.0)
        // Faster than Alice, but only along the first half: on 3kt and not 3ks.
        matching(true, dave)
        activity("3kd", did = dave)
        track("3kd", pieces = listOf(listOf(0.0 to -100.0, 0.0 to 600.0)), did = dave, speed = 8.0)
        matchActive()
        matchActive("3kt")

        val ranks =
            client.xrpcOk(GetActivitySegments.method, mapOf("activity" to activityUri("3ka")), carol).efforts.associate {
                it.segment.uri.value to it.rank
            }
        assertEquals(mapOf(segmentUri("3ks", carol) to 1, segmentUri("3kt", carol) to 2), ranks)
    }

    @Test
    fun reasonsTakeHiddenThenExcludedThenImplausible() = testApplication {
        start()
        segment("3ks", did = carol)
        effort(alice, "3ka", speed = 12.0, excluded = true)
        effort(alice, "3kb", speed = 12.0)
        matchActive()
        suspend fun reason(rkey: String) =
            client.xrpcOk(GetActivitySegments.method, mapOf("activity" to activityUri(rkey)), alice).efforts.single().notRanked

        assertEquals(NotRanked.EXCLUDED, reason("3ka"))
        assertEquals(NotRanked.IMPLAUSIBLE, reason("3kb"))
        spaceWrite(
            self(alice),
            Nsid.ACTOR_SEGMENT_PREFS,
            "self",
            """{"matching":true,"hideFromLeaderboards":true,"updatedAt":"2026-10-15T12:00:00Z"}""",
        )
        assertEquals(NotRanked.HIDDEN, reason("3ka"))
        assertEquals(NotRanked.HIDDEN, reason("3kb"))
    }

    @Test
    fun aProposedSegmentsEffortsCarryNoRankOrReason() = testApplication {
        start()
        segment("3ks", did = carol)
        effort(alice, "3ka", speed = 12.0)
        match()

        val effort = client.xrpcOk(GetActivitySegments.method, mapOf("activity" to activityUri("3ka")), alice).efforts.single()
        assertEquals(SegmentStatus.PROPOSED, effort.segment.status)
        assertNull(effort.rank)
        assertNull(effort.notRanked)
    }
}
