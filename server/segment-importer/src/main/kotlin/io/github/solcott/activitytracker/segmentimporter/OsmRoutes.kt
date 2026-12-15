package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.RouteRecord
import io.github.solcott.activitytracker.lexicon.app.RouteSource
import io.github.solcott.activitytracker.lexicon.app.isBoulder
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.toE7
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import org.locationtech.jts.geom.Envelope
import org.locationtech.jts.index.strtree.STRtree

/** One route of a crag in the sites file, to publish as a `feed.route` under [id] naming its crag (climbing/route-records). */
@Serializable
internal data class RouteEntry(
    /** `osm-<type>-<id>`, from the OSM element alone, so a re-extract keeps it; a record key. */
    val id: String,
    val name: String,
    /** A `feed.defs#climbingStyle`. */
    val style: String,
    /** The route's foot, in degrees times 1e7. */
    val lat: Int,
    val lon: Int,
    val source: String,
    val license: String,
    /** Who to credit for the route's data. */
    val credit: String?,
    /** The grade as OSM writes it, in [gradeSystem]. */
    val grade: String? = null,
    val gradeSystem: String? = null,
    /** In whole metres. */
    val length: Int? = null,
    val pitches: Int? = null,
)

/** What the route pass found: [routes] by the id of the crag holding each, and how many named routes no crag held. */
internal data class OsmRoutes(val routes: Map<String, List<RouteEntry>>, val orphans: Int) {
    val count: Int
        get() = routes.values.sumOf { it.size }
}

/** The credit an OSM route carries: ODbL asks for it. */
internal const val OSM_CREDIT = "© OpenStreetMap contributors"

/**
 * The route pass, after [crags] (climbing/route-records): every named `climbing=route|route_bottom` node, way (at its first node) and
 * relation (at its first member's), under the crag holding it, sorted by type and id. A crag holds a route that is its member, or whose
 * foot lies inside its outline, the smallest such crag first; else the nearest crag whose radius holds the foot. A route under no crag is
 * an orphan, only counted.
 */
internal fun OsmData.routes(crags: List<OsmCrag>): OsmRoutes {
    val elements = climbingElements()
    val cragsByKey = crags.associateBy { ElementKey(it.type, it.id) }
    val holders = HolderIndex(elements.filter { it.key in cragsByKey })
    val reaches = CragReaches(crags)
    val routes = elements.filter { it.name != null && RouteTags.isRoute(it.tags) }
    var orphans = 0
    val byCrag = mutableMapOf<String, MutableList<RouteEntry>>()
    for (route in routes.sortedWith(compareBy({ it.type }, { it.id }))) {
        val foot = route.points.first()
        val held = holders.holdersAt(route.key, foot).minByOrNull { it.extent }?.let { cragsByKey.getValue(it.key) }
        val crag = held ?: reaches.nearest(foot)
        if (crag == null) {
            orphans++
        } else {
            byCrag.getOrPut(siteIdOf(crag.type, crag.id)) { mutableListOf() } += routeEntryOf(route, foot, crag)
        }
    }
    return OsmRoutes(byCrag, orphans)
}

/** [crags] in an STR-tree by the boxes their radii reach ([NearBox]), so a route's foot is measured only against those that may hold it. */
private class CragReaches(private val crags: List<OsmCrag>) {
    private val tree =
        STRtree().apply {
            crags.forEachIndexed { i, crag -> insert(NearBox.around(crag.at, crag.radius.toDouble()), i) }
            build()
        }

    /** The nearest crag whose radius holds [foot], the first of [crags] on a tie; null when none does. */
    fun nearest(foot: GeoPoint): OsmCrag? =
        tree
            .query(Envelope(foot.lng, foot.lng, foot.lat, foot.lat))
            .map { it as Int }
            .sorted()
            .map { crags[it] to SegmentGeometry.distanceMeters(crags[it].at, foot) }
            .filter { (crag, distance) -> distance <= crag.radius }
            .minByOrNull { it.second }
            ?.first
}

/** [crags] as sites file entries, each carrying its [routes]. */
internal fun entriesOf(crags: List<OsmCrag>, routes: OsmRoutes): List<SiteEntry> =
    crags.map(::entryOf).map { entry -> routes.routes[entry.id]?.let { entry.copy(routes = it) } ?: entry }

