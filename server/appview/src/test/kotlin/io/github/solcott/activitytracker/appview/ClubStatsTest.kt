package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.LabelValues
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.AthleteDayTotals
import io.github.solcott.activitytracker.appview.db.AthleteMonthTotals
import io.github.solcott.activitytracker.appview.db.AthleteStatTotalsBuilt
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.backfillStatTotals
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.ClubRankBy
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.ClubStatsPeriod
import io.github.solcott.activitytracker.lexicon.app.GetClubLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetClubStats
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.client.HttpClient
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/**
 * Club stats (clubs/club-stats): totals and leaderboards over listed members' Public, Followers and Mutuals activities, kept by the indexer
 * and narrowed when read. Today is Wednesday 14 October 2026, so this week runs from Monday the 12th.
 */
class ClubStatsTest : ClubFixture() {
    private fun ApplicationTestBuilder.startStats() = application { appView(config, db, verifier, clock = clock) }

    private fun ridersClub(membersShown: Boolean = false) =
        club(
            CLUB,
            "Lone Peak Riders",
            sports = listOf("run"),
            membersShown = membersShown,
            memberships = mapOf(alice to listOf("owner", "member"), bob to listOf("member"), carol to listOf("member")),
        )

    @Suppress("LongParameterList") // An activity's few figures that matter to totals, each with a default.
    private fun run(
        author: String,
        rkey: String,
        day: Int = 13,
        km: Long = 10,
        tier: String = Visibility.PUBLIC,
        clubsHidden: Boolean = false,
    ) =
        post(
            author,
            rkey,
            day,
            tier = tier,
            clubsHidden = clubsHidden,
            distance = km * 1000,
            movingTime = km * 300,
            elevationGain = km * 10,
        )

    private suspend fun HttpClient.stats(viewer: String, query: String = "", club: String = CLUB): GetClubStats.Output =
        decode(query(Nsid.CLUB_GET_CLUB_STATS, "club=$club$query", viewer).bodyAsText(), GetClubStats.Output.serializer())

    private suspend fun HttpClient.board(viewer: String, query: String = "", sport: String = ClubStatSport.RUN): GetClubLeaderboard.Output =
        decode(
            query(Nsid.CLUB_GET_CLUB_LEADERBOARD, "club=$CLUB&sport=$sport$query", viewer).bodyAsText(),
            GetClubLeaderboard.Output.serializer(),
        )

    private fun GetClubLeaderboard.Output.ranked() = entries.map { it.actor.did.value to it.rank }

    @Test
    fun publicFollowersAndMutualsCountButOnlyMeDoesNot() = testApplication {
        startStats()
        listOf(alice, bob, carol).forEach(::profile)
        ridersClub()
        run(alice, "3ka1")
        run(alice, "3ka2", tier = AthleteSpace.FOLLOWERS)
        run(alice, "3ka3", tier = AthleteSpace.MUTUALS)
        run(alice, "3ka4", tier = AthleteSpace.SELF)
        run(bob, "3kb1", km = 5, clubsHidden = true)

        val stats = client.stats(carol)
        assertEquals(ClubStatSport.RUN, stats.sport)
        assertEquals(35_000, stats.total.distance, "kept off club feeds still counts in stats")
        assertEquals(4, stats.total.count)
        assertEquals(2, stats.total.members)
        assertEquals(10_500, stats.total.movingTime)
        assertEquals(350, stats.total.elevationGain)
        assertEquals(listOf(ClubStatSport.RUN), stats.sports)
    }

    /** A manual entry whose athlete corrected its day and distance (record/manual-entry). */
    @Test
    fun aCorrectedEntryMovesItsFiguresBetweenWeeks() = testApplication {
        startStats()
        listOf(alice, bob, carol).forEach(::profile)
        ridersClub()
        run(alice, "3ka1", day = 13, km = 102)
        assertEquals(102_000, client.stats(carol).total.distance)
        run(alice, "3ka1", day = 13, km = 10)
        assertEquals(10_000, client.stats(carol).total.distance)
        assertEquals(1, client.stats(carol).total.count)
        run(alice, "3ka1", day = 9, km = 10)
        assertEquals(0, client.stats(carol).total.count, "last week's now")
    }

