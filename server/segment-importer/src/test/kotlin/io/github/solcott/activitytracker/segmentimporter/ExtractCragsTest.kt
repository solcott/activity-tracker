package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.SiteClimbing
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The crag pass of `extract-sites` (sites/site-import): crags, boulder fields and areas from OSM's climbing scheme, on [OsmBuilder] data.
 */
class ExtractCragsTest {
    @Test
    fun aMappedCragWayIsACrag() {
        val data = osm {
            square(10, 37.780, -83.690, 0.001)
            way(100, 10, 11, 12, 13, 10, tags = climbing("crag", "Left Flank"))
        }
        val entry = entryOf(data.crags().single())
        assertEquals("osm-way-100", entry.id)
        assertEquals(SiteKind.CRAG, entry.kind)
        assertEquals("Left Flank", entry.name)
        assertEquals("osm", entry.source)
        assertEquals("ODbL-1.0", entry.license)
    }

    @Test
    fun aClimbingCliffWithoutAClimbingTagIsACrag() {
        val data = osm {
            node(1, 44.0, -71.0, mapOf("natural" to "cliff", "sport" to "climbing", "name" to "Cathedral Ledge"))
            node(2, 44.1, -71.0, mapOf("natural" to "cliff", "name" to "Plain Cliff"))
            node(3, 44.2, -71.0, mapOf("natural" to "cliff", "sport" to "climbing", "climbing" to "route_bottom", "name" to "Route Cliff"))
        }
        assertEquals(listOf("Cathedral Ledge"), data.crags().map { it.name })
    }

    @Test
    fun routesGiveNoSite() {
        val data = osm {
            node(1, 37.0, -83.0, climbing("route_bottom", "Kaleidoscope"))
            node(2, 37.0, -83.0, climbing("route", "Ro Shampo"))
            node(3, 37.0, -83.0, climbing("route_top", "Top"))
        }
        assertTrue(data.crags().isEmpty())
    }

    @Test
    fun aCragNodeTakesTheDefaultRadius() {
        val data = osm { node(1, 37.78, -83.69, climbing("crag", "Drive-By Crag")) }
        val crag = data.crags().single()
        assertEquals(75, crag.radius)
        assertEquals(37.78, crag.at.lat)
    }

    @Test
    fun aBoulderFieldOutlineHoldingBouldersIsOneSite() {
        // Horse Pens 40: an area outline 380 m from its centroid at its corners, holding boulders and no crags.
        val half = 380.0 / METERS_PER_DEGREE_LAT / Math.sqrt(2.0)
        val lngHalf = half / Math.cos(Math.toRadians(33.9))
        val data = osm {
            node(10, 33.9 - half, -86.3 - lngHalf)
            node(11, 33.9 - half, -86.3 + lngHalf)
            node(12, 33.9 + half, -86.3 + lngHalf)
            node(13, 33.9 + half, -86.3 - lngHalf)
            way(100, 10, 11, 12, 13, 10, tags = climbing("area", "Horse Pens 40") + gradeTags("hueco", "V0", "V11"))
            for (i in 0 until 214) node(1000L + i, 33.9 + (i % 10) * 0.0001, -86.3 + (i / 10) * 0.0001, climbing("boulder", "Boulder $i"))
        }
        val field = data.crags().single()
        assertEquals("osm-way-100", entryOf(field).id)
        assertEquals("Horse Pens 40", field.name)
        assertTrue(field.radius in 409..411, "${field.radius}")
        assertEquals(
            SiteClimbing(
                styles = listOf(ClimbingStyle.BOULDER),
                routes = 214,
                gradeSystem = GradeSystem.V_SCALE,
                gradeMin = "V0",
                gradeMax = "V11",
            ),
            field.climbing,
        )
    }

    @Test
    fun anAreaSayingBoulderWithNoCragsIsABoulderField() {
        val data = osm { node(1, 33.9, -86.3, climbing("area", "Little Rock City") + ("climbing:boulder" to "yes")) }
        val field = data.crags().single()
        assertEquals(listOf(ClimbingStyle.BOULDER), field.climbing.styles)
        assertEquals(75, field.radius)
    }

    @Test
    fun anAreaHoldingCragsIsNoSiteAndNamesThem() {
        val data = osm {
            node(1, 37.78, -83.69, climbing("crag", "Left Flank"))
            node(2, 37.79, -83.68, climbing("crag", "Military Wall"))
            relationOf(
                300,
                listOf(OsmMember(OsmMember.Type.NODE, 1, ""), OsmMember(OsmMember.Type.NODE, 2, "")),
                mapOf("type" to "site", "climbing" to "area", "name" to "Red River Gorge"),
            )
        }
        val crags = data.crags()
        assertEquals(listOf("Left Flank", "Military Wall"), crags.map { it.name })
        assertEquals(listOf("Red River Gorge", "Red River Gorge"), crags.map { it.climbing.area })
    }

