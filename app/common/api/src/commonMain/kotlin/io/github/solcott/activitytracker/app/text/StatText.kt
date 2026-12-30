package io.github.solcott.activitytracker.app.text

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.data.sport.RateKind
import io.github.solcott.activitytracker.data.sport.SportCatalog
import io.github.solcott.activitytracker.data.training.PaceUnit
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.WeightConversions
import io.github.solcott.activitytracker.data.units.formatClock
import io.github.solcott.activitytracker.data.units.formatDecimal
import io.github.solcott.activitytracker.data.units.formatWhole
import kotlin.math.roundToLong
import kotlinx.collections.immutable.persistentListOf

/** Below this, pace is noise from GPS jitter. */
private const val MIN_PACE_DISTANCE_M = 10

/** A stat as a UI shows it: what it is and its value. */
@Immutable data class LabeledText(val label: AppText, val value: AppText)

/**
 * How a stat reads. Inputs are the SI values records store; the text follows the athlete's [UnitSystem], which each UI passes from where it
 * keeps it. The one place these rules are written: the shared UI's `Format` and the native iOS UI both resolve what this returns. Numbers
 * are formatted here, by `formatDecimal` and `formatWhole`, so ui/number-format holds wherever the text is shown.
 */
@Suppress("TooManyFunctions") // One per kind of figure, so both UIs format each the same.
object StatText {
    private const val DISTANCE_DECIMALS = 2
    private const val SPEED_DECIMALS = 1
    private const val WEIGHT_DECIMALS = 1
    private const val DEPTH_DECIMALS = 1
    private const val TEMPERATURE_DECIMALS = 1
    private const val SECONDS_PER_HOUR = 3600L
    private const val SECONDS_PER_MINUTE = 60L

    /** What a stat with no value shows. */
    val missing: AppText = AppText.named("value_missing")

    fun distance(meters: Double?, units: UnitSystem): AppText = distance(meters, units, DISTANCE_DECIMALS)

    /** [distance] to [decimals] places, for a total where hundredths mean nothing (a club's week). */
    fun distance(meters: Double?, units: UnitSystem, decimals: Int): AppText {
        if (meters == null) return missing
        val value = formatDecimal(UnitConversions.toDistanceUnit(meters, units), decimals)
        return unit(units, "unit_distance_km", "unit_distance_mi", value)
    }

    /** A length of time as `m:ss`, or `h:mm:ss` from an hour up. Never grouped: a duration is not a quantity (ui/number-format). */
    fun duration(seconds: Long): String = formatClock(seconds)

    /**
     * A length of time as a screen reader says it, leaving out parts that are zero: "1 hour 10 minutes", "24 minutes 31 seconds", "0
     * minutes" for none.
     */
    fun spokenDuration(seconds: Long): AppText {
        val whole = seconds.coerceAtLeast(0)
        val parts =
            listOfNotNull(
                AppText.countOrNull("stat_spoken_hours", (whole / SECONDS_PER_HOUR).toInt()),
                AppText.countOrNull("stat_spoken_minutes", (whole % SECONDS_PER_HOUR / SECONDS_PER_MINUTE).toInt()),
                AppText.countOrNull("stat_spoken_seconds", (whole % SECONDS_PER_MINUTE).toInt()),
            )
        return parts.reduceOrNull { spoken, next -> AppText.named("stat_spoken_pair", spoken, next) }
            ?: AppText.count("stat_spoken_minutes", 0)
    }

    /** A distance to [decimals] places as a screen reader says it, in the athlete's units: "3.2 miles", "1 kilometer". */
    fun spokenDistance(meters: Double, units: UnitSystem, decimals: Int): AppText {
        val value = UnitConversions.toDistanceUnit(meters, units)
        val text = formatDecimal(value, decimals, trimZeros = true)
        val name =
            when (units) {
                UnitSystem.Metric -> "stat_spoken_kilometers"
                UnitSystem.Imperial -> "stat_spoken_miles"
            }
        return AppText.Plural(name, if (text == "1") 1 else 2, persistentListOf(AppText.written(text)))
    }

    /** Minutes per kilometer, or per mile. */
    fun pace(meters: Double?, seconds: Long?, units: UnitSystem): AppText = PaceUnit.distance(units).averageText(meters, seconds)

    /** km/h, or mph. */
    fun speed(mmPerSecond: Long?, units: UnitSystem): AppText {
        if (mmPerSecond == null) return missing
        val value = formatDecimal(UnitConversions.toSpeedUnit(mmPerSecond, units), SPEED_DECIMALS)
        return unit(units, "unit_speed_kmh", "unit_speed_mph", value)
    }

    /** Minutes per 100 meters, or per 100 yards. */
    fun swimPace(meters: Double?, seconds: Long?, units: UnitSystem): AppText = PaceUnit.swim(units).averageText(meters, seconds)

