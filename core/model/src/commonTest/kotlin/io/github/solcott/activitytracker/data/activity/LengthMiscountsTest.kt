package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.Length
import io.github.solcott.activitytracker.lexicon.app.SwimStroke
import kotlin.test.Test
import kotlin.test.assertEquals

class LengthMiscountsTest {
    /** Lengths one after the other of these seconds, "r" before a rest's, with [strokes] by position over 18. */
    private fun swim(vararg seconds: Any, strokes: Map<Int, Int?> = emptyMap(), stroke: Map<Int, String> = emptyMap()): List<Length> {
        var start = 0
        return seconds.mapIndexed { i, value ->
            val rest = value is String
            val elapsed = if (value is String) value.drop(1).toInt() else value as Int
            val count = if (i in strokes) strokes[i] else 18
            Length(
                    start,
                    elapsed = elapsed,
                    stroke = if (rest) null else stroke[i] ?: "freestyle",
                    strokes = if (rest) null else count,
                    rest = true.takeIf { rest },
                )
                .also { start += elapsed }
        }
    }

    private fun found(lengths: List<Length>) = LengthMiscounts.of(lengths).map { it.index to it.fix }

    @Test
    fun aMissedTurnIsSplit() {
        val lengths = swim(31, 30, 31, 62, 32, 31, 30, strokes = mapOf(3 to 37))
        val miscount = LengthMiscounts.of(lengths).single()
        assertEquals(LengthMiscount(3, LengthMiscount.Fix.SplitIn2), miscount)
        val fixed = miscount.fixed(lengths)
        assertEquals(listOf(31 to 19, 31 to 18), fixed.slice(3..4).map { it.elapsed to it.strokes })
        assertEquals(emptyList(), found(fixed))
    }

    @Test
    fun twoMissedTurnsAreSplitInThree() =
        assertEquals(listOf(2 to LengthMiscount.Fix.SplitIn3), found(swim(30, 30, 92, 30, 30, strokes = mapOf(2 to 54))))

    @Test
    fun anExtraTurnIsJoined() {
        val lengths = swim(31, 30, 31, 14, 17, 31, 32, strokes = mapOf(3 to 8, 4 to 10))
        val miscount = LengthMiscounts.of(lengths).single()
        assertEquals(LengthMiscount(3, LengthMiscount.Fix.Join), miscount)
        assertEquals(31, miscount.fixed(lengths)[3].elapsed)
        assertEquals(emptyList(), found(swim(31, 30, 31, 14, "r5", 17, 31, 32)), "a rest is between")
    }

    @Test fun aSlowLengthIsNot() = assertEquals(emptyList(), found(swim(31, 30, 31, 62, 32, 31, 30)))

    @Test
    fun strokesAreAskedOnlyWhereBothHaveThem() {
        val without = (0..6).associateWith { null }
        assertEquals(listOf(3 to LengthMiscount.Fix.SplitIn2), found(swim(31, 30, 31, 62, 32, 31, 30, strokes = without)))
        assertEquals(listOf(3 to LengthMiscount.Fix.SplitIn2), found(swim(31, 30, 31, 62, 32, 31, 30, strokes = mapOf(3 to null))))
    }

    @Test
    fun tooFewToCompare() {
        assertEquals(emptyList(), found(swim(30, 60, strokes = mapOf(1 to 36))))
        assertEquals(emptyList(), found(swim(30, 60, 30, strokes = mapOf(1 to 36))))
        assertEquals(listOf(1), found(swim(30, 60, 30, 30, strokes = mapOf(1 to 36))).map { it.first })
        assertEquals(emptyList(), found(swim(0, 0, 0, 0)))
        assertEquals(emptyList(), found(emptyList()))
    }

    @Test
    fun theBounds() {
        // Neighbors of 100 s make each second a hundredth of the median.
        fun one(seconds: Int) = found(swim(100, 100, 100, seconds, 100, 100, 100, strokes = mapOf(3 to 60))).map { it.second }
        assertEquals(emptyList(), one(169))
        assertEquals(listOf(LengthMiscount.Fix.SplitIn2), one(170))
        assertEquals(listOf(LengthMiscount.Fix.SplitIn2), one(240))
        assertEquals(emptyList(), one(241))
        assertEquals(emptyList(), one(259))
        assertEquals(listOf(LengthMiscount.Fix.SplitIn3), one(260))
        assertEquals(listOf(LengthMiscount.Fix.SplitIn3), one(340))
        assertEquals(emptyList(), one(341))

        fun strokes(count: Int) = found(swim(100, 100, 100, 200, 100, 100, 100, strokes = mapOf(3 to count))).size
        assertEquals(listOf(0, 1), listOf(strokes(26), strokes(27)))

        fun two(first: Int, second: Int) = found(swim(100, 100, 100, first, second, 100, 100, 100)).size
        assertEquals(listOf(1, 0), listOf(two(69, 40), two(70, 40)))
        assertEquals(listOf(0, 1), listOf(two(40, 39), two(40, 40)))
        assertEquals(listOf(1, 1), listOf(two(62, 62), two(63, 62)))
        assertEquals(0, two(65, 65))
    }

    @Test
    fun aLengthIsComparedWithItsOwnStroke() {
        val breast = (3..5).associateWith { "breaststroke" }
        assertEquals(emptyList(), found(swim(25, 25, 25, 50, 51, 50, 25, 25, 25, stroke = breast)))
        // A medley's four lengths of a stroke are each found past the others.
        val strokes = listOf("butterfly", "backstroke", "breaststroke", "freestyle")
        val medley = (0..15).associateWith { strokes[it % 4] }
        val seconds = List(16) { i -> if (i == 6) 90 else listOf(35, 40, 45, 32)[i % 4] }
        assertEquals(
            listOf(6 to LengthMiscount.Fix.SplitIn2),
            found(swim(*seconds.toTypedArray(), strokes = mapOf(6 to 36), stroke = medley)),
        )
    }

    @Test
    fun aSetIsComparedWithItselfWhileItIsLongEnough() {
        // Easy lengths after a hard set look long only beside it.
        assertEquals(emptyList(), found(swim(25, 25, 25, 25, "r60", 45, 46, 45, 46, strokes = (5..8).associateWith { 30 })))
        // A warm-down that slows bit by bit is no miscount.
        assertEquals(emptyList(), found(swim(30, 31, 33, 35, 38, 41, 45, 50, strokes = (4..7).associateWith { 30 })))
        // Two lengths a rep say nothing by themselves, so the next reps are asked too.
        assertEquals(listOf(3), found(swim(30, 30, "r20", 60, "r20", 30, 30, strokes = mapOf(3 to 36))).map { it.first })
    }

    /** The pool swim the activity file fixtures export (`FitExportFixtures.poolSwim`): counted right, so nothing is pointed out. */
    @Test
    fun aCorrectSwimOfTwoSetsHasNone() {
        val freestyle = List(20) { Length(it * 30, elapsed = 30, stroke = SwimStroke.FREESTYLE, strokes = 15) }
        val breaststroke = List(19) { Length(620 + it * 35, elapsed = 35, stroke = SwimStroke.BREASTSTROKE, strokes = 12) }
        assertEquals(emptyList(), found(freestyle + Length(600, elapsed = 20, rest = true) + breaststroke))
    }
}
