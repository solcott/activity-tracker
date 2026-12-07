package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.MAX_METERS
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.HIKE
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.RIDE
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.RUN
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.TrailSource
import io.github.solcott.activitytracker.lexicon.app.TrailSources
import io.github.solcott.activitytracker.lexicon.app.TrailSurface
import io.github.solcott.activitytracker.lexicon.app.minMeters
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentClimb
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.terrain.TerrainTiles
import kotlin.math.abs
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Cutting trails into candidates, naming them and giving them ids (segments/trail-candidates). */
class CandidateCutterTest {
    private fun candidates(data: OsmData, group: String = RIDE) =
        CandidateCutter(data).let { cutter -> TrailBuilder.build(data).filter { it.group == group }.flatMap(cutter::cut) }

    /** Oak Trail north along lng -72.7, a node every [spacing] m from id 1, as two ways split at the middle node. */
    private fun OsmBuilder.oak(nodes: Int, spacing: Double = 500.0, vararg more: Pair<String, String>) {
        for (i in 0 until nodes) node(i + 1L, north(44.4, i * spacing), -72.7)
        val mid = nodes / 2 + 1L
        way(100, *(1L..mid).toList().toLongArray(), tags = path("Oak Trail", *more))
        way(101, *(mid..nodes.toLong()).toList().toLongArray(), tags = path("Oak Trail", *more))
    }

    /** A named way crossing node [at] east to west, through nodes [id] and [id] + 1. */
    private fun OsmBuilder.crossing(id: Long, at: Long, tags: Map<String, String>) {
        node(id, 0.0, 0.0)
        node(id + 1, 0.0, 0.0)
        way(id, id, at, id + 1, tags = tags)
    }

    private val Candidate.meters
        get() = lengthMeters

    /** Two-way "Ridge Trail" sections north along lng -72.7, a node every [spacing] m from id 1, split at node [split]. */
    private fun OsmBuilder.ridge(nodes: Int, split: Long, spacing: Double = 500.0) {
        for (i in 0 until nodes) node(i + 1L, north(44.4, i * spacing), -72.7)
        way(100, *(1L..split).toList().toLongArray(), tags = path("Ridge Trail - South Section"))
        way(101, *(split..nodes.toLong()).toList().toLongArray(), tags = path("Ridge Trail - North Section"))
    }

    @Test
    fun aParentTrailGivesOnlyItsWholeCandidateEachWay() {
        val data = osm {
            ridge(nodes = 9, split = 5)
            crossing(20, at = 3, tags = highway("unclassified", "Fire Road 3"))
        }
        val parents = candidates(data).filter { it.kind == TrailKind.PARENT }
        assertEquals(setOf("Ridge (northbound)", "Ridge (southbound)"), parents.map { it.name }.toSet())
        assertTrue(parents.all { it.whole && (it.meters + 50) / 100 * 100 == 4000L })
    }

    @Test
    fun aForkThatRejoinsNamesEachParentAfterItsOwnBranch() {
        val data = osm {
            for (i in 0..1) node(i + 1L, north(44.4, i * 500.0), -72.7)
            node(3, north(44.4, 1000.0), -72.69)
            node(4, north(44.4, 1000.0), -72.71)
            node(5, north(44.4, 1500.0), -72.7)
            way(10, 1, 2, tags = path("Rush Trail - Tom Sawyer Section", "oneway" to "yes"))
            way(11, 2, 3, 5, tags = path("Rush Trail - Exit Stage Left Section", "oneway" to "yes"))
            way(12, 2, 4, 5, tags = path("Rush Trail - Through the Trees Trail Section", "oneway" to "yes"))
        }
        assertEquals(
            listOf("Rush › Exit Stage Left", "Rush › Through the Trees Trail"),
            candidates(data).filter { it.kind == TrailKind.PARENT }.map { it.name }.sorted(),
        )
    }

    private fun parentSpans(data: OsmData) = candidates(data).filter { it.kind == TrailKind.PARENT && !it.whole }.map { it.name }.toSet()

    @Test
    fun aParentTrailGivesSpansToNamedTrailsAtItsSectionBoundaries() {
        val data = osm {
            for (i in 0 until 5) node(i + 1L, north(44.4, i * 500.0), -72.7)
            way(10, 1, 2, tags = path("Rush Trail - Tom Sawyer Section", "oneway" to "yes"))
            way(11, 2, 3, tags = path("Rush Trail - 2112 Section", "oneway" to "yes"))
            way(12, 3, 4, tags = path("Rush Trail - Dreamline Section", "oneway" to "yes"))
            way(13, 4, 5, tags = path("Rush Trail - Limelight Section", "oneway" to "yes"))
            crossing(20, at = 3, tags = path("Coyote Hollow Foot Path"))
            crossing(22, at = 3, tags = path("Canyon Hollow Trail"))
            crossing(24, at = 4, tags = highway("track", "Bonneville Shoreline Trail - Draper Section"))
        }
        assertEquals(
            setOf("Rush → Canyon Hollow", "Rush → Bonneville Shoreline", "Rush from Canyon Hollow"),
            parentSpans(data),
            "nothing from the Bonneville Shoreline Trail, which is Limelight alone",
        )
    }

