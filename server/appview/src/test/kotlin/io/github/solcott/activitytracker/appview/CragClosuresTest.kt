package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.AvatarUrls
import io.github.solcott.activitytracker.appview.api.MediaUrls
import io.github.solcott.activitytracker.appview.api.SiteViews
import io.github.solcott.activitytracker.appview.segments.SiteClosurePoller
import io.github.solcott.activitytracker.appview.segments.StewardBox
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetSite
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.traildatasets.ClosureDataset
import io.github.solcott.activitytracker.traildatasets.ClosureSeason
import io.github.solcott.activitytracker.traildatasets.ClosureStatus
import io.github.solcott.activitytracker.traildatasets.SiteClosures
import io.github.solcott.activitytracker.traildatasets.StatusDatasetsRead
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking

/** Crag closures and stewards (sites/crags): agency closure layers, raptor seasons, and stewards' updates naming crags. */
class CragClosuresTest : StewardTestBase() {
    private val sites =
        SiteViews(
            db,
            AvatarUrls("https://appview.test"),
            clock,
            Did(importer),
            media = MediaUrls("https://appview.test"),
            stewards = stewards,
        )
    private val leftFlank = "at://$importer/${Nsid.FEED_SITE}/3lf"
    private val farCrag = "at://$importer/${Nsid.FEED_SITE}/3fc"
    private val blueHole = "at://$importer/${Nsid.FEED_SITE}/3bh"

    /** What the closure layer serves: each feature's key, its state field, and its ArcGIS geometry JSON. */
    private var features: List<Triple<String, String?, String>> = emptyList()
    private var failing = false

    /** When set, the layer pages: by `resultOffset`, the features it serves and whether more follow. */
    private var pages: Map<Int, Pair<List<Triple<String, String?, String>>, Boolean>>? = null
    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val http =
        HttpClient(
            MockEngine { request ->
                if (failing) return@MockEngine respond("""{"error":{"code":500}}""", HttpStatusCode.OK, json)
                val (served, more) = pages?.getValue(request.url.parameters["resultOffset"]?.toInt() ?: 0) ?: (features to false)
                val body =
                    served.joinToString(",") { (key, state, geometry) ->
                        """{"attributes":{"OBJECTID":"$key","STATUS":${state?.let { "\"$it\"" } ?: "null"}},"geometry":$geometry}"""
                    }
                respond("""{"features":[$body],"exceededTransferLimit":$more}""", HttpStatusCode.OK, json)
            },
        )

    @Suppress("LongParameterList") // One named default per part of the site a test varies.
    private fun site(rkey: String, kind: String, name: String, east: Double = 0.0, north: Double = 0.0, did: String = importer) {
        val p = at(east, north)
        commitAs(
            did,
            Nsid.FEED_SITE,
            rkey,
            """{"kind":"$kind","name":"$name","lat":${(p.lat * 1e7).roundToInt()},"lng":${(p.lng * 1e7).roundToInt()},"radius":75,""" +
                """"source":"osm","license":"ODbL-1.0","createdAt":"2026-10-01T00:00:00Z"}""",
        )
    }

    private fun gorge() {
        site("3lf", SiteKind.CRAG, "Left Flank")
        site("3fc", SiteKind.CRAG, "Far Crag", east = 5000.0)
        site("3bh", SiteKind.DIVE, "Blue Hole", north = 50.0)
    }

    /** A square [half] metres each way around ([east], [north]), as ArcGIS rings in degrees. */
    private fun square(half: Double, east: Double = 0.0, north: Double = 0.0): String {
        val corners = listOf(-1 to -1, 1 to -1, 1 to 1, -1 to 1, -1 to -1).map { (x, y) -> at(east + x * half, north + y * half) }
        return """{"rings":[[${corners.joinToString(",") { "[${it.lng},${it.lat}]" }}]]}"""
    }

    private fun point(east: Double, north: Double) = at(east, north).let { """{"x":${it.lng},"y":${it.lat}}""" }

    private val raptors =
        SiteClosures(
            kind = SiteKind.CRAG,
            reason = "Raptor nesting",
            source = "Daniel Boone National Forest",
            intervalMinutes = 24 * 60,
            season = ClosureSeason("02-01", "08-01", "America/New_York"),
        )

    private val live =
        SiteClosures(
            kind = SiteKind.CRAG,
            reason = "Rockfall",
            source = "Daniel Boone National Forest",
            intervalMinutes = 60,
            status = ClosureStatus("STATUS", mapOf("Closed" to "closed", "Open" to "open")),
        )

    private fun poll(closures: SiteClosures) = runBlocking {
        val dataset = ClosureDataset("us-ky-dbnf", "https://example.org/FeatureServer/0", "OBJECTID", closures)
        val poller = SiteClosurePoller(db, http, StatusDatasetsRead(emptyList(), emptyList(), listOf(dataset)), clock)
        poller.configure()
        poller.pollDue()
    }

    private fun view(uri: String): SiteView = runBlocking { sites.site(null, GetSite.Params(AtUri(uri))).site }

    @Test
    fun aRaptorSeasonClosesTheCragsItHoldsUntilItsEnd() {
        gorge()
        clock.now = Instant.parse("2027-03-30T12:00:00Z")
        features = listOf(Triple("1", null, square(300.0)))
        assertEquals(1, poll(raptors))
        val status = assertNotNull(view(leftFlank).officialStatus)
        assertEquals(OfficialTrailState.CLOSED, status.state)
        assertEquals("Raptor nesting", status.reason)
        assertEquals("Daniel Boone National Forest", status.source)
        assertEquals(Instant.parse("2027-02-01T05:00:00Z"), status.since)
        assertEquals(Instant.parse("2027-08-02T03:59:59.999Z"), status.until)
        assertNull(view(farCrag).officialStatus, "outside the area")
        assertNull(view(blueHole).officialStatus, "a dive site isn't a crag")
    }

