package io.github.solcott.activitytracker.lexicon.app

// Helpers beside the generated VenueFacility constants (feed.defs#venueFacility): which sports each facility of an indoor venue admits
// (sites/venues). The apps and the AppView read this one table.

/** Whether a venue holding [facility] admits an activity of [sport] and [subSport]. An unknown facility admits nothing. */
fun VenueFacility.admits(facility: String, sport: String, subSport: String?): Boolean =
    when (facility) {
        VenueFacility.CLIMBING,
        VenueFacility.BOULDERING -> sport == Sport.CLIMB
        VenueFacility.POOL ->
            when (sport) {
                Sport.SWIM -> subSport == null || subSport == SubSport.POOL
                Sport.WATER_FITNESS -> true
                Sport.DIVE -> subSport == SubSport.POOL || subSport == SubSport.POOL_APNEA
                else -> false
            }
        VenueFacility.ICE_RINK -> sport == Sport.ICE_SKATE || sport == Sport.CURLING || sport == Sport.ICE_HOCKEY
        VenueFacility.INDOOR_TRACK -> sport == Sport.RUN && (subSport == null || subSport == SubSport.INDOOR_TRACK)
        else -> false
    }

/** Whether a venue holding any of [facilities] admits an activity of [sport] and [subSport]. */
fun VenueFacility.admitsAny(facilities: Collection<String>, sport: String, subSport: String?): Boolean =
    facilities.any { admits(it, sport, subSport) }

/** The known facilities that admit [sport] with some sub-sport: what a Venue strip searches for. Empty when no venue admits it. */
fun VenueFacility.forSport(sport: String): List<String> =
    VenueFacility.all.filter { facility -> SPORT_SUB_SPORTS.any { (s, sub) -> s == sport && admits(facility, s, sub) } }

/** Whether some venue facility admits [sport] with some sub-sport: whether an activity of it gets a Venue strip. */
fun VenueFacility.admitsSport(sport: String): Boolean = forSport(sport).isNotEmpty()

/** The sports any facility admits, each with a sub-sport it admits it under, for [forSport]. */
private val SPORT_SUB_SPORTS: List<Pair<String, String?>> =
    listOf(
        Sport.CLIMB to null,
        Sport.SWIM to null,
        Sport.WATER_FITNESS to null,
        Sport.DIVE to SubSport.POOL,
        Sport.DIVE to SubSport.POOL_APNEA,
        Sport.ICE_SKATE to null,
        Sport.CURLING to null,
        Sport.ICE_HOCKEY to null,
        Sport.RUN to null,
    )
