package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.location.GeoPoint
import java.io.File
import java.io.StringWriter
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

/**
 * NOAA charted wrecks (sites/site-import). `noaa-wrecks.geojsonl` holds six points trimmed from ENC Direct (December 2026), with their real
 * attributes, and four synthetic ones: an obstruction, a deep wreck, and two near `dive-sites.osm`'s Thistlegorm and Blue Hole.
 */
class NoaaWrecksTest {
    private val names = NameAgreement(GenericWords.WRECKS)

    @Test
    fun readsTheFixturesWreckPointsWithTheirBands() {
        val wrecks = readNoaaWrecks(resource("noaa-wrecks.geojsonl").readLines().asSequence())
        assertEquals(10, wrecks.size)
        assertEquals(
            NoaaWreck(
                159,
                "Golden Devil",
                "Ferro cement tour vessel",
                null,
                3,
                ChartBand.APPROACH,
                GeoPoint(33.40049999999974, -118.04999999999927),
            ),
            wrecks.first(),
        )
        assertEquals(
            setOf(ChartBand.HARBOUR, ChartBand.APPROACH, ChartBand.COASTAL, ChartBand.GENERAL),
            wrecks.map { it.band }.toSet(),
        )
        assertEquals(86, wrecks.single { it.name == "Old Pilings" }.objl)
    }

    @Test
    fun aFeatureWithoutAnObjlOrABandFailsAndOneWithoutAPointIsSkipped() {
        val point = """"geometry":{"type":"Point","coordinates":[-75.0,34.0]}"""
        assertFailsWith<IllegalArgumentException> { readNoaaWrecks(sequenceOf("""{$point,"properties":{"band":"coastal"}}""")) }
        assertFailsWith<IllegalArgumentException> { readNoaaWrecks(sequenceOf("""{$point,"properties":{"OBJL":159,"band":"chart"}}""")) }
        assertEquals(emptyList(), readNoaaWrecks(sequenceOf("""{"geometry":null,"properties":{"OBJL":159,"band":"coastal"}}""")))
    }

    @Test
    fun aWreckIsNamedByItsChartNameOrAVesselInItsNote() {
        assertEquals("Golden Devil", noaaWreckName(wreck(name = "Golden Devil", note = "Ferro cement tour vessel")))
        assertEquals("Scandies Rose", noaaWreckName(wreck(name = "Wreck \"SCANDIES ROSE\"")))
        assertEquals(
            "F/V Bailey Bay",
            noaaWreckName(wreck(note = "The F/V BAILEY BAY was a 33' fiberglass fishing vessel. Fishing gear or debris attached")),
        )
        assertEquals("F/V Pacific Knight", noaaWreckName(wreck(note = "F/V Pacific Knight")))
        assertEquals("F/V Matador", noaaWreckName(wreck(note = "F\\V Matador")))
        assertEquals("F/V Captain K", noaaWreckName(wreck(note = "9.7 meters/32 foot F/V Captain K")))
        assertEquals("USS Monitor II", noaaWreckName(wreck(name = "USS MONITOR II")))
        assertEquals("U-352", noaaWreckName(wreck(name = "U-352")))
    }

    @Test
    fun genericShortAndVessellessNamesGiveNoName() {
        assertNull(noaaWreckName(wreck(note = "Reported 1998")))
        assertNull(noaaWreckName(wreck(note = "Sunken barge")))
        assertNull(noaaWreckName(wreck(note = "49 ft F/V. Reported. In Special Notices section.")))
        assertNull(noaaWreckName(wreck(note = "Debris field reported by a diver in 2004, near the F/V Late Name")), "past the note's start")
        assertNull(noaaWreckName(wreck(name = "Unknown wreck")))
        assertNull(noaaWreckName(wreck(name = "WRECK")))
        assertNull(noaaWreckName(wreck(name = "P/C")))
        assertNull(noaaWreckName(wreck()))
    }

    @Test
    fun obstructionsDryWrecksAndDeepWrecksAreDropped() {
        val wrecks =
            listOf(
                wreck(name = "Old Pilings", objl = 86),
                wreck(name = "Ferry Leschi", waterLevel = 2, at = GeoPoint(60.0, -148.0)),
                wreck(name = "Deep Ship", depth = 72.0, at = GeoPoint(34.6, -75.6)),
                wreck(name = "No Depth", at = GeoPoint(34.7, -75.7)),
                wreck(name = "Drying Hulk", depth = -1.5, waterLevel = 4, at = GeoPoint(34.8, -75.8)),
            )
        assertEquals(listOf("Drying Hulk", "No Depth"), noaaWreckSites(wrecks, NOAA_DEFAULT_MAX_DEPTH_M, names).map { it.name }.sorted())
        assertEquals(
            listOf("Deep Ship", "Drying Hulk", "No Depth"),
            noaaWreckSites(wrecks, maxDepthM = 100, names).map { it.name }.sorted(),
            "a region with a deeper limit",
        )
    }

