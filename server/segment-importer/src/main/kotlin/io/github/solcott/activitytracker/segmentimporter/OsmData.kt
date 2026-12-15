package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.AmenityDetails
import io.github.solcott.activitytracker.lexicon.app.AmenityHut
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.AmenityWater
import io.github.solcott.activitytracker.lexicon.app.DiveType
import io.github.solcott.activitytracker.lexicon.app.ELEVATIONS
import io.github.solcott.activitytracker.lexicon.app.SiteAccess
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.StagedAmenity
import io.github.solcott.activitytracker.lexicon.textFits
import io.github.solcott.activitytracker.location.E7_PER_DEGREE
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.e7ToDegrees
import io.github.solcott.activitytracker.location.pointE7
import java.net.URI
import java.net.URISyntaxException
import java.text.BreakIterator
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
    /**
     * Ways read only for whitewater sections (segments/trail-candidates): the `waterway=river|stream|canal` ways that share a node with a
     * section, for which way the water runs (their other nodes may have no coordinate), and `whitewater=rapid|rapids` ways, for the hardest
     * rapid along a section. Never trails, members or junctions.
     */
    val water: List<OsmWay> = emptyList(),
)

/**
 * [this] and [agency]'s ways and points as one network, with its lines for closures; agency way and point ids are negative, so they never
 * meet OSM's.
 */
internal operator fun OsmData.plus(agency: AgencyData): OsmData =
    OsmData(ways + agency.ways, relations, coords + agency.points, timestamp, agencyLines + agency.lines, nodes, onHighway, venues, water)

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
    val points = ElementPoints(this)
    val sites =
        nodes.mapNotNull { siteOf(OsmMember.Type.NODE, it.id, it.tags) { points.of(it) } } +
            ways.mapNotNull { way -> siteOf(OsmMember.Type.WAY, way.id, way.tags) { points.of(way) } } +
            relations.mapNotNull { rel -> siteOf(OsmMember.Type.RELATION, rel.id, rel.tags) { points.of(rel) } }
    return sites.sortedWith(compareBy({ it.type }, { it.id }))
}

/**
 * The known positions of [data]'s elements, for a centroid ([siteCentroid]): a node's own, a way's distinct nodes', and a relation's member
 * ways' and nodes', one level deep. A node without a known coordinate is left out.
 */
internal class ElementPoints(data: OsmData) {
    private val coords = data.coords
    private val waysById = data.ways.associateBy { it.id }
    private val nodesById = data.nodes.associateBy { it.id }

    fun of(node: OsmNode): List<GeoPoint> = listOf(GeoPoint(node.lat, node.lng))

    fun of(way: OsmWay): List<GeoPoint> = way.nodes.distinct().mapNotNull(::pointOf)

    fun of(relation: OsmRelation): List<GeoPoint> =
        relation.members
            .flatMap { member ->
                when (member.type) {
                    OsmMember.Type.WAY -> waysById[member.ref]?.let(::of).orEmpty()
                    OsmMember.Type.NODE -> listOfNotNull(pointOf(member.ref))
                    OsmMember.Type.RELATION -> emptyList()
                }
            }
            .distinct()

    /** [way]'s outline when it's closed and has at least [MIN_RING_NODES] nodes with known positions; else null. */
    fun ringOf(way: OsmWay): List<GeoPoint>? =
        way.nodes
            .takeIf { it.size >= MIN_RING_NODES && it.first() == it.last() }
            ?.toList()
            ?.mapNotNull(::pointOf)
            ?.takeIf { it.size >= MIN_RING_NODES }

    /** [relation]'s outer ways: its way members, but its `inner` rings, that were read. */
    fun outerWaysOf(relation: OsmRelation): List<OsmWay> =
        relation.members.filter { it.type == OsmMember.Type.WAY && it.role != "inner" }.mapNotNull { waysById[it.ref] }

    private fun pointOf(id: Long): GeoPoint? = coords[id] ?: nodesById[id]?.let { GeoPoint(it.lat, it.lng) }

