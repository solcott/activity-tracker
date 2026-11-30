package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.TrailSource

/**
 * Which OSM features are trails for which sport group (segments/trail-candidates), in one place so tuning edits one table. A way is a trail
 * on its own only with a name; inside a named route relation, any way that isn't [excluded] is a member.
 */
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
        )

    /** Whether a way can never be part of a trail: closed to the public, an area, a sidewalk or crossing, a road, steps, a passage. */
    override fun excluded(tags: Map<String, String>): Boolean =
        tags["access"] in CLOSED_ACCESS ||
            tags["area"] == "yes" ||
            tags["footway"] in NOT_A_TRAIL_FOOTWAY ||
            tags["highway"] in ROADS ||
            tags["highway"] == "steps" ||
            tags["tunnel"] == "building_passage"

    override fun facts(tags: Map<String, String>, group: String?): WayFacts =
        OsmFacts.of(tags).let { if (it == WayFacts.NONE) it else it.copy(source = TrailSource.OSM) }

    /** Highways never crossed as shared tread: roads no one on a bike or on foot may use, and steps. */
    private val NOT_CROSSABLE = setOf("motorway", "motorway_link", "trunk", "trunk_link", "steps")

    /** Whether a way is a road, which a trail or route relation may follow only as short shared tread. */
    fun isRoad(tags: Map<String, String>): Boolean = tags["highway"] in ROADS

    /**
     * The numbers a way is signed and mapped under: its `ref` tag's values, split at `;` and trimmed. A road a trail runs along often lists
     * the trail's number among its own (`ref=NF 87672;1001`).
     */
    fun refs(tags: Map<String, String>): Set<String> =
        tags["ref"]?.split(';')?.map { it.trim() }?.filterTo(mutableSetOf()) { it.isNotEmpty() }.orEmpty()

    /**
     * Whether a trail of [group] may follow a way as short shared tread (segments/trail-candidates): a highway that isn't closed to the
     * public, an area, steps, a motorway or trunk road, or closed to [group].
     */
    fun crossable(tags: Map<String, String>, group: String): Boolean {
        val highway = tags["highway"]
        val closed = tags["access"] in CLOSED_ACCESS || tags["area"] == "yes"
        val openToGroup =
            when (group) {
                SegmentSportGroup.RIDE -> tags["bicycle"] != "no"
                in FOOT_GROUPS -> tags["foot"] != "no"
                else -> false
            }
        return highway != null && highway !in NOT_CROSSABLE && !closed && openToGroup
    }

    /** The groups a way is a trail for on its own: none without a name or when [excluded]. */
    override fun wayGroups(tags: Map<String, String>): Set<String> {
        if (tags["name"].isNullOrBlank() || excluded(tags)) return emptySet()
        val highway = tags["highway"]
        return buildSet {
            val bikes =
                highway == "cycleway" ||
                    (highway in RIDE_WAYS && tags["bicycle"] != "no") ||
                    (highway == "footway" && tags["bicycle"] in BIKES_ALLOWED) ||
                    "mtb:scale" in tags
            if (bikes) add(SegmentSportGroup.RIDE)
            if ((highway in FOOT_WAYS && tags["foot"] != "no") || "sac_scale" in tags) addAll(FOOT_GROUPS)
            PISTE_GROUPS[tags["piste:type"]]?.let(::add)
        }
    }

    private const val DOWNHILL = "downhill"

    /** `piste:type` values and the group a way of each is a trail for. */
    private val PISTE_GROUPS =
        mapOf("nordic" to SegmentSportGroup.NORDIC, "skitour" to SegmentSportGroup.SKI, DOWNHILL to SegmentSportGroup.ALPINE)

    /** The `aerialway` values that are ski lifts (segments/trail-candidates); zip lines, goods lifts and magic carpets aren't. */
    private val LIFTS = setOf("cable_car", "gondola", "mixed_lift", "chair_lift", "drag_lift", "t-bar", "j-bar", "platter", "rope_tow")

    /** Whether a way is a named ski lift, a candidate of its own ([LiftCandidates]), never part of a trail. */
    fun isLift(tags: Map<String, String>): Boolean = tags["aerialway"] in LIFTS && !tags["name"].isNullOrBlank() && !excluded(tags)

    /**
     * [tags] as trails read them: a downhill piste with no `name` takes its `piste:name`, the name OSM pistes often carry instead, so it
     * qualifies and is named by it.
     */
    fun normalized(tags: Map<String, String>): Map<String, String> {
        val pisteName = tags["piste:name"]?.takeIf { it.isNotBlank() && tags["piste:type"] == DOWNHILL && tags["name"].isNullOrBlank() }
        return if (pisteName == null) tags else tags + ("name" to pisteName)
    }

    /** The groups a route relation is a trail for: none without a name. */
    fun relationGroups(tags: Map<String, String>): Set<String> =
        when {
            tags["type"] != "route" || tags["name"].isNullOrBlank() -> emptySet()
            tags["route"] == "piste" -> if (tags["piste:type"] == DOWNHILL) setOf(SegmentSportGroup.ALPINE) else emptySet()
            else -> ROUTES[tags["route"]].orEmpty()
        }

    /** Whether a named way marks junctions: any named highway, or a named way that's a trail itself. */
    override fun marksJunctions(tags: Map<String, String>): Boolean =
        !tags["name"].isNullOrBlank() && ("highway" in tags || wayGroups(tags).isNotEmpty())

    /**
     * Which ways a way may be travelled for [group], along its own node order: forward and backward. `oneway=yes|true|1` allows forward
     * only, `-1` backward only; for rides `oneway:bicycle` overrides `oneway`. An alpine trail goes only the way its ways are drawn, top to
     * bottom by OSM's convention, whatever its tags.
     */
    override fun directions(tags: Map<String, String>, group: String): Directions {
        if (group == SegmentSportGroup.ALPINE) return Directions.FORWARD
        val oneway = (if (group == SegmentSportGroup.RIDE) tags["oneway:bicycle"] else null) ?: tags["oneway"]
        return when (oneway) {
            "yes",
            "true",
            "1" -> Directions.FORWARD
            "-1" -> Directions.BACKWARD
            else -> Directions.BOTH
        }
    }
}
