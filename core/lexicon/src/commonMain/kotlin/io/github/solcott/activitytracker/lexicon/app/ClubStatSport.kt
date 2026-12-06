package io.github.solcott.activitytracker.lexicon.app

/*
 * The club sports a club's stats are kept in (clubs/club-stats): every activity type in exactly one. Unlike [SegmentSport], indoor and
 * virtual types count, and e-bike rides are kept apart so they don't top the ride board. [OTHER] has no distance or elevation that means
 * anything, so it offers moving time and activity count only. The values are generated (`ClubStatSport`); these are its rules.
 */

private val E_BIKES = setOf(SubSport.E_BIKE, SubSport.E_MOUNTAIN)

private val BY_SPORT =
    mapOf(
        Sport.RIDE to ClubStatSport.RIDE,
        Sport.HANDCYCLE to ClubStatSport.RIDE,
        Sport.RUN to ClubStatSport.RUN,
        Sport.SWIM to ClubStatSport.SWIM,
        Sport.HIKE to ClubStatSport.HIKE,
        Sport.WALK to ClubStatSport.HIKE,
        Sport.RUCKING to ClubStatSport.HIKE,
        Sport.SNOWSHOE to ClubStatSport.HIKE,
        Sport.XC_SKI to ClubStatSport.NORDIC,
        Sport.SNOWBOARD to ClubStatSport.ALPINE,
        Sport.KAYAK to ClubStatSport.PADDLE,
        Sport.CANOE to ClubStatSport.PADDLE,
        Sport.SUP to ClubStatSport.PADDLE,
        Sport.ROW to ClubStatSport.PADDLE,
    )

/** The club sport of an activity of [sport] and [subSport]. */
fun ClubStatSport.of(sport: String, subSport: String?): String =
    when {
        sport == Sport.RIDE && subSport in E_BIKES -> E_BIKE
        sport == Sport.SKI -> if (subSport == SubSport.BACKCOUNTRY || subSport == SubSport.NORDIC) NORDIC else ALPINE
        else -> BY_SPORT[sport] ?: OTHER
    }

/** Whether [clubSport] has distance and elevation totals and boards; [ClubStatSport.OTHER] offers moving time and count only. */
fun ClubStatSport.hasDistance(clubSport: String): Boolean = clubSport != OTHER

/** The totals a board of [clubSport] may rank by ([ClubRankBy]), the default first. */
fun ClubStatSport.rankings(clubSport: String): List<String> =
    if (hasDistance(clubSport)) ClubRankBy.all else listOf(ClubRankBy.MOVING_TIME, ClubRankBy.COUNT)

/**
 * The fastest average speed of an activity of [clubSport] that counts, in mm/s, or null when it has no cap: a sport with a segment group
 * takes that group's ([SegmentSportGroup.maxSpeedMmPerS]), its indoor types included, and e-bike rides the ride cap.
 */
fun ClubStatSport.maxSpeedMmPerS(clubSport: String): Int? =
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
