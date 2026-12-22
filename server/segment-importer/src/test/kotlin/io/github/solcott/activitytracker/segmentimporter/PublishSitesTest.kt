package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CheckSites
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.DiveType
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.RouteRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidateCheck
import io.github.solcott.activitytracker.lexicon.app.SiteAccess
import io.github.solcott.activitytracker.lexicon.app.SiteClimbing
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteVenue
import io.github.solcott.activitytracker.lexicon.app.SiteWater
import io.github.solcott.activitytracker.lexicon.app.SurfBreak
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import io.github.solcott.activitytracker.lexicon.app.WaterBody
import io.github.solcott.activitytracker.lexicon.app.WaterSport
import io.github.solcott.activitytracker.lexicon.app.withLocation
import io.github.solcott.activitytracker.lexicon.community.CalendarLocation
import io.ktor.http.HttpStatusCode
import java.io.StringWriter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/** `publish-sites` (sites/site-import): extracted sites that duplicate nothing become `feed.site`s, never doubled or rewritten. */
class PublishSitesTest {
    private val fake = FakeServices()
    private val clients = Clients(fake.http, fake.settings)
    private val clock =
        object : Clock {
            override fun now() = Instant.parse("2026-10-21T12:00:00Z")
        }

    /** Records in the fake repo, by collection and rkey. */
    private val repo = mutableMapOf<Pair<String, String>, JsonObject>()

    /** The rkeys of the sites in [repo]. */
    private val keys
        get() = repo.keys.map { it.second }.toSet()

    private fun key(rkey: String) = Nsid.FEED_SITE to rkey

    /** Sites [appView]'s check reports as within 50 m of an athlete's live site. */
    private val nearAthleteSite = mutableSetOf<String>()

    /** Sites the importer published as a `feed.diveSite` before `move-sites`, which [appView]'s check reports as its own live site. */
    private val unmoved = mutableSetOf<String>()

    /** Sites whose own published record [appView]'s check reports, as it does once the AppView has indexed it. */
    private val indexed = mutableSetOf<String>()

    private val athleteSite = AtUri("at://did:plc:alice/${Nsid.FEED_DIVE_SITE}/3kx")

    private fun site(id: String, name: String = "Site $id") = SiteEntry(id, name, 274_000_000, 340_000_000, 150, "osm", "ODbL-1.0")

    private fun appView() {
        fake.on(Nsid.IMPORTER_CHECK_SITES) { call ->
            val input = AtJson.decodeFromJsonElement(CheckSites.Input.serializer(), call.body!!)
            val checked =
                input.sites.map { site ->
                    val own =
                        listOfNotNull(
                            AtUri.of(Did(FakeServices.DID), Nsid.FEED_SITE, site.id).takeIf { site.id in indexed },
                            AtUri.of(Did(FakeServices.DID), Nsid.FEED_DIVE_SITE, site.id).takeIf { site.id in unmoved },
                        )
                    SegmentCandidateCheck(site.id, duplicates = own + listOfNotNull(athleteSite.takeIf { site.id in nearAthleteSite }))
                }
            json(AtJson.encodeToString(CheckSites.Output.serializer(), CheckSites.Output(checked)))
        }
        fake.serveRepo(repo)
    }

    @Test
    fun aGnisSummitIsPublishedWithItsElevationAndCredit() = runTest {
        appView()
        val summit =
            SiteEntry("gnis-1", "Mount Nebo", 398_216_000, -1_117_604_000, 30, "agency", "CC0-1.0", SiteKind.SUMMIT, 3636, GNIS_ATTRIBUTION)
        assertEquals(listOf("gnis-1"), publishSites(clients, listOf(summit), clock).published)
        val record = AtJson.decodeFromJsonElement(SiteRecord.serializer(), repo.getValue(key("gnis-1")))
        assertEquals(SiteKind.SUMMIT, record.kind)
        assertEquals(3636, record.elevation)
        assertEquals(GNIS_ATTRIBUTION, record.attribution)
        assertEquals(
            CalendarLocation.Geo("39.8216000", longitude = "-111.7604000", name = "Mount Nebo"),
            record.location,
            "its community geo",
        )
    }

