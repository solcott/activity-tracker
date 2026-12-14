package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.SiteClimbing
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.boundsOf
import io.github.solcott.activitytracker.lexicon.textFits
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.math.roundToInt

/**
 * An OSM element that is a crag or a boulder field (sites/site-import): its [type] and [id] key it, placed at [at] with a [radius] in
 * meters from [CragRadius], carrying what its tags and children say of its [climbing].
 */
internal data class OsmCrag(
    val type: OsmMember.Type,
    val id: Long,
    val name: String,
    val at: GeoPoint,
    val radius: Int,
    val climbing: SiteClimbing,
)

/**
 * What OSM's climbing scheme says of an element (sites/site-import, the wiki's Climbing and Climbing/Grading pages):
 * - a crag is a named `climbing=crag`, or a named `natural=cliff|rock|bare_rock|stone` with `sport=climbing` and no `climbing` tag;
 * - an area (`climbing=area`) is a boulder field when it holds boulders and no crag, or says `climbing:boulder=yes` and holds no crag; any
 *   other area only names its crags;
 * - a boulder (`climbing=boulder`) is counted into the boulder field holding it, else is a site of its own;
 * - routes (`climbing=route`, `route_bottom`, `route_top`) are never sites, only counted.
 */
/** A crag's grades as OSM tags them: the [system] and its easiest and hardest as written. */
internal data class OsmGrades(val system: String, val min: String?, val max: String?)

@Suppress("TooManyFunctions") // One reading per climbing tag the importer keeps.
internal object ClimbingTags {
    private val ROCKS = setOf("cliff", "rock", "bare_rock", "stone")
    private val ROUTES = setOf("route", "route_bottom", "route_top")

    /** The longest grade kept: a longer one is a mistag and is dropped. */
    const val MAX_GRADE_LENGTH = SiteClimbing.MAX_GRADE_MIN_LENGTH

    /** The style keys in the record's order, each `yes` or a count of routes. */
    private val STYLES =
        listOf(
            "climbing:sport" to ClimbingStyle.SPORT,
            "climbing:trad" to ClimbingStyle.TRAD,
            "climbing:toprope" to ClimbingStyle.TOP_ROPE,
            "climbing:boulder" to ClimbingStyle.BOULDER,
        )

    /** Each grade system as OSM's keys spell it (`climbing:grade:<key>:min|max`), in the order the first one tagged is chosen. */
    val GRADE_SYSTEMS =
        listOf(
            "yds_class" to GradeSystem.YDS,
            "hueco" to GradeSystem.V_SCALE,
            "font" to GradeSystem.FONT,
            "french" to GradeSystem.FRENCH,
            "uiaa" to GradeSystem.UIAA,
            "british_adjectival" to GradeSystem.BRITISH,
            "ewbank" to GradeSystem.EWBANK,
            "saxon" to GradeSystem.SAXON,
            "norwegian" to GradeSystem.NORDIC,
        )

    /** Whether the reader keeps an element with [tags] for the crag pass: anything in the climbing scheme, or a climbing rock. */
    fun mayBeClimbing(tags: Map<String, String>): Boolean = "climbing" in tags || isClimbingRock(tags)

    fun isCrag(tags: Map<String, String>): Boolean = tags["climbing"] == "crag" || ("climbing" !in tags && isClimbingRock(tags))

    fun isArea(tags: Map<String, String>): Boolean = tags["climbing"] == "area"

    fun isBoulder(tags: Map<String, String>): Boolean = tags["climbing"] == "boulder"

    fun isRoute(tags: Map<String, String>): Boolean = tags["climbing"] in ROUTES

    private fun isClimbingRock(tags: Map<String, String>): Boolean =
        tags["natural"] in ROCKS && tags["sport"]?.split(';')?.any { it.trim() == "climbing" } == true

    /** The styles [tags] mark as climbed there (`yes` or a count above 0), in the record's order. */
    fun stylesOf(tags: Map<String, String>): List<String> = STYLES.filter { (key, _) -> marks(tags[key]) }.map { it.second }

    /** `climbing:routes`, else the sum of the style keys' counts, else null. */
    fun routesOf(tags: Map<String, String>): Int? =
        count(tags["climbing:routes"]) ?: STYLES.mapNotNull { (key, _) -> count(tags[key]) }.takeIf { it.isNotEmpty() }?.sum()

