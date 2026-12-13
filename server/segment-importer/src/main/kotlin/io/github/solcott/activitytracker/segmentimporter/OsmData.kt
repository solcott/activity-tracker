package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.DiveType
import io.github.solcott.activitytracker.lexicon.app.ELEVATIONS
import io.github.solcott.activitytracker.lexicon.app.SiteAccess
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.textFits
import io.github.solcott.activitytracker.location.E7_PER_DEGREE
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.e7ToDegrees
import io.github.solcott.activitytracker.location.pointE7
import kotlin.math.roundToInt
import kotlin.time.Instant

/** What the importer keeps of an OSM extract: trail ways and relations, named ways for junctions, and the coordinates trails need. */
@Suppress("LongParameterList") // What each read keeps, most of it defaulted.
internal class OsmData(
    /** Ways that may be trails or route-relation members, and every named highway, whose nodes mark junctions. */
    val ways: List<OsmWay>,
    /** Route relations that may be trails. */
    val relations: List<OsmRelation>,
    /** Coordinates of the nodes of ways that may be trails or members; roads kept only for junctions have none. */
    val coords: NodeCoords,
    /** When the extract's data was current, from its header; null when it doesn't say. */
    val timestamp: Instant? = null,
    /** The agency lines whose closures leave out OSM candidates along them. */
    val agencyLines: List<AgencyLine> = emptyList(),
    /**
     * Tagged nodes with their positions; only a site read keeps any: dive sites, peaks and passes ([PeakTags.mayBePeak]), climbing
     * ([ClimbingTags.mayBeClimbing]) and water spots ([WaterSpotTags.mayBeWater]).
     */
    val nodes: List<OsmNode> = emptyList(),
    /** The kept saddle nodes that lie on a `highway` way, as the site read finds them; [peaks] also looks through [ways]. */
    val onHighway: Set<Long> = emptySet(),
    /** Named venues an unnamed lap track takes its name from ([TrackTags.isVenue]); only the trail read keeps any. */
    val venues: List<OsmVenue> = emptyList(),
)

/**
 * [this] and [agency]'s ways and points as one network, with its lines for closures; agency way and point ids are negative, so they never
 * meet OSM's.
 */
internal operator fun OsmData.plus(agency: AgencyData): OsmData =
    OsmData(ways + agency.ways, relations, coords + agency.points, timestamp, agencyLines + agency.lines, nodes, onHighway, venues)

/** A tagged OSM node at [lat], [lng] in degrees. */
internal class OsmNode(val id: Long, val tags: Map<String, String>, val lat: Double, val lng: Double)

/**
 * An OSM element that is a dive site: its [type] and [id] key it, placed at [at] (a way or relation's centroid), with a [radius] in meters
 * from [DiveSiteRadius], its overhead [diveType] from [DiveSiteTags.typeOf] and its [access] from [SiteAccessTags].
 */
internal data class OsmDiveSite(
    val type: OsmMember.Type,
    val id: Long,
    val name: String,
    val at: GeoPoint,
    val radius: Int,
    val diveType: String? = null,
    val access: SiteAccess? = null,
)

/**
 * What makes an OSM element a dive site: a name and `sport=scuba_diving` or `sport=free_diving`, on something that isn't a shop, amenity,
 * club, building or healthcare facility (a hyperbaric chamber), since dive shops, clubs and chambers carry the same sport tag. Facilities
 * mapped with the sport tag alone are told by their name: one with a [FACILITY_WORDS] word ("Dive Center", "Free diving platform",
 * "Confined Water Training Area") is no site. A shore site named for a resort or a jetty is kept, since those are dived.
 *
 * A spring, cave entrance or sinkhole ([OVERHEAD_NATURALS]) is rarely tagged with the sport, so one is a site with any diving signal: the
 * sport, or any `scuba_diving:*` tag. A dry cave has none and is never a site.
 */
internal object DiveSiteTags {
    private val SPORTS = setOf("scuba_diving", "free_diving")
    private val OVERHEAD_NATURALS = setOf("spring", "cave_entrance", "sinkhole")
    private val OVERHEAD_TYPES = setOf(DiveType.CAVE, DiveType.CAVERN)
    private const val DIVING_KEY_PREFIX = "scuba_diving:"
    private val EXCLUDED = setOf("shop", "amenity", "club", "building", "healthcare")
    private val FACILITY_WORDS = setOf("center", "centre", "platform", "training", "school", "chamber")
    private val WORD = Regex("""\p{L}+""")

    /** Whether [tags] may make a site, before its name is checked: the reader keeps these elements. */
    fun isDiveSite(tags: Map<String, String>): Boolean =
        (hasSport(tags) || tags["natural"] in OVERHEAD_NATURALS && tags.keys.any { it.startsWith(DIVING_KEY_PREFIX) }) &&
            EXCLUDED.none { it in tags }

