package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.TrailSeason
import io.github.solcott.activitytracker.lexicon.app.TrailSource
import io.github.solcott.activitytracker.lexicon.app.downhillOnly

/**
 * Which OSM features are trails for which sport group (segments/trail-candidates), in one place so tuning edits one table. A way is a trail
 * on its own only with a name; inside a named route relation, any way that isn't [excluded] is a member.
 */
@Suppress("TooManyFunctions") // Each OSM rule a trail candidate is read by, summer and winter, in one table.
internal object TrailTags : TrailRules {
    override val source = SegmentSource.OSM
    override val license = LICENSE_OSM
    override val attribution: String? = null

    private val ROADS =
        setOf(
            "motorway",
            "motorway_link",
            "trunk",
            "trunk_link",
            "primary",
            "primary_link",
            "secondary",
            "secondary_link",
            "tertiary",
            "tertiary_link",
            "unclassified",
            "residential",
            "service",
            "living_street",
            "road",
            "busway",
        )
    private val RIDE_WAYS = setOf("path", "track", "bridleway")
    private val FOOT_WAYS = setOf("path", "footway", "track", "bridleway")
    private val CLOSED_ACCESS = setOf("private", "no")
    private val NOT_A_TRAIL_FOOTWAY = setOf("sidewalk", "crossing")
    private val BIKES_ALLOWED = setOf("yes", "designated")
    private val FOOT_GROUPS = setOf(SegmentSportGroup.RUN, SegmentSportGroup.HIKE)

    /** Route relation `route` values and the groups they're trails for. */
    private val ROUTES =
        mapOf(
            "mtb" to setOf(SegmentSportGroup.RIDE),
            "bicycle" to setOf(SegmentSportGroup.RIDE),
            "hiking" to FOOT_GROUPS,
            "foot" to FOOT_GROUPS,
            "running" to FOOT_GROUPS,
            "ski" to setOf(SegmentSportGroup.NORDIC),
            "canoe" to setOf(SegmentSportGroup.PADDLE),
            "snowmobile" to setOf(SegmentSportGroup.SNOWMOBILE),
        )

    /**
     * Whether a way can never be part of a trail: closed to the public, an area, a sidewalk or crossing, a road, steps, a passage, a lap
     * track ([isTrack]).
     */
    override fun excluded(tags: Map<String, String>): Boolean =
        isTrack(tags) ||
            tags["access"] in CLOSED_ACCESS ||
            tags["area"] == "yes" ||
            tags["footway"] in NOT_A_TRAIL_FOOTWAY ||
            tags["highway"] in ROADS ||
            tags["highway"] == "steps" ||
            tags["tunnel"] == "building_passage"

    /**
     * What a way says about a line of [group] (segments/trail-attributes): its OSM facts, with the snowshoe mark only for hike lines (and
     * lines of no one group), and `seasons: [winter]` for a winter-only line whose way gives no season of its own: a snowmobile or sled
     * line, or a hike line on a snowshoe route with no `highway` tag. Summer groups' lines along the same way get neither.
     */
    override fun facts(tags: Map<String, String>, group: String?): WayFacts {
        val osm = OsmFacts.of(tags).let { if (group == null || group == SegmentSportGroup.HIKE) it else it.copy(snowshoe = null) }
        val noSeason = osm.seasonal == null && osm.seasons == null && osm.open == null
        val facts = if (noSeason && winterOnly(tags, group)) osm.copy(seasons = setOf(TrailSeason.WINTER)) else osm
        return if (facts == WayFacts.NONE) facts else facts.copy(source = TrailSource.OSM)
    }

    /** Whether a line of [group] along a way is used only in winter: a snowmobile or sled line, or a snowshoe-only hike line. */
    private fun winterOnly(tags: Map<String, String>, group: String?): Boolean =
        group in WINTER_GROUPS || (group == SegmentSportGroup.HIKE && isSnowshoeRoute(tags) && "highway" !in tags)

