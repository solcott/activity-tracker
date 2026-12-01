package io.github.solcott.activitytracker.segmentimporter

import java.text.BreakIterator
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A mapped dataset's description as a path's plain text (segments/path-media, "A path's description is plain text"). */
class OfficialTextsTest {
    @Test
    fun embeddedHtml() {
        assertEquals(
            "The Lone Peak Summit Trail is a very difficult foot path.\n\nBring water.",
            OfficialTexts.clean("The Lone Peak Summit Trail is a very difficult foot path. <br><b>Bring water.</b>"),
        )
    }

    @Test
    fun entitiesBlocksAndSpaces() {
        assertEquals(
            "Views & shade.\n\nKeep dogs leashed.\n\nNo e-bikes.",
            OfficialTexts.clean("<p>Views &amp;   shade.</p><div>Keep&nbsp;dogs leashed.</div>\r\n\r\n  No e-bikes.  "),
        )
    }

    @Test
    fun blankGivesNone() {
        assertNull(OfficialTexts.clean(null))
        assertNull(OfficialTexts.clean("   "))
        assertNull(OfficialTexts.clean("<br><p> </p>"))
    }

    @Test
    fun tooLongEndsAtASentence() {
        val sentence = "The trail climbs through scrub oak to a viewpoint over the valley. "
        val text = OfficialTexts.clean(sentence.repeat(4_200 / sentence.length + 1))!!
        assertTrue(graphemes(text) <= 3_000, "${graphemes(text)}")
        assertTrue(text.endsWith("valley.…"), text.takeLast(40))
    }

    @Test
    fun noSentenceEndCutsAtAWord() {
        val text = OfficialTexts.cut("word ".repeat(100), 50)
        assertTrue(text.endsWith("word…"), text)
        assertTrue(graphemes(text) <= 50)
    }

    @Test
    fun graphemesNotChars() {
        val flags = "🇺🇸".repeat(10)
        assertEquals(flags, OfficialTexts.cut(flags, 10), "ten flags are ten graphemes")
    }

    private fun graphemes(text: String): Int {
        val it = BreakIterator.getCharacterInstance(Locale.ROOT).apply { setText(text) }
        var n = 0
        while (it.next() != BreakIterator.DONE) n++
        return n
    }
}
