package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.HIKE
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.RIDE
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.RUN
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.SLED
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.SNOWMOBILE
import io.github.solcott.activitytracker.lexicon.app.TrailPisteDifficulty
import io.github.solcott.activitytracker.lexicon.app.TrailSeason
import java.io.StringWriter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Snowmobile trails, sled runs and snowshoe routes (segments/trail-candidates, segments/trail-attributes). */
class WinterCandidatesTest {
    private val lat = 46.0
    private val lng = 7.0

    private fun route(route: String, name: String, vararg more: Pair<String, String>) =
        mapOf("type" to "route", "route" to route, "name" to name) + more

    /** Nodes 1 to [count] running north, [meters] apart. */
    private fun OsmBuilder.column(count: Int = 3, meters: Double = 600.0) {
        for (i in 1..count) node(i.toLong(), north(lat, (i - 1) * meters), lng)
    }

    // Winter ways qualify by sport group.

    @Test
    fun aSledRunIsASledTrailAlone() {
        assertEquals(setOf(SLED), TrailTags.wayGroups(mapOf("piste:type" to "sled", "name" to "Rodelbahn")))
    }

    @Test
    fun aSnowshoePisteIsAHikeTrailButNotARunOne() {
        assertEquals(setOf(HIKE), TrailTags.wayGroups(mapOf("piste:type" to "hike", "name" to "Moose Meadow")))
        assertEquals(setOf(HIKE), TrailTags.wayGroups(mapOf("snowshoe" to "designated", "name" to "Moose Meadow")))
    }

    @Test
    fun aSummerTrackUsedBySnowmobilesIsATrailForAllFour() {
        assertEquals(
            setOf(RIDE, RUN, HIKE, SNOWMOBILE),
            TrailTags.wayGroups(highway("track", "Beaver Creek Trail", "snowmobile" to "designated")),
        )
        assertEquals(setOf(RIDE, RUN, HIKE), TrailTags.wayGroups(highway("track", "Beaver Creek Trail", "snowmobile" to "yes")))
    }

    // A trail way needs a name.

    @Test
    fun aSledRunIsNamedByItsPisteName() {
        val renamed = TrailTags.normalized(mapOf("piste:type" to "sled", "piste:name" to "Rodelbahn"))
        assertEquals("Rodelbahn", renamed["name"])
        assertEquals(setOf(SLED), TrailTags.wayGroups(renamed))
        assertNull(TrailTags.normalized(mapOf("piste:type" to "hike", "piste:name" to "Loop"))["name"], "only downhill and sled pistes")
    }

    // Winter route relations are trails.

    @Test
    fun snowmobileAndSledRoutesAreTrails() {
        assertEquals(setOf(SNOWMOBILE), TrailTags.relationGroups(route("snowmobile", "Corridor 7")))
        assertEquals(setOf(SLED), TrailTags.relationGroups(route("piste", "Rodelbahn", "piste:type" to "sled")))
    }

    @Test
    fun aSnowmobileRouteJoinsItsUnnamedTracksIntoOneTrail() {
        val data = osm {
            column(count = 4)
            way(10, 1, 2, tags = highway("track", null))
            way(11, 2, 3, 4, tags = highway("track", null))
            relation(100, 10, 11, tags = route("snowmobile", "Corridor 7"))
        }
        val candidates = candidatesOf(data, ClosureFilter(emptyList()))
        assertEquals(setOf(SNOWMOBILE), candidates.map { it.group }.toSet())
        assertTrue(candidates.all { it.name.startsWith("Corridor 7") }, candidates.map { it.name }.toString())
        assertEquals(1800.0, candidates.maxOf { it.lengthMeters }.toDouble(), 5.0)
    }

    @Test
    fun aSledPisteRouteJoinsTwoUnnamedPisteWays() {
        val data = osm {
            column()
            way(10, 1, 2, tags = mapOf("piste:type" to "sled"))
            way(11, 2, 3, tags = mapOf("piste:type" to "sled"))
            relation(100, 10, 11, tags = route("piste", "Rodelbahn", "piste:type" to "sled"))
        }
        val candidates = candidatesOf(data, ClosureFilter(emptyList()))
        assertEquals(listOf(SLED to "Rodelbahn"), candidates.map { it.group to it.name })
    }