    private val WINTER_GROUPS = setOf(SegmentSportGroup.SNOWMOBILE, SegmentSportGroup.SLED)

    /** Whether a way is a marked snowshoe route: a `piste:type=hike` or `snowshoe=designated` (segments/trail-attributes). */
    fun isSnowshoeRoute(tags: Map<String, String>): Boolean = tags["piste:type"] == HIKE_PISTE || tags["snowshoe"] == "designated"

    /** Highways never crossed as shared tread: roads no one on a bike or on foot may use, and steps. */
    private val NOT_CROSSABLE = setOf("motorway", "motorway_link", "trunk", "trunk_link", "steps")

    /** Whether a way is a road, which a trail or route relation may follow only as short shared tread. */
    fun isRoad(tags: Map<String, String>): Boolean = tags["highway"] in ROADS

    /** The `snowmobile` values that open a road to snowmobile trails. */
    private val SNOWMOBILES_ALLOWED = setOf("yes", "designated")

    /**
     * Whether snowmobile trails may follow a road along its whole length (segments/trail-candidates): a road open to the public that isn't
     * a motorway or trunk and is tagged `snowmobile=designated` or `snowmobile=yes`, as unplowed roads that carry corridors are.
     */
    fun isSnowmobileRoad(tags: Map<String, String>): Boolean =
        isRoad(tags) &&
            tags["highway"] !in NOT_CROSSABLE &&
            tags["snowmobile"] in SNOWMOBILES_ALLOWED &&
            tags["access"] !in CLOSED_ACCESS &&
            tags["area"] != "yes"

    /**
     * Whether a route relation of [groups] keeps [tags]' way as one of its own members: any way not [excluded], and for snowmobile routes
     * alone also a [isSnowmobileRoad]; never a way closed to snowmobiles on a snowmobile route.
     */
    fun isMember(tags: Map<String, String>, groups: Set<String>): Boolean {
        val snowmobile = SegmentSportGroup.SNOWMOBILE in groups
        return when {
            snowmobile && tags["snowmobile"] == "no" -> false
            !excluded(tags) -> true
            else -> snowmobile && groups.all { it == SegmentSportGroup.SNOWMOBILE } && isSnowmobileRoad(tags)
        }
    }

    /**
     * The numbers a way is signed and mapped under: its `ref` tag's values, split at `;` and trimmed. A road a trail runs along often lists
     * the trail's number among its own (`ref=NF 87672;1001`).
     */
    fun refs(tags: Map<String, String>): Set<String> =
        tags["ref"]?.split(';')?.map { it.trim() }?.filterTo(mutableSetOf()) { it.isNotEmpty() }.orEmpty()

    /**
     * Whether a trail of [group] may follow a way as short shared tread (segments/trail-candidates): a highway that isn't closed to the
     * public, an area, steps, a motorway or trunk road, a lap track ([isTrack]), or closed to [group]. Snowmobile trails cross any such way
     * not tagged `snowmobile=no`; groups other than rides, foot and snowmobiles cross none.
     */
    fun crossable(tags: Map<String, String>, group: String): Boolean {
        val highway = tags["highway"]
        val closed = tags["access"] in CLOSED_ACCESS || tags["area"] == "yes" || isTrack(tags)
        val openToGroup =
            when (group) {
                SegmentSportGroup.RIDE -> tags["bicycle"] != "no"
                in FOOT_GROUPS -> tags["foot"] != "no"
                SegmentSportGroup.SNOWMOBILE -> tags["snowmobile"] != "no"
                else -> false
            }
        return highway != null && highway !in NOT_CROSSABLE && !closed && openToGroup
    }

