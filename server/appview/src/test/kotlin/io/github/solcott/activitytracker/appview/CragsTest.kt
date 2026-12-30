package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.segments.SegmentJobs
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetActivityCrags
import io.github.solcott.activitytracker.lexicon.app.GetSite
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SegmentTrackData
import io.github.solcott.activitytracker.lexicon.app.SegmentTrackPiece
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** Crags (sites/crags): the dwell rule, the athlete's pick, and the crags near a track. */
class CragsTest : SiteTestBase() {
    private fun uri(rkey: String, did: String = importer) = "at://$did/${Nsid.FEED_SITE}/$rkey"

    private val leftFlank = uri("3lf")
    private val driveBy = uri("3db")

    /** A crag at [east], [north] by [did], with Left Flank's climbing. */
    @Suppress("LongParameterList") // One named default per part of the crag a test varies.
    private fun crag(rkey: String, east: Double, north: Double, name: String, did: String = importer, radius: Int = 75) {
        val climbing =
            """"climbing":{"styles":["sport"],"routes":64,"gradeSystem":"yds","gradeMin":"5.10a","gradeMax":"5.13d",""" +
                """"rock":"sandstone","area":"Red River Gorge"},"""
        val json =
            siteJson(east, north, radius, name, source = if (did == importer) "osm" else "athlete")
                .replaceFirst("{", """{"kind":"${SiteKind.CRAG}",$climbing""")
        commit(did, Nsid.FEED_SITE, rkey, json)
    }

    /** Left Flank at 1500 m north and Drive-By Crag at 500 m north, the approach passing under it. */
    private fun gorge() {
        crag("3lf", 0.0, 1500.0, "Left Flank")
        crag("3db", 0.0, 500.0, "Drive-By Crag")
    }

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

    /** [did]'s climb [rkey] with matching on and [extra] in its record. */
    @Suppress("LongParameterList")
    private fun climb(
        rkey: String,
        did: String = alice,
        subSport: String? = null,
        extra: String = "",
        tier: String = Visibility.PUBLIC,
        matchingOn: Boolean = true,
    ) {
        matching(matchingOn, did)
        activity(rkey, tier, sport = "climb", subSport = subSport, did = did, extra = extra, startedAt = "2026-10-05T08:00:00Z")
    }

    private fun pick(site: String?) = """"crag":{${site?.let { """"site":"$it"""" }.orEmpty()}},"""

    /** The approach: 6 minutes walking slowly under Drive-By Crag, then on to Left Flank and 4 hours there. */
    private val approachThenLeftFlank =
        listOf(Triple(0.0, 0.0, 0L)) +
            (0..6).map { Triple(0.0, 440.0 + it * 20.0, 300L + it * 60) } +
            listOf(Triple(0.0, 1450.0, 1500L)) +
            stay(0.0, 1500.0, 1560, 4 * 3600)

    @Test
    fun anApproachUnderAnotherCragVisitsOnlyTheCragItSpentTheDayAt() {
        gorge()
        climb("3c1")
        timedTrack("3c1", approachThenLeftFlank)
        match()
        assertEquals(listOf(leftFlank), visits().map { it.site })
    }

    @Test
    fun aBriefStopIsNoVisitButAShortRecordingStartingInsideIs() {
        gorge()
        // Three hours, eight minutes of it inside Drive-By Crag.
        climb("3c1")
        timedTrack("3c1", listOf(Triple(0.0, 0.0, 0L)) + stay(0.0, 500.0, 600, 8 * 60) + listOf(Triple(0.0, 3000.0, 3L * 3600)))
        // Four minutes, starting inside Left Flank's radius.
        climb("3c2")
        timedTrack("3c2", listOf(Triple(0.0, 1480.0, 0L), Triple(0.0, 1600.0, 240L)))
        match()
        assertEquals(listOf(activityUri("3c2") to leftFlank), visits().map { it.activity to it.site })
    }

    @Test
    fun aGymSessionVisitsNoCragAndBoulderingDoes() {
        gorge()
        climb("3c1", subSport = "indoor")
        timedTrack("3c1", stay(0.0, 1500.0, 0, 3600))
        climb("3c2", subSport = "bouldering")
        timedTrack("3c2", stay(0.0, 1500.0, 0, 3600))
        match()
        assertEquals(listOf(activityUri("3c2") to leftFlank), visits().map { it.activity to it.site })
    }

    @Test
    fun anAthletesCragIsntIndexed() {
        crag("3ac", 0.0, 0.0, "My Crag", did = alice)
        assertNull(siteStatus(uri("3ac", alice)))
        crag("3lf", 0.0, 1500.0, "Left Flank")
        assertEquals(SegmentStatus.ACTIVE, siteStatus(leftFlank))
    }

