package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.MOTOR
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.RIDE
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.RUN
import io.github.solcott.activitytracker.lexicon.app.TrackType
import io.github.solcott.activitytracker.lexicon.app.TrailSurfaces
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import java.io.StringWriter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.locationtech.jts.algorithm.Area
import org.locationtech.jts.geom.Coordinate

/** Lap tracks as candidates (segments/trail-candidates), one test per scenario of the spec and the rules around them. */
class TrackCandidatesTest {
    private val lat = 40.5
    private val lng = -111.9

    /**
     * A closed way's nodes from [firstId]: [n] nodes on a circle round [atLat], [lng] whose polygon is [meters] round, counterclockwise
     * unless [ccw] is false, the first node again at the end.
     */
    private fun OsmBuilder.loop(firstId: Long, atLat: Double, meters: Double, n: Int = 24, ccw: Boolean = true): LongArray {
        val r = meters / (2 * n * sin(PI / n))
        val ids =
            (0 until n).map { k ->
                val t = 2 * PI * k / n * (if (ccw) 1 else -1)
                val id = firstId + k
                node(id, atLat + r * sin(t) / METERS_PER_DEGREE, lng + r * cos(t) / (METERS_PER_DEGREE * cos(atLat * PI / 180)))
                id
            }
        return (ids + ids.first()).toLongArray()
    }

    private fun OsmBuilder.track(id: Long, nodes: LongArray, vararg tags: Pair<String, String>) = way(id, *nodes, tags = mapOf(*tags))

    private fun tracksOf(data: OsmData): List<Candidate> = TrackCandidates.of(data)

    private fun ccw(points: List<GeoPoint>): Boolean = Area.ofRingSigned(points.map { Coordinate(it.lng, it.lat) }.toTypedArray()) < 0

    @Test
    fun aSchoolRunningTrackIsOneRunTrack() {
        val data = osm {
            track(10, loop(1, lat, 400.0), "leisure" to "track", "sport" to "athletics", "name" to "Highland High Track")
        }
        val track = tracksOf(data).single()
        assertEquals(RUN to SegmentKind.TRACK, track.group to track.segmentKind)
        assertEquals(TrackType.RUNNING, track.trackType)
        assertEquals("Highland High Track", track.name)
        assertEquals(400.0, track.lengthMeters.toDouble(), 3.0)
        assertTrue(track.oneWay && track.whole)
        assertEquals(track.points.first(), track.points.last(), "closed exactly")
    }

    @Test
    fun aMotocrossTrackGivesNothing() {
        val data = osm { track(10, loop(1, lat, 800.0), "leisure" to "track", "sport" to "motocross", "name" to "MX Park") }
        assertTrue(candidatesOf(data, ClosureFilter(emptyList())).isEmpty())
    }

    @Test
    fun aPumpTrackIsARidePumpTrack() {
        val data = osm {
            track(10, loop(1, lat, 140.0), "leisure" to "track", "sport" to "bmx", "bmx" to "pump_track", "name" to "Lehi Pump Track")
        }
        val track = tracksOf(data).single()
        assertEquals(Triple(RIDE, TrackType.PUMP, "Lehi Pump Track"), Triple(track.group, track.trackType, track.name))
    }

    @Test
    fun everyPumpTrackTaggingIsAPumpTrack() {
        assertEquals(TrackType.PUMP, TrackTags.typeOf(mapOf("leisure" to "pumptrack")))
        assertEquals(TrackType.PUMP, TrackTags.typeOf(mapOf("leisure" to "track", "sport" to "bmx;pump_track")))
        assertEquals(TrackType.PUMP, TrackTags.typeOf(mapOf("leisure" to "track", "sport" to "pumptrack")))
        assertEquals(TrackType.BMX, TrackTags.typeOf(mapOf("leisure" to "track", "sport" to "bmx")))
        assertEquals(TrackType.RUNNING, TrackTags.typeOf(mapOf("leisure" to "track", "sport" to "soccer;athletics")))
        assertEquals(TrackType.CYCLING, TrackTags.typeOf(mapOf("leisure" to "track", "sport" to "cycling")))
        assertEquals(TrackType.CIRCUIT, TrackTags.typeOf(mapOf("leisure" to "track", "sport" to "motor")))
        assertEquals(TrackType.CIRCUIT, TrackTags.typeOf(mapOf("leisure" to "track", "sport" to "karting")))
        assertNull(TrackTags.typeOf(mapOf("leisure" to "track", "sport" to "horse_racing")))
        assertNull(TrackTags.typeOf(mapOf("leisure" to "track")))
    }