    /** What a pool swim's lengths come to, to the meter or yard, so one length more or less shows: "1,550 m", "1,700 yd". */
    fun swum(meters: Long, units: UnitSystem): AppText =
        if (units == UnitSystem.Metric) AppText.named("unit_pool_m", AppText.whole(meters))
        else AppText.named("unit_pool_yd", AppText.whole((meters / UnitConversions.METERS_PER_YARD).roundToLong()))

    /** The sport's average rate (speed, pace or swim pace), or null for sports where distance means little, like yoga or tennis. */
    fun rate(sport: String, meters: Double?, seconds: Long?, units: UnitSystem): LabeledText? =
        when (SportCatalog.rate(sport)) {
            RateKind.Speed -> LabeledText(AppText.named("stat_speed"), speed(UnitConversions.averageSpeed(meters, seconds), units))
            RateKind.Pace -> LabeledText(AppText.named("stat_pace"), pace(meters, seconds, units))
            RateKind.SwimPace -> LabeledText(AppText.named("stat_pace"), swimPace(meters, seconds, units))
            RateKind.None -> null
        }

    /** Meters, or feet. */
    fun elevation(meters: Double?, units: UnitSystem): AppText {
        if (meters == null) return missing
        val value = formatWhole(UnitConversions.toElevationUnit(meters, units).roundToLong())
        return unit(units, "unit_elevation_m", "unit_elevation_ft", value)
    }

    /** A dive depth, or another short length like a jump, in meters, or feet, to one decimal. */
    fun depth(meters: Double?, units: UnitSystem): AppText {
        if (meters == null) return missing
        val value = formatDecimal(UnitConversions.toElevationUnit(meters, units), DEPTH_DECIMALS)
        return unit(units, "unit_elevation_m", "unit_elevation_ft", value)
    }

    /** A record temperature (tenths of °C), in °C or °F to one decimal, so a whole-degree sample reads exactly: 27 °C is 80.6 °F. */
    fun temperature(tenthsCelsius: Long?, units: UnitSystem): AppText {
        if (tenthsCelsius == null) return missing
        val value = formatDecimal(UnitConversions.toTemperatureUnit(tenthsCelsius, units), TEMPERATURE_DECIMALS)
        return unit(units, "unit_temperature_c", "unit_temperature_f", value)
    }

    /** A water temperature (tenths of °C) in whole °C or °F, as a spot's conditions and its report's stepper show it: "16 °C". */
    fun wholeTemperature(tenthsCelsius: Long?, units: UnitSystem): AppText {
        if (tenthsCelsius == null) return missing
        val value = formatDecimal(UnitConversions.toTemperatureUnit(tenthsCelsius, units), 0)
        return unit(units, "unit_temperature_c", "unit_temperature_f", value)
    }

    /** A heart rate in beats per minute: "142 bpm". */
    fun heartRate(bpm: Int?): AppText = bpm?.let { AppText.named("unit_bpm", AppText.whole(it)) } ?: missing

    /** A profile weight (grams) in kg or lb, to one decimal. */
    fun weight(grams: Long, units: UnitSystem): AppText {
        val value = formatDecimal(WeightConversions.toWeightUnit(grams, units), WEIGHT_DECIMALS)
        return unit(units, "unit_weight_kg", "unit_weight_lb", value)
    }

    /** A set's weight (grams) in kg or lb, with a decimal only when it has one: "90 kg", "22.5 kg". */
    fun setWeight(grams: Long, units: UnitSystem): AppText {
        val value = formatDecimal(WeightConversions.toWeightUnit(grams, units), WEIGHT_DECIMALS, trimZeros = true)
        return unit(units, "unit_weight_kg", "unit_weight_lb", value)
    }

    /** All a workout lifted (grams), in whole kg or lb: "3,600 kg". */
    fun totalWeight(grams: Long, units: UnitSystem): AppText =
        unit(units, "unit_weight_kg", "unit_weight_lb", formatWhole(WeightConversions.toWeightUnit(grams, units).roundToLong()))

    private fun unit(units: UnitSystem, metric: String, imperial: String, value: String): AppText =
        AppText.named(
            when (units) {
                UnitSystem.Metric -> metric
                UnitSystem.Imperial -> imperial
            },
            AppText.written(value),
        )
}

/** [seconds] per this unit, with its unit: "5:12 /km", "1:50 /100 yd". */
fun PaceUnit.text(seconds: Long): AppText =
    AppText.named(
        when (this) {
            PaceUnit.PerKilometer -> "unit_pace_per_km"
            PaceUnit.PerMile -> "unit_pace_per_mi"
            PaceUnit.Per100Meters -> "unit_pace_per_100m"
            PaceUnit.Per100Yards -> "unit_pace_per_100yd"
        },
        AppText.written(StatText.duration(seconds)),
    )

/** The average pace per this unit over [meters] in [seconds]; [StatText.missing] without both, or over too short a distance for a pace. */
private fun PaceUnit.averageText(meters: Double?, seconds: Long?): AppText =
    if (meters == null || seconds == null || meters < MIN_PACE_DISTANCE_M) StatText.missing
    else text(secondsOver(meters, seconds).roundToLong())
