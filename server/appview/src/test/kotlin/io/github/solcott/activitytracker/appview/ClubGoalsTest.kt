package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.LabelValues
import io.github.solcott.activitytracker.appview.db.ClubGoals
import io.github.solcott.activitytracker.appview.index.deleteClubGoal
import io.github.solcott.activitytracker.appview.index.upsertClubGoal
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.ClubGoalState
import io.github.solcott.activitytracker.lexicon.app.ClubGoalStatus
import io.github.solcott.activitytracker.lexicon.app.GetClubGoal
import io.github.solcott.activitytracker.lexicon.app.GetClubGoals
import io.github.solcott.activitytracker.lexicon.app.GetClubSpanTotals
import io.github.solcott.activitytracker.lexicon.app.GetGoal
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.client.HttpClient
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/**
 * Club goals (goals/club-goals): the club's total counted as its stats are, who is served what, and a member's joined goal following it.
 * Today is Wednesday 14 October 2026.
 */
class ClubGoalsTest : ClubFixture() {
    private fun ApplicationTestBuilder.startGoals() = application { appView(config, db, verifier, clock = clock) }

    private val dave = "did:plc:dave"
    private val octoberUri = "at://$CLUB/${Nsid.CLUB_GOAL}/$OCTOBER"

    /** Alice owns it; bob is a member; carol and dave aren't. */
    private fun ridersClub(metaPublic: Boolean = true, sports: List<String> = listOf("run"), membersSynced: Boolean = true) =
        club(
            CLUB,
            "Lone Peak Riders",
            metaPublic = metaPublic,
            sports = sports,
            membersSynced = membersSynced,
            memberships = mapOf(alice to listOf("owner", "member"), bob to listOf("member")),
        )

    @Suppress("LongParameterList") // A club goal's fields, each defaulted.
    private fun clubGoal(
        rkey: String = OCTOBER,
        target: Long = 31_000,
        measure: String = "distance",
        sport: String? = "run",
        start: String = "2026-10-01",
        end: String = "2026-10-31",
    ) =
        transaction(db) {
            val sportJson = sport?.let { """"sport":"$it",""" }.orEmpty()
            upsertClubGoal(
                Did(CLUB),
                rkey,
                "bafy$rkey",
                json(
                    """{"${'$'}type":"${Nsid.CLUB_GOAL}","name":"October km","measure":"$measure",$sportJson"target":$target,""" +
                        """"start":"$start","end":"$end","createdAt":"2026-10-01T07:00:00Z"}""",
                ),
                now,
            )
        }

    @Suppress("LongParameterList") // Each field a test varies.
    private fun run(
        author: String,
        rkey: String,
        day: Int,
        km: Long,
        tier: String = Visibility.PUBLIC,
        sport: String = "run",
        month: Int = 10,
    ) = post(author, rkey, day, tier = tier, sport = sport, distance = km * 1000, movingTime = km * 300, month = month)

    /** [author]'s club-kind goal joining [clubGoal], at [tier]. */
    private fun join(author: String, rkey: String = "3kjoin", tier: String = AthleteSpace.SELF, clubGoal: String = octoberUri) {
        val json =
            """{"${'$'}type":"${Nsid.GOAL_GOAL}","kind":"club","club":{"goal":{"uri":"$clubGoal","cid":"$CID"}},""" +
                """"createdAt":"2026-10-02T07:00:00Z"}"""
        if (tier == Visibility.PUBLIC) commit(author, Nsid.GOAL_GOAL, rkey, json)
        else selfWrite(space(author, tier), Nsid.GOAL_GOAL, rkey, json)
    }

    private fun block(author: String, subject: String) =
        selfWrite(
            space(author, AthleteSpace.INTERACTIONS),
            Nsid.GRAPH_BLOCK,
            subject,
            """{"${'$'}type":"${Nsid.GRAPH_BLOCK}","subject":"$subject","createdAt":"2026-10-01T09:00:00Z"}""",
        )

    private suspend fun HttpClient.goals(viewer: String): GetClubGoals.Output =
        decode(query(Nsid.CLUB_GET_CLUB_GOALS, "club=$CLUB&today=2026-10-14", viewer).bodyAsText(), GetClubGoals.Output.serializer())