    @Test
    fun aKartCircuitIsAMotorCircuit() {
        val data = osm { track(10, loop(1, lat, 1120.0, n = 40), "highway" to "raceway", "sport" to "karting", "name" to "Miller Kart") }
        val tracks = tracksOf(data)
        assertEquals(2, tracks.size)
        assertTrue(tracks.all { it.group == MOTOR && it.trackType == TrackType.CIRCUIT && it.segmentKind == SegmentKind.TRACK })
        assertEquals(1120.0, tracks.first().lengthMeters.toDouble(), 6.0)
    }

    @Test
    fun aTrackMappedAsAnAreaGivesNothing() {
        val data = osm {
            track(10, loop(1, lat, 400.0), "leisure" to "track", "sport" to "running", "area" to "yes", "name" to "Oval")
            track(11, loop(101, lat + 0.01, 400.0), "leisure" to "track", "sport" to "running", "building" to "yes", "name" to "Hall")
        }
        assertTrue(candidatesOf(data, ClosureFilter(emptyList())).isEmpty())
        assertEquals(mapOf(TrackCandidates.Skip.AREA to 2), TrackCandidates.read(data).skipped)
    }

    @Test
    fun anIndoorVelodromeGivesNothing() {
        val data = osm {
            track(10, loop(1, lat, 250.0), "leisure" to "track", "sport" to "cycling", "indoor" to "yes", "name" to "Velodrome")
        }
        assertTrue(candidatesOf(data, ClosureFilter(emptyList())).isEmpty())
        assertEquals(mapOf(TrackCandidates.Skip.INDOOR to 1), TrackCandidates.read(data).skipped)
    }

    @Test
    fun aRacewayThatDoesntCloseGivesNothing() {
        val data = osm {
            val ring = loop(1, lat, 1500.0, n = 30)
            // Three ways meeting end to end round the circuit, none closed on its own.
            way(10, *ring.copyOfRange(0, 11), tags = mapOf("highway" to "raceway", "name" to "Speedway"))
            way(11, *ring.copyOfRange(10, 21), tags = mapOf("highway" to "raceway", "name" to "Speedway"))
            way(12, *ring.copyOfRange(20, 31), tags = mapOf("highway" to "raceway", "name" to "Speedway"))
        }
        assertTrue(candidatesOf(data, ClosureFilter(emptyList())).isEmpty(), "no track, and no trail either")
        assertEquals(mapOf(TrackCandidates.Skip.UNCLOSED to 3), TrackCandidates.read(data).skipped)
    }

    @Test
    fun anUnnamedTrackInASchoolTakesItsName() {
        val data = osm {
            square(500, lat, 200.0)
            way(600, 500, 501, 502, 503, 500, tags = mapOf("amenity" to "school", "name" to "Highland High School"))
            track(10, loop(1, lat, 400.0), "leisure" to "track", "sport" to "running")
        }
        assertEquals(listOf("Highland High School Track"), tracksOf(data).map { it.name })
    }

