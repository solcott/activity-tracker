package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CheckSite
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetSite
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Summits and passes (sites/summits): visits by closest approach, the activity's sites reached and a summit's counts. */
class SummitsTest : SiteTestBase() {
    private fun uri(rkey: String, did: String = importer) = "at://$did/${Nsid.FEED_SITE}/$rkey"

    /** A `feed.site` of [kind] at [east], [north], [elevation] metres high (none when null), by [did]. */
    @Suppress("LongParameterList")
    private fun summit(
        rkey: String,
        east: Double = 0.0,
        north: Double = 500.0,
        kind: String = SiteKind.SUMMIT,
        radius: Int = 30,
        did: String = importer,
        elevation: Int? = 2840,
        name: String = "Mount Olympus",
    ) {
        val json =
            siteJson(east, north, radius, name, source = if (did == importer) "osm" else "athlete")
                .replaceFirst("{", """{"kind":"$kind",${elevation?.let { """"elevation":$it,""" }.orEmpty()}""")
        commit(did, Nsid.FEED_SITE, rkey, json)
    }

    /** [did]'s hike [rkey] with matching on, over [pieces] of waypoints at 1 m/s. */
    private fun hike(
        rkey: String,
        pieces: List<List<Pair<Double, Double>>>,
        did: String = alice,
        sport: String = "hike",
        startedAt: String = "2026-10-05T08:00:00Z",
    ) {
        matching(true, did)
        activity(rkey, sport = sport, did = did, startedAt = startedAt)
        track(rkey, pieces, did, speed = 1.0)
    }

    private data class Reached(val activity: String, val site: String, val reachedS: Long?)

    private fun reached(): List<Reached> = runBlocking {
        db.tx {
            SiteVisits.selectAll().orderBy(SiteVisits.activityUri to SortOrder.ASC, SiteVisits.reachedS to SortOrder.ASC).map {
                Reached(it[SiteVisits.activityUri], it[SiteVisits.siteUri], it[SiteVisits.reachedS])
            }
        }
    }

    private fun elevationOf(uri: String): Int? = runBlocking {
        db.tx { Sites.selectAll().where { Sites.uri eq uri }.first()[Sites.elevationM] }
    }

    @Test
    fun theImportersSummitsAreActiveAnAthletesAreProposedAndAnOversizedPassIsDropped() = testApplication {
        application { appView(config, db, verifier) }
        summit("3ka")
        summit("3kb", east = 500.0, kind = SiteKind.PASS, elevation = 2100, name = "Col")
        summit("3kc", east = 1000.0, did = alice, name = "Bump")
        summit("3kd", east = 2000.0, kind = SiteKind.PASS, radius = 300)
        assertEquals(SegmentStatus.ACTIVE, siteStatus(uri("3ka")))
        assertEquals(SegmentStatus.ACTIVE, siteStatus(uri("3kb")))
        assertEquals(SegmentStatus.PROPOSED, siteStatus(uri("3kc", alice)))
        assertNull(siteStatus(uri("3kd")), "a 300 m pass is past its kind's radius")
        assertEquals(2840, elevationOf(uri("3ka")))
        val p = at(5000.0, 0.0)
        val (refused, _) =
            client.procedure(
                Nsid.FEED_CHECK_SITE,
                CheckSite.Input.serializer(),
                CheckSite.Input(kind = SiteKind.SUMMIT, lat = (p.lat * 1e7).roundToInt(), lng = (p.lng * 1e7).roundToInt()),
                CheckSite.Output.serializer(),
                alice,
            )
        assertEquals(HttpStatusCode.BadRequest, refused.status, "athletes don't create summits")
    }

    @Test
    fun anOutAndBackReachesASummitOnceAtTheFirstTime() {
        summit("3ka")
        // Up past the summit 12 m off it and back down the same way (closest approach between samples: SegmentGeometryTest).
        hike("3kh", listOf(listOf(12.0 to 0.0, 12.0 to 455.0, 12.0 to 545.0, 12.0 to 455.0, 12.0 to 0.0)))
        match()
        val visit = reached().single()
        assertEquals(uri("3ka"), visit.site)
        // At 1 m/s it comes within 30 m of a summit 500 m on and 12 m off about 27 m before it, so about 473 s in on the way up, and
        // not again on the way down.
        assertEquals(473.0, visit.reachedS!!.toDouble(), 5.0)
    }

