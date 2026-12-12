package io.github.solcott.activitytracker.appview

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.time.Clock

// The UTC dates the AppView counts days by: report limits, board periods, rider windows and confirmation months.

/** How many days a viewer's own today may be from the AppView's date in UTC: a day either way covers every time zone. */
internal const val TODAY_SPREAD_DAYS = 1

/** [epochMs]'s date in UTC. */
internal fun utcDate(epochMs: Long): LocalDate = LocalDate.ofInstant(Instant.ofEpochMilli(epochMs), ZoneOffset.UTC)

/** [this] clock's current date in UTC. */
internal fun Clock.todayUtc(): LocalDate = utcDate(now().toEpochMilliseconds())

/**
 * The viewer's [today] (an ISO date a client sends) when it is within [TODAY_SPREAD_DAYS] of this clock's date in UTC, else that date: how
 * club stats, club goals and goals judge the viewer's day.
 */
internal fun Clock.viewerToday(today: String?): LocalDate {
    val utc = todayUtc()
    return today
        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?.takeIf { abs(it.toEpochDay() - utc.toEpochDay()) <= TODAY_SPREAD_DAYS } ?: utc
}
