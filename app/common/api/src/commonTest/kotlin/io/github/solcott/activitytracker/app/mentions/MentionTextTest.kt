package io.github.solcott.activitytracker.app.mentions

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.FacetFeature
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.app.placeMention
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.collections.immutable.toImmutableList

/** feed/mentions: a text's mentions between the bytes a record keeps and the units a screen draws, and through edits. */
class MentionTextTest {
    private val bob = "did:plc:bob"
    private val trail = "at://did:plc:importer/${Nsid.FEED_PATH}/wiggly"

    private fun person(start: Int, end: Int, did: String = bob) =
        RichTextFacet(RichTextFacet.ByteSlice(start, end), listOf(FacetFeature.Mention(Did(did))))

    private fun place(start: Int, end: Int, uri: String = trail) =
        RichTextFacet(RichTextFacet.ByteSlice(start, end), listOf(placeMention(AtUri(uri))))

    /** The words of [this]'s mentions, with whom or what each is of. */
    private fun MentionText.words() = links.map { text.substring(it.start, it.end) to it.target }

    /** [text] with the mention of bob on the words [on]. */
    private fun mentioning(text: String, on: String = "@bob.test") =
        MentionText(text).withMention(text.indexOf(on), text.indexOf(on) + on.length, on, bob)

    @Test
    fun bytesBecomeTheWordsTheyCoverPastAccentsAndEmoji() {
        // é is two bytes, 🚵 four and – three.
        val text = "Été 🚵 @bob.test – Wiggly Woods"
        val start = "Été 🚵 ".encodeToByteArray().size
        val placeStart = "Été 🚵 @bob.test – ".encodeToByteArray().size
        val shown = MentionText.of(text, listOf(person(start, start + 9), place(placeStart, placeStart + 12)))
        assertEquals(listOf("@bob.test" to bob, "Wiggly Woods" to trail), shown.words())
        assertEquals(listOf(person(start, start + 9), place(placeStart, placeStart + 12)), shown.facets(), "and back")
    }

    @Test
    fun aMalformedMentionIsLeftOutAndTheRestStay() {
        val text = "🚵 @bob.test and @bob.test"
        fun wordsOf(vararg facets: RichTextFacet) = MentionText.of(text, facets.toList()).links.map { it.start }
        assertEquals(listOf(17), wordsOf(person(19, 99), person(19, 28)), "past the end")
        assertEquals(listOf(17), wordsOf(person(2, 14), person(19, 28)), "splitting a character")
        assertEquals(listOf(3), wordsOf(person(5, 14), person(8, 20)), "overlapping an earlier one")
        assertEquals(listOf(3), wordsOf(person(8, 20), person(5, 14)), "whichever is listed first")
        assertEquals(emptyList(), wordsOf(person(5, 5), person(14, 5), person(-1, 4)), "empty, backwards or before the text")
    }

    @Test
    fun onlyPeopleAndPlacesAreMentions() {
        val slice = RichTextFacet.ByteSlice(0, 4)
        val others =
            listOf(
                RichTextFacet(slice, listOf(FacetFeature.Link("https://example.com"))),
                RichTextFacet(slice, listOf(FacetFeature.Tag("ride"))),
                place(0, 4, "at://did:plc:bob/${Nsid.FEED_ACTIVITY}/3k1"),
            )
        assertEquals(emptyList(), others.flatMap { MentionText.of("text", listOf(it)).links })
        assertNull(MentionText("text").facets(), "a record without mentions has no field")
    }

    @Test
    fun trimmingKeepsAMentionOnItsWords() {
        val sent = mentioning("  \n@bob.test nice  ").trimmed()
        assertEquals("@bob.test nice", sent.text)
        assertEquals(listOf("@bob.test" to bob), sent.words())
        assertEquals(listOf(person(0, 9)), sent.facets())
        assertEquals(MentionText(""), MentionText("  \n ").trimmed())
    }

    @Test
    fun textChangedOutsideAMentionLeavesItOnItsWords() {
        val draft = mentioning("@bob.test nice")
        assertEquals(listOf("@bob.test" to bob), draft.editedTo("Hey @bob.test nice", cursor = 4).words(), "before")
        assertEquals(listOf("@bob.test" to bob), draft.editedTo("@bob.test nice one", cursor = 18).words(), "after")
        assertEquals(listOf("@bob.test" to bob), draft.editedTo("@bob.testnice", cursor = 9).words(), "the space after it")
        assertEquals(listOf("@bob.test" to bob), draft.editedTo("@bob.test, nice", cursor = 10).words(), "right after it")
    }

    @Test
    fun aChangeInsideAMentionMakesItPlainText() {
        val draft = mentioning("Nice @bob.test")
        assertEquals(emptyList(), draft.editedTo("Nice @bob.tes", cursor = 13).links, "its last letter")
        assertEquals(emptyList(), draft.editedTo("Nice bob.test", cursor = 5).links, "its @")
        assertEquals(emptyList(), draft.editedTo("Nice @boob.test", cursor = 8).links, "a letter within")
        assertEquals(emptyList(), draft.editedTo("", cursor = 0).links, "all of it")
        assertEquals("Nice @bob.tes", draft.editedTo("Nice @bob.tes", cursor = 13).text)
    }