    @Test
    fun aRidgeTraverseReachesEachSummitAndPassInOrderAndANearMissReachesNone() = testApplication {
        application { appView(config, db, verifier) }
        summit("3ka", north = 200.0, name = "North Peak")
        summit("3kb", north = 600.0, kind = SiteKind.PASS, elevation = 2100, name = "Saddle")
        summit("3kc", north = 1000.0, name = "South Peak")
        summit("3kd", east = 40.0, north = 1400.0, name = "Missed")
        hike("3kh", listOf(listOf(0.0 to 0.0, 0.0 to 1500.0)))
        match()
        assertEquals(listOf(uri("3ka"), uri("3kb"), uri("3kc")), reached().map { it.site })
        val activity = client.xrpcOk(GetActivity.method, mapOf("uri" to activityUri("3kh"))).activity
        assertEquals(listOf("North Peak", "Saddle", "South Peak"), activity.sitesReached?.map { it.site.name })
        assertEquals(listOf(2840, 2100, 2840), activity.sitesReached?.map { it.elevation })
        assertNull(activity.site, "summits aren't the entry site")
    }

    @Test
    fun aVirtualRideAndAGapOverTheSummitReachNothing() {
        summit("3ka")
        matching(true, alice)
        activity("3kv", sport = "ride", subSport = "virtual", did = alice, startedAt = "2026-10-05T08:00:00Z")
        track("3kv", listOf(listOf(0.0 to 0.0, 0.0 to 1000.0)), alice, speed = 1.0)
        // A privacy cut or pause leaves a gap: the pieces stop 60 m either side of the summit.
        hike("3kg", listOf(listOf(0.0 to 0.0, 0.0 to 440.0), listOf(0.0 to 560.0, 0.0 to 1000.0)))
        match()
        assertEquals(emptyList(), reached())
    }

    @Test
    fun aSummitCountsVisitsAndTellsTheViewerTheirOwn() = testApplication {
        // Later in the year of the visits below, whatever today is.
        val october =
            object : Clock {
                override fun now() = Instant.parse("2026-10-15T12:00:00Z")
            }
        application { appView(config, db, verifier, clock = october) }
        summit("3ka")
        val up = listOf(listOf(0.0 to 0.0, 0.0 to 500.0))
        hike("3k1", up, startedAt = "2025-07-01T08:00:00Z")
        hike("3k2", up, startedAt = "2026-08-01T08:00:00Z")
        hike("3k3", up, did = bob, startedAt = "2026-09-01T08:00:00Z")
        match()
        val site = client.xrpcOk(GetSite.method, mapOf("uri" to uri("3ka")), alice).site
        assertEquals(3, site.visitCounts?.visits)
        assertEquals(2, site.visitCounts?.athletes)
        val mine = site.viewer?.visits
        assertEquals(2, mine?.count)
        assertEquals("2025-07-01", mine?.firstOn)
        assertEquals("2026-08-01", mine?.latestOn)
        assertEquals("2026-08-01", mine?.firstThisYearOn)
        assertNull(client.xrpcOk(GetSite.method, mapOf("uri" to uri("3ka")), carol).site.viewer?.visits, "no visits, no log")
    }

    @Test
    fun aHiddenMapHidesTheSummitAndCountsLeaveOutWhatTheViewerMayNotSee() = testApplication {
        application { appView(config, db, verifier) }
        summit("3ka")
        val up = listOf(listOf(0.0 to 0.0, 0.0 to 500.0))
        // Alice's map is Only me: her summit is hers alone.
        hike("3k1", up)
        put(
            alice,
            Nsid.FEED_ACTIVITY_DETAILS,
            "3k1",
            """{"activity":"${activityUri("3k1")}","polyline":"_p~iF~ps|U","createdAt":"2026-10-05T08:00:00Z"}""",
            Visibility.SELF,
        )
        // Bob's is public; Carol's is public but she hides from leaderboards.
        hike("3k2", up, did = bob)
        hike("3k3", up, did = carol)
        spaceWrite(
            self(carol),
            Nsid.ACTOR_SEGMENT_PREFS,
            "self",
            """{"matching":true,"hideFromLeaderboards":true,"updatedAt":"2026-10-15T12:00:00Z"}""",
        )
        match()
        assertNull(client.xrpcOk(GetActivity.method, mapOf("uri" to activityUri("3k1")), bob).activity.sitesReached)
        assertEquals(
            listOf(uri("3ka")),
            client.xrpcOk(GetActivity.method, mapOf("uri" to activityUri("3k1")), alice).activity.sitesReached?.map { it.site.uri.value },
        )
        val signedOut = client.xrpcOk(GetSite.method, mapOf("uri" to uri("3ka"))).site.visitCounts
        assertEquals(1, signedOut?.visits, "only Bob's: Alice's map is hers and Carol hides")
        assertEquals(1, signedOut?.athletes)
        assertEquals(2, client.xrpcOk(GetSite.method, mapOf("uri" to uri("3ka")), alice).site.visitCounts?.visits)
    }
}