    /** The first grade system with a minimum or maximum, dropping over-long grades; null when none. */
    fun gradesOf(tags: Map<String, String>): OsmGrades? = GRADE_SYSTEMS.firstNotNullOfOrNull { (key, system) ->
        val min = grade(tags["climbing:grade:$key:min"])
        val max = grade(tags["climbing:grade:$key:max"])
        if (min == null && max == null) null else OsmGrades(system, min, max)
    }

    fun rockOf(tags: Map<String, String>): String? =
        tags["climbing:rock"]?.trim()?.takeIf { it.isNotEmpty() && it.length <= SiteClimbing.MAX_ROCK_LENGTH }

    /** [name] as an area name, when it fits the record. */
    fun areaName(name: String): String? = name.takeIf { textFits(it, SiteClimbing.MAX_AREA_LENGTH, SiteClimbing.MAX_AREA_GRAPHEMES) }

    private fun grade(text: String?): String? = text?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_GRADE_LENGTH }

    private fun marks(value: String?): Boolean = value?.trim() == "yes" || (count(value) ?: 0) > 0

    private fun count(value: String?): Int? = value?.trim()?.toIntOrNull()?.takeIf { it > 0 }?.coerceAtMost(SiteClimbing.MAX_ROUTES)
}

/**
 * How far around a crag's centre a climb counts there, in meters (sites/site-import): a node takes its kind's default; an outline covers
 * its farthest known point plus [SLACK_M], between [MIN_M] and [MAX_M].
 */
internal object CragRadius {
    const val SLACK_M = 30
    const val MIN_M = 30
    const val MAX_M = 1000

    fun of(centre: GeoPoint, points: List<GeoPoint>): Int =
        if (points.size > 1) {
            (points.maxOf { SegmentGeometry.distanceMeters(centre, it) }.roundToInt() + SLACK_M).coerceIn(MIN_M, MAX_M)
        } else {
            SiteKind.boundsOf(SiteKind.CRAG).default
        }
}

/** An OSM element's type and id. */
internal data class ElementKey(val type: OsmMember.Type, val id: Long)

/** One element of the climbing scheme, placed: its points, centre, outline rings and relation members. */
@Suppress("LongParameterList") // A holder of what the element's OSM data says, built in one place.
internal class ClimbingElement(
    val type: OsmMember.Type,
    val id: Long,
    val tags: Map<String, String>,
    val name: String?,
    val points: List<GeoPoint>,
    val centre: GeoPoint,
    val rings: List<List<GeoPoint>>,
    val members: Set<ElementKey>,
) {
    val key: ElementKey = ElementKey(type, id)

    /** How far its points reach from its centre, which orders areas from the smallest. */
    val extent: Double = points.maxOfOrNull { SegmentGeometry.distanceMeters(centre, it) } ?: 0.0

    /** Whether [other] is inside it: a member of it, or centred inside one of its rings. */
    fun holds(other: ClimbingElement): Boolean = other !== this && (other.key in members || rings.any { inRing(other.centre, it) })
}

/**
 * The crag pass (sites/site-import): every named crag, every boulder field, and every named boulder no boulder field holds, each with its
 * climbing details and the name of the smallest named area holding it, sorted by type and id. Routes and other areas give no site; an
 * element with no known coordinate is left out.
 */
internal fun OsmData.crags(): List<OsmCrag> {
    val elements = climbingElements()
    val areas = elements.filter { ClimbingTags.isArea(it.tags) && it.name != null }
    val crags = elements.filter { ClimbingTags.isCrag(it.tags) && it.name != null }
    val fields = areas.filter { area -> isBoulderField(area, elements) }
    val nameAreas = areas - fields.toSet()
    fun areaOf(element: ClimbingElement): String? =
        nameAreas.filter { it.holds(element) }.minByOrNull { it.extent }?.name?.let(ClimbingTags::areaName)
    fun childRoutes(element: ClimbingElement): Int = elements.count {
        (ClimbingTags.isRoute(it.tags) || ClimbingTags.isBoulder(it.tags)) && element.holds(it)
    }

    val fromCrags = crags.map { crag ->
        crag.toCrag(climbingOf(crag.tags, styles = ClimbingTags.stylesOf(crag.tags), childCount = childRoutes(crag), area = areaOf(crag)))
    }
    val fromFields = fields.map { field ->
        val boulders = elements.count { ClimbingTags.isBoulder(it.tags) && field.holds(it) }
        field.toCrag(climbingOf(field.tags, styles = listOf(ClimbingStyle.BOULDER), childCount = boulders, area = areaOf(field)))
    }
    val lone =
        elements
            .filter { ClimbingTags.isBoulder(it.tags) && it.name != null && fields.none { field -> field.holds(it) } }
            .map { it.toCrag(climbingOf(it.tags, styles = listOf(ClimbingStyle.BOULDER), childCount = 0, area = areaOf(it))) }
    return (fromCrags + fromFields + lone).sortedWith(compareBy({ it.type }, { it.id }))
}