    @Test
    fun aRoadCrossingMidSectionGivesNoSpan() {
        val data = osm {
            for (i in 0 until 4) node(i + 1L, north(44.4, i * 500.0), -72.7)
            way(10, 1, 2, 3, tags = path("Rush Trail - Tom Sawyer Section", "oneway" to "yes"))
            way(11, 3, 4, tags = path("Rush Trail - 2112 Section", "oneway" to "yes"))
            crossing(20, at = 2, tags = highway("unclassified", "Fire Road 3"))
        }
        assertEquals(emptySet(), parentSpans(data))
    }

    @Test
    fun aTwoWayParentsSpansReadFromInReverse() {
        val data = osm {
            for (i in 0 until 9) node(i + 1L, north(44.4, i * 500.0), -72.7)
            way(100, 1, 2, 3, tags = path("Ridge Trail - South Section"))
            way(101, 3, 4, 5, 6, tags = path("Ridge Trail - Middle Section"))
            way(102, 6, 7, 8, 9, tags = path("Ridge Trail - North Section"))
            crossing(20, at = 6, tags = highway("unclassified", "Fire Road 3"))
        }
        assertEquals(setOf("Ridge → Fire Road 3", "Ridge from Fire Road 3"), parentSpans(data))
    }

    @Test
    fun aParentTrailOverFiftyKilometersGivesNoCandidate() {
        val data = osm { ridge(nodes = 3, split = 2, spacing = 30_000.0) }
        val found = candidates(data)
        assertEquals(emptyList(), found.filter { it.kind == TrailKind.PARENT })
        assertEquals(4, found.size, "each 30 km section, each way")
    }

    @Test
    fun aTrailCrossedByAFireRoadGivesTheWholeTrailAndEachStretchEachWay() {
        val data = osm {
            oak(nodes = 9)
            crossing(20, at = 4, tags = highway("unclassified", "Fire Road 3"))
        }
        val found = candidates(data)
        assertEquals(6, found.size)
        assertEquals(listOf(1500L, 1500L, 2500L, 2500L, 4000L, 4000L), found.map { (it.meters + 50) / 100 * 100 }.sorted())
    }

    @Test
    fun aShortStretchIsJoinedToTheNextOne() {
        val data = osm {
            // 2 km, nodes every 100 m; named trails meet at 800 m and 1100 m.
            oak(nodes = 21, spacing = 100.0)
            crossing(20_000, at = 9, tags = path("Pine Trail"))
            crossing(20_010, at = 12, tags = path("Elm Trail"))
        }
        val stretches = candidates(data).filter { !it.whole }.map { (it.meters + 50) / 100 * 100 }.toSet()
        assertEquals(setOf(800L, 1200L), stretches, "the 300 m stretch joins the next")
    }

    @Test
    fun anUnnamedCrossingDoesntCutTheTrail() {
        val data = osm {
            oak(nodes = 9)
            crossing(30, at = 6, tags = path(null))
        }
        assertTrue(candidates(data).all { it.whole })
        assertEquals(2, candidates(data).size)
    }

    @Test
    fun aTwoWayTrailGivesEachCandidateBothWays() {
        val data = osm {
            oak(nodes = 9)
            crossing(20, at = 4, tags = highway("unclassified", "Fire Road 3"))
        }
        val found = candidates(data)
        val ends = found.map { it.points.first() to it.points.last() }
        assertTrue(ends.all { (a, b) -> (b to a) in ends })
        assertTrue(found.none { it.oneWay })
    }

    @Test
    fun aTwoWayTrailThatClimbsIsNamedUphillAndDownhill() {
        val data = osm { oak(nodes = 5, spacing = 250.0) }
        // Terrain that rises northwards, as Oak is drawn.
        val climbs = { points: List<GeoPoint> ->
            if (points.last().lat > points.first().lat) SegmentClimb.Uphill else SegmentClimb.Downhill
        }
        val cutter = CandidateCutter(data, climbOf = climbs)
        val found = TrailBuilder.build(data).filter { it.group == RIDE }.flatMap(cutter::cut)
        val names = found.associate { (if (it.points.last().lat > it.points.first().lat) "north" else "south") to it.name }
        assertEquals(mapOf("north" to "Oak (uphill)", "south" to "Oak (downhill)"), names)
    }

