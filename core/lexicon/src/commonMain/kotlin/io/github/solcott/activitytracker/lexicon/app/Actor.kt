package io.github.solcott.activitytracker.lexicon.app

/*
 * The actor namespace (`app.activitytracker.actor.*`) is generated from `lexicons/app/activitytracker/actor/` (dev/lexicon-mirror): the
 * profile and settings records, [ProfileDetails], [TrainingDetails], the profile views, [Visibility], [FollowPolicy], [GroupMode],
 * [Threshold], [ThresholdSource] and the queries. What's here is how the app reads them, which the generated types can't hold: each
 * one-record collection's rkey, the limits the lexicons don't state, and the known values no lexicon field names.
 */

/** [ProfileRecord]'s one record, in the athlete's repo. */
val ProfileRecord.Companion.RKEY: String
    get() = SelfRecord.RKEY

/** [PrivateDetailsRecord]'s one record, in each tier space. */
val PrivateDetailsRecord.Companion.RKEY: String
    get() = SelfRecord.RKEY

/** [ActivityDefaultsRecord]'s one record, in the athlete's `self` space. */
val ActivityDefaultsRecord.Companion.RKEY: String
    get() = SelfRecord.RKEY

/** [PrivacyZonesRecord]'s one record, in the athlete's `self` space. */
val PrivacyZonesRecord.Companion.RKEY: String
    get() = SelfRecord.RKEY

/** [RouteTrimRecord]'s one record, in the athlete's `self` space. */
val RouteTrimRecord.Companion.RKEY: String
    get() = SelfRecord.RKEY

/** [SegmentPrefsRecord]'s one record, in the athlete's `self` space. */
val SegmentPrefsRecord.Companion.RKEY: String
    get() = SelfRecord.RKEY

/** [GroupPrefsRecord]'s one record, in the athlete's `self` space. */
val GroupPrefsRecord.Companion.RKEY: String
    get() = SelfRecord.RKEY

/** [ClubPrefsRecord]'s one record, in the athlete's `self` space. */
val ClubPrefsRecord.Companion.RKEY: String
    get() = SelfRecord.RKEY

/** [SharePrefsRecord]'s one record, in the athlete's `self` space. */
val SharePrefsRecord.Companion.RKEY: String
    get() = SelfRecord.RKEY

/** [LeaderboardBracketsRecord]'s one record, in the athlete's `self` space. */
val LeaderboardBracketsRecord.Companion.RKEY: String
    get() = SelfRecord.RKEY

// Activity defaults.

/** The activity's and each [DetailCategory.all]'s visibility, each a known [Visibility] value, no category wider than the activity. */
fun ActivityDefaultsRecord.resolved(): DefaultVisibilities {
    val activity = Visibility.known(visibility)
    return DefaultVisibilities(
        activity,
        DetailCategory.all.associateWith { category ->
            Visibility.capped(
                details?.get(category)?.let { Visibility.known(it) } ?: DetailCategory.defaultWhenUnset(category, activity),
                activity,
            )
        },
    )
}

/** [category]'s value, or null when it's unset or not a known category. */
operator fun DetailVisibilities.get(category: String): String? =
    when (category) {
        DetailCategory.START_TIME -> startTime
        DetailCategory.HEART_RATE -> heartRate
        DetailCategory.POWER -> power
        DetailCategory.SPEED -> speed
        DetailCategory.CALORIES -> calories
        DetailCategory.MAP -> map
        DetailCategory.PHYSIOLOGY -> physiology
        DetailCategory.CADENCE -> cadence
        DetailCategory.DIVE -> dive
        DetailCategory.GEAR -> gear
        DetailCategory.TICKS -> ticks
        DetailCategory.SETS -> sets
        else -> null
    }

/** [values] by category token; unknown tokens are dropped. */
fun DetailVisibilities.Companion.of(values: Map<String, String>): DetailVisibilities =
    DetailVisibilities(
        startTime = values[DetailCategory.START_TIME],
        heartRate = values[DetailCategory.HEART_RATE],
        power = values[DetailCategory.POWER],
        speed = values[DetailCategory.SPEED],
        calories = values[DetailCategory.CALORIES],
        map = values[DetailCategory.MAP],
        physiology = values[DetailCategory.PHYSIOLOGY],
        cadence = values[DetailCategory.CADENCE],
        dive = values[DetailCategory.DIVE],
        gear = values[DetailCategory.GEAR],
        ticks = values[DetailCategory.TICKS],
        sets = values[DetailCategory.SETS],
    )