    // Sled and snowmobile candidates follow their directions.

    @Test
    fun aSledRunGoesOnlyTheWayItIsDrawn() {
        assertEquals(Directions.FORWARD, TrailTags.directions(mapOf("piste:type" to "sled"), SLED))
        assertEquals(Directions.FORWARD, TrailTags.directions(mapOf("piste:type" to "sled", "oneway" to "-1"), SLED))
        val data = osm {
            column()
            way(10, 1, 2, 3, tags = mapOf("piste:type" to "sled", "name" to "Rodelbahn"))
        }
        val candidate = candidatesOf(data, ClosureFilter(emptyList())).single()
        assertTrue(candidate.oneWay)
        assertEquals(lat, candidate.points.first().lat, 1e-9)
    }

    @Test
    fun oneWayForSnowmobilesOnly() {
        val tags = highway("track", "Beaver Creek Trail", "snowmobile" to "designated", "oneway:snowmobile" to "yes")
        assertEquals(Directions.FORWARD, TrailTags.directions(tags, SNOWMOBILE))
        assertEquals(Directions.BOTH, TrailTags.directions(tags, RIDE))
        assertEquals(Directions.FORWARD, TrailTags.directions(tags + ("oneway:snowmobile" to "yes") + ("oneway" to "no"), SNOWMOBILE))
        val data = osm {
            column()
            way(10, 1, 2, 3, tags = tags)
        }
        val byGroup = candidatesOf(data, ClosureFilter(emptyList())).groupBy { it.group }
        assertEquals(1, byGroup.getValue(SNOWMOBILE).size)
        assertTrue(byGroup.getValue(SNOWMOBILE).single().oneWay)
        assertEquals(2, byGroup.getValue(RIDE).size, "both ways")
        assertFalse(byGroup.getValue(RIDE).any { it.oneWay })
    }

    // Snowmobile trails follow the roads designated for them.

    @Test
    fun aCorridorFollowsAnUnplowedRoadOpenToSnowmobiles() {
        val data = osm {
            column(count = 9, meters = 500.0)
            way(10, 1, 2, tags = highway("track", null))
            way(11, 2, 3, 4, 5, 6, 7, 8, 9, tags = highway("unclassified", "Forest Road 12", "snowmobile" to "yes"))
            relation(100, 10, 11, tags = route("snowmobile", "Corridor 7"))
        }
        val candidates = candidatesOf(data, ClosureFilter(emptyList()))
        assertEquals(setOf(SNOWMOBILE), candidates.map { it.group }.toSet(), "the road gives no candidate for any other group")
        assertEquals(4000.0, candidates.maxOf { it.lengthMeters }.toDouble(), 10.0)
    }

    @Test
    fun aNamedRoadDesignatedForSnowmobilesIsASnowmobileTrail() {
        assertEquals(setOf(SNOWMOBILE), TrailTags.wayGroups(highway("unclassified", "Forest Road 12", "snowmobile" to "designated")))
        assertTrue(TrailTags.wayGroups(highway("unclassified", "Forest Road 12", "snowmobile" to "yes")).isEmpty())
        assertTrue(TrailTags.wayGroups(highway("trunk", "Highway 1", "snowmobile" to "designated")).isEmpty(), "never a trunk")
        assertTrue(TrailTags.wayGroups(highway("motorway", "I-80", "snowmobile" to "designated")).isEmpty(), "never a motorway")
    }

    @Test
    fun aRoadClosedToSnowmobilesIsNeverCrossed() {
        val closed = highway("service", null, "snowmobile" to "no")
        assertFalse(TrailTags.crossable(closed, SNOWMOBILE))
        assertTrue(TrailTags.crossable(highway("service", null), SNOWMOBILE))
        assertFalse(TrailTags.isMember(highway("track", null, "snowmobile" to "no"), setOf(SNOWMOBILE)))
        val data = osm {
            column(count = 4)
            way(10, 1, 2, tags = highway("track", null))
            way(11, 2, 3, tags = closed)
            way(12, 3, 4, tags = highway("track", null))
            relation(100, 10, 11, 12, tags = route("snowmobile", "Corridor 7"))
        }
        val candidates = candidatesOf(data, ClosureFilter(emptyList()))
        assertTrue(candidates.all { it.lengthMeters < 700 }, "not joined across it: ${candidates.map { it.lengthMeters }}")
    }

