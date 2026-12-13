package io.github.solcott.activitytracker.traildatasets

import java.text.BreakIterator
import java.time.DateTimeException
import java.time.Instant
import java.time.MonthDay
import java.time.ZoneId
import java.time.format.DateTimeParseException
import kotlinx.serialization.Serializable

/**
 * A mapped dataset's site closures (sites/crags, sites/water-spots), its mapping's `siteClosures` block: the features of its layer are
 * areas (or points, read as [POINT_RADIUS_M] around them) that close the imported sites of [kind] whose centres they hold, or for water
 * spots put them under an advisory, for [reason], set by [source] (and the organization [org], a DID, when given), read every
 * [intervalMinutes]. Either a live [status] field says which areas are closed (or under an advisory) now, or a yearly [season] closes every
 * area between two days.
 */
@Serializable
data class SiteClosures(
    val kind: String,
    /** Why, at most [MAX_REASON_GRAPHEMES] graphemes, such as "Raptor nesting". */
    val reason: String,
    /** Who sets them, at most [DatasetStatus.MAX_SOURCE_GRAPHEMES] graphemes. */
    val source: String,
    val intervalMinutes: Int,
    val org: String? = null,
    val status: ClosureStatus? = null,
    val season: ClosureSeason? = null,
) {
    /** The first thing wrong with this block; null when it's usable. */
    @Suppress("ReturnCount", "CyclomaticComplexMethod") // One check per rule of the block.
    fun problem(): String? {
        if (kind !in KINDS) return "siteClosures kind $kind isn't one of ${KINDS.joinToString()}"
        if (reason.isBlank() || graphemes(reason.trim()) > MAX_REASON_GRAPHEMES) return "siteClosures reason is blank or too long"
        if (source.isBlank() || graphemes(source.trim()) > DatasetStatus.MAX_SOURCE_GRAPHEMES) {
            return "siteClosures source is blank or too long"
        }
        if (intervalMinutes !in DatasetStatus.MIN_INTERVAL_MINUTES..DatasetStatus.MAX_INTERVAL_MINUTES) {
            return "siteClosures interval of $intervalMinutes minutes is outside " +
                "${DatasetStatus.MIN_INTERVAL_MINUTES} to ${DatasetStatus.MAX_INTERVAL_MINUTES}"
        }
        if (org != null && !DID.matches(org)) return "siteClosures org $org isn't a DID"
        if ((status == null) == (season == null)) return "siteClosures needs exactly one of status and season"
        status?.problem()?.let {
            return it
        }
        if (kind !in WATER_KINDS && status?.values?.values?.contains(OfficialState.ADVISORY) == true) {
            return "siteClosures status maps to ${OfficialState.ADVISORY}, which only a water spot's layer may"
        }
        return season?.problem()
    }

    companion object {
        /** The site kinds a closure layer may close. */
        val KINDS = setOf("crag", "surf", "swim")

        /** The water spot kinds (sites/water-spots), whose layers may map values to [OfficialState.ADVISORY]. */
        val WATER_KINDS = setOf("surf", "swim")
        const val MAX_REASON_GRAPHEMES = 60

        /** How far around a point feature it closes, in metres. */
        const val POINT_RADIUS_M = 100.0
        private val DID = Regex("^did:[a-z]+:[A-Za-z0-9._:%-]{1,2000}$")

        private fun graphemes(text: String): Int {
            val breaks = BreakIterator.getCharacterInstance().apply { setText(text) }
            var count = 0
            while (breaks.next() != BreakIterator.DONE) count++
            return count
        }
    }
}

/** A closure layer's live status field: which [field] holds each area's state, and the table from its values to [OfficialState]s. */
@Serializable
data class ClosureStatus(val field: String, val values: Map<String, String>) {
    private val table: Map<String, String> by lazy { values.entries.associate { it.key.trim().lowercase() to it.value } }

    /** The state [value], a feature's field as published, stands for; unlisted and blank are [OfficialState.UNKNOWN]. */
    fun stateOf(value: String?): String = value?.let { table[it.trim().lowercase()] } ?: OfficialState.UNKNOWN

    fun problem(): String? =
        when {
            field.isBlank() -> "siteClosures status has a blank field"
            values.isEmpty() -> "siteClosures status has no values"
            values.values.any { it !in OfficialState.sites } ->
                "siteClosures status maps to a state that isn't one of ${OfficialState.sites}"
            else -> null
        }
}

/**
 * A yearly closure season: every area is closed from [from] through [to] (`MM-DD`, inclusive, wrapping past the new year when [to] comes
 * before [from]), each day as it falls in [timeZone].
 */
@Serializable
data class ClosureSeason(val from: String, val to: String, val timeZone: String) {
    val start: MonthDay
        get() = MonthDay.parse("--$from")

    val end: MonthDay
        get() = MonthDay.parse("--$to")

    val zone: ZoneId
        get() = ZoneId.of(timeZone)

    /**
     * The season holding [at], as its first moment and its last day's end, or null when [at] is out of season: a season from Feb 1 to Aug 1
     * holds Mar 30 and runs to the end of Aug 1 in [timeZone].
     */
    fun around(at: Instant): SeasonSpan? {
        val day = at.atZone(zone).toLocalDate()
        val year = day.year
        // The season that may hold day: this year's, or, for one that wraps past the new year, last year's.
        val candidates = if (start <= end) listOf(year) else listOf(year - 1, year)
        for (startYear in candidates) {
            val first = start.atYear(startYear)
            val last = if (start <= end) end.atYear(startYear) else end.atYear(startYear + 1)
            if (!day.isBefore(first) && !day.isAfter(last)) {
                return SeasonSpan(first.atStartOfDay(zone).toInstant(), last.plusDays(1).atStartOfDay(zone).toInstant().minusMillis(1))
            }
        }
        return null
    }

    fun problem(): String? =
        try {
            start
            end
            zone
            null
        } catch (e: DateTimeParseException) {
            "siteClosures season ${e.parsedString} isn't a MM-DD day"
        } catch (e: DateTimeException) {
            "siteClosures season time zone $timeZone isn't known (${e.message})"
        }
}

/** A closure season's span: its first moment [from] and its last day's last millisecond [until]. */
data class SeasonSpan(val from: Instant, val until: Instant)
