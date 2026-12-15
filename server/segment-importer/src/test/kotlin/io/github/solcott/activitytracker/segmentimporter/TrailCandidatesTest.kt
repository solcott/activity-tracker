package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.PADDLE
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentClimb
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.math.roundToLong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Whitewater sections as river trails (segments/trail-candidates) whose segments run downstream only (segments/segment-direction). */
class TrailCandidatesTest {
    private val lat = 39.1
    private val lng = -109.1

    /** Nodes 1 to [count], 1 km apart running north, [first] being node 1's id. */
    private fun OsmBuilder.nodesNorth(count: Int, first: Long = 1) {
        for (i in 0 until count) node(first + i, north(lat, i * 1_000.0), lng)
    }

    private fun river(name: String = "Colorado River", vararg more: Pair<String, String>) =
        TrailTags.normalized(mapOf("waterway" to "river", "name" to name) + more)

    private fun section(vararg tags: Pair<String, String>) = TrailTags.normalized(mapOf("whitewater" to "section") + tags)

    private fun trails(data: OsmData, climbOf: ((List<GeoPoint>) -> SegmentClimb?)? = null) =
        TrailBuilder.build(data, climbOf = climbOf).filter { it.group == PADDLE }

    private fun candidates(data: OsmData, climbOf: ((List<GeoPoint>) -> SegmentClimb?)? = null) =
        candidatesOf(data, ClosureFilter(emptyList()), climbOf = climbOf).filter { it.group == PADDLE }

    @Test
    fun sectionRelation() {
        val data = osm {
            nodesNorth(5)
            for (i in 1..4L) way(10 + i, i, i + 1, tags = river())
            relation(100, 11, 12, 13, 14, tags = mapOf("type" to "route", "whitewater" to "section", "name" to "Westwater Canyon"))
        }
        val trail = TrailBuilder.build(data).single()
        assertEquals(Triple("Westwater Canyon", PADDLE, true), Triple(trail.name, trail.group, trail.river), "paddle and no other group")
        assertEquals(listOf("r100"), trail.sectionElements)
        val path = pathsOf(data).single()
        assertEquals(PathKind.RIVER to listOf(PADDLE), path.kind to path.sports)
        assertEquals(listOf("r100"), path.sectionElements)
        assertTrue(candidates(data).all { it.oneWay }, "Segment in a canyon: each is one-way")
    }

    @Test
    fun routeWhitewaterRelationNamedBySectionName() {
        val data = osm {
            nodesNorth(3)
            way(11, 1, 2, tags = river())
            way(12, 2, 3, tags = river())
            relation(100, 11, 12, tags = mapOf("type" to "route", "route" to "whitewater", "whitewater:section_name" to "Ruby Horsethief"))
        }
        assertEquals(listOf("Ruby Horsethief" to true), trails(data).map { it.name to it.river })
    }

    @Test
    fun sectionNameTag() {
        val data = osm {
            nodesNorth(3)
            way(20, 1, 2, 3, tags = section("whitewater:section_name" to "Moab Daily"))
            water(30, 1, 2, 3, tags = mapOf("waterway" to "river", "name" to "Colorado River"))
        }
        assertEquals(listOf("Moab Daily"), trails(data).map { it.name })
    }

    @Test
    fun riverWaysWithASectionName() {
        val data = osm {
            nodesNorth(3)
            way(11, 1, 2, tags = river("Colorado River", "whitewater:section_name" to "Westwater Canyon"))
            way(12, 2, 3, tags = river("Colorado River", "whitewater:section_name" to "Westwater Canyon"))
        }
        val trail = trails(data).single()
        assertEquals("Westwater Canyon" to true, trail.name to trail.river, "not Colorado River")
        assertEquals(listOf("w11", "w12"), trail.sectionElements)
        assertEquals(listOf("Westwater Canyon"), pathsOf(data).map { it.name })
    }

    @Test
    fun unnamedSection() {
        val data = osm {
            nodesNorth(3)
            way(20, 1, 2, 3, tags = section())
            relation(100, 20, tags = mapOf("type" to "route", "route" to "whitewater"))
        }
        assertEquals(emptyList(), TrailBuilder.build(data))
    }

    @Test
    fun gradedRiverWayWithoutASectionName() {
        val data = osm {
            nodesNorth(3)
            way(11, 1, 2, 3, tags = river("Colorado River", "whitewater:section_grade" to "3"))
        }
        assertEquals(emptyList(), TrailBuilder.build(data))
    }

