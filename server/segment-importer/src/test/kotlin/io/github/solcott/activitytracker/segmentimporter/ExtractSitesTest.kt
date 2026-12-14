package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.DiveType
import io.github.solcott.activitytracker.lexicon.app.SiteAccess
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.location.GeoPoint
import java.io.File
import java.io.StringWriter
import kotlin.io.path.createTempFile
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.serialization.json.Json

/**
 * The dive-site pass and `extract-sites` (sites/site-import): on [OsmBuilder] data, and end to end on `dive-sites.osm.pbf`. After editing
 * `dive-sites.osm`, rebuild its PBF and review the diff:
 * ```bash
 * cd server/segment-importer/src/test/resources
 * osmium cat dive-sites.osm -o dive-sites.osm.pbf -O --output-header="osmosis_replication_timestamp=2026-10-01T00:00:00Z"
 * ```
 */
class ExtractSitesTest {
    @Test
    fun aNamedWreckNodeIsKeptAtItsPosition() {
        val data = osm { node(1, 27.8136, 33.9214, scuba("SS Thistlegorm", "historic" to "wreck")) }
        val entry = entryOf(data.diveSites().single())
        assertEquals(SiteEntry("osm-node-1", "SS Thistlegorm", 278_136_000, 339_214_000, DiveSiteRadius.WRECK_M, "osm", "ODbL-1.0"), entry)
    }

    @Test
    fun shopsAmenitiesClubsBuildingsAndUnnamedFeaturesGiveNoSite() {
        val data = osm {
            node(1, 27.0, 33.0, scuba("Red Sea Divers", "shop" to "scuba_diving"))
            node(2, 27.0, 33.0, scuba("Dive Centre", "amenity" to "dive_centre"))
            node(3, 27.0, 33.0, scuba("Sub Aqua Club", "club" to "sport"))
            node(4, 27.0, 33.0, scuba("Club House", "building" to "yes"))
            node(5, 27.0, 33.0, mapOf("sport" to "scuba_diving"))
            node(6, 27.0, 33.0, mapOf("name" to "A Reef", "natural" to "reef"))
            node(7, 27.0, 33.0, scuba("  "))
        }
        assertEquals(emptyList(), data.diveSites())
    }

    @Test
    fun facilitiesNamedAsSuchOrTaggedHealthcareGiveNoSite() {
        val data = osm {
            node(1, 28.5723, 34.5376, mapOf("name" to "Free diving platform", "sport" to "free_diving"))
            node(2, 27.0, 33.0, scuba("Dive Center"))
            node(3, 27.0, 33.0, scuba("Diving Centre"))
            node(4, 27.0, 33.0, mapOf("name" to "Only One Apnea Center", "sport" to "free_diving"))
            node(5, 27.0, 33.0, scuba("Confined Water Training Area", "area" to "yes"))
            node(6, 27.0, 33.0, scuba("DECO International", "healthcare" to "hyperbaric_chamber"))
            node(7, 27.0, 33.0, scuba("Red Sea Dive School"))
            node(8, 28.5723, 34.5373, scuba("Blue Hole"))
            node(9, 23.6186, 36.2037, scuba("Zabargad Jetty"))
            node(10, 24.2571, 35.4065, scuba("Hausriff Zabargad Beach Resort", "natural" to "reef"))
            node(11, 27.0, 33.0, scuba("Centreville Reef"))
        }
        assertEquals(
            listOf("Blue Hole", "Zabargad Jetty", "Hausriff Zabargad Beach Resort", "Centreville Reef"),
            data.diveSites().map { it.name },
            "jetties and resort house reefs are dived, and only whole words name a facility",
        )
    }

