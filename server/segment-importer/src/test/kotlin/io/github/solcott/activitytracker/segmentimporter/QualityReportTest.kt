package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.DetailCount
import io.github.solcott.activitytracker.lexicon.app.TrailDetail
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.math.abs
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** An import run's quality report (segments/trail-data-quality): agreement, completeness, freshness and suspect lines per dataset. */
class QualityReportTest {
    private val lat = 40.5
    private val lng = -111.85
    private val mapping =
        DatasetMapping.read(File(requireNotNull(QualityReportTest::class.java.getResource("/datasets/test-draper.json")).toURI()))

    private fun east(meters: Double) = lng + meters / (METERS_PER_DEGREE * cos(Math.toRadians(lat)))

    /** A line running north from [fromM] to [toM], [eastM] east of the origin, with a point every 100 m. */
    private fun northLine(eastM: Double, toM: Double = 1_200.0, fromM: Double = 0.0): List<Pair<Double, Double>> {
        val steps = ((toM - fromM) / 100).toInt()
        return (0..steps).map { north(lat, fromM + it * (toM - fromM) / steps) to east(eastM) }
    }

    /** An OSM ride trail running 1200 m north from the origin in 100 m ways, tagged [more], each way edited at [editedAt]. */
    private fun osmTrail(vararg more: Pair<String, String>, editedAt: (Int) -> Long? = { null }): OsmData = osm {
        for (i in 0..12) node(i + 1L, north(lat, i * 100.0), lng)
        for (i in 0 until 12) way(100L + i, i + 1L, i + 2L, tags = path("Peacemaker", "bicycle" to "yes", *more), editedAt = editedAt(i))
    }

    /** A dataset file of [features] in its own directory, read with [rules], with a layer edit date beside it when given. */
    private fun dataset(rules: AgencyRules, vararg features: String, lastEdit: Long? = null): AgencyDataset {
        val dir = createTempDirectory("quality").toFile()
        val file = File(dir, "${rules.kind}.geojsonl").apply { writeText(features.joinToString("\n", postfix = "\n")) }
        lastEdit?.let { File(dir, "${rules.kind}.meta.json").writeText("""{"lastEditDate":$it}""") }
        return AgencyDataset(rules, file)
    }

    /** The run's report for [osm] and [agency], with candidates cut first as `extract` does. */
    private fun report(osm: OsmData, vararg agency: AgencyDataset) = run {
        val agencyData = agency.toList().takeIf { it.isNotEmpty() }?.let(AgencyReader::read)
        val data = agencyData?.let { osm + it } ?: osm
        val tread = SharedTread(data)
        candidatesOf(data, ClosureFilter(data.agencyLines), tread = tread)
        QualityReport.of(data, agency.toList(), agencyData, tread)
    }

    private val draper = MappedRules(mapping)

    @Test
    fun overlappingLinesReportWhereTheyAgree() {
        val report =
            report(
                osmTrail("dog" to "yes", "surface" to "dirt", "mtb:scale" to "2"),
                dataset(draper, draperFeature("TC_1", "Peacemaker", northLine(5.0))),
            )
        val agreement = report.agreement.orEmpty().associateBy { it.detail }
        val dog = agreement.getValue(TrailDetail.DOG)
        assertEquals("test-draper" to "osm", dog.dataset to dog.other)
        assertTrue(abs(dog.sharedMeters - 1_200) <= 60, "about the shared length: ${dog.sharedMeters}")
        assertEquals(0, dog.agreedMeters, "leashed against yes")
        val surface = agreement.getValue(TrailDetail.SURFACE)
        assertEquals(surface.sharedMeters, surface.agreedMeters, "both dirt")
        assertNull(agreement[TrailDetail.MTB_SCALE], "only OSM gives it")
    }

    @Test
    fun completenessCountsFeaturesGivingEachMappedDetail() {
        val report =
            report(
                OsmData(emptyList(), emptyList(), NodeCoords(LongArray(0))),
                dataset(
                    draper,
                    draperFeature("TC_1", "One", northLine(0.0)),
                    draperFeature("TC_2", "Two", northLine(500.0), surface = ""),
                ),
            )
        val quality = report.datasets.single()
        assertEquals("test-draper", quality.dataset)
        assertEquals(2, quality.features)
        val given = quality.completeness.orEmpty().associate { it.detail to it.given }
        assertEquals(1, given[TrailDetail.SURFACE])
        assertEquals(2, given[TrailDetail.DOG])
        assertEquals(0, given[TrailDetail.DIFFICULTY], "mapped but never given")
        val summary = QualityReport.summary(quality)
        assertTrue(summary.startsWith("Quality test-draper: 2 features; ") && "surface 50%" in summary, summary)
    }