    @Test
    fun aTwoWayTrailTerrainDoesntCoverIsNamedByCompass() {
        val data = osm { oak(nodes = 5, spacing = 250.0) }
        val cutter = CandidateCutter(data, climbOf = { null })
        val names = TrailBuilder.build(data).filter { it.group == RIDE }.flatMap(cutter::cut).map { it.name }.toSet()
        assertEquals(setOf("Oak (northbound)", "Oak (southbound)"), names)
    }

    @Test
    fun flatTerrainNamesNothingByClimb() {
        val dir = kotlin.io.path.createTempDirectory("terrain").toFile().apply { deleteOnExit() }
        val image = java.awt.image.BufferedImage(256, 256, java.awt.image.BufferedImage.TYPE_INT_RGB)
        // Every pixel 100 m (Terrarium: R * 256 + G + B / 256 - 32768).
        val value = 100 + 32768
        for (x in 0 until 256) for (y in 0 until 256) image.setRGB(x, y, ((value / 256) shl 16) or ((value % 256) shl 8))
        java.io.File(dir, "1/0").mkdirs()
        javax.imageio.ImageIO.write(image, "png", java.io.File(dir, "1/0/0.png"))
        val climb = climbByTerrain(TerrainTiles(dir, 1))
        val west = listOf(GeoPoint(44.40, -72.7), GeoPoint(44.41, -72.7))
        assertEquals(null, climb(west), "flat")
        assertEquals(null, climb(listOf(GeoPoint(44.40, 72.7), GeoPoint(44.41, 72.7))), "no tile covers the east")
    }

    /** A one-way Oak cut into stretches at a crossing, its candidates cut by a judge that sees only the whole 9-node line [whole]. */
    private fun oneWayOakClimbs(whole: SegmentClimb?, piece: SegmentClimb?): List<Candidate> {
        val data = osm {
            oak(nodes = 9, spacing = 500.0, "oneway" to "yes")
            crossing(20, at = 4, tags = highway("unclassified", "Fire Road 3"))
        }
        val cutter = CandidateCutter(data, climbOf = { points -> if (points.size == 9) whole else piece })
        return TrailBuilder.build(data).filter { it.group == RIDE }.flatMap(cutter::cut)
    }

    @Test
    fun aFlatPieceOfAOneWayTrailTakesItsTrailsClimb() {
        val found = oneWayOakClimbs(whole = SegmentClimb.Downhill, piece = null)
        assertTrue(found.any { !it.whole }, "the trail is cut into stretches")
        assertTrue(found.all { it.climb == SegmentClimb.Downhill }, "every piece descends as its trail does")
    }

    @Test
    fun aPieceThatClearlyClimbsKeepsItsOwnClimb() {
        val found = oneWayOakClimbs(whole = SegmentClimb.Downhill, piece = SegmentClimb.Uphill)
        assertEquals(SegmentClimb.Downhill, found.single { it.whole }.climb)
        assertTrue(found.filter { !it.whole }.all { it.climb == SegmentClimb.Uphill })
    }

    @Test
    fun noTerrainGivesNoClimb() {
        assertTrue(oneWayOakClimbs(whole = null, piece = null).all { it.climb == null })
        val data = osm { oak(nodes = 5, spacing = 250.0, "oneway" to "yes") }
        assertEquals(null, candidates(data).single().climb, "no judge at all")
    }

    @Test
    fun aOneWayTrailFollowsItsWaysDirectionOnly() {
        val data = osm { oak(nodes = 5, spacing = 250.0, "oneway" to "yes") }
        val whole = candidates(data).single()
        assertTrue(whole.points.last().lat > whole.points.first().lat, "north, as the ways are drawn")
        assertEquals("Oak", whole.name, "no direction in the name of a one-way trail")
        assertTrue(whole.oneWay)
    }

    @Test
    fun aTrailOneWayForBikesOnlyIsOneWayForRidesAlone() {
        val data = osm { oak(nodes = 5, spacing = 250.0, "oneway:bicycle" to "yes") }
        val ride = candidates(data, RIDE)
        assertEquals(1, ride.size)
        assertTrue(ride.single().oneWay, "bikes go the way it's drawn only")
        val hike = candidates(data, HIKE)
        assertEquals(2, hike.size, "hikers go both ways")
        assertTrue(hike.none { it.oneWay })
    }

