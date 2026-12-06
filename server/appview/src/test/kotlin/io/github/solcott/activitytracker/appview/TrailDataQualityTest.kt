package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.SegmentCandidateViews
import io.github.solcott.activitytracker.appview.api.SpaceBlobs
import io.github.solcott.activitytracker.appview.db.DatasetQualityRows
import io.github.solcott.activitytracker.appview.db.ImportQuality
import io.github.solcott.activitytracker.appview.db.SegmentDatasets
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.segments.CORRECTIONS
import io.github.solcott.activitytracker.appview.segments.CommunityValue
import io.github.solcott.activitytracker.appview.segments.DetailCorrections
import io.github.solcott.activitytracker.appview.segments.SegmentJobs
import io.github.solcott.activitytracker.appview.segments.SegmentMatcher
import io.github.solcott.activitytracker.appview.segments.lineFit
import io.github.solcott.activitytracker.appview.segments.lineFits
import io.github.solcott.activitytracker.appview.segments.passFit
import io.github.solcott.activitytracker.atproto.xrpc.XrpcBytes
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.DatasetAgreement
import io.github.solcott.activitytracker.lexicon.app.DatasetQuality
import io.github.solcott.activitytracker.lexicon.app.FinishSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.GetActivitySegments
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidate
import io.github.solcott.activitytracker.lexicon.app.SegmentQualityReport
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.TrailDetail
import io.github.solcott.activitytracker.lexicon.app.TrailDog
import io.github.solcott.activitytracker.location.SegmentPass
import io.github.solcott.activitytracker.location.TimedPoint
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.ListSerializer
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/** Line fit and dataset quality (segments/trail-data-quality): measured from importer lines only, kept only as thresholded aggregates. */
class TrailDataQualityTest : SegmentTestBase() {
    private val dave = "did:plc:dave"
    private val erin = "did:plc:erin"
    private val athletes = listOf(alice, bob, carol, dave, erin)

    /** A matcher that knows the importer, as `main` builds it: only the importer's lines are measured. */
    private val qualityMatcher =
        SegmentMatcher(
            db,
            indexer.segmentJobs,
            SpaceBlobs { _, _, cid -> blobs[cid]?.let { XrpcBytes(it, "application/json") } },
            segmentImporter = Did(importer),
        )

    private fun runJobs() = runBlocking { qualityMatcher.runDue() }

    private fun refit() = runBlocking { qualityMatcher.quality.refitLines() }

    private fun fits(): Map<String, Int> = runBlocking { db.tx { lineFits() } }

    /** The importer's published segment [rkey] along the straight line moved [east] metres east, from OSM, with [trail] details. */
    private fun importerSegment(rkey: String, trail: String? = null, east: Double = 0.0) =
        commit(
            importer,
            Nsid.FEED_SEGMENT,
            rkey,
            """{"name":"Trail","sport":"run","line":"${lineOf(listOf(east to 0.0, east to 1000.0))}",""" +
                """"source":"osm","license":"ODbL-1.0",""" +
                trail?.let { "\"trail\":$it," }.orEmpty() +
                """"createdAt":"2026-10-01T00:00:00Z"}""",
        )

    /** [did]'s run [rkey] along the straight line, [east] metres east of it, with matching on. */
    private fun ride(rkey: String, did: String, east: Double, sport: String = "run") {
        matching(true, did)
        activity(rkey, did = did, sport = sport)
        track(rkey, listOf(listOf(east to -100.0, east to 1100.0)), did)
    }

    @Test
    fun aPassRecordsItsMedianDistanceInWholeMetres() {
        val line = listOf(at(0.0, 0.0), at(0.0, 100.0))
        // Points 1 to 4 m east, median 2.4 m.
        val piece =
            listOf(1.0, 2.0, 2.4, 3.0, 4.0).mapIndexed { i, e -> at(e, i * 20.0).let { TimedPoint(it.lat, it.lng, i.toDouble(), null) } }
        assertEquals(2, passFit(piece, listOf(SegmentPass(0.0, 4.0)), line))
        // Points outside the pass don't count.
        assertEquals(2, passFit(piece + TimedPoint(at(25.0, 90.0).lat, at(25.0, 90.0).lng, 9.0, null), listOf(SegmentPass(0.0, 4.0)), line))
    }

