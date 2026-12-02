package io.github.solcott.activitytracker.data.chart

import androidx.compose.runtime.Immutable

/** A stretch of a chart's width in pixels, from [from] to [to]: a band where its line breaks. */
@Immutable data class PixelSpan(val from: Float, val to: Float)

/**
 * One label over a chart's break bands: over band [first] alone when [last] is the same (its own label), else over the cluster of bands
 * [first] to [last], centred at [centre] and [width] wide, in pixels.
 */
@Immutable
data class ChartBreakLabel(val first: Int, val last: Int, val centre: Float, val width: Float) {
    /** How many bands it labels. */
    val count: Int
        get() = last - first + 1

    val left: Float
        get() = centre - width / 2

    val right: Float
        get() = centre + width / 2
}

/**
 * Where the labels over a chart's break bands go (a pause, a heart rate dropout), so no two overprint: the rule the shared chart and the
 * native iOS chart both lay their bands out by.
 */
object ChartBreakLabels {
    /**
     * The labels for bands at [bandsPx] (in order along the chart), each band's own label [labelWidths] wide. A band keeps its own label,
     * centred over it, when the label fits inside the band and sits at least [gapPx] from the label before it. Otherwise neighbours form a
     * cluster with one label centred over its bands, [clusterWidth] wide, which joins the cluster before it in turn when it comes within
     * [gapPx] of that one's label. A band whose label is wider than it still keeps the label when it reaches no neighbouring band or label:
     * an isolated short pause is labelled on its own. Every band is still drawn on its own; only the labels group.
     */
    fun place(
        labelWidths: List<Float>,
        bandsPx: List<PixelSpan>,
        gapPx: Float,
        clusterWidth: (first: Int, last: Int) -> Float,
    ): List<ChartBreakLabel> {
        require(labelWidths.size == bandsPx.size) { "one label width per band" }
        fun over(first: Int, last: Int): ChartBreakLabel {
            val centre = (bandsPx[first].from + bandsPx[last].to) / 2
            val width = if (first == last) labelWidths[first] else clusterWidth(first, last)
            return ChartBreakLabel(first, last, centre, width)
        }
        // Whether [label] stands apart from [previous]: clear of its label, neither label reaching over the other's bands unless it fits.
        fun apart(previous: ChartBreakLabel, label: ChartBreakLabel): Boolean {
            val fits = label.width <= bandsPx[label.last].to - bandsPx[label.first].from
            return label.left - previous.right >= gapPx &&
                previous.right <= bandsPx[label.first].from &&
                (fits || label.left >= bandsPx[previous.last].to)
        }
        val labels = ArrayList<ChartBreakLabel>(bandsPx.size)
        for (i in bandsPx.indices) {
            val own = over(i, i)
            val previous = labels.lastOrNull()
            if (previous == null || apart(previous, own)) {
                labels += own
                continue
            }
            labels[labels.lastIndex] = over(previous.first, i)
            // A wider cluster may now come too close to the one before it.
            while (labels.size >= 2 && !apart(labels[labels.lastIndex - 1], labels.last())) {
                val last = labels.removeAt(labels.lastIndex)
                labels[labels.lastIndex] = over(labels.last().first, last.last)
            }
        }
        return labels
    }

    /** [place], each cluster's label as wide as its widest band's label: for a UI that measures text only once it lays it out. */
    fun place(labelWidths: List<Float>, bandsPx: List<PixelSpan>, gapPx: Float): List<ChartBreakLabel> =
        place(labelWidths, bandsPx, gapPx) { first, last -> (first..last).maxOf { labelWidths[it] } }
}
