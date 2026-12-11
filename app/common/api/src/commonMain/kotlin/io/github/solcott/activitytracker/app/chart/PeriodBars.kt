package io.github.solcott.activitytracker.app.chart

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import kotlinx.collections.immutable.ImmutableList

/** How a [PeriodBar] is drawn: met in the chart colour, missed in grey, skipped hatched, paused flat, the current one lighter. */
enum class PeriodBarKind {
    Met,
    Missed,
    Skipped,
    Paused,
    Current,
}

/** One period of a [PeriodBarChart]: its height as a share of the chart's ([fraction], 0 to 1), how it's drawn, and what it is read as. */
@Immutable data class PeriodBar(val fraction: Double, val kind: PeriodBarKind, val spoken: AppText)

/**
 * A repeating goal's periods as bars, oldest first (goals/goals-page), against a dashed [target] line at that share of the chart's height,
 * read as one sentence, [description]; [first] and [last] label its two ends ("Oct 19", "This week"). Both UIs only lay it out.
 */
@Immutable
data class PeriodBarChart(
    val bars: ImmutableList<PeriodBar>,
    val target: Double,
    val description: AppText,
    val first: AppText? = null,
    val last: AppText? = null,
) {
    /** [description], for Swift: Swift export leaves out a member named `description`. */
    val spoken: AppText
        get() = description

    /** How many bars, and the [index]th, which Swift reads by index. */
    val barCount: Int
        get() = bars.size

    fun barAt(index: Int): PeriodBar = bars[index]
}
