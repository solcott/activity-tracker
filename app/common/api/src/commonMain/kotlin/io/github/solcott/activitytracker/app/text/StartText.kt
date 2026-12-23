package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.app.detail.FigureValue
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * How an activity's start reads (feed/activity-start-time, dev/shared-display-text), on the activity's own clock: "Today", "Yesterday" or
 * its date, and " at " its time when the viewer was served it. Today is the current date on that same clock. With no stored offset it's the
 * viewer's [zone], but a date-only start was cut at UTC midnight, so it's read in UTC to keep its day. The time of day is an [AppText.Time]
 * in the activity's offset, which each UI formats on the device's clock.
 */
object StartText {
    fun of(start: FigureValue.StartTime, now: Instant, zone: TimeZone): AppText {
        val offset = start.utcOffsetMinutes
        val clock = clock(start, zone)
        val at = Instant.fromEpochSeconds(start.epochSeconds)
        val day = DayText.day(at.toLocalDateTime(clock).date, today = now.toLocalDateTime(clock).date)
        return if (start.dateOnly) day else AppText.named("page_start_value", day, AppText.Time(start.epochSeconds, offset))
    }

    /** [record]'s start under a heading that names its day: its time of day alone, or its day when that is all the viewer was served. */
    fun underItsDay(record: ActivityRecord, now: Instant, zone: TimeZone): AppText {
        val start = startValue(record)
        return if (start.dateOnly) of(start, now, zone) else AppText.Time(start.epochSeconds, start.utcOffsetMinutes)
    }

    /** The clock [start]'s day is read on: its own offset, else UTC for a date-only start, else the viewer's [zone]. */
    fun clock(start: FigureValue.StartTime, zone: TimeZone): TimeZone =
        start.utcOffsetMinutes?.let { UtcOffset(seconds = it * SECONDS_PER_MINUTE).asTimeZone() }
            ?: if (start.dateOnly) TimeZone.UTC else zone

    /** [record]'s start as [of] reads it. */
    fun of(record: ActivityRecord, now: Instant, zone: TimeZone): AppText = of(startValue(record), now, zone)

    /**
     * The start a viewer was served: only its day when the record holds its local midnight, as it does when the time is hidden from them.
     */
    fun startValue(record: ActivityRecord): FigureValue.StartTime =
        FigureValue.StartTime(
            record.startedAt.epochSeconds,
            record.utcOffset,
            dateOnly = record.startedAt == DetailCategory.localMidnight(record.startedAt, record.utcOffset),
        )
}