    /**
     * The site's overhead type (sites/site-import), first match wins: `scuba_diving:type` `cave` or `cavern`; a cave entrance, a cave;
     * `cave=yes`, a cave; else none. A spring basin is overhead only when tagged so.
     */
    fun typeOf(tags: Map<String, String>): String? =
        tags["scuba_diving:type"]?.split(';')?.map { it.trim() }?.firstOrNull { it in OVERHEAD_TYPES }
            ?: DiveType.CAVE.takeIf { tags["natural"] == "cave_entrance" || tags["cave"] == "yes" }

    private fun hasSport(tags: Map<String, String>): Boolean = tags["sport"]?.split(';')?.any { it.trim() in SPORTS } == true

    /** The site's name, or null when it has none or names a facility. */
    fun nameOf(tags: Map<String, String>): String? = tags["name"]?.trim()?.takeIf { it.isNotEmpty() && !namesFacility(it) }

    private fun namesFacility(name: String): Boolean = WORD.findAll(name.lowercase()).any { it.value in FACILITY_WORDS }
}

/**
 * The dive-site pass: every named node, way and relation [DiveSiteTags] accepts, a way or relation at the centroid of its nodes' known
 * coordinates (a relation's through its member ways and nodes, one level deep), sorted by type and id. One with no known coordinate is left
 * out.
 */
internal fun OsmData.diveSites(): List<OsmDiveSite> {
    val waysById = ways.associateBy { it.id }
    val nodesById = nodes.associateBy { it.id }
    fun pointOf(id: Long): GeoPoint? = coords[id] ?: nodesById[id]?.let { GeoPoint(it.lat, it.lng) }
    fun wayPoints(way: OsmWay): List<GeoPoint> = way.nodes.distinct().mapNotNull(::pointOf)
    fun memberPoints(member: OsmMember): List<GeoPoint> =
        when (member.type) {
            OsmMember.Type.WAY -> waysById[member.ref]?.let(::wayPoints).orEmpty()
            OsmMember.Type.NODE -> listOfNotNull(pointOf(member.ref))
            OsmMember.Type.RELATION -> emptyList()
        }
    val sites =
        nodes.mapNotNull { siteOf(OsmMember.Type.NODE, it.id, it.tags) { listOf(GeoPoint(it.lat, it.lng)) } } +
            ways.mapNotNull { way -> siteOf(OsmMember.Type.WAY, way.id, way.tags) { wayPoints(way) } } +
            relations.mapNotNull { rel ->
                siteOf(OsmMember.Type.RELATION, rel.id, rel.tags) { rel.members.flatMap(::memberPoints).distinct() }
            }
    return sites.sortedWith(compareBy({ it.type }, { it.id }))
}

/**
 * A site of the element [type] [id] with [tags], at the centroid of its [points] and sized by [DiveSiteRadius], or null when it's no named
 * dive site or has no position.
 */
private inline fun siteOf(type: OsmMember.Type, id: Long, tags: Map<String, String>, points: () -> List<GeoPoint>): OsmDiveSite? {
    val name = DiveSiteTags.nameOf(tags)?.takeIf { DiveSiteTags.isDiveSite(tags) } ?: return null
    val known = points()
    return siteCentroid(known)?.let { at ->
        OsmDiveSite(type, id, name, at, DiveSiteRadius.of(tags, at, known), DiveSiteTags.typeOf(tags), SiteAccessTags.of(tags))
    }
}

/**
 * How far around an OSM dive site's centre a dive's entry counts as a visit, in meters. OSM gives no size, so it's read from what the
 * element is, first match wins: one mapped as an outline covers its farthest point plus [SLACK_M] for a late surface fix or a boat's drift,
 * between [MIN_OUTLINE_M] and [MAX_M]; a wreck, compact and moored on, [WRECK_M]; a cave or cavern, entered at one compact spot, [CAVE_M];
 * a reef or wall, dived along, [REEF_M]; any other, [OSM_SITE_RADIUS_M].
 */
internal object DiveSiteRadius {
    const val WRECK_M = 100
    const val CAVE_M = 100
    const val REEF_M = 200
    const val SLACK_M = 50
    const val MIN_OUTLINE_M = 100
    const val MAX_M = 500

    private val WRECK = mapOf("historic" to setOf("wreck"), "seamark:type" to setOf("wreck"), "scuba_diving:type" to setOf("wreck"))
    private val REEF = mapOf("natural" to setOf("reef"), "scuba_diving:type" to setOf("reef", "wall"))

