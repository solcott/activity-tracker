package io.github.solcott.activitytracker.lexicon.app

/**
 * The club sports a club's stats are kept in (clubs/club-stats): every activity type in exactly one. Unlike [SegmentSport], indoor and
 * virtual types count, and e-bike rides are kept apart so they don't top the ride board. [OTHER] has no distance or elevation that means
 * anything, so it offers moving time and activity count only.
 */
object ClubStatSport {
    const val RIDE = "ride"
    const val E_BIKE = "eBike"
    const val RUN = "run"
    const val SWIM = "swim"
    const val HIKE = "hike"
    const val PADDLE = "paddle"
    const val NORDIC = "nordic"
    const val ALPINE = "alpine"
    const val OTHER = "other"

    /** Every club sport, in the order clients list them when nothing else orders them. */
    val all = listOf(RIDE, E_BIKE, RUN, SWIM, HIKE, PADDLE, NORDIC, ALPINE, OTHER)

    private val E_BIKES = setOf(SubSport.E_BIKE, SubSport.E_MOUNTAIN)

    private val BY_SPORT =
        mapOf(
            Sport.RIDE to RIDE,
            Sport.HANDCYCLE to RIDE,
            Sport.RUN to RUN,
            Sport.SWIM to SWIM,
            Sport.HIKE to HIKE,
            Sport.WALK to HIKE,
            Sport.RUCKING to HIKE,
            Sport.SNOWSHOE to HIKE,
            Sport.XC_SKI to NORDIC,
            Sport.SNOWBOARD to ALPINE,
            Sport.KAYAK to PADDLE,
            Sport.CANOE to PADDLE,
            Sport.SUP to PADDLE,
            Sport.ROW to PADDLE,
        )

    /** The club sport of an activity of [sport] and [subSport]. */
    fun of(sport: String, subSport: String?): String =
        when {
            sport == Sport.RIDE && subSport in E_BIKES -> E_BIKE
            sport == Sport.SKI -> if (subSport == SubSport.BACKCOUNTRY || subSport == SubSport.NORDIC) NORDIC else ALPINE
            else -> BY_SPORT[sport] ?: OTHER
        }

    /** Whether [clubSport] has distance and elevation totals and boards; [OTHER] offers moving time and count only. */
    fun hasDistance(clubSport: String): Boolean = clubSport != OTHER

    /** The totals a board of [clubSport] may rank by ([ClubRankBy]), the default first. */
    fun rankings(clubSport: String): List<String> =
        if (hasDistance(clubSport)) ClubRankBy.all else listOf(ClubRankBy.MOVING_TIME, ClubRankBy.COUNT)

    /**
     * The fastest average speed of an activity of [clubSport] that counts, in mm/s, or null when it has no cap: a sport with a segment
     * group takes that group's ([SegmentSportGroup.maxSpeedMmPerS]), its indoor types included, and e-bike rides the ride cap.
     */
    fun maxSpeedMmPerS(clubSport: String): Int? =
        when (clubSport) {
            RIDE,
            E_BIKE -> SegmentSportGroup.maxSpeedMmPerS(SegmentSportGroup.RIDE)
            RUN -> SegmentSportGroup.maxSpeedMmPerS(SegmentSportGroup.RUN)
            HIKE -> SegmentSportGroup.maxSpeedMmPerS(SegmentSportGroup.HIKE)
            PADDLE -> SegmentSportGroup.maxSpeedMmPerS(SegmentSportGroup.PADDLE)
            NORDIC -> SegmentSportGroup.maxSpeedMmPerS(SegmentSportGroup.NORDIC)
            ALPINE -> SegmentSportGroup.maxSpeedMmPerS(SegmentSportGroup.ALPINE)
            else -> null
        }
}