    private companion object {
        const val MIN_RING_NODES = 4
    }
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
            points.size > 1 -> checkNotNull(outlineRadius(centre, points, SLACK_M, MIN_OUTLINE_M, MAX_M))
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
    fun charges(value: String): Boolean =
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

/**
 * One row of [AmenityTags.RULES]: an element whose [key] holds [value] (alone or among `;`-separated values) is an amenity of [kind],
 * unless one of [unless]'s keys holds one of its values, and only when each of [needs]' keys holds one of its values. A hut's rule gives
 * its [hut] type.
 */
internal data class AmenityRule(
    val key: String,
    val value: String,
    val kind: String,
    val unless: Map<String, Set<String>> = emptyMap(),
    val needs: Map<String, Set<String>> = emptyMap(),
    val hut: String? = null,
) {
    fun matches(tags: Map<String, String>): Boolean =
        holds(tags, key, value) &&
            needs.all { (k, values) -> values.any { holds(tags, k, it) } } &&
            unless.none { (k, values) -> values.any { holds(tags, k, it) } }

    private fun holds(tags: Map<String, String>, key: String, value: String): Boolean =
        tags[key]?.split(';')?.any { it.trim() == value } == true
}

/**
 * Which OSM elements are amenities (places/amenities), and what of their tags each keeps. [RULES] is data, so a new kind adds rows rather
 * than code. An element matching rules of several kinds (a trailhead that is also a car park) is one amenity of each kind, under the same
 * key.
 */
internal object AmenityTags {
    private val PRIVATE = mapOf("access" to setOf("private", "no"))

    private const val WHITEWATER = "whitewater"
    private val PUT_INS = mapOf(WHITEWATER to setOf("put_in", "put-in"))
    private val EGRESSES = mapOf(WHITEWATER to setOf("egress"))

    /** Water OSM says isn't fit to drink. */
    private val NOT_DRINKABLE = mapOf("drinking_water" to setOf("no"))

    /** `shelter_type`s that are transport stops or structures over vehicles, goods or rides, not a shelter for people out on a trail. */
    private val NOT_SHELTERS =
        setOf(
            "public_transport",
            "parking",
            "parking_canopy",
            "bicycle_parking",
            "drive",
            "drive_through",
            "fuel_station",
            "mail",
            "roller_coaster",
        )

    val RULES: List<AmenityRule> =
        listOf(
            AmenityRule("highway", "trailhead", AmenityKind.TRAILHEAD),
            AmenityRule("amenity", "parking", AmenityKind.PARKING, unless = PRIVATE + ("parking" to setOf("underground"))),
            AmenityRule("amenity", "drinking_water", AmenityKind.DRINKING_WATER, unless = NOT_DRINKABLE),
            AmenityRule("amenity", "water_point", AmenityKind.DRINKING_WATER, unless = NOT_DRINKABLE),
            // Most springs carry no drinking_water tag (Utah: 50 of 4,461), and one untagged says nothing about drinking it.
            AmenityRule("natural", "spring", AmenityKind.DRINKING_WATER, needs = mapOf("drinking_water" to AmenityWater.all.toSet())),
            AmenityRule("amenity", "toilets", AmenityKind.TOILETS, unless = PRIVATE),
            AmenityRule("amenity", "shelter", AmenityKind.SHELTER, unless = mapOf("shelter_type" to NOT_SHELTERS)),
            AmenityRule("tourism", "alpine_hut", AmenityKind.HUT, hut = AmenityHut.ALPINE),
            AmenityRule("tourism", "wilderness_hut", AmenityKind.HUT, hut = AmenityHut.WILDERNESS),
            AmenityRule("tourism", "viewpoint", AmenityKind.VIEWPOINT),
            AmenityRule("waterway", "waterfall", AmenityKind.WATERFALL),
            AmenityRule("amenity", "bicycle_repair_station", AmenityKind.BIKE_REPAIR),
            AmenityRule("leisure", "slipway", AmenityKind.SLIPWAY),
            AmenityRule("amenity", "dive_centre", AmenityKind.DIVE_CENTRE),
            AmenityRule("shop", "scuba_diving", AmenityKind.DIVE_CENTRE),
            // Whitewater access and rapids (places/amenities): `whitewater` holds `;`-separated values, so a `put_in;egress` is one
            // putInEgress and neither of the others. OSM also writes it `put_in_out` and `put-in;egress`.
            AmenityRule(WHITEWATER, "put_in", AmenityKind.PUT_IN, unless = EGRESSES),
            AmenityRule(WHITEWATER, "put-in", AmenityKind.PUT_IN, unless = EGRESSES),
            AmenityRule(WHITEWATER, "egress", AmenityKind.EGRESS, unless = PUT_INS),
            AmenityRule(WHITEWATER, "put_in", AmenityKind.PUT_IN_EGRESS, needs = EGRESSES),
            AmenityRule(WHITEWATER, "put-in", AmenityKind.PUT_IN_EGRESS, needs = EGRESSES),
            AmenityRule(WHITEWATER, "put_in_out", AmenityKind.PUT_IN_EGRESS),
            AmenityRule(WHITEWATER, "portage_way", AmenityKind.PORTAGE),
            AmenityRule(WHITEWATER, "portage", AmenityKind.PORTAGE),
            AmenityRule(WHITEWATER, "rapid", AmenityKind.RAPID),
            AmenityRule(WHITEWATER, "rapids", AmenityKind.RAPID),
        )