    fun of(tags: Map<String, String>, centre: GeoPoint, points: List<GeoPoint>): Int =
        when {
            points.size > 1 -> {
                val farthest = points.maxOf { SegmentGeometry.distanceMeters(centre, it) }
                (farthest.roundToInt() + SLACK_M).coerceIn(MIN_OUTLINE_M, MAX_M)
            }
            matches(tags, WRECK) -> WRECK_M
            DiveSiteTags.typeOf(tags) != null -> CAVE_M
            matches(tags, REEF) -> REEF_M
            else -> OSM_SITE_RADIUS_M
        }

    private fun matches(tags: Map<String, String>, kinds: Map<String, Set<String>>): Boolean = kinds.any { (key, values) ->
        tags[key]?.split(';')?.any { it.trim() in values } == true
    }
}

/**
 * How to get into a site, from its OSM tags (sites/site-import): a fee when `fee=yes` or `fee` holds an amount above zero; a permit when
 * `access` is `permit`, `private` or `customers`; the operator from `operator`, trimmed, when it fits the record's 100 graphemes. Null when
 * none applies.
 */
internal object SiteAccessTags {
    private val PERMIT = setOf("permit", "private", "customers")
    private val AMOUNT = Regex("""\d+(?:[.,]\d+)?""")

    fun of(tags: Map<String, String>): SiteAccess? {
        val fee = tags["fee"]?.trim()?.lowercase()?.let { it == "yes" || charges(it) } == true
        val permit = tags["access"]?.split(';')?.any { it.trim() in PERMIT } == true
        val operator =
            tags["operator"]?.trim()?.takeIf {
                it.isNotEmpty() && textFits(it, SiteAccess.MAX_OPERATOR_LENGTH, SiteAccess.MAX_OPERATOR_GRAPHEMES)
            }
        return if (!fee && !permit && operator == null) null
        else SiteAccess(fee = fee.takeIf { it }, permit = permit.takeIf { it }, operator = operator)
    }

    /** Whether a `fee` value names an amount above zero: "USD 15" does, "0" and "0.00 USD" don't. */
    private fun charges(value: String): Boolean =
        AMOUNT.findAll(value).any { amount -> amount.value.replace(',', '.').toDoubleOrNull()?.let { it > 0.0 } == true }
}

/** A named OSM summit or pass node (sites/summits): its [kind], position, and elevation in whole metres when its `ele` gives one. */
internal data class OsmPeak(val id: Long, val name: String, val kind: String, val at: GeoPoint, val elevation: Int?)

/**
 * What makes an OSM node a summit or a pass (sites/site-import): a name, and `natural=peak` or `natural=volcano` for a summit;
 * `mountain_pass=yes`, or `natural=saddle` on a `highway` way, for a pass, since a saddle off every path is crossed by no one. Its `ele` is
 * read as plain metres and rounded; one with units ("11749 ft") or out of the lexicon's range is left out.
 */
internal object PeakTags {
    private val SUMMITS = setOf("peak", "volcano")

    /** Whether [tags] may make a summit or pass, before its name and, for a saddle, its ways are checked: the reader keeps these nodes. */
    fun mayBePeak(tags: Map<String, String>): Boolean =
        tags["natural"] in SUMMITS || tags["mountain_pass"] == "yes" || tags["natural"] == "saddle"

    /** Whether [tags] make a pass only if the node lies on a `highway` way. */
    fun needsHighway(tags: Map<String, String>): Boolean = tags["natural"] == "saddle" && tags["mountain_pass"] != "yes"

    /** The node's kind, or null when it's none; [onHighway] says whether it lies on a `highway` way. */
    fun kindOf(tags: Map<String, String>, onHighway: Boolean): String? =
        when {
            tags["natural"] in SUMMITS -> SiteKind.SUMMIT
            tags["mountain_pass"] == "yes" -> SiteKind.PASS
            tags["natural"] == "saddle" && onHighway -> SiteKind.PASS
            else -> null
        }

    /** The `ele` tag in whole metres, or null when it isn't a plain number in range ([siteElevationOf]). */
    fun elevationOf(tags: Map<String, String>): Int? = siteElevationOf(tags["ele"])
}

/**
 * An elevation given as plain metres ([text], from OSM's `ele` or GNIS's `elev_in_m`) rounded to whole metres, or null when it isn't a
 * plain finite number or falls outside [SiteRecord.ELEVATIONS].
 */
internal fun siteElevationOf(text: String?): Int? =
    text?.trim()?.toDoubleOrNull()?.takeIf { it.isFinite() }?.roundToInt()?.takeIf { it in SiteRecord.ELEVATIONS }