    @Test
    fun aCaveSiteIsPublishedWithItsTypeAndAccess() = runTest {
        appView()
        val cave =
            site("osm-node-7", "Devil's Eye")
                .copy(diveType = DiveType.CAVE, access = SiteAccess(fee = true, operator = "Ginnie Springs Outdoors"))
        assertEquals(listOf("osm-node-7"), publishSites(clients, listOf(cave), clock).published)
        val record = AtJson.decodeFromJsonElement(SiteRecord.serializer(), repo.getValue(key("osm-node-7")))
        assertEquals(DiveType.CAVE, record.diveType)
        assertEquals(SiteAccess(fee = true, operator = "Ginnie Springs Outdoors"), record.access)
    }

    @Test
    fun aCragIsPublishedWithItsClimbing() = runTest {
        appView()
        val climbing =
            SiteClimbing(
                styles = listOf(ClimbingStyle.SPORT),
                routes = 64,
                gradeSystem = GradeSystem.YDS,
                gradeMin = "5.10a",
                gradeMax = "5.13d",
                rock = "sandstone",
                area = "Red River Gorge",
            )
        val crag = site("osm-way-8", "Left Flank").copy(kind = SiteKind.CRAG, radius = 120, climbing = climbing)
        assertEquals(listOf("osm-way-8"), publishSites(clients, listOf(crag), clock).published)
        val record = AtJson.decodeFromJsonElement(SiteRecord.serializer(), repo.getValue(key("osm-way-8")))
        assertEquals(SiteKind.CRAG, record.kind)
        assertEquals(climbing, record.climbing)
    }

    @Test
    fun aSurfSpotIsPublishedWithItsWater() = runTest {
        appView()
        val water = SiteWater(sports = listOf(WaterSport.SURF), `break` = SurfBreak.REEF, water = WaterBody.SEA)
        val spot = site("osm-node-9", "Pipeline").copy(kind = SiteKind.SURF, radius = 300, water = water)
        val crag = site("osm-node-10", "Left Flank").copy(kind = SiteKind.CRAG, radius = 75, water = water)
        assertEquals(listOf("osm-node-9", "osm-node-10"), publishSites(clients, listOf(spot, crag), clock).published)
        assertEquals(water, AtJson.decodeFromJsonElement(SiteRecord.serializer(), repo.getValue(key("osm-node-9"))).water)
        assertNull(AtJson.decodeFromJsonElement(SiteRecord.serializer(), repo.getValue(key("osm-node-10"))).water)
    }

    @Test
    fun aVenueIsPublishedWithItsFacilitiesAndReadBackFromTheFile() = runTest {
        appView()
        val facilities = SiteVenue(listOf(VenueFacility.POOL, VenueFacility.ICE_RINK), poolLength = 5000)
        val venue = site("osm-way-11", "County Ice & Aquatic Center").copy(kind = SiteKind.VENUE, radius = 120, venue = facilities)
        val crag = site("osm-node-12", "Left Flank").copy(kind = SiteKind.CRAG, radius = 75, venue = facilities)
        val out = StringWriter()
        writeSites(out, "us-utah", null, listOf(venue, crag))
        val sites = readSites(out.toString().lineSequence()).sites
        assertEquals(listOf(venue, crag), sites)
        assertEquals(listOf("osm-way-11", "osm-node-12"), publishSites(clients, sites, clock).published)
        val record = AtJson.decodeFromJsonElement(SiteRecord.serializer(), repo.getValue(key("osm-way-11")))
        assertEquals(SiteKind.VENUE, record.kind)
        assertEquals(facilities, record.venue)
        // Only a venue carries one.
        assertNull(AtJson.decodeFromJsonElement(SiteRecord.serializer(), repo.getValue(key("osm-node-12"))).venue)
    }

