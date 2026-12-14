package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteVenue
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import io.github.solcott.activitytracker.lexicon.app.boundsOf
import io.github.solcott.activitytracker.lexicon.textFits
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.math.roundToInt

/**
 * An OSM element that is an indoor venue (sites/site-import): its [type] and [id] key it, placed at [at] with a [radius] in meters from
 * [VenueRadius], carrying what it holds in [venue].
 */
internal data class OsmIndoorVenue(
    val type: OsmMember.Type,
    val id: Long,
    val name: String,
    val at: GeoPoint,
    val radius: Int,
    val venue: SiteVenue,
)

/**
 * What makes an OSM element an indoor venue or one of its facilities (sites/site-import, the wiki's leisure=sports_centre,
 * leisure=swimming_pool, leisure=ice_rink, leisure=track and Climbing pages):
 * - a container is a `leisure=sports_centre` or `leisure=fitness_centre`; a named one is a venue when it holds or is tagged as a facility;
 * - climbing is `sport=climbing` (in a `;` list) on a container: `climbing`, plus `bouldering` with `climbing:boulder=yes`, or `bouldering`
 *   alone when it is tagged so and says no to top rope or sport routes ([climbingOf]);
 * - a pool is a `leisure=swimming_pool`, or `sport=swimming` on a container; a private one gives nothing ([isPrivatePool]);
 * - a rink is a `leisure=ice_rink`, an indoor track a `leisure=track` with `indoor=yes`.
 */
@Suppress("TooManyFunctions") // One reading per tag the venue pass keeps.
internal object VenueTags {
    private val CONTAINERS = setOf("sports_centre", "fitness_centre")
    private val PRIVATE_ACCESS = setOf("private", "no", "customers")
    private val PUBLIC_ACCESS = setOf("yes", "public")
    private val EXCLUDED_POOLS = setOf("wading", "plunge", "hot_tub", "reflecting")
    private val PRIVATE_BUILDINGS =
        setOf("house", "detached", "semidetached_house", "terrace", "bungalow", "residential", "apartments", "hotel")

    /** The pool lengths a record holds, in centimetres: the lexicon's minimum, which no generated constant states, to its maximum. */
    private val POOL_LENGTHS = MIN_POOL_LENGTH_CM..SiteVenue.MAX_POOL_LENGTH
    private val METRES = Regex("""^\s*(\d+(?:[.,]\d+)?)\s*(?:m)?\s*$""")

    private fun values(tags: Map<String, String>, key: String): List<String> = tags[key]?.split(';')?.map { it.trim() }.orEmpty()

    fun isContainer(tags: Map<String, String>): Boolean = tags["leisure"] in CONTAINERS

    fun isPool(tags: Map<String, String>): Boolean = tags["leisure"] == "swimming_pool"

    fun isRink(tags: Map<String, String>): Boolean = tags["leisure"] == "ice_rink"

    fun isIndoorTrack(tags: Map<String, String>): Boolean = tags["leisure"] == "track" && tags["indoor"] == "yes"

    /** The facility an element itself is ([isPool], [isRink], [isIndoorTrack]), or null. */
    fun facilityOf(tags: Map<String, String>): String? =
        when {
            isPool(tags) -> VenueFacility.POOL
            isRink(tags) -> VenueFacility.ICE_RINK
            isIndoorTrack(tags) -> VenueFacility.INDOOR_TRACK
            else -> null
        }

    /** Whether the reader keeps an element for the venue pass: a container, or a facility its own tags don't already rule out. */
    fun mayBeVenue(tags: Map<String, String>): Boolean = isContainer(tags) || (facilityOf(tags) != null && !isPrivatePool(tags))

    /** Whether a pool's own tags rule it out: `access=private|no|customers`, or a wading, plunge, hot tub or reflecting pool. */
    fun isPrivatePool(tags: Map<String, String>): Boolean =
        isPool(tags) && (values(tags, "access").firstOrNull() in PRIVATE_ACCESS || tags["swimming_pool"] in EXCLUDED_POOLS)

    /** Whether an element says it's open to everyone: `access=yes|public`, which keeps a pool in a residential area or a house. */
    fun isPublic(tags: Map<String, String>): Boolean = values(tags, "access").firstOrNull() in PUBLIC_ACCESS

    fun isResidential(tags: Map<String, String>): Boolean = tags["landuse"] == "residential"

    fun isPrivateBuilding(tags: Map<String, String>): Boolean = tags["building"] in PRIVATE_BUILDINGS

    /** Whether the venue pass reads an element: a container, a facility or a private area. */
    fun isVenueRead(tags: Map<String, String>): Boolean = isContainer(tags) || facilityOf(tags) != null || isPrivateArea(tags)

    /** Whether an area may hold a private pool: a residential landuse or a house, apartment or hotel building. */
    fun isPrivateArea(tags: Map<String, String>): Boolean = isResidential(tags) || isPrivateBuilding(tags)

