package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.clampText
import io.github.solcott.activitytracker.lexicon.app.publishedDescription
import io.github.solcott.activitytracker.lexicon.app.publishedTitle
import io.github.solcott.activitytracker.lexicon.app.textFits
import io.github.solcott.activitytracker.lexicon.app.textLength
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** An activity's title and description against the lexicon's limits, counted and cut in graphemes, as the AppView counts them. */
class ActivityTextTest {
    /** "é" written as `e` and a combining acute accent: two code points, one grapheme. */
    private val combiningE = "é"

    /** The flag of Canada: two regional indicators, one grapheme. */
    private val flag = "🇨🇦"

    /** Man, woman, girl, boy joined by zero-width joiners: seven code points (25 bytes), one grapheme. */
    private val family = "👨‍👩‍👧‍👦"

    @Test
    fun aCharacterOutsideTheBasicPlaneCountsOnce() {
        assertEquals(3, ActivityRecord.textLength("a😀b"))
    }

    @Test
    fun combiningMarksFlagsAndZwjSequencesCountOnce() {
        assertEquals(1, graphemeCount(combiningE))
        assertEquals(1, graphemeCount(flag))
        assertEquals(1, graphemeCount(family))
        assertEquals(7, ActivityRecord.textLength("Caf$combiningE $flag$family"), "C, a, f, é, space, flag, family")
        assertEquals(0, ActivityRecord.textLength(""))
    }

    @Test
    fun cuttingNeverSplitsAGrapheme() {
        assertEquals("a😀", ActivityRecord.clampText("a😀😀", 2))
        assertEquals("short", ActivityRecord.clampText("short", 10))
        assertEquals("x$combiningE", ActivityRecord.clampText("x$combiningE$combiningE", 2))
        assertEquals(flag, ActivityRecord.clampText(flag + flag, 1))
        assertEquals("x".repeat(98) + family, ActivityRecord.clampText("x".repeat(98) + family + family, 99))
    }

    @Test
    fun textWithinTheGraphemeLimitFits() {
        // 100 accented letters are 200 code points, which counting code points refused.
        val title = combiningE.repeat(ActivityRecord.MAX_TITLE_GRAPHEMES)
        assertTrue(ActivityRecord.textFits(title, ActivityRecord.MAX_TITLE_GRAPHEMES))
        assertEquals(title, ActivityRecord.publishedTitle(title))
        assertFalse(ActivityRecord.textFits(title + combiningE, ActivityRecord.MAX_TITLE_GRAPHEMES))
    }

    @Test
    fun textAlsoFitsTheByteLimit() {
        // 100 family emoji are 100 graphemes but 2500 bytes, over the title's maxLength of 1000.
        val title = family.repeat(ActivityRecord.MAX_TITLE_GRAPHEMES)
        assertFalse(ActivityRecord.textFits(title, ActivityRecord.MAX_TITLE_GRAPHEMES))
        val cut = ActivityRecord.clampText(title, ActivityRecord.MAX_TITLE_GRAPHEMES)
        assertEquals(family.repeat(40), cut, "as many whole families as fit in 1000 bytes")
    }

    @Test
    fun aPublishedTitleIsTrimmedCutAndNullWhenBlank() {
        assertEquals("x".repeat(ActivityRecord.MAX_TITLE_GRAPHEMES), ActivityRecord.publishedTitle("  " + "x".repeat(130)))
        assertEquals("Ride", ActivityRecord.publishedTitle(" Ride \n"))
        assertNull(ActivityRecord.publishedTitle("   "))
        assertNull(ActivityRecord.publishedDescription(null))
    }
}