    @Test
    fun aStretchIsNamedAfterTheWaysAtItsEnds() {
        val data = osm {
            // 3.5 km; a fire road crosses at 1 km and Pine Trail meets it at 2.5 km.
            oak(nodes = 8)
            crossing(20, at = 3, tags = highway("track", "Fire Road 3"))
            crossing(30, at = 6, tags = path("Pine Trail"))
        }
        val names = candidates(data).map { it.name }.toSet()
        assertTrue("Oak: Fire Road 3 → Pine" in names, "$names")
        assertTrue("Oak: Pine → Fire Road 3" in names, "the way back")
        assertTrue("Oak (part 1)" in names, "the stretch from the trail's unnamed start")
        assertTrue("Oak (part 3)" in names, "the stretch to its unnamed end")
    }

    @Test
    fun aStretchEndingAtASectionKeepsTheSection() {
        val data = osm {
            oak(nodes = 8)
            crossing(20, at = 3, tags = path("Rush Trail - Dreamline Section"))
            crossing(30, at = 6, tags = path("Aqueduct Trail"))
        }
        val names = candidates(data).map { it.name }.toSet()
        assertTrue("Oak: Rush - Dreamline → Aqueduct" in names, "$names")
    }

    /** A trail of [name] north along lng -72.7, 8 nodes 500 m apart, as two ways split at the middle node, crossed at nodes 3 and 6. */
    private fun crossedTrail(name: String, atThree: String, atSix: String) = osm {
        for (i in 0 until 8) node(i + 1L, north(44.4, i * 500.0), -72.7)
        way(100, 1, 2, 3, 4, 5, tags = path(name))
        way(101, 5, 6, 7, 8, tags = path(name))
        crossing(20, at = 3, tags = path(atThree))
        crossing(30, at = 6, tags = path(atSix))
    }

    @Test
    fun aStretchBetweenTwoOfItsFamilysSectionsIsNamedByThemAlone() {
        val data = crossedTrail("Rush Trail", "Rush Trail - Exit Stage Left Section", "Rush Trail - Mystic Rhythms Section")
        val names = candidates(data).map { it.name }.toSet()
        assertTrue("Rush - Exit Stage Left → Rush - Mystic Rhythms" in names, "$names")
        assertTrue("Rush - Mystic Rhythms → Rush - Exit Stage Left" in names, "the way back")
        assertTrue(names.none { it.startsWith("Rush: ") }, "no trail name before two of its own sections: $names")
    }

    @Test
    fun aSectionsStretchKeepsItsTrailsName() {
        val data = crossedTrail("Rush Trail - Through the Trees Trail Section", "Rush Trail - Exit Stage Left Section", "Rush Access Trail")
        val names = candidates(data).map { it.name }.toSet()
        assertTrue("Rush - Through the Trees Trail: Rush - Exit Stage Left → Rush Access" in names, "$names")
    }

    @Test
    fun aRegionWithNoWordListKeepsItsNames() {
        val data = osm {
            oak(nodes = 8)
            crossing(20, at = 3, tags = highway("track", "Fire Road 3"))
            crossing(30, at = 6, tags = path("Pine Trail"))
        }
        val german = GenericWords.forLanguage("de")
        val kept = TrailBuilder.build(data, german).filter { it.group == RIDE }.flatMap(CandidateCutter(data, german)::cut)
        assertTrue("Oak Trail: Fire Road 3 → Pine Trail" in kept.map { it.name }, "${kept.map { it.name }}")
        assertEquals(candidates(data).map { it.id }.toSet(), kept.map { it.id }.toSet(), "names never change ids")
    }

    @Test
    fun aWholeTwoWayTrailIsNamedWithItsDirection() {
        val data = osm { oak(nodes = 9) }
        assertEquals(setOf("Oak (northbound)", "Oak (southbound)"), candidates(data).map { it.name }.toSet())
    }

    @Test
    fun aNameIsCutAtAWordToAHundredGraphemes() {
        val name = "The Very Long Trail Name ".repeat(6).trim()
        val cut = CandidateCutter.truncate(name)
        assertTrue(cut.length <= 100)
        assertTrue(name.startsWith(cut) && name[cut.length] == ' ', "cut at a word boundary: '$cut'")
        assertEquals("Short", CandidateCutter.truncate("Short"))
        assertEquals("👍".repeat(100), CandidateCutter.truncate("👍".repeat(101)), "graphemes, not chars")
    }

    @Test
    fun theSameDataGivesTheSameIds() {
        val before = candidates(osm { oak(nodes = 9) }).map { it.id }.toSet()
        val after =
            candidates(
                    osm {
                        oak(nodes = 9)
                        // An unrelated trail elsewhere.
                        node(500, 44.5, -72.5)
                        node(501, north(44.5, 800.0), -72.5)
                        way(600, 500, 501, tags = path("Far Trail"))
                    },
                )
                .filter { it.name.startsWith("Oak") }
                .map { it.id }
                .toSet()
        assertEquals(before, after)
        assertEquals(26, before.first().length)
    }

