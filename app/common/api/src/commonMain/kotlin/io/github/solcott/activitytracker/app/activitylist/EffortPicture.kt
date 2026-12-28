package io.github.solcott.activitytracker.app.activitylist

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.chart.LineChart
import io.github.solcott.activitytracker.app.text.AppText
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * The one picture drawn from an activity's own data (feed/effort-pictures), chosen and measured once for the shared and the native UI: its
 * [kind] (a `CardPreview` token), its [title] and the parts of its caption, and exactly one of [chart], [sets], [bars] and [routes].
 */
@Immutable
@Suppress("LongParameterList") // One of the last four is set, whichever the kind draws.
class EffortPicture
internal constructor(
    val kind: String,
    val title: AppText,
    val captions: ImmutableList<AppText>,
    val chart: LineChart? = null,
    val sets: SetsPicture? = null,
    val bars: BarsPicture? = null,
    val routes: RoutesPicture? = null,
) {
    /** What its header says beside the title: "8 sets · 4,120 kg". */
    val caption: AppText?
        get() = AppText.dotted(captions)

    /** The whole picture as a screen reader says it: "Sets, 8 sets, 4,120 kg". */
    val spoken: AppText
        get() = AppText.joined(listOf(title) + captions) ?: title

    /** Its bars where it takes a mosaic's small tile: the sets' own, one per set, since their names don't fit there. */
    val tileBars: BarsPicture?
        get() = bars ?: sets?.tile
}

/** One set in a row: as long as [length] (0 to 1) of the session's longest, [outlined] for one with no weight among weighted sets. */
@Immutable data class SetBlock(val length: Double, val outlined: Boolean = false)

/** One exercise: its [name], its sets' [blocks] and what they came to, "3 × 10 · 90 kg". */
@Immutable data class ExerciseRow(val name: AppText, val blocks: ImmutableList<SetBlock>, val summary: AppText)

/** A workout by exercise: its first [rows], [more] when it has others ("and 2 more"), and [tile], one bar per set, for a small tile. */
@Immutable
data class SetsPicture(val rows: ImmutableList<ExerciseRow>, val more: AppText?, val tile: BarsPicture) {
    /** How far apart the blocks stand in every row, where they have [width]: closer in a session with many sets of one exercise. */
    fun blockGap(width: Double): Double = minOf(MAX_BLOCK_GAP, width / GAP_SHARE / (rows.maxOfOrNull { it.blocks.size } ?: 1))

    /**
     * How long a full block is in every row, where the blocks have [width]: the same scale throughout, so the row with the most sets still
     * fits, and at most [MAX_BLOCK].
     */
    fun blockUnit(width: Double): Double {
        val gap = blockGap(width)
        return rows
            .minOfOrNull { row -> (width - gap * (row.blocks.size - 1)) / row.blocks.sumOf { it.length }.coerceAtLeast(MIN_LENGTH) }
            ?.coerceIn(0.0, MAX_BLOCK) ?: MAX_BLOCK
    }

    /** The blocks' column where the rows are [width] wide: a phone's card, or one as wide as a Medium window's. */
    fun blocksWidth(width: Double): Double = if (width >= WIDE_ROWS) WIDE_BLOCKS else NARROW_BLOCKS

    /** The room between two columns. */
    val columnGap: Double
        get() = COLUMN_GAP

    /**
     * The names' and the summaries' columns in rows [width] wide, either side of blocks [blocks] wide with [gap] around them, when the
     * longest name is [names] wide and the longest summary [summaries], all in one unit. A summary that would squeeze the names wraps in
     * [MAX_SUMMARY_PERCENT] of the width instead, and the names wrap where the rest leaves them less.
     */
    fun columns(width: Double, blocks: Double, gap: Double, names: Double, summaries: Double): ExerciseColumnWidths {
        val ends = minOf(summaries, width * MAX_SUMMARY_PERCENT / PERCENT)
        return ExerciseColumnWidths(names = minOf(names, width - blocks - ends - gap * 2).coerceAtLeast(0.0), summaries = ends)
    }

    private companion object {
        const val WIDE_ROWS = 448.0
        const val WIDE_BLOCKS = 240.0
        const val NARROW_BLOCKS = 104.0
        const val COLUMN_GAP = 12.0
        const val MAX_SUMMARY_PERCENT = 40
        const val PERCENT = 100
        const val MAX_BLOCK = 36.0
        const val MAX_BLOCK_GAP = 4.0
        const val GAP_SHARE = 3
        const val MIN_LENGTH = 0.1
    }
}

/** How wide a workout's exercise [names] and [summaries] are ([SetsPicture.columns]). */
@Immutable data class ExerciseColumnWidths(val names: Double, val summaries: Double)

/** One bar, as tall as [height] (0 to 1) of the picture; [gapBefore] where a rest or another exercise parts it from the last. */
@Immutable data class PictureBar(val height: Double, val gapBefore: Boolean = false, val outlined: Boolean = false)

/** A swim's lengths, a ski day's runs or, in a small tile, a workout's sets, in order. */
@Immutable
data class BarsPicture(val bars: ImmutableList<PictureBar>) {
    /** Where each bar goes across [width]: evenly, with [gap] more wherever one stands apart, and gaps never past a third of the width. */
    fun place(width: Double, gap: Double): List<BarSpan> {
        val gaps = bars.count { it.gapBefore }
        val each = if (gaps == 0) 0.0 else minOf(gap, width / MAX_GAP_SHARE / gaps)
        val unit = (width - each * gaps) / bars.size.coerceAtLeast(1)
        // Fine bars stand a little apart while there's room for the space.
        val space = if (unit > MIN_SPACED) SPACE else 0.0
        var x = 0.0
        return bars.map { bar ->
            if (bar.gapBefore) x += each
            BarSpan(x + space / 2, (unit - space).coerceAtLeast(0.0)).also { x += unit }
        }
    }

    private companion object {
        const val MAX_GAP_SHARE = 3
        const val MIN_SPACED = 5.0
        const val SPACE = 1.5
    }
}

/** A bar's place across its picture. */
@Immutable data class BarSpan(val x: Double, val width: Double)

/**
 * A climbed route: a line from the ground up to a mark at [height] (0 to 1), solid and filled when [sent], dashed and hollow when not, with
 * its grade in [label] when it carries one.
 */
@Immutable data class RouteLine(val height: Double, val sent: Boolean, val label: AppText? = null)

/** A climb's routes, left to right as climbed. */
@Immutable data class RoutesPicture(val lines: ImmutableList<RouteLine>)

internal fun barsPicture(bars: List<PictureBar>) = BarsPicture(bars.toImmutableList())