    /**
     * The groups a way is a trail for on its own: none without a name or when [excluded], except a named road designated for snowmobiles, a
     * snowmobile trail and nothing else. Winter tags add to what its other tags give: `piste:type=sled` sled, a snowshoe route hike (not
     * run), `snowmobile=designated` snowmobile.
     */
    override fun wayGroups(tags: Map<String, String>): Set<String> =
        when {
            tags["name"].isNullOrBlank() -> emptySet()
            isSectionWay(tags) -> if (tags["access"] in CLOSED_ACCESS) emptySet() else setOf(SegmentSportGroup.PADDLE)
            excluded(tags) ->
                setOfNotNull(SegmentSportGroup.SNOWMOBILE.takeIf { isSnowmobileRoad(tags) && tags["snowmobile"] == "designated" })
            else -> summerGroups(tags) + winterGroups(tags)
        }

    /** The `waterway` values a whitewater section runs along (segments/trail-candidates). */
    private val SECTION_WATERWAYS = setOf("river", "stream", "canal")

    private const val SECTION_NAME = "whitewater:section_name"

    private fun holds(tags: Map<String, String>, key: String, value: String): Boolean =
        tags[key]?.split(';')?.any { it.trim() == value } == true

    /** Whether a way is a `waterway=river|stream|canal`, whose node order is the way the water runs. */
    fun isWaterway(tags: Map<String, String>): Boolean = tags["waterway"] in SECTION_WATERWAYS

    /**
     * Whether a way is a whitewater section (segments/trail-candidates): tagged `whitewater=section`, or a `waterway=river|stream|canal`
     * carrying `whitewater:section_name`. A waterway with a grade and no section name is no section: its name is the whole river's.
     */
    fun isSectionWay(tags: Map<String, String>): Boolean =
        holds(tags, "whitewater", "section") || (isWaterway(tags) && !tags[SECTION_NAME].isNullOrBlank())

    /** Whether a relation is a whitewater section: tagged `whitewater=section`, or a `type=route` + `route=whitewater` route. */
    fun isSectionRelation(tags: Map<String, String>): Boolean =
        holds(tags, "whitewater", "section") || (tags["type"] == "route" && tags["route"] == "whitewater")

    /** What a route relation is named: its `name`, else, for a whitewater section, its `whitewater:section_name`; null for neither. */
    fun relationName(tags: Map<String, String>): String? =
        tags["name"]?.trim()?.takeIf { it.isNotEmpty() }
            ?: tags[SECTION_NAME]?.trim()?.takeIf { it.isNotEmpty() && isSectionRelation(tags) }

    /** The groups a named, open way's bicycle, foot and `sac_scale`/`mtb:scale` tags make it a trail for. */
    private fun summerGroups(tags: Map<String, String>): Set<String> {
        val highway = tags["highway"]
        val bikes =
            highway == "cycleway" ||
                (highway in RIDE_WAYS && tags["bicycle"] != "no") ||
                (highway == "footway" && tags["bicycle"] in BIKES_ALLOWED) ||
                "mtb:scale" in tags
        val foot = (highway in FOOT_WAYS && tags["foot"] != "no") || "sac_scale" in tags
        return setOfNotNull(SegmentSportGroup.RIDE.takeIf { bikes }) + (if (foot) FOOT_GROUPS else emptySet())
    }

    /** The groups a named, open way's piste, snowshoe and snowmobile tags make it a trail for. */
    private fun winterGroups(tags: Map<String, String>): Set<String> =
        setOfNotNull(
            PISTE_GROUPS[tags["piste:type"]],
            SegmentSportGroup.HIKE.takeIf { isSnowshoeRoute(tags) },
            SegmentSportGroup.SNOWMOBILE.takeIf { tags["snowmobile"] == "designated" },
        )

    private const val DOWNHILL = "downhill"
    private const val SLED = "sled"
    private const val HIKE_PISTE = "hike"

    /** `piste:type` values and the group a way of each is a trail for; `hike` is a snowshoe route ([isSnowshoeRoute]). */
    private val PISTE_GROUPS =
        mapOf(
            "nordic" to SegmentSportGroup.NORDIC,
            "skitour" to SegmentSportGroup.SKI,
            DOWNHILL to SegmentSportGroup.ALPINE,
            SLED to SegmentSportGroup.SLED,
        )

