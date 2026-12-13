package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** Where a readable column stands (ui/web-shell): under the heading on a wide web page, centred otherwise. */
class ReadableSpanTest {
    private val web = ContentAlignment.Start(32.dp)

    @Test
    fun aNarrowWebWindowStaysCentred() {
        assertEquals(ReadableSpan(20.dp, 720.dp), readableSpan(760.dp, web))
    }

    @Test
    fun from840TheColumnStartsUnderTheHeading() {
        // The heading's margin, and the right of the page left empty.
        assertEquals(ReadableSpan(32.dp, 720.dp), readableSpan(900.dp, web))
        // The page is 1104dp at most, centred: (1440 - 1104) / 2 + 32.
        assertEquals(ReadableSpan(200.dp, 720.dp), readableSpan(1440.dp, web))
    }

    /** A column whose content pads its cards in reaches out by that much, so the cards' edges line up with the heading. */
    @Test
    fun anInsetColumnPutsItsCardsUnderTheHeading() {
        assertEquals(ReadableSpan(184.dp, 752.dp), readableSpan(1440.dp, web, inset = 16.dp))
        // Centred columns keep their padding.
        assertEquals(ReadableSpan(360.dp, 720.dp), readableSpan(1440.dp, ContentAlignment.Center, inset = 16.dp))
    }

    @Test
    fun aReservedSideColumnNarrowsTheCardsWhereThePageIsShort() {
        // 900 - 64 of margins leaves 836: 320 for the column and its gap, 516 for the cards.
        assertEquals(ReadableSpan(32.dp, 516.dp), readableSpan(900.dp, web, reserve = 320.dp))
        assertEquals(ReadableSpan(200.dp, 720.dp), readableSpan(1440.dp, web, reserve = 320.dp))
    }

    @Test
    fun theAppsStayCentredAtEveryWidth() {
        assertEquals(ReadableSpan(360.dp, 720.dp), readableSpan(1440.dp, ContentAlignment.Center))
        assertEquals(ReadableSpan(16.dp, 368.dp), readableSpan(400.dp, ContentAlignment.Center, minSide = 16.dp))
    }
}
