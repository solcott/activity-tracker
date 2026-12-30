package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.Length

/** Whether this is a length that was swum, not a rest at the wall. */
val Length.isSwum: Boolean
    get() = rest != true

/**
 * What an athlete can do to one of a recorded swim's lengths (feed/length-editor), each over the whole list by position and giving a new
 * list. The watch measured how long everything took, so no change moves a time that isn't its own: a split or a join covers the same
 * seconds, and a removed length is a rest of its own time.
 */
@Suppress("TooManyFunctions") // One per edit, and one asking whether it can be made.
object LengthEdits {
    /** The most lengths one can be split into at once. */
    const val MAX_PARTS = 4

    /** The most lengths a swim holds, rests included: as many as the AppView serves. */
    const val MAX_LENGTHS = 2_000

    /** Into how many the length at [index] can be split: none for a rest, no part under a second, and no more than fit. */
    fun splits(lengths: List<Length>, index: Int): List<Int> {
        val length = lengths.getOrNull(index)?.takeIf { it.isSwum } ?: return emptyList()
        return (2..MAX_PARTS).filter { it <= length.elapsed && lengths.size + it - 1 <= MAX_LENGTHS }
    }

    /** The length at [index] as [parts] lengths, its time and strokes shared evenly, the earlier ones taking what is left over. */
    fun split(lengths: List<Length>, index: Int, parts: Int): List<Length> {
        if (parts !in splits(lengths, index)) return lengths
        val length = lengths[index]
        val times = shared(length.elapsed, parts)
        val strokes = length.strokes?.let { shared(it, parts) }
        var start = length.start
        return lengths.replacing(index..index) {
            times.mapIndexed { i, seconds ->
                length.copy(start = start, elapsed = seconds, strokes = strokes?.get(i)).also { start += seconds }
            }
        }
    }

    /** Whether the length at [index] can be joined with the next: both swum, with no rest between. */
    fun canJoin(lengths: List<Length>, index: Int): Boolean =
        lengths.getOrNull(index)?.isSwum == true && lengths.getOrNull(index + 1)?.isSwum == true

    /** The length at [index] and the next as one: their times and strokes added, with the longer one's stroke. */
    fun join(lengths: List<Length>, index: Int): List<Length> {
        if (!canJoin(lengths, index)) return lengths
        val first = lengths[index]
        val second = lengths[index + 1]
        val longer = if (second.elapsed > first.elapsed) second else first
        val strokes = listOfNotNull(first.strokes, second.strokes)
        val joined =
            first.copy(
                elapsed = first.elapsed + second.elapsed,
                stroke = longer.stroke,
                strokes = if (strokes.isEmpty()) null else strokes.sum(),
            )
        return lengths.replacing(index..index + 1) { listOf(joined) }
    }

    /** Whether the length at [index] can be removed: any that was swum but the last one left. */
    fun canRemove(lengths: List<Length>, index: Int): Boolean = lengths.getOrNull(index)?.isSwum == true && lengths.count { it.isSwum } > 1

    /** The length at [index] as a rest of the same time. */
    fun remove(lengths: List<Length>, index: Int): List<Length> {
        if (!canRemove(lengths, index)) return lengths
        return lengths.replacing(index..index) { (length) -> listOf(length.copy(stroke = null, strokes = null, rest = true)) }
    }

    /** Whether the rest at [index] was a length in [recorded], so it can be put back. */
    fun isRemoved(lengths: List<Length>, index: Int, recorded: List<Length>): Boolean {
        val rest = lengths.getOrNull(index)?.takeIf { !it.isSwum } ?: return false
        return recorded.none { !it.isSwum && it.start == rest.start && it.elapsed == rest.elapsed }
    }

    /**
     * The removed length at [index] as [recorded]: the lengths recorded in its time, or, for part of a split one, that part of it with its
     * share of the strokes.
     */
    fun putBack(lengths: List<Length>, index: Int, recorded: List<Length>): List<Length> {
        if (!isRemoved(lengths, index, recorded)) return lengths
        val rest = lengths[index]
        val swum = recorded.filter { it.isSwum }
        val within = swum.filter { it.start >= rest.start && it.start + it.elapsed <= rest.start + rest.elapsed }
        val back = within.ifEmpty {
            val whole = swum.lastOrNull { it.start <= rest.start } ?: swum.first()
            val strokes = whole.strokes?.let { shareOf(it, rest.elapsed, whole.elapsed) }
            listOf(whole.copy(start = rest.start, elapsed = rest.elapsed, strokes = strokes))
        }
        return lengths.replacing(index..index) { back }
    }

    /** The lengths at [indices] as [stroke]; a rest among them stays one. */
    fun withStroke(lengths: List<Length>, indices: Set<Int>, stroke: String): List<Length> = lengths.mapIndexed { i, length ->
        if (i in indices && length.isSwum) length.copy(stroke = stroke) else length
    }

    private fun shared(total: Int, parts: Int): List<Int> = List(parts) { i -> total / parts + if (i < total % parts) 1 else 0 }

    private fun shareOf(strokes: Int, seconds: Int, of: Int): Int =
        if (of <= 0) strokes else ((strokes.toLong() * seconds + of / 2) / of).toInt()

    private fun List<Length>.replacing(range: IntRange, with: (List<Length>) -> List<Length>): List<Length> =
        take(range.first) + with(slice(range)) + drop(range.last + 1)
}