    @Test
    fun freshnessComesFromTheLayerOrTheFeatures() {
        val edited = Instant.parse("2026-10-02T00:00:00Z").toEpochMilliseconds()
        val withLayer = report(osm {}, dataset(draper, draperFeature("TC_1", "One", northLine(0.0)), lastEdit = edited))
        assertEquals(Instant.parse("2026-10-02T00:00:00Z"), withLayer.datasets.single().lastEdited)

        val unknown = report(osm {}, dataset(draper, draperFeature("TC_1", "One", northLine(0.0))))
        assertNull(unknown.datasets.single().lastEdited)
        assertNull(unknown.datasets.single().medianEdited)

        val dated = MappedRules(mapping.copy(editDate = "EditDate"))
        val features =
            listOf("2026-01-01", "2026/03/01 10:00:00", "1772323200000").mapIndexed { i, date ->
                draperFeature("TC_$i", "T$i", northLine(i * 300.0)).replace(""""ID":""", """"EditDate":"$date","ID":""")
            }
        val byFeature = report(osm {}, dataset(dated, *features.toTypedArray()))
        assertEquals(
            Instant.parse("2026-03-01T00:00:00Z").toEpochMilliseconds() / DAY,
            byFeature.datasets.single().medianEdited!!.toEpochMilliseconds() / DAY,
        )

        val day = Instant.parse("2025-06-01T00:00:00Z").toEpochMilliseconds()
        val osmReport = report(osmTrail(editedAt = { i -> day + i * DAY }))
        assertEquals("osm", osmReport.datasets.single().dataset)
        assertEquals(Instant.fromEpochMilliseconds(day + 11 * DAY / 2), osmReport.datasets.single().medianEdited)
    }

    @Test
    fun aSpikeIsCountedOnce() {
        val spiky =
            listOf(
                lat to lng,
                north(lat, 100.0) to lng,
                north(lat, 100.0) to east(15.0),
                north(lat, 100.0) to lng,
                north(lat, 200.0) to lng,
            )
        val report = report(osm {}, dataset(draper, draperFeature("TC_1", "Spike", spiky)))
        assertEquals(1, report.datasets.single().spikes)
        assertEquals(0, report.datasets.single().sparseLines)
    }

    @Test
    fun aSparseLongLineIsCounted() {
        val sparse = listOf(lat to lng, north(lat, 500.0) to lng, north(lat, 1_000.0) to lng)
        assertEquals(1, report(osm {}, dataset(draper, draperFeature("TC_1", "Sparse", sparse))).datasets.single().sparseLines)
    }

    @Test
    fun anEndShortOfAnotherLineIsAMissedJunction() {
        // An OSM way running east-west 1000 m north; the Draper line stops 6 m short of it.
        val osm = osm {
            node(1, north(lat, 1_000.0), east(-300.0))
            node(2, north(lat, 1_000.0), east(300.0))
            way(10, 1, 2, tags = path("Crossing", "bicycle" to "yes"))
        }
        val report = report(osm, dataset(draper, draperFeature("TC_1", "Short", northLine(0.0, toM = 994.0))))
        val byDataset = report.datasets.associateBy { it.dataset }
        assertEquals(1, byDataset.getValue("test-draper").missedJunctions)
        assertEquals(0, byDataset.getValue("osm").missedJunctions)
    }

    @Test
    fun aLineBesideAnotherHasNoMissedJunction() {
        // The same tread mapped twice, 3 m apart: their ends run alongside, they don't head for each other.
        val report = report(osmTrail(), dataset(draper, draperFeature("TC_1", "Peacemaker", northLine(3.0))))
        assertEquals(0, report.datasets.first { it.dataset == "test-draper" }.missedJunctions)
    }

    @Test
    fun theReportListsOsmThenEachDatasetInOrder() {
        val report = report(osmTrail(), dataset(draper, draperFeature("TC_1", "One", northLine(500.0))))
        assertEquals(listOf("osm", "test-draper"), report.datasets.map { it.dataset })
        assertEquals(
            DetailCount(TrailDetail.SURFACE, given = 1),
            report.datasets[1].completeness?.first { it.detail == TrailDetail.SURFACE },
        )
    }

    private companion object {
        const val METERS_PER_DEGREE = 111_195.0
        const val DAY = 86_400_000L
    }
}
