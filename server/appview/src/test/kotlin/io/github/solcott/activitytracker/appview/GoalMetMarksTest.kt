package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.PdsLookup
import io.github.solcott.activitytracker.appview.db.GoalMetMarks
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.labels.LabelStore
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetGoal
import io.github.solcott.activitytracker.lexicon.app.GetGoals
import io.github.solcott.activitytracker.lexicon.app.GetTimeline
import io.github.solcott.activitytracker.lexicon.app.GoalMet
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.activities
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlin.time.measureTime
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Which activity a met goal marks, kept as the athlete's activities and goals change (goals/goal-met-marks). */
class GoalMetMarksTest : GearTestBase() {
    // Sunday Dec 13: the week of Dec 7 has run its course.
    private val now = Instant.parse("2026-12-13T18:00:00Z")
    private val clock =
        object : Clock {
            override fun now() = now
        }
    override val indexerClock: Clock = clock
    private val weekly = "3kweekly"
    private val weeklyUri = "at://$alice/${Nsid.GOAL_GOAL}/$weekly"

    private fun ApplicationTestBuilder.start(labeler: String? = null) {
        val configured = config.copy(signingKey = TEST_SIGNING_KEY)
        application {
            appView(
                labeler?.let { configured.copy(labeler = AppViewConfig.Labeler(it, "http://labeler.test")) } ?: configured,
                db,
                verifier,
                PdsLookup { "http://pds.test" },
                clock = clock,
            )
        }
        // Started now, so the labeler it trusts is set before a test applies a label.
        runBlocking { startApplication() }
    }

    /** "Run 40 km a week", Only me, saying when it's met unless [say] is false, with [extra] fields (each with a trailing comma). */
    private fun runWeekly(say: Boolean = true, target: Int = 40_000, extra: String = "") =
        put(
            Nsid.GOAL_GOAL,
            Visibility.SELF,
            weekly,
            """{"kind":"volume","sports":["run"],"measure":"distance","every":"week","start":"2026-11-02",""" +
                """"targets":[{"from":"2026-11-02","value":$target}],""" +
                (if (say) """"sayWhenMet":true,""" else "") +
                """$extra"createdAt":"2026-11-01T12:00:00Z"}""",
        )

    private fun run(rkey: String, day: String, meters: Long, tier: String = Visibility.PUBLIC) =
        activity(rkey, tier, sport = "run", start = "${day}T07:00:00Z", stats = """"distance":$meters,""")

    /** The marks, as period start to the marked activity's rkey. */
    private fun marks(): Map<String, String> = runBlocking {
        db.tx {
            GoalMetMarks.selectAll().associate { it[GoalMetMarks.periodStart] to it[GoalMetMarks.activityUri].substringAfterLast('/') }
        }
    }

    /** The week of Dec 7: 15 km Monday, 15 km Wednesday, 12 km Friday. */
    private fun theWeek() {
        run("3rmon", "2026-12-07", 15_000)
        run("3rwed", "2026-12-09", 15_000)
        run("3rfri", "2026-12-11", 12_000)
    }

    @Test
    fun theRunThatCrossedTheLineCarriesTheMark() = testApplication {
        start()
        runWeekly()
        theWeek()
        assertEquals(mapOf("2026-12-07" to "3rfri"), marks())
        val row = runBlocking { db.tx { GoalMetMarks.selectAll().single() } }
        assertEquals("volume", row[GoalMetMarks.kind])
        assertEquals("distance", row[GoalMetMarks.measure])
        assertEquals("week", row[GoalMetMarks.every])
        assertEquals(weeklyUri, row[GoalMetMarks.goalUri])
    }

    @Test
    fun offByDefault() = testApplication {
        start()
        runWeekly(say = false)
        theWeek()
        assertTrue(marks().isEmpty())
    }

    @Test
    fun anOnlyMeRunCountsAndCanCarryTheMark() = testApplication {
        start()
        runWeekly()
        run("3rmon", "2026-12-07", 20_000)
        run("3rwed", "2026-12-09", 25_000, Visibility.SELF)
        assertEquals(mapOf("2026-12-07" to "3rwed"), marks())
    }

    @Test
    fun aSkippedWeekMarksNothing() = testApplication {
        start()
        runWeekly(extra = """"skips":["2026-11-30"],""")
        run("3rsk", "2026-12-01", 45_000)
        assertTrue(marks().isEmpty())
    }