/** The summit and pass pass: every named node [PeakTags] accepts, sorted by id. */
internal fun OsmData.peaks(): List<OsmPeak> {
    val saddles = nodes.filter { PeakTags.needsHighway(it.tags) }.mapTo(mutableSetOf()) { it.id }
    val onHighways =
        if (saddles.isEmpty()) onHighway
        else onHighway + ways.filter { "highway" in it.tags }.flatMap { way -> way.nodes.filter { it in saddles } }
    return nodes
        .mapNotNull { node ->
            val name = node.tags["name"]?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val kind = PeakTags.kindOf(node.tags, node.id in onHighways) ?: return@mapNotNull null
            OsmPeak(node.id, name, kind, GeoPoint(node.lat, node.lng), PeakTags.elevationOf(node.tags))
        }
        .sortedBy { it.id }
}

/** The mean of [points], or null when there are none. Dive sites and crags are small, so plain degrees average well. */
internal fun siteCentroid(points: List<GeoPoint>): GeoPoint? =
    if (points.isEmpty()) null else GeoPoint(points.sumOf { it.lat } / points.size, points.sumOf { it.lng } / points.size)

/** A way of the trail network: an OSM way, or an agency line made into one, whose [tags] its source's [rules] read. */
internal class OsmWay(
    val id: Long,
    val tags: Map<String, String>,
    val nodes: LongArray,
    val rules: TrailRules = TrailTags,
    /** When an OSM way was last edited, epoch milliseconds, from the extract (segments/trail-data-quality); null when it doesn't say. */
    val editedAt: Long? = null,
) {
    val name: String?
        get() = tags["name"]?.trim()?.takeIf { it.isNotEmpty() }
}

/**
 * A named stadium, sports centre, school, college or university ([TrackTags.isVenue]): its outline as the node ids of a closed way, or of a
 * multipolygon's outer ways, to be joined end to end.
 */
internal class OsmVenue(val name: String, val parts: List<LongArray>)

internal class OsmRelation(val id: Long, val tags: Map<String, String>, val members: List<OsmMember>) {
    val name: String?
        get() = tags["name"]?.trim()?.takeIf { it.isNotEmpty() }
}

internal data class OsmMember(val type: Type, val ref: Long, val role: String) {
    enum class Type {
        NODE,
        WAY,
        RELATION,
    }
}

/**
 * Node coordinates for sorted, distinct [ids], at 1e-7 degrees in parallel arrays: a few bytes per node, so a whole region's trail nodes
 * fit in memory. [set] fills in a coordinate for an id that's present.
 */
internal class NodeCoords(private val ids: LongArray) {
    private val lat = IntArray(ids.size)
    private val lng = IntArray(ids.size)
    private val known = BooleanArray(ids.size)

    operator fun contains(id: Long): Boolean = ids.binarySearch(id) >= 0

    fun set(id: Long, latitude: Double, longitude: Double) {
        val i = ids.binarySearch(id)
        if (i < 0) return
        // Truncated, not rounded as toE7 does: re-imports must give the same lines, or staged candidates lose their riders.
        lat[i] = (latitude * E7_PER_DEGREE).toInt()
        lng[i] = (longitude * E7_PER_DEGREE).toInt()
        known[i] = true
    }

    operator fun get(id: Long): GeoPoint? {
        val i = ids.binarySearch(id)
        return if (i >= 0 && known[i]) pointE7(lat[i], lng[i]) else null
    }

    /** These coordinates and [more]'s together, in new arrays: [more]'s ids, agency points', are negative and never OSM node ids. */
    operator fun plus(more: Map<Long, GeoPoint>): NodeCoords {
        val merged =
            NodeCoords(
                LongSetBuilder()
                    .apply {
                        addAll(ids)
                        more.keys.forEach(::add)
                    }
                    .build(),
            )
        for (i in ids.indices) if (known[i]) merged.set(ids[i], lat[i].e7ToDegrees(), lng[i].e7ToDegrees())
        for ((id, point) in more) merged.set(id, point.lat, point.lng)
        return merged
    }
}

/** A growable set of node or way ids, frozen into a sorted, distinct [LongArray] for binary search. */
internal class LongSetBuilder {
    private var values = LongArray(INITIAL)
    private var size = 0

    fun add(value: Long) {
        if (size == values.size) values = values.copyOf(size * 2)
        values[size++] = value
    }

    fun addAll(more: LongArray) = more.forEach(::add)

    fun build(): LongArray {
        val sorted = values.copyOf(size).also { it.sort() }
        var distinct = 0
        for (i in sorted.indices) if (i == 0 || sorted[i] != sorted[i - 1]) sorted[distinct++] = sorted[i]
        return sorted.copyOf(distinct)
    }

    companion object {
        private const val INITIAL = 1024
    }
}
