package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.PdsLookup
import io.github.solcott.activitytracker.appview.db.GoalMetMarks
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivitiesByStart
import io.github.solcott.activitytracker.lexicon.app.GetGear
import io.github.solcott.activitytracker.lexicon.app.GetGoals
import io.github.solcott.activitytracker.lexicon.app.GetTimeline
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.activities
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.selectAll

/** What follows a manual entry whose athlete corrected its start, duration or distance (record/manual-entry): the record rewritten. */
class EditedEntryTest : GearTestBase() {
    // Sunday Dec 13.
    private val now = Instant.parse("2026-12-13T18:00:00Z")
    private val clock =
        object : Clock {
            override fun now() = now
        }
    override val indexerClock: Clock = clock
    private val shoes = "3kshoes"

    private fun ApplicationTestBuilder.start() {
        application { appView(config.copy(signingKey = TEST_SIGNING_KEY), db, verifier, PdsLookup { "http://pds.test" }, clock = clock) }
        follow(carol, alice)
    }

    /** Alice's run [rkey], posted at [posted] whenever it started, as an edit rewrites it. */
    private fun run(rkey: String, start: String, meters: Long, posted: String, seconds: Long = 3000) =
        put(
            Nsid.FEED_ACTIVITY,
            Visibility.PUBLIC,
            rkey,
            """{"sport":"run","startedAt":"$start","elapsedTime":$seconds,"movingTime":$seconds,"distance":$meters,""" +
                """"gear":["${gearUri(shoes)}"],"createdAt":"$posted"}""",
        )

    private suspend fun <O> HttpClient.ok(method: XrpcQuery<*, O>, query: String, viewer: String = alice): O {
        val response =
            get("/xrpc/${method.nsid}?$query") {
                header(HttpHeaders.Authorization, "Bearer ${keys.getValue(viewer).serviceJwt(viewer, service, method.nsid)}")
            }
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return AtJson.decodeFromString(method.output, response.bodyAsText())
    }

    private suspend fun HttpClient.byStart(since: String, until: String) =
        ok(GetAuthorActivitiesByStart.method, "actor=$alice&since=${since}T00:00:00Z&until=${until}T00:00:00Z").activities.map {
            it.uri.rkey
        }

    private fun marks() = runBlocking {
        db.tx {
            GoalMetMarks.selectAll().associate { it[GoalMetMarks.periodStart] to it[GoalMetMarks.activityUri].substringAfterLast('/') }
        }
    }

    @Test
    fun aNewDayMovesItOnTheProfileAndInWhatIsReadByStart() = testApplication {
        start()
        run("3ka", "2026-12-12T07:00:00Z", 5_000, posted = "2026-12-12T09:00:00Z")
        run("3kb", "2026-12-13T07:00:00Z", 5_000, posted = "2026-12-13T09:00:00Z")
        suspend fun profile() = client.ok(GetAuthorActivities.method, "actor=$alice", carol).activities.map { it.uri.rkey }
        assertEquals(listOf("3kb", "3ka"), profile())

        run("3kb", "2026-12-03T07:00:00Z", 5_000, posted = "2026-12-13T09:00:00Z")
        assertEquals(listOf("3ka", "3kb"), profile())
        // The athlete's week, and what they're offered to combine with, are read by start.
        assertEquals(listOf<String?>("3ka"), client.byStart("2026-12-07", "2026-12-14"))
        assertEquals(listOf<String?>("3kb"), client.byStart("2026-12-03", "2026-12-04"))
    }

    @Test
    fun aGoalAndItsMarkFollowTheDistanceAndTheDay() = testApplication {
        start()
        put(
            Nsid.GOAL_GOAL,
            Visibility.SELF,
            "3kweekly",
            """{"kind":"volume","sports":["run"],"measure":"distance","every":"week","start":"2026-11-02",""" +
                """"targets":[{"from":"2026-11-02","value":40000}],"sayWhenMet":true,"createdAt":"2026-11-01T12:00:00Z"}""",
        )
        run("3kmon", "2026-12-07T07:00:00Z", 15_000, posted = "2026-12-07T09:00:00Z")
        run("3kfri", "2026-12-11T07:00:00Z", 25_000, posted = "2026-12-11T09:00:00Z")
        suspend fun counted() = client.ok(GetGoals.method, "actor=$alice").goals.single().current?.value
        assertEquals(40_000, counted())
        assertEquals(mapOf("2026-12-07" to "3kfri"), marks())

        run("3kfri", "2026-12-11T07:00:00Z", 2_500, posted = "2026-12-11T09:00:00Z")
        assertEquals(17_500, counted())
        assertEquals(emptyMap(), marks())

        run("3kfri", "2026-12-04T07:00:00Z", 40_000, posted = "2026-12-11T09:00:00Z")
        assertEquals(15_000, counted())
        assertEquals(mapOf("2026-11-30" to "3kfri"), marks())
    }

