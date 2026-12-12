package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.index.deleteClubGoal
import io.github.solcott.activitytracker.appview.index.upsertClubGoal
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.ClubGoalState
import io.github.solcott.activitytracker.lexicon.app.ClubGoalStatus
import io.github.solcott.activitytracker.lexicon.app.GetClubGoal
import io.github.solcott.activitytracker.lexicon.app.GetClubGoals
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
        listOf(alice, bob, carol).forEach(::profile)
        ridersClub(metaPublic = false)
        clubGoal()
        // Carol joined it once but isn't a member (she left).
        join(carol, tier = Visibility.PUBLIC)
        assertEquals(ClubGoalState.NOT_MEMBER, client.ownGoal(carol, "at://$carol/${Nsid.GOAL_GOAL}/3kjoin").goal.clubGoalState)
        // Alice's public joined goal, seen by carol, who may not read a members-only club's goals.
        join(alice, tier = Visibility.PUBLIC)
        val seen = client.ownGoal(carol, "at://$alice/${Nsid.GOAL_GOAL}/3kjoin").goal
        assertEquals(ClubGoalState.HIDDEN, seen.clubGoalState)
        assertNull(seen.clubGoal)
    }

    private companion object {
        const val OCTOBER = "3kgoct"
        const val CID = "bafyreihwzzyxpay7qndclffr6usq5te3of4fra7yucklue2b5ckxhq7aeq"
    }
}