    /** A container's own facilities, from its tags: its climbing ([climbingOf]) and a pool for `sport=swimming`. */
    fun ownFacilitiesOf(tags: Map<String, String>): List<String> {
        if (!isContainer(tags)) return emptyList()
        val sports = values(tags, "sport")
        return climbingOf(tags) + if ("swimming" in sports) listOf(VenueFacility.POOL) else emptyList()
    }

    /**
     * A container's climbing: none without `sport=climbing`; `bouldering` alone when it's tagged `climbing:boulder=yes`, says no to top
     * rope or sport routes and yes to neither; `climbing` and `bouldering` with `climbing:boulder=yes` otherwise; else `climbing`.
     */
    fun climbingOf(tags: Map<String, String>): List<String> {
        val roped = listOf(tags["climbing:toprope"], tags["climbing:sport"])
        return when {
            "climbing" !in values(tags, "sport") -> emptyList()
            !says(tags["climbing:boulder"]) -> listOf(VenueFacility.CLIMBING)
            roped.any { it == "no" } && roped.none(::says) -> listOf(VenueFacility.BOULDERING)
            else -> listOf(VenueFacility.CLIMBING, VenueFacility.BOULDERING)
        }
    }

    /** Whether a climbing style tag says yes: `yes` or a count of routes above zero. */
    private fun says(value: String?): Boolean = value == "yes" || (value?.trim()?.toIntOrNull() ?: 0) > 0

    /** A pool's `length` in metres as whole centimetres, or null when it isn't a plain length within the record's bounds. */
    fun poolLengthOf(tags: Map<String, String>): Int? {
        val metres = tags["length"]?.let { METRES.find(it)?.groupValues?.get(1) }?.replace(',', '.')?.toDoubleOrNull() ?: return null
        return (metres * CM_PER_METRE).roundToInt().takeIf { it in POOL_LENGTHS }
    }

    private const val CM_PER_METRE = 100
    private const val MIN_POOL_LENGTH_CM = 1000
}

/** How far around a venue's centre it covers, in meters: half its outline's bounding-box diagonal, within its kind's bounds. */
internal object VenueRadius {
    fun of(points: List<GeoPoint>): Int {
        val bounds = SiteKind.boundsOf(SiteKind.VENUE)
        if (points.size < 2) return bounds.default
        val corner = GeoPoint(points.minOf { it.lat }, points.minOf { it.lng })
        val opposite = GeoPoint(points.maxOf { it.lat }, points.maxOf { it.lng })
        return (SegmentGeometry.distanceMeters(corner, opposite) / 2).roundToInt().coerceIn(bounds.min, bounds.max)
    }
}

/** An element the venue pass reads: its tags, points, centre, outline rings and, for a relation, its members. */
@Suppress("LongParameterList") // What one OSM element brings, read once by the pass.
private class VenueElement(
    val type: OsmMember.Type,
    val id: Long,
    val tags: Map<String, String>,
    val points: List<GeoPoint>,
    val centre: GeoPoint,
    val rings: List<List<GeoPoint>>,
    val members: Set<Pair<OsmMember.Type, Long>>,
) {
    val key = type to id

    /** Its name, when it has one a site record can hold. */
    val name: String? =
        tags["name"]?.trim()?.takeIf { it.isNotEmpty() && textFits(it, SiteRecord.MAX_NAME_LENGTH, SiteRecord.MAX_NAME_GRAPHEMES) }

    val extent: Double = points.maxOfOrNull { SegmentGeometry.distanceMeters(centre, it) } ?: 0.0

    fun holds(other: VenueElement): Boolean = other !== this && (other.key in members || rings.any { inRing(other.centre, it) })
}

/**
 * The venue pass (sites/site-import): each named container holding or tagged as a facility, with every facility inside it, and each named
 * pool, rink or indoor track inside no named container, sorted by type and id. A facility belongs to the smallest named container holding
 * it. A pool its tags rule out ([VenueTags.isPrivatePool]), or that lies in a house, apartment or hotel building, or, outside a named
 * container, in a residential area, counts for nothing unless it's tagged public ([VenueTags.isPublic]).
 */
internal fun OsmData.indoorVenues(): List<OsmIndoorVenue> {
    val pass = VenuePass(venueElements())
    val venues =
        pass.containers.mapNotNull { container ->
            val inside = pass.held[container].orEmpty()
            container.toVenue(VenueTags.ownFacilitiesOf(container.tags) + inside.mapNotNull { VenueTags.facilityOf(it.tags) }, inside)
        } + pass.standalone.mapNotNull { it.toVenue(listOfNotNull(VenueTags.facilityOf(it.tags)), listOf(it)) }
    return venues.sortedWith(compareBy({ it.type }, { it.id }))
}

/** Which named container holds each facility of [elements] that counts ([held]), and the named facilities no container holds. */
private class VenuePass(elements: List<VenueElement>) {
    private val areas = elements.filter { VenueTags.isPrivateArea(it.tags) && it.rings.isNotEmpty() }
    val containers = elements.filter { VenueTags.isContainer(it.tags) && it.name != null }
    val held = mutableMapOf<VenueElement, MutableList<VenueElement>>()
    val standalone = mutableListOf<VenueElement>()