    @Test
    fun deletingTheRunBeforeTakesTheMarkAway() = testApplication {
        start()
        runWeekly()
        theWeek()
        remove(Nsid.FEED_ACTIVITY, Visibility.PUBLIC, "3rwed")
        assertTrue(marks().isEmpty())
    }

    @Test
    fun importingAnEarlierRunMovesTheMark() = testApplication {
        start()
        runWeekly()
        theWeek()
        run("3rtue", "2026-12-08", 20_000)
        assertEquals(mapOf("2026-12-07" to "3rwed"), marks())
    }

    @Test
    fun turningItOffTakesEveryMarkAway() = testApplication {
        start()
        runWeekly()
        theWeek()
        run("3rlast", "2026-12-02", 41_000)
        assertEquals(2, marks().size)
        runWeekly(say = false)
        assertTrue(marks().isEmpty())
    }

    @Test
    fun aRaisedTargetMovesTheMark() = testApplication {
        start()
        runWeekly(target = 30_000)
        theWeek()
        assertEquals(mapOf("2026-12-07" to "3rwed"), marks())
        runWeekly(target = 40_000)
        assertEquals(mapOf("2026-12-07" to "3rfri"), marks())
    }

    @Test
    fun aCombinedActivityIsMarkedUnderItsOwnUri() = testApplication {
        start()
        runWeekly()
        run("3kw", "2026-12-07", 41_000)
        run("3ke", "2026-12-07", 41_000)
        put(
            Nsid.FEED_ACTIVITY,
            Visibility.PUBLIC,
            "3kc",
            """{"sport":"run","startedAt":"2026-12-07T07:00:00Z","elapsedTime":3600,"distance":41000,""" +
                """"createdAt":"2026-12-07T09:00:00Z",""" +
                """"combined":{"members":["${activityUri("3kw")}","${activityUri("3ke")}"],"sources":[]}}""",
        )
        assertEquals(mapOf("2026-12-07" to "3kc"), marks())
    }

    @Test
    fun aRaceMetOnItsDate() = testApplication {
        start()
        put(
            Nsid.GOAL_GOAL,
            Visibility.SELF,
            "3krace",
            """{"kind":"event","name":"Salt Lake Marathon","sports":["run"],"sayWhenMet":true,""" +
                """"event":{"date":"2026-12-06","distance":42195,"time":12600},"createdAt":"2026-11-01T12:00:00Z"}""",
        )
        activity("3rslow", sport = "run", start = "2026-12-06T06:00:00Z", elapsed = 13_000, stats = """"distance":42300,""")
        activity("3rrace", sport = "run", start = "2026-12-06T14:00:00Z", elapsed = 12_460, stats = """"distance":42300,""")
        assertEquals(mapOf("2026-12-06" to "3rrace"), marks())
        val row = runBlocking { db.tx { GoalMetMarks.selectAll().single() } }
        assertEquals(null, row[GoalMetMarks.measure])
        assertEquals(null, row[GoalMetMarks.every])
    }

    @Test
    fun aRaceMarksTheFastestTryTheGoalPageShows() = testApplication {
        start()
        put(
            Nsid.GOAL_GOAL,
            Visibility.SELF,
            "3krace",
            """{"kind":"event","name":"Salt Lake Marathon","sports":["run"],"sayWhenMet":true,""" +
                """"event":{"date":"2026-12-06","distance":42195,"time":12600},"createdAt":"2026-11-01T12:00:00Z"}""",
        )
        // Both qualify; the later one is faster, so it carries the mark and its time is the page's.
        activity("3rfirst", sport = "run", start = "2026-12-06T06:00:00Z", elapsed = 12_500, stats = """"distance":42300,""")
        activity("3rfast", sport = "run", start = "2026-12-06T14:00:00Z", elapsed = 12_100, stats = """"distance":42200,""")
        assertEquals(mapOf("2026-12-06" to "3rfast"), marks())
        val uri = "at://$alice/${Nsid.GOAL_GOAL}/3krace".encodeURLParameter()
        val current = client.ok(GetGoal.method, "uri=$uri&today=2026-12-13", alice).goal.current!!
        assertEquals(12_100, current.eventTime)
        assertEquals(activityUri("3rfast"), current.metBy?.uri?.value)
    }