    @Test
    fun aReroutedTrailGetsNewIds() {
        val before = candidates(osm { oak(nodes = 9) }).map { it.id }.toSet()
        val rerouted = osm {
            for (i in 0 until 9) node(i + 1L, north(44.4, i * 500.0), -72.7)
            way(100, 1, 2, 3, 4, 5, tags = path("Oak Trail"))
            // The second way replaced by a new one.
            way(102, 5, 6, 7, 8, 9, tags = path("Oak Trail"))
        }
        assertTrue(candidates(rerouted).none { it.id in before })
    }

    @Test
    fun directionChangesTheId() {
        val ids = CandidateCutter.idOf(RIDE, listOf(1, 2), true, 10, 20) to CandidateCutter.idOf(RIDE, listOf(2, 1), false, 20, 10)
        assertNotEquals(ids.first, ids.second)
        assertNotEquals(CandidateCutter.idOf(RIDE, listOf(1), true, 10, 20), CandidateCutter.idOf(HIKE, listOf(1), true, 10, 20))
        assertEquals(
            CandidateCutter.idOf(SegmentSportGroup.SKI, listOf(1), true, 10, 20),
            CandidateCutter.idOf(SegmentSportGroup.NORDIC, listOf(1), true, 10, 20),
            "a nordic line keeps the id it had as ski",
        )
    }

    /** Hiking candidates from a Forest Service dataset of one feature, `TRAIL_CN` 1001, through [points] (lat to lng). */
    private fun agencyCandidates(points: List<Pair<Double, Double>>): List<Candidate> {
        val coordinates = points.joinToString(",") { (lat, lng) -> "[$lng,$lat]" }
        val file = kotlin.io.path.createTempFile("usfs", ".geojsonl").toFile()
        file.writeText(
            """{"type":"Feature","properties":{"TRAIL_NAME":"Long","TRAIL_CN":"1001","BMP":0,""" +
                """"HIKER_PEDESTRIAN_MANAGED":"01/01-12/31"},"geometry":{"type":"LineString","coordinates":[$coordinates]}}""" +
                "\n",
        )
        val data =
            OsmData(emptyList(), emptyList(), NodeCoords(LongArray(0))) + AgencyReader.read(listOf(AgencyDataset(AgencyRules.USFS, file)))
        return candidates(data, HIKE)
    }

    private val agencyLine = (0..4).map { north(44.4, it * 250.0) to -72.7 }

    @Test
    fun anAgencyCandidateKeepsItsIdWhenAnInteriorVertexMoves() {
        val before = agencyCandidates(agencyLine)
        val moved = agencyCandidates(agencyLine.mapIndexed { i, (lat, lng) -> if (i == 2) lat to lng + 0.00005 else lat to lng })
        assertEquals(2, before.size)
        assertEquals(before.map { it.id }, moved.map { it.id })
        assertEquals(listOf("usfs:1001@0"), before.first().agencyFeatures)
        assertEquals(
            Triple("agency", "CC0-1.0", "USDA Forest Service"),
            before.first().let { Triple(it.source, it.license, it.attribution) },
        )
        assertEquals(emptyList(), before.first().osmWays)
    }

    @Test
    fun anAgencyCandidatesIdChangesWithItsEnds() {
        val before = agencyCandidates(agencyLine).map { it.id }.toSet()
        val longer = agencyCandidates(agencyLine + (north(44.4, 1100.0) to -72.7)).map { it.id }.toSet()
        assertTrue(before.intersect(longer).isEmpty())
        val nudged = agencyCandidates(agencyLine.dropLast(1) + (north(44.4, 1002.0) to -72.7)).map { it.id }.toSet()
        assertTrue(before.intersect(nudged).isEmpty(), "two metres is past the 1e-5 degree rounding")
    }

    @Test
    fun anAgencyLoopsTwoDirectionsHaveTheirOwnIds() {
        val dLng = 250.0 / (111_195.0 * cos(44.4 * Math.PI / 180))
        val square =
            listOf(44.4 to -72.7, 44.4 to -72.7 + dLng, north(44.4, 250.0) to -72.7 + dLng, north(44.4, 250.0) to -72.7, 44.4 to -72.7)
        val found = agencyCandidates(square)
        assertEquals(2, found.size)
        assertEquals(2, found.map { it.id }.toSet().size)
        assertNotEquals(
            CandidateCutter.agencyIdOf(HIKE, listOf("usfs:1"), true, GeoPoint(44.4, -72.7), GeoPoint(44.41, -72.7)),
            CandidateCutter.idOf(HIKE, listOf(1), true, 1, 2),
        )
    }

