package io.github.solcott.activitytracker.app.feedfilter

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.LabelText
import kotlinx.collections.immutable.persistentListOf

/**
 * What the feed filter bar's chips say (dev/shared-display-text), which the shared bar and the native one both resolve: the types chip and
 * the date chip, and each choice of the date menu.
 */
object FeedFilterTexts {
    /** All types when none is chosen, the one type when one is, else the first by sport then sub-sport and how many more. */
    fun types(filter: FeedFilter): AppText {
        val sorted = filter.types.sortedBy { it.sport + it.subSport.orEmpty() }
        return when (sorted.size) {
            0 -> AppText.named("feed_filter_all_types")
            1 -> LabelText.activityType(sorted.single())
            else -> {
                val more = sorted.size - 1
                AppText.Plural(
                    "feed_filter_types_more",
                    more,
                    persistentListOf(LabelText.activityType(sorted.first()), AppText.whole(more.toLong())),
                )
            }
        }
    }

    /**
     * What a part-picked category's row says beside its mark, so a folded category never hides a pick: how many of its types are picked, as
     * "2 of 9". Null for a category picked whole or not at all, whose mark says it alone.
     */
    fun categoryPicked(category: CategorySelection): AppText? =
        if (category.selection == Selection.Partial) {
            AppText.named(
                "feed_filter_category_picked",
                AppText.whole(category.picked.toLong()),
                AppText.whole(category.types.size.toLong()),
            )
        } else {
            null
        }

    /** What the date chip says for [range], and each date menu choice: any time for none, else the range. */
    fun range(range: DateRange?): AppText =
        when (range) {
            null -> AppText.named("feed_filter_any_time")
            is DateRange.LastDays -> AppText.count("feed_filter_last_days", range.days)
            DateRange.ThisYear -> AppText.named("feed_filter_this_year")
            is DateRange.Custom ->
                AppText.range(
                    DateText.of(range.start),
                    DateText.of(range.endInclusive),
                )
        }

    /** The web header's one filter button once the sky has scrolled away (ui/web-shell): both chips' words, "All types · Any time". */
    fun summary(filter: FeedFilter): AppText = AppText.dotted(types(filter), range(filter.range))

    /** The date menu's choices before Custom, in order: any time (null), then the presets. */
    fun rangeChoices(): List<DateRangeChoice> = (listOf<DateRange?>(null) + DateRange.Presets).map(::DateRangeChoice)

    /** Which date menu choice [range] checks: its place in [rangeChoices], or one past their end for Custom, which follows them. */
    fun chosenRange(range: DateRange?): Int = rangeChoices().indexOfFirst { it.range == range }.takeIf { it >= 0 } ?: rangeChoices().size
}

/**
 * One of the date menu's choices ([FeedFilterTexts.rangeChoices]): [range], or null for any time. An object, so Swift can hold a null one.
 */
@Immutable class DateRangeChoice(val range: DateRange?)
