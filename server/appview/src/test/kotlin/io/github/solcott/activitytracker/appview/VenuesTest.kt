package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.segments.SegmentJobs
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CheckSite
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetActivityVenues
import io.github.solcott.activitytracker.lexicon.app.GetSite
import io.github.solcott.activitytracker.lexicon.app.GetSiteRegulars
import io.github.solcott.activitytracker.lexicon.app.GetSiteVisits
import io.github.solcott.activitytracker.lexicon.app.SearchSiteNames
import io.github.solcott.activitytracker.lexicon.app.SearchSites
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.VenueSport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** Indoor venues (sites/venues): visits only from the athlete's pick, the strip's venues, Sports here and the sport choice. */
class VenuesTest : SiteTestBase() {
    private fun uri(rkey: String, did: String = importer) = "at://$did/${Nsid.FEED_SITE}/$rkey"

    private val northwest = uri("osm-way-1")
    private val county = uri("osm-way-2")
    private val oval = uri("osm-way-3")
    private val denver = uri("osm-way-4")
    private val millcreek = uri("osm-way-5")
    private val iceArena = uri("osm-way-6")

    /** A venue at [east], [north] holding [facilities], by [did]. */
    @Suppress("LongParameterList") // One named default per part of the venue a test varies.
    private fun venue(rkey: String, east: Double, north: Double, name: String, facilities: List<String>, did: String = importer) {
        val venue = """"venue":{"facilities":[${facilities.joinToString(",") { "\"$it\"" }}],"poolLength":5000},"""
        val json =
            siteJson(east, north, 200, name, source = if (did == importer) "osm" else "athlete")
                .replaceFirst("{", """{"kind":"${SiteKind.VENUE}",$venue""")
        commit(did, Nsid.FEED_SITE, rkey, json)
    }

    /** The venues, laid out along a line north of the origin; Denver's far off. */
    private fun venues() {
        venue("osm-way-1", 0.0, 0.0, "Northwest Aquatics", listOf("pool"))
        venue("osm-way-2", 0.0, 1000.0, "County Ice & Aquatic Center", listOf("pool", "iceRink"))
        venue("osm-way-3", 0.0, 3000.0, "Olympic Oval", listOf("indoorTrack"))
        venue("osm-way-4", 0.0, 100_000.0, "Denver Indoor Track", listOf("indoorTrack"))
        venue("osm-way-5", 5000.0, 0.0, "Momentum Millcreek", listOf("climbing", "bouldering"))
        venue("osm-way-6", 5600.0, 0.0, "Momentum Ice Arena", listOf("iceRink"))
    }

    private fun pick(site: String?) = """"venue":{${site?.let { """"site":"$it"""" }.orEmpty()}},"""

    /** [did]'s [sport] session [rkey] with matching on and [extra] in its record, on [day]. */
    @Suppress("LongParameterList") // One named default per part of the session a test varies.
    private fun session(
        rkey: String,
        sport: String = "swim",
        subSport: String? = "pool",
        did: String = alice,
        extra: String = "",
        tier: String = Visibility.PUBLIC,
        day: Int = 5,
        matchingOn: Boolean = true,
    ) {
        matching(matchingOn, did)
        activity(
            rkey,
            tier,
            sport = sport,
            subSport = subSport,
            did = did,
            extra = extra,
            startedAt = "2026-10-%02dT08:00:00Z".format(Locale.ROOT, day),
        )
    }

    @Test
    fun aTrackThroughAVenueGivesNoVisit() {
        venues()
        session("3r1", sport = "run", subSport = "indoorTrack")
        track("3r1", listOf(listOf(0.0 to 2900.0, 0.0 to 3100.0)))
        match()
        assertEquals(emptyList(), visits())
    }

    @Test
    fun anAthletesVenueIsntIndexedAndCreateSiteRefusesTheKind() = testApplication {
        application { appView(config, db, verifier) }
        venue("3av", 0.0, 0.0, "My Pool", listOf("pool"), did = alice)
        assertNull(siteStatus(uri("3av", alice)))
        venues()
        assertEquals(SegmentStatus.ACTIVE, siteStatus(northwest))
        val (refused, _) =
            client.procedure(
                CheckSite.NSID,
                CheckSite.Input.serializer(),
                CheckSite.Input(kind = SiteKind.VENUE, lat = 470_000_000, lng = 80_000_000),
                CheckSite.Output.serializer(),
                alice,
            )
        assertEquals(HttpStatusCode.BadRequest, refused.status)
    }