    @Test
    fun sectionDrawnUpstream() {
        // The section way runs from its take-out (node 3) to its put-in (node 1); the river is drawn downstream, 1 to 3.
        val data = osm {
            nodesNorth(3)
            way(20, 3, 2, 1, tags = section("name" to "Westwater Canyon"))
            water(30, 1, 2, 3, tags = mapOf("waterway" to "river", "name" to "Colorado River"))
        }
        val trail = trails(data).single()
        assertTrue(trail.river)
        assertEquals(listOf(1L, 2L, 3L), trail.nodes.toList(), "from the put-in to the take-out")
        val whole = candidates(data).single()
        assertTrue(whole.oneWay, "downstream only")
        assertEquals(north(lat, 0.0), whole.points.first().lat, 1e-6)
        assertEquals(PathKind.RIVER, pathsOf(data).single().kind)
    }

    @Test
    fun mostOfTheRiversLengthDecides() {
        // A side channel drawn the other way along the first kilometre is outweighed by the main river along the next two.
        val data = osm {
            nodesNorth(4)
            way(20, 1, 2, 3, 4, tags = section("name" to "Big Drops"))
            water(30, 2, 1, tags = mapOf("waterway" to "canal"))
            water(31, 2, 3, 4, tags = mapOf("waterway" to "river"))
        }
        assertEquals(listOf(1L, 2L, 3L, 4L), trails(data).single().nodes.toList())
    }

    /** A terrain falling [dropM] metres from node 1 northward over the 1.5 km line, as climbByTerrain judges it. */
    private fun terrain(dropM: Double): (List<GeoPoint>) -> SegmentClimb? = { points ->
        fun elevation(point: GeoPoint) = 1_000.0 - dropM * (point.lat - lat) / (north(lat, 1_500.0) - lat)
        val net = elevation(points.last()) - elevation(points.first())
        SegmentClimb.of(maxOf(net, 0.0).roundToLong(), maxOf(-net, 0.0).roundToLong(), SegmentGeometry.lengthMeters(points).roundToLong())
    }

    @Test
    fun noRiverWaysClearDescent() {
        // Drawn uphill, from the low end at node 3 to the high end at node 1: 60 m over 1.5 km.
        val data = osm {
            node(1, lat, lng)
            node(2, north(lat, 750.0), lng)
            node(3, north(lat, 1_500.0), lng)
            way(20, 3, 2, 1, tags = section("name" to "Daily"))
        }
        val trail = trails(data, terrain(dropM = 60.0)).single()
        assertTrue(trail.river)
        assertEquals(listOf(1L, 2L, 3L), trail.nodes.toList(), "downhill")
        assertTrue(candidates(data, terrain(dropM = 60.0)).all { it.oneWay })
    }

    @Test
    fun cantTell() {
        val data = osm {
            node(1, lat, lng)
            node(2, north(lat, 750.0), lng)
            node(3, north(lat, 1_500.0), lng)
            way(20, 1, 2, 3, tags = section("name" to "Daily"))
        }
        assertFalse(trails(data, terrain(dropM = 0.0)).single().river)
        val path = pathsOf(data, climbOf = terrain(dropM = 0.0)).single()
        assertEquals(PathKind.TRAIL to listOf(PADDLE), path.kind to path.sports, "a paddle trail, not a river")
        assertEquals(2, candidates(data, terrain(dropM = 0.0)).count { !it.oneWay }, "travelled both ways, as any paddle trail")
    }

    @Test
    fun canoeTrailThroughACanyon() {
        val data = osm {
            nodesNorth(7)
            for (i in 1..6L) way(10 + i, i, i + 1, tags = river())
            relation(100, 11, 12, 13, 14, 15, 16, tags = mapOf("type" to "route", "route" to "canoe", "name" to "Colorado Canoe Trail"))
            relation(200, 13, 14, tags = mapOf("type" to "route", "whitewater" to "section", "name" to "Westwater Canyon"))
        }
        assertEquals(
            listOf("Colorado Canoe Trail" to false, "Westwater Canyon" to true),
            trails(data).map { it.name to it.river }.sortedBy { it.first },
        )
        assertEquals(
            listOf("Colorado Canoe Trail" to PathKind.TRAIL, "Westwater Canyon" to PathKind.RIVER),
            pathsOf(data).map { it.name to it.kind }.sortedBy { it.first },
        )
    }
}
