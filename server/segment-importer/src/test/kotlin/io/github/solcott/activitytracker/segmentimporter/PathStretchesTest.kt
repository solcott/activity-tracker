package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.PathCredit
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.math.abs
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The stretches a path takes from the agency paths folded into it (segments/path-import, "A path takes the stretches of the paths…"). */
class PathStretchesTest {
    private val lat = 40.5
    private val lng = -111.85
    private val usfs = Triple("agency", "PDDL-1.0", "USDA Forest Service")

    private fun at(northM: Double, eastM: Double = 0.0) = GeoPoint(north(lat, northM), lng + eastM / (111_320.0 * cos(Math.toRadians(lat))))

    /** A line from [fromM] to [toM] north of the origin, [eastM] east of it, a point every 50 m. */
    private fun line(fromM: Double, toM: Double, eastM: Double = 0.0): String {
        val steps = (abs(toM - fromM) / 50).toInt()
        return SegmentGeometry.encodePolyline((0..steps).map { at(fromM + (toM - fromM) * it / steps, eastM) })
    }

    private fun osm(id: String, name: String, vararg lines: String) =
        PathEntry(id, PathKind.TRAIL, name, lines.toList(), PathPieces.lengthOf(lines.toList()), "osm", "ODbL-1.0", "OpenStreetMap")

    private fun agency(id: String, name: String, vararg lines: String, credit: Triple<String, String, String> = usfs) =
        PathEntry(id, PathKind.TRAIL, name, lines.toList(), PathPieces.lengthOf(lines.toList()), credit.first, credit.second, credit.third)

    private fun folded(vararg paths: PathEntry) = TrailPaths.folded(paths.toList(), names = NameAgreement(GenericWords.ENGLISH))

    @Test
    fun aNameFoldAt65PercentGainsItsStretch() {
        // The Forest Service's Beck Hollow follows the OSM trail for 3 km of its 4.6 km, then runs on 1.6 km past its end.
        val paths = folded(osm("osm", "Beck Hollow Trail", line(0.0, 3_000.0)), agency("usfs", "Beck Hollow", line(0.0, 4_600.0, 5.0)))
        val path = paths.single()
        assertEquals("osm", path.id)
        assertEquals(2, path.lines.size, "its own piece and the stretch")
        assertEquals(
            listOf(PathCredit(listOf(1), source = "agency", license = "PDDL-1.0", attribution = "USDA Forest Service")),
            path.credits,
        )
        assertTrue(path.lengthMeters in 4_550..4_650, "length ${path.lengthMeters}")
        val stretch = SegmentGeometry.decodePolyline(path.lines[1])!!
        assertTrue(SegmentGeometry.distanceMeters(stretch.first(), at(3_000.0)) < 1.0, "the stretch starts where the OSM line ends")
    }

    @Test
    fun aStretchAlongAnotherTrailStaysItsOwn() {
        // Its last 1.6 km run along Hidden Meadows Foot Path instead.
        val paths =
            folded(
                osm("osm", "Beck Hollow Trail", line(0.0, 3_000.0)),
                osm("hidden", "Hidden Meadows Foot Path", line(3_000.0, 4_600.0)),
                agency("usfs", "Beck Hollow", line(0.0, 4_600.0, 5.0)),
            )
        assertEquals(setOf("osm", "hidden"), paths.map { it.id }.toSet())
        assertTrue(paths.all { it.lines.size == 1 && it.credits == null }, "no path gains a stretch")
    }

    @Test
    fun aShortStretchAtTheEndIsLeftOut() {
        // 30 m turning off the end of a trail that follows the OSM one for 3 km.
        val turn = SegmentGeometry.encodePolyline(SegmentGeometry.decodePolyline(line(0.0, 3_000.0, 5.0))!! + at(3_000.0, 35.0))
        val path = folded(osm("osm", "Beck Hollow Trail", line(0.0, 3_000.0)), agency("usfs", "Beck Hollow", turn)).single()
        assertEquals(1, path.lines.size)
        assertNull(path.credits)
    }

