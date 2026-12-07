package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.RIDE
import io.github.solcott.activitytracker.lexicon.app.TrailDetail
import io.github.solcott.activitytracker.lexicon.app.TrailSource
import io.github.solcott.activitytracker.lexicon.app.of
import java.io.File
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * OSM and agency or mapped-dataset lines lending each other attributes where they follow one tread (segments/trail-attributes, "Shared
 * tread lends attributes across sources", "Each attribute has a source precedence", "Lent attributes name their source").
 */
class SharedTreadTest {
    private val lat = 44.4
    private val lng = -72.9

    /** A longitude [meters] east of the origin. */
    private fun east(meters: Double) = lng + meters / (METERS_PER_DEGREE * cos(Math.toRadians(lat)))

    /** An OSM ride trail of [name] running [meters] north from the origin in 100 m ways, tagged [more]. */
    private fun osmTrail(name: String, meters: Int = 1_200, vararg more: Pair<String, String>): OsmData = osm {
        val nodes = meters / 100
        for (i in 0..nodes) node(i + 1L, north(lat, i * 100.0), lng)
        for (i in 0 until nodes) way(100L + i, i + 1L, i + 2L, tags = path(name, "bicycle" to "yes", *more))
    }

    /** [data]'s ride candidates of one source, before dedup, which keeps the agency's of two duplicates. */
    private fun cut(data: OsmData, agency: Boolean): List<Candidate> {
        val cutter = CandidateCutter(data)
        return TrailBuilder.build(data).filter { (it.rules is AgencyRules) == agency && it.group == RIDE }.flatMap(cutter::cut)
    }

    @Test
    fun anOsmSegmentLearnsDrapersDogRule() {
        val data = osmTrail("Peacemaker") + draper("TC_1", "Peacemaker", northLine(1_200.0, eastM = 5.0))
        val osmCandidates = cut(data, agency = false)
        assertTrue(osmCandidates.isNotEmpty())
        for (candidate in osmCandidates) {
            val trail = candidate.trail
            assertEquals("leashed", trail?.dog, candidate.name)
            assertEquals("Draper City", trail?.operator)
            assertEquals(TrailSource.LOCAL, trail?.sources?.of(TrailDetail.DOG), "credited to the dataset")
            assertEquals(TrailSource.LOCAL, trail?.sources?.of(TrailDetail.OPERATOR))
        }
    }

    @Test
    fun anAgencySegmentLearnsOsmsMtbScale() {
        val data = osmTrail("Peacemaker", 1_200, "mtb:scale" to "2") + draper("TC_1", "Peacemaker", northLine(1_200.0, eastM = 5.0))
        val agency = cut(data, agency = true)
        assertTrue(agency.isNotEmpty())
        for (candidate in agency) {
            assertEquals(2, candidate.trail?.mtbScale, candidate.name)
            assertEquals(TrailSource.OSM, candidate.trail?.sources?.of(TrailDetail.MTB_SCALE))
            assertEquals(TrailSource.LOCAL, candidate.trail?.sources?.of(TrailDetail.DOG), "its own dog rule")
        }
    }

    @Test
    fun theLandManagersDogRuleAndOsmsSurfaceWin() {
        val data =
            osmTrail("Peacemaker", 1_200, "dog" to "yes", "surface" to "gravel") +
                draper("TC_1", "Peacemaker", northLine(1_200.0, eastM = 5.0), dogs = "No")
        val osmCandidate = cut(data, agency = false).first()
        assertEquals("no", osmCandidate.trail?.dog)
        assertEquals(listOf("gravel"), osmCandidate.trail?.surfaces?.map { it.surface })
        assertEquals(TrailSource.OSM, osmCandidate.trail?.sources?.of(TrailDetail.SURFACE))
    }

    @Test
    fun aCrossingLendsNothing() {
        // An east-west Draper line across the middle of the trail: within 15 m of it for 30 m.
        val middle = north(lat, 600.0)
        val crossing = draperFeature("TC_2", "Crossing", listOf(middle to east(-500.0), middle to east(500.0)))
        val data = osmTrail("Peacemaker") + draperData(crossing)
        val osmCandidates = cut(data, agency = false)
        assertTrue(osmCandidates.isNotEmpty())
        for (candidate in osmCandidates) assertNull(candidate.trail?.dog, candidate.name)
        val tread = SharedTread(data)
        val lent = TrailBuilder.build(data).filter { it.rules !is AgencyRules }.flatMap { tread.piecesOf(it).flatten() }
        assertTrue(lent.none { it.lent != null })
    }

    @Test
    fun parallelTrailsApartLendNothing() {
        val data = osmTrail("Singletrack", 500) + draper("TC_3", "Paved Path", northLine(500.0, eastM = 25.0), surface = "Paved")
        val osmCandidates = cut(data, agency = false)
        assertTrue(osmCandidates.isNotEmpty())
        for (candidate in osmCandidates) {
            assertNull(candidate.trail?.dog, candidate.name)
            assertNull(candidate.trail?.surfaces, candidate.name)
        }
    }

    @Test
    fun piecesCoverEachEdgeAndLendAlongTheOverlapOnly() {
        // The Draper line follows only the trail's first 600 m.
        val data = osmTrail("Peacemaker") + draper("TC_1", "Peacemaker", northLine(600.0, eastM = 5.0))
        val trail = TrailBuilder.build(data).first { it.rules !is AgencyRules }
        val pieces = SharedTread(data).piecesOf(trail)
        for (edge in pieces.indices) {
            val length =
                io.github.solcott.activitytracker.location.SegmentGeometry.distanceMeters(trail.points[edge], trail.points[edge + 1])
            assertEquals(length, pieces[edge].sumOf { it.meters }, 1e-6)
        }
        val lent = pieces.flatten().filter { it.lent != null }.sumOf { it.meters }
        // Up to NEAR_M past the line's end, where the trail is still that near it.
        assertTrue(lent in 590.0..600.0 + SharedTread.NEAR_M, "$lent")
    }

    @Test
    fun mergeTakesEachDetailFromItsSource() {
        val osm = WayFacts(surface = "gravel", dog = "yes", mtbScale = 2, seasonal = true, source = TrailSource.OSM)
        val agency =
            WayFacts(
                surface = "dirt",
                dog = "no",
                trailClass = 3,
                difficulty = "difficult",
                operator = "Draper City",
                open = OpenDates("06-01", "09-30"),
                source = TrailSource.LOCAL,
            )
        val merged = SharedTread.merge(osm, agency)
        assertEquals("gravel", merged.surface, "OSM's surface wins")
        assertEquals("no", merged.dog, "the land manager's dog rule wins")
        assertEquals(3, merged.trailClass, "the dataset fills a gap")
        assertEquals("difficult", merged.difficulty, "and its difficulty, which OSM has no tag for")
        assertEquals("Draper City", merged.operator)
        assertEquals(true to null, merged.seasonal to merged.open, "the season taken whole from OSM")
        assertEquals(TrailSource.OSM, merged.sourceOf(TrailDetail.SURFACE))
        assertEquals(TrailSource.LOCAL, merged.sourceOf(TrailDetail.DOG))
        assertEquals(TrailSource.LOCAL, merged.sourceOf(TrailDetail.TRAIL_CLASS))
        assertEquals(TrailSource.LOCAL, merged.sourceOf(TrailDetail.DIFFICULTY))
        assertEquals(TrailSource.OSM, merged.sourceOf(TrailDetail.SEASON))
        assertEquals(merged, SharedTread.merged(agency, osm, ownIsAgency = true), "the same whichever line it is")
        assertEquals(osm, SharedTread.merge(osm, WayFacts.NONE))
    }

    private fun draper(
        key: String,
        name: String,
        points: List<Pair<Double, Double>>,
        dogs: String = "On-Leash",
        surface: String = "Unpaved",
    ) = draperData(draperFeature(key, name, points, dogs, surface))

    /** A line [lengthM] long running north, [eastM] east of the OSM trail. */
    private fun northLine(lengthM: Double, eastM: Double) = (0..12).map { north(lat, it * lengthM / 12) to east(eastM) }

    private companion object {
        const val METERS_PER_DEGREE = 111_195.0
    }
}

/** A Draper City feature at [points] (latitude, longitude), open to bikes and hikers, of the test mapping's fields. */
@Suppress("LongParameterList") // A feature's id, name and line, and the fields tests vary.
internal fun draperFeature(
    key: String,
    name: String,
    points: List<Pair<Double, Double>>,
    dogs: String = "On-Leash",
    surface: String = "Unpaved",
    /** More properties, as JSON members each preceded by a comma. */
    more: String = "",
): String {
    val coordinates = points.joinToString(",") { (lat, lng) -> "[$lng,$lat]" }
    return """{"type":"Feature","properties":{"Name":"$name","Owner":"Draper City","Surface":"$surface","BikesAllowed":"Yes",""" +
        """"HikingAllowed":"Yes","DogsAllowed":"$dogs","EquestriansAllowed":"Yes","ID":"$key"$more},""" +
        """"geometry":{"type":"LineString","coordinates":[$coordinates]}}"""
}

/** [features] read through the test Draper mapping. */
internal fun draperData(vararg features: String): AgencyData {
    val mapping = DatasetMapping.read(File(requireNotNull(SharedTreadTest::class.java.getResource("/datasets/test-draper.json")).toURI()))
    val file = kotlin.io.path.createTempFile("draper", ".geojsonl").toFile()
    file.writeText(features.joinToString("\n", postfix = "\n"))
    return AgencyReader.read(listOf(AgencyDataset(MappedRules(mapping), file)))
}