    @Test
    fun outOfSeasonNothingIsClosed() {
        gorge()
        clock.now = Instant.parse("2027-09-10T12:00:00Z")
        features = listOf(Triple("1", null, square(300.0)))
        poll(raptors)
        assertNull(view(leftFlank).officialStatus)
    }

    @Test
    fun aLiveLayerClosesAndOpensAndGoesQuiet() {
        gorge()
        features = listOf(Triple("1", "Closed", square(300.0)))
        poll(live)
        val closed = assertNotNull(view(leftFlank).officialStatus)
        assertEquals(OfficialTrailState.CLOSED, closed.state)
        assertEquals("Rockfall", closed.reason)
        assertNull(closed.since, "a first sighting has no start")
        clock.now += 2.days
        features = listOf(Triple("1", "Open", square(300.0)))
        poll(live)
        val open = assertNotNull(view(leftFlank).officialStatus)
        assertEquals(OfficialTrailState.OPEN, open.state)
        assertNull(open.reason)
        assertEquals(clock.now, open.since)
        // A feed that stops answering is hidden after 3 intervals.
        failing = true
        clock.now += SiteClosurePoller.intervalOf(ClosureDataset("x", "", "", live)) * 4
        poll(live)
        assertNull(view(leftFlank).officialStatus)
    }

    @Test
    fun aPageOfFeaturesWithoutShapesStillPages() {
        gorge()
        pages = mapOf(0 to (listOf(Triple("1", "Closed", "null")) to true), 1 to (listOf(Triple("2", "Closed", square(300.0))) to false))
        assertEquals(1, poll(live))
        assertEquals(OfficialTrailState.CLOSED, view(leftFlank).officialStatus?.state)
    }

    @Test
    fun aPageOfFeaturesWithoutKeysStillPages() {
        gorge()
        // A page with no usable key says nothing of whether the layer pages, as for official status: only a page of known keys fails.
        pages =
            mapOf(0 to (listOf(Triple(" ", "Closed", square(300.0))) to true), 1 to (listOf(Triple("2", "Closed", square(300.0))) to false))
        assertEquals(1, poll(live))
        assertEquals(OfficialTrailState.CLOSED, view(leftFlank).officialStatus?.state)
    }

    @Test
    fun aPointFeatureClosesWhatLiesWithin100Metres() {
        gorge()
        features = listOf(Triple("1", "Closed", point(80.0, 0.0)), Triple("2", "Closed", point(5000.0, 150.0)))
        poll(live)
        assertEquals(OfficialTrailState.CLOSED, view(leftFlank).officialStatus?.state)
        assertNull(view(farCrag).officialStatus, "150 m from the point")
    }

    @Test
    fun aStewardsUpdateNamingACragShowsBesideAnOfficialClosure() {
        gorge()
        features = listOf(Triple("1", "Closed", square(300.0)))
        poll(live)
        // The coalition looks after the gorge's west end, by area.
        val box = at(-1000.0, -1000.0).let { sw -> at(1000.0, 1000.0).let { ne -> sw to ne } }
        apply(
            subjects = emptyList(),
            area =
                StewardBox(
                    (box.first.lat * 1e7).roundToInt(),
                    (box.first.lng * 1e7).roundToInt(),
                    (box.second.lat * 1e7).roundToInt(),
                    (box.second.lng * 1e7).roundToInt(),
                ),
        )
        approve(area = null)
        update("3ku1", subjects = listOf(leftFlank, farCrag), status = OfficialTrailState.CLOSED, notice = "Bolt replacement")
        val crag = view(leftFlank)
        assertEquals(OfficialTrailState.CLOSED, crag.stewardship?.status?.state)
        assertEquals("Bolt replacement", crag.stewardship?.notice?.text)
        // Both are served, never merged.
        assertEquals("Rockfall", crag.officialStatus?.reason)
        assertNull(view(farCrag).stewardship, "outside the coalition's area")
    }

    private val algae =
        SiteClosures(
            kind = SiteKind.SWIM,
            reason = "Toxic algae",
            source = "Oregon Health Authority",
            intervalMinutes = 60,
            status = ClosureStatus("STATUS", mapOf("Advisory" to "advisory", "Closed" to "closed", "None" to "open")),
        )

    @Test
    fun aStateAdvisoryCoversTheSwimSpotItHoldsAndGoesWhenItsLayerGoesStale() {
        site("3sc", SiteKind.SWIM, "Sparks Lake Cove")
        gorge()
        val cove = "at://$importer/${Nsid.FEED_SITE}/3sc"
        features = listOf(Triple("1", "Advisory", square(500.0)))
        poll(algae)
        val status = assertNotNull(view(cove).officialStatus)
        assertEquals(OfficialTrailState.ADVISORY, status.state)
        assertEquals("Toxic algae", status.reason)
        assertEquals("Oregon Health Authority", status.source)
        assertNull(view(leftFlank).officialStatus, "a swim layer closes no crag")
        failing = true
        clock.now += SiteClosurePoller.intervalOf(ClosureDataset("x", "", "", algae)) * 4
        poll(algae)
        assertNull(view(cove).officialStatus)
    }

    @Test
    fun onlyAWaterLayerMayMapToAnAdvisory() {
        assertNull(algae.problem())
        assertNotNull(live.copy(status = ClosureStatus("STATUS", mapOf("Advisory" to "advisory"))).problem())
    }
}