// Privacy zones.

/**
 * A zone's smallest radius, the lexicon's `minimum` of [PrivacyZone.radiusMeters]. [PrivacyZonesRecord.hideEndsMeters] starts at 0 (off).
 */
val PrivacyZonesRecord.Companion.MIN_RADIUS_METERS: Int
    get() = 200

/** The largest radius and hidden start/end, both the lexicon's `maximum`. */
val PrivacyZonesRecord.Companion.MAX_METERS: Int
    get() = PrivacyZonesRecord.MAX_HIDE_ENDS_METERS

/** The step radii and hidden start/end are chosen in. */
val PrivacyZonesRecord.Companion.STEP_METERS: Int
    get() = 200

// Training.

/** The lowest heart rate the training fields take, the lexicon's `minimum` of each. Beats per minute. */
val TrainingDetails.Companion.MIN_HEART_RATE: Long
    get() = 20L

/** The highest heart rate the training fields take, the lexicon's `maximum` of each. Beats per minute. */
val TrainingDetails.Companion.MAX_HEART_RATE: Long
    get() = TrainingDetails.MAX_MAX_HEART_RATE.toLong()

/** The longest zone model token, the lexicon's `maxLength` of each model field. */
val TrainingDetails.Companion.MAX_MODEL_LENGTH: Int
    get() = TrainingDetails.MAX_HEART_RATE_ZONE_MODEL_LENGTH

/** The slowest threshold speed, the lexicon's `minimum` of [SportTraining.thresholdSpeed]. Millimeters per second. */
val TrainingDetails.Companion.MIN_THRESHOLD_SPEED: Long
    get() = 100L

/** The fastest threshold speed, the lexicon's `maximum` of [SportTraining.thresholdSpeed]. Millimeters per second. */
val TrainingDetails.Companion.MAX_THRESHOLD_SPEED: Long
    get() = SportTraining.MAX_THRESHOLD_SPEED.toLong()

// Grouping.

/** The modes that let the athlete be grouped: [GroupMode.CONNECTED] and [GroupMode.ANYONE], never an unknown value. */
val GroupMode.ON: List<String>
    get() = GROUP_MODES_ON

private val GROUP_MODES_ON = listOf(GroupMode.CONNECTED, GroupMode.ANYONE)

/** Whether [mode] lets the athlete be grouped: one of [ON]. */
fun GroupMode.isOn(mode: String?): Boolean = mode in ON

/** What [ActivityDefaultsRecord.resolved] reads: the [activity]'s [Visibility] value, and each [DetailCategory]'s in [details]. */
data class DefaultVisibilities(val activity: String, val details: Map<String, String>)

/**
 * The thresholds the defaults have, which imports may update: [TrainingDetails.autoUpdate]'s known values. [Threshold.all] also holds
 * [Threshold.THRESHOLD_SPEED], which is per sport only and never read from a device.
 */
val Threshold.defaults: List<String>
    get() =
        listOf(Threshold.FUNCTIONAL_THRESHOLD_POWER, Threshold.MAX_HEART_RATE, Threshold.THRESHOLD_HEART_RATE, Threshold.RESTING_HEART_RATE)

/** Known values of [TrainingDetails.heartRateZoneModel]; the field is an open string. */
object HeartRateZoneModel {
    const val FRIEL_RUNNING = "frielRunning"
    const val FRIEL_CYCLING = "frielCycling"
    const val COGGAN = "cogganHeartRate"
    const val PERCENT_MAX = "percentMaxHeartRate"
    const val RESERVE = "heartRateReserve"
}

/** Known values of [TrainingDetails.powerZoneModel]; the field is an open string. */
object PowerZoneModel {
    const val COGGAN_6 = "coggan6"
    const val COGGAN_7 = "coggan7"
}

/** Known values of [SportTraining.speedZoneModel]; the field is an open string. */
object SpeedZoneModel {
    const val FRIEL_RUNNING = "frielRunning"
    const val FRIEL_SWIMMING = "frielSwimming"
}

/** Known values of [ProfileDetails.gender]; the field is an open string. */
object Gender {
    const val FEMALE = "female"
    const val MALE = "male"
    const val NON_BINARY = "nonBinary"

    val all = listOf(FEMALE, MALE, NON_BINARY)
}
