package io.github.solcott.activitytracker.app.record

import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.test.CircuitReceiveTurbine
import com.slack.circuit.test.presenterTestOf
import io.github.solcott.activitytracker.data.activity.LengthsChange
import io.github.solcott.activitytracker.data.activity.SwimLengths
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.Length
import io.github.solcott.activitytracker.lexicon.app.SwimStroke
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest

/** The Lengths strip and its sheet (feed/length-editor), one test per scenario, over the strip's own state. */
class LengthsEditorTest {
    private data class Strip(val shown: LengthsField?, val changed: Boolean, val change: LengthsChange?) : CircuitUiState {
        val field: LengthsField
            get() = assertNotNull(shown)

        val sheet: LengthsSheet
            get() = assertNotNull(this.field.sheet)
    }

    /** Lengths of these times one after another, a negative one a rest. */
    private fun swim(vararg times: Int, stroke: String = SwimStroke.FREESTYLE): List<Length> {
        var start = 0
        return times.map { time ->
            val seconds = kotlin.math.abs(time)
            val length =
                if (time < 0) Length(start, elapsed = seconds, rest = true)
                else Length(start, elapsed = seconds, stroke = stroke, strokes = if (seconds > 50) 37 else 18)
            length.also { start += seconds }
        }
    }

    /** A swim of 62 lengths, the 14th with a missed turn and the 40th and 41st of an extra one. */
    private val miscounted =
        swim(
            *IntArray(62) {
                when (it) {
                    13 -> 62
                    39 -> 14
                    40 -> 17
                    else -> 31
                }
            },
        )

    private fun recorded(lengths: List<Length>, pool: Int? = 2_500) = SwimLengths(lengths, pool).let { StoredLengths(it, it) }

    private lateinit var scheduler: TestCoroutineScheduler
    private var last: Strip? = null

