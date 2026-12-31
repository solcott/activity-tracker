package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.db.GoalMetMarks
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetGoal
import io.github.solcott.activitytracker.lexicon.app.GetGoals
import io.github.solcott.activitytracker.lexicon.app.GetMarkPreview
import io.github.solcott.activitytracker.lexicon.app.GoalMet
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Mark goals' progress, counted live for each viewer, and their met marks (goals/goal-marks). */
class GoalMarksTest : SegmentTestBase() {
    private val goal = "3kmark"
    private val goalUri = "at://$alice/${Nsid.GOAL_GOAL}/$goal"

    @AfterTest fun forgetLabelers() = run { LabelSources.trusted = emptyList() }

    private fun ApplicationTestBuilder.start() = application { appView(config, db, verifier) }

    /** Alice's run [rkey] at [tier] on [day], over carol's 1 km segment at [speed] m/s: 1000 / [speed] seconds. */
    private fun run(rkey: String, day: String, speed: Double, tier: String = Visibility.PUBLIC) {
        activity(rkey, tier = tier, startedAt = "${day}T07:00:00Z", utcOffset = 0)
        track(rkey, speed = speed)
    }

    /** Alice's mark goal of [mark] at [tier], under [target], from Oct 1 to the end of the century. */
    private fun markGoal(mark: String, target: Int, tier: String = Visibility.PUBLIC, say: Boolean = true) =
        put(
            alice,
            Nsid.GOAL_GOAL,
            goal,
            """{"kind":"mark","mark":$mark,"start":"2026-10-01","end":"2099-01-01",""" +
                """"targets":[{"from":"2026-10-01","value":$target}],""" +
                (if (say) """"sayWhenMet":true,""" else "") +
                """"createdAt":"2026-10-01T12:00:00Z"}""",
            tier,
        )

    private val segmentMark
        get() = """{"subject":"segmentTime","segment":{"uri":"${segmentUri("3ks", carol)}","cid":"bafy3ks"}}"""

    /** Carol's segment, alice matching, a Public run at 4 m/s (250 s) on Oct 5 and an Only me one at 5 m/s (200 s) on Oct 6. */
    private fun twoTries(secondTier: String = Visibility.SELF) {
        segment("3ks", did = carol)
        matching(true)
        run("3ka", "2026-10-05", 4.0)
        run("3kb", "2026-10-06", 5.0, secondTier)
        match()
    }

    private suspend fun io.ktor.client.HttpClient.current(viewer: String): GoalPeriodView =
        xrpcOk(GetGoal.method, mapOf("uri" to goalUri), viewer).goal.current!!

    private fun marks(): Map<String, String?> = runBlocking {
        db.tx {
            GoalMetMarks.selectAll().associate { it[GoalMetMarks.activityUri].substringAfterLast('/') to it[GoalMetMarks.subject] }
        }
    }

    @Test
    fun aFollowerAndAnOnlyMeEffort() = testApplication {
        start()
        follow(bob, alice)
        twoTries()
        markGoal(segmentMark, target = 220)
        val own = client.current(alice)
        assertEquals(200, own.value)
        assertEquals(GoalOutcome.MET, own.outcome)
        assertEquals(listOf(250, 200), own.attempts.orEmpty().map { it.value })
        // Bob counts only the Public effort: not met, and he learns of no Only me run.
        val bobs = client.current(bob)
        assertEquals(250, bobs.value)
        assertEquals(GoalOutcome.IN_PROGRESS, bobs.outcome)
        assertEquals(listOf("2026-10-05"), bobs.attempts.orEmpty().map { it.day })
    }

    @Test
    fun aBlockedViewerSeesNoGoal() = testApplication {
        start()
        twoTries()
        markGoal(segmentMark, target = 220)
        block(alice, bob)
        // She answers as an unknown athlete, never "blocked".
        assertEquals(HttpStatusCode.BadRequest, client.xrpc(GetGoals.method, mapOf("actor" to alice), bob).status)
    }

    @Test
    fun theRideThatBeatTheTimeCarriesTheMark() = testApplication {
        start()
        twoTries(secondTier = Visibility.PUBLIC)
        markGoal(segmentMark, target = 220, tier = Visibility.SELF)
        assertEquals(mapOf("3kb" to "segmentTime"), marks())
        // Bob sees the mark on her public ride, naming no segment, while getting none of her goals.
        val activity = client.xrpcOk(GetActivity.method, mapOf("uri" to activityUri("3kb")), bob).activity
        assertEquals(listOf(GoalMet(kind = "mark", subject = "segmentTime")), activity.goalsMet)
        assertTrue(client.xrpcOk(GetGoals.method, mapOf("actor" to alice), bob).goals.isEmpty())
    }

    @Test
    fun aRideMovedToAnotherTierKeepsItsMark() = testApplication {
        start()
        twoTries(secondTier = Visibility.PUBLIC)
        markGoal(segmentMark, target = 220)
        assertEquals(setOf("3kb"), marks().keys)
        // Only the activity moves: its effort follows in a `tiers` job, after the indexer derived the marks.
        activity("3kb", tier = Visibility.FOLLOWERS, startedAt = "2026-10-06T07:00:00Z", utcOffset = 0)
        match()
        assertEquals(setOf("3kb"), marks().keys)
    }

