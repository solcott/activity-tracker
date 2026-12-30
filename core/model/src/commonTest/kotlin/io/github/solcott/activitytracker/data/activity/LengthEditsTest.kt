package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.Length
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LengthEditsTest {
    private fun swum(start: Int, elapsed: Int, strokes: Int? = 18, stroke: String? = "freestyle") =
        Length(start = start, elapsed = elapsed, stroke = stroke, strokes = strokes)

    private fun rest(start: Int, elapsed: Int) = Length(start = start, elapsed = elapsed, rest = true)

    @Test
    fun oddSecondsAndStrokesGoToTheEarlierParts() {
        val parts = LengthEdits.split(listOf(swum(10, 63, 37)), 0, 2)
        assertEquals(listOf(swum(10, 32, 19), swum(42, 31, 18)), parts)
        assertEquals(listOf(21, 21, 21), LengthEdits.split(listOf(swum(0, 63, 37)), 0, 3).map { it.elapsed })
        assertEquals(listOf(13, 12, 12), LengthEdits.split(listOf(swum(0, 63, 37)), 0, 3).map { it.strokes })
        assertEquals(listOf(null, null), LengthEdits.split(listOf(swum(0, 40, null)), 0, 2).map { it.strokes })
    }

    @Test
    fun noPartIsShorterThanASecond() {
        assertEquals(emptyList(), LengthEdits.splits(listOf(swum(0, 1)), 0))
        assertEquals(listOf(2, 3), LengthEdits.splits(listOf(swum(0, 3)), 0))
        assertEquals(listOf(2, 3, 4), LengthEdits.splits(listOf(swum(0, 30)), 0))
        assertEquals(emptyList(), LengthEdits.splits(listOf(rest(0, 30)), 0))
        val one = listOf(swum(0, 1))
        assertEquals(one, LengthEdits.split(one, 0, 2))
    }

    @Test
    fun aJoinAddsBothAndTakesTheLongerOnesStroke() {
        val lengths = listOf(swum(0, 14, 8, "drill"), swum(14, 17, 10), rest(31, 20), swum(51, 30))
        assertEquals(listOf(swum(0, 31, 18), rest(31, 20), swum(51, 30)), LengthEdits.join(lengths, 0))
        assertFalse(LengthEdits.canJoin(lengths, 1), "a rest is between")
        assertFalse(LengthEdits.canJoin(lengths, 3), "it is the last")
        assertEquals(lengths, LengthEdits.join(lengths, 1))
        assertEquals(null, LengthEdits.join(listOf(swum(0, 14, null), swum(14, 17, null)), 0).single().strokes)
        assertEquals(8, LengthEdits.join(listOf(swum(0, 14, 8), swum(14, 17, null)), 0).single().strokes)
    }

    @Test
    fun aSplitAfterAJoinCoversTheSameTime() {
        val joined = LengthEdits.join(listOf(swum(0, 14, 8), swum(14, 17, 10)), 0)
        assertEquals(listOf(swum(0, 16, 9), swum(16, 15, 9)), LengthEdits.split(joined, 0, 2))
    }

    @Test
    fun aRemovedLengthIsARestAndComesBackAsRecorded() {
        val recorded = listOf(swum(0, 30, 17), rest(30, 10), swum(40, 45, 20, "drill"))
        val removed = LengthEdits.remove(recorded, 2)
        assertEquals(rest(40, 45), removed[2])
        assertTrue(LengthEdits.isRemoved(removed, 2, recorded))
        assertFalse(LengthEdits.isRemoved(removed, 1, recorded), "the watch recorded that rest")
        assertEquals(recorded, LengthEdits.putBack(removed, 2, recorded))
        assertEquals(removed, LengthEdits.putBack(removed, 1, recorded))
        assertFalse(LengthEdits.canRemove(removed, 0), "at least one stays")
        assertEquals(removed, LengthEdits.remove(removed, 0))
    }

    @Test
    fun joinedAndSplitLengthsComeBackToo() {
        val recorded = listOf(swum(0, 14, 8), swum(14, 17, 10), swum(31, 60, 36))
        val joined = LengthEdits.remove(LengthEdits.join(recorded, 0), 0)
        assertEquals(recorded, LengthEdits.putBack(joined, 0, recorded))
        val half = LengthEdits.remove(LengthEdits.split(recorded, 2, 2), 3)
        assertEquals(LengthEdits.split(recorded, 2, 2), LengthEdits.putBack(half, 3, recorded))
    }

    @Test
    fun aStrokeChangesOnlyTheLengthsChosen() {
        val lengths = listOf(swum(0, 30), swum(30, 30, stroke = "sculling"), rest(60, 10), swum(70, 30))
        val changed = LengthEdits.withStroke(lengths, setOf(0, 2), "drill")
        assertEquals(listOf("drill", "sculling", null, "freestyle"), changed.map { it.stroke })
        assertEquals(lengths, LengthEdits.withStroke(changed, setOf(0), "freestyle"))
    }
}
