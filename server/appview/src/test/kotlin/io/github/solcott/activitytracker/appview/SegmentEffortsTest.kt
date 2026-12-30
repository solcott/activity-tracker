package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetActivitySegments
import io.github.solcott.activitytracker.lexicon.app.GetSegmentEfforts
import io.github.solcott.activitytracker.lexicon.app.PersonalMark
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.client.HttpClient
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.measureTimedValue
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.batchInsert

/** `getActivitySegments` and `getSegmentEfforts` (segments/segment-efforts): efforts served only at their narrowest tier. */
class SegmentEffortsTest : SegmentTestBase() {
    /** Alice's run [rkey] at [tier] along the segment, matched. Bob follows Alice; Carol is a stranger. */
    private fun run(rkey: String, tier: String = Visibility.PUBLIC, speed: Double = 5.0) {
        activity(rkey, tier = tier)
        track(rkey, speed = speed)
    }

    private fun setUp() {
        matching(true)
        follow(bob, alice)
        segment("3ks", did = carol)
    }

    private suspend fun HttpClient.segmentsOf(rkey: String, viewer: String?) =
        xrpcOk(GetActivitySegments.method, mapOf("activity" to activityUri(rkey)), viewer).efforts

    private suspend fun HttpClient.hidden(rkey: String, viewer: String?) =
        assertEquals("NotFound", xrpcError(GetActivitySegments.method, mapOf("activity" to activityUri(rkey)), viewer))

    @Test
    fun effortsFollowTheActivitysTier() = testApplication {
        application { appView(config, db, verifier) }
        setUp()
        run("3ka")
        run("3kb", Visibility.FOLLOWERS)
        run("3kc", Visibility.SELF)
        match()

        for (viewer in listOf(null, carol, bob, alice)) assertEquals(1, client.segmentsOf("3ka", viewer).size, "public, to $viewer")
        assertEquals(1, client.segmentsOf("3kb", bob).size)
        assertEquals(1, client.segmentsOf("3kb", alice).size)
        client.hidden("3kb", carol)
        client.hidden("3kb", null)
        assertEquals(1, client.segmentsOf("3kc", alice).size)
        client.hidden("3kc", bob)

        val effort = client.segmentsOf("3ka", carol).single()
        assertEquals(segmentUri("3ks", carol), effort.segment.uri.value)
        assertEquals("Hill", effort.segment.name)
        assertEquals(20, effort.startOffset)
        assertEquals(200, effort.elapsed)
        assertEquals("2026-10-06", effort.startedOn)
        assertEquals(true, effort.best)
        assertEquals(SegmentStatus.PROPOSED, effort.segment.status)
    }

    @Test
    fun aMapCategoryNarrowerThanTheActivityHidesItsEfforts() = testApplication {
        application { appView(config, db, verifier) }
        setUp()
        run("3ka")
        put(
            alice,
            Nsid.FEED_ACTIVITY_DETAILS,
            "3ka",
            """{"activity":"${activityUri("3ka")}","polyline":"_p~iF~ps|U","createdAt":"2026-10-05T08:00:00Z"}""",
            Visibility.FOLLOWERS,
        )
        match()

        assertEquals(emptyList(), client.segmentsOf("3ka", carol), "the activity is visible, its efforts aren't")
        assertEquals(1, client.segmentsOf("3ka", bob).size)
        assertEquals(
            emptyList(),
            client.xrpcOk(GetSegmentEfforts.method, mapOf("segment" to segmentUri("3ks", carol), "actor" to alice), carol).efforts,
        )
    }

    @Test
    fun aBlockedViewerSeesNothing() = testApplication {
        application { appView(config, db, verifier) }
        setUp()
        run("3ka")
        match()
        block(alice, bob)

        client.hidden("3ka", bob)
        assertEquals(
            emptyList(),
            client.xrpcOk(GetSegmentEfforts.method, mapOf("segment" to segmentUri("3ks", carol), "actor" to alice), bob).efforts,
        )
    }

