package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.AvatarUrls
import io.github.solcott.activitytracker.appview.api.MediaUrls
import io.github.solcott.activitytracker.appview.api.SiteViews
import io.github.solcott.activitytracker.appview.db.SiteReportTags
import io.github.solcott.activitytracker.appview.db.SiteReports
import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.GetSite
import io.github.solcott.activitytracker.lexicon.app.GetSiteConditions
import io.github.solcott.activitytracker.lexicon.app.GetSiteReports
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SpotConditionLead
import io.github.solcott.activitytracker.lexicon.app.SpotConditionTag
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Surf and swim spot reports (sites/water-spots): who may report, the tags each kind keeps, the conditions and their filters. */
class WaterSpotReportsTest : TrailReportTestBase() {
    private val views = SiteViews(db, AvatarUrls("https://appview.test"), clock, Did(importer), media = MediaUrls("https://appview.test"))
    private val bowls = "at://$importer/${Nsid.FEED_SITE}/3ab"
    private val cove = "at://$importer/${Nsid.FEED_SITE}/3sc"
    private val leftFlank = "at://$importer/${Nsid.FEED_SITE}/3lf"
    private val dave = "did:plc:dave"
    private var sessions = 0

    private fun site(rkey: String, kind: String, name: String, radius: Int) {
        val p = at(0.0, 0.0)
        commitAs(
            importer,
            Nsid.FEED_SITE,
            rkey,
            """{"kind":"$kind","name":"$name","lat":${(p.lat * 1e7).roundToInt()},"lng":${(p.lng * 1e7).roundToInt()},"radius":$radius,""" +
                """"source":"osm","license":"ODbL-1.0","createdAt":"2026-10-01T00:00:00Z"}""",
        )
    }

    private fun beach() {
        site("3ab", SiteKind.SURF, "Ala Moana Bowls", 300)
        site("3sc", SiteKind.SWIM, "Sparks Lake Cove", 150)
        site("3lf", SiteKind.CRAG, "Left Flank", 75)
    }

    /** [did]'s session of [sport] that started [ago] before now, visiting [site] at [tier]. */
    private fun session(did: String, ago: Duration, site: String = bowls, sport: String = "surf", tier: String = Visibility.SELF) {
        val rkey = "3ks${sessions++}"
        val started = clock.now - ago
        commitAs(did, Nsid.FEED_ACTIVITY, rkey, """{"sport":"$sport","startedAt":"$started","elapsedTime":3600,"createdAt":"$started"}""")
        runBlocking {
            db.tx {
                SiteVisits.insert {
                    it[activityUri] = activityUri(rkey, did)
                    it[siteUri] = site
                    it[trackUri] = trackUri(rkey, did)
                    it[authorDid] = did
                    it[visibility] = tier
                    it[startedOn] = started.toString().take(10)
                    it[diveTier] = tier
                }
            }
        }
    }

    private fun spotReport(rkey: String, did: String = alice, tags: List<String>, waterTemp: Int? = null, site: String = bowls) {
        val conditions = tags.joinToString(",") { "\"$it\"" }
        val water = waterTemp?.let { ""","waterTemp":$it""" }.orEmpty()
        commitAs(
            did,
            Nsid.FEED_SITE_REPORT,
            rkey,
            """{"site":{"uri":"$site","cid":"bafysite"},"conditions":[$conditions]$water,"createdAt":"2026-11-20T00:00:00Z"}""",
        )
    }

    private fun spotReportUri(rkey: String, did: String = alice) = "at://$did/${Nsid.FEED_SITE_REPORT}/$rkey"

    private fun storedTags(uri: String): List<String> = runBlocking {
        db.tx { SiteReportTags.selectAll().where { SiteReportTags.reportUri eq uri }.map { it[SiteReportTags.tag] }.sorted() }
    }

    private fun storedTemp(uri: String): Int? = runBlocking {
        db.tx { SiteReports.selectAll().where { SiteReports.uri eq uri }.firstOrNull()?.get(SiteReports.waterTemp) }
    }

    private fun stored(): List<String> = runBlocking { db.tx { SiteReports.selectAll().map { it[SiteReports.uri] } } }

    private fun spot(uri: String = bowls, viewer: String? = null) = runBlocking {
        views.site(viewer?.let(::Did), GetSite.Params(AtUri(uri))).site
    }

    private fun reports(uri: String = bowls, viewer: String? = null) = runBlocking {
        views.siteReports(viewer?.let(::Did), GetSiteReports.Params(AtUri(uri))).reports
    }

    @Test
    fun surfedThisMorningSoAnOnlyMeSessionLetsAliceReport() {
        beach()
        session(alice, 2.hours + 20.minutes)
        assertEquals(true, spot(viewer = alice).viewer?.canReport)
        spotReport("3r1", tags = listOf("waistChest", "clean"), waterTemp = 160)
        assertEquals(listOf("clean", "waistChest"), storedTags(spotReportUri("3r1")))
        assertEquals(160, storedTemp(spotReportUri("3r1")))
    }

