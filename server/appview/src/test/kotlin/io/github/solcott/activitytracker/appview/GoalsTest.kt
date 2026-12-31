package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.api.PdsLookup
import io.github.solcott.activitytracker.appview.db.GoalPauseNotes
import io.github.solcott.activitytracker.appview.db.Goals
import io.github.solcott.activitytracker.appview.db.RecordShadows
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import io.github.solcott.activitytracker.lexicon.app.GetGoal
import io.github.solcott.activitytracker.lexicon.app.GetGoalHistoryPreview
import io.github.solcott.activitytracker.lexicon.app.GetGoals
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Indexing goals and serving them with progress counted per viewer (goals/goal-records, goals/goal-progress, goals/goal-pauses). */
class GoalsTest : GearTestBase() {
    private val now = Instant.parse("2026-12-10T18:00:00Z")
    private val clock =
        object : Clock {
            override fun now() = now
        }
    private val weekly = "3kweekly"
    private val weeklyUri = "at://$alice/${Nsid.GOAL_GOAL}/$weekly"

    @AfterTest fun forgetLabelers() = run { LabelSources.trusted = emptyList() }

    private fun ApplicationTestBuilder.start() {
        application { appView(config.copy(signingKey = TEST_SIGNING_KEY), db, verifier, PdsLookup { "http://pds.test" }, clock = clock) }
        // Carol follows Alice; Bob and Alice follow each other; Dave is a stranger.
        follow(carol, alice)
        follow(bob, alice)
        follow(alice, bob)
    }

    private suspend fun HttpClient.call(method: XrpcQuery<*, *>, query: String, viewer: String): HttpResponse =
        get("/xrpc/${method.nsid}?$query") {
            header(HttpHeaders.Authorization, "Bearer ${keys.getValue(viewer).serviceJwt(viewer, service, method.nsid)}")
        }

    private suspend fun <O> HttpClient.ok(method: XrpcQuery<*, O>, query: String, viewer: String): O {
        val response = call(method, query, viewer)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return AtJson.decodeFromString(method.output, response.bodyAsText())
    }

    private suspend fun HttpClient.goals(viewer: String, ended: Boolean = false) =
        ok(GetGoals.method, "actor=$alice&includeEnded=$ended", viewer).goals

    private suspend fun HttpClient.goal(viewer: String, uri: String = weeklyUri) =
        ok(GetGoal.method, "uri=${uri.encodeURLParameter()}", viewer)

    /** "Run 40 km a week" at [tier], with [extra] fields (each with a trailing comma). */
    private fun runWeekly(tier: String, extra: String = "", rkey: String = weekly) =
        put(
            Nsid.GOAL_GOAL,
            tier,
            rkey,
            """{"kind":"volume","sports":["run"],"measure":"distance","every":"week","start":"2026-11-02",""" +
                """"targets":[{"from":"2026-11-02","value":40000}],$extra"createdAt":"2026-11-01T12:00:00Z"}""",
        )

    private fun run(rkey: String, day: String, meters: Long, tier: String = Visibility.PUBLIC, hour: String = "07:00:00") =
        activity(rkey, tier, sport = "run", start = "${day}T${hour}Z", stats = """"distance":$meters,""")

    private fun goalRows() = runBlocking { db.tx { Goals.selectAll().toList() } }

    @Test
    fun aGoalIsIndexedFromItsTierAndMovesBetweenTiers() = testApplication {
        start()
        runWeekly(Visibility.SELF)
        assertEquals(listOf(Visibility.SELF), goalRows().map { it[Goals.visibility] })

        // Widening: the Followers copy lands, then the Only me one goes.
        runWeekly(Visibility.FOLLOWERS)
        assertEquals(listOf(Visibility.SELF), goalRows().map { it[Goals.visibility] })
        remove(Nsid.GOAL_GOAL, Visibility.SELF, weekly)
        assertEquals(listOf(Visibility.FOLLOWERS), goalRows().map { it[Goals.visibility] })
        assertTrue(runBlocking { db.tx { RecordShadows.selectAll().where { RecordShadows.uri eq weeklyUri }.empty() } })

        remove(Nsid.GOAL_GOAL, Visibility.FOLLOWERS, weekly)
        assertTrue(goalRows().isEmpty())
    }