    /** A loop of one closed way: 1 km around a square, drawn counterclockwise from its south-west corner. */
    private fun OsmBuilder.loop() {
        val dLng = 250.0 / (111_195.0 * cos(44.4 * Math.PI / 180))
        node(1, 44.4, -72.7)
        node(2, 44.4, -72.7 + dLng)
        node(3, north(44.4, 250.0), -72.7 + dLng)
        node(4, north(44.4, 250.0), -72.7)
        way(100, 1, 2, 3, 4, 1, tags = path("Pond Loop"))
    }

    @Test
    fun aLoopsTwoDirectionsHaveTheirOwnIds() {
        val found = candidates(osm { loop() })
        assertEquals(2, found.size)
        assertEquals(2, found.map { it.id }.toSet().size)
    }

    @Test
    fun aWayThatCrossesItselfAtAJunctionGivesEachStretchItsOwnId() {
        val data = osm {
            // A lasso: north 600 m to node 4, around a square, back through node 4 and on north 600 m.
            val dLng = 300.0 / (111_195.0 * cos(44.4 * Math.PI / 180))
            node(1, 44.4, -72.7)
            node(4, north(44.4, 600.0), -72.7)
            node(5, north(44.4, 600.0), -72.7 + dLng)
            node(6, north(44.4, 900.0), -72.7 + dLng)
            node(7, north(44.4, 900.0), -72.7 - dLng)
            node(8, north(44.4, 1500.0), -72.7 - dLng)
            way(100, 1, 4, 5, 6, 7, 4, 8, tags = path("Lasso"))
            crossing(20, at = 4, tags = path("Cross Trail"))
        }
        val found = candidates(data)
        assertEquals(found.size, found.map { it.id }.toSet().size)
    }

    @Test
    fun aTrailJoinedOverRoadsCarryingItsRefIsCutAsOne() {
        val data = osm {
            // Two halves of trail 1001, 1.2 km each, joined over two roads that carry its ref, with a crossing trail on each half.
            for ((id, m) in listOf(1L to 0.0, 2L to 600.0, 3L to 1200.0, 100L to 1290.0, 101L to 1420.0, 4L to 2020.0, 5L to 2620.0)) {
                node(id, north(44.4, m), -72.7)
            }
            way(10, 1, 2, 3, tags = path("Creek Trail", "ref" to "1001"))
            way(20, 3, 100, tags = highway("residential", "Granite Cliffs Road", "ref" to "NF 87672;1001"))
            way(21, 100, 101, tags = highway("service", "Power Plant Lane", "ref" to "NF 87672;1001"))
            way(11, 101, 4, 5, tags = path("Creek Trail", "ref" to "1001"))
            crossing(30, at = 2, tags = path("Cross Trail"))
            crossing(40, at = 4, tags = path("Other Trail"))
        }
        fun creek(group: String) = candidates(data, group).filter { it.name.startsWith("Creek") }
        val whole = creek(RIDE).filter { it.whole }
        assertEquals(2, whole.size, "one whole trail, each way")
        assertTrue(whole.all { it.osmWays.containsAll(listOf(10L, 20L, 21L, 11L)) })
        val stretches = listOf(RIDE, RUN, HIKE).map { group -> creek(group).filter { !it.whole }.map { it.osmWays }.toSet() }
        assertTrue(stretches.first().isNotEmpty())
        assertEquals(1, stretches.toSet().size, "ride, run and hike cut at the same nodes")
    }

    @Test
    fun aLollipopsWholeTrailAndItsStemHaveTheirOwnIds() {
        val data = osm {
            // A lollipop: north 600 m to node 4, around a square and back to node 4, where it ends. Travelled the other way, the whole
            // trail and its stem both start at node 4 and end at node 1 along the one way.
            val dLng = 300.0 / (111_195.0 * cos(44.4 * Math.PI / 180))
            node(1, 44.4, -72.7)
            node(4, north(44.4, 600.0), -72.7)
            node(5, north(44.4, 600.0), -72.7 + dLng)
            node(6, north(44.4, 900.0), -72.7 + dLng)
            node(7, north(44.4, 900.0), -72.7 - dLng)
            way(100, 1, 4, 5, 6, 7, 4, tags = path("Lollipop"))
            crossing(20, at = 4, tags = path("Cross Trail"))
        }
        val found = candidates(data)
        assertTrue(found.any { !it.whole }, "the stem is a stretch of its own")
        assertEquals(found.size, found.map { it.id }.toSet().size)
    }

