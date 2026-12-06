package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.admin.AdminSite
import io.github.solcott.activitytracker.appview.admin.TileStatus
import io.github.solcott.activitytracker.appview.admin.agreementStatus
import io.github.solcott.activitytracker.appview.db.DatasetQualityRows
import io.github.solcott.activitytracker.appview.db.ImportQuality
import io.github.solcott.activitytracker.appview.db.LineKind
import io.github.solcott.activitytracker.appview.db.SegmentLineFits
import io.github.solcott.activitytracker.appview.db.SegmentMatchJobs
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.segments.CORRECTIONS
import io.github.solcott.activitytracker.appview.segments.DetailCorrections
import io.github.solcott.activitytracker.appview.segments.SegmentJobs
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.DatasetAgreement
import io.github.solcott.activitytracker.lexicon.app.DatasetQuality
import io.github.solcott.activitytracker.lexicon.app.DetailCount
import io.github.solcott.activitytracker.lexicon.app.SegmentQualityReport
import io.github.solcott.activitytracker.lexicon.app.TrailDetail
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.http.encodeURLParameter
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll

/** The Segments page's Datasets view (admin/segment-tools, segments/trail-data-quality): aggregates only, never athletes. */
class AdminDatasetsTest : AdminTestBase() {
    private val f by lazy { SegmentAdminFixtures(db, clock) }

    @AfterTest fun forget() = f.forgetLabels()

    private fun datasetsTest(block: suspend io.ktor.server.testing.ApplicationTestBuilder.(HttpClient) -> Unit) =
        adminTest({ site(pages = listOf(f.page)) }, block)

    private suspend fun HttpClient.body(path: String, cookie: String) = get(path) { session(cookie) }.bodyAsText()

    private fun score(dataset: String, fit: Int?, fitted: Int, unfitted: Int, corrections: List<DetailCorrections> = emptyList()) =
        runBlocking {
            db.tx {
                DatasetQualityRows.insert {
                    it[DatasetQualityRows.dataset] = dataset
                    it[fitM] = fit
                    it[fittedLines] = fitted
                    it[unfittedLines] = unfitted
                    it[DatasetQualityRows.corrections] = AtJson.encodeToString(CORRECTIONS, corrections)
                    it[computedAt] = clock.now().toEpochMilliseconds()
                }
            }
        }

    private fun report(region: String, report: SegmentQualityReport) = runBlocking {
        db.tx {
            ImportQuality.insert {
                it[ImportQuality.region] = region
                it[revision] = "20261129T000000Z"
                it[ImportQuality.report] = AtJson.encodeToString(SegmentQualityReport.serializer(), report)
                it[finishedAt] = clock.now().toEpochMilliseconds()
            }
        }
    }

    private fun fit(segment: String, dataset: String, meters: Int) = runBlocking {
        db.tx {
            SegmentLineFits.insert {
                it[lineId] = segment
                it[lineKind] = LineKind.SEGMENT
                it[SegmentLineFits.dataset] = dataset
                it[fitM] = meters
            }
        }
    }

    private val draperReport =
        SegmentQualityReport(
            datasets =
                listOf(
                    DatasetQuality(
                        "us-ut-draper",
                        features = 180,
                        completeness = listOf(DetailCount(TrailDetail.SURFACE, given = 171)),
                        lastEdited = Instant.parse("2026-10-02T00:00:00Z"),
                        sparseLines = 4,
                        spikes = 2,
                        missedJunctions = 7,
                    ),
                ),
            agreement =
                listOf(
                    DatasetAgreement("us-ut-draper", other = "osm", detail = TrailDetail.DOG, sharedMeters = 30_000, agreedMeters = 24_000),
                ),
        )

    @Test
    fun draperRowShowsItsQualityAndTheRunsMeasures() = datasetsTest { http ->
        score("us-ut-draper", 3, 40, 120, listOf(DetailCorrections(TrailDetail.DOG, 50, 5)))
        report("us-utah", draperReport)
        val cookie = http.signIn("bob.test")!!
        val body = http.body("/admin/segments/datasets", cookie)
        for (shown in
            listOf("us-ut-draper", "3 m", "40 fitted", "120 not yet", "10%", "of 50", "us-utah", "surface", "95%", "2026-10-02")) {
            assertTrue(shown in body, shown)
        }
        assertTrue("30.0 km" in body && "80%" in body, "agreement with OSM on dogs")
        assertFalse("Recompute quality now" in body, "a viewer has no controls")
        assertTrue("/admin/segments/datasets" in http.body("/admin/segments", cookie), "linked from the Segments page")
    }

    @Test
    fun aDatasetWithNoFitSaysSoWithoutAthleteCounts() = datasetsTest { http ->
        score("us-ut-draper", null, 0, 160)
        val body = http.body("/admin/segments/datasets", http.signIn("bob.test")!!)
        assertTrue("No fit yet" in body)
        assertTrue("160 lines, none with enough riders" in body)
        assertFalse("athlete" in body.lowercase())
        assertFalse("Worst-fitting segments" in body)
    }

    @Test
    fun worstFittingSegmentsComeFirstAndLinkToTheirPages() = datasetsTest { http ->
        val near = f.segment("draper-1", did = f.importer, east = 0.0)
        val far = f.segment("draper-2", did = f.importer, east = 300.0)
        fit(near, "us-ut-draper", 2)
        fit(far, "us-ut-draper", 9)
        score("us-ut-draper", 5, 2, 0)
        val body = http.body("/admin/segments/datasets/worst?dataset=us-ut-draper", http.signIn("bob.test")!!)
        assertTrue(body.indexOf(far) in 0 until body.indexOf(near), "the larger fit first")
        assertTrue("/admin/segments/segment?uri=${far.encodeURLParameter()}" in body)
        assertTrue("9 m" in body)
    }

    @Test
    fun aWithheldSegmentIsntListed() = datasetsTest { http ->
        val shown = f.segment("draper-1", did = f.importer, east = 0.0)
        val withheld = f.segment("draper-2", did = f.importer, east = 300.0, name = "Secretname")
        fit(shown, "us-ut-draper", 2)
        fit(withheld, "us-ut-draper", 9)
        f.label(withheld, "!takedown")
        val body = http.body("/admin/segments/datasets/worst?dataset=us-ut-draper", http.signIn("bob.test")!!)
        assertTrue(shown in body)
        assertFalse(withheld in body)
        assertFalse("Secretname" in body)
    }

    @Test
    fun operatorsQueueTheQualityJob() = datasetsTest { http ->
        val cookie = http.signIn("alice.test")!!
        val page = http.body("/admin/segments/datasets", cookie)
        assertTrue("Recompute quality now" in page)
        val response =
            http.submitForm("/admin/segments/quality", Parameters.Empty) {
                session(cookie)
                header(AdminSite.CSRF_HEADER, csrfOf(page))
            }
        assertEquals(HttpStatusCode.OK, response.status)
        val jobs = runBlocking { db.tx { SegmentMatchJobs.selectAll().map { it[SegmentMatchJobs.kind] } } }
        assertTrue(SegmentJobs.QUALITY in jobs)
    }

    @Test
    fun agreementIsJudgedByFixedThresholds() {
        assertEquals(TileStatus.Ok, agreementStatus(90, 100))
        assertEquals(TileStatus.Warn, agreementStatus(80, 100))
        assertEquals(TileStatus.Bad, agreementStatus(69, 100))
    }
}