    @Test
    fun theCursorSettlesWhereARepeatedCharacterWent() {
        // A "t" typed after "@bob.test" or into its end reads the same; the cursor says after which one.
        val draft = mentioning("@bob.test")
        assertEquals(1, draft.editedTo("@bob.testt", cursor = 10).links.size)
        assertEquals(0, draft.editedTo("@bob.testt", cursor = 9).links.size)
        // Two spaces before it, then one taken back.
        val spaced = mentioning("a  @bob.test")
        assertEquals(listOf("@bob.test" to bob), spaced.editedTo("a @bob.test", cursor = 2).words())
        assertEquals(listOf("@bob.test" to bob), spaced.editedTo("a @bob.test", cursor = null).words())
    }

    @Test
    fun aCorrectionFarFromTheCursorKeepsTheMentionBetween() {
        val draft = mentioning("teh @bob.test ride")
        assertEquals(listOf("@bob.test" to bob), draft.editedTo("the @bob.test ride", cursor = 18).words())
    }

    @Test
    fun aPickedMentionMovesTheOnesAfterIt() {
        val draft = mentioning("@wig and @bob.test")
        val both = draft.withMention(0, 4, "Wiggly Woods", trail)
        assertEquals("Wiggly Woods and @bob.test", both.text)
        assertEquals(listOf("Wiggly Woods" to trail, "@bob.test" to bob), both.words())
    }

    /** What a row shows around the first mention of [bob] in [text], which names him by [on]. */
    private fun around(text: String, on: String = "@bob.test") = mentioning(text, on).around(bob)

    @Test
    fun aNameNearTheStartIsShownFromTheStart() {
        assertEquals("@bob.test was there", around("@bob.test was there").text)
        val near = "Forty characters come before the name: @bob.test"
        assertEquals(near, around(near).text)
        assertEquals("Up and over with @bob.test", around("Up and\nover with @bob.test").text, "on one line")
    }

    @Test
    fun aNameFurtherInIsShownFromAWordShortlyBeforeIt() {
        val middle = around("The whole loop was dry except for the last mile, which @bob.test had warned us about.")
        assertEquals("…was dry except for the last mile, which @bob.test had warned us about.", middle.text)
        assertEquals(listOf("@bob.test" to bob), middle.words())
        val end = around("The whole loop was dry except for the last mile, and so said @bob.test")
        assertEquals("…except for the last mile, and so said @bob.test", end.text)
        assertEquals(listOf("@bob.test" to bob), end.words())
    }

    @Test
    fun aWordOrTwoIsNotLeftOut() {
        val near = "Rides Claim Jumper and Wiggly Woods most with @bob.test"
        assertEquals(near, around(near).text)
    }

    @Test
    fun oneLongWordBeforeANameIsLeftOutWhole() {
        val long = around("a".repeat(60) + " @bob.test and on")
        assertEquals("…@bob.test and on", long.text)
        assertEquals(listOf("@bob.test" to bob), long.words())
    }

    @Test
    fun emojiBeforeANameAreNeverSplit() {
        val shown = around("🚵".repeat(30) + " " + "🚵".repeat(12) + " @bob.test")
        assertEquals("…" + "🚵".repeat(12) + " @bob.test", shown.text)
        assertEquals(listOf("@bob.test" to bob), shown.words())
    }

    @Test
    fun theFirstOfTwoMentionsOfThemIsShownAndNoneIsCutInto() {
        val text = "Somebody at the trailhead told us that Wiggly Woods North Side Loop was open, so @bob.test went and @bob.test was right"
        val first = text.indexOf("@bob.test")
        val woods = text.indexOf("Wiggly")
        val links =
            listOf(
                MentionLink(woods, woods + "Wiggly Woods North Side Loop".length, trail),
                MentionLink(first, first + 9, bob),
                MentionLink(text.lastIndexOf("@bob.test"), text.lastIndexOf("@bob.test") + 9, bob),
            )
        val shown = MentionText(text, links.toImmutableList()).around(bob)
        assertEquals("…was open, so @bob.test went and @bob.test was right", shown.text)
        assertEquals(listOf("@bob.test" to bob, "@bob.test" to bob), shown.words())
    }

    @Test
    fun aMentionACutRunsThroughIsPlain() {
        val text = mentioning("Out with @bob.test today")
        assertEquals(emptyList(), text.withoutCutMention(12).words())
        assertEquals(text, text.withoutCutMention(18), "a cut right after it leaves it whole")
        assertEquals(text, text.withoutCutMention(9), "one past the cut isn't drawn at all")
    }

    @Test
    fun aTextInALongerLineKeepsItsMentionsThere() {
        val text = mentioning("Out with @bob.test today")
        assertEquals(listOf("@bob.test" to bob), text.within("Carol · Out with @bob.test today").words())
        assertEquals(listOf("@bob.test" to bob), text.within(text.text).words())
        assertEquals(emptyList(), text.within("Another line").words())
    }
}