    @Test
    fun anAthletesEffortsAreListedFastestFirstAndPaged() = testApplication {
        application { appView(config, db, verifier) }
        setUp()
        run("3ka", speed = 4.0)
        run("3kb", speed = 5.0)
        run("3kc", speed = 2.5)
        run("3kd", Visibility.FOLLOWERS, speed = 10.0)
        match()

        val query = mapOf("segment" to segmentUri("3ks", carol), "actor" to alice)
        val own = client.xrpcOk(GetSegmentEfforts.method, query, alice).efforts
        assertEquals(listOf("3kd", "3kb", "3ka", "3kc").map { activityUri(it) }, own.map { it.activity.value })
        assertEquals(listOf(true, null, null, null), own.map { it.best })

        val first = client.xrpcOk(GetSegmentEfforts.method, query + ("limit" to "2"), alice)
        assertEquals(listOf("3kd", "3kb").map { activityUri(it) }, first.efforts.map { it.activity.value })
        val second = client.xrpcOk(GetSegmentEfforts.method, query + mapOf("limit" to "2", "cursor" to first.cursor!!), alice)
        assertEquals(listOf("3ka", "3kc").map { activityUri(it) }, second.efforts.map { it.activity.value })

        // A stranger sees the three public ones, the fastest of those marked best.
        val stranger = client.xrpcOk(GetSegmentEfforts.method, query, carol).efforts
        assertEquals(listOf("3kb", "3ka", "3kc").map { activityUri(it) }, stranger.map { it.activity.value })
        assertEquals(true, stranger.first().best)

        assertEquals("NotFound", client.xrpcError(GetSegmentEfforts.method, mapOf("segment" to segmentUri("3kx"), "actor" to alice)))
        assertNull(client.xrpcOk(GetSegmentEfforts.method, query + ("actor" to "nobody.test")).cursor)
    }

    @Test
    fun anActivitysEffortsAreInTheOrderTheyBegan() = testApplication {
        application { appView(config, db, verifier) }
        setUp()
        // A second segment further along the same line: 1.2 to 1.6 km.
        segment("3kt", path = listOf(0.0 to 1200.0, 0.0 to 1600.0), did = carol)
        activity("3ka")
        track("3ka", pieces = listOf(listOf(0.0 to -100.0, 0.0 to 1700.0)))
        match()

        val efforts = client.segmentsOf("3ka", alice)
        assertEquals(listOf(segmentUri("3ks", carol), segmentUri("3kt", carol)), efforts.map { it.segment.uri.value })
    }

    // segments/personal-marks

    /** Alice's run [rkey] on [day] of 2026 (`MM-DD`) at [tier], covering the segment in [seconds]. */
    private fun runOn(day: String, rkey: String, seconds: Int, tier: String = Visibility.PUBLIC, extra: String = "") {
        activity(rkey, tier = tier, startedAt = "2026-${day}T10:00:00Z", extra = extra)
        track(rkey, speed = 1000.0 / seconds)
    }

    /** The mark and gain, in seconds, [viewer] is served on alice's run [rkey]. */
    private suspend fun HttpClient.markOf(rkey: String, viewer: String?): Pair<String?, Int?> =
        segmentsOf(rkey, viewer).single().let { it.personalMark to it.gainMs?.div(1000) }

    private val everyone = listOf(alice, bob, carol, null)