    /** The kinds whitewater tags make, kept only near paddle lines ([AmenityReach.PADDLE_KINDS]). */
    val WHITEWATER_KINDS = setOf(AmenityKind.PUT_IN, AmenityKind.EGRESS, AmenityKind.PUT_IN_EGRESS, AmenityKind.PORTAGE, AmenityKind.RAPID)

    /** Whether [tags] make a rapid. */
    fun isRapid(tags: Map<String, String>): Boolean = RULES.any { it.kind == AmenityKind.RAPID && it.matches(tags) }

    /** Whether [tags] make any amenity: the reader keeps these elements. */
    fun isAmenity(tags: Map<String, String>): Boolean = RULES.any { it.matches(tags) }

    /** The first matching rule of each kind [tags] make, in [RULES]' order. */
    fun rulesOf(tags: Map<String, String>): List<AmenityRule> = RULES.filter { it.matches(tags) }.distinctBy { it.kind }

    /**
     * The element's name as an amenity of [kind], trimmed and cut to the lexicon's length: its `name`, else for a rapid its
     * `whitewater:rapid_name`; null when untagged.
     */
    fun nameOf(tags: Map<String, String>, kind: String? = null): String? =
        (tagged(tags, "name") ?: tagged(tags, "whitewater:rapid_name").takeIf { kind == AmenityKind.RAPID })?.let {
            clampText(it, StagedAmenity.MAX_NAME_LENGTH, StagedAmenity.MAX_NAME_GRAPHEMES)
        }

    /**
     * What [rule]'s amenity keeps of [tags]: the hut type; `seasonal` (`yes` when only marked seasonal, else as written, none for `no`);
     * `opening_hours` as written; `fee` (`yes` or an amount above zero, or `no`); for drinking water, `drinking_water`'s quality when it's
     * a known one; for parking, `capacity`; `website` (else `contact:website`) when it's an http(s) address that fits, `https://` added
     * when it has no scheme; `phone` (else `contact:phone`), its first number when it fits; for a rapid, its class from
     * `whitewater:rapid_grade` ([WhitewaterGrades]); for a whitewater kind, `description` as `about`. Texts are cut to the lexicon's
     * lengths. Null when it keeps nothing.
     */
    fun detailsOf(rule: AmenityRule, tags: Map<String, String>): AmenityDetails? {
        val details =
            AmenityDetails(
                hut = rule.hut,
                seasonal =
                    tagged(tags, "seasonal")
                        ?.takeIf { it != "no" }
                        ?.let { clampText(it, AmenityDetails.MAX_SEASONAL_LENGTH, AmenityDetails.MAX_SEASONAL_GRAPHEMES) },
                openingHours =
                    tagged(tags, "opening_hours")?.let {
                        clampText(it, AmenityDetails.MAX_OPENING_HOURS_LENGTH, AmenityDetails.MAX_OPENING_HOURS_GRAPHEMES)
                    },
                fee =
                    tagged(tags, "fee")?.lowercase()?.let {
                        when {
                            it == "yes" || SiteAccessTags.charges(it) -> true
                            it == "no" -> false
                            else -> null
                        }
                    },
                water = tagged(tags, "drinking_water")?.takeIf { rule.kind == AmenityKind.DRINKING_WATER && it in AmenityWater.all },
                capacity =
                    tagged(tags, "capacity")?.toIntOrNull()?.takeIf {
                        rule.kind == AmenityKind.PARKING && it in 0..AmenityDetails.MAX_CAPACITY
                    },
                website = (tagged(tags, "website") ?: tagged(tags, "contact:website"))?.let(::webAddressOf),
                phone =
                    (tagged(tags, "phone") ?: tagged(tags, "contact:phone"))?.substringBefore(';')?.trim()?.takeIf {
                        it.isNotEmpty() && it.encodeToByteArray().size <= AmenityDetails.MAX_PHONE_LENGTH
                    },
                whitewaterClass = WhitewaterGrades.rapidClassOf(tags)?.takeIf { rule.kind == AmenityKind.RAPID },
                about =
                    tagged(tags, "description")
                        ?.takeIf { rule.kind in WHITEWATER_KINDS }
                        ?.let { clampText(it, AmenityDetails.MAX_ABOUT_LENGTH, AmenityDetails.MAX_ABOUT_GRAPHEMES) },
            )
        return details.takeIf { it != AmenityDetails() }
    }

