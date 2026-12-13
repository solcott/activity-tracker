package io.github.solcott.activitytracker.lexicon.app

// Helpers beside the generated SiteCondition constants (feed.defs#siteCondition): which group each tag answers and which groups each site
// kind keeps (sites/crags, sites/water-spots), so the AppView and the apps sort a report's tags the same way.

/**
 * A group of [SiteCondition] tags: [ROCK] a crag's (several at once), and a water spot's [SIZE], [SURFACE] and [WIND] (one of each) and
 * [HAZARDS] (several at once). [tags] are in [SiteCondition.all]'s order.
 */
enum class SiteConditionGroup(val tags: List<String>, val singleChoice: Boolean) {
    ROCK(with(SiteCondition) { listOf(DRY, DAMP, WET, SEEPING) }, singleChoice = false),
    SIZE(with(SiteCondition) { listOf(FLAT, ANKLE_KNEE, WAIST_CHEST, HEAD_HIGH, OVERHEAD) }, singleChoice = true),
    SURFACE(with(SiteCondition) { listOf(GLASSY, CLEAN, CHOPPY, BLOWN_OUT) }, singleChoice = true),
    WIND(with(SiteCondition) { listOf(CALM, LIGHT, STEADY, STRONG, GUSTY) }, singleChoice = true),
    HAZARDS(with(SiteCondition) { listOf(CURRENT, ALGAE, JELLYFISH, CLOSURE_POSTED) }, singleChoice = false);

    /** The group's name in `feed.defs#spotConditionLead.group`, for a single-choice group. */
    val token: String
        get() = name.lowercase()

    companion object {
        /** The group [tag] answers, or null for a tag this build doesn't know. */
        fun of(tag: String): SiteConditionGroup? = entries.firstOrNull { tag in it.tags }

        /**
         * The groups a report on a site of [kind] keeps: a crag's [ROCK]; a surf spot's [SIZE], [SURFACE], [WIND] and [HAZARDS]; a swim
         * spot's [SURFACE] and [HAZARDS]; none for another kind.
         */
        fun keptBy(kind: String?): List<SiteConditionGroup> =
            when (kind) {
                SiteKind.CRAG -> listOf(ROCK)
                SiteKind.SURF -> listOf(SIZE, SURFACE, WIND, HAZARDS)
                SiteKind.SWIM -> listOf(SURFACE, HAZARDS)
                else -> emptyList()
            }

        /**
         * The tags of [tags] a report on a site of [kind] keeps, in [SiteCondition.all]'s order: those of the groups the kind keeps, each
         * once, and of a single-choice group only the first given.
         */
        fun keep(kind: String?, tags: Collection<String>): List<String> {
            val groups = keptBy(kind)
            val firstOfGroup = mutableSetOf<SiteConditionGroup>()
            val kept = tags.filter { tag ->
                val group = of(tag)
                when {
                    group == null || group !in groups -> false
                    !group.singleChoice -> true
                    else -> firstOfGroup.add(group)
                }
            }
            return SiteCondition.all.filter { it in kept }
        }
    }
}

/** Whether a site of [kind] is a water spot (sites/water-spots): a surf or swim spot. */
fun SiteKind.isWater(kind: String?): Boolean = kind == SiteKind.SURF || kind == SiteKind.SWIM

/** The lowest and highest water temperature a spot report may carry, in tenths of a degree Celsius (`feed.siteReport#waterTemp`). */
val SiteReportRecord.Companion.WATER_TEMPS: IntRange
    get() = MIN_WATER_TEMP..SiteReportRecord.MAX_WATER_TEMP

/** `feed.siteReport#waterTemp`'s minimum, which no generated constant states. */
private const val MIN_WATER_TEMP = -20

/**
 * The kind of water spot an activity of [sport] and [subSport] may add (sites/site-creation, sites/water-spots): a surf spot for a surf,
 * kiteboard, windsurf or SUP session, a swim spot for an open-water swim; null for any other.
 */
fun SiteKind.waterKindOf(sport: String?, subSport: String?): String? =
    when {
        WaterSport.ofSport(sport) != null -> SiteKind.SURF
        sport == Sport.SWIM && subSport == SubSport.OPEN_WATER -> SiteKind.SWIM
        else -> null
    }

/** The `feed.defs#waterSport` an activity of [sport] is, for a new surf spot's prefilled sports; null for any other sport. */
fun WaterSport.ofSport(sport: String?): String? =
    when (sport) {
        Sport.SURF -> WaterSport.SURF
        Sport.KITEBOARD -> WaterSport.KITE
        Sport.WINDSURF -> WaterSport.WINDSURF
        Sport.SUP -> WaterSport.SUP
        else -> null
    }
