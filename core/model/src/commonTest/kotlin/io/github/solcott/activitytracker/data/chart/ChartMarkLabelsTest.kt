package io.github.solcott.activitytracker.data.chart

import kotlin.test.Test
import kotlin.test.assertEquals

/** Where a chart's marked moments say what they are (feed/activity-page-layout). */
class ChartMarkLabelsTest {
    private fun place(vararg labels: MarkLabel) = ChartMarkLabels.place(labels.toList(), from = 0f, to = 300f, gap = 4f)

    @Test
    fun aLabelStandsAfterItsLineOrBeforeItAtTheEnd() {
        assertEquals(listOf(MarkLabelPlace(104f, 0)), place(MarkLabel(100f, 40f)))
        assertEquals(listOf(MarkLabelPlace(246f, 0)), place(MarkLabel(290f, 40f)))
    }

    @Test
    fun anEarlyLabelGoesBeforeItsLineSooner() {
        assertEquals(listOf(MarkLabelPlace(224f, 0)), place(MarkLabel(220f, 40f)))
        assertEquals(listOf(MarkLabelPlace(176f, 0)), place(MarkLabel(220f, 40f, early = true)))
    }

    @Test
    fun aLabelKeepsClearOfAnotherMomentsLine() {
        // After its line the first would run through the second's, so it goes before its own.
        assertEquals(listOf(MarkLabelPlace(56f, 0), MarkLabelPlace(124f, 0)), place(MarkLabel(100f, 40f), MarkLabel(120f, 40f)))
    }

    @Test
    fun labelsThatWouldTouchStandInRows() {
        val places = place(MarkLabel(10f, 60f), MarkLabel(20f, 60f), MarkLabel(30f, 60f))
        assertEquals(listOf(0, 1, 2), places.map { it.row })
    }

    @Test
    fun theTopAndTheFootDontPushEachOther() {
        assertEquals(listOf(0, 0), place(MarkLabel(10f, 60f), MarkLabel(10f, 60f, bottom = true)).map { it.row })
    }

    @Test
    fun aLabelWiderThanTheChartStartsAtItsStart() {
        assertEquals(listOf(MarkLabelPlace(0f, 0)), place(MarkLabel(150f, 320f)))
    }
}
