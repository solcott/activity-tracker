package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.AvatarUrls
import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.api.MediaUrls
import io.github.solcott.activitytracker.appview.api.Views
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityHighlights
import io.github.solcott.activitytracker.appview.db.ActivityHighlightsBuilt
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.identity.ReservedNames
import io.github.solcott.activitytracker.appview.identity.VouchTrusts
import io.github.solcott.activitytracker.appview.index.fillHighlights
import io.github.solcott.activitytracker.appview.index.rederivingHighlights
import io.github.solcott.activitytracker.appview.index.touchHighlightsOf
import io.github.solcott.activitytracker.appview.labels.LabelStore
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetActivitySegments
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.Highlight
import io.github.solcott.activitytracker.lexicon.app.HighlightKind
import io.github.solcott.activitytracker.lexicon.app.PersonalMark
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.client.HttpClient
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import java.time.LocalDate
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.Transaction
import org.jetbrains.exposed.v1.core.statements.StatementContext
import org.jetbrains.exposed.v1.core.statements.StatementInterceptor
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Activity highlights (feed/activity-highlights): kept true as activities change, and served only with what they are on. */
class HighlightsTest : RouteTestBase() {
    private val labeler = "did:plc:labeler"
    private val labels by lazy { LabelStore(db, labeler, null) }

    @BeforeTest
    fun trustTheLabeler() {
        LabelSources.trusted = listOf(labeler)
        for (did in listOf(alice, bob, carol)) commit(did, Nsid.ACTOR_PROFILE, "self", """{"displayName":"${did.last()}"}""")
        follow(bob, alice)
    }

    @AfterTest
    fun trustNoLabeler() {
        LabelSources.trusted = emptyList()
    }

    private fun efforts(vararg times: Pair<Int, Int>) =
        """"bestEfforts":[${times.joinToString(",") { (distance, seconds) -> """{"distance":$distance,"seconds":$seconds}""" }}],"""

    /** Alice's run [rkey] on [day] of 2026 (`MM-DD`) with [times] (meters to seconds) on its record. */
    private fun run(rkey: String, day: String, vararg times: Pair<Int, Int>, tier: String = Visibility.PUBLIC, extra: String = "") =
        activity(rkey, tier, extra = (if (times.isEmpty()) "" else efforts(*times)) + extra, startedAt = "2026-${day}T10:00:00Z")

    private suspend fun HttpClient.view(rkey: String, viewer: String?): ActivityView =
        xrpcOk(GetActivity.method, mapOf("uri" to activityUri(rkey)), viewer).activity

    private suspend fun HttpClient.highlights(rkey: String, viewer: String? = alice): List<Highlight> =
        view(rkey, viewer).highlights.orEmpty()

    private fun pr(distance: Int, seconds: Int) = Highlight(HighlightKind.DISTANCE_PR, distance = distance, seconds = seconds)

    private val visit = Highlight(HighlightKind.FIRST_VISIT, name = "Mount Olympus", siteKind = SiteKind.SUMMIT)

    private val hardest = Highlight(HighlightKind.HARDEST_SEND, boulder = false)

    /** Every kept highlight, as text. */
    private fun kept(): Set<String> = runBlocking {
        db.tx {
            ActivityHighlights.selectAll()
                .map {
                    listOf(
                            it[ActivityHighlights.activityUri].substringAfterLast('/'),
                            it[ActivityHighlights.kind],
                            it[ActivityHighlights.subject].substringAfterLast('/'),
                            it[ActivityHighlights.seconds],
                            it[ActivityHighlights.tickIndex],
                        )
                        .joinToString(" ")
                }
                .toSet()
        }
    }

    private fun label(uri: String, neg: Boolean = false, exp: String? = null) = runBlocking {
        // The AppView under test trusts what its own config names once it starts.
        LabelSources.trusted = listOf(labeler)
        labels.apply(
            labeler,
            1,
            listOf(
                testLabel(
                    labeler,
                    uri,
                    "!takedown",
                    if (neg) "2026-10-21T10:00:00Z" else "2026-10-20T10:00:00Z",
                    labelExtras(neg = neg, exp = exp),
                ),
            ),
        )
    }

