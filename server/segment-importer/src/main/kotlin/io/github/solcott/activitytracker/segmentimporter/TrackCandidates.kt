package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.MAX_METERS
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentTracks
import io.github.solcott.activitytracker.lexicon.app.TrackType
import io.github.solcott.activitytracker.lexicon.app.minMeters
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.math.roundToLong
import org.locationtech.jts.algorithm.Area
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Envelope
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.LineString
import org.locationtech.jts.geom.Polygon
import org.locationtech.jts.index.strtree.STRtree
import org.locationtech.jts.operation.linemerge.LineMerger

/**
 * Which OSM ways are lap tracks and of which type (segments/trail-candidates), and which named areas give an unnamed track its name: one
 * table, as [TrailTags] is for trails.
 */
internal object TrackTags {
    private val PUMP_SPORTS = setOf("pump_track", "pumptrack")
    private val RUNNING_SPORTS = setOf("running", "athletics")
    private val MOTOR_SPORTS = setOf("motor", "karting")
    private val VENUE_LEISURE = setOf("stadium", "sports_centre")
    private val VENUE_AMENITY = setOf("school", "college", "university")

    /**
     * The track type [tags] make a way, whether or not it can give a candidate: a pump track (`leisure=pumptrack`, or `leisure=track` with
     * `sport` holding `pump_track` or `pumptrack` or with `bmx=pump_track`); a `highway=raceway` circuit; else a `leisure=track` by its
     * `sport`, a semicolon list read in this order: running or athletics, cycling, bmx, motor or karting. Null for any other way.
     */
    fun typeOf(tags: Map<String, String>): String? {
        val leisure = tags["leisure"]
        val sports = tags["sport"]?.split(';')?.map { it.trim() }.orEmpty()
        val pump = leisure == "pumptrack" || (leisure == "track" && (sports.any { it in PUMP_SPORTS } || tags["bmx"] == "pump_track"))
        return when {
            pump -> TrackType.PUMP
            tags["highway"] == "raceway" -> TrackType.CIRCUIT
            leisure != "track" -> null
            sports.any { it in RUNNING_SPORTS } -> TrackType.RUNNING
            "cycling" in sports -> TrackType.CYCLING
            "bmx" in sports -> TrackType.BMX
            sports.any { it in MOTOR_SPORTS } -> TrackType.CIRCUIT
            else -> null
        }
    }

    /** Whether [tags] make a named stadium, sports centre, school, college or university, whose name an unnamed track inside it takes. */
    fun isVenue(tags: Map<String, String>): Boolean =
        !tags["name"].isNullOrBlank() && (tags["leisure"] in VENUE_LEISURE || tags["amenity"] in VENUE_AMENITY)

    /** Whether a relation is a venue mapped as a multipolygon. */
    fun isVenueRelation(tags: Map<String, String>): Boolean = tags["type"] == "multipolygon" && isVenue(tags)

    /** The word a venue's name is followed by for a track of [type] in it, unless the name already ends with it. */
    fun kindWord(type: String): String =
        when (type) {
            TrackType.RUNNING -> "Track"
            TrackType.CYCLING -> "Velodrome"
            TrackType.PUMP -> "Pump Track"
            TrackType.BMX -> "BMX Track"
            else -> "Circuit"
        }
}

/**
 * Lap tracks as candidates (segments/trail-candidates): each closed way [TrackTags] gives a type gives `track` candidates of that type's
 * sport group, its whole loop, starting and ending at its first node. Running and cycling tracks go counterclockwise, pump and BMX tracks
 * as drawn, circuits by their `oneway` tag or else both ways, each named with its direction. Tracks are never joined to other ways, cut at
 * junctions or shortened by generic words, and the trail rules leave their ways out ([TrailTags.isTrack]).
 */
internal object TrackCandidates {
    /** Why a track way gave no candidate, as the run's report counts them. */
    enum class Skip {
        /** Tagged `area=yes` or `building`: an outline, not a line to go round. */
        AREA,
        INDOOR,
        UNCLOSED,

        /** No name of its own and in no named venue. */
        UNNAMED,
    }

    /** What reading [OsmData]'s track ways gave: the candidates, and how many ways each [Skip] left out. */
    class Read(val candidates: List<Candidate>, val skipped: Map<Skip, Int>)

    fun of(data: OsmData): List<Candidate> = read(data).candidates

    fun read(data: OsmData): Read {
        val venues by lazy { Venues(data) }
        val skipped = sortedMapOf<Skip, Int>()
        val candidates = buildList {
            for (way in data.ways) {
                val type = TrackTags.typeOf(way.tags)?.takeIf { way.rules === TrailTags } ?: continue
                val skip = skipOf(way)
                val name = if (skip == null) way.name ?: venueName(venues, data, way, type) else null
                when {
                    skip != null -> skipped.merge(skip, 1, Int::plus)
                    name == null -> skipped.merge(Skip.UNNAMED, 1, Int::plus)
                    else -> addAll(candidates(data, way, type, name))
                }
            }
        }
        return Read(candidates, skipped)
    }

    /** Why [way] can give no candidate whatever its name, or null when it can. */
    private fun skipOf(way: OsmWay): Skip? {
        val tags = way.tags
        return when {
            tags["indoor"] == "yes" -> Skip.INDOOR
            tags["area"] == "yes" || tags["building"].let { it != null && it != "no" } -> Skip.AREA
            !isClosed(way) -> Skip.UNCLOSED
            else -> null
        }
    }

