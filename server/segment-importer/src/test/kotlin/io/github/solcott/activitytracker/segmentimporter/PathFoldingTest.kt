package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.OfficialText
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.location.PathOverlap
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * An agency trail OSM maps under an agreeing name, and its candidates' sections (segments/path-import, "An agency trail OSM maps under an
 * agreeing name gives one path" and "An absorbed agency trail's candidates join its section").
 */
class PathFoldingTest {
    private val lat = 40.5
    private val lng = -111.85

    private fun east(meters: Double) = lng + meters / (111_320.0 * cos(Math.toRadians(lat)))

    /** An OSM ride trail of [name] from [fromM] to [toM] north of the origin, in 100 m ways from node [first]. */
    private fun OsmBuilder.trail(name: String, first: Long, fromM: Int, toM: Int) {
        val steps = (toM - fromM) / 100
        for (i in 0..steps) node(first + i, north(lat, fromM + i * 100.0), lng)
        for (i in 0 until steps) way(first * 10 + i, first + i, first + i + 1, tags = path(name, "bicycle" to "yes"))
    }

    /**
     * Draper's [name] 5 m east of the OSM line from [fromM] for [alongM], then leaving it: across to [awayM] east over the next [turnM]
     * north, then north there for [offM].
     */
    @Suppress("LongParameterList") // The feature, and how it runs beside the OSM line and leaves it.
    private fun draper(
        key: String,
        name: String,
        fromM: Double,
        alongM: Double,
        offM: Double,
        awayM: Double = 300.0,
        turnM: Double = 100.0,
    ): String {
        val along = (0..(alongM / 50).toInt()).map { north(lat, fromM + it * 50.0) to east(5.0) }
        val end = fromM + alongM
        val off = (0..(offM / 50).toInt()).map { north(lat, end + turnM + it * 50.0) to east(awayM) }
        return draperFeature(key, name, along + off)
    }

    private fun trails(data: OsmData) =
        pathsOf(data, candidates = candidatesOf(data, ClosureFilter(data.agencyLines))).filter { it.kind == PathKind.TRAIL }

    @Test
    fun theSameTrailUnderTheSameNameIsOnePath() {
        val data =
            osm { trail("Spring Hollow Trail", 100, 0, 2_000) } + draperData(draper("TC_1", "Spring Hollow Trail", 0.0, 1_600.0, 300.0))
        val paths = trails(data)
        assertEquals(listOf("osm"), paths.map { it.source }, "Draper's path folds into OSM's at about 70%")
        assertEquals(listOf("ride", "run", "hike"), paths.single().sports)
    }

    @Test
    fun aNameFoldPassesOnMediaAsAnyFoldDoes() {
        val feature =
            draper("TC_8", "Spring Hollow Trail", 0.0, 1_600.0, 300.0)
                .replace(
                    """"ID":"TC_8"""",
                    """"ID":"TC_8","Description":"Up the hollow."""",
                )
        val draper = draperData(feature)
        val data = osm { trail("Spring Hollow Trail", 100, 0, 2_000) } + draper
        val kept = pathsOf(data, media = draper.media).single { it.kind == PathKind.TRAIL }
        assertEquals("osm", kept.source)
        assertEquals("Up the hollow.", kept.description?.text)
    }

    @Test
    fun aLongerNameAgrees() {
        val data = osm { trail("Rattle Off DH Trail", 100, 0, 2_000) } + draperData(draper("TC_2", "Rattle Off", 0.0, 1_600.0, 300.0))
        assertEquals(listOf("Rattle Off DH Trail"), trails(data).map { it.name })
    }

    @Test
    fun anotherNameNeedsNinetyPercent() {
        val data =
            osm { trail("Bonneville Shoreline Trail", 100, 0, 2_000) } + draperData(draper("TC_3", "Oak Hollow Trail", 0.0, 1_600.0, 300.0))
        assertEquals(setOf("osm", "agency"), trails(data).map { it.source }.toSet())
    }

    @Test
    fun aShortSpurStaysApart() {
        val data =
            osm { trail("Red Rock Trail", 100, 0, 2_000) } +
                draperData(draper("TC_4", "Red Rock Access Path", 500.0, 100.0, 0.0, awayM = 60.0, turnM = 30.0))
        assertEquals(setOf("osm", "agency"), trails(data).map { it.source }.toSet(), "only about 100 m follows")
    }