    @Test
    fun anActivityCarriesAtMostTheLexiconsGoalsMet() = testApplication {
        start()
        // Volume of each measure and sessions, each every week, month and year and once over December: 16 marks that read apart, and a
        // race on the same day, a 17th.
        val spans =
            listOf(
                """every":"week","start":"2026-11-02""",
                """every":"month","start":"2026-11-01""",
                """every":"year","start":"2026-01-01""",
            )
        val measures = listOf("distance", "movingTime", "elevationGain")
        var n = 0
        fun goal(fields: String) =
            put(
                Nsid.GOAL_GOAL,
                Visibility.SELF,
                "3kg${n++}",
                """{$fields,"sayWhenMet":true,"targets":[{"from":"2026-01-01","value":1}],"createdAt":"2025-12-01T12:00:00Z"}""",
            )
        for (span in spans) {
            measures.forEach { goal(""""kind":"volume","measure":"$it","$span"""") }
            goal(""""kind":"sessions","$span"""")
        }
        measures.forEach { goal(""""kind":"volume","measure":"$it","start":"2026-12-01","end":"2026-12-31"""") }
        goal(""""kind":"sessions","start":"2026-12-01","end":"2026-12-31"""")
        put(
            Nsid.GOAL_GOAL,
            Visibility.SELF,
            "3krace",
            """{"kind":"event","sports":["run"],"sayWhenMet":true,"event":{"date":"2026-12-07","distance":1000},""" +
                """"createdAt":"2026-11-01T12:00:00Z"}""",
        )
        val stats = """"distance":20000,"movingTime":3600,"elevationGain":300,"""
        activity("3rbig", sport = "run", start = "2026-12-07T07:00:00Z", stats = stats)
        assertEquals(17, runBlocking { db.tx { GoalMetMarks.selectAll().count() } })
        val served = client.activityOf("3rbig", alice).goalsMet.orEmpty()
        assertEquals(ActivityView.MAX_GOALS_MET, served.size)
        assertEquals(served.distinct(), served)
    }

    @Test
    fun aTakedownMovesTheMark() = testApplication {
        val labeler = "did:plc:labeler"
        start(labeler)
        runWeekly()
        theWeek()
        run("3rsat", "2026-12-12", 15_000)
        val store = LabelStore(db, labeler, null, clock)
        runBlocking { store.apply(labeler, 1, listOf(testLabel(labeler, activityUri("3rwed"), "!takedown", "2026-12-13T10:00:00Z"))) }
        assertEquals(mapOf("2026-12-07" to "3rsat"), marks())
    }

    @Test
    fun anExpiredTakedownMovesTheMarkBack() = testApplication {
        val labeler = "did:plc:labeler"
        start(labeler)
        runWeekly()
        theWeek()
        run("3rsat", "2026-12-12", 15_000)
        // Reads tell an expired label by the system's clock, so it ends after the test, and the sweep runs later still.
        val ends = Clock.System.now() + 1.hours
        val takedown = testLabel(labeler, activityUri("3rwed"), "!takedown", "2026-12-13T10:00:00Z", labelExtras(exp = "$ends"))
        runBlocking { LabelStore(db, labeler, null, clock).apply(labeler, 1, listOf(takedown)) }
        assertEquals(mapOf("2026-12-07" to "3rsat"), marks())
        val later =
            object : Clock {
                override fun now() = ends + 1.hours
            }
        runBlocking { LabelStore(db, labeler, null, later).sweepExpired() }
        assertEquals(mapOf("2026-12-07" to "3rfri"), marks())
    }

    @Test
    fun threeYearsOfWeeksRederiveQuickly() = testApplication {
        start()
        put(
            Nsid.GOAL_GOAL,
            Visibility.SELF,
            weekly,
            """{"kind":"volume","sports":["run"],"measure":"distance","every":"week","start":"2023-12-11","sayWhenMet":true,""" +
                """"targets":[{"from":"2023-12-11","value":10000}],"createdAt":"2023-12-10T12:00:00Z"}""",
        )
        var day = LocalDate(2023, 12, 11)
        var n = 0
        while (day < LocalDate(2026, 12, 7)) {
            run("3r${n.toString().padStart(4, '0')}", day.toString(), 11_000)
            day = day.plus(DatePeriod(days = 7))
            n++
        }
        assertEquals(n, marks().size)
        val took = measureTime { run("3rlast", "2026-12-08", 11_000) }
        assertEquals(n + 1, marks().size)
        assertTrue(took.inWholeMilliseconds < 2_000, "rederiving $n weeks took $took")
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

    private suspend fun HttpClient.activityStatus(rkey: String, viewer: String): HttpStatusCode =
        call(GetActivity.method, "uri=${activityUri(rkey).encodeURLParameter()}", viewer).status

    private suspend fun HttpClient.activityOf(rkey: String, viewer: String) =
        ok(GetActivity.method, "uri=${activityUri(rkey).encodeURLParameter()}", viewer).activity

    private val weeklyDistance = GoalMet(kind = "volume", measure = "distance", every = "week")

    @Test
    fun aMarkGoesWhereverItsActivityGoes() = testApplication {
        start()
        follow(bob, alice)
        runWeekly()
        theWeek()
        assertEquals(listOf(weeklyDistance), client.activityOf("3rfri", bob).goalsMet)
        assertNull(client.activityOf("3rwed", bob).goalsMet)
        val authors = client.ok(GetAuthorActivities.method, "actor=$alice", bob).activities
        assertEquals(listOf(weeklyDistance), authors.single { it.uri.rkey == "3rfri" }.goalsMet)
        val timeline = client.ok(GetTimeline.method, "", bob).activities
        assertEquals(listOf(weeklyDistance), timeline.single { it.uri.rkey == "3rfri" }.goalsMet)
        // The goal itself stays Only me.
        assertTrue(client.ok(GetGoals.method, "actor=$alice", bob).goals.isEmpty())
        // A block hides the run, and its mark with it.
        commit(alice, Nsid.BSKY_GRAPH_BLOCK, "3kblock", """{"subject":"$bob","createdAt":"2026-12-01T00:00:00Z"}""")
        assertEquals(HttpStatusCode.BadRequest, client.activityStatus("3rfri", bob))
    }

    @Test
    fun anOnlyMeRunsMarkIsTheAthletesAlone() = testApplication {
        start()
        follow(bob, alice)
        runWeekly()
        run("3rmon", "2026-12-07", 20_000)
        run("3rwed", "2026-12-09", 25_000, Visibility.SELF)
        assertEquals(listOf(weeklyDistance), client.activityOf("3rwed", alice).goalsMet)
        assertEquals(HttpStatusCode.BadRequest, client.activityStatus("3rwed", bob))
        assertNull(client.activityOf("3rmon", bob).goalsMet)
    }

    @Test
    fun twoMarksThatReadTheSameAreServedOnce() = testApplication {
        start()
        runWeekly()
        put(
            Nsid.GOAL_GOAL,
            Visibility.SELF,
            "3kevery",
            """{"kind":"volume","measure":"distance","every":"week","start":"2026-11-02","sayWhenMet":true,""" +
                """"targets":[{"from":"2026-11-02","value":40000}],"createdAt":"2026-11-01T12:00:00Z"}""",
        )
        run("3rlong", "2026-12-07", 41_000)
        // Two goals, two rows: one mark served.
        assertEquals(2, runBlocking { db.tx { GoalMetMarks.selectAll().count() } })
        assertEquals(listOf(weeklyDistance), client.activityOf("3rlong", alice).goalsMet)
    }

    @Test
    fun onlyTheAthleteIsToldWhichRunShowsTheMark() = testApplication {
        start()
        follow(carol, alice)
        put(
            Nsid.GOAL_GOAL,
            Visibility.FOLLOWERS,
            weekly,
            """{"kind":"volume","sports":["run"],"measure":"distance","every":"week","start":"2026-11-02","sayWhenMet":true,""" +
                """"targets":[{"from":"2026-11-02","value":40000}],"createdAt":"2026-11-01T12:00:00Z"}""",
        )
        theWeek()
        val uri = weeklyUri.encodeURLParameter()
        val alices = client.ok(GetGoal.method, "uri=$uri&today=2026-12-13", alice).goal.current!!
        assertEquals(activityUri("3rfri"), alices.metBy?.uri?.value)
        assertEquals("2026-12-11", alices.metBy?.startedOn)
        assertEquals("run", alices.metBy?.sport)
        val listed = client.ok(GetGoals.method, "actor=$alice&today=2026-12-13", alice).goals.single()
        assertEquals(activityUri("3rfri"), listed.current?.metBy?.uri?.value)
        assertNull(client.ok(GetGoal.method, "uri=$uri&today=2026-12-13", carol).goal.current!!.metBy)
        assertNull(client.ok(GetGoals.method, "actor=$alice&today=2026-12-13", carol).goals.single().current!!.metBy)
    }
}