    @Test
    fun aTwoWayLoopIsNamedClockwiseOrCounterclockwise() {
        val names = candidates(osm { loop() }).associate { it.points[1] to it.name }
        assertEquals(setOf("Pond Loop (clockwise)", "Pond Loop (counterclockwise)"), names.values.toSet())
        val eastFirst = names.entries.single { it.key.lng > -72.7 + 1e-6 && it.key.lat < 44.4 + 1e-6 }
        assertEquals("Pond Loop (counterclockwise)", eastFirst.value, "east, then north: counterclockwise")
    }

    @Test
    fun everyCandidatePassesTheAppViewsSegmentChecks() {
        val data = osm {
            oak(nodes = 9)
            crossing(20, at = 4, tags = highway("unclassified", "Fire Road 3"))
        }
        for (group in listOf(RIDE, HIKE)) {
            for (candidate in candidates(data, group)) {
                val line = requireNotNull(SegmentGeometry.decodePolyline(candidate.line))
                assertTrue(line.size >= 2)
                val length = SegmentGeometry.lengthMeters(line)
                assertTrue(length >= io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.minMeters(group))
                assertTrue(length <= io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.MAX_METERS)
                assertTrue(candidate.line.length <= SegmentRecord.MAX_LINE_LENGTH)
                assertTrue(candidate.name.isNotBlank())
            }
        }
    }

    @Test
    fun aSimplifiedLineStaysWithinOneMeterOfTheTrail() {
        // A trail wiggling 0.4 m either side every 20 m.
        val trail = (0..200).map { i -> GeoPoint(north(44.4, i * 20.0), -72.7 + (if (i % 2 == 0) 0.4 else -0.4) / metersPerLngDegree) }
        val line = CandidateCutter.simplified(trail)
        assertTrue(line.size < trail.size)
        assertTrue(trail.all { p -> distanceToLine(p, line) <= CandidateCutter.TOLERANCE_M + 0.01 })
    }

    @Test
    fun aSimplifiedLineKeepsASwitchbacksTurn() {
        // 40 m up, a hairpin 10 m across mapped a node every meter or so, and 40 m back down: as a switchback is drawn in OSM.
        val radius = 5.0
        val up = (0..40).map { i -> GeoPoint(north(44.4, i.toDouble()), -72.7) }
        val turn =
            (1 until 16).map { k ->
                val a = Math.PI * k / 16
                GeoPoint(north(44.4, 40 + radius * Math.sin(a)), -72.7 + (radius - radius * Math.cos(a)) / metersPerLngDegree)
            }
        val down = (0..40).map { i -> GeoPoint(north(44.4, 40.0 - i), -72.7 + 2 * radius / metersPerLngDegree) }
        val trail = up + turn + down
        val line = CandidateCutter.simplified(trail)
        assertTrue(trail.all { p -> distanceToLine(p, line) <= CandidateCutter.TOLERANCE_M + 0.01 })
        // A 5 m line kept only the turn's tip; this one rounds it.
        assertTrue(line.size >= 6, "${line.size} points")
    }

    @Test
    fun aLineTooLongForARecordIsSimplifiedFurther() {
        // 48 km zigzagging 30 m either side every 1.6 m: too many points to keep at 1 m.
        val trail = (0..30_000).map { i -> GeoPoint(north(44.4, i * 1.6), -72.7 + (if (i % 2 == 0) 30.0 else -30.0) / metersPerLngDegree) }
        assertTrue(SegmentGeometry.encodePolyline(trail).length > SegmentRecord.MAX_LINE_LENGTH, "the raw line is too long for a record")
        val line = SegmentGeometry.encodePolyline(CandidateCutter.simplified(trail))
        assertTrue(line.length <= SegmentRecord.MAX_LINE_LENGTH, "${line.length} chars")
    }

    @Test
    fun aSimplifiedLineIsTheOneTheAppViewDecodes() {
        // Positions off the polyline's 1e-5 degree grid: measured unrounded, a line can sit just over a minimum the decoded one misses.
        val trail = (0..10).map { i -> GeoPoint(north(44.4, i * 20.0) + 0.000004, -72.7 + (i % 2) * 0.000006) }
        val line = CandidateCutter.simplified(trail)
        assertEquals(SegmentGeometry.decodePolyline(SegmentGeometry.encodePolyline(line)), line)
    }

    private val metersPerLngDegree = 111_195.0 * cos(44.4 * Math.PI / 180)

