package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.SiteKinds
import io.github.solcott.activitytracker.appview.index.VisitRule
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetSite
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SegmentTrackData
import io.github.solcott.activitytracker.lexicon.app.SegmentTrackPiece
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.server.testing.testApplication
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Surf and swim spots (sites/water-spots): the kinds' settings, how board sessions and swims visit them, and the time inside. */
class WaterSpotsTest : SiteTestBase() {
    private fun uri(rkey: String, did: String = importer) = "at://$did/${Nsid.FEED_SITE}/$rkey"

    private val kanaha = uri("3kn")
    private val neighbour = uri("3nb")
    private val cove = uri("3sc")

    /** A spot of [kind] at [east], [north] by [did], with [water] as its record's water details' JSON. */
    @Suppress("LongParameterList") // One named default per part of the spot a test varies.
    private fun spot(
        rkey: String,
        kind: String,
        east: Double,
        north: Double,
        radius: Int,
        name: String,
        did: String = importer,
        water: String = "",
    ) {
        val json =
            siteJson(east, north, radius, name, source = if (did == importer) "osm" else "athlete")
                .replaceFirst("{", """{"kind":"$kind",$water""")
        commit(did, Nsid.FEED_SITE, rkey, json)
    }

    /** Kanaha, a 1500 m kite beach, and a neighbouring 300 m break 1700 m east of it. */
    private fun bay() {
        spot("3kn", SiteKind.SURF, 0.0, 0.0, 1500, "Kanaha", water = """"water":{"sports":["kite","windsurf"],"break":"beach"},""")
        spot("3nb", SiteKind.SURF, 1700.0, 0.0, 300, "Neighbour Break")
    }

    /** Sparks Lake Cove, a 150 m swim spot. */
    private fun lake() = spot("3sc", SiteKind.SWIM, 0.0, 0.0, 150, "Sparks Lake Cove")

    /** [did]'s segment track for [rkey]: one piece through [stops] of (east, north, seconds from the start). */
    private fun timedTrack(rkey: String, stops: List<Triple<Double, Double, Long>>, did: String = alice) {
        val points = stops.map { (east, north, t) -> at(east, north) to t }
        val data =
            SegmentTrackData(
                listOf(
                    SegmentTrackPiece(
                        points.map { (p, _) -> (p.lat * 1e7).roundToInt() },
                        lng = points.map { (p, _) -> (p.lng * 1e7).roundToInt() },
                        t = points.map { it.second },
                    ),
                ),
            )
        putTrack(rkey, AtJson.encodeToString(SegmentTrackData.serializer(), data).encodeToByteArray(), did)
    }

    /** Stays at [east], [north] from [from] for [seconds], a position a minute. */
    private fun stay(east: Double, north: Double, from: Long, seconds: Long) = (0..seconds step 60).map { Triple(east, north, from + it) }

    private fun session(rkey: String, sport: String, subSport: String? = null, tier: String = Visibility.PUBLIC, extra: String = "") {
        matching(true)
        activity(rkey, tier, sport = sport, subSport = subSport, extra = extra, startedAt = "2026-10-05T08:00:00Z")
    }

    private fun inside(activity: String): Long? = runBlocking {
        db.tx { SiteVisits.selectAll().firstOrNull { it[SiteVisits.activityUri] == activity }?.get(SiteVisits.insideS) }
    }

    @Test
    fun theKindsSettings() {
        val surf = SiteKinds.SURF
        assertEquals(Triple(50, 3000, 300), Triple(surf.radius.min, surf.radius.max, surf.radius.default))
        assertEquals(200, surf.duplicateMeters)
        assertEquals(VisitRule.DWELL, surf.rule)
        assertTrue(surf.athletesCreate)
        assertEquals(listOf(SiteKind.SURF), SiteKinds.visitedBy(Sport.KITEBOARD, null))
        val swim = SiteKinds.SWIM
        assertEquals(Triple(25, 500, 150), Triple(swim.radius.min, swim.radius.max, swim.radius.default))
        assertEquals(100, swim.duplicateMeters)
        assertEquals(VisitRule.ENTRY, swim.rule)
        assertTrue(swim.athletesCreate)
        assertEquals(listOf(SiteKind.SWIM), SiteKinds.visitedBy(Sport.SWIM, SubSport.OPEN_WATER))
        // A pool swim visits no spot, only a venue it picks (sites/venues).
        assertEquals(listOf(SiteKind.VENUE), SiteKinds.visitedBy(Sport.SWIM, SubSport.POOL))
        assertFalse(SiteKind.SWIM in SiteKinds.visitedBy(Sport.SUP, null))
    }

    @Test
    fun aKiteSessionAcrossTheBayVisitsKanahaAloneWithItsTimeInside() {
        bay()
        session("3k1", Sport.KITEBOARD)
        // 1 hour 40 minutes inside Kanaha, then 20 minutes inside the neighbouring break.
        timedTrack("3k1", stay(500.0, 0.0, 0, 100 * 60) + stay(1700.0, 0.0, 100 * 60 + 60, 20 * 60))
        match()
        assertEquals(listOf(kanaha), visits().map { it.site })
        assertEquals(6000L, inside(activityUri("3k1")))
    }