private fun isBoulderField(area: ClimbingElement, elements: List<ClimbingElement>): Boolean {
    val children = elements.filter { area.holds(it) }
    if (children.any { ClimbingTags.isCrag(it.tags) || ClimbingTags.isArea(it.tags) }) return false
    return children.any { ClimbingTags.isBoulder(it.tags) } || area.tags["climbing:boulder"]?.trim() == "yes"
}

private fun climbingOf(tags: Map<String, String>, styles: List<String>, childCount: Int, area: String?): SiteClimbing {
    val grades = ClimbingTags.gradesOf(tags)
    return SiteClimbing(
        styles = styles.takeIf { it.isNotEmpty() },
        routes = (ClimbingTags.routesOf(tags) ?: childCount.takeIf { it > 0 })?.coerceAtMost(SiteClimbing.MAX_ROUTES),
        gradeSystem = grades?.system,
        gradeMin = grades?.min,
        gradeMax = grades?.max,
        rock = ClimbingTags.rockOf(tags),
        area = area,
    )
}

private fun ClimbingElement.toCrag(climbing: SiteClimbing): OsmCrag =
    OsmCrag(
        type,
        id,
        requireNotNull(name),
        centre,
        if (type == OsmMember.Type.NODE) CragRadius.of(centre, emptyList()) else CragRadius.of(centre, points),
        climbing,
    )

/** Every element of the climbing scheme with a known position, with its outline rings (closed ways) and relation members. */
internal fun OsmData.climbingElements(): List<ClimbingElement> {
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
    fun element(
        type: OsmMember.Type,
        id: Long,
        tags: Map<String, String>,
        points: List<GeoPoint>,
        rings: List<List<GeoPoint>> = emptyList(),
        members: Set<ElementKey> = emptySet(),
    ): ClimbingElement? {
        val centre = siteCentroid(points)?.takeIf { ClimbingTags.mayBeClimbing(tags) } ?: return null
        val name =
            tags["name"]?.trim()?.takeIf { it.isNotEmpty() && textFits(it, SiteRecord.MAX_NAME_LENGTH, SiteRecord.MAX_NAME_GRAPHEMES) }
        return ClimbingElement(type, id, tags, name, points, centre, rings, members)
    }
    return nodes.mapNotNull { element(OsmMember.Type.NODE, it.id, it.tags, listOf(GeoPoint(it.lat, it.lng))) } +
        ways.mapNotNull { way -> element(OsmMember.Type.WAY, way.id, way.tags, wayPoints(way), listOfNotNull(ringOf(way))) } +
        relations.mapNotNull { rel ->
            val rings =
                rel.members.filter { it.type == OsmMember.Type.WAY && it.role != "inner" }.mapNotNull { waysById[it.ref]?.let(::ringOf) }
            element(
                OsmMember.Type.RELATION,
                rel.id,
                rel.tags,
                rel.members.flatMap(::memberPoints).distinct(),
                rings,
                rel.members.mapTo(mutableSetOf()) { ElementKey(it.type, it.ref) },
            )
        }
}

private const val MIN_RING_NODES = 4

/** Whether [point] lies inside [ring] (closed, in degrees), by ray casting: rings here are small enough for plain degrees. */
internal fun inRing(point: GeoPoint, ring: List<GeoPoint>): Boolean {
    var inside = false
    var j = ring.lastIndex
    for (i in ring.indices) {
        val a = ring[i]
        val b = ring[j]
        if ((a.lat > point.lat) != (b.lat > point.lat) && point.lng < (b.lng - a.lng) * (point.lat - a.lat) / (b.lat - a.lat) + a.lng) {
            inside = !inside
        }
        j = i
    }
    return inside
}