    @Test
    fun aSiteIsSizedByItsOutlineElseByWhatItIs() {
        val data = osm {
            node(1, 27.0, 33.0, scuba("Wreck", "historic" to "wreck"))
            node(2, 27.0, 33.1, scuba("Seamark Wreck", "seamark:type" to "wreck"))
            node(3, 27.0, 33.2, scuba("Reef", "natural" to "reef"))
            node(4, 27.0, 33.3, scuba("Wall", "scuba_diving:type" to "wall"))
            node(5, 27.0, 33.4, scuba("Wreck On A Reef", "historic" to "wreck", "natural" to "reef"))
            node(6, 27.0, 33.5, scuba("Pinnacle"))
            // A reef outline 0.004 degrees of latitude across, about 445 m: its edges are 222 m from its centre.
            node(10, 27.000, 34.0)
            node(11, 27.004, 34.0)
            way(100, 10, 11, tags = scuba("Long Reef", "natural" to "reef"))
            // An outline far too small to dive within, and one far too big.
            node(20, 27.0, 35.0)
            node(21, 27.0001, 35.0)
            way(200, 20, 21, tags = scuba("Coral Head"))
            node(30, 27.0, 36.0)
            node(31, 27.1, 36.0)
            way(300, 30, 31, tags = scuba("Whole Bay"))
        }
        val radii = data.diveSites().associate { it.name to it.radius }
        assertEquals(
            mapOf(
                "Wreck" to 100,
                "Seamark Wreck" to 100,
                "Reef" to 200,
                "Wall" to 200,
                "Wreck On A Reef" to 100,
                "Pinnacle" to OSM_SITE_RADIUS_M,
                "Long Reef" to 272,
                "Coral Head" to DiveSiteRadius.MIN_OUTLINE_M,
                "Whole Bay" to DiveSiteRadius.MAX_M,
            ),
            radii,
        )
    }

    @Test
    fun aSpringTaggedForDivingIsASiteWithoutTheSportTag() {
        val data = osm { node(1, 29.83, -82.68, mapOf("name" to "Blue Grotto", "natural" to "spring", "scuba_diving:type" to "cavern")) }
        val site = data.diveSites().single()
        assertEquals("Blue Grotto", site.name)
        assertEquals(DiveType.CAVERN, entryOf(site).diveType)
        assertEquals("osm", entryOf(site).source)
        assertEquals("ODbL-1.0", entryOf(site).license)
    }

    @Test
    fun aDryCaveSpringOrSinkholeGivesNoSite() {
        val data = osm {
            node(1, 29.0, -82.0, mapOf("name" to "Dry Cave", "natural" to "cave_entrance"))
            node(2, 29.0, -82.1, mapOf("name" to "Swimming Spring", "natural" to "spring", "leisure" to "swimming_area"))
            node(3, 29.0, -82.2, mapOf("name" to "Sinkhole", "natural" to "sinkhole", "cave" to "yes"))
            node(4, 29.0, -82.3, mapOf("natural" to "spring", "scuba_diving:type" to "cave"))
            node(
                5,
                29.0,
                -82.4,
                mapOf("name" to "Spring Dive Shop", "natural" to "spring", "sport" to "scuba_diving", "shop" to "scuba_diving"),
            )
        }
        assertEquals(emptyList(), data.diveSites())
    }

    @Test
    fun aDivingCaveEntranceWithoutATypeTagIsACave() {
        val data = osm { node(1, 29.83, -82.69, mapOf("name" to "Devil's Eye", "natural" to "cave_entrance", "sport" to "scuba_diving")) }
        val site = data.diveSites().single()
        assertEquals(DiveType.CAVE, site.diveType)
        assertEquals(DiveSiteRadius.CAVE_M, site.radius)
    }

    @Test
    fun overheadTypesFollowTheFirstRuleThatApplies() {
        val data = osm {
            node(1, 29.0, -82.0, mapOf("name" to "Cavern Entrance", "natural" to "cave_entrance", "scuba_diving:type" to "cavern"))
            node(2, 29.0, -82.1, mapOf("name" to "Open Basin", "natural" to "spring", "sport" to "scuba_diving"))
            node(3, 29.0, -82.2, mapOf("name" to "Cave Spring", "natural" to "spring", "cave" to "yes", "scuba_diving:maxdepth" to "30"))
            node(4, 29.0, -82.3, mapOf("name" to "Diving Sinkhole", "natural" to "sinkhole", "sport" to "free_diving"))
            node(5, 29.0, -82.4, scuba("Cave Reef", "scuba_diving:type" to "cave"))
        }
        val types = data.diveSites().associate { it.name to it.diveType }
        assertEquals(
            mapOf(
                "Cavern Entrance" to DiveType.CAVERN,
                "Open Basin" to null,
                "Cave Spring" to DiveType.CAVE,
                "Diving Sinkhole" to null,
                "Cave Reef" to DiveType.CAVE,
            ),
            types,
        )
        val radii = data.diveSites().associate { it.name to it.radius }
        assertEquals(DiveSiteRadius.CAVE_M, radii["Cavern Entrance"])
        assertEquals(OSM_SITE_RADIUS_M, radii["Open Basin"])
    }

