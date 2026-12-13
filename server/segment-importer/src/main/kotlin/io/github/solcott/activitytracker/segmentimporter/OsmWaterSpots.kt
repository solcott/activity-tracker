package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteWater
import io.github.solcott.activitytracker.lexicon.app.SurfBreak
import io.github.solcott.activitytracker.lexicon.app.WaterBody
import io.github.solcott.activitytracker.lexicon.app.WaterSport
import io.github.solcott.activitytracker.lexicon.app.boundsOf
import io.github.solcott.activitytracker.lexicon.textFits
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.math.roundToInt

/**
 * An OSM element that is a surf or swim spot (sites/site-import): its [type] and [id] key it, with its [kind], placed at [at] with a
 * [radius] in meters from [WaterSpotRadius], carrying its [water] details.
 */
internal data class OsmWaterSpot(
    val type: OsmMember.Type,
    val id: Long,
    val kind: String,
    val name: String,
    val at: GeoPoint,
    val radius: Int,
    val water: SiteWater?,
)

/**
 * What makes an OSM element a water spot (sites/site-import, the wiki's sport=surfing, leisure=swimming_area and leisure=bathing_place
 * pages):
 * - a surf spot is a named element whose `sport` (split on `;`) includes `surfing`, `kitesurfing` or `windsurfing`;
 * - a swim spot is a named `leisure=swimming_area` or `leisure=bathing_place`, or a named `natural=water|beach|bay` with `sport=swimming`;
 * - pools, water parks, sports centres, buildings and anything indoors are neither: they're `indoor-venues`'.
 *
 * OSM documents no key for a surf break's kind, so the break comes from the element itself: `natural=reef` is a reef, `natural=beach` a
 * beach. The water is the element's own `water=lake|river|reservoir`, sea for `natural=bay`, else the water of the smallest named
 * `natural=water` area holding it ([isWaterArea]).
 */
internal object WaterSpotTags {
    private val SURF_SPORTS = listOf("surfing" to WaterSport.SURF, "kitesurfing" to WaterSport.KITE, "windsurfing" to WaterSport.WINDSURF)
    private val SWIM_LEISURE = setOf("swimming_area", "bathing_place")
    private val SWIM_NATURALS = setOf("water", "beach", "bay")
    private val EXCLUDED_LEISURE = setOf("swimming_pool", "water_park", "sports_centre")
    private val WATERS = mapOf("lake" to WaterBody.LAKE, "river" to WaterBody.RIVER, "reservoir" to WaterBody.RESERVOIR)
    private val BREAKS = mapOf("reef" to SurfBreak.REEF, "beach" to SurfBreak.BEACH)

    private fun sports(tags: Map<String, String>): List<String> = tags["sport"]?.split(';')?.map { it.trim() }.orEmpty()

    private fun excluded(tags: Map<String, String>): Boolean =
        tags["leisure"] in EXCLUDED_LEISURE || "building" in tags || tags["indoor"] == "yes" || tags["location"] == "indoor"

    /** The board sports [tags] say are done there, in surf, kite, windsurf order; empty for no surf spot. */
    fun surfSportsOf(tags: Map<String, String>): List<String> {
        if (excluded(tags)) return emptyList()
        val given = sports(tags)
        return SURF_SPORTS.filter { (tag, _) -> tag in given }.map { it.second }
    }

    fun isSwim(tags: Map<String, String>): Boolean =
        !excluded(tags) && (tags["leisure"] in SWIM_LEISURE || (tags["natural"] in SWIM_NATURALS && "swimming" in sports(tags)))

    /** Whether the reader keeps an element with [tags] for the water pass: a spot, or a named water area spots may lie in. */
    fun mayBeWater(tags: Map<String, String>): Boolean = surfSportsOf(tags).isNotEmpty() || isSwim(tags) || isWaterArea(tags)

    /** A named lake, river or reservoir area, whose water a spot inside it takes. */
    fun isWaterArea(tags: Map<String, String>): Boolean = tags["natural"] == "water" && tags["water"] in WATERS && "name" in tags

    /** The water [tags] say of the element itself, or null. */
    fun ownWaterOf(tags: Map<String, String>): String? = WATERS[tags["water"]] ?: WaterBody.SEA.takeIf { tags["natural"] == "bay" }

    /** The surf break [tags] say, or null. */
    fun breakOf(tags: Map<String, String>): String? = BREAKS[tags["natural"]]
}

/**
 * How far around a spot's centre a session counts there, in meters (sites/site-import): a surf node takes [SURF_M], or [KITE_M] when its
 * sports are only kite and windsurf, which cover a bay; a swim node [SWIM_M]; an outline covers its farthest known point plus [SLACK_M],
 * within its kind's bounds.
 */
internal object WaterSpotRadius {
    const val SURF_M = 300
    const val KITE_M = 1000
    const val SWIM_M = 150
    const val SLACK_M = 50

    fun of(kind: String, sports: List<String>, centre: GeoPoint, points: List<GeoPoint>): Int {
        val bounds = SiteKind.boundsOf(kind)
        return if (points.size > 1) {
            (points.maxOf { SegmentGeometry.distanceMeters(centre, it) }.roundToInt() + SLACK_M).coerceIn(bounds.min, bounds.max)
        } else {
            when {
                kind == SiteKind.SWIM -> SWIM_M
                sports.isNotEmpty() && sports.all { it == WaterSport.KITE || it == WaterSport.WINDSURF } -> KITE_M
                else -> SURF_M
            }
        }
    }
}