    /** Meters from [p] to the nearest point of [line], on a local flat projection. */
    private fun distanceToLine(p: GeoPoint, line: List<GeoPoint>): Double =
        line.zipWithNext().minOf { (a, b) ->
            fun xy(q: GeoPoint) = (q.lng - p.lng) * metersPerLngDegree to (q.lat - p.lat) * 111_195.0
            val (ax, ay) = xy(a)
            val (bx, by) = xy(b)
            val dx = bx - ax
            val dy = by - ay
            val t = if (dx == 0.0 && dy == 0.0) 0.0 else (-(ax * dx + ay * dy) / (dx * dx + dy * dy)).coerceIn(0.0, 1.0)
            val x = ax + t * dx
            val y = ay + t * dy
            kotlin.math.sqrt(x * x + y * y).let { if (abs(it) < 1e-9) 0.0 else it }
        }

    @Test
    fun aRelationWhoseDirectionsChangeIsCutIntoRunsWithNoWholeCandidate() {
        val data = osm {
            for (i in 0 until 7) node(i + 1L, north(44.4, i * 500.0), -72.7)
            // Two ways both ways, then a one-way climb, all unnamed under the route.
            way(10, 1, 2, 3, 4, tags = path(null))
            way(11, 4, 5, 6, 7, tags = path(null, "oneway:bicycle" to "yes"))
            relation(200, 10, 11, tags = mapOf("type" to "route", "route" to "mtb", "name" to "Shoreline Trail"))
        }
        val relation = candidates(data).filter { it.kind == TrailKind.RELATION }
        assertTrue(relation.none { it.whole }, "no candidate spans both runs")
        assertTrue(relation.none { it.meters > 1600 })
        val bothWays = relation.filter { it.osmWays == listOf(10L) }
        assertEquals(2, bothWays.size)
        assertTrue(bothWays.none { it.oneWay })
        val climb = relation.single { it.osmWays == listOf(11L) }
        assertTrue(climb.oneWay)
    }

    @Test
    fun rideRunAndHikeEndTheirStretchesAtTheSameNodes() {
        val data = osm {
            for (i in 0..15) node(i + 1L, north(44.4, i * 100.0), -72.7)
            way(100, *(1L..16L).toList().toLongArray(), tags = path("Oak Trail"))
            crossing(30, at = 4, tags = path("Fern Trail"))
            crossing(40, at = 8, tags = path("Pine Trail"))
        }
        fun stretches(group: String) = candidates(data, group).filter { !it.whole }.map { it.line }.toSet()
        val ride = stretches(RIDE)
        assertEquals(ride, stretches(HIKE))
        assertEquals(4, ride.size, "0-700 m and 700-1500 m, each way: the 300 m stretch joins the next for every group")
    }

    @Test
    fun anAlternateLineOfTheTrailsOwnNameIsNoJunction() {
        val data = osm {
            oak(nodes = 9)
            // An informal "Oak Trail" alternate leaving and rejoining the trail.
            node(30, north(44.4, 1_000.0), -72.701)
            way(102, 3, 30, 4, tags = path("Oak Trail", "informal" to "yes"))
        }
        val oak = candidates(data).filter { 102L !in it.osmWays }
        assertTrue(oak.none { ": " in it.name }, oak.map { it.name }.toString())
    }

    @Test
    fun aCandidateHoldsWhatItsWaysSayAboutItsTrail() {
        val data = osm { oak(nodes = 5, spacing = 500.0, "surface" to "gravel", "mtb:scale" to "1") }
        val whole = candidates(data).filter { it.whole }
        assertTrue(whole.isNotEmpty())
        for (candidate in whole) {
            assertEquals(
                TrailAttributes(
                    surfaces = listOf(TrailSurface("gravel", percent = 100)),
                    mtbScale = 1,
                    sources = TrailSources(surface = TrailSource.OSM, mtbScale = TrailSource.OSM),
                ),
                candidate.trail,
            )
        }
    }

    @Test
    fun aCandidateWithNoAttributeDataHoldsNone() {
        val data = osm { oak(nodes = 5) }
        assertTrue(candidates(data).all { it.trail == null })
    }

    @Test
    fun aStretchHoldsOnlyItsOwnWaysAttributes() {
        val data = osm {
            for (i in 0 until 5) node(i + 1L, north(44.4, i * 500.0), -72.7)
            way(100, 1, 2, 3, tags = path("Oak Trail", "surface" to "asphalt"))
            way(101, 3, 4, 5, tags = path("Oak Trail", "surface" to "dirt"))
            crossing(20, at = 3, tags = highway("unclassified", "Fire Road 3"))
        }
        val ride = candidates(data)
        val whole = ride.first { it.whole }
        assertEquals(setOf(TrailSurface("paved", percent = 50), TrailSurface("dirt", percent = 50)), whole.trail?.surfaces?.toSet())
        val stretches = ride.filter { !it.whole }.map { it.trail?.surfaces?.single()?.surface }.toSet()
        assertEquals(setOf("paved", "dirt"), stretches)
    }
}