    private fun summit() =
        commit(
            importer,
            Nsid.FEED_SITE,
            "3sum",
            siteJson(0.0, 500.0, 30, "Mount Olympus", source = "osm").replaceFirst("{", """{"kind":"summit","elevation":2840,"""),
        )

    /** Alice's hike [rkey] up the summit on [day] of 2026 at [tier]. */
    private fun hike(rkey: String, day: String, tier: String = Visibility.PUBLIC) {
        activity(rkey, tier, sport = "hike", startedAt = "2026-${day}T08:00:00Z")
        track(rkey, listOf(listOf(0.0 to 0.0, 0.0 to 600.0)), speed = 1.0)
    }

    // Distances

    @Test
    fun aFasterRunIsAPrForEveryoneOverAnOnlyMeOne() = testApplication {
        application { appView(config, db, verifier) }
        run("3ka", "05-01", 5000 to 1325, tier = Visibility.SELF)
        run("3kb", "06-01", 1000 to 238, 5000 to 1300)
        for (viewer in listOf(alice, bob, carol, null)) assertEquals(listOf(pr(5000, 1300)), client.highlights("3kb", viewer), "to $viewer")
        // The feed's card says what the page does.
        val card = client.xrpcOk(GetAuthorActivities.method, mapOf("actor" to alice), carol).activities.single()
        assertEquals(listOf(pr(5000, 1300)), card.highlights)
        // Beaten later, it stays one.
        run("3kc", "07-01", 5000 to 1200)
        assertEquals(listOf(pr(5000, 1300)), client.highlights("3kb", bob))
        assertEquals(listOf(pr(5000, 1200)), client.highlights("3kc", bob))
    }

    @Test
    fun aHiddenPaceHidesThePrAndThatThereWasOne() = testApplication {
        application { appView(config, db, verifier) }
        run("3ka", "05-01", 5000 to 1325)
        run("3kb", "06-01")
        details("3kb", Visibility.SELF, 5000 to 1300)
        assertEquals(listOf(pr(5000, 1300)), client.highlights("3kb", alice))
        for (viewer in listOf(bob, carol, null)) assertNull(client.view("3kb", viewer).highlights, "to $viewer")
        // Pace/Speed moved to Followers.
        remove(alice, Nsid.FEED_ACTIVITY_DETAILS, "3kb", Visibility.SELF)
        details("3kb", Visibility.FOLLOWERS, 5000 to 1300)
        assertEquals(listOf(pr(5000, 1300)), client.highlights("3kb", bob))
        assertNull(client.view("3kb", carol).highlights)
    }

    private fun details(rkey: String, tier: String, vararg times: Pair<Int, Int>) =
        put(
            alice,
            Nsid.FEED_ACTIVITY_DETAILS,
            rkey,
            """{"activity":"${activityUri(rkey)}",${efforts(*times)}"createdAt":"2026-10-05T08:00:00Z"}""",
            tier,
        )

    @Test
    fun anImplausibleTimeAndARideAreNotComparedWith() = testApplication {
        application { appView(config, db, verifier) }
        run("3ka", "05-01", 1000 to 250)
        run("3kb", "05-02", 1000 to 40)
        activity("3kr", sport = "ride", extra = efforts(1000 to 120), startedAt = "2026-05-03T10:00:00Z")
        run("3kc", "06-01", 1000 to 238)
        assertEquals(emptyList(), client.highlights("3kb"))
        assertEquals(emptyList(), client.highlights("3kr"))
        assertEquals(listOf(pr(1000, 238)), client.highlights("3kc"))
    }

    @Test
    fun importingAnOlderRunAndDeletingItChangeTheOnesAfterIt() = testApplication {
        application { appView(config, db, verifier) }
        run("3ka", "05-01", 5000 to 1325)
        run("3kc", "06-01", 5000 to 1300)
        run("3kb", "04-01", 5000 to 1270)
        assertEquals(emptyList(), client.highlights("3kc"))
        // Edited to a later day than it, then deleted.
        run("3kb", "07-01", 5000 to 1270)
        assertEquals(listOf(pr(5000, 1300)), client.highlights("3kc"))
        run("3kb", "04-01", 5000 to 1270)
        remove(alice, Nsid.FEED_ACTIVITY, "3kb")
        assertEquals(listOf(pr(5000, 1300)), client.highlights("3kc"))
    }

