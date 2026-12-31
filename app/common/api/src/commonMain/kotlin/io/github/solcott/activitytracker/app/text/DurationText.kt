package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.data.units.UnitFactors.MINUTES_PER_HOUR
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/**
 * How a length of time reads (dev/shared-display-text). A length of time follows no device setting, unlike a time of day ([AppText.Time]),
 * so its unit, its rounding and its words are all chosen here, for the shared and the native UI. The clock form of a stat ("1:23:45") is
 * [StatText.duration].
 */
object DurationText {
    /**
     * [duration] rounded to its largest unit, for an estimate: "40 min" (whole minutes, at least 1) under an hour, "3 h" under a day, and
     * "2 days" from a day up, each rounded.
     */
    fun approximate(duration: Duration): AppText =
        when {
            duration < 1.hours -> AppText.count("duration_minutes", duration.inWholeMinutes.toInt().coerceAtLeast(1))
            duration < 1.days -> AppText.count("duration_hours", (duration / 1.hours).roundToInt().coerceAtLeast(1))
            else -> AppText.count("duration_days", (duration / 1.days).roundToInt().coerceAtLeast(1))
        }

    /** [minutes] as hours and minutes, "1 h 52 min", hours ungrouped: a length that reads badly as a clock time. */
    fun hoursMinutes(minutes: Int): AppText =
        AppText.named(
            "unit_hours_minutes",
            AppText.written("${minutes / MINUTES_PER_HOUR}"),
            AppText.written("${minutes % MINUTES_PER_HOUR}"),
        )

    /** [minutes] as hours and minutes with neither shown at zero: "5 h", "5 h 20 min", "40 min". */
    fun compact(minutes: Long): AppText {
        val hours = minutes / MINUTES_PER_HOUR
        val rest = minutes % MINUTES_PER_HOUR
        return when {
            hours == 0L -> AppText.named("unit_minutes", AppText.whole(rest))
            rest == 0L -> AppText.named("unit_hours", AppText.whole(hours))
            else -> AppText.named("unit_hours_minutes", AppText.whole(hours), AppText.whole(rest))
        }
    }
}