    @Test
    fun anInactiveAccountOutsideTheClubTakesNoMemberOutOfItsStats() = testApplication {
        startStats()
        listOf(alice, bob, carol).forEach(::profile)
        ridersClub()
        run(alice, "3ka1", km = 10)
        run(bob, "3kb1", km = 5)
        assertEquals(15_000, client.stats(carol).total.distance)
        // Someone else's deactivated account, in no club: the members' served check must ask about each member, not about any account.
        transaction(db) {
            Actors.insert {
                it[did] = "did:plc:dave"
                it[handle] = "dave.test"
                it[status] = "deactivated"
                it[indexedAt] = 0
            }
        }
        assertEquals(15_000, client.stats(carol).total.distance)
        assertEquals(2, client.stats(carol).total.members)
    }

    @Test
    fun aRecordingCountsOnceAndTooFastOrTakenDownDoesNot() = testApplication {
        startStats()
        listOf(alice, bob).forEach(::profile)
        ridersClub()
        run(alice, "3ka1")
        commit(
            alice,
            Nsid.FEED_ACTIVITY,
            "3ka2",
            """{"${'$'}type":"${Nsid.FEED_ACTIVITY}","sport":"run","startedAt":"2026-10-13T07:00:00Z","elapsedTime":1800,""" +
                """"distance":10000,"recordingOf":"at://$alice/${Nsid.FEED_ACTIVITY}/3ka1","createdAt":"2026-10-13T07:31:00Z"}""",
        )
        // 100 km in 10 minutes is no run.
        post(bob, "3kb1", 13, distance = 100_000, movingTime = 600)
        run(bob, "3kb2", km = 4)
        assertEquals(14_000, client.stats(alice).total.distance)

        label("at://$bob/${Nsid.FEED_ACTIVITY}/3kb2", LabelValues.TAKEDOWN)
        val stats = client.stats(alice)
        assertEquals(10_000, stats.total.distance)
        assertEquals(1, stats.total.members)
        assertEquals(listOf(alice), client.board(alice).entries.map { it.actor.did.value })
    }

    @Test
    fun aHiddenActivityCountsForItsAthleteAlone() = testApplication {
        startStats()
        listOf(alice, bob).forEach(::profile)
        ridersClub()
        run(alice, "3ka1", km = 10)
        run(bob, "3kb1", km = 20)
        run(bob, "3kb2", km = 4)
        assertEquals(34_000, client.stats(alice).total.distance)

        label("at://$bob/${Nsid.FEED_ACTIVITY}/3kb1", LabelValues.HIDE)

        val stats = client.stats(alice)
        assertEquals(14_000, stats.total.distance)
        assertEquals(2, stats.total.count)
        assertEquals(14_000, client.stats(alice, "&period=${ClubStatsPeriod.THIS_MONTH}").total.distance, "from the month totals too")
        assertEquals(listOf(alice to 1, bob to 2), client.board(alice).ranked())
        assertEquals(34_000, client.stats(bob).total.distance, "bob's own still counts for him")
        assertEquals(listOf(bob to 1, alice to 2), client.board(bob).ranked())

        // Labeled both ways, it's still taken out once.
        label("at://$bob/${Nsid.FEED_ACTIVITY}/3kb1", LabelValues.TAKEDOWN)
        assertEquals(14_000, client.stats(alice).total.distance)
        assertEquals(14_000, client.stats(bob).total.distance)
    }

    @Test
    fun narrowingASportChangeAndADeleteMoveTheTotalsAndReplaysDoNot() = testApplication {
        startStats()
        listOf(alice, bob).forEach(::profile)
        ridersClub()
        run(alice, "3ka1")
        run(alice, "3ka2", km = 6)
        val totals = {
            transaction(db) { AthleteDayTotals.selectAll().map { it[AthleteDayTotals.distance] to it[AthleteDayTotals.count] } }
        }
        assertEquals(listOf(16_000L to 2), totals())

        run(alice, "3ka2", km = 6)
        run(alice, "3ka1")
        assertEquals(listOf(16_000L to 2), totals(), "a replay leaves the totals as they were")

        // Moving 3ka2 to Only me: the repo copy goes and the self copy can't count.
        commit(alice, Nsid.FEED_ACTIVITY, "3ka2", null)
        run(alice, "3ka2", km = 6, tier = AthleteSpace.SELF)
        assertEquals(10_000, client.stats(bob).total.distance)

        post(alice, "3ka1", 13, sport = "ride", distance = 10_000, movingTime = 1800)
        val running = client.stats(bob, "&sport=${ClubStatSport.RUN}")
        assertEquals(0, running.total.count)
        assertEquals(listOf(ClubStatSport.RIDE), running.sports)
        assertEquals(10_000, client.stats(bob, "&sport=${ClubStatSport.RIDE}").total.distance)

        commit(alice, Nsid.FEED_ACTIVITY, "3ka1", null)
        assertTrue(transaction(db) { AthleteDayTotals.selectAll().empty() && AthleteMonthTotals.selectAll().empty() })
        assertFalse(client.stats(bob).everCounted ?: false)
    }

