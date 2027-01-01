package io.github.solcott.activitytracker.data.chart

import androidx.compose.runtime.Immutable

/**
 * A marked moment's label to place, in pixels: its line at [x], its text [width] wide, at the chart's foot with [bottom] rather than its
 * top. An [early] one goes before its line from [ChartMarkLabels.EARLY_END] of the way along (a goal's Today, whose line climbs there).
 */
@Immutable data class MarkLabel(val x: Float, val width: Float, val bottom: Boolean = false, val early: Boolean = false)

/** Where a label goes: from [left], [row] rows in from the chart's top or foot. */
@Immutable data class MarkLabelPlace(val left: Float, val row: Int)

/**
 * Where the labels beside a chart's marked moments go (a gas switch, a warning), so none is cut off, crossed by another moment's line or
 * printed over another label: the rule the shared chart and the native iOS chart both lay theirs out by.
 */
object ChartMarkLabels {
    /** How far along the chart an early label may end before it goes before its line. */
    const val EARLY_END: Float = 0.8f

    /**
     * The places of [labels] between [from] and [to], each [gap] from its line: after the line, or before it where that fits better (the
     * chart's end, or another moment's line in the way), then a row further in while it would touch a label already placed.
     */
    fun place(labels: List<MarkLabel>, from: Float, to: Float, gap: Float): List<MarkLabelPlace> {
        val places = ArrayList<MarkLabelPlace>(labels.size)
        for (label in labels) {
            val end = if (label.early) from + (to - from) * EARLY_END else to
            val after = label.x + gap
            val before = label.x - gap - label.width
            fun crossed(left: Float) = labels.count {
                it !== label && it.x > left - gap && it.x < left + label.width + gap && it.x != label.x
            }
            val fitsAfter = after + label.width <= end
            val fitsBefore = before >= from
            val left =
                when {
                    fitsAfter && fitsBefore -> if (crossed(before) < crossed(after)) before else after
                    fitsAfter -> after
                    fitsBefore -> before
                    else -> after.coerceAtMost(to - label.width).coerceAtLeast(from)
                }
            val beside = places.indices.filter { labels[it].bottom == label.bottom }
            var row = 0
            while (
                beside.any { i ->
                    places[i].row == row && places[i].left < left + label.width + gap && left < places[i].left + labels[i].width + gap
                }
            ) {
                row++
            }
            places += MarkLabelPlace(left, row)
        }
        return places
    }
}