    @Test
    fun aPoolSwimFromAWatchVisitsTheVenueItPicked() {
        venues()
        session("3s1", extra = pick(northwest))
        match()
        assertEquals(listOf(Visit(activityUri("3s1"), northwest, Visibility.PUBLIC, Visibility.PUBLIC)), visits())
        assertTrue(SegmentJobs.VENUE in SegmentJobs.KINDS)
    }

    @Test
    fun aPickFarFromTheTrackGivesNoVisitAndANearOneDoes() {
        venues()
        session("3r1", sport = "run", subSport = "indoorTrack", extra = pick(denver))
        track("3r1", listOf(listOf(0.0 to 2900.0, 0.0 to 3100.0)))
        session("3r2", sport = "run", subSport = "indoorTrack", extra = pick(oval))
        track("3r2", listOf(listOf(0.0 to 2900.0, 0.0 to 3100.0)))
        match()
        assertEquals(listOf(activityUri("3r2") to oval), visits().map { it.activity to it.site })
    }

    @Test
    fun aPickWithMatchingOffIsKeptAndVisitsOnceMatchingIsOn() {
        venues()
        session("3s1", extra = pick(northwest), matchingOn = false)
        match()
        assertEquals(emptyList(), visits())
        matching(true)
        match()
        assertEquals(listOf(northwest), visits().map { it.site })
    }

    @Test
    fun hockeyAtARecCentreIsAdmittedAndAnOpenWaterSwimAndNoneAreNot() {
        venues()
        session("3h1", sport = "iceHockey", subSport = null, extra = pick(county))
        session("3s1", subSport = "openWater", extra = pick(northwest))
        session("3s2", extra = pick(null))
        session("3s3", extra = pick(millcreek))
        match()
        assertEquals(listOf(activityUri("3h1") to county), visits().map { it.activity to it.site })
    }

    @Test
    fun aChangedPickFollowsThePick() {
        venues()
        session("3s1", extra = pick(northwest))
        match()
        session("3s1", extra = pick(county))
        match()
        assertEquals(listOf(county), visits().map { it.site })
        session("3s1", extra = pick(null))
        match()
        assertEquals(emptyList(), visits())
    }

    @Test
    fun rewritingTheSettingWithMatchingStillOnQueuesNoPlacementAgain() {
        venues()
        session("3s1", extra = pick(northwest))
        match()
        assertEquals(emptyList(), jobs())
        spaceWrite(
            self(alice),
            Nsid.ACTOR_SEGMENT_PREFS,
            "self",
            """{"matching":true,"hideFromLeaderboards":true,"updatedAt":"2026-10-16T12:00:00Z"}""",
        )
        assertEquals(emptyList(), jobs(), "only turning matching on queues the athlete's activities")
        assertEquals(listOf(northwest), visits().map { it.site })
    }

    @Test
    fun aVenueNoLongerHoldingThePoolLosesItsSwimVisits() {
        venues()
        session("3s1", extra = pick(county))
        match()
        assertEquals(listOf(county), visits().map { it.site })
        venue("osm-way-2", 0.0, 1000.0, "County Ice & Aquatic Center", listOf("iceRink"))
        match()
        assertEquals(emptyList(), visits())
    }

    @Test
    fun aPickUnderANarrowerMapIsShownOnlyToTheAthlete() = testApplication {
        application { appView(config, db, verifier) }
        venues()
        follow(bob, alice)
        session("3s1")
        put(
            alice,
            Nsid.FEED_ACTIVITY_DETAILS,
            "3s1",
            """{"activity":"${activityUri("3s1")}","venue":{"site":"$northwest"},"createdAt":"2026-10-05T08:00:00Z"}""",
            Visibility.SELF,
        )
        match()
        assertEquals(listOf(Visibility.SELF), visits().map { it.visibility })
        val own = client.xrpcOk(GetActivity.method, mapOf("uri" to activityUri("3s1")), alice).activity
        assertEquals(northwest, own.site?.uri?.value)
        assertEquals(listOf("pool"), own.site?.venue?.facilities)
        assertEquals(1, own.siteSession)
        val seen = client.xrpcOk(GetActivity.method, mapOf("uri" to activityUri("3s1")), bob).activity
        assertNull(seen.site)
        assertNull(seen.siteSession)
        assertNull(seen.record.venue, "the public record carries no pick")
    }