    @Test
    fun weeksRunMondayToSundayByLocalDate() = testApplication {
        startStats()
        listOf(alice, bob).forEach(::profile)
        ridersClub()
        run(alice, "3ka1", day = 11, km = 3) // Sunday, last week
        run(alice, "3ka2", day = 12, km = 5) // Monday, this week
        run(alice, "3ka3", day = 1, km = 7) // this month
        post(alice, "3ka4", 30, distance = 2_000, movingTime = 600, month = 9) // last month, this year

        assertEquals(5_000, client.stats(bob, "&period=${ClubStatsPeriod.THIS_WEEK}").total.distance)
        assertEquals(3_000, client.stats(bob, "&period=${ClubStatsPeriod.LAST_WEEK}").total.distance)
        assertEquals(15_000, client.stats(bob, "&period=${ClubStatsPeriod.THIS_MONTH}").total.distance)
        assertEquals(17_000, client.stats(bob, "&period=${ClubStatsPeriod.THIS_YEAR}").total.distance)
        assertEquals(17_000, client.stats(bob, "&period=${ClubStatsPeriod.ALL_TIME}").total.distance)
        assertEquals(HttpStatusCode.BadRequest, client.query(Nsid.CLUB_GET_CLUB_STATS, "club=$CLUB&period=decade", bob).status)
    }

    @Test
    fun leavingAndBothOptOutsTakeAMemberOutOfTotalsAndBoards() = testApplication {
        startStats()
        listOf(alice, bob, carol).forEach(::profile)
        ridersClub()
        club(OTHER, "Draper Dirt", memberships = mapOf(alice to listOf("owner", "member"), bob to listOf("member")))
        run(alice, "3ka1", km = 10)
        run(bob, "3kb1", km = 5)
        run(carol, "3kc1", km = 2)
        assertEquals(17_000, client.stats(alice).total.distance)

        clubPrefs(bob, statsHiddenClubs = listOf(CLUB))
        assertEquals(12_000, client.stats(alice).total.distance)
        assertEquals(15_000, client.stats(alice, club = OTHER).total.distance, "bob left only Lone Peak's stats")
        assertFalse(client.board(bob).own!!.listed)
        assertNull(client.board(bob).own!!.entry)

        clubPrefs(bob, statsHidden = true)
        assertEquals(10_000, client.stats(alice, club = OTHER).total.distance, "off every club's stats")
        clubPrefs(bob)
        assertEquals(17_000, client.stats(alice).total.distance)

        transaction(db) { ClubMembers.deleteWhere { (clubDid eq CLUB) and (memberDid eq carol) } }
        assertEquals(15_000, client.stats(alice).total.distance, "carol left")
    }

    @Test
    fun boardsRankWithoutBlockedOrHiddenMembersAndPageWithoutRepeats() = testApplication {
        startStats()
        listOf(alice, bob, carol, DAVE).forEach(::profile)
        club(
            CLUB,
            "Lone Peak Riders",
            memberships = listOf(alice, bob, carol, DAVE).associateWith { listOf("member") },
        )
        run(alice, "3ka1", km = 10)
        run(bob, "3kb1", km = 10)
        run(carol, "3kc1", km = 8)
        post(DAVE, "3kd1", 13, distance = 3_000, movingTime = 900, elevationGain = 400)

        assertEquals(listOf(alice to 1, bob to 2, carol to 3, DAVE to 4), client.board(carol).ranked(), "ties by DID")
        assertEquals(DAVE, client.board(carol, "&rankBy=${ClubRankBy.ELEVATION_GAIN}").entries.first().actor.did.value)

        runBlocking {
            indexer.spaceWrite(
                space(carol, AthleteSpace.INTERACTIONS),
                Nsid.GRAPH_BLOCK,
                bob,
                "bafyblock",
                json("""{"${'$'}type":"${Nsid.GRAPH_BLOCK}","subject":"$bob","createdAt":"2026-10-01T09:00:00Z"}"""),
            )
        }
        label(DAVE, LabelValues.HIDE)
        assertEquals(listOf(alice to 1, carol to 2), client.board(carol).ranked())
        assertEquals(listOf(alice to 1, bob to 2), client.board(bob).ranked(), "blocks work both ways")

        val first = client.board(alice, "&limit=1")
        val second = client.board(alice, "&limit=1&cursor=${first.cursor}")
        assertEquals(listOf(alice to 1), first.ranked())
        assertEquals(listOf(bob to 2), second.ranked())
        assertEquals(alice, second.own!!.entry!!.actor.did.value, "the own place shows off the page too")
        assertEquals(1, second.own!!.entry!!.rank)
    }

