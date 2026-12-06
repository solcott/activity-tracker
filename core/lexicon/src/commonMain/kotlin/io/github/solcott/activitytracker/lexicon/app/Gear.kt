package io.github.solcott.activitytracker.lexicon.app

/*
 * The gear namespace (`app.activitytracker.gear.*`) is generated from `lexicons/app/activitytracker/gear/` (dev/lexicon-mirror):
 * [GearItemRecord], [GearAutoAssignRecord], [GearCollectionRecord], the views and totals, [GearType] and the queries. What's here is how
 * the app reads them, which the generated types can't hold.
 */

/** [GearAutoAssignRecord]'s one record, in the athlete's `self` space. */
val GearAutoAssignRecord.Companion.RKEY: String
    get() = SelfRecord.RKEY

/** No activities counted. */
val GearTotals.Companion.ZERO: GearTotals
    get() = GearTotals(activities = 0, movingTime = 0, distance = 0, elevationGain = 0, elevationLoss = 0, days = 0)

/**
 * These totals with an item's starting usage added (its distance before it was tracked, in meters, and its time, in seconds), as an item's
 * totals show it; its breakdowns never add it (gear/gear-usage).
 */
fun GearTotals.plusStarting(distance: Long?, time: Long?): GearTotals =
    copy(distance = this.distance + (distance ?: 0), movingTime = movingTime + (time ?: 0))

/** The one total the gear list shows for an item, by its [GearType] ([GearType.mainTotal]). */
enum class GearMainTotal {
    /** [GearTotals.distance]. */
    DISTANCE,

    /** [GearTotals.days] and [GearTotals.elevationLoss] (vertical). */
    DAYS_AND_VERTICAL,

    /** [GearTotals.dives]. */
    DIVES,

    /** [GearTotals.movingTime]. */
    TIME,
}

/** [type] if it's a known type, else [GearType.OTHER]: how an item is grouped and labeled. */
fun GearType.known(type: String): String = if (type in all) type else OTHER

/** The kinds [type] offers, in picker order; empty for a type with none or one this client doesn't know. */
fun GearType.kinds(type: String): List<String> = KINDS[type].orEmpty()

/** [kind] if [type] offers it, else null: an unknown kind shows as the type alone. */
fun GearType.knownKind(type: String, kind: String?): String? = kind?.takeIf { it in kinds(type) }

/** The total the gear list shows for an item of [type]; [GearMainTotal.TIME] for a type this client doesn't know. */
fun GearType.mainTotal(type: String): GearMainTotal =
    when (type) {
        BIKE,
        COMPONENT,
        SHOES,
        WHEELCHAIR,
        STROLLER,
        SKATES -> GearMainTotal.DISTANCE
        SKI,
        SNOWBOARD,
        XC_SKI,
        SKI_BOOTS,
        SNOWBOARD_BOOTS -> GearMainTotal.DAYS_AND_VERTICAL
        DIVE_GEAR -> GearMainTotal.DIVES
        else -> GearMainTotal.TIME
    }

/** The kinds each [GearType] offers, in picker order. */
private val KINDS =
    mapOf(
        GearType.BIKE to
            listOf("road", "gravel", "mountain", "cyclocross", "timeTrial", "eBike", "eMountainBike", "fatBike", "kids", "tandem"),
        GearType.COMPONENT to
            listOf(
                "chain",
                "cassette",
                "chainring",
                "crankset",
                "powerMeter",
                "tire",
                "wheelset",
                "brakePads",
                "fork",
                "shock",
                "derailleur",
                "saddle",
                "pedals",
                "battery",
            ),
        GearType.SHOES to listOf("road", "trail", "track", "racing", "walking", "hiking", "cycling", "climbing"),
        GearType.SKI to listOf("alpine", "touring", "freeride", "park", "race"),
        GearType.SNOWBOARD to listOf("allMountain", "freestyle", "freeride", "powder", "splitboard"),
        GearType.SKI_BOOTS to listOf("alpine", "touring"),
        GearType.XC_SKI to listOf("classic", "skate", "backcountry", "rollerSki"),
        GearType.SKATES to listOf("ice", "hockey", "figure", "inline", "roller"),
        GearType.BOARD to listOf("surf", "sup", "kite", "wake", "windsurf", "skate"),
        GearType.BOAT to listOf("kayak", "canoe", "rowingShell", "packraft", "sailboat"),
        GearType.PADDLE to listOf("kayak", "canoe", "sup", "oar"),
        GearType.WETSUIT to listOf("fullsuit", "springsuit", "shorty", "drysuit"),
        GearType.DIVE_GEAR to listOf("regulator", "bcd", "fins", "mask", "tank"),
        GearType.HELMET to listOf("road", "mountain", "fullFace", "timeTrial", "ski", "climbing"),
        GearType.TRAINER to listOf("smart", "wheelOn", "rollers", "treadmill", "indoorBike", "rower"),
        GearType.WHEELCHAIR to listOf("everyday", "racing", "handcycle"),
        GearType.STROLLER to listOf("running", "walking"),
        GearType.SENSOR to listOf("heartRate", "power", "speed", "cadence", "footPod", "radar"),
        GearType.DEVICE to listOf("watch", "bikeComputer", "phone", "diveComputer"),
    )
