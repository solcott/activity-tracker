package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.Length

/** A place in a swim that looks miscounted: the length at [index], and what would put it right ([fix]). */
data class LengthMiscount(val index: Int, val fix: Fix) {
    /** Split it, for a missed turn, or join it with the next, for an extra one. */
    enum class Fix(val parts: Int) {
        SplitIn2(parts = 2),
        SplitIn3(parts = 3),
        Join(parts = 1),
    }

    /** [lengths], the ones it was found in, put right. */
    fun fixed(lengths: List<Length>): List<Length> =
        if (fix == Fix.Join) LengthEdits.join(lengths, index) else LengthEdits.split(lengths, index, fix.parts)
}

/**
 * Finds where a watch likely miscounted a pool swim's turns (feed/length-editor), by comparing each length with the ones of its stroke swum
 * around it. It only points them out: a sprint or a drill can look the same, so nothing is changed unasked.
 */
object LengthMiscounts {
    /** How many lengths on each side a length is compared with, and the fewest that say anything. */
    private const val EACH_SIDE = 3
    private const val FEWEST = 3

    // How many times its neighbors' time a length takes when one turn, or two, were missed.
    private val TWICE = 1.7..2.4
    private val THRICE = 2.6..3.4
    private val FIXES = listOf(LengthMiscount.Fix.SplitIn2 to TWICE, LengthMiscount.Fix.SplitIn3 to THRICE)

    /** A missed turn has the strokes of both lengths; a slow length has about one's. */
    private const val STROKES = 1.5

    /** Each part of a length cut by an extra turn is shorter than this share of one, and the two together about one. */
    private const val PART = 0.7
    private val WHOLE = 0.8..1.25

    /** Every likely miscount in [lengths], in order; no length is in two. */
    fun of(lengths: List<Length>): List<LengthMiscount> {
        val joins = extraTurns(lengths)
        // The halves an extra turn left say nothing of how long a length takes, so a good one beside them isn't called long.
        val halves = joins.flatMapTo(mutableSetOf()) { listOf(it, it + 1) }
        val splits =
            lengths.indices.filter { it !in halves }.mapNotNull { i -> missedTurn(lengths, i, halves)?.let { LengthMiscount(i, it) } }
        return (splits + joins.map { LengthMiscount(it, LengthMiscount.Fix.Join) }).sortedBy { it.index }
    }

    private fun extraTurns(lengths: List<Length>): List<Int> =
        lengths.indices.fold(emptyList()) { found, i -> if (i - 1 !in found && extraTurn(lengths, i)) found + i else found }

    private fun missedTurn(lengths: List<Length>, index: Int, halves: Set<Int>): LengthMiscount.Fix? {
        val length = lengths[index].takeIf { it.isSwum } ?: return null
        val around = around(lengths, index..index, length.stroke, halves)
        return FIXES.firstOrNull { (fix, times) ->
                fix.parts <= length.elapsed && around.isNotEmpty() && around.all { length.isLonger(times, it) }
            }
            ?.first
    }

    /** Whether this took [times] what the lengths [around] it did, with strokes to match where both have them. */
    private fun Length.isLonger(times: ClosedFloatingPointRange<Double>, around: List<Length>): Boolean {
        val counts = around.mapNotNull { it.strokes }.filter { it > 0 }
        val own = strokes?.takeIf { it > 0 && counts.isNotEmpty() }
        return elapsed / median(around.map { it.elapsed }) in times && (own == null || own >= STROKES * median(counts))
    }

    private fun extraTurn(lengths: List<Length>, index: Int): Boolean {
        if (!LengthEdits.canJoin(lengths, index)) return false
        val pair = lengths.slice(index..index + 1)
        val around = around(lengths, index..index + 1, pair.maxBy { it.elapsed }.stroke)
        return around.isNotEmpty() &&
            around.all { near ->
                val usual = median(near.map { it.elapsed })
                pair.all { it.elapsed < PART * usual } && pair.sumOf { it.elapsed } / usual in WHOLE
            }
    }

    /**
     * What the lengths [at] are compared with, all of which must agree: up to [EACH_SIDE] of [stroke] on each side without crossing a rest,
     * since the next set may be swum at another pace. When those are fewer than [FEWEST], the sets beyond are asked too, and any there are
     * within this one still have their say. None when there are too few even so, or they took no time.
     */
    private fun around(lengths: List<Length>, at: IntRange, stroke: String?, without: Set<Int> = emptySet()): List<List<Length>> {
        val before = (at.first - 1 downTo 0).filter { it !in without }.map(lengths::get)
        val after = (at.last + 1..lengths.lastIndex).filter { it !in without }.map(lengths::get)
        fun near(side: List<Length>) = side.filter { it.isSwum && it.stroke == stroke }.take(EACH_SIDE)
        val inSet = near(before.takeWhile { it.isSwum }) + near(after.takeWhile { it.isSwum })
        val beyond = near(before) + near(after)
        val asked =
            when {
                inSet.size >= FEWEST -> listOf(inSet)
                beyond.size >= FEWEST -> listOf(beyond, inSet).filter { it.isNotEmpty() }
                else -> emptyList()
            }
        return asked.takeIf { all -> all.all { median(it.map(Length::elapsed)) > 0 } }.orEmpty()
    }

    private fun median(values: List<Int>): Double {
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle].toDouble() else (sorted[middle - 1] + sorted[middle]) / 2.0
    }
}