    /** The `piste:type` values whose nameless ways take their `piste:name`, and the groups of `route=piste` relations of each. */
    private val NAMED_PISTES = mapOf(DOWNHILL to SegmentSportGroup.ALPINE, SLED to SegmentSportGroup.SLED)

    /** The `aerialway` values that are ski lifts (segments/trail-candidates); zip lines, goods lifts and magic carpets aren't. */
    private val LIFTS = setOf("cable_car", "gondola", "mixed_lift", "chair_lift", "drag_lift", "t-bar", "j-bar", "platter", "rope_tow")

    /** Whether a way is a named ski lift, a candidate of its own ([LiftCandidates]), never part of a trail. */
    fun isLift(tags: Map<String, String>): Boolean = tags["aerialway"] in LIFTS && !tags["name"].isNullOrBlank() && !excluded(tags)

    /**
     * Whether a way is a lap track of a known type ([TrackTags.typeOf]), a candidate of its own ([TrackCandidates]) when it closes, never
     * part of a trail, a route or shared tread, whether or not it closes.
     */
    fun isTrack(tags: Map<String, String>): Boolean = TrackTags.typeOf(tags) != null

    /**
     * [tags] as trails read them: a downhill or sled piste with no `name` takes its `piste:name`, the name OSM pistes often carry instead,
     * so it qualifies and is named by it; a `whitewater=section` way with no `name` takes its `whitewater:section_name`, and a waterway
     * carrying a section name is named by it alone, never by its `name`, the whole river's (segments/trail-candidates).
     */
    fun normalized(tags: Map<String, String>): Map<String, String> {
        val sectionName = tags[SECTION_NAME]?.trim()?.takeIf { it.isNotEmpty() }
        val name =
            when {
                // A waterway's name is the whole river's; its section is named by its section name alone.
                sectionName != null && isWaterway(tags) -> sectionName
                sectionName != null && isSectionWay(tags) && tags["name"].isNullOrBlank() -> sectionName
                tags["piste:type"] in NAMED_PISTES && tags["name"].isNullOrBlank() -> tags["piste:name"]?.takeIf { it.isNotBlank() }
                else -> null
            }
        return if (name == null) tags else tags + ("name" to name)
    }

    /** The groups a route relation is a trail for: none without a name; a whitewater section ([isSectionRelation]) paddle alone. */
    fun relationGroups(tags: Map<String, String>): Set<String> =
        when {
            isSectionRelation(tags) -> if (relationName(tags) == null) emptySet() else setOf(SegmentSportGroup.PADDLE)
            tags["type"] != "route" || tags["name"].isNullOrBlank() -> emptySet()
            tags["route"] == "piste" -> NAMED_PISTES[tags["piste:type"]]?.let(::setOf).orEmpty()
            else -> ROUTES[tags["route"]].orEmpty()
        }

    /** Whether a named way marks junctions: any named highway, or a named way that's a trail itself. */
    override fun marksJunctions(tags: Map<String, String>): Boolean =
        !tags["name"].isNullOrBlank() && ("highway" in tags || wayGroups(tags).isNotEmpty())

    /**
     * Which ways a way may be travelled for [group], along its own node order: forward and backward. `oneway=yes|true|1` allows forward
     * only, `-1` backward only; for rides `oneway:bicycle` overrides `oneway`, and for snowmobiles `oneway:snowmobile`. An alpine or sled
     * trail goes only the way its ways are drawn, top to bottom by OSM's convention, whatever its tags.
     */
    override fun directions(tags: Map<String, String>, group: String): Directions {
        if (group in SegmentSportGroup.downhillOnly) return Directions.FORWARD
        val own =
            when (group) {
                SegmentSportGroup.RIDE -> tags["oneway:bicycle"]
                SegmentSportGroup.SNOWMOBILE -> tags["oneway:snowmobile"]
                else -> null
            }
        val oneway = own ?: tags["oneway"]
        return when (oneway) {
            "yes",
            "true",
            "1" -> Directions.FORWARD
            "-1" -> Directions.BACKWARD
            else -> Directions.BOTH
        }
    }
}