    @Test
    fun everyViewerIsServedTheSameMarkAndOnlyThoseWhoSeeTheBeatenTimeItsGain() = testApplication {
        application { appView(config, db, verifier) }
        setUp()
        runOn("05-01", "3ka", 250, Visibility.SELF)
        runOn("06-01", "3kb", 200)
        runOn("07-01", "3kc", 160)
        runOn("08-01", "3kd", 125, Visibility.FOLLOWERS)
        runOn("09-01", "3ke", 100)
        match()

        assertEquals(PersonalMark.FIRST_TIME to null, client.markOf("3ka", alice))
        assertEquals(PersonalMark.PR to 50, client.markOf("3kb", alice))
        for (viewer in listOf(bob, carol, null)) assertEquals(
            PersonalMark.PR to null,
            client.markOf("3kb", viewer),
            "over Only me, to $viewer",
        )
        for (viewer in everyone) assertEquals(PersonalMark.PR to 40, client.markOf("3kc", viewer), "over a public one, to $viewer")
        for (viewer in listOf(alice, bob)) assertEquals(PersonalMark.PR to 25, client.markOf("3ke", viewer), "over Followers, to $viewer")
        for (viewer in listOf(carol, null)) assertEquals(
            PersonalMark.PR to null,
            client.markOf("3ke", viewer),
            "over Followers, to $viewer",
        )
        client.hidden("3ka", bob)

        // The segment's page serves the same marks, and best stays the fastest now that the viewer may see.
        val query = mapOf("segment" to segmentUri("3ks", carol), "actor" to alice)
        val listed = client.xrpcOk(GetSegmentEfforts.method, query, carol).efforts
        assertEquals(listOf("3ke", "3kc", "3kb").map { activityUri(it) }, listed.map { it.activity.value })
        assertEquals(listOf(PersonalMark.PR, PersonalMark.PR, PersonalMark.PR), listed.map { it.personalMark })
        assertEquals(listOf(null, 40_000, null), listed.map { it.gainMs })
        assertEquals(listOf(true, null, null), listed.map { it.best })
        // A page of the list is marked over all of it.
        val first = client.xrpcOk(GetSegmentEfforts.method, query + ("limit" to "1"), alice)
        val second = client.xrpcOk(GetSegmentEfforts.method, query + mapOf("limit" to "1", "cursor" to first.cursor!!), alice)
        assertEquals(PersonalMark.PR to 35_000, second.efforts.single().let { it.personalMark to it.gainMs })
    }

    @Test
    fun aFasterHiddenRunMakesAVisibleOneSecondBest() = testApplication {
        application { appView(config, db, verifier) }
        setUp()
        runOn("05-01", "3ka", 100, Visibility.SELF)
        runOn("06-01", "3kb", 200)
        runOn("07-01", "3kc", 125)
        match()

        for (viewer in everyone) assertEquals(PersonalMark.SECOND_BEST to null, client.markOf("3kc", viewer), "to $viewer")
        assertEquals(true, client.segmentsOf("3kc", bob).single().best, "the fastest bob may see")
        assertNull(client.segmentsOf("3kc", alice).single().best)
    }

    @Test
    fun marksFollowTheAthletesActivities() = testApplication {
        application { appView(config, db, verifier) }
        setUp()
        runOn("06-01", "3kb", 200)
        runOn("07-01", "3kc", 160)
        match()
        assertEquals(PersonalMark.PR to 40, client.markOf("3kc", bob))

        // An older, faster run is imported.
        runOn("05-01", "3ka", 125)
        match()
        assertEquals(PersonalMark.FIRST_TIME to null, client.markOf("3ka", bob))
        assertEquals(PersonalMark.SECOND_BEST to null, client.markOf("3kc", bob))

        // It's trimmed to before the segment.
        track("3ka", pieces = listOf(listOf(0.0 to -400.0, 0.0 to -50.0)))
        match()
        assertEquals(PersonalMark.PR to 40, client.markOf("3kc", bob))

        // June's run becomes part of a combined activity, whose own effort is what July's beat.
        activity("3kx", startedAt = "2026-06-01T12:00:00Z")
        runOn(
            "06-01",
            "3km",
            250,
            extra = """"combined":{"members":["${activityUri("3kb")}","${activityUri("3kx")}"],"sources":[]},""",
        )
        match()
        assertEquals(PersonalMark.FIRST_TIME to null, client.markOf("3km", bob))
        assertEquals(PersonalMark.PR to 90, client.markOf("3kc", bob))

        // And once every earlier one is deleted, July's was the first.
        for (rkey in listOf("3km", "3kb", "3kx", "3ka")) remove(alice, Nsid.FEED_ACTIVITY, rkey)
        match()
        assertEquals(PersonalMark.FIRST_TIME to null, client.markOf("3kc", bob))
    }