    @Test
    fun aPaidSpringParkCarriesItsAccess() {
        val data = osm {
            node(
                1,
                29.83,
                -82.70,
                mapOf(
                    "name" to "Ginnie Springs",
                    "natural" to "spring",
                    "sport" to "scuba_diving",
                    "fee" to "yes",
                    "access" to "customers",
                    "operator" to " Ginnie Springs Outdoors ",
                ),
            )
        }
        assertEquals(SiteAccess(fee = true, permit = true, operator = "Ginnie Springs Outdoors"), entryOf(data.diveSites().single()).access)
    }

    @Test
    fun accessReadsEachTagAlone() {
        assertNull(SiteAccessTags.of(mapOf("name" to "Plain")), "no access tags give no access")
        assertEquals(SiteAccess(fee = true), SiteAccessTags.of(mapOf("fee" to "USD 15")))
        assertNull(SiteAccessTags.of(mapOf("fee" to "no", "access" to "yes")))
        assertNull(SiteAccessTags.of(mapOf("fee" to "0")), "a zero fee is free")
        assertNull(SiteAccessTags.of(mapOf("fee" to "0.00 USD")), "a zero amount is free")
        assertEquals(SiteAccess(fee = true), SiteAccessTags.of(mapOf("fee" to "2,50 EUR")))
        assertEquals(SiteAccess(permit = true), SiteAccessTags.of(mapOf("access" to "permit")))
        assertEquals(SiteAccess(permit = true), SiteAccessTags.of(mapOf("access" to "private")))
        assertEquals(SiteAccess(operator = "Vortex Spring Resort"), SiteAccessTags.of(mapOf("operator" to "Vortex Spring Resort")))
        assertNull(SiteAccessTags.of(mapOf("operator" to "x".repeat(101))), "an over-long operator is dropped")
        assertEquals(SiteAccess(fee = true), SiteAccessTags.of(mapOf("fee" to "yes", "operator" to "x".repeat(101))))
    }

    @Test
    fun freeDivingAndSportListsCount() {
        val data = osm {
            node(1, 27.0, 33.0, mapOf("name" to "Apnea Point", "sport" to "free_diving"))
            node(2, 27.0, 33.0, mapOf("name" to "Shared Reef", "sport" to "swimming; scuba_diving"))
        }
        assertEquals(listOf("Apnea Point", "Shared Reef"), data.diveSites().map { it.name })
    }

    @Test
    fun aWayGivesItsCentroid() {
        val data = osm {
            node(10, 28.570, 34.530)
            node(11, 28.570, 34.532)
            node(12, 28.572, 34.532)
            node(13, 28.572, 34.530)
            way(100, 10, 11, 12, 13, 10, tags = scuba("Blue Hole"))
        }
        val entry = entryOf(data.diveSites().single())
        assertEquals("osm-way-100", entry.id)
        assertEquals(285_710_000, entry.lat, "the closing node counts once")
        assertEquals(345_310_000, entry.lon)
    }

    @Test
    fun aRelationGivesItsMemberWaysCentroid() {
        val data = osm {
            node(20, 23.600, -75.900)
            node(21, 23.600, -75.898)
            node(22, 23.602, -75.898)
            node(23, 23.602, -75.900)
            way(200, 20, 21, 22, 23, 20, tags = emptyMap())
            relation(300, 200, tags = mapOf("name" to "Dean's Blue Hole", "sport" to "free_diving", "type" to "multipolygon"))
        }
        val entry = entryOf(data.diveSites().single())
        assertEquals("osm-relation-300", entry.id)
        assertEquals(236_010_000, entry.lat)
        assertEquals(-758_990_000, entry.lon)
    }

    @Test
    fun aReExtractKeepsTheIds() {
        val before = osm {
            node(1, 27.8136, 33.9214, scuba("SS Thistlegorm"))
            node(10, 28.570, 34.530)
            node(11, 28.572, 34.532)
            way(100, 10, 11, tags = scuba("Blue Hole"))
        }
        // A newer extract: the wreck renamed and nudged, the way's nodes moved, and a new site mapped.
        val after = osm {
            node(1, 27.8137, 33.9215, scuba("Thistlegorm Wreck"))
            node(2, 27.0, 33.0, scuba("New Reef"))
            node(10, 28.571, 34.531)
            node(11, 28.573, 34.533)
            way(100, 10, 11, tags = scuba("Blue Hole"))
        }
        val ids = before.diveSites().map { entryOf(it).id }
        assertEquals(listOf("osm-node-1", "osm-way-100"), ids)
        assertEquals(listOf("osm-node-1", "osm-node-2", "osm-way-100"), after.diveSites().map { entryOf(it).id })
    }

