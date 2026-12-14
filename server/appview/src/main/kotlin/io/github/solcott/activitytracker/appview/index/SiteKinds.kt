package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.segments.CragDwell
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSport
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRadius
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.radiusOf
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

/** How an activity is placed against a site to visit it (sites/site-visits). */
internal enum class VisitRule {
    /** By the activity's entry: the first position of its segment track's first piece, within the site's radius. */
    ENTRY,

    /**
     * By the track's closest approach (sites/summits): every site whose centre comes within its radius of the line between consecutive
     * positions of any piece, one visit per site, at the first time the track came that close.
     */
    APPROACH,

    /**
     * By time spent there (sites/crags): one visit, to the live site whose radius held the most of the track's time, counting the time
     * between consecutive positions both inside it, when that's at least [CragDwell.FLOOR_S]; a track shorter than that in all visits the
     * nearest site whose radius holds its first position. On a crag the athlete's pick may replace it; on a surf spot (sites/water-spots)
     * the visit keeps the time spent inside.
     */
    DWELL,

    /**
     * By the athlete's pick alone (sites/venues): nothing is derived from the track. A pick naming a live site whose facilities admit the
     * activity gives one visit, while the athlete's segment matching is on and, with a usable track, the site's centre lies within
     * [CragDwell.NEAR_M] of it.
     */
    PICK,
}

/**
 * One site kind's settings (sites/site-kinds), which every rule about its sites reads: its [radius] bounds (shared with the apps through
 * [SiteKind.radiusOf]), the [duplicateMeters] within which a new centre duplicates a live site of the same kind, how many distinct visiting
 * athletes make a proposed site active ([activeAthletes]; null for the matcher's configured count), how long one stays proposed before it
 * is archived ([archiveAfter]), which activities may visit it (of [sports], but not [excludedSubSports]) and by which [rule], and whether
 * athletes may create sites of it ([athletesCreate]), and which amenities its page lists within how many metres of its centre
 * ([amenityReach], places/amenities; none when empty).
 */
internal data class SiteKindSettings(
    val kind: String,
    val radius: SiteRadius,
    val duplicateMeters: Int,
    val activeAthletes: Int?,
    val archiveAfter: Duration,
    val sports: Set<String>,
    val excludedSubSports: Set<String>,
    val rule: VisitRule,
    val athletesCreate: Boolean,
    val amenityReach: Map<String, Int> = emptyMap(),
) {
    /** Whether an activity of [sport] and [subSport] may visit a site of this kind. */
    fun visitedBy(sport: String, subSport: String?): Boolean = sport in sports && subSport !in excludedSubSports
}

/**
 * The kinds this AppView knows, and their settings: every kind `core/lexicon` knows ([SiteKind.known]), each of which needs settings here.
 * A site of any other kind isn't indexed or served (sites/site-kinds).
 */
internal object SiteKinds {
    /**
     * A dive site: 25 to 500 m (100 by default), a 50 m duplicate distance, the matcher's count of divers (3 by default) to become active,
     * 180 days to archive, dives but not pool sessions, by entry position, and athletes may create them; its page lists dive centres and
     * slipways within 20 km and parking within 500 m.
     */
    val DIVE =
        SiteKindSettings(
            kind = SiteKind.DIVE,
            radius = requireNotNull(SiteKind.radiusOf(SiteKind.DIVE)),
            duplicateMeters = 50,
            activeAthletes = null,
            archiveAfter = 180.days,
            sports = setOf(Sport.DIVE),
            excludedSubSports = setOf(SubSport.POOL_APNEA, SubSport.POOL),
            rule = VisitRule.ENTRY,
            athletesCreate = true,
            amenityReach = mapOf(AmenityKind.DIVE_CENTRE to 20_000, AmenityKind.SLIPWAY to 20_000, AmenityKind.PARKING to 500),
        )

    /** The trail kinds a summit, pass or crag lists within 3 km (places/amenities). */
    private val TRAIL_AMENITIES =
        listOf(
                AmenityKind.TRAILHEAD,
                AmenityKind.PARKING,
                AmenityKind.DRINKING_WATER,
                AmenityKind.TOILETS,
                AmenityKind.SHELTER,
                AmenityKind.HUT,
            )
            .associateWith { 3_000 }

    /** The outdoor travel that may reach a summit or pass (sites/summits). */
    private val SUMMIT_SPORTS =
        setOf(
            Sport.HIKE,
            Sport.RUN,
            Sport.WALK,
            Sport.RUCKING,
            Sport.MOUNTAINEERING,
            Sport.SNOWSHOE,
            Sport.SKI,
            Sport.SNOWBOARD,
            Sport.XC_SKI,
            Sport.RIDE,
            Sport.HANDCYCLE,
            Sport.CLIMB,
            Sport.EXPEDITION,
            Sport.ADVENTURE_RACE,
            Sport.ORIENTEERING,
        )