    /**
     * [value] as an http(s) address within the lexicon's length, `https://` put before one written without a scheme (`example.org`); null
     * when it doesn't parse as one with a host.
     */
    private fun webAddressOf(value: String): String? {
        val address = if ("://" in value) value else "https://$value"
        val uri =
            try {
                URI(address)
            } catch (_: URISyntaxException) {
                return null
            }
        val web = uri.scheme?.lowercase() in setOf("http", "https") && !uri.host.isNullOrEmpty()
        return address.takeIf { web && it.encodeToByteArray().size <= AmenityDetails.MAX_WEBSITE_LENGTH }
    }

    private fun tagged(tags: Map<String, String>, key: String): String? = tags[key]?.trim()?.takeIf { it.isNotEmpty() }
}

/** An OSM element that is an amenity of [kind] (places/amenities), at [at] (a way's or relation's centroid). */
internal data class OsmAmenity(
    val type: OsmMember.Type,
    val id: Long,
    val kind: String,
    val name: String?,
    val at: GeoPoint,
    val details: AmenityDetails? = null,
) {
    /** Its OSM element as the AppView keys it: `n123`, `w456` or `r789`. */
    val key: String
        get() = "${type.name.first().lowercaseChar()}$id"
}

/**
 * The amenity pass: one amenity per kind of every node, way and relation [AmenityTags] accepts, a way or relation at the centroid of its
 * known points ([ElementPoints]), sorted by type, id and kind. One with no known coordinate is left out.
 */
internal fun OsmData.amenities(): List<OsmAmenity> {
    val points = ElementPoints(this)
    fun amenitiesOf(type: OsmMember.Type, id: Long, tags: Map<String, String>, known: () -> List<GeoPoint>): List<OsmAmenity> {
        val rules = AmenityTags.rulesOf(tags)
        val at = (if (rules.isEmpty()) null else siteCentroid(known())) ?: return emptyList()
        return rules.map { OsmAmenity(type, id, it.kind, AmenityTags.nameOf(tags, it.kind), at, AmenityTags.detailsOf(it, tags)) }
    }
    val all =
        nodes.flatMap { amenitiesOf(OsmMember.Type.NODE, it.id, it.tags) { points.of(it) } } +
            ways.flatMap { amenitiesOf(OsmMember.Type.WAY, it.id, it.tags) { points.of(it) } } +
            relations.flatMap { amenitiesOf(OsmMember.Type.RELATION, it.id, it.tags) { points.of(it) } }
    return all.sortedWith(compareBy({ it.type }, { it.id }, { AmenityKind.all.indexOf(it.kind) }))
}

/**
 * The graded rapids of a trail read (segments/trail-attributes): its `whitewater=rapid|rapids` nodes, and ways at their centroid, with a
 * class from `whitewater:rapid_grade`. One without a class or a known position is left out.
 */
internal fun OsmData.rapids(): List<RapidPoint> {
    val points = ElementPoints(this)
    fun rapid(tags: Map<String, String>, known: () -> List<GeoPoint>): RapidPoint? {
        val whitewaterClass = WhitewaterGrades.rapidClassOf(tags)?.takeIf { AmenityTags.isRapid(tags) } ?: return null
        return siteCentroid(known())?.let { RapidPoint(it, whitewaterClass) }
    }
    return nodes.mapNotNull { node -> rapid(node.tags) { points.of(node) } } +
        water.mapNotNull { way -> rapid(way.tags) { points.of(way) } }
}

/** [text] cut to whole graphemes so it fits [maxBytes] UTF-8 bytes and [maxGraphemes] graphemes, as a lexicon string's limits count. */
internal fun clampText(text: String, maxBytes: Int, maxGraphemes: Int): String {
    if (textFits(text, maxBytes, maxGraphemes)) return text
    val breaks = BreakIterator.getCharacterInstance().apply { setText(text) }
    var end = 0
    var graphemes = 0
    while (graphemes < maxGraphemes) {
        val next = breaks.next()
        if (next == BreakIterator.DONE || text.substring(0, next).encodeToByteArray().size > maxBytes) break
        end = next
        graphemes++
    }
    return text.substring(0, end).trimEnd()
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