    @Test
    fun idsAreRecordKeys() {
        val rkey = Regex("[A-Za-z0-9._:~-]{1,512}")
        for (type in OsmMember.Type.entries) assertTrue(rkey.matches(siteIdOf(type, Long.MAX_VALUE)), siteIdOf(type, Long.MAX_VALUE))
    }

    @Test
    fun theSitesFileHasAVersionedHeader() {
        val out = StringWriter()
        writeSites(out, "eg-red-sea", Instant.parse("2026-10-01T00:00:00Z"), emptyList())
        assertEquals(
            """{"region":"eg-red-sea","extractTimestamp":"2026-10-01T00:00:00Z","sitesVersion":$SITES_VERSION}""",
            out.toString().trim(),
        )
    }

    @Test
    fun extractsTheFixturesSites() {
        val out = createTempFile("sites", ".ndjson").toFile()
        extractSites(resource("dive-sites.osm.pbf"), "test-region", out)
        val lines = out.readLines()
        assertEquals(
            SitesHeader("test-region", Instant.parse("2026-10-01T00:00:00Z"), SITES_VERSION),
            Json.decodeFromString(SitesHeader.serializer(), lines.first()),
        )
        val all = lines.drop(1).map { Json.decodeFromString(SiteEntry.serializer(), it) }
        val entries = all.filter { it.kind == SiteKind.DIVE }
        assertEquals(listOf("osm-node-1", "osm-way-100", "osm-relation-300"), entries.map { it.id })
        // A peak, and of two saddles only the one a path crosses (sites/site-import).
        assertEquals(
            listOf(
                SiteEntry("osm-node-40", "Mount Timpanogos", 403_909_000, -1_116_460_000, 30, "osm", "ODbL-1.0", SiteKind.SUMMIT, 3582),
                SiteEntry("osm-node-41", "Timpanogos Saddle", 404_000_000, -1_116_500_000, 30, "osm", "ODbL-1.0", SiteKind.PASS),
            ),
            all.filter { it.kind != SiteKind.DIVE },
        )
        assertEquals(listOf("SS Thistlegorm", "Blue Hole", "Dean's Blue Hole"), entries.map { it.name })
        assertEquals(
            SiteEntry("osm-node-1", "SS Thistlegorm", 278_136_000, 339_214_000, DiveSiteRadius.WRECK_M, "osm", "ODbL-1.0"),
            entries[0],
        )
        assertEquals(285_710_000 to 345_310_000, entries[1].lat to entries[1].lon)
        assertEquals(198, entries[1].radius, "the outline's farthest corner, 148 m out, plus the slack")
        val relation = entries[2]
        assertTrue(abs(relation.lat - 236_006_667) <= 1 && abs(relation.lon - -758_990_000) <= 1, "$relation")
    }

    @Test
    fun extractSitesTakesAnExtractRegionAndOut() {
        fun extractSites(vararg args: String) = parse(listOf("extract-sites", *args))
        val expected = Command.ExtractSites(File("region.osm.pbf"), "eg-red-sea", File("sites.ndjson"))
        assertEquals(expected, extractSites("region.osm.pbf", "--region", "eg-red-sea", "--out", "sites.ndjson"))
        assertEquals(
            expected.copy(gnis = File("DomesticNames_UT.txt")),
            extractSites("region.osm.pbf", "--region", "eg-red-sea", "--out", "sites.ndjson", "--gnis", "DomesticNames_UT.txt"),
        )
        assertEquals(expected, extractSites("region.osm.pbf", "--out", "sites.ndjson", "--region", "eg-red-sea"))
        assertNull(extractSites("--region", "eg-red-sea", "--out", "sites.ndjson"), "no extract")
        assertNull(extractSites("region.osm.pbf", "--region", "eg-red-sea"), "no out")
        assertNull(extractSites("region.osm.pbf", "--region", "Red Sea", "--out", "sites.ndjson"), "bad region")
        assertNull(extractSites("region.osm.pbf", "--region", "eg-red-sea", "--out", "sites.ndjson", "--lang", "en"), "unknown option")
        assertNull(extractSites("region.osm.pbf", "--region", "eg-red-sea", "--region", "eg-sinai", "--out", "s.ndjson"), "two regions")
    }

