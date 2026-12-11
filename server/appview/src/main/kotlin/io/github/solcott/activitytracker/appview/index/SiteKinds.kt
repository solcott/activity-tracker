package io.github.solcott.activitytracker.appview.index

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
}

/**
 * One site kind's settings (sites/site-kinds), which every rule about its sites reads: its [radius] bounds (shared with the apps through
 * [SiteKind.radiusOf]), the [duplicateMeters] within which a new centre duplicates a live site of the same kind, how many distinct visiting
 * athletes make a proposed site active ([activeAthletes]; null for the matcher's configured count), how long one stays proposed before it
 * is archived ([archiveAfter]), which activities may visit it (of [sports], but not [excludedSubSports]) and by which [rule], and whether
 * athletes may create sites of it ([athletesCreate]).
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
     * 180 days to archive, dives but not pool sessions, by entry position, and athletes may create them.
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
        )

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

    /** Sub-sports of [SUMMIT_SPORTS] that go nowhere. */
    private val INDOOR_SUB_SPORTS = setOf(SubSport.TREADMILL, SubSport.INDOOR, SubSport.INDOOR_TRACK, SubSport.VIRTUAL)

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
            excludedSubSports = INDOOR_SUB_SPORTS,
            rule = VisitRule.APPROACH,
            athletesCreate = false,
        )

    /** A pass: as [SUMMIT], with a 50 m duplicate distance. */
    val PASS = SUMMIT.copy(kind = SiteKind.PASS, radius = requireNotNull(SiteKind.radiusOf(SiteKind.PASS)), duplicateMeters = 50)

    private val settings = listOf(DIVE, SUMMIT, PASS).associateBy { it.kind }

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