    @Test
    fun aTakenDownRunIsNotComparedWithUntilItIsBack() = testApplication {
        application { appView(config, db, verifier) }
        run("3ka", "04-01", 5000 to 1400)
        run("3kb", "05-01", 5000 to 1200)
        run("3kc", "06-01", 5000 to 1300)
        assertEquals(emptyList(), client.highlights("3kc"))
        label(activityUri("3kb"))
        assertEquals(listOf(pr(5000, 1300)), client.highlights("3kc"))
        label(activityUri("3kb"), neg = true)
        assertEquals(emptyList(), client.highlights("3kc"))
    }

    @Test
    fun trimmingARunJudgesItAndTheOnesAfterItAgain() = testApplication {
        application { appView(config, db, verifier) }
        run("3ka", "04-01", 5000 to 1400)
        run("3kb", "05-01", 5000 to 1200)
        run("3kc", "06-01", 5000 to 1300)
        assertEquals(emptyList(), client.highlights("3kc"))
        // A stretch in the car is cut off, and its fastest 5 km with it.
        run("3kb", "05-01", 5000 to 1450)
        assertEquals(emptyList(), client.highlights("3kb"))
        assertEquals(listOf(pr(5000, 1300)), client.highlights("3kc"))
    }

    @Test
    fun aBlockHidesHighlightsWithTheRunThatHoldsThem() = testApplication {
        application { appView(config, db, verifier) }
        run("3ka", "04-01", 5000 to 1400)
        run("3kb", "05-01", 5000 to 1300)
        assertEquals(listOf(pr(5000, 1300)), client.highlights("3kb", carol))
        commit(alice, Nsid.BSKY_GRAPH_BLOCK, "3kblock", """{"subject":"$carol","createdAt":"2026-10-21T09:00:00Z"}""")
        assertEquals(HttpStatusCode.BadRequest, client.xrpc(GetActivity.method, mapOf("uri" to activityUri("3kb")), carol).status)
        assertEquals(listOf(pr(5000, 1300)), client.highlights("3kb", alice))
    }

    @Test
    fun aRunWhoseTakeDownRanOutIsComparedWithAgain() {
        run("3ka", "04-01", 5000 to 1400)
        run("3kb", "05-01", 5000 to 1200)
        run("3kc", "06-01", 5000 to 1300)
        val before = kept()
        label(activityUri("3kb"), exp = "2026-10-22T10:00:00Z")
        val past =
            LabelStore(
                db,
                labeler,
                null,
                object : Clock {
                    override fun now() = Instant.parse("2026-10-22T10:00:01Z")
                },
            )
        runBlocking {
            db.tx { ActivityHighlights.deleteAll() }
            past.sweepExpired()
        }
        assertEquals(before, kept())
    }

    @Test
    fun aCombinedRunCountsOnceAndItsMembersAgainWhenItIsTakenApart() = testApplication {
        application { appView(config, db, verifier) }
        run("3ka", "05-01", 5000 to 1325)
        run("3kb", "06-01", 5000 to 1300)
        run("3kc", "06-01", 5000 to 1310)
        val members = """"combined":{"members":["${activityUri("3kb")}","${activityUri("3kc")}"],"sources":[]},"""
        run("3kd", "06-01", 5000 to 1300, extra = members)
        assertEquals(setOf("3kd distancePr 5000 1300 null"), kept())
        run("3kd", "06-01", 5000 to 1300)
        assertEquals(setOf("3kb distancePr 5000 1300 null"), kept(), "the others tie or are slower")
        run("3kd", "06-01", 5000 to 1300, extra = members)
        remove(alice, Nsid.FEED_ACTIVITY, "3kd")
        assertEquals(setOf("3kb distancePr 5000 1300 null"), kept())
        // A recording of another is shown with it.
        run("3kb", "06-01", 5000 to 1300, extra = """"recordingOf":"${activityUri("3kc")}",""")
        assertEquals(setOf("3kc distancePr 5000 1310 null"), kept())
    }