    @Test
    fun aParallelTrailStaysApart() {
        val data =
            osm { trail("Creek View Trail", 100, 0, 2_000) } + draperData(draper("TC_5", "Creek View Foot Path", 0.0, 600.0, 1_000.0))
        assertEquals(setOf("osm", "agency"), trails(data).map { it.source }.toSet(), "under 60% follows")
    }

    @Test
    fun limelightJoinsRushsSection() {
        val data =
            osm {
                trail("Rush Trail - 2112", 100, 0, 1_000)
                trail("Rush Trail - Limelight", 110, 1_000, 2_500)
            } + draperData(draper("TC_6", "Limelight Trail", 1_000.0, 1_200.0, 200.0))
        val candidates = candidatesOf(data, ClosureFilter(data.agencyLines))
        val paths = pathsOf(data, candidates = candidates).filter { it.kind == PathKind.TRAIL }
        val rush = paths.singleOrNull() ?: error(paths.map { "${it.name} ${it.source} ${it.lengthMeters} ${it.sections}" }.toString())
        assertEquals("Rush Trail", rush.name, "no Limelight Trail path of its own")
        val limelight = rush.sections.orEmpty().single { it.name == "Limelight" }
        val draperIds = candidates.filter { it.source == "agency" && it.name.startsWith("Limelight") }.map { it.id }
        assertTrue(draperIds.isNotEmpty())
        assertTrue(limelight.segments.containsAll(draperIds), "${limelight.segments} holds $draperIds")
        assertTrue(candidates.any { it.source == "osm" && it.id in limelight.segments }, "beside OSM's own")
    }

    @Test
    fun aSectionsMediaGoToItsSection() {
        val feature =
            draper("TC_9", "Limelight Trail", 1_000.0, 1_200.0, 200.0)
                .replace(
                    """"ID":"TC_9"""",
                    """"ID":"TC_9","Description":"A downhill only trail.",""" +
                        """"Photo":"https://gis.example/Photos/Limelight Trail.jpg"""",
                )
        val draper = draperData(feature)
        val data =
            osm {
                trail("Rush Trail - 2112", 100, 0, 1_000)
                trail("Rush Trail - Limelight", 110, 1_000, 2_500)
            } + draper
        val candidates = candidatesOf(data, ClosureFilter(data.agencyLines))
        val rush = pathsOf(data, candidates = candidates, media = draper.media).single { it.kind == PathKind.TRAIL }
        assertEquals("Rush Trail", rush.name)
        assertNull(rush.description, "Limelight's description describes only its section")
        assertNull(rush.photo)
        val limelight = rush.sections.orEmpty().single { it.name == "Limelight" }
        assertEquals(
            OfficialText("A downhill only trail.", attribution = "Draper City GIS Division", license = "CC-BY-4.0"),
            limelight.description,
        )
        assertNull(limelight.photo, "a paths file's section holds its photo's source apart")
        assertEquals(
            mapOf("Limelight" to PhotoSource("https://gis.example/Photos/Limelight%20Trail.jpg", "Draper City GIS Division", "CC-BY-4.0")),
            rush.sectionPhotos,
        )
        assertTrue(rush.sections.orEmpty().filter { it.name != "Limelight" }.all { it.description == null })
    }