    @Test
    fun namedPeaksAndPassesAreKeptWithTheirElevation() {
        val data = osm {
            node(1, 40.39, -111.646, mapOf("natural" to "peak", "name" to "Mount Timpanogos", "ele" to "3582.4"))
            node(2, 40.0, -111.0, mapOf("natural" to "peak"))
            node(3, 40.0, -111.0, mapOf("natural" to "volcano", "name" to "Feet Peak", "ele" to "11749 ft"))
            node(4, 40.6, -111.5, mapOf("mountain_pass" to "yes", "name" to "Guardsman Pass", "ele" to "2967"))
            node(5, 40.5, -111.5, mapOf("natural" to "saddle", "name" to "Trail Saddle"))
            node(6, 40.4, -111.5, mapOf("natural" to "saddle", "name" to "Lonely Saddle"))
            node(7, 40.5, -111.4)
            way(10, 7, 5, tags = path("Ridge Trail"))
        }
        assertEquals(emptyList(), data.diveSites(), "peaks are no dive sites")
        assertEquals(
            listOf(
                OsmPeak(1, "Mount Timpanogos", SiteKind.SUMMIT, GeoPoint(40.39, -111.646), 3582),
                OsmPeak(3, "Feet Peak", SiteKind.SUMMIT, GeoPoint(40.0, -111.0), null),
                OsmPeak(4, "Guardsman Pass", SiteKind.PASS, GeoPoint(40.6, -111.5), 2967),
                OsmPeak(5, "Trail Saddle", SiteKind.PASS, GeoPoint(40.5, -111.5), null),
            ),
            data.peaks(),
        )
    }

    @Test
    fun gnisSummitsFillInWhatOsmLacksUnderStableIds() {
        val header = "feature_id|feature_name|feature_class|state_name|prim_lat_dec|prim_long_dec"
        val file =
            sequenceOf(
                "\uFEFF$header",
                "1437404|Mount Nebo|Summit|Utah|39.8216|-111.7604",
                "1445000|Timp Twin|Summit|Utah|40.3912|-111.6460",
                "1446000|Bear Creek|Stream|Utah|40.0|-111.0",
                "1447000|Lost Peak|Summit|Utah|0|0",
            )
        val gnis = readGnisSummits(file)
        assertEquals(listOf("gnis-1437404", "gnis-1445000"), gnis.map { it.id })
        assertEquals(
            SiteEntry(
                "gnis-1437404",
                "Mount Nebo",
                398_216_000,
                -1_117_604_000,
                30,
                "agency",
                "CC0-1.0",
                SiteKind.SUMMIT,
                null,
                GNIS_ATTRIBUTION,
            ),
            gnis.first(),
        )
        val osm = listOf(SiteEntry("osm-node-1", "Mount Timpanogos", 403_909_000, -1_116_460_000, 30, "osm", "ODbL-1.0", SiteKind.SUMMIT))
        // Timp Twin is 33 m from the OSM peak; Mount Nebo is 60 km away.
        assertEquals(listOf("gnis-1437404"), gnisSummitsBesides(gnis, osm).map { it.id })
        // A newer file with the rows reordered and renamed keeps the ids.
        val newer =
            readGnisSummits(
                sequenceOf(
                    header,
                    "1445000|Timpanogos Twin|Summit|Utah|40.3912|-111.6460",
                    "1437404|Mount Nebo|Summit|Utah|39.8216|-111.7604",
                ),
            )
        assertEquals(setOf("gnis-1437404", "gnis-1445000"), newer.map { it.id }.toSet())
    }

    @Test
    fun anElementOfTwoKindsKeepsItsKeyForTheFirstAndSuffixesTheOther() {
        val data = osm {
            node(1, 40.39, -111.646, mapOf("natural" to "peak", "name" to "Castle Rock", "climbing" to "crag"))
            node(2, 27.0, 33.0, scuba("Blue Lagoon", "natural" to "beach", "sport" to "scuba_diving;surfing"))
        }
        val sites =
            data.diveSites().map(::entryOf) + data.peaks().map(::entryOf) + data.crags().map(::entryOf) + data.waterSpots().map(::entryOf)
        assertEquals(
            listOf(
                "osm-node-2" to SiteKind.DIVE,
                "osm-node-1" to SiteKind.SUMMIT,
                "osm-node-1-crag" to SiteKind.CRAG,
                "osm-node-2-surf" to SiteKind.SURF,
            ),
            withDistinctIds(sites).map { it.id to it.kind },
        )
    }

    private fun scuba(name: String, vararg more: Pair<String, String>): Map<String, String> =
        mapOf("name" to name, "sport" to "scuba_diving", *more)

    private fun resource(name: String) = File(requireNotNull(javaClass.getResource("/$name")).toURI())
}