    @Test
    fun theRadiusFollowsTheChartScaleAndOneWreckGivesOneSite() {
        val coastal = noaaWreckSites(listOf(wreck(name = "Papoose", band = ChartBand.COASTAL)), 60, names).single()
        assertEquals(
            SiteEntry(
                "noaa-3450000_-7550000",
                "Papoose",
                345_000_000,
                -755_000_000,
                300,
                "agency",
                "CC0-1.0",
                SiteKind.DIVE,
                null,
                NOAA_ATTRIBUTION,
            ),
            coastal,
        )
        // The same wreck on a general chart and, 120 m north, on a harbour chart: the harbour chart's point, with its radius.
        val harbour = GeoPoint(34.5 + 120 / 111_320.0, -75.5)
        val twoScales =
            noaaWreckSites(
                listOf(wreck(name = "PAPOOSE", band = ChartBand.GENERAL), wreck(name = "Papoose", band = ChartBand.HARBOUR, at = harbour)),
                60,
                names,
            )
        assertEquals(1, twoScales.size)
        assertEquals(100, twoScales.single().radius)
        assertEquals(harbour.lat, twoScales.single().lat / 1e7, 1e-6)
        assertEquals(
            listOf(500, 100),
            noaaWreckSites(
                    listOf(
                        wreck(name = "Papoose", band = ChartBand.GENERAL),
                        wreck(name = "Aeolus", band = ChartBand.HARBOUR, at = harbour),
                    ),
                    60,
                    names,
                )
                .map { it.radius }
                .sortedDescending(),
            "two wrecks of different names stay two",
        )
        assertEquals(
            listOf(300, 300),
            noaaWreckSites(
                    listOf(wreck(name = "Papoose"), wreck(name = "Papoose", at = GeoPoint(34.6, -75.5))),
                    60,
                    names,
                )
                .map { it.radius },
            "the same name 11 km apart is two wrecks",
        )
    }

    @Test
    fun aWrecksIdFollowsItsPositionNotItsName() {
        val before = noaaWreckSites(listOf(wreck(name = "Papoose")), 60, names).single()
        val renamed = noaaWreckSites(listOf(wreck(name = "Ex-Papoose Tanker", band = ChartBand.APPROACH)), 60, names).single()
        assertEquals(before.id, renamed.id)
        assertTrue(Regex("""[A-Za-z0-9._:~-]{1,512}""").matches(before.id), "a valid record key")
    }

    @Test
    fun osmDiveSitesComeFirstAndANearNameWreckIsReported() {
        val u352 = GeoPoint(34.20, -76.60)
        val osm =
            listOf(
                site("osm-node-1", "U-352 Wreck", u352),
                site("osm-node-2", "Aeolus", GeoPoint(34.30, -76.60)),
                site("osm-node-3", "Atlas", GeoPoint(34.40, -76.60)),
                site("osm-node-4", "Papoose Peak", GeoPoint(34.50, -76.60), SiteKind.SUMMIT),
            )
        val north400 = 400 / 111_320.0
        val wrecks =
            noaaWreckSites(
                listOf(
                    wreck(name = "U-352", at = GeoPoint(u352.lat + north400, u352.lng)),
                    wreck(name = "Papoose", at = GeoPoint(34.30 + north400, -76.60)),
                    wreck(name = "Tanker", at = GeoPoint(34.40 + 30 / 111_320.0, -76.60)),
                    wreck(name = "Papoose Peak", at = GeoPoint(34.50, -76.60)),
                ),
                60,
                names,
            )
        val split = noaaWrecksBesides(wrecks, osm, names)
        assertEquals(listOf("Papoose", "Papoose Peak"), split.kept.map { it.name }.sorted(), "summits are no dive sites")
        assertEquals(1, split.duplicates, "the tanker 30 m from Atlas")
        val review = split.review.single()
        assertEquals("U-352" to "osm-node-1", review.wreck.name to review.osm.id)
        assertEquals(400, review.meters)
        val tsv = StringWriter().also { writeWreckReview(it, split.review) }.toString().lines()
        assertEquals("noaa_id\tnoaa_name\tnoaa_lat\tnoaa_lon\tosm_id\tosm_name\tmeters", tsv[0])
        assertTrue(tsv[1].startsWith("${review.wreck.id}\tU-352\t") && tsv[1].endsWith("\tosm-node-1\tU-352 Wreck\t400"), tsv[1])
    }

