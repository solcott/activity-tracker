package io.github.solcott.activitytracker.app.text

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.data.units.formatWhole
import io.github.solcott.activitytracker.lexicon.app.Highlight
import io.github.solcott.activitytracker.lexicon.app.HighlightKind

/**
 * A feed card's highlight line (feed/feed-cards): the solid [badge] a record leads with ("PR", "New hardest send"), or null for a first
 * visit, which a summit icon leads; its [words] ("5 km in 21:40"), null when the badge says it all; how many [more] there are; and the
 * whole as a screen reader says it ([spoken]).
 */
@Immutable data class HighlightLine(val badge: AppText?, val words: AppText?, val more: AppText?, val spoken: AppText)

/**
 * The words of what an activity was to its athlete (feed/activity-highlights), for the feed card's line and the activity page's story. The
 * AppView serves them in leading order, only those the viewer may see; a kind this version doesn't know is left out.
 */
object HighlightTexts {
    /** The badge on a tick that is its athlete's new hardest send (climbing/route-ticks), and the words for one. */
    val hardestSend: AppText = AppText.named("highlight_hardest_send")

    /** Under a summit's or pass's row on the athlete's first visit (sites/summits). */
    val firstTime: AppText = AppText.named("segment_first_time")

    /** A standard distance by name: "5 km", "1 mile", "Half marathon". */
    fun distance(meters: Int?): AppText =
        AppText.Named("goal_mark_distance_$meters", fallback = AppText.written(formatWhole(meters?.toLong() ?: 0)))

    /** The card's line for [highlights]: the first, and how many more that it doesn't name; null for none. */
    fun line(highlights: List<Highlight>?): HighlightLine? {
        val known = highlights.orEmpty().mapNotNull { highlight -> lead(highlight)?.let { highlight to it } }
        val (first, lead) = known.firstOrNull() ?: return null
        val others = known.sumOf { (highlight, _) -> count(highlight) } - count(first)
        val more = others.takeIf { it > 0 }?.let { AppText.named("highlight_more", AppText.whole(it)) }
        return HighlightLine(lead.badge, lead.words, more, AppText.joined(listOfNotNull(lead.spoken, more)) ?: lead.spoken)
    }

    /** The PRs over distances: "5 km PR in 21:40" for one, "10 km, 5 km and 1 mile PRs" for more; null for none. */
    fun distancePrs(highlights: List<Highlight>?): AppText? {
        val prs = highlights.orEmpty().filter { it.kind == HighlightKind.DISTANCE_PR && it.isTimed }
        if (prs.size == 1) return distancePr(prs.single())
        val distances = prs.mapIndexed { i, pr -> if (i == 0) distance(pr.distance) else distanceInList(pr.distance) }
        return AppText.prose(distances)?.let { AppText.named("highlight_distance_prs", it) }
    }

    /** "New hardest send" when there is one, a route's or a boulder's; null for none. */
    fun hardestSend(highlights: List<Highlight>?): AppText? {
        val sent = highlights.orEmpty().any { it.kind == HighlightKind.HARDEST_SEND }
        return if (sent) hardestSend else null
    }

    /** The first visits: "First time on Mount Olympus", or "First time on 2 summits and passes"; null for none. */
    fun firstVisits(highlights: List<Highlight>?): AppText? {
        val visits = highlights.orEmpty().filter { it.kind == HighlightKind.FIRST_VISIT }
        val only = visits.singleOrNull()?.name ?: return AppText.countOrNull("highlight_first_times", visits.size)
        return firstVisit(only)
    }

    private class Lead(val badge: AppText?, val words: AppText?, val spoken: AppText)

    private fun lead(highlight: Highlight): Lead? =
        when (highlight.kind) {
            HighlightKind.DISTANCE_PR ->
                if (!highlight.isTimed) null
                else Lead(PR, AppText.named("highlight_time", distance(highlight.distance), time(highlight)), distancePr(highlight))
            HighlightKind.HARDEST_SEND -> Lead(hardestSend, null, hardestSend)
            HighlightKind.SEGMENT_PR -> {
                val name = highlight.name?.takeIf { count(highlight) == 1 }
                if (name != null) Lead(PR, AppText.written(name), AppText.named("highlight_segment_pr", AppText.written(name)))
                else Lead(PR, AppText.count("logbook_segments", count(highlight)), AppText.count("logbook_segment_prs", count(highlight)))
            }
            HighlightKind.FIRST_VISIT -> highlight.name?.let(::firstVisit)?.let { Lead(null, it, it) }
            else -> null
        }

    /** Whether it says both what was run and how fast, as another service's might not. */
    private val Highlight.isTimed: Boolean
        get() = distance != null && seconds != null

    /** How many a highlight stands for: its segments, or one. */
    private fun count(highlight: Highlight): Int = if (highlight.kind == HighlightKind.SEGMENT_PR) highlight.count ?: 1 else 1

    private fun distancePr(highlight: Highlight): AppText =
        AppText.named("highlight_distance_pr", distance(highlight.distance), time(highlight))

    private fun time(highlight: Highlight): AppText = AppText.written(StatText.duration(highlight.seconds?.toLong() ?: 0))

    /** A distance after the first of a list, in lower case where its name is words. */
    private fun distanceInList(meters: Int?): AppText =
        when (meters) {
            HALF_MARATHON -> AppText.named("highlight_distance_21098")
            MARATHON -> AppText.named("highlight_distance_42195")
            else -> distance(meters)
        }

    private fun firstVisit(name: String): AppText = AppText.named("highlight_first_time_on", AppText.written(name))

    private val PR = AppText.named("segment_pr")
    private const val HALF_MARATHON = 21_098
    private const val MARATHON = 42_195
}
