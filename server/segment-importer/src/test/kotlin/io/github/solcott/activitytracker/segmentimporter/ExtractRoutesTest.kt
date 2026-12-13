package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.RouteSource
import io.github.solcott.activitytracker.location.toE7
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The route pass of `extract-sites` (climbing/route-records): routes under their crags, on [OsmBuilder] data. */
class ExtractRoutesTest {
    private fun OsmData.extracted(): OsmRoutes = routes(crags())

    @Test
    fun aRouteBottomInsideACragIsItsRoute() {
        // Left Flank as a node with its default 75 m radius; the route's foot 40 m north of it.
        val foot = north(37.78, 40.0)
        val data = osm {
            node(1, 37.78, -83.69, climbing("crag", "Left Flank") + ("climbing:sport" to "yes") + gradeTags("yds_class"))
            node(
                2,
                foot,
                -83.69,
                climbing("route_bottom", "Return of Chris Snyder") +
                    mapOf("climbing:grade:yds_class" to "5.11c", "climbing:length" to "25"),
            )
        }
        val routes = data.extracted()
        assertEquals(0, routes.orphans)
        assertEquals(
            RouteEntry(
                id = "osm-node-2",
                name = "Return of Chris Snyder",
                style = ClimbingStyle.SPORT,
                lat = foot.toE7(),
                lon = (-83.69).toE7(),
                source = RouteSource.OSM,
                license = "ODbL-1.0",
                credit = OSM_CREDIT,
                grade = "5.11c",
                gradeSystem = GradeSystem.YDS,
                length = 25,
            ),
            routes.routes.getValue("osm-node-1").single(),
        )
        assertEquals(listOf("Return of Chris Snyder"), entriesOf(data.crags(), routes).single().routes?.map { it.name })
    }

    @Test
    fun aRouteUnderNoCragIsAnOrphanAndCounted() {
        val data = osm {
            node(1, 37.78, -83.69, climbing("crag", "Left Flank"))
            node(2, north(37.78, 500.0), -83.69, climbing("route_bottom", "Lost Route"))
            node(3, 38.5, -83.0, climbing("route", "Far Route"))
            node(4, 37.78, -83.69, mapOf("climbing" to "route_bottom")) // Unnamed: neither kept nor counted.
        }
        val routes = data.extracted()
        assertEquals(emptyMap(), routes.routes)
        assertEquals(2, routes.orphans)
        assertNull(entriesOf(data.crags(), routes).single().routes)
    }

    @Test
    fun aProblemInABoulderFieldIsItsBoulderProblem() {
        // Horse Pens 40's outline, 0.02 degrees across: the problem in its corner is beyond its 1,000 m radius, but inside the outline.
        val data = osm {
            node(10, 33.90, -86.32)
            node(11, 33.90, -86.30)
            node(12, 33.92, -86.30)
            node(13, 33.92, -86.32)
            way(100, 10, 11, 12, 13, 10, tags = climbing("area", "Horse Pens 40") + ("climbing:boulder" to "yes"))
            node(1, 33.9195, -86.3195, climbing("route_bottom", "Millipede") + ("climbing:grade:hueco" to "V4"))
        }
        val route = data.extracted().routes.getValue("osm-way-100").single()
        assertEquals(ClimbingStyle.BOULDER, route.style)
        assertEquals("V4" to GradeSystem.V_SCALE, route.grade to route.gradeSystem)
    }

    @Test
    fun aRouteMemberOfACragRelationIsItsRouteWherever() {
        val data = osm {
            node(1, 37.78, -83.69, climbing("route", "Far Member"))
            node(2, 37.0, -83.0)
            relationOf(
                300,
                listOf(OsmMember(OsmMember.Type.NODE, 2, ""), OsmMember(OsmMember.Type.NODE, 1, "")),
                mapOf("type" to "site", "climbing" to "crag", "name" to "Spread Crag"),
            )
        }
        assertEquals(listOf("osm-node-1"), data.extracted().routes.getValue("osm-relation-300").map { it.id })
    }