    // Segments

    /** Alice's run [rkey] on [day] over the segments in [seconds] a kilometre, with [times]. */
    private fun runOver(rkey: String, day: String, seconds: Int, vararg times: Pair<Int, Int>, tier: String = Visibility.PUBLIC) {
        run(rkey, day, *times, tier = tier)
        track(rkey, listOf(listOf(0.0 to -100.0, 0.0 to 1700.0)), speed = 1000.0 / seconds)
    }

    @Test
    fun segmentPrsAreOneHighlightThatAgreesWithThePageAndFollowsTheLongestDistance() = testApplication {
        application { appView(config, db, verifier) }
        matching(true)
        segment("3ks", did = carol, name = "Hill")
        segment("3kt", path = listOf(0.0 to 1200.0, 0.0 to 1600.0), did = carol, name = "Dale")
        runOver("3ka", "05-01", 240, 1000 to 240, 5000 to 1325, tier = Visibility.SELF)
        runOver("3kb", "06-01", 230, 1000 to 230, 5000 to 1300)
        match()
        for (viewer in listOf(alice, carol, null)) {
            assertEquals(
                listOf(pr(5000, 1300), pr(1000, 230), Highlight(HighlightKind.SEGMENT_PR, count = 2)),
                client.highlights("3kb", viewer),
                "to $viewer",
            )
            val page = client.xrpcOk(GetActivitySegments.method, mapOf("activity" to activityUri("3kb")), viewer).efforts
            assertEquals(2, page.count { it.personalMark == PersonalMark.PR })
        }
        // One segment is named; matching off drops them all.
        remove(carol, Nsid.FEED_SEGMENT, "3kt")
        match()
        assertEquals(Highlight(HighlightKind.SEGMENT_PR, count = 1, name = "Hill"), client.highlights("3kb").last())
        matching(false)
        assertEquals(listOf(pr(5000, 1300), pr(1000, 230)), client.highlights("3kb"))
    }

    @Test
    fun aSegmentPrIsServedOnlyWhereItsEffortIs() = testApplication {
        application { appView(config, db, verifier) }
        matching(true)
        segment("3ks", did = carol, name = "Hill")
        runOver("3ka", "05-01", 240)
        runOver("3kb", "06-01", 230)
        // The later run's map goes to followers only, so its efforts do too.
        put(
            alice,
            Nsid.FEED_ACTIVITY_DETAILS,
            "3kb",
            """{"activity":"${activityUri("3kb")}","polyline":"_p~iF~ps|U","createdAt":"2026-10-05T08:00:00Z"}""",
            Visibility.FOLLOWERS,
        )
        match()
        val hill = Highlight(HighlightKind.SEGMENT_PR, count = 1, name = "Hill")
        assertEquals(listOf(hill), client.highlights("3kb", alice))
        assertEquals(listOf(hill), client.highlights("3kb", bob))
        assertNull(client.view("3kb", carol).highlights)
        assertNull(client.view("3kb", null).highlights)
    }

    // Summits

    @Test
    fun aFirstVisitIsMarkedOnTheCardAndTheRowWhereItsMapIsSeen() = testApplication {
        application { appView(config, db, verifier) }
        matching(true)
        summit()
        hike("3ka", "05-01", Visibility.SELF)
        hike("3kb", "06-01")
        match()
        val seen = client.view("3kb", bob)
        assertNull(seen.highlights)
        assertEquals(listOf(null), seen.sitesReached?.map { it.firstVisit }, "nothing says there was an earlier one")
        assertEquals(listOf(visit), client.highlights("3ka"))
        remove(alice, Nsid.FEED_ACTIVITY, "3ka", Visibility.SELF)
        val now = client.view("3kb", bob)
        assertEquals(listOf(visit), now.highlights)
        assertEquals(listOf(true), now.sitesReached?.map { it.firstVisit })
        // Its map goes to followers only.
        put(
            alice,
            Nsid.FEED_ACTIVITY_DETAILS,
            "3kb",
            """{"activity":"${activityUri("3kb")}","polyline":"_p~iF~ps|U","createdAt":"2026-10-05T08:00:00Z"}""",
            Visibility.FOLLOWERS,
        )
        match()
        assertEquals(listOf(visit), client.highlights("3kb", bob))
        assertNull(client.view("3kb", carol).highlights)
    }

