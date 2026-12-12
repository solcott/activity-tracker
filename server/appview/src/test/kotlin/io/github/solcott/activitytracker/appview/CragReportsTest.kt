package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.AvatarUrls
import io.github.solcott.activitytracker.appview.api.MediaUrls
import io.github.solcott.activitytracker.appview.api.SiteViews
import io.github.solcott.activitytracker.appview.db.SiteReports
import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.CragConditionTag
import io.github.solcott.activitytracker.lexicon.app.GetSite
import io.github.solcott.activitytracker.lexicon.app.GetSiteReports
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Crag reports (sites/crags): who may report, the conditions summary, the list and its filters. */
class CragReportsTest : TrailReportTestBase() {
    private val views = SiteViews(db, AvatarUrls("https://appview.test"), clock, Did(importer), media = MediaUrls("https://appview.test"))
    private val leftFlank = "at://$importer/${Nsid.FEED_SITE}/3lf"
    private val blueHole = "at://$importer/${Nsid.FEED_SITE}/3bh"
    private var climbs = 0

    private fun site(rkey: String, kind: String, name: String) {
        val p = at(0.0, 0.0)
        commitAs(
            importer,
            Nsid.FEED_SITE,
            rkey,
            """{"kind":"$kind","name":"$name","lat":${(p.lat * 1e7).roundToInt()},"lng":${(p.lng * 1e7).roundToInt()},"radius":75,""" +
                """"source":"osm","license":"ODbL-1.0","createdAt":"2026-10-01T00:00:00Z"}""",
        )
    }

    private fun gorge() {
        site("3lf", SiteKind.CRAG, "Left Flank")
        site("3bh", SiteKind.DIVE, "Blue Hole")
    }

    /** [did]'s climb that started [ago] before now, visiting [site] at [tier]. */
    private fun climbed(did: String, ago: Duration, site: String = leftFlank, tier: String = Visibility.SELF) {
        val rkey = "3kc${climbs++}"
        val started = clock.now - ago
        commitAs(
            did,
            Nsid.FEED_ACTIVITY,
            rkey,
            """{"sport":"climb","startedAt":"$started","elapsedTime":3600,"createdAt":"$started"}""",
        )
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

    private fun siteReport(rkey: String, did: String = alice, tags: List<String>, note: String? = null, site: String = leftFlank) {
        val conditions = tags.joinToString(",") { "\"$it\"" }
        val noteJson = note?.let { ""","note":"$it"""" }.orEmpty()
        commitAs(
            did,
            Nsid.FEED_SITE_REPORT,
            rkey,
            """{"site":{"uri":"$site","cid":"bafysite"},"conditions":[$conditions]$noteJson,"createdAt":"2026-11-20T00:00:00Z"}""",
        )
    }

    private fun stored(): List<String> = runBlocking { db.tx { SiteReports.selectAll().map { it[SiteReports.uri] } } }

    private fun cragReportUri(rkey: String, did: String) = "at://$did/${Nsid.FEED_SITE_REPORT}/$rkey"

    private fun crag(viewer: String? = null) = runBlocking { views.site(viewer?.let(::Did), GetSite.Params(AtUri(leftFlank))).site }

    private fun reports(viewer: String? = null) = runBlocking {
        views.siteReports(viewer?.let(::Did), GetSiteReports.Params(AtUri(leftFlank))).reports
    }

    @Test
    fun aRecentClimberReportsAndADiveSiteReportIsIgnored() {
        gorge()
        climbed(alice, 6.days)
        assertEquals(true, crag(alice).viewer?.canReport)
        siteReport("3r1", tags = listOf("damp", "seeping", "slimy"), note = "Wet streaks on the right")
        siteReport("3r2", tags = listOf("dry"), site = blueHole)
        assertEquals(listOf(cragReportUri("3r1", alice)), stored())
        val report = reports().single()
        assertEquals(listOf("damp", "seeping"), report.conditions)
        assertEquals("Wet streaks on the right", report.note)
    }

    @Test
    fun aClimberLastThereInTheSpringMayNotReport() {
        gorge()
        climbed(bob, 60.days)
        assertEquals(false, crag(bob).viewer?.canReport)
        siteReport("3r1", did = bob, tags = listOf("dry"))
        assertEquals(emptyList(), stored())
    }

    @Test
    fun seepingAfterRainLeadsFromTwoClimbers() {
        gorge()
        listOf(alice, bob, carol).forEach { climbed(it, 1.days) }
        siteReport("3r1", did = carol, tags = listOf("dry"))
        later(1.hours)
        siteReport("3r2", did = bob, tags = listOf("seeping"))
        later(1.hours)
        siteReport("3r3", did = alice, tags = listOf("seeping"), note = "Back wall running")
        val conditions = assertNotNull(crag().cragConditions)
        assertEquals("seeping", conditions.lead)
        assertEquals(2, conditions.leadClimbers)
        assertEquals(3, conditions.climbers)
        assertEquals(listOf(CragConditionTag("dry", climbers = 1)), conditions.tags)
        assertEquals("Back wall running", conditions.latestNote?.note)
    }

    @Test
    fun nothingRecentShowsTheLastReport() {
        gorge()
        climbed(alice, 1.days)
        siteReport("3r1", tags = listOf("wet"))
        later(40.days)
        val conditions = assertNotNull(crag().cragConditions)
        assertNull(conditions.lead)
        assertEquals(0, conditions.climbers)
        assertEquals(listOf("wet"), conditions.lastReportTags)
        assertFalse(reports().single().current)
    }

    @Test
    fun aBlockedAuthorIsLeftOut() {
        gorge()
        listOf(alice, bob).forEach { climbed(it, 1.days) }
        siteReport("3r1", did = bob, tags = listOf("wet"))
        siteReport("3r2", did = alice, tags = listOf("dry"))
        runBlocking {
            idx.spaceWrite(
                space(AthleteSpace.INTERACTIONS, carol),
                Nsid.GRAPH_BLOCK,
                bob,
                "bafyblock",
                AtJson.parseToJsonElement("""{"subject":"$bob","createdAt":"2026-11-20T00:00:00Z"}""").jsonObject,
            )
        }
        assertTrue(reports(carol).none { it.author.did.value == bob })
        assertEquals(1, crag(carol).cragConditions?.climbers)
        assertEquals("dry", crag(carol).cragConditions?.lead)
        assertEquals(2, crag().cragConditions?.climbers)
    }

    @Test
    fun aSiteThatIsNoCragHasNoReportList() {
        gorge()
        kotlin.test.assertFails { runBlocking { views.siteReports(null, GetSiteReports.Params(AtUri(blueHole))) } }
    }
}