    @Test
    fun aRouteWayStandsAtItsFirstNodeUnderTheNearestCrag() {
        val data = osm {
            node(1, 37.78, -83.69, climbing("crag", "Near"))
            node(2, north(37.78, 120.0), -83.69, climbing("crag", "Far"))
            node(10, 37.7805, -83.69) // 56 m from Near, 64 m from Far
            node(11, north(37.78, 110.0), -83.69)
            way(100, 10, 11, tags = climbing("route", "Long Line") + ("climbing:pitches" to "3"))
        }
        val route = data.extracted().routes.getValue("osm-node-1").single()
        assertEquals("osm-way-100", route.id)
        assertEquals(377_805_000, route.lat)
        assertEquals(3, route.pitches)
    }

    @Test
    fun theGradeIsInTheCragsSystemFirst() {
        val data = osm {
            node(1, 37.78, -83.69, climbing("crag", "Left Flank") + gradeTags("yds_class"))
            node(
                2,
                37.78,
                -83.69,
                climbing("route", "Both") + mapOf("climbing:grade:french" to "6a", "climbing:grade:yds_class" to "5.10a"),
            )
            node(3, 49.7, 11.4, climbing("crag", "Untagged Wall"))
            node(4, 49.7, 11.4, climbing("route", "Two") + mapOf("climbing:grade:uiaa" to "6", "climbing:grade:french" to "6a"))
        }
        val routes = data.extracted().routes
        val both = routes.getValue("osm-node-1").single()
        assertEquals("5.10a" to GradeSystem.YDS, both.grade to both.gradeSystem)
        val two = routes.getValue("osm-node-3").single()
        assertEquals("6a" to GradeSystem.FRENCH, two.grade to two.gradeSystem, "french comes before uiaa in the crags' order")
    }

    @Test
    fun styleComesFromItsTagElseTheCragsFirst() {
        val data = osm {
            node(1, 37.78, -83.69, climbing("crag", "Mixed Crag") + mapOf("climbing:trad" to "yes", "climbing:sport" to "no"))
            node(2, 37.78, -83.69, climbing("route", "Plain"))
            node(3, 37.78, -83.69, climbing("route", "Bolted") + ("climbing:sport" to "yes"))
            node(4, 37.78, -83.69, climbing("route", "Icefall") + ("climbing:ice" to "yes"))
            node(5, 37.78, -83.69, climbing("route", "Problem") + ("climbing:grade:font" to "7a"))
        }
        val styles = data.extracted().routes.getValue("osm-node-1").associate { it.name to it.style }
        assertEquals(
            mapOf(
                "Plain" to ClimbingStyle.TRAD,
                "Bolted" to ClimbingStyle.SPORT,
                "Icefall" to ClimbingStyle.ICE,
                "Problem" to ClimbingStyle.BOULDER,
            ),
            styles,
        )
    }

    @Test
    fun lengthAndPitchesAreReadInRange() {
        fun length(vararg tags: Pair<String, String>) = RouteTags.lengthOf(mapOf(*tags))
        assertEquals(25, length("climbing:length" to "25"))
        assertEquals(26, length("climbing:length" to "25.5 m"))
        assertEquals(30, length("climbing:length" to "100 ft"))
        assertEquals(40, length("climbing:length:max" to "40"))
        assertEquals(25, length("climbing:length" to "25", "climbing:length:max" to "40"))
        assertNull(length("climbing:length" to "about 20"))
        assertNull(length("climbing:length" to "3000"))
        assertNull(RouteTags.pitchesOf(mapOf("climbing:pitches" to "0")))
        assertEquals(12, RouteTags.pitchesOf(mapOf("climbing:pitches" to "12")))
    }

    private fun climbing(kind: String, name: String) = mapOf("climbing" to kind, "name" to name)

    private fun gradeTags(system: String) = mapOf("climbing:grade:$system:min" to "5.10a")
}