    private suspend fun HttpClient.goal(viewer: String, extra: String = ""): GetClubGoal.Output =
        decode(
            query(Nsid.CLUB_GET_CLUB_GOAL, "uri=${octoberUri.encodeURLParameter()}&today=2026-10-14$extra", viewer).bodyAsText(),
            GetClubGoal.Output.serializer(),
        )

    private suspend fun HttpClient.ownGoal(viewer: String, uri: String): GetGoal.Output =
        decode(
            query(Nsid.GOAL_GET_GOAL, "uri=${uri.encodeURLParameter()}&today=2026-10-14", viewer).bodyAsText(),
            GetGoal.Output.serializer(),
        )

    @Test
    fun theTotalCountsAsTheStatsDoForEachViewer() = testApplication {
        startGoals()
        listOf(alice, bob, carol).forEach(::profile)
        ridersClub()
        clubGoal()
        run(alice, "3ka1", day = 13, km = 10)
        run(alice, "3ka2", day = 12, km = 10, tier = AthleteSpace.FOLLOWERS)
        // Only me never counts, joined or not.
        run(alice, "3ka3", day = 11, km = 10, tier = AthleteSpace.SELF)
        run(bob, "3kb1", day = 10, km = 5)
        // Before the span.
        run(bob, "3kb2", day = 30, km = 50, month = 9)

        val goal = client.goals(alice).goals.single()
        assertEquals(25_000, goal.period.value)
        assertEquals(2, goal.contributors)
        assertEquals(ClubGoalStatus.IN_PROGRESS, goal.status)
        // 14 of October's 31 days, counting today.
        assertEquals(14 * 1000 / 31, goal.period.elapsed)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 5_000, 5_000, 15_000, 25_000, 25_000), goal.days!!.map { it.value })

        // A viewer who blocked bob is served the total less his 5 km.
        block(alice, bob)
        assertEquals(20_000, client.goals(alice).goals.single().period.value)
    }

    @Test
    fun everyClubSportCountsEachOfTheClubsSports() = testApplication {
        startGoals()
        listOf(alice, bob).forEach(::profile)
        ridersClub(sports = listOf("run", "ride"))
        clubGoal(sport = null, measure = "movingTime", target = 100_000)
        run(alice, "3ka1", day = 13, km = 10)
        run(bob, "3kb1", day = 13, km = 20, sport = "ride")
        assertEquals((10 + 20) * 300, client.goals(alice).goals.single().period.value)
    }

    @Test
    fun aPassedSpanIsMetOrMissed() = testApplication {
        startGoals()
        listOf(alice, bob).forEach(::profile)
        ridersClub()
        clubGoal(rkey = "3kgsep1", start = "2026-09-01", end = "2026-09-30", target = 100_000)
        clubGoal(rkey = "3kgsep2", start = "2026-09-01", end = "2026-09-30", target = 10_000)
        clubGoal(rkey = "3kgnov", start = "2026-11-01", end = "2026-11-30")
        run(alice, "3ka1", day = 20, km = 40, month = 9)

        val byRkey = client.goals(alice).goals.associateBy { it.uri.rkey }
        assertEquals(ClubGoalStatus.MISSED, byRkey.getValue("3kgsep1").status)
        assertEquals(40_000, byRkey.getValue("3kgsep1").period.value)
        assertNull(byRkey.getValue("3kgsep1").period.elapsed)
        assertEquals(ClubGoalStatus.MET, byRkey.getValue("3kgsep2").status)
        assertEquals(ClubGoalStatus.UPCOMING, byRkey.getValue("3kgnov").status)
        assertEquals(0, byRkey.getValue("3kgnov").period.value)
    }

    @Test
    fun aPassedSpanKeepsItsDaysAndTargetThroughARewrite() = testApplication {
        startGoals()
        listOf(alice, bob).forEach(::profile)
        ridersClub()
        clubGoal(rkey = "3kgsep1", start = "2026-09-01", end = "2026-09-30", target = 100_000)
        run(alice, "3ka1", day = 20, km = 40, month = 9)
        run(alice, "3ka2", day = 10, km = 70)
        // Missed in September; moving its end into October and lowering its target doesn't make it met.
        clubGoal(rkey = "3kgsep1", start = "2026-09-01", end = "2026-10-31", target = 50_000)

        val goal = client.goals(alice).goals.single { it.uri.rkey == "3kgsep1" }
        assertEquals(ClubGoalStatus.MISSED, goal.status)
        assertEquals("2026-09-30", goal.period.end)
        assertEquals(100_000, goal.period.target)
        assertEquals(40_000, goal.period.value)
    }

    @Test
    fun aPassedSpanKeepsItsMeasureAndSportThroughARewrite() = testApplication {
        startGoals()
        listOf(alice, bob).forEach(::profile)
        ridersClub(sports = listOf("run", "ride"))
        clubGoal(rkey = "3kgsep1", start = "2026-09-01", end = "2026-09-30", target = 100_000)
        run(alice, "3ka1", day = 20, km = 40, month = 9)
        clubGoal(rkey = "3kgsep1", start = "2026-09-01", end = "2026-09-30", target = 100_000, measure = "movingTime", sport = null)

        val stored =
            transaction(db) {
                ClubGoals.selectAll().where { ClubGoals.rkey eq "3kgsep1" }.single().let { it[ClubGoals.measure] to it[ClubGoals.sport] }
            }
        assertEquals("distance" to "run", stored)
        assertEquals(40_000, client.goals(alice).goals.single { it.uri.rkey == "3kgsep1" }.period.value)
    }

    @Test
    fun aNonMemberOfAPublicClubIsServedTheGoalAndTotalOnly() = testApplication {
        startGoals()
        listOf(alice, bob, carol).forEach(::profile)
        ridersClub()
        clubGoal()
        run(alice, "3ka1", day = 13, km = 10)
        join(bob)

        val goal = client.goals(carol).goals.single()
        assertEquals(10_000, goal.period.value)
        assertNull(goal.joined)
        assertNull(goal.contributors)
        assertNull(goal.viewer)
        val page = client.goal(carol)
        assertTrue(page.riders.isEmpty())
        assertNull(page.own)
    }

    @Test
    fun aMembersOnlyOrLimitedClubIsRefused() = testApplication {
        startGoals()
        listOf(alice, bob, carol).forEach(::profile)
        ridersClub(metaPublic = false)
        clubGoal()
        val refused = client.query(Nsid.CLUB_GET_CLUB_GOALS, "club=$CLUB", carol)
        assertEquals(HttpStatusCode.Forbidden, refused.status)
        assertEquals(
            HttpStatusCode.Forbidden,
            client.query(Nsid.CLUB_GET_CLUB_GOAL, "uri=${octoberUri.encodeURLParameter()}", carol).status,
        )
        assertEquals(HttpStatusCode.OK, client.query(Nsid.CLUB_GET_CLUB_GOALS, "club=$CLUB", bob).status)
    }

    @Test
    fun aClubReadOnlyInPartIsRefusedEvenToMembers() = testApplication {
        startGoals()
        listOf(alice, bob).forEach(::profile)
        ridersClub(membersSynced = false)
        clubGoal()
        assertEquals(HttpStatusCode.Forbidden, client.query(Nsid.CLUB_GET_CLUB_GOALS, "club=$CLUB", bob).status)
    }

    @Test
    fun membersGetRidersTheirOwnPlaceTheirShareAndTheJoinedCount() = testApplication {
        startGoals()
        listOf(alice, bob, carol).forEach(::profile)
        ridersClub()
        clubGoal()
        run(alice, "3ka1", day = 13, km = 10)
        run(bob, "3kb1", day = 13, km = 25)
        join(alice)
        join(bob, tier = AthleteSpace.FOLLOWERS)
        // Carol isn't a member: her joined goal isn't counted.
        join(carol, tier = Visibility.PUBLIC)

        val page = client.goal(alice, "&limit=1")
        assertEquals(listOf(bob to 1), page.riders.map { it.actor.did.value to it.rank })
        assertEquals(alice to 2, page.own!!.entry!!.let { it.actor.did.value to it.rank })
        assertNotNull(page.cursor)
        val view = page.goal
        assertEquals(2, view.joined)
        assertEquals(10_000, view.viewer!!.share)
        assertEquals("at://$alice/${Nsid.GOAL_GOAL}/3kjoin", view.viewer!!.joinedGoal?.value)
        assertEquals(true, view.viewer!!.canManage)
        assertEquals(false, client.goal(bob).goal.viewer!!.canManage)

        // A joined goal taken down counts for no one.
        label("at://$bob/${Nsid.GOAL_GOAL}/3kjoin", LabelValues.TAKEDOWN)
        assertEquals(1, client.goal(alice).goal.joined)
    }

    @Test
    fun theRidersPageHoldsFiftyByDefaultAsTheLexiconSays() = testApplication {
        startGoals()
        val riders = (1..31).map { "did:plc:rider$it" }
        (listOf(alice) + riders).forEach(::profile)
        club(
            CLUB,
            "Lone Peak Riders",
            sports = listOf("run"),
            memberships = mapOf(alice to listOf("owner", "member")) + riders.associateWith { listOf("member") },
        )
        clubGoal()
        riders.forEachIndexed { i, rider -> run(rider, "3kr$i", day = 13, km = 1) }

        // More than Paging's general default of 30, all on the first page.
        val page = client.goal(alice)
        assertEquals(31, page.riders.size)
        assertNull(page.cursor)
    }

    @Test
    fun anUnlistedMemberIsToldSoInsteadOfAShare() = testApplication {
        startGoals()
        listOf(alice, bob).forEach(::profile)
        ridersClub()
        clubGoal()
        run(bob, "3kb1", day = 13, km = 25)
        clubPrefs(bob, statsHiddenClubs = listOf(CLUB))
        val viewer = client.goal(bob).goal.viewer!!
        assertEquals(false, viewer.listed)
        assertNull(viewer.share)
        assertEquals(0, client.goal(alice).goal.period.value, "an unlisted member counts for no one")
    }

    @Test
    fun aJoinedGoalFollowsItsClubGoal() = testApplication {
        startGoals()
        listOf(alice, bob, carol, dave).forEach(::profile)
        ridersClub()
        clubGoal()
        run(alice, "3ka1", day = 13, km = 10)
        join(alice, tier = Visibility.PUBLIC)
        val joined = "at://$alice/${Nsid.GOAL_GOAL}/3kjoin"

        val own = client.ownGoal(alice, joined).goal
        assertEquals(ClubGoalState.SHOWN, own.clubGoalState)
        assertEquals(10_000, own.clubGoal!!.viewer!!.share)
        // Another viewer is served the club goal, never alice's share.
        val seen = client.ownGoal(bob, joined).goal
        assertEquals(ClubGoalState.SHOWN, seen.clubGoalState)
        assertNull(seen.clubGoal!!.viewer)

        // Target raised: every joined goal shows it on the next read.
        clubGoal(target = 40_000)
        assertEquals(40_000, client.ownGoal(alice, joined).goal.clubGoal!!.period.target)

        // Removed.
        transaction(db) { deleteClubGoal(Did(CLUB), OCTOBER) }
        val removed = client.ownGoal(alice, joined).goal
        assertEquals(ClubGoalState.REMOVED, removed.clubGoalState)
        assertNull(removed.clubGoal)
    }

    @Test
    fun aJoinedGoalOutsideTheClubIsNotMemberOrHidden() = testApplication {
        startGoals()
        listOf(alice, bob, carol, dave).forEach(::profile)
        ridersClub(metaPublic = false)
        clubGoal()
        // Carol joined it once but isn't a member (she left).
        join(carol, tier = Visibility.PUBLIC)
        val carols = "at://$carol/${Nsid.GOAL_GOAL}/3kjoin"
        assertEquals(ClubGoalState.NOT_MEMBER, client.ownGoal(carol, carols).goal.clubGoalState)
        // Only she is told she left: a member sees it hidden, and so does dave, as he would a member's, learning nothing of who's in.
        assertEquals(ClubGoalState.HIDDEN, client.ownGoal(bob, carols).goal.clubGoalState)
        assertEquals(ClubGoalState.HIDDEN, client.ownGoal(dave, carols).goal.clubGoalState)
        // Alice's public joined goal, seen by carol, who may not read a members-only club's goals.
        join(alice, tier = Visibility.PUBLIC)
        val seen = client.ownGoal(carol, "at://$alice/${Nsid.GOAL_GOAL}/3kjoin").goal
        assertEquals(ClubGoalState.HIDDEN, seen.clubGoalState)
        assertNull(seen.clubGoal)
    }

    private suspend fun HttpClient.spans(viewer: String, start: String, end: String, sport: String? = "run"): GetClubSpanTotals.Output =
        decode(
            query(Nsid.CLUB_GET_CLUB_SPAN_TOTALS, spansQuery(start, end, sport), viewer).bodyAsText(),
            GetClubSpanTotals.Output.serializer(),
        )

    private fun spansQuery(start: String, end: String, sport: String? = "run") =
        "club=$CLUB&start=$start&end=$end&today=2026-10-14" + sport?.let { "&sport=$it" }.orEmpty()

    @Test
    fun theTwoSpansBeforeAGoalCountAsTheStatsDo() = testApplication {
        startGoals()
        listOf(alice, bob, carol).forEach(::profile)
        ridersClub()
        // October's 31 days: the recent span is Aug 31 to Sep 30, the earlier one Jul 31 to Aug 30.
        run(alice, "3ka1", day = 20, km = 10, month = 9)
        run(bob, "3kb1", day = 1, km = 5, month = 9, tier = AthleteSpace.FOLLOWERS)
        // Only me never counts.
        run(alice, "3ka2", day = 25, km = 50, month = 9, tier = AthleteSpace.SELF)
        run(alice, "3ka3", day = 15, km = 7, month = 8)
        // Before both spans, and inside the goal's own span.
        run(bob, "3kb2", day = 30, km = 3, month = 7)
        run(bob, "3kb3", day = 2, km = 9)

        val spans = client.spans(alice, "2026-10-01", "2026-10-31")
        assertEquals(31, spans.days)
        assertEquals(15_000, spans.recent.distance)
        assertEquals(2, spans.recent.members)
        assertEquals(2, spans.recent.count)
        assertEquals(7_000, spans.earlier.distance)
        assertEquals(1, spans.earlier.members)

        // A viewer who blocked bob is served the totals less his.
        block(alice, bob)
        assertEquals(10_000, client.spans(alice, "2026-10-01", "2026-10-31").recent.distance)
    }

    @Test
    fun anUpcomingGoalsSpansEndYesterday() = testApplication {
        startGoals()
        listOf(alice, bob).forEach(::profile)
        ridersClub(sports = listOf("run", "ride"))
        // November's 30 days from October 14: the recent span is Sep 14 to Oct 13, never today or later.
        run(alice, "3ka1", day = 13, km = 4)
        run(alice, "3ka2", day = 14, km = 40)
        run(bob, "3kb1", day = 14, km = 6, month = 9, sport = "ride")
        run(bob, "3kb2", day = 13, km = 2, month = 9)
        val runs = client.spans(alice, "2026-11-01", "2026-11-30")
        assertEquals(4_000, runs.recent.distance)
        assertEquals(2_000, runs.earlier.distance)
        // Every club sport counts ride too.
        val every = client.spans(alice, "2026-11-01", "2026-11-30", sport = null)
        assertEquals(10_000, every.recent.distance)
    }

    @Test
    fun theSpansAreServedToMembersOnlyAndBounded() = testApplication {
        startGoals()
        listOf(alice, bob, carol).forEach(::profile)
        ridersClub()
        // A Public club's goals reach carol, but not its stats.
        val october = spansQuery("2026-10-01", "2026-10-31")
        assertEquals(HttpStatusCode.Forbidden, client.query(Nsid.CLUB_GET_CLUB_SPAN_TOTALS, october, carol).status)
        assertEquals(HttpStatusCode.OK, client.query(Nsid.CLUB_GET_CLUB_SPAN_TOTALS, october, bob).status)
        listOf(
                spansQuery("2026-10-31", "2026-10-01"),
                spansQuery("2026-01-01", "2027-01-02"),
                spansQuery("2026-10-01", "October"),
                spansQuery("2026-10-01", "2026-10-31", sport = "yoga"),
            )
            .forEach { assertEquals(HttpStatusCode.BadRequest, client.query(Nsid.CLUB_GET_CLUB_SPAN_TOTALS, it, alice).status, it) }
        assertEquals(366, client.spans(alice, "2026-01-01", "2027-01-01").days)
    }

    @Test
    fun aClubReadOnlyInPartServesNoSpans() = testApplication {
        startGoals()
        listOf(alice, bob).forEach(::profile)
        ridersClub(membersSynced = false)
        val october = spansQuery("2026-10-01", "2026-10-31")
        assertEquals(HttpStatusCode.Forbidden, client.query(Nsid.CLUB_GET_CLUB_SPAN_TOTALS, october, bob).status)
    }

    private companion object {
        const val OCTOBER = "3kgoct"
        const val CID = "bafyreihwzzyxpay7qndclffr6usq5te3of4fra7yucklue2b5ckxhq7aeq"
    }
}