    /**
     * A summit (sites/summits): 10 to 100 m (30 by default), a 100 m duplicate distance, the matcher's count of athletes to become active,
     * 180 days to archive, outdoor travel by closest approach, and only the importer publishes them.
     */
    val SUMMIT =
        SiteKindSettings(
            kind = SiteKind.SUMMIT,
            radius = requireNotNull(SiteKind.radiusOf(SiteKind.SUMMIT)),
            duplicateMeters = 100,
            activeAthletes = null,
            archiveAfter = 180.days,
            sports = SUMMIT_SPORTS,
            excludedSubSports = SegmentSport.INDOOR,
            rule = VisitRule.APPROACH,
            athletesCreate = false,
            amenityReach = TRAIL_AMENITIES,
        )

    /** A pass: as [SUMMIT], with a 50 m duplicate distance. */
    val PASS = SUMMIT.copy(kind = SiteKind.PASS, radius = requireNotNull(SiteKind.radiusOf(SiteKind.PASS)), duplicateMeters = 50)

    /**
     * A crag (sites/crags): 20 to 1000 m (75 by default), a 50 m duplicate distance, the matcher's count of climbers to become active, 180
     * days to archive, outdoor climbs and mountaineering by dwell time, and only the importer publishes them.
     */
    val CRAG =
        SiteKindSettings(
            kind = SiteKind.CRAG,
            radius = requireNotNull(SiteKind.radiusOf(SiteKind.CRAG)),
            duplicateMeters = 50,
            activeAthletes = null,
            archiveAfter = 180.days,
            sports = setOf(Sport.CLIMB, Sport.MOUNTAINEERING),
            excludedSubSports = SegmentSport.INDOOR,
            rule = VisitRule.DWELL,
            athletesCreate = false,
            amenityReach = TRAIL_AMENITIES,
        )

    /**
     * A surf spot (sites/water-spots): 50 to 3000 m (300 by default), a 200 m duplicate distance, the matcher's count of athletes to become
     * active, 180 days to archive, surf, kiteboard, windsurf and SUP sessions by dwell time, and athletes may create them.
     */
    val SURF =
        SiteKindSettings(
            kind = SiteKind.SURF,
            radius = requireNotNull(SiteKind.radiusOf(SiteKind.SURF)),
            duplicateMeters = 200,
            activeAthletes = null,
            archiveAfter = 180.days,
            sports = setOf(Sport.SURF, Sport.KITEBOARD, Sport.WINDSURF, Sport.SUP),
            excludedSubSports = emptySet(),
            rule = VisitRule.DWELL,
            athletesCreate = true,
        )

    /**
     * A swim spot (sites/water-spots): 25 to 500 m (150 by default), a 100 m duplicate distance, the matcher's count of swimmers to become
     * active, 180 days to archive, swims but not pool sessions, by entry position, and athletes may create them.
     */
    val SWIM =
        SiteKindSettings(
            kind = SiteKind.SWIM,
            radius = requireNotNull(SiteKind.radiusOf(SiteKind.SWIM)),
            duplicateMeters = 100,
            activeAthletes = null,
            archiveAfter = 180.days,
            sports = setOf(Sport.SWIM),
            excludedSubSports = SegmentSport.INDOOR + SubSport.POOL,
            rule = VisitRule.ENTRY,
            athletesCreate = true,
        )

    /**
     * An indoor venue (sites/venues): 15 to 500 m (60 by default), a 40 m duplicate distance, the matcher's count of athletes to become
     * active, 180 days to archive, the sports some venue facility admits (which of them a venue admits is its facilities', through
     * `VenueFacility.admitsAny`), visited only by the athlete's pick, and only the importer publishes them.
     */
    val VENUE =
        SiteKindSettings(
            kind = SiteKind.VENUE,
            radius = requireNotNull(SiteKind.radiusOf(SiteKind.VENUE)),
            duplicateMeters = 40,
            activeAthletes = null,
            archiveAfter = 180.days,
            sports =
                setOf(
                    Sport.CLIMB,
                    Sport.SWIM,
                    Sport.WATER_FITNESS,
                    Sport.DIVE,
                    Sport.ICE_SKATE,
                    Sport.CURLING,
                    Sport.ICE_HOCKEY,
                    Sport.RUN,
                ),
            excludedSubSports = setOf(SubSport.OPEN_WATER, SubSport.TREADMILL),
            rule = VisitRule.PICK,
            athletesCreate = false,
        )

    private val settings = listOf(DIVE, SUMMIT, PASS, CRAG, SURF, SWIM, VENUE).associateBy { it.kind }

    val all: List<SiteKindSettings> = SiteKind.known.map { requireNotNull(settings[it]) { "no settings for the site kind $it" } }

    private val byKind = all.associateBy { it.kind }

    /** Every kind this AppView knows. */
    val kinds: List<String> = all.map { it.kind }

    /** [kind]'s settings, or null for a kind this AppView doesn't know. */
    fun of(kind: String?): SiteKindSettings? = byKind[kind]

    /** The kinds whose sites an activity of [sport] and [subSport] may visit; empty when none. */
    fun visitedBy(sport: String, subSport: String?): List<String> = all.filter { it.visitedBy(sport, subSport) }.map { it.kind }

    /** The kinds visited by [rule]. */
    fun ruledBy(rule: VisitRule): List<String> = all.filter { it.rule == rule }.map { it.kind }
}