    @Test
    fun paddlingOutPastABreakGivesNoVisit() {
        bay()
        session("3s1", Sport.SUP)
        // 90 minutes: 6 of them through the neighbouring break, the rest 5 km away.
        timedTrack("3s1", stay(1700.0, 0.0, 0, 6 * 60) + stay(7000.0, 0.0, 7 * 60, 83 * 60))
        match()
        assertEquals(emptyList(), visits())
    }

    @Test
    fun aShortSessionVisitsTheSpotHoldingItsStart() {
        bay()
        session("3s1", Sport.SURF)
        timedTrack("3s1", listOf(Triple(1700.0, 100.0, 0L), Triple(1700.0, 2000.0, 300L)))
        match()
        assertEquals(listOf(neighbour), visits().map { it.site })
    }

    @Test
    fun aLakeSwimVisitsTheCoveHoldingItsStartAndOneThatStartsElsewhereDoesnt() {
        lake()
        session("3w1", Sport.SWIM, SubSport.OPEN_WATER)
        timedTrack("3w1", listOf(Triple(60.0, 0.0, 0L), Triple(800.0, 0.0, 900L), Triple(40.0, 0.0, 1800L)))
        session("3w2", Sport.SWIM, SubSport.OPEN_WATER)
        timedTrack("3w2", listOf(Triple(2000.0, 0.0, 0L), Triple(20.0, 0.0, 1800L)))
        match()
        assertEquals(listOf(activityUri("3w1") to cove), visits().map { it.activity to it.site })
        assertNull(inside(activityUri("3w1")))
    }

    @Test
    fun aPoolSwimAndASupAtTheCoveVisitNothing() {
        lake()
        session("3w1", Sport.SWIM, SubSport.POOL)
        timedTrack("3w1", stay(10.0, 0.0, 0, 1800))
        session("3w2", Sport.SUP)
        timedTrack("3w2", stay(10.0, 0.0, 0, 3600))
        match()
        assertEquals(emptyList(), visits())
    }

    /** The stored water details stay within the lexicon's bounds, and a dive site's are dropped. */
    @Test
    fun waterDetailsAreBoundedAndKeptOnlyOnSpots() {
        val long = "x".repeat(40)
        spot(
            "3wb",
            SiteKind.SURF,
            0.0,
            0.0,
            300,
            "Bounded",
            water = """"water":{"sports":["surf","kite","sup","windsurf","wing"],"break":"$long"},""",
        )
        spot("3wd", SiteKind.DIVE, 900.0, 0.0, 100, "Not Water", water = """"water":{"sports":["surf"]},""")
        val bounded = storedSite(uri("3wb")).water
        assertEquals(listOf("surf", "kite", "sup", "windsurf"), bounded?.sports)
        assertEquals(32, bounded?.`break`?.length)
        assertNull(storedSite(uri("3wd")).water)
    }

    private fun storedSite(uri: String): SiteRecord = runBlocking {
        db.tx { Sites.selectAll().first { it[Sites.uri] == uri }[Sites.record] }
            .let { AtJson.decodeFromString(SiteRecord.serializer(), it) }
    }

    @Test
    fun anAthletesSurfSpotIsIndexedAsProposed() {
        spot("3as", SiteKind.SURF, 0.0, 0.0, 300, "My Break", did = alice)
        assertEquals(SegmentStatus.PROPOSED, siteStatus(uri("3as", alice)))
    }

    @Test
    fun aFollowerSeesTheSpotAndTimeInsideButNotUnderAnOnlyMeMap() = testApplication {
        application { appView(config, db, verifier) }
        bay()
        follow(bob, alice)
        session("3k1", Sport.KITEBOARD)
        timedTrack("3k1", stay(500.0, 0.0, 0, 108 * 60))
        // A second session whose map is Only me.
        session("3k2", Sport.KITEBOARD)
        put(
            alice,
            Nsid.FEED_ACTIVITY_DETAILS,
            "3k2",
            """{"activity":"${activityUri("3k2")}","polyline":"_p~iF~ps|U","createdAt":"2026-10-05T08:00:00Z"}""",
            Visibility.SELF,
        )
        timedTrack("3k2", stay(500.0, 0.0, 0, 3600))
        match()
        assertNull(client.xrpcOk(GetActivity.method, mapOf("uri" to activityUri("3k2")), bob).activity.site)
        val seen = client.xrpcOk(GetActivity.method, mapOf("uri" to activityUri("3k1")), bob).activity
        assertEquals(kanaha, seen.site?.uri?.value)
        assertEquals(108 * 60, seen.siteInside)
        assertNull(seen.diveSite)
        assertEquals(listOf("kite", "windsurf"), seen.site?.water?.sports)
        val site = client.xrpcOk(GetSite.method, mapOf("uri" to kanaha), bob).site
        assertEquals("beach", site.record.water?.`break`)
    }
}