    @Test
    fun otherHasNoDistanceBoardAndUnknownChoicesAreRefused() = testApplication {
        startStats()
        profile(alice)
        ridersClub()
        post(alice, "3ka1", 13, sport = "yoga", elapsedTime = 3600)
        assertEquals(1, client.stats(alice, "&sport=${ClubStatSport.OTHER}").total.count)
        assertEquals(
            HttpStatusCode.BadRequest,
            client.query(Nsid.CLUB_GET_CLUB_LEADERBOARD, "club=$CLUB&sport=other&rankBy=distance", alice).status,
        )
        assertEquals(HttpStatusCode.BadRequest, client.query(Nsid.CLUB_GET_CLUB_LEADERBOARD, "club=$CLUB&sport=curling", alice).status)
        assertEquals(alice, client.board(alice, sport = ClubStatSport.OTHER).entries.single().actor.did.value)
    }

    @Test
    fun statsAreRefusedToWhomTheClubsMembersArent() = testApplication {
        startStats()
        listOf(alice, bob).forEach(::profile)
        club(CLUB, "Lone Peak Riders", memberships = mapOf(alice to listOf("owner", "member")))
        run(alice, "3ka1")
        assertEquals(HttpStatusCode.Forbidden, client.query(Nsid.CLUB_GET_CLUB_STATS, "club=$CLUB", bob).status)
        assertEquals(HttpStatusCode.Forbidden, client.query(Nsid.CLUB_GET_CLUB_LEADERBOARD, "club=$CLUB&sport=run", bob).status)

        // Showing members to non-members opens the list and the feed, never the stats.
        club(OTHER, "Draper Dirt", membersShown = true, memberships = mapOf(alice to listOf("owner", "member")))
        assertEquals(HttpStatusCode.OK, client.query(Nsid.CLUB_GET_CLUB_FEED, "club=$OTHER", bob).status)
        assertEquals(HttpStatusCode.Forbidden, client.query(Nsid.CLUB_GET_CLUB_STATS, "club=$OTHER", bob).status)
        assertEquals(HttpStatusCode.Forbidden, client.query(Nsid.CLUB_GET_CLUB_LEADERBOARD, "club=$OTHER&sport=run", bob).status)
        assertEquals(10_000, client.stats(alice, club = OTHER).total.distance)
    }

    @Test
    fun theBackfillBuildsTotalsForActivitiesIndexedBefore() = testApplication {
        startStats()
        listOf(alice, bob).forEach(::profile)
        ridersClub()
        run(alice, "3ka1")
        run(alice, "3ka2", day = 1, km = 4)
        val before = transaction(db) { AthleteDayTotals.selectAll().count() }
        transaction(db) {
            AthleteDayTotals.deleteAll()
            AthleteMonthTotals.deleteAll()
            exec("UPDATE activities SET stat_sport = NULL")
        }
        assertEquals(0, client.stats(bob, "&period=${ClubStatsPeriod.ALL_TIME}").total.count)

        assertEquals(1, runBlocking { backfillStatTotals(db) })
        assertEquals(before, transaction(db) { AthleteDayTotals.selectAll().count() })
        assertEquals(14_000, client.stats(bob, "&period=${ClubStatsPeriod.ALL_TIME}").total.distance)
        assertEquals(0, runBlocking { backfillStatTotals(db) }, "a second run has no one left")
        assertEquals(listOf(alice), runBlocking { db.tx { AthleteStatTotalsBuilt.selectAll().map { it[AthleteStatTotalsBuilt.did] } } })
    }
}