    @Test
    fun theSessionNumberCountsTheAthletesOwnVisitsByStartAndGoesToThemAlone() = testApplication {
        application { appView(config, db, verifier) }
        venues()
        session("3s1", extra = pick(northwest), day = 3)
        session("3s2", extra = pick(northwest), day = 9, tier = Visibility.SELF)
        session("3s3", extra = pick(northwest), day = 6)
        match()
        val own = client.xrpcOk(GetActivity.method, mapOf("uri" to activityUri("3s3")), alice).activity
        assertEquals(2, own.siteSession)
        assertEquals(3, client.xrpcOk(GetActivity.method, mapOf("uri" to activityUri("3s2")), alice).activity.siteSession)
        val other = client.xrpcOk(GetActivity.method, mapOf("uri" to activityUri("3s3")), bob).activity
        assertEquals(northwest, other.site?.uri?.value)
        assertNull(other.siteSession)
    }

    @Test
    fun theOwnerSeesTheirVenuesAndTheTrackStartAndNoOneElseDoes() = testApplication {
        application { appView(config, db, verifier) }
        venues()
        repeat(3) { session("3a$it", extra = pick(northwest), day = 1 + it) }
        session("3b0", extra = pick(county), day = 10)
        session("3h0", sport = "iceHockey", subSport = null, extra = pick(iceArena), day = 11)
        session("3s9", day = 20)
        match()
        val strip = client.xrpcOk(GetActivityVenues.method, mapOf("activity" to activityUri("3s9")), alice)
        assertEquals(listOf("Northwest Aquatics" to 3, "County Ice & Aquatic Center" to 1), strip.yours.map { it.site.name to it.sessions })
        assertNull(strip.trackStart)
        val refused = client.xrpc(GetActivityVenues.method, mapOf("activity" to activityUri("3s9")), bob)
        assertEquals(HttpStatusCode.BadRequest, refused.status)
    }

    @Test
    fun anAthleteWithNoActivityYetIsServedTheirOwnVenuesForTheSport() = testApplication {
        application { appView(config, db, verifier) }
        venues()
        val pool = mapOf("sport" to "swim", "subSport" to "pool")
        repeat(3) { session("3a$it", extra = pick(northwest), day = 1 + it, tier = if (it == 0) Visibility.PUBLIC else Visibility.SELF) }
        session("3b0", extra = pick(county), day = 10)
        session("3h0", sport = "iceHockey", subSport = null, extra = pick(iceArena), day = 11)
        session("3e0", did = bob, extra = pick(county), day = 12)
        match()
        val strip = client.xrpcOk(GetActivityVenues.method, pool, alice)
        assertEquals(listOf("Northwest Aquatics" to 3, "County Ice & Aquatic Center" to 1), strip.yours.map { it.site.name to it.sessions })
        assertNull(strip.trackStart)
        val hers = client.xrpcOk(GetActivityVenues.method, mapOf("sport" to "iceHockey"), alice).yours.map { it.site.uri.value }
        assertEquals(setOf(iceArena, county), hers.toSet(), "a rec centre she has swum at admits hockey too")
        assertEquals(listOf(county to 1), client.xrpcOk(GetActivityVenues.method, pool, bob).yours.map { it.site.uri.value to it.sessions })
        assertTrue(client.xrpcOk(GetActivityVenues.method, mapOf("sport" to "swim", "subSport" to "openWater"), alice).yours.isEmpty())
        setSiteStatus(northwest, SegmentStatus.ARCHIVED)
        assertEquals(listOf(county), client.xrpcOk(GetActivityVenues.method, pool, alice).yours.map { it.site.uri.value })
    }

    @Test
    fun venuesWithNeitherAnActivityNorASportOrWithNoViewerAreRefused() = testApplication {
        application { appView(config, db, verifier) }
        assertEquals("InvalidRequest", client.xrpcError(GetActivityVenues.method, emptyMap(), alice))
        assertEquals("InvalidRequest", client.xrpcError(GetActivityVenues.method, mapOf("subSport" to "pool"), alice))
        assertEquals(HttpStatusCode.Unauthorized, client.xrpc(GetActivityVenues.method, mapOf("sport" to "swim")).status)
    }

