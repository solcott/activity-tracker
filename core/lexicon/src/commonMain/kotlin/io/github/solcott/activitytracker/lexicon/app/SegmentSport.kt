package io.github.solcott.activitytracker.lexicon.app

/**
 * Which [SegmentSportGroup] an activity type can match segments in. An activity type maps to at most one group; indoor and virtual types
 * map to none, so they never match a segment. Whitewater is [SegmentSportGroup.PADDLE], as kayaking is (segments/whitewater-sections).
 * Lift-served skiing and snowboarding are [SegmentSportGroup.ALPINE]; backcountry skiing is [SegmentSportGroup.SKI] and cross-country
 * skiing [SegmentSportGroup.NORDIC]. Snowmobiling is [SegmentSportGroup.SNOWMOBILE] and snowshoeing [SegmentSportGroup.HIKE]; motorcycling,
 * karting and car track days are [SegmentSportGroup.MOTOR], and motocross, ATV and overland none; nothing maps to [SegmentSportGroup.SLED]
 * yet.
 */
object SegmentSport {
    /** An activity type's [group], and whether it's an e-bike ride (marked on its efforts). */
    data class Grouped(val group: String, val eBike: Boolean = false)

    /** Sub-sports that go nowhere: no segment, site or summit is matched from them. */
    val INDOOR: Set<String> = setOf(SubSport.INDOOR, SubSport.VIRTUAL, SubSport.TREADMILL, SubSport.INDOOR_TRACK)
    private val E_BIKE = setOf(SubSport.E_BIKE, SubSport.E_MOUNTAIN)

    private val GROUPS =
        mapOf(
            Sport.RIDE to SegmentSportGroup.RIDE,
            Sport.HANDCYCLE to SegmentSportGroup.RIDE,
            Sport.RUN to SegmentSportGroup.RUN,
            Sport.HIKE to SegmentSportGroup.HIKE,
            Sport.WALK to SegmentSportGroup.HIKE,
            Sport.RUCKING to SegmentSportGroup.HIKE,
            Sport.SNOWSHOE to SegmentSportGroup.HIKE,
            Sport.XC_SKI to SegmentSportGroup.NORDIC,
            Sport.SNOWBOARD to SegmentSportGroup.ALPINE,
            Sport.SNOWMOBILE to SegmentSportGroup.SNOWMOBILE,
            Sport.KAYAK to SegmentSportGroup.PADDLE,
            Sport.CANOE to SegmentSportGroup.PADDLE,
            Sport.SUP to SegmentSportGroup.PADDLE,
            Sport.WHITEWATER to SegmentSportGroup.PADDLE,
            Sport.ROW to SegmentSportGroup.PADDLE,
            Sport.MOTORCYCLE to SegmentSportGroup.MOTOR,
            Sport.KARTING to SegmentSportGroup.MOTOR,
            Sport.CAR_TRACK_DAY to SegmentSportGroup.MOTOR,
        )

    /** The group of an activity of [sport] and [subSport], or null when it can't match segments. */
    fun of(sport: String, subSport: String?): Grouped? {
        val group =
            when {
                subSport in INDOOR -> null
                sport == Sport.SKI -> if (subSport == SubSport.BACKCOUNTRY) SegmentSportGroup.SKI else SegmentSportGroup.ALPINE
                else -> GROUPS[sport]
            }
        return group?.let { Grouped(it, eBike = it == SegmentSportGroup.RIDE && subSport in E_BIKE) }
    }
}

/**
 * The board of an activity of [sport] and [subSport], or null when it can't match segments or its group has no boards, as snowmobiling and
 * motorsports haven't (segments/segment-leaderboards).
 */
fun SegmentBoard.of(sport: String, subSport: String?): String? =
    SegmentSport.of(sport, subSport)
        ?.takeUnless { it.group in SegmentSportGroup.unranked }
        ?.let { if (it.eBike) SegmentBoard.E_BIKE else sport }