    @Test
    fun theSmallestVenueNamesTheTrackAndAMultipolygonCounts() {
        val data = osm {
            square(500, lat, 800.0)
            way(600, 500, 501, 502, 503, 500, tags = mapOf("amenity" to "university", "name" to "State University"))
            // The stadium, a multipolygon of two outer ways joined end to end.
            square(510, lat, 150.0)
            way(610, 510, 511, 512, tags = emptyMap())
            way(611, 512, 513, 510, tags = emptyMap())
            relation(700, 610, 611, tags = mapOf("type" to "multipolygon", "leisure" to "stadium", "name" to "Rice Track"))
            track(10, loop(1, lat, 400.0), "leisure" to "track", "sport" to "athletics")
        }
        assertEquals(listOf("Rice Track"), tracksOf(data).map { it.name }, "the stadium's name already ends with Track")
    }

    @Test
    fun anUnnamedTrackInNoVenueGivesNothing() {
        val data = osm {
            square(500, north(lat, 2000.0), 200.0)
            way(600, 500, 501, 502, 503, 500, tags = mapOf("amenity" to "school", "name" to "Faraway School"))
            track(10, loop(1, lat, 400.0), "leisure" to "track", "sport" to "running")
        }
        assertTrue(tracksOf(data).isEmpty())
        assertEquals(mapOf(TrackCandidates.Skip.UNNAMED to 1), TrackCandidates.read(data).skipped)
    }

    @Test
    fun aTrackDrawnClockwiseRunsCounterclockwiseFromItsFirstNode() {
        val data = osm { track(10, loop(1, lat, 400.0, ccw = false), "leisure" to "track", "sport" to "running", "name" to "Oval") }
        val first = checkNotNull(data.coords[1])
        val track = tracksOf(data).single()
        assertFalse(ccw(data.ways.single().nodes.map { checkNotNull(data.coords[it]) }), "drawn clockwise")
        assertTrue(ccw(track.points))
        assertTrue(SegmentGeometry.distanceMeters(first, track.points.first()) < 0.5, "starts at the way's first node")
        assertEquals(track.points.first(), track.points.last())
    }

    @Test
    fun aCycleTrackGoesCounterclockwiseAndAPumpTrackAsDrawn() {
        val data = osm {
            track(10, loop(1, lat, 2100.0, n = 48), "leisure" to "track", "sport" to "cycling", "name" to "Circuit A")
            track(11, loop(101, lat + 0.02, 2100.0, n = 48, ccw = false), "leisure" to "track", "sport" to "cycling", "name" to "B")
            track(12, loop(201, lat + 0.04, 140.0, ccw = false), "leisure" to "track", "sport" to "bmx", "name" to "C BMX Track")
        }
        val byName = tracksOf(data).associateBy { it.name }
        assertTrue(ccw(byName.getValue("Circuit A").points))
        assertTrue(ccw(byName.getValue("B").points))
        assertFalse(ccw(byName.getValue("C BMX Track").points), "a BMX track goes as drawn")
        assertEquals(TrackType.BMX, byName.getValue("C BMX Track").trackType)
    }

    @Test
    fun aTwoWayCircuitGivesBothWaysOnOneLine() {
        val data = osm { track(10, loop(1, lat, 1120.0, n = 40), "highway" to "raceway", "name" to "Miller East Course") }
        val byName = tracksOf(data).associateBy { it.name }
        assertEquals(setOf("Miller East Course (clockwise)", "Miller East Course (counterclockwise)"), byName.keys)
        val clockwise = byName.getValue("Miller East Course (clockwise)")
        val counter = byName.getValue("Miller East Course (counterclockwise)")
        assertFalse(ccw(clockwise.points))
        assertTrue(ccw(counter.points))
        assertTrue(clockwise.oneWay && counter.oneWay)
        assertTrue(clockwise.id != counter.id)
        assertTrue(SegmentGeometry.sameLine(clockwise.points, counter.points), "one segment group")
    }

    @Test
    fun aOneWayCircuitGoesByItsOnewayTag() {
        val data = osm {
            track(10, loop(1, lat, 1120.0, n = 40), "highway" to "raceway", "name" to "Forward", "oneway" to "yes")
            track(11, loop(101, lat + 0.02, 1120.0, n = 40), "highway" to "raceway", "name" to "Backward", "oneway" to "-1")
        }
        val byName = tracksOf(data).associateBy { it.name }
        assertEquals(setOf("Forward", "Backward"), byName.keys)
        assertTrue(ccw(byName.getValue("Forward").points), "drawn counterclockwise, gone that way")
        assertFalse(ccw(byName.getValue("Backward").points), "drawn counterclockwise, gone against it")
    }