    // Sends

    @Test
    fun aHarderSendIsMarkedOnItsTickAndFollowsTheRoutesGrade() = testApplication {
        application { appView(config, db, verifier) }
        crag("3lf", "Left Flank")
        route("3r1", "Return of Chris Snyder", grade = "5.11c")
        route("3r2", "Breakfast Burrito", grade = "5.10d")
        route("3r3", "Bathtub Mary", grade = "5.12a")
        route("3r4", "Ungraded", grade = null, system = null)
        climb("3c1", tick(routeUri("3r2")), startedAt = "2026-05-01T08:00:00Z")
        climb(
            "3c2",
            tick(routeUri("3r3"), result = "attempt"),
            tick(routeUri("3r1")),
            tick(routeUri("3r4")),
            startedAt = "2026-06-01T08:00:00Z",
        )
        val view = client.view("3c2", carol)
        assertEquals(listOf(hardest), view.highlights)
        assertEquals(listOf(null, true, null), view.ticks?.map { it.hardestYet })
        assertEquals(emptyList(), client.highlights("3c1"))
        // A regrade of the earlier route changes it, as does its going.
        route("3r2", "Breakfast Burrito", grade = "5.12c")
        assertEquals(emptyList(), client.highlights("3c2"))
        route("3r2", "Breakfast Burrito", grade = "5.10a")
        assertEquals(listOf(hardest), client.highlights("3c2"))
        remove(importer, Nsid.FEED_ROUTE, "3r2")
        assertEquals(emptyList(), client.highlights("3c2"), "with no graded send left to beat")
    }

    @Test
    fun hiddenTicksHideTheSendAndAHiddenHarderOneIsNeverHinted() = testApplication {
        application { appView(config, db, verifier) }
        crag("3lf", "Left Flank")
        route("3r1", "Return of Chris Snyder", grade = "5.11c")
        route("3r2", "Breakfast Burrito", grade = "5.10d")
        route("3r3", "Bathtub Mary", grade = "5.12a")
        climb("3c1", tick(routeUri("3r2")), startedAt = "2026-05-01T08:00:00Z")
        climb("3c2", startedAt = "2026-06-01T08:00:00Z")
        tickDetails("3c2", Visibility.FOLLOWERS, tick(routeUri("3r3")))
        assertEquals(listOf(hardest), client.highlights("3c2", bob))
        assertNull(client.view("3c2", carol).highlights)
        climb("3c3", tick(routeUri("3r1")), startedAt = "2026-07-01T08:00:00Z")
        val view = client.view("3c3", carol)
        assertNull(view.highlights)
        assertEquals(listOf(null), view.ticks?.map { it.hardestYet })
    }

    // Keeping them true

    @Test
    fun theFillWorksOutEarlierActivitiesOnce() {
        run("3ka", "05-01", 5000 to 1325)
        run("3kb", "06-01", 5000 to 1300)
        val before = kept()
        runBlocking { db.tx { ActivityHighlights.deleteAll() } }
        assertEquals(1, runBlocking { fillHighlights(db) })
        assertEquals(before, kept())
        assertEquals(0, runBlocking { fillHighlights(db) })
        assertEquals(1, runBlocking { db.tx { ActivityHighlightsBuilt.selectAll().count() } })
    }