    /** A loop of at least three distinct nodes whose first and last node are the same. */
    private fun isClosed(way: OsmWay): Boolean = way.nodes.size >= MIN_RING_NODES && way.nodes.first() == way.nodes.last()

    /** The smallest named venue holding [way]'s middle, followed by [type]'s kind word, or null when no venue holds it. */
    private fun venueName(venues: Venues, data: OsmData, way: OsmWay, type: String): String? {
        val middle = siteCentroid(way.nodes.asList().dropLast(1).mapNotNull { data.coords[it] })
        val word = TrackTags.kindWord(type)
        return middle?.let(venues::nameAt)?.let { venue -> if (venue.endsWith(word, ignoreCase = true)) venue else "$venue $word" }
    }

    /** [way]'s candidates of [type], named [name]: one per direction athletes go round it, none when it is too short or too long. */
    private fun candidates(data: OsmData, way: OsmWay, type: String, name: String): List<Candidate> {
        val points = way.nodes.asList().mapNotNull { data.coords[it] }.takeIf { it.size == way.nodes.size } ?: return emptyList()
        // JTS's signed area is negative for a counterclockwise ring, with longitude as x and latitude as y.
        val drawnCcw = Area.ofRingSigned(points.map { Coordinate(it.lng, it.lat) }.toTypedArray()) < 0
        val group = checkNotNull(SegmentTracks.groupOf(type))
        val directions =
            when (type) {
                TrackType.RUNNING,
                TrackType.CYCLING -> listOf(Direction(drawnCcw, null))
                TrackType.PUMP,
                TrackType.BMX -> listOf(Direction(true, null))
                else -> {
                    val allowed = TrailTags.directions(way.tags, group)
                    if (allowed == Directions.BOTH) listOf(Direction(true, sense(drawnCcw)), Direction(false, sense(!drawnCcw)))
                    else listOf(Direction(allowed.forward, null))
                }
            }
        return directions.mapNotNull { direction ->
            val label = direction.label?.let { "$name ($it)" } ?: name
            candidate(way, type, group, label, if (direction.forward) points else points.asReversed(), direction.forward)
        }
    }

    private fun sense(ccw: Boolean): String = if (ccw) "counterclockwise" else "clockwise"

    /** One way round a track: along its way's node order or against it, and the word its name gets when it goes both ways. */
    private class Direction(val forward: Boolean, val label: String?)

    @Suppress("LongParameterList") // The way, what it is, and the one direction this candidate takes.
    private fun candidate(way: OsmWay, type: String, group: String, name: String, points: List<GeoPoint>, forward: Boolean): Candidate? {
        val line = CandidateCutter.simplified(points)
        val length = SegmentGeometry.lengthMeters(line)
        val fits = length >= SegmentSportGroup.minMeters(group, SegmentKind.TRACK) && length <= SegmentSportGroup.MAX_METERS
        if (!fits) return null
        val start = way.nodes.first()
        return Candidate(
            id = CandidateCutter.idOf("$ID_PREFIX$type", listOf(way.id), alongFirstWay = forward, start, start),
            group = group,
            name = CandidateCutter.truncate(name),
            line = SegmentGeometry.encodePolyline(line),
            points = line,
            lengthMeters = length.roundToLong(),
            osmWays = listOf(way.id),
            kind = TrailKind.NAMED,
            whole = true,
            segmentKind = SegmentKind.TRACK,
            oneWay = true,
            trail = TrailAttributeCombiner.combine(listOf(FactsAlong(TrailTags.facts(way.tags, group), length))),
            trackType = type,
        )
    }

    /** The key a track's id hashes in place of a sport group, with its type: `track-running`, so it never meets a run's id. */
    private const val ID_PREFIX = "track-"

    private const val MIN_RING_NODES = 4
}

/**
 * [data]'s named venues ([OsmVenue]) as polygons, each outline its own: a closed way, or a multipolygon's outer ways joined end to end
 * (inner rings are ignored). Looked up by an STR-tree of their bounds.
 */
private class Venues(data: OsmData) {
    private class Outline(val name: String, val polygon: Polygon)

    private val factory = GeometryFactory()
    private val index = STRtree()

    init {
        for (venue in data.venues) {
            val merger = LineMerger()
            for (part in venue.parts) {
                val coords = part.asList().mapNotNull { data.coords[it] }.map { Coordinate(it.lng, it.lat) }
                if (coords.size == part.size && coords.size >= 2) merger.add(factory.createLineString(coords.toTypedArray()))
            }
            for (line in merger.mergedLineStrings) {
                val ring = line as LineString
                if (!ring.isClosed || ring.numPoints < MIN_RING_POINTS) continue
                val polygon = factory.createPolygon(ring.coordinates)
                index.insert(polygon.envelopeInternal, Outline(venue.name, polygon))
            }
        }
    }

    /** The name of the smallest venue holding [point], or null when none does. */
    fun nameAt(point: GeoPoint): String? {
        val at = factory.createPoint(Coordinate(point.lng, point.lat))
        return index
            .query(Envelope(at.coordinate))
            .map { it as Outline }
            .filter { it.polygon.contains(at) }
            .minByOrNull { it.polygon.area }
            ?.name
    }

    private companion object {
        const val MIN_RING_POINTS = 4
    }
}
