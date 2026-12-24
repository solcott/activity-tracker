package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.FacetFeature
import io.github.solcott.activitytracker.lexicon.app.FacetedText
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.app.publishedText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** A text trimmed and cut with its mentions still on their words (feed/mentions). */
class PublishedTextTest {
    private val bob = FacetFeature.Mention(Did("did:plc:bob"))

    /** A mention of each of [words] where it first stands in [text], by its UTF-8 bytes. */
    private fun mentions(text: String, vararg words: String) = words.map { word ->
        val start = text.substringBefore(word).encodeToByteArray().size
        RichTextFacet(RichTextFacet.ByteSlice(start, start + word.encodeToByteArray().size), listOf(bob))
    }

    /** The words [published]'s facets cover. */
    private fun words(published: FacetedText?) =
        published?.facets?.map { (index) ->
            published.text.encodeToByteArray().copyOfRange(index.byteStart, index.byteEnd).decodeToString(throwOnInvalidSequence = true)
        }

    @Test
    fun aTextThatFitsIsKeptWithItsMentions() {
        val text = "🚵🏽‍♀️ with @bob.test on Süß Trail"
        val facets = mentions(text, "@bob.test", "Süß Trail")
        assertEquals(FacetedText(text, facets), publishedText(text, facets, 100))
    }

    @Test
    fun blanksBeforeTheTextMoveItsMentions() {
        val text = "\n\u2003 @bob.test found it \n"
        val published = publishedText(text, mentions(text, "@bob.test"), 100)
        assertEquals("@bob.test found it", published?.text)
        assertEquals(listOf("@bob.test"), words(published))
    }

    @Test
    fun aMentionTheCutRunsThroughIsLeftOut() {
        val text = "é🇨🇦 @bob.test then Wiggly Woods"
        val facets = mentions(text, "@bob.test", "Wiggly Woods")
        val published = publishedText(text, facets, graphemeCount("é🇨🇦 @bob.test then Wiggly"))
        assertEquals("é🇨🇦 @bob.test then Wiggly", published?.text)
        assertEquals(listOf("@bob.test"), words(published))
    }

    @Test
    fun aMentionTheCutEndsAtIsKept() {
        val text = "Lap with @bob.test and more"
        val published = publishedText(text, mentions(text, "@bob.test"), "Lap with @bob.test".length)
        assertEquals("Lap with @bob.test", published?.text)
        assertEquals(listOf("@bob.test"), words(published))
    }

    @Test
    fun aMentionOfBlanksOrPastTheTextIsLeftOut() {
        val text = "  Lap  "
        val facets =
            listOf(0 to 2, 0 to 4, 4 to 7, 5 to 5, 4 to 90).map { (start, end) ->
                RichTextFacet(RichTextFacet.ByteSlice(start, end), listOf(bob))
            }
        assertEquals(FacetedText("Lap"), publishedText(text, facets, 100))
    }

    @Test
    fun aBlankTextIsNone() {
        assertNull(publishedText(null, mentions("@bob.test", "@bob.test"), 100))
        assertNull(publishedText(" \n ", mentions("@bob.test", "@bob.test"), 100))
        assertNull(publishedText("@bob.test", mentions("@bob.test", "@bob.test"), 0))
    }

    @Test
    fun noMoreThanTwentyAreKept() {
        val text = List(25) { "@p$it" }.joinToString(" ") + " "
        val facets = List(25) { mentions(text, "@p$it ").single() }
        assertEquals(20, assertNotNull(publishedText(text + "end", facets, 1000)?.facets).size)
    }
}