private fun routeEntryOf(route: PlacedElement, foot: GeoPoint, crag: OsmCrag): RouteEntry {
    val grade = RouteTags.gradeOf(route.tags, crag.climbing.gradeSystem)
    return RouteEntry(
        id = siteIdOf(route.type, route.id),
        name = requireNotNull(route.name),
        style = RouteTags.styleOf(route.tags, grade?.system, crag.climbing.styles.orEmpty()),
        lat = foot.lat.toE7(),
        lon = foot.lng.toE7(),
        source = RouteSource.OSM,
        license = LICENSE_OSM,
        credit = OSM_CREDIT,
        grade = grade?.grade,
        gradeSystem = grade?.system,
        length = RouteTags.lengthOf(route.tags),
        pitches = RouteTags.pitchesOf(route.tags),
    )
}

/** A route's [grade] as written, in its [system]. */
internal data class RouteGrade(val system: String, val grade: String)

/** What OSM's climbing scheme says of a route (the wiki's Climbing and Climbing/Grading pages). */
internal object RouteTags {
    private val ROUTES = setOf("route", "route_bottom")

    /** Each style's key, `yes` when the route is climbed so, in the record's order. */
    private val STYLES =
        listOf(
            "climbing:sport" to ClimbingStyle.SPORT,
            "climbing:trad" to ClimbingStyle.TRAD,
            "climbing:toprope" to ClimbingStyle.TOP_ROPE,
            "climbing:boulder" to ClimbingStyle.BOULDER,
            "climbing:aid" to ClimbingStyle.AID,
            "climbing:ice" to ClimbingStyle.ICE,
            "climbing:mixed" to ClimbingStyle.MIXED,
        )

    private const val FEET_TO_METRES = 0.3048
    private val LENGTH = Regex("""^\s*(\d+(?:[.,]\d+)?)\s*(m|ft|')?\s*$""")

    fun isRoute(tags: Map<String, String>): Boolean = tags["climbing"] in ROUTES

    /**
     * The grade system and grade from `climbing:grade:<system>`: [cragSystem]'s when tagged, else the first tagged in the crags' order
     * ([ClimbingTags.GRADE_SYSTEMS]); an over-long grade counts as untagged.
     */
    fun gradeOf(tags: Map<String, String>, cragSystem: String?): RouteGrade? {
        val graded =
            ClimbingTags.GRADE_SYSTEMS.mapNotNull { (key, system) ->
                tags["climbing:grade:$key"]
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() && it.length <= RouteRecord.MAX_GRADE_LENGTH }
                    ?.let { RouteGrade(system, it) }
            }
        return graded.firstOrNull { it.system == cragSystem } ?: graded.firstOrNull()
    }

    /**
     * The first style tagged `yes`; else boulder when [gradeSystem] is a bouldering one; else the crag's first of [cragStyles]; else sport.
     */
    fun styleOf(tags: Map<String, String>, gradeSystem: String?, cragStyles: List<String>): String =
        STYLES.firstOrNull { (key, _) -> tags[key]?.trim() == "yes" }?.second
            ?: ClimbingStyle.BOULDER.takeIf { GradeSystem.isBoulder(gradeSystem) }
            ?: cragStyles.firstOrNull()
            ?: ClimbingStyle.SPORT

    /** `climbing:length`, else `climbing:length:max`, in whole metres (feet when it says `ft`), when in the record's range. */
    fun lengthOf(tags: Map<String, String>): Int? =
        (metres(tags["climbing:length"]) ?: metres(tags["climbing:length:max"]))?.takeIf { it in 1..RouteRecord.MAX_LENGTH }

    /** `climbing:pitches`, when in the record's range. */
    fun pitchesOf(tags: Map<String, String>): Int? =
        tags["climbing:pitches"]?.trim()?.toIntOrNull()?.takeIf { it in 1..RouteRecord.MAX_PITCHES }

    private fun metres(text: String?): Int? {
        val match = text?.let(LENGTH::matchEntire) ?: return null
        val value = match.groupValues[1].replace(',', '.').toDouble()
        return (if (match.groupValues[2] in setOf("ft", "'")) value * FEET_TO_METRES else value).roundToInt()
    }
}