    @Test
    fun malformedGoalsAreSkipped() = testApplication {
        start()
        // A volume goal with no measure, and one whose target date doesn't parse.
        put(
            Nsid.GOAL_GOAL,
            Visibility.SELF,
            "3kbad1",
            """{"kind":"volume","every":"week","targets":[{"from":"2026-11-02","value":1}],"createdAt":"2026-11-01T12:00:00Z"}""",
        )
        put(
            Nsid.GOAL_GOAL,
            Visibility.SELF,
            "3kbad2",
            """{"kind":"sessions","every":"week","targets":[{"from":"soon","value":3}],"createdAt":"2026-11-01T12:00:00Z"}""",
        )
        // A kind from a newer client is kept, and served with no progress.
        put(Nsid.GOAL_GOAL, Visibility.SELF, "3knew", """{"kind":"streak","createdAt":"2026-11-01T12:00:00Z"}""")
        assertEquals(listOf("streak"), goalRows().map { it[Goals.kind] })
        val served = client.goals(alice).single()
        assertNull(served.current)
    }

    @Test
    fun aJoinedClubGoalNamesItsClubGoalFromAnyTier() = testApplication {
        start()
        val clubGoal = "at://did:plc:club/${Nsid.CLUB_GOAL}/3kg1"
        put(
            Nsid.GOAL_GOAL,
            Visibility.SELF,
            "3kjoin",
            clubKindGoal(clubGoal),
        )
        // One that names something other than a club goal isn't a club goal.
        put(
            Nsid.GOAL_GOAL,
            Visibility.SELF,
            "3kjoin2",
            clubKindGoal(weeklyUri),
        )
        assertEquals(listOf(clubGoal), goalRows().map { it[Goals.clubGoalUri] })

        remove(Nsid.GOAL_GOAL, Visibility.SELF, "3kjoin")
        assertTrue(goalRows().isEmpty())
    }

    @Test
    fun theWeekCountsRunsOnly() = testApplication {
        start()
        runWeekly(Visibility.SELF)
        run("3r1", "2026-12-07", 12_000)
        run("3r2", "2026-12-09", 10_000)
        activity("3b1", sport = "ride", start = "2026-12-08T07:00:00Z", stats = """"distance":30000,""")

        val goal = client.goals(alice).single()
        assertEquals(22_000, goal.current!!.value)
        assertEquals(GoalOutcome.IN_PROGRESS, goal.current!!.outcome)
        assertEquals(Visibility.SELF, goal.visibility)
        assertEquals(listOf("2026-12-07", "2026-12-09"), goal.current!!.countedDays)
    }

    @Test
    fun aLateSundayRunCountsInTheWeekItEnds() = testApplication {
        start()
        runWeekly(Visibility.SELF)
        // 11:30 PM on Sunday Dec 6 in Denver is Monday in UTC.
        put(
            Nsid.FEED_ACTIVITY,
            Visibility.PUBLIC,
            "3rlate",
            """{"sport":"run","startedAt":"2026-12-07T06:30:00Z","utcOffset":-420,"elapsedTime":1800,"distance":5000,""" +
                """"createdAt":"2026-12-07T07:00:00Z"}""",
        )
        val last = client.goal(alice).periods.first()
        assertEquals("2026-11-30", last.start)
        assertEquals(5_000, last.value)
    }

    @Test
    fun eachViewerCountsOnlyWhatTheyMaySee() = testApplication {
        start()
        runWeekly(Visibility.FOLLOWERS)
        run("3r1", "2026-12-07", 12_000, Visibility.FOLLOWERS)
        run("3r2", "2026-12-08", 10_000, Visibility.SELF)
        run("3r3", "2026-12-09", 5_000, Visibility.MUTUALS)

        assertEquals(27_000, client.goals(alice).single().current!!.value)
        // Carol follows: the Followers run only, and never which days counted.
        val carols = client.goals(carol).single()
        assertEquals(12_000, carols.current!!.value)
        assertNull(carols.current!!.countedDays)
        assertNull(carols.visibility)
        // Bob is a mutual: the Mutuals run too.
        assertEquals(17_000, client.goals(bob).single().current!!.value)
        // Dave is a stranger: a Followers goal isn't served.
        assertTrue(client.goals(dave).isEmpty())
    }

    @Test
    fun onlyMeGoalsAreTheAthletesAlone() = testApplication {
        start()
        runWeekly(Visibility.SELF)
        runWeekly(Visibility.FOLLOWERS, rkey = "3kshared")
        assertEquals(listOf("at://$alice/${Nsid.GOAL_GOAL}/3kshared"), client.goals(carol).map { it.uri.value })
        assertEquals(HttpStatusCode.BadRequest, client.call(GetGoal.method, "uri=${weeklyUri.encodeURLParameter()}", carol).status)
        assertEquals(2, client.goals(alice).size)
    }