    private fun edit(
        stored: StoredLengths?,
        unreadable: Boolean = false,
        units: UnitSystem = UnitSystem.Metric,
        block: suspend CircuitReceiveTurbine<Strip>.() -> Unit,
    ) = runTest {
        scheduler = testScheduler
        last = null
        presenterTestOf({
            rememberLengthsEditor("swim", stored, unreadable, units).let { Strip(it.field, it.changed, it.change) }
        }) {
            block()
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** The strip once everything sent to it has settled: all of it runs on the test's own scheduler. */
    private fun CircuitReceiveTurbine<Strip>.settled(): Strip {
        scheduler.runCurrent()
        val next = runCatching { expectMostRecentItem() }.getOrNull() ?: last
        last = next
        return checkNotNull(next)
    }

    private fun CircuitReceiveTurbine<Strip>.after(vararg events: LengthsEvent): Strip =
        events.fold(settled()) { strip, event ->
            strip.field.eventSink(event)
            settled()
        }

    private fun CircuitReceiveTurbine<Strip>.pool(event: PoolEvent): Strip {
        settled().field.pool.eventSink(event)
        return settled()
    }

    private val PoolField.meters: Long?
        get() = pool?.meters(assertNotNull(count))

    private fun LengthsChange.times() = lengths.map { it.elapsed }

    @Test
    fun twoMiscountsAreToldAndPutRightInOneTapEach() =
        edit(recorded(miscounted)) {
            val strip = settled()
            assertEquals(62, strip.field.pool.count)
            assertEquals(1_550L, strip.field.pool.meters)
            assertEquals(listOf(14, 40), strip.field.toCheck.map { it.number })
            assertFalse(strip.changed)

            val split = after(strip.field.toCheck[0].event)
            assertEquals(63, split.field.pool.count)
            assertEquals(listOf(31 to 19, 31 to 18), assertNotNull(split.change).lengths.slice(13..14).map { it.elapsed to it.strokes })
            // Numbered anew, one further on.
            assertEquals(listOf(41), split.field.toCheck.map { it.number })

            val joined = after(split.field.toCheck[0].event)
            assertEquals(62, joined.field.pool.count)
            assertTrue(joined.field.toCheck.isEmpty())
            assertEquals(List(62) { 31 }, assertNotNull(joined.change).times())
            assertEquals(miscounted, joined.change.recorded)
        }

    @Test
    fun onlyTheFirstThreeMiscountsAreListed() =
        edit(recorded(swim(*IntArray(50) { if (it % 10 == 5) 62 else 31 }))) {
            assertEquals(5, settled().field.toCheck.size)
            assertEquals(LengthsField.MAX_CHECKS, settled().field.shownChecks.size)
        }

    @Test
    fun aFixPressedTwiceIsMadeOnce() =
        edit(recorded(miscounted)) {
            val fix = settled().field.toCheck[0].event
            assertEquals(63, after(fix, fix).field.pool.count)
        }

    @Test fun noStripWithoutLengths() = edit(null) { assertNull(settled().shown) }

    @Test
    fun unreadLengthsSaySoAndChangeNothing() =
        edit(null, unreadable = true) {
            assertTrue(settled().field.unreadable)
            assertNull(settled().change)
            assertFalse(settled().changed)
        }

    @Test
    fun cancelDropsWhatTheSheetChangedAndDoneKeepsIt() =
        edit(recorded(swim(30, 30, 30, 30))) {
            val removed = after(LengthsEvent.OpenSheet, LengthsEvent.Remove(1))
            assertEquals(listOf(1, null, 2, 3), removed.sheet.rows.map { it.number })
            assertEquals(3, removed.sheet.pool.count)
            // The strip behind is as it was until Done.
            assertEquals(4, removed.field.pool.count)

            val canceled = after(LengthsEvent.Cancel)
            assertNull(canceled.field.sheet)
            assertFalse(canceled.changed)

            val kept = after(LengthsEvent.OpenSheet, LengthsEvent.Remove(1), LengthsEvent.Confirm)
            assertNull(kept.field.sheet)
            assertEquals(3, kept.field.pool.count)
            assertTrue(kept.changed)
        }

    @Test
    fun aRemovedLengthIsPutBackAndTheLastOneStays() =
        edit(recorded(swim(30, 30))) {
            val removed = after(LengthsEvent.OpenSheet, LengthsEvent.Remove(0))
            assertTrue(removed.sheet.rows[0].removed)
            assertFalse(removed.sheet.rows[1].canRemove)
            assertFalse(after(LengthsEvent.PutBack(0), LengthsEvent.Confirm).changed)
        }

    @Test
    fun aRestIsOnlyReadAndStopsAJoin() =
        edit(recorded(swim(30, 30, -40, 30))) {
            val rows = after(LengthsEvent.OpenSheet).sheet.rows
            assertEquals(listOf(true, false, false, false), rows.map { it.canJoin })
            assertFalse(rows[2].opens)
            assertFalse(after(LengthsEvent.Toggle(2)).sheet.rows[2].opened)
            assertTrue(after(LengthsEvent.Toggle(1)).sheet.rows[1].opened)
        }

    @Test
    fun aRangeIsSelectedAndGivenAStroke() =
        edit(recorded(swim(*IntArray(20) { 30 }))) {
            val selected =
                after(
                    LengthsEvent.OpenSheet,
                    LengthsEvent.SelectSeveral(true),
                    LengthsEvent.Select(15),
                    LengthsEvent.Select(18, extend = true),
                )
            assertEquals(4, selected.sheet.selectedCount)
            assertEquals(SwimStroke.FREESTYLE, selected.sheet.strokes.single { it.selected }.stroke)

            val done = after(LengthsEvent.StrokePicked(SwimStroke.DRILL), LengthsEvent.Confirm)
            val strokes = assertNotNull(done.change).lengths.map { it.stroke }
            assertEquals((15..18).toList(), strokes.indices.filter { strokes[it] == SwimStroke.DRILL })
            assertEquals(20, done.field.pool.count)
        }

    @Test
    fun aRangeLeavesOutTheRestsInIt() =
        edit(recorded(swim(30, 30, -20, 30))) {
            val selected =
                after(
                    LengthsEvent.OpenSheet,
                    LengthsEvent.SelectSeveral(true),
                    LengthsEvent.Select(0),
                    LengthsEvent.Select(3, extend = true),
                )
            assertEquals(listOf(true, true, false, true), selected.sheet.rows.map { it.selected })
            assertEquals(0, after(LengthsEvent.SelectSeveral(false)).sheet.selectedCount)
        }

    @Test
    fun aStrokeTheAppDoesNotKnowIsOfferedAndKept() =
        edit(recorded(swim(30, 30, stroke = "sidestroke"))) {
            val strokes = after(LengthsEvent.OpenSheet, LengthsEvent.Toggle(0)).sheet.strokes
            assertEquals("sidestroke", strokes.first().stroke)
            assertTrue(strokes.first().selected)
            assertFalse(after(LengthsEvent.Confirm).changed)
        }

    @Test
    fun aYardsPoolAppliesToEveryLength() =
        edit(recorded(swim(*IntArray(40) { 30 }))) {
            val yards = pool(PoolEvent.PoolPicked(PoolKind.Yards25))
            assertEquals(914L, yards.field.pool.meters)
            assertEquals(2_286, assertNotNull(yards.change).pool)
            assertEquals(1_000L, yards.field.recorded?.meters)
            assertFalse(pool(PoolEvent.PoolPicked(PoolKind.Meters25)).changed)
        }

    @Test
    fun anotherPoolWaitsForAGoodLength() =
        edit(recorded(swim(30, 30))) {
            val other = pool(PoolEvent.PoolPicked(PoolKind.Other))
            other.field.pool.other.text.setTextAndPlaceCursorAtEnd("")
            assertNotNull(settled().field.blocked)
            assertTrue(settled().changed)
            assertNull(settled().change)
            other.field.pool.other.text.setTextAndPlaceCursorAtEnd("33.3")
            assertNull(settled().field.blocked)
            assertEquals(3_330, assertNotNull(settled().change).pool)
        }

    @Test
    fun restorePutsBackWhatWasRecordedAfterAnEarlierSave() {
        val recorded = SwimLengths(swim(30, 30, 60), 2_500)
        val shown = SwimLengths(swim(30, 30, 30, 30), 3_333)
        edit(StoredLengths(shown, recorded)) {
            assertEquals(3, settled().field.recorded?.count)
            assertFalse(settled().changed)
            val restored = after(LengthsEvent.Restore)
            assertNull(restored.field.recorded)
            assertEquals(LengthsChange(recorded.lengths, 2_500, recorded.lengths), restored.change)
        }
    }

    @Test
    fun fourHundredLengthsAreAllListed() =
        edit(recorded(swim(*IntArray(400) { 30 }))) {
            assertEquals(400, after(LengthsEvent.OpenSheet).sheet.rows.size)
            assertEquals(403, after(LengthsEvent.Split(200, 4)).sheet.rows.size)
        }
}