    @Test
    fun anImplausibleRunIsNeitherMarkedNorBeaten() = testApplication {
        application { appView(config, db, verifier) }
        setUp()
        runOn("05-01", "3ka", 200)
        runOn("06-01", "3kb", 20)
        runOn("07-01", "3kc", 160)
        match()

        assertEquals(null to null, client.markOf("3kb", alice))
        assertEquals(PersonalMark.PR to 40, client.markOf("3kc", alice))
    }

    @Test
    fun hundredsOfEarlierEffortsOnEverySegmentAreMarkedQuickly() = testApplication {
        application { appView(config, db, verifier) }
        matching(true)
        val segments = List(30) { "3ks${it.toString().padStart(2, '0')}" }
        segments.forEachIndexed { i, rkey -> segment(rkey, path = listOf(i * 500.0 to 0.0, i * 500.0 to 1000.0), did = importer) }
        val runs = List(501) { "3kr${it.toString().padStart(3, '0')}" }
        runs.forEachIndexed { i, rkey ->
            activity(rkey, tier = if (i % 2 == 0) Visibility.PUBLIC else Visibility.SELF, startedAt = "${2020 + i / 100}-01-01T00:00:00Z")
        }
        val rows = runs.flatMapIndexed { i, run -> segments.mapIndexed { n, segment -> Triple(run, segment, i to n) } }
        runBlocking {
            db.tx {
                SegmentEfforts.batchInsert(rows) { (run, segment, at) ->
                    val (i, n) = at
                    this[SegmentEfforts.id] = "${activityUri(run)} ${segmentUri(segment, importer)} ${n * 100}"
                    this[SegmentEfforts.segmentUri] = segmentUri(segment, importer)
                    this[SegmentEfforts.activityUri] = activityUri(run)
                    this[SegmentEfforts.trackUri] = trackUri(run)
                    this[SegmentEfforts.authorDid] = alice
                    this[SegmentEfforts.sport] = "run"
                    this[SegmentEfforts.eBike] = false
                    this[SegmentEfforts.startOffsetS] = n * 100L
                    this[SegmentEfforts.elapsedS] = 900L - i
                    this[SegmentEfforts.visibility] = if (i % 2 == 0) Visibility.PUBLIC else Visibility.SELF
                    this[SegmentEfforts.startedOn] = "2026-01-01"
                }
            }
        }

        client.segmentsOf(runs.first(), carol)
        val (efforts, took) = measureTimedValue { client.segmentsOf(runs.last(), carol) }
        assertEquals(30, efforts.size)
        assertEquals(setOf(PersonalMark.PR to null), efforts.map { it.personalMark to it.gainMs }.toSet(), "over an Only me run")
        assertTrue(took.inWholeMilliseconds < 2_000, "marking 30 segments of 500 earlier efforts took $took")
    }

    /** feed/time-correction: the local day follows a corrected time zone, whose moment stays. */
    @Test
    fun aCorrectedTimeZoneMovesTheEffortsDay() {
        segment("3ks")
        matching(true)
        activity("3ka")
        track("3ka")
        match()
        assertEquals(listOf("2026-10-06"), efforts().map { it.startedOn })
        activity("3ka", utcOffset = -420, extra = """"recordedStart":{"at":"2026-10-05T23:30:00Z","utcOffset":120},""")
        match()
        assertEquals(listOf("2026-10-05"), efforts().map { it.startedOn })
    }
}