    @Test
    fun aBlockedViewerIsServedNothing() = testApplication {
        start()
        runWeekly(Visibility.PUBLIC)
        assertEquals(1, client.goals(dave).size)
        commit(alice, Nsid.BSKY_GRAPH_BLOCK, "3kblock", """{"subject":"$dave","createdAt":"2026-12-01T00:00:00Z"}""")
        assertEquals(HttpStatusCode.BadRequest, client.call(GetGoals.method, "actor=$alice", dave).status)
    }

    @Test
    fun skippedAndPausedWeeksKeepTheRun() = testApplication {
        start()
        runWeekly(
            Visibility.SELF,
            extra = """"skips":["2026-11-16"],"pauses":[{"from":"2026-11-23","until":"2026-11-30"},{"from":"2026-12-10"}],""",
        )
        run("3r1", "2026-11-09", 40_000)
        run("3r2", "2026-11-17", 3_000)
        run("3r3", "2026-11-30", 41_000)
        run("3r4", "2026-12-07", 15_000)
        run("3r5", "2026-12-10", 30_000)
        put(Nsid.GOAL_PAUSE_NOTE, Visibility.SELF, weekly, """{"note":"Shoulder","from":"2026-12-10","createdAt":"2026-12-10T12:00:00Z"}""")

        val goal = client.goal(alice)
        assertEquals(GoalState.PAUSED, goal.goal.state)
        assertEquals("Shoulder", goal.goal.pauseNote)
        assertNull(goal.goal.pausedUntil)
        // The paused day's run doesn't count.
        assertEquals(15_000, goal.goal.current!!.value)
        assertEquals(
            listOf(GoalOutcome.MET, GoalOutcome.PAUSED, GoalOutcome.SKIPPED, GoalOutcome.MET, GoalOutcome.MISSED),
            goal.periods.map { it.outcome },
        )
        assertEquals(2, goal.goal.run)
        assertEquals("Met 2 of 3", goal.summary!!.let { "Met ${it.met} of ${it.counted}" })
        // The note is the athlete's alone, even on a Public copy of the goal.
        runWeekly(Visibility.PUBLIC, rkey = "3kpub", extra = """"pauses":[{"from":"2026-12-10"}],""")
        put(
            Nsid.GOAL_PAUSE_NOTE,
            Visibility.SELF,
            "3kpub",
            """{"note":"Shoulder","from":"2026-12-10","createdAt":"2026-12-10T12:00:00Z"}""",
        )
        assertNull(client.goals(dave).single().pauseNote)
        // A pause note written to a tier other than self isn't indexed.
        put(
            Nsid.GOAL_PAUSE_NOTE,
            Visibility.FOLLOWERS,
            "3kother",
            """{"note":"Knee","from":"2026-12-10","createdAt":"2026-12-10T12:00:00Z"}""",
        )
        assertEquals(2, runBlocking { db.tx { GoalPauseNotes.selectAll().count() } })
    }

    @Test
    fun aHiddenActivityCountsForItsAthleteAlone() = testApplication {
        start()
        runWeekly(Visibility.PUBLIC)
        run("3r1", "2026-12-07", 12_000)
        run("3r2", "2026-12-09", 10_000)
        // Labels come after a request, so the app has started and can't reset the trusted labelers.
        assertEquals(22_000, client.goals(dave).single().current!!.value)

        applyTestLabel(db, "did:plc:labeler", activityUri("3r2"), "!hide")

        assertEquals(12_000, client.goals(dave).single().current!!.value)
        assertEquals(22_000, client.goals(alice).single().current!!.value)
    }

    @Test
    fun theHistoryPreviewTotalsTheLastWeeks() = testApplication {
        start()
        run("3r1", "2026-11-24", 41_000)
        run("3r2", "2026-12-01", 36_000)
        run("3r3", "2026-12-08", 9_000)
        val values = client.ok(GetGoalHistoryPreview.method, "kind=volume&measure=distance&every=week&sports=run&periods=3", alice).values
        assertEquals(listOf(0, 41_000, 36_000), values)
    }

    /** A club-kind goal naming [uri] as its club goal. */
    private fun clubKindGoal(uri: String): String =
        """{"kind":"club","club":{"goal":{"uri":"$uri","cid":"$CLUB_GOAL_CID"}},"createdAt":"2026-11-01T12:00:00Z"}"""

    private companion object {
        const val CLUB_GOAL_CID = "bafyreihwzzyxpay7qndclffr6usq5te3of4fra7yucklue2b5ckxhq7aeq"
    }
}