    @Test
    fun atMostTenVenuesAreListed() = testApplication {
        application { appView(config, db, verifier) }
        repeat(11) {
            venue("osm-way-5$it", 0.0, it * 1000.0, "Pool ${'a' + it}", listOf("pool"))
            session("3s$it", extra = pick(uri("osm-way-5$it")), day = 1 + it)
        }
        match()
        val names =
            client.xrpcOk(GetActivityVenues.method, mapOf("sport" to "swim", "subSport" to "pool"), alice).yours.map { it.site.name }
        assertEquals(('a'..'j').map { "Pool $it" }, names)
    }

    @Test
    fun anIndoorTrackRunStartingInAVenueIsSuggestedItButAStartCutByAZoneIsnt() = testApplication {
        application { appView(config, db, verifier) }
        venues()
        session("3r1", sport = "run", subSport = "indoorTrack")
        track("3r1", listOf(listOf(0.0 to 3050.0, 0.0 to 3150.0)))
        // A privacy zone cut the start: what's left starts 400 m out.
        session("3r2", sport = "run", subSport = "indoorTrack")
        track("3r2", listOf(listOf(0.0 to 3400.0, 0.0 to 3000.0)))
        match()
        assertEquals(oval, client.xrpcOk(GetActivityVenues.method, mapOf("activity" to activityUri("3r1")), alice).trackStart?.uri?.value)
        assertNull(client.xrpcOk(GetActivityVenues.method, mapOf("activity" to activityUri("3r2")), alice).trackStart)
        assertEquals(emptyList(), visits(), "a suggestion is never a visit")
    }

    @Test
    fun searchNarrowsVenuesToTheirFacilities() = testApplication {
        application { appView(config, db, verifier) }
        venues()
        val named =
            client.xrpcOk(SearchSiteNames.method, mapOf("q" to "momentum", "kinds" to SiteKind.VENUE, "facilities" to "bouldering")).sites
        assertEquals(listOf("Momentum Millcreek"), named.map { it.name })
        val box = mapOf("minLat" to "469000000", "minLng" to "79000000", "maxLat" to "471000000", "maxLng" to "81000000")
        val rinks = client.xrpcOk(SearchSites.method, box + mapOf("kinds" to SiteKind.VENUE, "facilities" to "iceRink")).sites
        assertEquals(setOf("County Ice & Aquatic Center", "Momentum Ice Arena"), rinks.map { it.name }.toSet())
        // Every venue but Denver's, which lies outside the box.
        assertEquals(5, client.xrpcOk(SearchSites.method, box + mapOf("kinds" to SiteKind.VENUE)).sites.size)
        assertTrue(client.xrpcOk(SearchSites.method, box + mapOf("kinds" to SiteKind.VENUE, "facilities" to "sauna")).sites.isEmpty())
    }

    @Test
    fun sportsHereAndTheSportChoiceCountUnderTheRegularsRule() = testApplication {
        application { appView(config, db, verifier) }
        venues()
        session("3s1", extra = pick(county), day = 1)
        session("3s2", extra = pick(county), day = 2)
        session("3h1", did = bob, sport = "iceHockey", subSport = null, extra = pick(county), day = 3)
        session("3s3", did = carol, extra = pick(county), day = 4)
        runBlocking {
            spaceWrite(
                self(carol),
                Nsid.ACTOR_SEGMENT_PREFS,
                "self",
                """{"matching":true,"hideFromLeaderboards":true,"updatedAt":"2026-10-15T12:00:00Z"}""",
            )
        }
        match()
        val site = client.xrpcOk(GetSite.method, mapOf("uri" to county), bob).site
        assertEquals(listOf(VenueSport(sport = "swim", visits = 2), VenueSport(sport = "iceHockey", visits = 1)), site.venueSports)
        assertEquals(3, site.visitCounts?.visits)
        assertEquals(1, site.viewer?.visits?.count)
        suspend fun board(vararg sport: String) =
            client.xrpcOk(GetSiteRegulars.method, mapOf("site" to county) + sport.associateBy { "sport" }).entries.map {
                it.athlete.did.value
            }
        assertEquals(listOf(alice), board("swim"))
        assertEquals(listOf(alice, bob), board())
        assertEquals(emptyList(), board("bowling"))
        val hockey = client.xrpcOk(GetSiteVisits.method, mapOf("site" to county, "sport" to "iceHockey")).visits
        assertEquals(listOf(activityUri("3h1", bob)), hockey.map { it.uri.value })
        assertNull(client.xrpcOk(GetSite.method, mapOf("uri" to northwest)).site.venueSports?.takeIf { it.isNotEmpty() })
    }
}