    @Test
    fun aStretchFromTheSameSourceHasNoCredit() {
        val draper = Triple("agency", "CC-BY-4.0", "Draper City GIS Division")
        val kept = agency("draper", "Sadler Trail", line(0.0, 3_000.0), credit = draper)
        val ugrc = agency("ugrc", "Sadler Trail", line(0.0, 3_200.0, 5.0), credit = draper)
        val path = extended(kept, listOf(ugrc), kept)
        assertEquals(2, path.lines.size)
        assertNull(path.credits)
    }

    @Test
    fun twoTrailsAlongOneStretchGiveItOnce() {
        val kept = osm("osm", "Beck Hollow Trail", line(0.0, 3_000.0))
        val usfs = agency("a-usfs", "Beck Hollow", line(0.0, 4_000.0, 5.0))
        val ugrc = agency("b-ugrc", "Beck Hollow", line(0.0, 4_000.0, -5.0), credit = Triple("agency", "CC-BY-4.0", "UGRC"))
        val path = extended(kept, listOf(ugrc, usfs), kept)
        assertEquals(2, path.lines.size, "one stretch")
        assertEquals("USDA Forest Service", path.credits?.single()?.attribution, "from the path whose id sorts first")
    }

    @Test
    fun tooManyPiecesKeepTheLongestStretches() {
        // 60 short pieces of its own far west, and 9 agency pieces of 100 to 900 m that no path follows.
        val kept = osm("osm", "Long Trail", *(0 until 60).map { line(0.0, 100.0, -10_000.0 - it * 100.0) }.toTypedArray())
        val pieces = (0 until 9).map { i -> line(i * 2_000.0, i * 2_000.0 + 100.0 + i * 100.0, 500.0) }
        val path = extended(kept, listOf(agency("usfs", "Long Trail", *pieces.toTypedArray())), kept)
        assertEquals(64, path.lines.size)
        val gained = path.lines.drop(60).map { PathPieces.lengthOf(listOf(it)) }
        assertTrue(gained.all { it >= 590 }, "the 4 longest stretches, of 600 to 900 m: $gained")
    }

    @Test
    fun aLongStretchIsCutIntoPiecesThatFitARecord() {
        // 87 km of the Forest Service's trail past the OSM one's end: cut as a path's own line is, under 40 km a piece.
        val kept = osm("osm", "Long Trail", line(0.0, 3_000.0))
        val path = extended(kept, listOf(agency("usfs", "Long Trail", line(0.0, 90_000.0, 5.0))), kept)
        assertEquals(4, path.lines.size, "its own piece and the stretch in 3")
        assertEquals(listOf(1, 2, 3), path.credits?.single()?.pieces)
        assertTrue(path.lines.drop(1).all { PathPieces.lengthOf(listOf(it)) <= 40_000 }, "each piece within 40 km")
    }

    @Test
    fun twoPathsNeverGainOneStretch() {
        // Beck Hollow runs on 1.5 km past its OSM trail; Peak Trail runs back 2 km from its own over that same stretch. Beck Hollow's path,
        // first, takes the stretch; Peak Trail's gains only the 500 m left.
        val paths =
            folded(
                osm("beck", "Beck Hollow Trail", line(0.0, 3_000.0)),
                osm("peak", "Peak Trail", line(5_000.0, 11_000.0)),
                agency("usfs-beck", "Beck Hollow", line(0.0, 4_500.0, 5.0)),
                agency("usfs-peak", "Peak Trail", line(3_000.0, 11_000.0, 5.0)),
            )
        val gained = paths.associate { path -> path.id to path.lines.drop(1).sumOf { PathPieces.lengthOf(listOf(it)) } }
        assertEquals(setOf("beck", "peak"), gained.keys)
        assertTrue(gained.getValue("beck") in 1_400..1_600, "Beck Hollow's stretch: ${gained.getValue("beck")}")
        assertTrue(gained.getValue("peak") in 400..600, "only what Beck Hollow's path didn't take: ${gained.getValue("peak")}")
    }

    private fun extended(path: PathEntry, absorbed: List<PathEntry>, vararg kept: PathEntry): PathEntry {
        val all = kept.toList() + absorbed
        val lines = all.associate { p -> p.id to p.lines.map { SegmentGeometry.decodePolyline(it)!! } }
        return PathStretches.extended(path, absorbed, kept.toList(), lines::getValue) { PathBox.of(lines.getValue(it).flatten()) }
    }
}