    @Test
    fun aSlowerRematchTakesTheMarkAway() = testApplication {
        start()
        twoTries(secondTier = Visibility.PUBLIC)
        markGoal(segmentMark, target = 220)
        assertEquals(setOf("3kb"), marks().keys)
        // Trimmed so its pass is slower: the matcher's new effort no longer beats the time.
        track("3kb", speed = 3.0)
        match()
        assertTrue(marks().isEmpty())
    }

    @Test
    fun anFtpMarkNeverMarksAndKeptOnlyMeShowsOnlyToAlice() = testApplication {
        start()
        follow(bob, alice)
        put(
            alice,
            Nsid.ACTOR_PRIVATE_DETAILS,
            "self",
            """{"details":{"training":{"history":[{"threshold":"functionalThresholdPower","value":280,""" +
                """"setAt":"2026-11-01T00:00:00Z"}]}}}""",
            Visibility.SELF,
        )
        markGoal("""{"subject":"ftp"}""", target = 275)
        assertEquals(280, client.current(alice).value)
        assertEquals(GoalOutcome.MET, client.current(alice).outcome)
        assertTrue(client.current(bob).attempts.orEmpty().isEmpty())
        assertTrue(marks().isEmpty())
    }

    @Test
    fun anFtpCountsCyclingsOverrideAndNoOtherSports() = testApplication {
        start()
        put(
            alice,
            Nsid.ACTOR_PRIVATE_DETAILS,
            "self",
            """{"details":{"training":{"history":[{"threshold":"functionalThresholdPower","value":280,""" +
                """"setAt":"2026-11-01T00:00:00Z"}],"sports":[""" +
                """{"sport":"ride","functionalThresholdPower":300,"setAt":{"functionalThresholdPower":"2026-11-05T00:00:00Z"}},""" +
                """{"sport":"run","functionalThresholdPower":350,"setAt":{"functionalThresholdPower":"2026-11-09T00:00:00Z"}}]}}}""",
            Visibility.SELF,
        )
        markGoal("""{"subject":"ftp"}""", target = 290)
        val own = client.current(alice)
        assertEquals(listOf(280, 300), own.attempts.orEmpty().map { it.value })
        assertEquals(300, own.value)
        assertEquals(GoalOutcome.MET, own.outcome)
    }

    @Test
    fun aDistanceTimeCountsBestEffortsAtTheViewersTier() = testApplication {
        start()
        follow(bob, alice)
        activity("3kr", startedAt = "2026-10-07T07:00:00Z", utcOffset = 0)
        put(
            alice,
            Nsid.FEED_ACTIVITY_DETAILS,
            "3kr",
            """{"activity":"${activityUri("3kr")}","bestEfforts":[{"distance":5000,"seconds":1290}],"createdAt":"2026-10-07T08:00:00Z"}""",
            Visibility.SELF,
        )
        markGoal("""{"subject":"distanceTime","distance":5000}""", target = 1300)
        assertEquals(1290, client.current(alice).value)
        // The mark goes with the activity to whoever sees it, so a best effort only an Only me details record lists marks nothing.
        assertEquals(emptyMap(), marks())
        assertTrue(client.current(bob).attempts.orEmpty().isEmpty())
    }

    @Test
    fun aHiddenRunsBestEffortCountsForItsAthleteAlone() = testApplication {
        start()
        follow(bob, alice)
        activity("3kr", startedAt = "2026-10-07T07:00:00Z", utcOffset = 0)
        put(
            alice,
            Nsid.FEED_ACTIVITY_DETAILS,
            "3kr",
            """{"activity":"${activityUri("3kr")}","bestEfforts":[{"distance":5000,"seconds":1290}],"createdAt":"2026-10-07T08:00:00Z"}""",
            Visibility.FOLLOWERS,
        )
        markGoal("""{"subject":"distanceTime","distance":5000}""", target = 1300)
        // Labels come after a request, so the app has started and can't reset the trusted labelers.
        assertEquals(listOf(1290), client.current(bob).attempts.orEmpty().map { it.value })

        applyTestLabel(db, "did:plc:labeler", activityUri("3kr"), "!hide")

        assertTrue(client.current(bob).attempts.orEmpty().isEmpty())
        assertEquals(1290, client.current(alice).value)
    }

    @Test
    fun thePreviewIsTheAthletesOwn() = testApplication {
        start()
        twoTries()
        val preview = client.xrpcOk(GetMarkPreview.method, mapOf("subject" to "segmentTime", "segment" to segmentUri("3ks", carol)), alice)
        assertEquals(200, preview.best)
        assertEquals(listOf(segmentUri("3ks", carol)), preview.segments.map { it.uri.value })
        assertEquals(HttpStatusCode.Unauthorized, client.xrpc(GetMarkPreview.method, mapOf("subject" to "ftp")).status)
        val bobs = client.xrpcOk(GetMarkPreview.method, mapOf("subject" to "segmentTime", "segment" to segmentUri("3ks", carol)), bob)
        assertEquals(null, bobs.best)
        assertTrue(bobs.segments.isEmpty())
    }
}