    @Test
    fun surfedYesterdayMorningSoBobMayNotReport() {
        beach()
        session(bob, 30.hours)
        assertEquals(false, spot(viewer = bob).viewer?.canReport)
        spotReport("3r1", did = bob, tags = listOf("clean"))
        assertEquals(emptyList(), stored())
    }

    @Test
    fun aSurfSpotKeepsTheFirstOfTwoSizes() {
        beach()
        session(alice, 1.hours)
        spotReport("3r1", tags = listOf("waistChest", "overhead"))
        assertEquals(listOf("waistChest"), storedTags(spotReportUri("3r1")))
    }

    @Test
    fun aSwimSpotKeepsTheHazardAndNotTheSize() {
        beach()
        session(alice, 1.hours, site = cove, sport = "swim")
        spotReport("3r1", tags = listOf("headHigh", "algae"), site = cove)
        assertEquals(listOf("algae"), storedTags(spotReportUri("3r1")))
    }

    @Test
    fun aTemperatureOutOfRangeIsIgnoredAndAReportLeftEmptyIsDropped() {
        beach()
        session(alice, 1.hours)
        spotReport("3r1", tags = listOf("glassy"), waterTemp = 900)
        assertNull(storedTemp(spotReportUri("3r1")))
        spotReport("3r2", tags = listOf("dry"), waterTemp = 900)
        assertEquals(listOf(spotReportUri("3r1")), stored())
    }

    @Test
    fun aCragKeepsItsTagsAndNoWater() {
        beach()
        session(alice, 3.days, site = leftFlank, sport = "climb")
        spotReport("3r1", tags = listOf("damp", "choppy"), waterTemp = 160, site = leftFlank)
        assertEquals(listOf("damp"), storedTags(spotReportUri("3r1")))
        assertNull(storedTemp(spotReportUri("3r1")))
    }

    @Test
    fun morningReportsLeadWithWaistChestFromThree() {
        beach()
        listOf(alice, bob, carol, dave).forEach { session(it, 3.hours) }
        spotReport("3r1", did = alice, tags = listOf("waistChest", "clean"), waterTemp = 160)
        later(10.minutes)
        spotReport("3r2", did = bob, tags = listOf("waistChest", "clean"))
        later(10.minutes)
        spotReport("3r3", did = carol, tags = listOf("headHigh", "clean"), waterTemp = 170)
        later(10.minutes)
        spotReport("3r4", did = dave, tags = listOf("waistChest", "clean"))
        val conditions = assertNotNull(spot().spotConditions)
        assertEquals(
            listOf(
                SpotConditionLead("size", value = "waistChest", reporters = 3),
                SpotConditionLead("surface", value = "clean", reporters = 4),
            ),
            conditions.groups,
        )
        assertEquals(165, conditions.waterTemp)
        assertEquals(2, conditions.waterTempCount)
        assertEquals(4, conditions.reporters)
    }

    @Test
    fun algaeKeepsForThreeDaysWhileTheSurfaceGoes() {
        beach()
        session(alice, 1.hours, site = cove, sport = "swim")
        spotReport("3r1", tags = listOf("algae", "glassy"), site = cove)
        later(2.days)
        val conditions = assertNotNull(spot(cove).spotConditions)
        assertEquals(listOf(SpotConditionTag("algae", reporters = 1)), conditions.hazards)
        assertEquals(emptyList(), conditions.groups)
        assertTrue(runBlocking { views.conditions(null, GetSiteConditions.Params(AtUri(cove))) }.conditions == null)
    }

    @Test
    fun aMutedAuthorIsLeftOutOfTheSizeAndTheList() {
        beach()
        listOf(alice, bob).forEach { session(it, 1.hours) }
        spotReport("3r1", did = bob, tags = listOf("overhead"))
        spotReport("3r2", did = alice, tags = listOf("waistChest"))
        runBlocking {
            idx.spaceWrite(
                space(AthleteSpace.INTERACTIONS, carol),
                Nsid.GRAPH_MUTE,
                bob,
                "bafymute",
                AtJson.parseToJsonElement("""{"subject":"$bob","createdAt":"2026-11-20T00:00:00Z"}""").jsonObject,
            )
        }
        assertEquals(listOf(SpotConditionLead("size", value = "waistChest", reporters = 1)), spot(viewer = carol).spotConditions?.groups)
        assertTrue(reports(viewer = carol).none { it.author.did.value == bob })
        assertEquals(2, spot().spotConditions?.reporters)
    }

    @Test
    fun nothingRecentShowsTheLastReport() {
        beach()
        session(alice, 1.hours)
        spotReport("3r1", tags = listOf("choppy"))
        later(4.days)
        val conditions = assertNotNull(spot().spotConditions)
        assertEquals(0, conditions.reporters)
        assertEquals(listOf("choppy"), conditions.lastReportTags)
        assertNotNull(conditions.lastReportAt)
    }

    @Test
    fun theWaterIsStoredInCelsiusWhateverTheViewersUnits() {
        beach()
        session(alice, 1.hours)
        // 61 °F as an imperial client converts it before writing: 16.1 °C.
        spotReport("3r1", tags = emptyList(), waterTemp = 161)
        assertEquals(161, storedTemp(spotReportUri("3r1")))
        assertEquals(161, spot().spotConditions?.waterTemp)
    }
}