    init {
        for (facility in elements.filter { VenueTags.facilityOf(it.tags) != null && !VenueTags.isContainer(it.tags) }) {
            val container = containers.filter { it.holds(facility) }.minByOrNull { it.extent }
            when {
                !counts(facility, container) -> Unit
                container != null -> held.getOrPut(container) { mutableListOf() } += facility
                facility.name != null -> standalone += facility
            }
        }
    }

    private fun inArea(element: VenueElement, which: (Map<String, String>) -> Boolean): Boolean = areas.any { area ->
        area !== element && which(area.tags) && area.rings.any { inRing(element.centre, it) }
    }

    /** Whether [facility] counts: anything but a pool does; a pool unless private ([VenueTags.isPrivatePool], or in a private area). */
    private fun counts(facility: VenueElement, container: VenueElement?): Boolean {
        val tags = facility.tags
        if (!VenueTags.isPool(tags)) return true
        val inPrivateArea =
            inArea(facility, VenueTags::isPrivateBuilding) || container == null && inArea(facility, VenueTags::isResidential)
        return !VenueTags.isPrivatePool(tags) && (VenueTags.isPublic(tags) || !inPrivateArea)
    }
}

/** The venue [this] is with [facilities], its pool length the longest of [pools]'; null with no facility. */
private fun VenueElement.toVenue(facilities: List<String>, pools: List<VenueElement>): OsmIndoorVenue? {
    val kept = VenueFacility.all.filter { it in facilities }
    if (kept.isEmpty()) return null
    val poolLength =
        if (VenueFacility.POOL !in kept) null
        else pools.filter { VenueTags.isPool(it.tags) }.mapNotNull { VenueTags.poolLengthOf(it.tags) }.maxOrNull()
    return OsmIndoorVenue(
        type,
        id,
        requireNotNull(name),
        centre,
        VenueRadius.of(if (type == OsmMember.Type.NODE) emptyList() else points),
        SiteVenue(facilities = kept, poolLength = poolLength),
    )
}

/** Every container, facility and private area the venue pass may read with a known position, with its outline rings. */
private fun OsmData.venueElements(): List<VenueElement> {
    val waysById = ways.associateBy { it.id }
    val nodesById = nodes.associateBy { it.id }
    fun pointOf(id: Long): GeoPoint? = coords[id] ?: nodesById[id]?.let { GeoPoint(it.lat, it.lng) }
    fun wayPoints(way: OsmWay): List<GeoPoint> = way.nodes.distinct().mapNotNull(::pointOf)
    fun ringOf(way: OsmWay): List<GeoPoint>? =
        way.nodes
            .takeIf { it.size >= MIN_VENUE_RING_NODES && it.first() == it.last() }
            ?.toList()
            ?.mapNotNull(::pointOf)
            ?.takeIf { it.size >= MIN_VENUE_RING_NODES }
    fun memberPoints(member: OsmMember): List<GeoPoint> =
        when (member.type) {
            OsmMember.Type.WAY -> waysById[member.ref]?.let(::wayPoints).orEmpty()
            OsmMember.Type.NODE -> listOfNotNull(pointOf(member.ref))
            OsmMember.Type.RELATION -> emptyList()
        }
    fun element(
        type: OsmMember.Type,
        id: Long,
        tags: Map<String, String>,
        points: List<GeoPoint>,
        rings: List<List<GeoPoint>>,
        members: Set<Pair<OsmMember.Type, Long>> = emptySet(),
    ) =
        siteCentroid(points)
            ?.takeIf { VenueTags.isVenueRead(tags) }
            ?.let { centre -> VenueElement(type, id, tags, points, centre, rings, members) }
    return nodes.mapNotNull { element(OsmMember.Type.NODE, it.id, it.tags, listOf(GeoPoint(it.lat, it.lng)), emptyList()) } +
        ways.mapNotNull { way -> element(OsmMember.Type.WAY, way.id, way.tags, wayPoints(way), listOfNotNull(ringOf(way))) } +
        relations.mapNotNull { rel ->
            val outer = rel.members.filter { it.type == OsmMember.Type.WAY && it.role != "inner" }
            element(
                OsmMember.Type.RELATION,
                rel.id,
                rel.tags,
                outer.flatMap(::memberPoints).distinct().ifEmpty { rel.members.flatMap(::memberPoints).distinct() },
                outer.mapNotNull { waysById[it.ref]?.let(::ringOf) },
                rel.members.mapTo(mutableSetOf()) { it.type to it.ref },
            )
        }
}

/**
 * Where the venue pass needs to know what area a pool lies in: each pool its own tags keep and that isn't tagged public. The reader reads
 * the residential areas and private buildings around these only ([OsmReader.readDiveSites]), not a whole region's.
 */
internal fun OsmData.poolsToPlace(): List<GeoPoint> =
    venueElements()
        .filter { VenueTags.isPool(it.tags) && !VenueTags.isPrivatePool(it.tags) && !VenueTags.isPublic(it.tags) }
        .map {
            it.centre
        }

private const val MIN_VENUE_RING_NODES = 4
