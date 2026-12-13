package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DayText
import io.github.solcott.activitytracker.lexicon.app.OfficialStatus
import io.github.solcott.activitytracker.lexicon.app.closed
import io.github.solcott.activitytracker.lexicon.app.isAdvisory
import kotlin.time.Instant
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime

/**
 * The band at the top of a Conditions card saying what the land manager says (segments/official-trail-status): [title] ("Closed by Draper
 * City", "Open per Draper City") over [detail] ("Since 8:15 AM · Checked 9:00 AM"). Closed bands take the error container with the closed
 * icon; open ones one tonal step with the check icon.
 */
@Immutable data class OfficialStatusBand(val title: AppText, val detail: AppText, val closed: Boolean)

/** The words for an official status, which both UIs resolve (segments/official-trail-status). */
object OfficialStatusTexts {
    /** The band for [status] at [now] in [zone]. */
    fun band(status: OfficialStatus, now: Instant, zone: TimeZone): OfficialStatusBand =
        // An agency advisory on a water spot is drawn as a closure is, in the error container (sites/water-spots).
        OfficialStatusBand(title = title(status), detail = detail(status, now, zone), closed = status.closed || status.isAdvisory)

    /** "Closed by Draper City", "Advisory from Oregon Health Authority" (sites/water-spots) or "Open per Draper City". */
    fun title(status: OfficialStatus): AppText =
        AppText.named(
            when {
                status.closed -> "official_closed_by"
                status.isAdvisory -> "official_advisory_by"
                else -> "official_open_per"
            },
            AppText.written(status.source),
        )

    /**
     * "Since 8:15 AM · Checked 9:00 AM", or only "Checked 9:00 AM" with no known start. A closure that names its reason or end leads with
     * them (sites/crags): "Raptor nesting · Until August 1, 2027 · Checked 9:00 AM".
     */
    fun detail(status: OfficialStatus, now: Instant, zone: TimeZone): AppText {
        val checked = AppText.named("official_checked", moment(status.checkedAt, now, zone))
        val until =
            status.until?.let {
                AppText.named("crag_closure_until", DayText.day(it.toLocalDateTime(zone).date, now.toLocalDateTime(zone).date))
            }
        val reason = status.reason?.takeIf { it.isNotBlank() }?.let(AppText::written)
        val since = status.since?.let { since(it, now, zone) }
        val lead =
            when {
                // An advisory keeps its start beside its reason: how long a bloom has lasted is the news.
                status.isAdvisory -> listOfNotNull(reason, until ?: since)
                reason != null || until != null -> listOfNotNull(reason, until)
                else -> listOfNotNull(since)
            }
        return AppText.dotted(lead + checked) ?: checked
    }

    /** "Since 8:15 AM" today, "Since yesterday", else "Since October 26, 2026". */
    fun since(at: Instant, now: Instant, zone: TimeZone): AppText {
        val day = at.toLocalDateTime(zone).date
        val today = now.toLocalDateTime(zone).date
        return when (day) {
            today -> AppText.named("official_since_time", AppText.Time(at.epochSeconds))
            today.minus(DatePeriod(days = 1)) -> AppText.named("official_since_yesterday")
            else -> AppText.named("official_since_day", DayText.day(day, today))
        }
    }

    /** A time of day today, else the day and time ("Yesterday at 9:00 PM"). */
    private fun moment(at: Instant, now: Instant, zone: TimeZone): AppText =
        if (at.toLocalDateTime(zone).date == now.toLocalDateTime(zone).date) AppText.Time(at.epochSeconds)
        else DayText.dayAndTime(at, now, zone)
}