    @Test
    fun anotherNamesMediaGoNowhere() {
        val feature =
            draper("TC_10", "Oak Hollow Trail", 0.0, 1_900.0, 0.0, awayM = 5.0, turnM = 50.0)
                .replace(""""ID":"TC_10"""", """"ID":"TC_10","Description":"Through the oaks."""")
        val draper = draperData(feature)
        val data = osm { trail("Bonneville Shoreline Trail", 100, 0, 2_000) } + draper
        val paths = pathsOf(data, media = draper.media).filter { it.kind == PathKind.TRAIL }
        assertEquals(listOf("osm"), paths.map { it.source }, "folded by geometry")
        assertNull(paths.single().description)
        assertTrue(paths.single().sections.orEmpty().none { it.description != null })
    }

    @Test
    fun rushIntoRushStaysOutsideSections() {
        val data =
            osm {
                trail("Rush Trail - 2112", 100, 0, 2_000)
                trail("Rush Trail - Limelight", 130, 2_000, 3_500)
            } + draperData(draper("TC_7", "Rush Trail", 0.0, 1_600.0, 300.0))
        val candidates = candidatesOf(data, ClosureFilter(data.agencyLines))
        val all = pathsOf(data, candidates = candidates).filter { it.kind == PathKind.TRAIL }
        val rush = all.singleOrNull() ?: error(all.map { "${it.name} ${it.source} ${it.lengthMeters} ${it.sections}" }.toString())
        val draperIds = candidates.filter { it.source == "agency" }.map { it.id }.toSet()
        assertTrue(draperIds.isNotEmpty())
        assertTrue(rush.sections.orEmpty().none { section -> section.segments.any { it in draperIds } }, "${rush.sections}")
        assertTrue(rush.segments.orEmpty().containsAll(draperIds), "listed outside sections: ${rush.segments} holds $draperIds")
    }

    @Test
    fun aNameFoldListsOnlyTheCandidatesOnThePathsLine() {
        // Draper's Ogden River Pkwy runs beside the OSM trail for 2 km, and a second piece of it, about 220 m on, runs 700 m apart from it
        // along another OSM trail: one agency path, folded by name with about 74% followed, whose second piece stays the other trail's.
        val along = (0..40).map { north(lat, it * 50.0) to east(5.0) }
        val off = (0..14).map { north(lat, 2_100.0 + it * 50.0) to east(200.0) }
        val data =
            osm {
                trail("Ogden River Parkway", 100, 0, 2_000)
                for (i in 0..7) node(900L + i, north(lat, 2_100.0 + i * 100.0), east(205.0))
                for (i in 0 until 7) way(9_000L + i, 900L + i, 901L + i, tags = path("Riverside Spur", "bicycle" to "yes"))
            } + draperData(draperFeature("TC_1", "Ogden River Parkway", along), draperFeature("TC_2", "Ogden River Parkway", off))
        val candidates = candidatesOf(data, ClosureFilter(data.agencyLines))
        val path = trails(data).single { it.name == "Ogden River Parkway" }
        val pieces = path.lines.mapNotNull(SegmentGeometry::decodePolyline)
        val draper = candidates.filter { it.source == "agency" }
        val (on, away) = draper.partition { PathOverlap.liesOn(it.points, pieces) }
        assertTrue(on.isNotEmpty() && away.isNotEmpty(), "Draper has candidates on the path and off it: ${draper.map { it.name }}")
        val listed = path.segments.orEmpty() + path.sections.orEmpty().flatMap { it.segments }
        assertTrue(listed.containsAll(on.map { it.id }), "lists ${on.map { it.name }}: $listed")
        assertTrue(listed.none { id -> away.any { it.id == id } }, "leaves out ${away.map { it.name }}: $listed")
    }

    @Test
    fun aNameFoldListsTheCandidatesOnItsGainedStretch() {
        // As above with no other trail along the second piece: the OSM path gains it, credited to Draper, and lists its candidates.
        val along = (0..40).map { north(lat, it * 50.0) to east(5.0) }
        val off = (0..14).map { north(lat, 2_100.0 + it * 50.0) to east(200.0) }
        val data =
            osm { trail("Ogden River Parkway", 100, 0, 2_000) } +
                draperData(draperFeature("TC_1", "Ogden River Parkway", along), draperFeature("TC_2", "Ogden River Parkway", off))
        val candidates = candidatesOf(data, ClosureFilter(data.agencyLines))
        val path = trails(data).single()
        assertEquals("osm", path.source)
        assertEquals(listOf("agency"), path.credits?.map { it.source }, "the stretch is credited to Draper")
        val listed = path.segments.orEmpty() + path.sections.orEmpty().flatMap { it.segments }
        val draper = candidates.filter { it.source == "agency" }
        assertTrue(listed.containsAll(draper.map { it.id }), "lists all of ${draper.map { it.name }}: $listed")
    }

    @Test
    fun tooManyMembersKeepTheFirstThousand() {
        val path = PathEntry("rush", PathKind.TRAIL, "Rush Trail", emptyList(), 0, "osm", "ODbL-1.0", segments = listOf("a"))
        val absorbed = (1..1_200).map { "c" + it.toString().padStart(4, '0') }
        val kept = PathMemberLists.withAbsorbed(path, absorbed).segments.orEmpty()
        assertEquals(1_000, kept.size)
        assertEquals((listOf("a") + absorbed).sorted().take(1_000), kept, "the first by sorted id")
    }
}