    @Test
    fun aPlowedRoadNotDesignatedBreaksTheCorridor() {
        val data = osm {
            column(count = 4)
            way(10, 1, 2, tags = highway("track", null))
            way(11, 2, 3, tags = highway("residential", "Main Street"))
            way(12, 3, 4, tags = highway("track", null))
            relation(100, 10, 11, 12, tags = route("snowmobile", "Corridor 7"))
        }
        val candidates = candidatesOf(data, ClosureFilter(emptyList()))
        assertTrue(candidates.all { it.lengthMeters < 700 }, "the trail breaks there: ${candidates.map { it.lengthMeters }}")
    }

    @Test
    fun namedSnowmobileTrailsJoinAlongAnOpenRoadPastTheSharedTreadLimit() {
        val data = osm {
            column(count = 5)
            way(10, 1, 2, tags = highway("track", "Moose Loop", "snowmobile" to "designated"))
            way(11, 2, 3, 4, tags = highway("unclassified", null, "snowmobile" to "yes"))
            way(12, 4, 5, tags = highway("track", "Moose Loop", "snowmobile" to "designated"))
        }
        val snowmobile = candidatesOf(data, ClosureFilter(emptyList())).filter { it.group == SNOWMOBILE }
        assertEquals(2400.0, snowmobile.maxOf { it.lengthMeters }.toDouble(), 10.0)
        val rides = candidatesOf(data, ClosureFilter(emptyList())).filter { it.group == RIDE }
        assertTrue(rides.all { it.lengthMeters < 700 }, "only snowmobiles follow it that far")
    }

    // OSM snowshoe tags map to the snowshoe mark; winter-only candidates carry the winter season.

    @Test
    fun aSnowshoePisteOnASummerTrailMarksItsHikeCandidatesWithNoSeason() {
        val data = osm {
            column()
            way(10, 1, 2, 3, tags = path("Ridge Trail", "piste:type" to "hike"))
        }
        val byGroup = candidatesOf(data, ClosureFilter(emptyList())).groupBy { it.group }
        assertTrue(byGroup.getValue(HIKE).all { it.trail?.snowshoe == true })
        assertTrue(byGroup.getValue(HIKE).all { it.trail?.seasons == null })
        assertTrue(byGroup.getValue(RIDE).all { it.trail?.snowshoe == null }, "only hike lines carry the mark")
    }

    @Test
    fun aShortSnowshoeStretchGivesNoMark() {
        val data = osm {
            column(count = 6)
            way(10, 1, 2, 3, 4, 5, tags = path("Ridge Trail"))
            way(11, 5, 6, tags = path("Ridge Trail", "snowshoe" to "designated"))
        }
        // 600 m of a 3 km line.
        val hikes = candidatesOf(data, ClosureFilter(emptyList())).filter { it.group == HIKE && it.lengthMeters > 2900 }
        assertTrue(hikes.isNotEmpty())
        assertTrue(hikes.all { it.trail?.snowshoe == null }, "a 20% stretch doesn't mark it")
    }

    @Test
    fun aSnowmobileSegmentOnASummerTrailIsWinterOnlyAndTheSummerOnesAreNot() {
        val data = osm {
            column()
            way(10, 1, 2, 3, tags = highway("track", "Beaver Creek Trail", "snowmobile" to "designated"))
        }
        val byGroup = candidatesOf(data, ClosureFilter(emptyList())).groupBy { it.group }
        assertTrue(byGroup.getValue(SNOWMOBILE).all { it.trail?.seasons == listOf(TrailSeason.WINTER) })
        assertTrue(byGroup.getValue(RIDE).all { it.trail?.seasons == null })
        assertTrue(byGroup.getValue(HIKE).all { it.trail?.seasons == null })
    }

