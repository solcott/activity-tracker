package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.textFits
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.math.roundToInt
import org.locationtech.jts.geom.Envelope
import org.locationtech.jts.index.strtree.STRtree

/** An OSM element's type and id. */
internal data class ElementKey(val type: OsmMember.Type, val id: Long)

/**
 * An element a site pass reads (crags, routes, water spots, venues), placed: its known [points], their [centre], its outline [rings]
 * (closed ways) and, for a relation, its [members].
 */
@Suppress("LongParameterList") // A holder of what the element's OSM data says, built in one place.
internal class PlacedElement(
    val type: OsmMember.Type,
    val id: Long,
    val tags: Map<String, String>,
    val points: List<GeoPoint>,
    val centre: GeoPoint,
    val rings: List<List<GeoPoint>>,
    val members: Set<ElementKey>,
) {
    val key: ElementKey = ElementKey(type, id)

    /** Its name, when it has one a site record can hold. */
    val name: String? =
        tags["name"]?.trim()?.takeIf { it.isNotEmpty() && textFits(it, SiteRecord.MAX_NAME_LENGTH, SiteRecord.MAX_NAME_GRAPHEMES) }

    /** How far its points reach from its centre, which orders holders from the smallest. */
    val extent: Double = points.maxOfOrNull { SegmentGeometry.distanceMeters(centre, it) } ?: 0.0

    /** Whether one of its rings holds [point]. */
    fun outlines(point: GeoPoint): Boolean = rings.any { inRing(point, it) }

    /** Whether the element [key] at [point] is inside it: a member of it, or inside one of its rings. */
    fun holdsAt(key: ElementKey, point: GeoPoint): Boolean = key in members || outlines(point)

    /** Whether [other] is inside it: a member of it, or centred inside one of its rings. */
    fun holds(other: PlacedElement): Boolean = other !== this && holdsAt(other.key, other.centre)
}

/**
 * Every node, way and relation whose tags [keep] accepts and that has a known position, placed: a way's rings are itself when closed, a
 * relation's its outer (not `inner`) member ways'; a relation's points are its members' ([ElementPoints]), or, with [outerPointsFirst], its
 * outer ways' when they have any.
 */
internal fun OsmData.placedElements(keep: (Map<String, String>) -> Boolean, outerPointsFirst: Boolean = false): List<PlacedElement> {
    val known = ElementPoints(this)
    fun place(
        type: OsmMember.Type,
        id: Long,
        tags: Map<String, String>,
        points: List<GeoPoint>,
        rings: List<List<GeoPoint>> = emptyList(),
        members: Set<ElementKey> = emptySet(),
    ): PlacedElement? =
        siteCentroid(points)?.takeIf { keep(tags) }?.let { centre -> PlacedElement(type, id, tags, points, centre, rings, members) }
    return nodes.mapNotNull { place(OsmMember.Type.NODE, it.id, it.tags, known.of(it)) } +
        ways.mapNotNull { way -> place(OsmMember.Type.WAY, way.id, way.tags, known.of(way), listOfNotNull(known.ringOf(way))) } +
        relations.mapNotNull { rel ->
            val outer = known.outerWaysOf(rel)
            val points = if (outerPointsFirst) outer.flatMap(known::of).distinct().ifEmpty { known.of(rel) } else known.of(rel)
            place(
                OsmMember.Type.RELATION,
                rel.id,
                rel.tags,
                points,
                outer.mapNotNull(known::ringOf),
                rel.members.mapTo(mutableSetOf()) { ElementKey(it.type, it.ref) },
            )
        }
}

/**
 * [holders] in an STR-tree by their rings' boxes, and by their members, so an element is tested only against the holders that may hold it.
 * Lookups give holders in [holders]' order, as a scan of them would.
 */
internal class HolderIndex(private val holders: List<PlacedElement>) {
    private val tree =
        STRtree().apply {
            holders.forEachIndexed { i, holder -> holder.rings.forEach { ring -> insert(envelopeOf(ring), i) } }
            build()
        }

    private val byMember: Map<ElementKey, List<Int>> =
        buildMap<ElementKey, MutableList<Int>> {
            holders.forEachIndexed { i, holder -> holder.members.forEach { getOrPut(it) { mutableListOf() } += i } }
        }

    /** The holders that hold the element [key] at [point] ([PlacedElement.holdsAt]). */
    fun holdersAt(key: ElementKey, point: GeoPoint): List<PlacedElement> = candidates(key, point).filter { it.holdsAt(key, point) }

    /** The holders one of whose rings holds [point] ([PlacedElement.outlines]). */
    fun outlining(point: GeoPoint): List<PlacedElement> = candidates(null, point).filter { it.outlines(point) }

    /** The holders that hold [element] ([PlacedElement.holds]). */
    fun holdersOf(element: PlacedElement): List<PlacedElement> = candidates(element.key, element.centre).filter { it.holds(element) }

    /** What each holder holds of [elements], in [elements]' order; a holder holding none is left out. */
    fun held(elements: List<PlacedElement>): Map<PlacedElement, List<PlacedElement>> =
        buildMap<PlacedElement, MutableList<PlacedElement>> {
            for (element in elements) for (holder in holdersOf(element)) getOrPut(holder) { mutableListOf() } += element
        }

    // A ring holds a point only within its box, so the box query misses no holder.
    private fun candidates(key: ElementKey?, point: GeoPoint): List<PlacedElement> =
        (tree.query(Envelope(point.lng, point.lng, point.lat, point.lat)).map { it as Int } + key?.let(byMember::get).orEmpty())
            .distinct()
            .sorted()
            .map(holders::get)

    private fun envelopeOf(ring: List<GeoPoint>): Envelope = Envelope().apply { for (p in ring) expandToInclude(p.lng, p.lat) }
}

/**
 * The radius of an element mapped as an outline, in meters: its farthest known point from [centre] plus [slack], between [min] and [max];
 * null for a single point, which takes its kind's default.
 */
internal fun outlineRadius(centre: GeoPoint, points: List<GeoPoint>, slack: Int, min: Int, max: Int): Int? =
    if (points.size > 1) (points.maxOf { SegmentGeometry.distanceMeters(centre, it) }.roundToInt() + slack).coerceIn(min, max) else null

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