    @Test
    fun aLineFitIsTheMedianOfAthletesMedians() {
        val five = mapOf("a" to listOf(2), "b" to listOf(2), "c" to listOf(3), "d" to listOf(4), "e" to listOf(9))
        assertEquals(3, lineFit(five, threshold = 3))
        assertNull(lineFit(mapOf("a" to listOf(2), "b" to listOf(3)), threshold = 3))
        val often = mapOf("a" to List(40) { 8 }) + (1..4).associate { "o$it" to listOf(2) }
        assertEquals(2, lineFit(often, threshold = 3))
    }

    @Test
    fun fiveAthletesGiveAnImportedSegmentAFit() {
        importerSegment("trail-1")
        listOf(2.0, 2.0, 3.0, 4.0, 9.0).forEachIndexed { i, east -> ride("3k$i", athletes[i], east) }
        runJobs()
        refit()
        assertEquals(mapOf(segmentUri("trail-1", importer) to 3), fits())
    }

    @Test
    fun twoAthletesGiveNoFit() {
        importerSegment("trail-1")
        ride("3ka", alice, 2.0)
        ride("3kb", bob, 3.0)
        runJobs()
        refit()
        assertEquals(emptyMap(), fits())
        // The distances are recorded, but held only on the efforts.
        assertEquals(2, runBlocking { db.tx { SegmentEfforts.selectAll().count { it[SegmentEfforts.fitM] != null } } })
    }

    @Test
    fun anAthletesOwnSegmentIsNeverMeasured() {
        segment("3ks", did = carol)
        athletes.take(3).forEachIndexed { i, did -> ride("3k$i", did, 2.0) }
        runJobs()
        refit()
        assertEquals(3, efforts().size)
        assertTrue(runBlocking { db.tx { SegmentEfforts.selectAll().all { it[SegmentEfforts.fitM] == null } } })
        assertEquals(emptyMap(), fits())
    }

    @Test
    fun turningMatchingOffDropsTheFitAtOnce() {
        importerSegment("trail-1")
        athletes.take(3).forEachIndexed { i, did -> ride("3k$i", did, 2.0) }
        runJobs()
        refit()
        assertEquals(mapOf(segmentUri("trail-1", importer) to 2), fits())

        matching(false, bob)
        // Gone as soon as the setting is indexed, before any job runs, and it doesn't come back from two athletes.
        assertEquals(emptyMap(), fits())
        refit()
        assertEquals(emptyMap(), fits())
    }

    @Test
    fun aDeletedActivityNoLongerCounts() {
        importerSegment("trail-1")
        listOf(2.0, 2.0, 8.0, 8.0).forEachIndexed { i, east -> ride("3k$i", athletes[i], east) }
        runJobs()
        refit()
        assertEquals(5, fits()[segmentUri("trail-1", importer)])

        remove(dave, Nsid.FEED_ACTIVITY, "3k3")
        refit()
        assertEquals(2, fits()[segmentUri("trail-1", importer)])
    }

    @Test
    fun aStagedCandidateGetsAFitWithItsDataset() {
        stage(draper("draper-1"), region = "us-utah")
        athletes.take(3).forEachIndexed { i, did -> ride("3k$i", did, 3.0, sport = "ride") }
        runJobs()
        refit()
        assertEquals(mapOf("draper-1" to 3), fits())
        runBlocking { qualityMatcher.quality.computeQuality() }
        val row = datasetRow("us-ut-draper")
        assertEquals(3, row?.fit)
        assertEquals(1, row?.fitted)
    }

    @Test
    fun noServedViewHoldsADistance() = testApplication {
        application { appView(config, db, verifier) }
        importerSegment("trail-1")
        athletes.take(3).forEachIndexed { i, did -> ride("3k$i", did, 2.0) }
        runJobs()
        refit()
        assertTrue(fits().isNotEmpty())
        for (did in athletes.take(3)) {
            val segment = client.xrpc(GetSegment.method, mapOf("uri" to segmentUri("trail-1", importer)), did).bodyAsText()
            assertFalse("fit" in segment.lowercase(), segment)
        }
        val own = client.xrpc(GetActivitySegments.method, mapOf("activity" to activityUri("3k0")), alice).bodyAsText()
        assertTrue("efforts" in own)
        assertFalse("fit" in own.lowercase(), own)
    }