    @Test
    fun gearUseFollowsTheDurationDistanceAndDay() = testApplication {
        start()
        item(shoes, Visibility.PUBLIC, "Road shoes", type = "shoes")
        run("3ka", "2026-12-12T07:00:00Z", 5_000, posted = "2026-12-12T09:00:00Z")
        run("3kb", "2026-12-12T17:00:00Z", 5_000, posted = "2026-12-12T19:00:00Z")
        suspend fun totals() = client.ok(GetGear.method, "uri=${gearUri(shoes).encodeURLParameter()}").usage.totals
        assertEquals(1, totals().days)

        run("3kb", "2026-12-10T17:00:00Z", 8_000, posted = "2026-12-12T19:00:00Z", seconds = 4_000)
        assertEquals(listOf(2L, 13_000L, 7_000L), totals().let { listOf(it.days.toLong(), it.distance, it.movingTime) })
    }

    @Test
    fun aCorrectedEntryNeverRisesInAFeed() = testApplication {
        start()
        run("3kold", "2026-10-05T07:00:00Z", 102_000, posted = "2026-10-05T09:00:00Z")
        run("3knew", "2026-12-12T07:00:00Z", 5_000, posted = "2026-12-12T09:00:00Z")
        suspend fun feed() = client.ok(GetTimeline.method, "", carol).activities.map { it.uri.rkey }
        assertEquals(listOf("3knew", "3kold"), feed())

        run("3kold", "2026-10-05T07:00:00Z", 10_200, posted = "2026-10-05T09:00:00Z")
        assertEquals(listOf("3knew", "3kold"), feed())
        // Dated today by mistake: still where it was posted.
        run("3kold", "2026-12-13T07:00:00Z", 10_200, posted = "2026-10-05T09:00:00Z")
        assertEquals(listOf("3knew", "3kold"), feed())
    }

    /** feed/time-correction: by when it was recorded, for its own athlete alone, whatever tier holds the recorded start. */
    @Test
    fun aMovedActivityIsFoundByWhenItWasRecordedByItsAthleteAlone() = testApplication {
        start()
        run("3kplain", "2026-12-01T07:00:00Z", 5_000, posted = "2026-12-01T09:00:00Z")
        fun moved(rkey: String, recorded: String?, start: String = "2026-12-12T07:00:00Z") =
            put(
                Nsid.FEED_ACTIVITY,
                Visibility.PUBLIC,
                rkey,
                """{"sport":"run","startedAt":"$start","elapsedTime":3000,""" +
                    recorded?.let { """"recordedStart":{"at":"$it","utcOffset":9999},""" }.orEmpty() +
                    """"createdAt":"2026-12-12T09:00:00Z"}""",
            )
        moved("3kmoved", "2026-12-01T00:10:00Z")
        moved("3kzone", "2026-12-12T07:00:00Z")
        moved("3khidden", null)
        put(
            Nsid.FEED_ACTIVITY_DETAILS,
            Visibility.SELF,
            "3khidden",
            """{"activity":"at://$alice/${Nsid.FEED_ACTIVITY}/3khidden","startedAt":"2026-12-12T07:00:00Z",""" +
                """"recordedStart":{"at":"2026-12-01T03:00:00Z"},"createdAt":"2026-12-12T09:00:00Z"}""",
        )
        suspend fun recorded(viewer: String = alice, extra: String = "") =
            client.ok(
                GetAuthorActivitiesByStart.method,
                "actor=$alice&since=2026-12-01T00:00:00Z&until=2026-12-02T00:00:00Z&recorded=true$extra",
                viewer,
            )
        val first = recorded(extra = "&limit=1")
        assertEquals(listOf<String?>("3kmoved"), first.activities.map { it.uri.rkey })
        assertEquals(null, first.activities.single().record.recordedStart?.utcOffset, "an offset no zone has is dropped")
        assertEquals(
            listOf<String?>("3khidden"),
            recorded(extra = "&limit=1&cursor=${first.cursor?.encodeURLParameter()}").activities.map { it.uri.rkey },
        )
        assertEquals(emptyList(), recorded(carol).activities, "nobody else is told")
        assertEquals(listOf<String?>("3kplain"), client.byStart("2026-12-01", "2026-12-02"), "by start, as before")

        moved("3kmoved", null, start = "2026-12-01T00:10:00Z")
        assertEquals(listOf<String?>("3khidden"), recorded().activities.map { it.uri.rkey }, "restored")
    }
}
