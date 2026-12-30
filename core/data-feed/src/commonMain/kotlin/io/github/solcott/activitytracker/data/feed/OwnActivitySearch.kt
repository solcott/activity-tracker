package io.github.solcott.activitytracker.data.feed

import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.MatchSpan
import io.github.solcott.activitytracker.data.activity.OwnActivity
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.uistate.Page
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/**
 * The athlete's own activities near a batch's, oldest first, whether every part of the batch's span was read in full ([complete]), and
 * whether the AppView couldn't be read for some of it, so only what this device knows of was searched there ([localOnly]).
 */
class OwnActivitySearch(val activities: List<OwnActivity>, val complete: Boolean, val localOnly: Boolean = false)

/**
 * The athlete's own activities that started from [margin] before each of [spans] to [margin] after its end, for a batch however many years
 * it spans. The AppView's are read in one pass over the log, a full page at a time, skipping ahead whenever a page ends where the batch has
 * nothing ([readWindows]), so the requests follow the pages the log fills there, not the batch's activities. A second pass finds those
 * recorded there whose start was corrected since (feed/time-correction), which a file of them would copy. What this device knows of
 * ([FeedRepository.localOwnActivitiesInRange]) is read once. When the AppView fails to answer, what it gave until then and the device's are
 * all there is, [OwnActivitySearch.complete] false and [OwnActivitySearch.localOnly] true; a log with more than [maxPages] pages isn't
 * complete either. Never throws for a failed read.
 */
suspend fun FeedRepository.ownActivitiesAround(
    spans: List<MatchSpan>,
    margin: Duration = SEARCH_MARGIN,
    maxPages: Int = MAX_SEARCH_PAGES,
): OwnActivitySearch {
    val windows = windows(spans, margin)
    if (windows.isEmpty()) return OwnActivitySearch(emptyList(), complete = true)
    // A hidden start time is served as its local day's start, up to a day earlier, so the AppView is asked from a day before each window.
    val served = readWindows(windows.map { (it.start - 1.days)..<it.endExclusive }.joined(), maxPages, recorded = false)
    val moved = if (served.end == ReadEnd.Failed) served else readWindows(windows, maxPages, recorded = true)
    fun near(own: OwnActivity) = listOfNotNull(own.record.startedAt, own.record.recordedStart?.at).any(windows::holds)
    val local = localOwnActivitiesInRange(windows.first().start, windows.last().endExclusive, orRecorded = true).filter(::near)
    val ends = listOf(served.end, moved.end)
    return OwnActivitySearch(
        mergeOwn((served.activities + moved.activities).filter(::near), local),
        complete = ends.all { it == ReadEnd.Done },
        localOnly = ReadEnd.Failed in ends,
    )
}

private enum class ReadEnd {
    Done,
    Failed,
    TooMany,
}

private class ServedActivities(val activities: List<OwnActivity>, val end: ReadEnd)

/** Where a page is read from: the activities from [since] on, after [cursor] when it goes on from a page of the same. */
private class ReadFrom(val since: Instant, val cursor: String?)

/**
 * The activities the AppView serves with a start in [windows] (apart, oldest first), up to [maxPages] pages. Each page runs on past its
 * window's end, so one covers as many windows as it reaches ([nextRead]). With [recorded], by when those with a corrected start were
 * recorded.
 */
private suspend fun FeedRepository.readWindows(windows: List<OpenEndRange<Instant>>, maxPages: Int, recorded: Boolean): ServedActivities {
    val until = windows.last().endExclusive
    val found = mutableListOf<OwnActivity>()
    var from: ReadFrom? = ReadFrom(windows.first().start, cursor = null)
    var pages = 0
    while (from != null && pages < maxPages) {
        val at = from
        val page =
            runSuspendCatching { viewsStartedPage(at.since, until, sport = null, at.cursor, recorded) }.getOrNull()
                ?: return ServedActivities(found, ReadEnd.Failed)
        page.items.mapTo(found) { it.toOwnActivity() }
        from = nextRead(windows, at, page, recorded)
        pages++
    }
    return ServedActivities(found, if (from == null) ReadEnd.Done else ReadEnd.TooMany)
}

/**
 * Where to read on after [page], read from [from]: its cursor when it ended inside one of [windows], the start of the next window when it
 * ended between two, or null when there's nothing more (no cursor, one that doesn't move, or an empty page).
 */
private fun nextRead(
    windows: List<OpenEndRange<Instant>>,
    from: ReadFrom,
    page: Page<ActivityView, Unit>,
    recorded: Boolean,
): ReadFrom? {
    val cursor = page.next?.takeIf { it != from.cursor }
    // The served start, which the AppView's order and range go by, not the exact one of a hidden start time.
    val last = page.items.lastOrNull()
    val reached = if (recorded) last?.effectiveRecord()?.recordedStart?.at else last?.record?.startedAt
    return when {
        cursor == null || reached == null -> null
        windows.holds(reached) -> ReadFrom(from.since, cursor)
        else -> windows.firstOrNull { it.start > reached }?.let { ReadFrom(it.start, cursor = null) }
    }
}

/** Whether [at] falls in one of these windows, apart and oldest first. */
private fun List<OpenEndRange<Instant>>.holds(at: Instant): Boolean =
    binarySearch { window ->
        when {
            at < window.start -> 1
            at >= window.endExclusive -> -1
            else -> 0
        }
    } >= 0

/** The padded [spans] merged where they meet, oldest first and apart. */
fun windows(spans: List<MatchSpan>, margin: Duration): List<OpenEndRange<Instant>> =
    spans.map { (it.startedAt - margin)..<(it.startedAt + it.elapsed + margin) }.joined()

/** These ranges merged where they meet, oldest first and apart. */
private fun List<OpenEndRange<Instant>>.joined(): List<OpenEndRange<Instant>> {
    val merged = mutableListOf<OpenEndRange<Instant>>()
    for (range in sortedBy { it.start }) {
        val last = merged.lastOrNull()
        if (last != null && range.start <= last.endExclusive) {
            merged[merged.lastIndex] = last.start..<maxOf(last.endExclusive, range.endExclusive)
        } else {
            merged += range
        }
    }
    return merged
}

/** UTC-12 to UTC+14 apart, rounded: wide enough for any zone the athlete might place a zone-less clock in. */
val SEARCH_MARGIN: Duration = 14.hours

/** 100,000 activities: more than any log holds, and a bound on a misbehaving cursor. */
private const val MAX_SEARCH_PAGES = 1_000