    @Test
    fun aTinyPumpTrackGivesNothing() {
        val data = osm { track(10, loop(1, lat, 40.0), "leisure" to "pumptrack", "name" to "Tiny") }
        assertTrue(tracksOf(data).isEmpty())
    }

    @Test
    fun aRerunGivesTheSameIdNeverARunsId() {
        fun data() = osm { track(10, loop(1, lat, 400.0), "leisure" to "track", "sport" to "running", "name" to "Oval") }
        val id = tracksOf(data()).single().id
        assertEquals(id, tracksOf(data()).single().id)
        val runIds = listOf(true, false).map { CandidateCutter.idOf(RUN, listOf(10L), alongFirstWay = it, 1, 1) }
        assertTrue(id !in runIds)
        val pump = osm { track(10, loop(1, lat, 400.0), "leisure" to "pumptrack", "name" to "Oval") }
        assertTrue(tracksOf(pump).single().id != id, "a type of its own")
    }

    @Test
    fun aTrackWayGivesNoTrailCandidate() {
        val data = osm {
            track(10, loop(1, lat, 400.0), "leisure" to "track", "sport" to "running", "highway" to "footway", "name" to "Oval")
        }
        assertTrue(TrailTags.isTrack(data.ways.single().tags))
        assertTrue(TrailTags.wayGroups(data.ways.single().tags).isEmpty())
        val candidates = candidatesOf(data, ClosureFilter(emptyList()))
        assertEquals(listOf(SegmentKind.TRACK), candidates.map { it.segmentKind })
    }

    @Test
    fun noTrailCrossesATrackWayAsSharedTread() {
        val running = mapOf("leisure" to "track", "sport" to "running", "highway" to "footway")
        val raceway = mapOf("highway" to "raceway", "sport" to "karting")
        for (group in listOf(RUN, RIDE)) {
            assertFalse(TrailTags.crossable(running, group), "a running track, $group")
            assertFalse(TrailTags.crossable(raceway, group), "a raceway, $group")
        }
        assertTrue(TrailTags.crossable(mapOf("highway" to "footway"), RUN))
    }

    @Test
    fun aTrackCarriesItsSurface() {
        val data = osm {
            track(10, loop(1, lat, 140.0), "leisure" to "pumptrack", "surface" to "asphalt", "name" to "Paved Pump Track")
        }
        assertEquals(listOf(TrailSurfaces.PAVED), tracksOf(data).single().trail?.surfaces?.map { it.surface })
    }

    @Test
    fun theCandidatesFileCarriesATracksKindAndType() {
        val data = osm { track(10, loop(1, lat, 400.0), "leisure" to "track", "sport" to "running", "name" to "Oval") }
        val out = StringWriter()
        write(out, "us-utah", null, candidatesOf(data, ClosureFilter(emptyList())))
        val read = readCandidates(out.toString().lineSequence()).candidates.single()
        assertEquals(Triple(SegmentKind.TRACK, TrackType.RUNNING, true), Triple(read.kind, read.trackType, read.oneWay))
    }

    /** Four nodes from [firstId] at the corners of a square [half] meters from its centre at [atLat], [lng], counterclockwise. */
    private fun OsmBuilder.square(firstId: Long, atLat: Double, half: Double) {
        val c = cos(atLat * PI / 180)
        listOf(-1 to -1, 1 to -1, 1 to 1, -1 to 1).forEachIndexed { i, (x, y) ->
            node(firstId + i, atLat + y * half / METERS_PER_DEGREE, lng + x * half / (METERS_PER_DEGREE * c))
        }
    }

    private companion object {
        const val METERS_PER_DEGREE = 111_195.0
    }
}