    @Test
    fun aSnowshoeOnlyLoopIsMarkedAndWinterOnly() {
        val data = osm {
            column()
            way(10, 1, 2, 3, tags = mapOf("piste:type" to "hike", "name" to "Moose Meadow"))
        }
        val candidates = candidatesOf(data, ClosureFilter(emptyList()))
        assertEquals(setOf(HIKE), candidates.map { it.group }.toSet())
        assertTrue(candidates.all { it.trail?.snowshoe == true && it.trail.seasons == listOf(TrailSeason.WINTER) })
    }

    @Test
    fun aMappedSeasonWins() {
        val data = osm {
            column()
            way(10, 1, 2, 3, tags = mapOf("piste:type" to "sled", "name" to "Rodelbahn", "seasonal" to "winter;spring"))
        }
        val candidate = candidatesOf(data, ClosureFilter(emptyList())).single()
        assertEquals(setOf(TrailSeason.WINTER, TrailSeason.SPRING), candidate.trail?.seasons?.toSet())
    }

    @Test
    fun aSledRunKeepsItsPisteDifficulty() {
        val data = osm {
            column()
            way(10, 1, 2, 3, tags = mapOf("piste:type" to "sled", "name" to "Rodelbahn", "piste:difficulty" to "easy"))
        }
        assertEquals(TrailPisteDifficulty.EASY, candidatesOf(data, ClosureFilter(emptyList())).single().trail?.pisteDifficulty)
    }

    @Test
    fun aSummerTrailsPathKeepsNoSeasonAndACorridorsIsWinterOnly() {
        val data = osm {
            column(count = 5)
            way(10, 1, 2, 3, tags = highway("track", "Beaver Creek Trail", "snowmobile" to "designated"))
            way(11, 3, 4, 5, tags = highway("track", null))
            relation(100, 11, tags = route("snowmobile", "Corridor 7"))
        }
        val candidates = candidatesOf(data, ClosureFilter(emptyList()))
        val paths = pathsOf(data, candidates = candidates).filter { it.kind == PathKind.TRAIL }
        val beaver = paths.single { it.name == "Beaver Creek Trail" }
        assertNull(beaver.trail?.seasons)
        assertTrue(SNOWMOBILE in beaver.sports.orEmpty())
        assertEquals(listOf(TrailSeason.WINTER), paths.single { it.name == "Corridor 7" }.trail?.seasons)
    }

    @Test
    fun theCandidatesFileCarriesTheWinterGroupsAndMarks() {
        val data = osm {
            column(count = 4)
            way(10, 1, 2, tags = mapOf("piste:type" to "sled", "name" to "Rodelbahn"))
            way(11, 2, 3, 4, tags = mapOf("piste:type" to "hike", "name" to "Moose Meadow"))
        }
        val out = StringWriter()
        write(out, "test-region", null, candidatesOf(data, ClosureFilter(emptyList())))
        val read = readCandidates(out.toString().lineSequence()).candidates
        val sled = read.single { it.sport == SLED }
        assertEquals(true, sled.oneWay)
        assertEquals(listOf(TrailSeason.WINTER), sled.trail?.seasons)
        assertTrue(read.filter { it.sport == HIKE }.all { it.trail?.snowshoe == true && it.trail?.seasons == listOf(TrailSeason.WINTER) })
    }

    @Test
    fun theQualityLogCountsWinterTrails() {
        val data = osm {
            column(count = 4)
            way(10, 1, 2, tags = mapOf("piste:type" to "sled", "name" to "Rodelbahn"))
            way(11, 2, 3, tags = mapOf("piste:type" to "hike", "name" to "Moose Meadow"))
            way(12, 3, 4, tags = highway("track", "Beaver Creek Trail", "snowmobile" to "designated"))
            relation(100, 12, tags = route("snowmobile", "Corridor 7"))
        }
        assertEquals(
            "Winter osm: 1 snowmobile ways, 1 snowmobile routes, 1 sled ways, 0 sled routes, 1 snowshoe ways",
            QualityReport.winterSummary(data),
        )
    }
}