    @Test
    fun aSiteThatDuplicatesNothingIsPublishedUnderItsId() = runTest {
        appView()
        val result = publishSites(clients, listOf(site("osm-node-1", "SS Thistlegorm")), clock)
        assertEquals(listOf("osm-node-1"), result.published)
        assertNull(result.stoppedBy)
        assertEquals(listOf(listOf(Triple("create", Nsid.FEED_SITE, "osm-node-1"))), fake.commits())
        assertEquals(
            SiteRecord(
                    kind = SiteKind.DIVE,
                    name = "SS Thistlegorm",
                    lat = 274_000_000,
                    lng = 340_000_000,
                    radius = 150,
                    source = "osm",
                    license = "ODbL-1.0",
                    createdAt = Instant.parse("2026-10-21T12:00:00Z"),
                )
                .withLocation(),
            AtJson.decodeFromJsonElement(SiteRecord.serializer(), repo.getValue(key("osm-node-1"))),
        )
        assertEquals(
            "Bearer svc:${FakeServices.APPVIEW_DID}:${Nsid.IMPORTER_CHECK_SITES}",
            fake.calls(Nsid.IMPORTER_CHECK_SITES).single().auth,
        )
    }

    @Test
    fun aSiteNearALiveOneIsADuplicateAndIsNotPublished() = runTest {
        appView()
        nearAthleteSite += "osm-node-1"
        val result = publishSites(clients, listOf(site("osm-node-1"), site("osm-node-2")), clock)
        assertEquals(listOf("osm-node-1"), result.duplicates)
        assertEquals(listOf("osm-node-2"), result.published)
        assertEquals(setOf("osm-node-2"), keys)
    }

    @Test
    fun aSecondRunWritesNothing() = runTest {
        appView()
        val sites = listOf(site("osm-node-1"), site("osm-way-2"))
        publishSites(clients, sites, clock)
        val written = repo.toMap()
        indexed += "osm-node-1" // The AppView has indexed one of them; the other it hasn't yet.
        val again = publishSites(clients, sites, clock)
        assertEquals(emptyList(), again.published)
        assertEquals(listOf("osm-node-1", "osm-way-2"), again.present)
        assertEquals(listOf(2, 1), fake.commits().map { it.size }, "the first run's commit, then the unindexed site's, refused")
        assertEquals(written, repo)
    }

    @Test
    fun aDiveSiteNotYetMovedCountsAsPublished() = runTest {
        appView()
        unmoved += "osm-node-1"
        val result = publishSites(clients, listOf(site("osm-node-1"), site("osm-node-2")), clock)
        assertEquals(listOf("osm-node-1"), result.present)
        assertEquals(listOf("osm-node-2"), result.published)
        assertEquals(emptyList(), result.duplicates)
    }

    @Test
    fun aVersion1SitesFileReadsAsDiveSites() {
        val file =
            sequenceOf(
                """{"region":"eg-red-sea","sitesVersion":1}""",
                """{"id":"osm-node-1","name":"Site osm-node-1","lat":274000000,"lon":340000000,"radius":150,""" +
                    """"source":"osm","license":"ODbL-1.0"}""",
            )
        assertEquals(SitesFile("eg-red-sea", listOf(site("osm-node-1"))), readSites(file))
    }

    @Test
    fun aPublishedSiteIsNeverRewrittenEvenWhenTheFileChanged() = runTest {
        appView()
        val old = AtJson.parseToJsonElement("""{"name":"Old name"}""").jsonObject
        repo[key("osm-node-1")] = old
        val result = publishSites(clients, listOf(site("osm-node-1", "New name")), clock)
        assertEquals(listOf("osm-node-1"), result.present)
        assertEquals(old, repo[key("osm-node-1")])
        assertEquals(listOf("create"), fake.commits().flatten().map { it.first }.distinct(), "creates only, never an update or delete")
        assertEquals(emptyList(), fake.calls("com.atproto.repo.putRecord") + fake.calls("com.atproto.repo.deleteRecord"))
    }