    @Test
    fun aDatasetsFitIsTheMedianOfItsLinesAndCountsTheUnfitted() {
        // Three Draper lines, two ridden by three athletes, and one OSM line nobody rode.
        stage(draper("draper-1"), draper("draper-2", east = 300.0), draper("draper-3", east = 600.0), osm("osm-1", east = 900.0))
        athletes.take(3).forEachIndexed { i, did ->
            matching(true, did)
            activity("3k$i", did = did, sport = "ride")
            track("3k$i", listOf(listOf(2.0 to -100.0, 2.0 to 1100.0), listOf(304.0 to -100.0, 304.0 to 1100.0)), did)
        }
        runJobs()
        runBlocking { qualityMatcher.quality.computeQuality() }
        assertEquals(DatasetRow(fit = 3, fitted = 2, unfitted = 1), datasetRow("us-ut-draper")?.copy(corrections = emptyList()))
        assertEquals(DatasetRow(fit = null, fitted = 0, unfitted = 1), datasetRow("osm")?.copy(corrections = emptyList()))
    }

    @Test
    fun aPublishedCandidateKeepsItsDatasetAfterRestaging() {
        stage(draper("draper-1"), region = "us-utah", revision = "r1")
        importerSegment("draper-1")
        stage(osm("osm-1"), region = "us-utah", revision = "r2")
        runBlocking { candidates().finish(Did(importer), FinishSegmentCandidates.Input("us-utah", revision = "r2")) }
        assertEquals(
            "us-ut-draper",
            runBlocking {
                db.tx { SegmentDatasets.selectAll().where { SegmentDatasets.candidateId eq "draper-1" }.single()[SegmentDatasets.dataset] }
            },
        )
        runBlocking { qualityMatcher.quality.computeQuality() }
        // The published segment counts toward Draper; the staged OSM candidate toward OSM.
        assertEquals(1, datasetRow("us-ut-draper")?.unfitted)
        assertEquals(1, datasetRow("osm")?.unfitted)
    }

    @Test
    fun correctionsCountAdoptedDifferentValuesOnly() {
        stage(draper("draper-1"), draper("draper-2", east = 300.0), draper("draper-3", east = 600.0), region = "us-utah")
        listOf("draper-1", "draper-2", "draper-3").forEachIndexed { i, rkey ->
            importerSegment(rkey, trail = """{"dog":"leashed"}""", east = i * 300.0)
        }
        adopt("draper-1", TrailAttributes(dog = TrailDog.NO))
        // Riders confirming the importer's value isn't a correction.
        adopt("draper-2", TrailAttributes(dog = TrailDog.LEASHED))
        runBlocking { qualityMatcher.quality.computeQuality() }
        assertEquals(listOf(DetailCorrections(TrailDetail.DOG, imported = 3, corrected = 1)), datasetRow("us-ut-draper")?.corrections)
    }

    @Test
    fun theHourlyPassQueuesTheQualityJobOnceADay() {
        runBlocking { qualityMatcher.quality.queueQualityIfStale() }
        assertTrue(SegmentJobs.QUALITY to SegmentJobs.QUALITY_SUBJECT in jobs())
        runJobs()
        assertFalse(jobs().any { it.first == SegmentJobs.QUALITY })
        // Once a dataset's quality was computed just now, nothing is queued.
        stage(osm("osm-1"))
        runBlocking { qualityMatcher.quality.computeQuality() }
        runBlocking { qualityMatcher.quality.queueQualityIfStale() }
        assertFalse(jobs().any { it.first == SegmentJobs.QUALITY })
    }