/** An element the water pass reads: its tags, name, points, centre and outline rings. */
private class WaterElement(
    val type: OsmMember.Type,
    val id: Long,
    val tags: Map<String, String>,
    val name: String?,
    val points: List<GeoPoint>,
    val centre: GeoPoint,
    val rings: List<List<GeoPoint>>,
) {
    val extent: Double = points.maxOfOrNull { SegmentGeometry.distanceMeters(centre, it) } ?: 0.0
}

/**
 * The water-spot pass (sites/site-import): every named surf and swim spot, sorted by type and id; an element that is both gives a surf spot
 * and a swim spot, the swim spot's id ending in `-swim` ([siteIdOf]). An element with no known coordinate is left out.
 */
internal fun OsmData.waterSpots(): List<OsmWaterSpot> {
    val elements = waterElements()
    val areas = elements.filter { WaterSpotTags.isWaterArea(it.tags) && it.rings.isNotEmpty() }
    fun waterOf(element: WaterElement): String? =
        WaterSpotTags.ownWaterOf(element.tags)
            ?: areas
                .filter { it !== element && it.rings.any { ring -> inRing(element.centre, ring) } }
                .minByOrNull { it.extent }
                ?.let { WaterSpotTags.ownWaterOf(it.tags) }
    val spots =
        elements
            .filter { it.name != null }
            .flatMap { element ->
                val sports = WaterSpotTags.surfSportsOf(element.tags)
                val water = waterOf(element)
                val surf =
                    if (sports.isEmpty()) null
                    else
                        element.toSpot(
                            SiteKind.SURF,
                            sports,
                            SiteWater(sports = sports, `break` = WaterSpotTags.breakOf(element.tags), water = water),
                        )
                val swim =
                    if (!WaterSpotTags.isSwim(element.tags)) null else element.toSpot(SiteKind.SWIM, emptyList(), SiteWater(water = water))
                listOfNotNull(surf, swim)
            }
    return spots.sortedWith(compareBy({ it.type }, { it.id }, { it.kind }))
}

private fun WaterElement.toSpot(kind: String, sports: List<String>, water: SiteWater): OsmWaterSpot =
    OsmWaterSpot(
        type,
        id,
        kind,
        requireNotNull(name),
        centre,
        WaterSpotRadius.of(kind, sports, centre, if (type == OsmMember.Type.NODE) emptyList() else points),
        water.takeIf { it != SiteWater() },
    )

/** Every element the water pass may read with a known position, with its outline rings (closed ways). */
private fun OsmData.waterElements(): List<WaterElement> {
    val waysById = ways.associateBy { it.id }
    val nodesById = nodes.associateBy { it.id }
    fun pointOf(id: Long): GeoPoint? = coords[id] ?: nodesById[id]?.let { GeoPoint(it.lat, it.lng) }
    fun wayPoints(way: OsmWay): List<GeoPoint> = way.nodes.distinct().mapNotNull(::pointOf)
    fun ringOf(way: OsmWay): List<GeoPoint>? =
        way.nodes
            .takeIf { it.size >= MIN_RING_NODES && it.first() == it.last() }
            ?.toList()
            ?.mapNotNull(::pointOf)
            ?.takeIf { it.size >= MIN_RING_NODES }
    fun memberPoints(member: OsmMember): List<GeoPoint> =
        when (member.type) {
            OsmMember.Type.WAY -> waysById[member.ref]?.let(::wayPoints).orEmpty()
            OsmMember.Type.NODE -> listOfNotNull(pointOf(member.ref))
            OsmMember.Type.RELATION -> emptyList()
        }
    fun element(type: OsmMember.Type, id: Long, tags: Map<String, String>, points: List<GeoPoint>, rings: List<List<GeoPoint>>) =
        siteCentroid(points)
            ?.takeIf { WaterSpotTags.mayBeWater(tags) }
            ?.let { centre ->
                val name =
                    tags["name"]?.trim()?.takeIf {
                        it.isNotEmpty() && textFits(it, SiteRecord.MAX_NAME_LENGTH, SiteRecord.MAX_NAME_GRAPHEMES)
                    }
                WaterElement(type, id, tags, name, points, centre, rings)
            }
    return nodes.mapNotNull { element(OsmMember.Type.NODE, it.id, it.tags, listOf(GeoPoint(it.lat, it.lng)), emptyList()) } +
        ways.mapNotNull { way -> element(OsmMember.Type.WAY, way.id, way.tags, wayPoints(way), listOfNotNull(ringOf(way))) } +
        relations.mapNotNull { rel ->
            val rings =
                rel.members.filter { it.type == OsmMember.Type.WAY && it.role != "inner" }.mapNotNull { waysById[it.ref]?.let(::ringOf) }
            element(OsmMember.Type.RELATION, rel.id, rel.tags, rel.members.flatMap(::memberPoints).distinct(), rings)
        }
}

private const val MIN_RING_NODES = 4