    @Test
    fun aRandomSeriesOfChangesKeepsWhatAFullDerivationGives() {
        matching(true)
        summit()
        segment("3ks", did = carol)
        crag("3lf", "Left Flank")
        val grades = listOf("5.9", "5.10a", "5.11c", "5.12a", "V3", "V5")
        fun regrade(n: Int, grade: String) =
            route("3r$n", "Route $n", grade = grade, system = if (grade.startsWith("V")) "vScale" else "yds")
        (0..4).forEach { regrade(it, grades[it]) }
        val random = Random(27)
        val tiers = listOf(Visibility.PUBLIC, Visibility.FOLLOWERS, Visibility.SELF)
        val runs = (1..8).map { "3k$it" }
        val climbs = (1..4).map { "3c$it" }
        val at = mutableMapOf<String, String>()
        val down = mutableSetOf<String>()
        fun day() = listOf(random.nextInt(1, 9), random.nextInt(1, 28)).joinToString("-") { "$it".padStart(2, '0') }
        fun put(rkey: String, write: (tier: String) -> Unit) {
            val tier = tiers.random(random)
            write(tier)
            at.put(rkey, tier)?.takeIf { it != tier }?.let { remove(alice, Nsid.FEED_ACTIVITY, rkey, it) }
        }
        var most = 0
        repeat(200) { step ->
            when (random.nextInt(8)) {
                0,
                1,
                2 -> {
                    val rkey = runs.random(random)
                    val others = (runs - rkey).shuffled(random)
                    val extra =
                        when (random.nextInt(4)) {
                            0 -> """"recordingOf":"${activityUri(others[0])}","""
                            1 -> """"combined":{"members":["${activityUri(others[0])}","${activityUri(others[1])}"],"sources":[]},"""
                            else -> ""
                        }
                    put(rkey) {
                        run(rkey, day(), 1000 to random.nextInt(200, 210), 5000 to random.nextInt(1200, 1210), tier = it, extra = extra)
                    }
                }
                3 -> track(runs.random(random), speed = random.nextInt(3, 6).toDouble())
                4 -> {
                    val rkey = climbs.random(random)
                    val ticks = List(2) { tick(routeUri("3r${random.nextInt(5)}"), listOf("redpoint", "attempt").random(random)) }
                    put(rkey) { climb(rkey, *ticks.toTypedArray(), tier = it, startedAt = "2026-${day()}T08:00:00Z") }
                }
                5 -> regrade(random.nextInt(5), grades.random(random))
                6 -> at.keys.randomOrNull(random)?.let { remove(alice, Nsid.FEED_ACTIVITY, it, at.remove(it)!!) }
                else -> {
                    val rkey = runs.random(random)
                    label(activityUri(rkey), neg = !down.add(rkey) && down.remove(rkey))
                }
            }
            match()
            val kept = kept()
            runBlocking { db.tx { rederivingHighlights { touchHighlightsOf(alice) } } }
            assertEquals(kept(), kept, "after step $step")
            most = maxOf(most, kept.map { it.split(' ')[1] }.toSet().size)
        }
        assertEquals(HighlightKind.all.size, most, "every kind was judged")
    }

    @Test
    fun aPageCostsTheSameWhateverItsAthletesHistory() {
        val views = Views(db, AvatarUrls("https://appview.test"), MediaUrls("https://appview.test"))
        val start = LocalDate.of(2020, 1, 1)
        fun ran(days: IntRange) = days.forEach {
            activity(
                "3k$it",
                extra = efforts(1000 to 5000 - it, 5000 to 20000 - it),
                startedAt = "${start.plusDays(it.toLong())}T10:00:00Z",
            )
        }
        fun statements(): Int = runBlocking {
            // Read again each time, rather than only when a page comes over 30 s after the last one that read them.
            ReservedNames.invalidate(db)
            VouchTrusts.invalidate(db)
            db.tx {
                var count = 0
                registerInterceptor(
                    object : StatementInterceptor {
                        override fun beforeExecution(transaction: Transaction, context: StatementContext) {
                            count++
                        }
                    },
                )
                val page = Activities.selectAll().orderBy(Activities.startedAt to SortOrder.DESC).limit(50).toList()
                val served = with(views) { hydrate(page, Did(bob)) }
                assertEquals(listOf(5000, 1000), served.first().highlights?.map { it.distance })
                count
            }
        }
        ran(0..5)
        // The first read also fills what is kept between pages.
        statements()
        val few = statements()
        ran(6..505)
        assertEquals(few, statements())
    }
}
