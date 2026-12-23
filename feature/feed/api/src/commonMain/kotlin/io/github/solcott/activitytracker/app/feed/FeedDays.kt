package io.github.solcott.activitytracker.app.feed

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DayText
import io.github.solcott.activitytracker.app.text.StartText
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ImportCardView
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.RepostedPostView
import io.github.solcott.activitytracker.lexicon.app.TimelineItem
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * The timeline's day headers (feed/feed-cards): "Today", "Yesterday" or the date, over the first item of each day, which both UIs place
 * from [of].
 *
 * The timeline is ordered by feed position (feed/timeline-order), not strictly by day: an activity posted days late sinks to when it
 * happened, but a post or a repost sits where it was made. So a header starts only where an item's day is earlier than the last header's,
 * and an item from a later day stays under the header above it rather than opening a day the list has already passed.
 */
object FeedDays {
    /**
     * The moment [item] is placed by: an activity's start, a card's latest start, a post's creation, a repost's; null for an unknown item.
     */
    fun timeOf(item: TimelineItem): Instant? =
        when (item) {
            is ActivityView -> item.effectiveRecord().startedAt
            is ImportCardView -> item.latestStartedAt
            is PostView -> item.createdAt
            is RepostedPostView -> item.reason.createdAt
            is TimelineItem.Unknown -> null
        }

    /**
     * The clock [item]'s day is read on: an activity's own, as its card reads its start ([StartText]), so a header never says another day
     * than the card under it; the viewer's [zone] for anything else.
     */
    fun clockOf(item: TimelineItem, zone: TimeZone): TimeZone =
        if (item is ActivityView) StartText.clock(StartText.startValue(item.effectiveRecord()), zone) else zone

    /**
     * The header over each item that starts a day, by the item's key ([keyOf]), its day read on its clock ([clockOf]) beside [now]'s, and
     * which items sit under a header naming their own day.
     */
    fun of(items: List<TimelineItem>, keyOf: (TimelineItem) -> String, now: Instant, zone: TimeZone): FeedDayPlan {
        var current: LocalDate? = null
        val headers = mutableMapOf<String, AppText>()
        val underOwnDay = mutableSetOf<String>()
        for (item in items) {
            val clock = clockOf(item, zone)
            val day = timeOf(item)?.toLocalDateTime(clock)?.date ?: continue
            val today = now.toLocalDateTime(clock).date
            val last = current
            if (last == null || day < last) {
                current = day
                headers[keyOf(item)] = DayText.day(minOf(day, today), today)
            }
            if (day == current) underOwnDay += keyOf(item)
        }
        return FeedDayPlan(headers.toImmutableMap(), underOwnDay.toImmutableSet())
    }
}

/** Where the timeline's day headers go ([FeedDays.of]), by the items' keys. */
@Immutable
class FeedDayPlan internal constructor(private val headers: ImmutableMap<String, AppText>, private val underOwnDay: ImmutableSet<String>) {
    /** The header over the item [key]; null for one that starts no day. */
    fun header(key: String): AppText? = headers[key]

    /** Whether the item [key] sits under a header naming its own day, so its card gives only the time of day. */
    fun isUnderOwnDay(key: String): Boolean = key in underOwnDay
}