    @Test
    fun aPickBesideTheTrackReplacesItsChoiceAndAFarOneDoesnt() {
        gorge()
        crag("3ut", 0.0, 60_000.0, "Utah Wall")
        climb("3c1", extra = pick(driveBy))
        timedTrack("3c1", approachThenLeftFlank)
        climb("3c2", extra = pick(uri("3ut")))
        timedTrack("3c2", approachThenLeftFlank)
        match()
        assertEquals(listOf(activityUri("3c1") to driveBy, activityUri("3c2") to leftFlank), visits().map { it.activity to it.site })
    }

    @Test
    fun aPickOfNoneGivesNoVisit() {
        gorge()
        climb("3c1", extra = pick(null))
        timedTrack("3c1", approachThenLeftFlank)
        match()
        assertEquals(emptyList(), visits())
    }

    @Test
    fun aPickWithNoTrackVisitsTheCragButNotWithMatchingOff() {
        gorge()
        climb("3c1", extra = pick(leftFlank))
        climb("3c2", did = bob, extra = pick(leftFlank), matchingOn = false)
        match()
        assertEquals(listOf(activityUri("3c1") to leftFlank), visits().map { it.activity to it.site })
    }

    @Test
    fun aPickArrivingLaterAndThenChangedFollowsThePick() {
        gorge()
        climb("3c1")
        match()
        assertEquals(emptyList(), visits())
        put(alice, Nsid.FEED_ACTIVITY, "3c1", activityJson(pick(driveBy)))
        match()
        assertEquals(listOf(driveBy), visits().map { it.site })
        put(alice, Nsid.FEED_ACTIVITY, "3c1", activityJson(pick(null)))
        match()
        assertEquals(emptyList(), visits())
    }

    /** feed/time-correction: a visit from a pick alone has no track to match again, and still follows the day. */
    @Test
    fun aPickWithNoTrackFollowsACorrectedDay() {
        gorge()
        climb("3c1", extra = pick(leftFlank))
        match()
        fun days() = transaction(db) { SiteVisits.selectAll().map { it[SiteVisits.startedOn] } }
        assertEquals(listOf("2026-10-05"), days())
        put(alice, Nsid.FEED_ACTIVITY, "3c1", activityJson(pick(leftFlank), startedAt = "2026-10-03T08:00:00Z"))
        match()
        assertEquals(listOf("2026-10-03"), days())
    }

    private fun activityJson(extra: String, startedAt: String = "2026-10-05T08:00:00Z") =
        """{"sport":"climb","startedAt":"$startedAt","utcOffset":120,"elapsedTime":3600,$extra""" +
            """"createdAt":"2026-10-05T08:00:00Z"}"""

    @Test
    fun aPickUnderANarrowerMapIsShownOnlyAtThatTier() = testApplication {
        application { appView(config, db, verifier) }
        gorge()
        follow(bob, alice)
        climb("3c1")
        put(
            alice,
            Nsid.FEED_ACTIVITY_DETAILS,
            "3c1",
            """{"activity":"${activityUri("3c1")}","crag":{"site":"$leftFlank"},"createdAt":"2026-10-05T08:00:00Z"}""",
            Visibility.FOLLOWERS,
        )
        match()
        assertEquals(listOf(Visibility.FOLLOWERS), visits().map { it.visibility })
        val seen = client.xrpcOk(GetActivity.method, mapOf("uri" to activityUri("3c1")), bob).activity
        assertEquals(leftFlank, seen.site?.uri?.value)
        assertNull(seen.diveSite, "a crag is never the dive site")
        assertEquals("Red River Gorge", seen.site?.climbing?.area)
        assertNull(client.xrpcOk(GetActivity.method, mapOf("uri" to activityUri("3c1")), carol).activity.site)
    }

    /**
     * Narrowing Map on a climb with no track moves the pick into the Map tier's details record, which leaves the merged pick unchanged: the
     * visit still follows the new tier.
     */
    @Test
    fun aPickWithNoTrackFollowsMapNarrowingWhenThePickItselfStays() {
        gorge()
        climb("3c1", extra = pick(leftFlank))
        match()
        assertEquals(listOf(Visibility.PUBLIC), visits().map { it.visibility })
        put(
            alice,
            Nsid.FEED_ACTIVITY_DETAILS,
            "3c1",
            """{"activity":"${activityUri("3c1")}","crag":{"site":"$leftFlank"},"createdAt":"2026-10-05T08:00:00Z"}""",
            Visibility.FOLLOWERS,
        )
        put(alice, Nsid.FEED_ACTIVITY, "3c1", activityJson(""))
        match()
        assertEquals(listOf(leftFlank to Visibility.FOLLOWERS), visits().map { it.site to it.visibility })
    }