    @Test
    fun finishingStoresTheRunsQualityReport() {
        val report =
            SegmentQualityReport(listOf(DatasetQuality("us-ut-draper", features = 180, sparseLines = 0, spikes = 1, missedJunctions = 2)))
        stage(draper("draper-1"), region = "us-utah", revision = "r1")
        val stored = runBlocking {
            candidates().finish(Did(importer), FinishSegmentCandidates.Input("us-utah", revision = "r1", quality = report))
        }
        assertEquals(true, stored.qualityStored)
        assertEquals(report, storedReport("us-utah"))

        // A later run without a report leaves it in place.
        stage(draper("draper-1"), region = "us-utah", revision = "r2")
        val none = runBlocking { candidates().finish(Did(importer), FinishSegmentCandidates.Input("us-utah", revision = "r2")) }
        assertNull(none.qualityStored)
        assertEquals(report, storedReport("us-utah"))

        // One too large isn't stored, and the run still finishes.
        val big =
            report.copy(
                agreement =
                    List(2048) {
                        DatasetAgreement(
                            "a".repeat(64),
                            other = "b".repeat(64),
                            detail = "c".repeat(64),
                            sharedMeters = 1,
                            agreedMeters = 1,
                        )
                    },
            )
        stage(draper("draper-1"), region = "us-utah", revision = "r3")
        val refused = runBlocking {
            candidates().finish(Did(importer), FinishSegmentCandidates.Input("us-utah", revision = "r3", quality = big))
        }
        assertEquals(false, refused.qualityStored)
        assertEquals(report, storedReport("us-utah"))

        // One outside the lexicon's limits isn't stored either.
        val invalid = report.copy(datasets = listOf(report.datasets.single().copy(dataset = "Not An Id")))
        stage(draper("draper-1"), region = "us-utah", revision = "r4")
        val bad = runBlocking {
            candidates().finish(Did(importer), FinishSegmentCandidates.Input("us-utah", revision = "r4", quality = invalid))
        }
        assertEquals(false, bad.qualityStored)
        assertEquals(report, storedReport("us-utah"))
    }

    private fun candidates() = SegmentCandidateViews(db, Did(importer), indexer.segmentJobs)

    private fun storedReport(region: String): SegmentQualityReport? = runBlocking {
        db.tx {
            ImportQuality.selectAll()
                .where { ImportQuality.region eq region }
                .firstOrNull()
                ?.let { AtJson.decodeFromString(SegmentQualityReport.serializer(), it[ImportQuality.report]) }
        }
    }

    private fun draper(id: String, east: Double = 0.0) =
        SegmentCandidate(
            id,
            sport = "ride",
            name = "Trail",
            line = lineOf(listOf(east to 0.0, east to 1000.0)),
            source = SegmentSource.AGENCY,
            license = "CC0-1.0",
            dataset = "us-ut-draper",
        )

    private fun osm(id: String, east: Double = 0.0) =
        SegmentCandidate(
            id,
            sport = "ride",
            name = "Trail",
            line = lineOf(listOf(east to 0.0, east to 1000.0)),
            source = SegmentSource.OSM,
            license = "ODbL-1.0",
            dataset = "osm",
        )

    /** Sets [rkey]'s adopted community value for its detail, as the adoption pass does. */
    private fun adopt(rkey: String, value: TrailAttributes) = runBlocking {
        val column = AtJson.encodeToString(ListSerializer(CommunityValue.serializer()), listOf(CommunityValue(TrailDetail.DOG, value, 3)))
        db.tx { Segments.update({ Segments.uri eq segmentUri(rkey, importer) }) { it[trailCommunity] = column } }
    }

    private data class DatasetRow(val fit: Int?, val fitted: Int, val unfitted: Int, val corrections: List<DetailCorrections> = emptyList())

    private fun datasetRow(dataset: String): DatasetRow? = runBlocking {
        db.tx {
            DatasetQualityRows.selectAll()
                .where { DatasetQualityRows.dataset eq dataset }
                .firstOrNull()
                ?.let {
                    DatasetRow(
                        it[DatasetQualityRows.fitM],
                        it[DatasetQualityRows.fittedLines],
                        it[DatasetQualityRows.unfittedLines],
                        AtJson.decodeFromString(CORRECTIONS, it[DatasetQualityRows.corrections]),
                    )
                }
        }
    }
}