    @Test
    fun wreckNamesAgreeWithoutVesselPrefixesAndWreckWords() {
        assertTrue(names.agree("SS Thistlegorm", "THISTLEGORM"))
        assertTrue(names.agree("F/V Bailey Bay", "Bailey Bay Wreck"))
        assertTrue(names.agree("Wreck of the Ferry Leschi", "Ferry Leschi"))
        assertTrue(!names.agree("Papoose", "Aeolus"))
        assertTrue(!names.agree("Wreck", "Shipwreck"), "nothing left to compare")
    }

    @Test
    fun extractSitesAddsTheFixturesWrecksAndWritesTheReview() {
        val dir = createTempDirectory("noaa").toFile()
        val out = File(dir, "test-region-sites.ndjson")
        extractSites(resource("dive-sites.osm.pbf"), "test-region", out, wrecks = resource("noaa-wrecks.geojsonl"))
        val entries = out.readLines().drop(1).map { Json.decodeFromString(SiteEntry.serializer(), it) }
        val noaa = entries.filter { it.id.startsWith("noaa-") }
        // Kept: Golden Devil, Jennifer T, Scandies Rose and the Bailey Bay from its note. Left out: the dry ferry, the unnamed note, the
        // obstruction, the 72 m wreck, the barge 30 m from Blue Hole and THISTLEGORM 400 m from SS Thistlegorm.
        assertEquals(listOf("F/V Bailey Bay", "Golden Devil", "Jennifer T", "Scandies Rose"), noaa.map { it.name }.sorted())
        assertTrue(
            noaa.all { it.kind == SiteKind.DIVE && it.source == "agency" && it.license == "CC0-1.0" && it.attribution == NOAA_ATTRIBUTION },
        )
        assertEquals(
            mapOf("F/V Bailey Bay" to 300, "Golden Devil" to 150),
            noaa.filter { it.name in setOf("F/V Bailey Bay", "Golden Devil") }.associate { it.name to it.radius },
        )
        val review = wreckReviewOf(out)
        assertEquals(File(dir, "test-region-sites-wreck-review.tsv"), review)
        val rows = review.readLines().drop(1)
        assertEquals(1, rows.size)
        assertTrue(rows.single().contains("\tThistlegorm\t") && rows.single().contains("\tosm-node-1\tSS Thistlegorm\t"), rows.single())

        // Without --wrecks, no NOAA site and no review.
        val plain = File(dir, "plain.ndjson")
        extractSites(resource("dive-sites.osm.pbf"), "test-region", plain)
        assertTrue(plain.readLines().none { "noaa-" in it })
        assertTrue(!wreckReviewOf(plain).exists())
    }

    @Test
    fun extractSitesTakesWrecksAndTheirDepthLimit() {
        fun extractSites(vararg args: String) =
            parse(listOf("extract-sites", "region.osm.pbf", "--region", "us-nc", "--out", "s.ndjson", *args))
        val expected = Command.ExtractSites(File("region.osm.pbf"), "us-nc", File("s.ndjson"))
        assertEquals(expected.copy(wrecks = File("w.geojsonl")), extractSites("--wrecks", "w.geojsonl"))
        assertEquals(
            expected.copy(wrecks = File("w.geojsonl"), wrecksMaxDepthM = 100),
            extractSites("--wrecks", "w.geojsonl", "--wrecks-max-depth", "100"),
        )
        assertNull(extractSites("--wrecks-max-depth", "100"), "a depth limit without wrecks")
        assertNull(extractSites("--wrecks", "w.geojsonl", "--wrecks-max-depth", "deep"), "not a number")
        assertNull(extractSites("--wrecks", "w.geojsonl", "--wrecks-max-depth", "0"), "not positive")
    }

    @Suppress("LongParameterList") // A wreck point's attributes, each defaulted so a test names only those it varies.
    private fun wreck(
        name: String? = null,
        note: String? = null,
        objl: Int = 159,
        depth: Double? = null,
        waterLevel: Int? = 3,
        band: ChartBand = ChartBand.COASTAL,
        at: GeoPoint = GeoPoint(34.5, -75.5),
    ) = NoaaWreck(objl, name, note, depth, waterLevel, band, at)

    private fun site(id: String, name: String, at: GeoPoint, kind: String = SiteKind.DIVE) =
        SiteEntry(id, name, (at.lat * 1e7).toInt(), (at.lng * 1e7).toInt(), 150, "osm", "ODbL-1.0", kind)

    private fun resource(name: String) = File(requireNotNull(javaClass.getResource("/$name")).toURI())
}
