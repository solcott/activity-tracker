package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * A calendar date written out (dev/shared-display-text): the short month name, the day and the year ("Jan 5, 2026"), as every date a UI
 * shows reads (a board's entries, a segment's efforts, threshold history, gear's dates, the upload queue, a birth date); no UI writes one
 * as `YYYY-MM-DD`. A day beside today ("Today", "Yesterday") is [DayText]'s.
 */
@Suppress("TooManyFunctions") // One per way a date is written, so both UIs write each the same.
object DateText {
    /** A month's short name, [month] from 1 for January: "Dec". */
    fun monthShort(month: Int): AppText = AppText.named("month_short_$month")

    /** A weekday's short name, [isoDay] from 1 for Monday: "Sat". */
    fun weekdayShort(isoDay: Int): AppText = AppText.named("weekday_short_$isoDay")

    /** [date]'s weekday in full: "Saturday". */
    fun weekdayLong(date: LocalDate): AppText = AppText.named("weekday_long_${date.dayOfWeek.isoDayNumber}")

    /** [date] by its weekday alone while it is within the week from [today], "Sat", else as [otherwise] writes it. */
    internal fun nearDay(date: LocalDate, today: LocalDate, otherwise: AppText): AppText =
        if (today.daysUntil(date) in 0 until DAYS_PER_WEEK) weekdayShort(date.dayOfWeek.isoDayNumber) else otherwise

    /** The time of day of [at] on [zone]'s clock. */
    internal fun clockTime(at: Instant, zone: TimeZone): AppText.Time =
        AppText.Time(at.epochSeconds, zone.offsetAt(at).totalSeconds / SECONDS_PER_MINUTE)

    private const val DAYS_PER_WEEK = 7

    /** [date] with its weekday and no year, as an event's day reads: "Sat, Dec 6". */
    fun weekdayDate(date: LocalDate): AppText =
        AppText.named(
            "club_event_date_phrase",
            weekdayShort(date.dayOfWeek.isoDayNumber),
            monthShort(date.month.number),
            // A day is a label, not a quantity: never grouped (ui/number-format).
            AppText.written(date.day.toString()),
        )

    /** The date [year]-[month]-[day], [month] from 1 for January. */
    fun date(year: Int, month: Int, day: Int): AppText =
        AppText.named(
            "zones_history_date",
            monthShort(month),
            // A day and a year are labels, not quantities: never grouped (ui/number-format).
            AppText.written(day.toString()),
            AppText.written(year.toString()),
        )

    /** A day of a year that goes without saying, as a chart's short label: "Mar 2". */
    fun monthDay(month: Int, day: Int): AppText =
        AppText.named("zones_history_date_short", monthShort(month), AppText.written(day.toString()))

    /** A month of [year], [month] from 1 for January, as a heading: "May 2024". */
    fun monthYear(year: Int, month: Int): AppText =
        // A year is a label, not a quantity: never grouped (ui/number-format).
        AppText.named("month_year", monthShort(month), AppText.written(year.toString()))

    /** [date] written out. */
    fun of(date: LocalDate): AppText = date(date.year, date.month.number, date.day)

    /**
     * The moment [epochSeconds] on the clock [utcOffsetMinutes] from UTC: its date written out, at its time of day ("May 12, 2024 at 7:02
     * AM"), an [AppText.Time] in that offset, which each UI formats on the device's 12- or 24-hour clock.
     */
    fun at(epochSeconds: Long, utcOffsetMinutes: Int): AppText {
        val clock = UtcOffset(seconds = utcOffsetMinutes * SECONDS_PER_MINUTE).asTimeZone()
        val day = Instant.fromEpochSeconds(epochSeconds).toLocalDateTime(clock).date
        return AppText.named("page_start_value", of(day), AppText.Time(epochSeconds, utcOffsetMinutes))
    }

    /**
     * A `YYYY-MM-DD` date (an effort's or a board entry's) written out; the text itself when it isn't one, or names a day its month lacks.
     */
    fun isoDate(text: String): AppText = LocalDate.Formats.ISO.parseOrNull(text)?.let(::of) ?: AppText.written(text)

    /** A `YYYY-MM-DD` date as [monthDay] writes it, "Jun 22"; the text itself when it isn't one. */
    fun isoMonthDay(text: String): AppText =
        LocalDate.Formats.ISO.parseOrNull(text)?.let { monthDay(it.month.number, it.day) } ?: AppText.written(text)

    /** A `YYYY-MM-DD` date as [monthYear] writes it, "Jun 2024"; the text itself when it isn't one. */
    fun isoMonthYear(text: String): AppText =
        LocalDate.Formats.ISO.parseOrNull(text)?.let { monthYear(it.year, it.month.number) } ?: AppText.written(text)

    /**
     * A wall clock with no zone ([dateTime], a dive log's start before a zone is picked) written as [at] writes a moment: "Oct 16, 2024 at
     * 5:30 PM". Read as UTC at offset 0, it formats back to its own hour and minute on the device's 12- or 24-hour clock.
     */
    fun of(dateTime: LocalDateTime): AppText = at(dateTime.toInstant(TimeZone.UTC).epochSeconds, 0)
}