    @Test
    fun theOwnerSeesTheCragsNearTheirTrackAndNoOneElseDoes() = testApplication {
        application { appView(config, db, verifier) }
        gorge()
        crag("3ut", 0.0, 60_000.0, "Utah Wall")
        climb("3c1")
        timedTrack("3c1", approachThenLeftFlank)
        climb("3c2")
        match()
        val crags = client.xrpcOk(GetActivityCrags.method, mapOf("activity" to activityUri("3c1")), alice).crags
        // The track passes both, so both are 0 m from it; the dwell rule chose Left Flank.
        assertEquals(
            listOf("Drive-By Crag" to false, "Left Flank" to true),
            crags.map { "${it.site.name}" to (it.chosen == true) }.sortedBy { it.first },
        )
        assertEquals(listOf(0, 0), crags.map { it.distance })
        assertTrue(client.xrpcOk(GetActivityCrags.method, mapOf("activity" to activityUri("3c2")), alice).crags.isEmpty())
        val refused = client.xrpc(GetActivityCrags.method, mapOf("activity" to activityUri("3c1")), bob)
        assertEquals(HttpStatusCode.BadRequest, refused.status)
    }

    @Test
    fun anAthletesOwnCragsAreListedMostVisitedFirstToThemAlone() = testApplication {
        application { appView(config, db, verifier) }
        gorge()
        climb("3c1", extra = pick(driveBy))
        repeat(3) { climb("3d$it", extra = pick(leftFlank), tier = if (it == 0) Visibility.PUBLIC else Visibility.SELF) }
        climb("3e1", did = bob, extra = pick(driveBy))
        climb("3n1")
        match()
        val hers = listOf("Left Flank" to 3, "Drive-By Crag" to 1)
        val unsaved = client.xrpcOk(GetActivityCrags.method, emptyMap(), alice)
        assertEquals(hers, unsaved.yours?.map { it.site.name to it.visits })
        assertTrue(unsaved.crags.isEmpty())
        val saved = client.xrpcOk(GetActivityCrags.method, mapOf("activity" to activityUri("3n1")), alice)
        assertEquals(hers, saved.yours?.map { it.site.name to it.visits }, "a climb with no track lists them too")
        val bobs = client.xrpcOk(GetActivityCrags.method, emptyMap(), bob).yours
        assertEquals(listOf("Drive-By Crag" to 1), bobs?.map { it.site.name to it.visits })
        assertEquals(HttpStatusCode.Unauthorized, client.xrpc(GetActivityCrags.method, emptyMap()).status)
        setSiteStatus(leftFlank, SegmentStatus.ARCHIVED)
        assertEquals(listOf("Drive-By Crag"), client.xrpcOk(GetActivityCrags.method, emptyMap(), alice).yours?.map { it.site.name })
    }

    @Test
    fun atMostTenOfAnAthletesCragsAreListed() = testApplication {
        application { appView(config, db, verifier) }
        repeat(11) {
            crag("3k$it", 0.0, it * 1000.0, "Crag ${'a' + it}")
            climb("3c$it", extra = pick(uri("3k$it")))
        }
        match()
        val names = client.xrpcOk(GetActivityCrags.method, emptyMap(), alice).yours?.map { it.site.name }
        assertEquals(('a'..'j').map { "Crag $it" }, names)
    }

    @Test
    fun aCragServesItsClimbingAndCountsVisits() = testApplication {
        application { appView(config, db, verifier) }
        gorge()
        climb("3c1")
        timedTrack("3c1", stay(0.0, 1500.0, 0, 3600))
        match()
        val site = client.xrpcOk(GetSite.method, mapOf("uri" to leftFlank), alice).site
        assertEquals(64, site.record.climbing?.routes)
        assertEquals(1, site.visitCounts?.visits)
        assertEquals(1, site.viewer?.visits?.count)
        assertTrue(SegmentJobs.CRAG in SegmentJobs.KINDS)
    }

    @Test
    fun aPickWithNoTrackCountsOnTheCragsFiguresAndRegulars() = testApplication {
        application { appView(config, db, verifier) }
        gorge()
        climb("3c1", extra = pick(leftFlank))
        match()
        val site = client.xrpcOk(GetSite.method, mapOf("uri" to leftFlank), bob).site
        assertEquals(1, site.visitCounts?.visits)
        assertEquals(1, site.visitCounts?.athletes)
    }

    @Test
    fun climbingIsDroppedFromOtherKinds() = testApplication {
        application { appView(config, db, verifier) }
        val json =
            siteJson(0.0, 0.0, 30, "Peak", source = "osm").replaceFirst("{", """{"kind":"${SiteKind.SUMMIT}","climbing":{"routes":3},""")
        commit(importer, Nsid.FEED_SITE, "3pk", json)
        assertNull(client.xrpcOk(GetSite.method, mapOf("uri" to uri("3pk"))).site.record.climbing)
    }
}