    @Test
    fun sitesAreCheckedInPagesOf500() = runTest {
        appView()
        val result = publishSites(clients, (1..1001).map { site("osm-node-$it") }, clock)
        assertEquals(1001, result.published.size)
        val pages = fake.calls(Nsid.IMPORTER_CHECK_SITES).map { it.body!!.getValue("sites").jsonArray.size }
        assertEquals(listOf(500, 500, 1), pages)
    }

    @Test
    fun aFailedCheckStopsTheRunKeepingWhatItDid() = runTest {
        appView()
        var checks = 0
        fake.on(Nsid.IMPORTER_CHECK_SITES) { call ->
            if (++checks == 2) return@on error(HttpStatusCode.InternalServerError, "InternalServerError")
            val input = AtJson.decodeFromJsonElement(CheckSites.Input.serializer(), call.body!!)
            val checked = input.sites.map { SegmentCandidateCheck(it.id, duplicates = emptyList()) }
            json(AtJson.encodeToString(CheckSites.Output.serializer(), CheckSites.Output(checked)))
        }
        val result = publishSites(clients, (1..501).map { site("osm-node-$it") }, clock)
        assertEquals(500, result.published.size)
        assertIs<Exception>(result.stoppedBy)
        assertEquals(500, repo.size)
        assertEquals(List(5) { 100 }, fake.commits().map { it.size })
    }

    @Test
    fun theSitesFileReadsBack() {
        val out = StringWriter()
        writeSites(out, "eg-red-sea", null, emptyList())
        val line = AtJson.encodeToString(SiteEntry.serializer(), site("osm-node-1"))
        assertEquals(SitesFile("eg-red-sea", listOf(site("osm-node-1"))), readSites((out.toString() + line).lineSequence()))
        assertFailsWith<IllegalArgumentException> { readSites(emptySequence()) }
        assertFailsWith<IllegalArgumentException> {
            readSites(sequenceOf("""{"region":"eg-red-sea","sitesVersion":${SITES_VERSION + 1}}"""))
        }
    }

    @Test
    fun aCragsRoutesArePublishedAfterItAndReadBackFromTheFile() = runTest {
        appView()
        fake.on(Nsid.IMPORTER_CHECK_ROUTES) { json("""{"routes":[]}""") }
        val route =
            RouteEntry("osm-node-2", "Bathtub Mary", ClimbingStyle.SPORT, 377_800_000, -836_900_000, "osm", "ODbL-1.0", OSM_CREDIT, "5.10a")
        val crag = site("osm-way-8", "Left Flank").copy(kind = SiteKind.CRAG, radius = 120, routes = listOf(route))
        val out = StringWriter()
        writeSites(out, "us-kentucky", null, listOf(crag))
        val sites = readSites(out.toString().lineSequence()).sites
        assertEquals(listOf(crag), sites)
        assertEquals(listOf("osm-way-8"), publishSites(clients, sites, clock).published)
        assertEquals(listOf("osm-node-2"), publishRoutes(clients, sites, clock).created)
        assertEquals(
            listOf(listOf(Triple("create", Nsid.FEED_SITE, "osm-way-8")), listOf(Triple("create", Nsid.FEED_ROUTE, "osm-node-2"))),
            fake.commits(),
        )
        val record = AtJson.decodeFromJsonElement(RouteRecord.serializer(), repo.getValue(Nsid.FEED_ROUTE to "osm-node-2"))
        assertEquals(AtUri.of(Did(FakeServices.DID), Nsid.FEED_SITE, "osm-way-8"), record.crag.uri)
        assertEquals("5.10a", record.grade)
    }

    @Test
    fun publishSitesTakesOneFile() {
        assertEquals(Command.PublishSites(java.io.File("sites.ndjson")), parse(listOf("publish-sites", "sites.ndjson")))
        assertNull(parse(listOf("publish-sites")))
        assertNull(parse(listOf("publish-sites", "--region", "x")))
        assertNull(parse(listOf("publish-sites", "a.ndjson", "b.ndjson")))
    }
}
