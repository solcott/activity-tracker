package io.github.solcott.activitytracker.app.chart

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.Pyramid
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * One bar of a [PyramidChart]: its [grade] label (or "Easier"), its route [count], its width as a share of the widest bar ([fraction], 0 to
 * 1), and what it reads as. [grade] is the grade a tap lists, null for the folded Easier bar.
 */
@Immutable
data class PyramidBar(val label: AppText, val count: Int, val fraction: Double, val grade: String?) {
    /** The count after the bar ("11"). */
    val countText: AppText
        get() = AppText.whole(count)

    /** "5.11c: 5", for a screen reader. */
    val spoken: AppText
        get() = AppText.named("pyramid_bar_spoken", label, countText)
}

/**
 * An athlete's sends as a pyramid (climbing/route-ticks): centred bars, hardest on top, at most [MAX_BARS], the easier rest folded into one
 * "Easier" bar, read as one sentence, [description]. Both UIs only lay it out, in the chart violet alone.
 */
@Immutable
data class PyramidChart(val bars: ImmutableList<PyramidBar>, val description: AppText) {
    /** [description], for Swift: Swift export leaves out a member named `description`. */
    val spoken: AppText
        get() = description

    val barCount: Int
        get() = bars.size

    fun barAt(index: Int): PyramidBar = bars[index]

    companion object {
        /** The most bars a pyramid draws, the last folding the easier grades. */
        const val MAX_BARS = 8

        /**
         * [pyramid]'s grades as bars, hardest first; past [MAX_BARS] grades, the [MAX_BARS] − 1 hardest and one "Easier" bar holding the
         * rest. Grades with no route are left out.
         */
        fun of(pyramid: Pyramid): PyramidChart {
            val grades = pyramid.grades.filter { it.routes.isNotEmpty() }.sortedByDescending { it.index }
            val graded = grades.map { Shown(AppText.written(it.grade), it.routes.size, it.grade) }
            val shown =
                if (graded.size <= MAX_BARS) {
                    graded
                } else {
                    graded.take(MAX_BARS - 1) + Shown(AppText.named("pyramid_easier"), graded.drop(MAX_BARS - 1).sumOf { it.count }, null)
                }
            val widest = shown.maxOfOrNull { it.count }?.takeIf { it > 0 } ?: 1
            val bars = shown.map { PyramidBar(it.label, it.count, it.count.toDouble() / widest, it.grade) }
            return PyramidChart(bars.toImmutableList(), describe(pyramid, graded))
        }

        private fun describe(pyramid: Pyramid, grades: List<Shown>): AppText {
            val most = grades.maxByOrNull { it.count }?.grade ?: return AppText.named("pyramid_none")
            return AppText.Plural(
                "pyramid_description",
                pyramid.sends,
                persistentListOf(
                    AppText.whole(pyramid.sends),
                    AppText.written(pyramid.hardest ?: grades.first().grade ?: most),
                    AppText.written(most),
                ),
            )
        }
    }
}

/** A bar before its width: its label, its route count and the grade a tap lists (null for Easier). */
private data class Shown(val label: AppText, val count: Int, val grade: String?)