    @Test
    fun theSmallestHoldingAreaNamesTheCrag() {
        val data = osm {
            square(10, 37.70, -83.70, 0.2)
            square(20, 37.77, -83.70, 0.03)
            way(100, 10, 11, 12, 13, 10, tags = climbing("area", "Red River Gorge"))
            way(200, 20, 21, 22, 23, 20, tags = climbing("area", "Muir Valley"))
            node(1, 37.78, -83.69, climbing("crag", "Bruise Brothers"))
            node(2, 37.85, -83.60, climbing("crag", "Gorge Crag"))
        }
        assertEquals(listOf("Muir Valley", "Red River Gorge"), data.crags().map { it.climbing.area })
    }

    @Test
    fun aLoneBoulderIsASiteOfItsOwn() {
        val data = osm { node(1, 40.0, -105.3, climbing("boulder", "Gill Boulder") + gradeTags("hueco", "V2", "V8")) }
        val boulder = data.crags().single()
        assertEquals(listOf(ClimbingStyle.BOULDER), boulder.climbing.styles)
        assertEquals("V2", boulder.climbing.gradeMin)
    }

    @Test
    fun aTaggedCragCarriesItsStylesRoutesAndRock() {
        val data = osm {
            node(
                1,
                37.78,
                -83.69,
                climbing("crag", "Left Flank") +
                    ("climbing:sport" to "64") +
                    ("climbing:rock" to "sandstone") +
                    gradeTags("yds_class", "5.10a", "5.13d"),
            )
        }
        assertEquals(
            SiteClimbing(
                styles = listOf(ClimbingStyle.SPORT),
                routes = 64,
                gradeSystem = GradeSystem.YDS,
                gradeMin = "5.10a",
                gradeMax = "5.13d",
                rock = "sandstone",
            ),
            data.crags().single().climbing,
        )
    }

    @Test
    fun stylesKeepTheRecordsOrderAndRoutesPreferTheirOwnTag() {
        val tags =
            climbing("crag", "Mixed") +
                mapOf(
                    "climbing:boulder" to "yes",
                    "climbing:trad" to "3",
                    "climbing:toprope" to "no",
                    "climbing:sport" to "5",
                    "climbing:routes" to "12",
                )
        val climbing = osm { node(1, 0.0, 0.0, tags) }.crags().single().climbing
        assertEquals(listOf(ClimbingStyle.SPORT, ClimbingStyle.TRAD, ClimbingStyle.BOULDER), climbing.styles)
        assertEquals(12, climbing.routes)
    }

    @Test
    fun routesFallBackToTheRoutesInside() {
        val data = osm {
            square(10, 37.780, -83.690, 0.001)
            way(100, 10, 11, 12, 13, 10, tags = climbing("crag", "Left Flank"))
            node(1, 37.7805, -83.6895, climbing("route_bottom", "A"))
            node(2, 37.7806, -83.6896, climbing("route_bottom", "B"))
            node(3, 38.0, -83.0, climbing("route_bottom", "Far"))
        }
        assertEquals(2, data.crags().single().climbing.routes)
    }

    @Test
    fun theFirstTaggedGradeSystemWins() {
        val tags = climbing("crag", "Frankenjura Wall") + gradeTags("uiaa", "5", "9+") + gradeTags("french", "4c", "7b")
        val climbing = osm { node(1, 49.7, 11.4, tags) }.crags().single().climbing
        assertEquals(GradeSystem.FRENCH, climbing.gradeSystem)
        assertEquals("4c" to "7b", climbing.gradeMin to climbing.gradeMax)
    }

    @Test
    fun anOverLongGradeIsDropped() {
        val tags = climbing("crag", "Messy") + gradeTags("yds_class", "5.10a", "5.13d but really hard")
        val climbing = osm { node(1, 0.0, 0.0, tags) }.crags().single().climbing
        assertEquals("5.10a", climbing.gradeMin)
        assertNull(climbing.gradeMax)
    }

    @Test
    fun aCragEntryKeepsItsClimbingAndAnUntaggedOneHasNone() {
        val data = osm {
            node(1, 37.78, -83.69, climbing("crag", "Left Flank") + ("climbing:sport" to "yes"))
            node(2, 37.79, -83.69, climbing("crag", "Bare"))
        }
        val entries = data.crags().map(::entryOf)
        assertEquals(SiteClimbing(styles = listOf(ClimbingStyle.SPORT)), entries[0].climbing)
        assertNull(entries[1].climbing)
    }

    private fun OsmBuilder.square(first: Long, lat: Double, lng: Double, size: Double) {
        node(first, lat, lng)
        node(first + 1, lat, lng + size)
        node(first + 2, lat + size, lng + size)
        node(first + 3, lat + size, lng)
    }

    private fun climbing(kind: String, name: String) = mapOf("climbing" to kind, "name" to name)

    private fun gradeTags(system: String, min: String, max: String) =
        mapOf("climbing:grade:$system:min" to min, "climbing:grade:$system:max" to max)

    private companion object {
        const val METERS_PER_DEGREE_LAT = 111_195.0
    }
}
