package io.github.solcott.activitytracker.app.settings

import io.github.solcott.activitytracker.app.text.AppText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What Settings' search matches typed words against (ui/settings-search). */
class SettingsIndexTest {
    @Test
    fun aWordMatchesTheStartOfAShownWordWhateverItsCase() {
        assertTrue(SettingsIndex.matches("heart", "Heart rate"))
        assertTrue(SettingsIndex.matches("HEA", "Max heart rate"))
        assertTrue(SettingsIndex.matches("rate", "Heart rate"))
        // Within a word is not a start.
        assertFalse(SettingsIndex.matches("eart", "Heart rate"))
    }

    @Test
    fun accentsAreIgnoredOnEitherSide() {
        assertTrue(SettingsIndex.matches("frequence", "Fréquence cardiaque"))
        assertTrue(SettingsIndex.matches("fréq", "Frequence cardiaque"))
    }

    @Test
    fun everyTypedWordMustMatch() {
        assertTrue(SettingsIndex.matches("heart max", "Max heart rate threshold"))
        assertFalse(SettingsIndex.matches("heart power", "Max heart rate threshold"))
    }

    @Test
    fun nothingTypedFindsNothing() {
        assertFalse(SettingsIndex.matches("", "Heart rate"))
        assertFalse(SettingsIndex.matches("  ", "Heart rate"))
    }

    @Test
    fun wordsAreSplitOnPunctuation() {
        assertTrue(SettingsIndex.matches("sign", "Sign-in"))
        assertTrue(SettingsIndex.matches("in", "Sign-in"))
        assertTrue(SettingsIndex.matches("segments", "Segments & groups"))
    }

    @Test
    fun matchingUsesTheShownLanguagesWords() {
        // The index's words are whatever the UI resolved: a French UI finds by French words, not English ones.
        val french = "Fréquence cardiaque"
        assertTrue(SettingsIndex.matches("cardiaque", french))
        assertFalse(SettingsIndex.matches("heart", french))
    }

    @Test
    fun searchTextsAreTwoPerEntryInOrder() {
        val texts = SettingsIndex.searchTexts()
        assertEquals(2 * SettingsIndex.entries.size, texts.size)
        SettingsIndex.entries.forEachIndexed { index, entry ->
            assertEquals(entry.title, texts[2 * index])
            assertEquals(entry.keywords ?: AppText.written(""), texts[2 * index + 1])
        }
    }

    @Test
    fun keysAreUnique() {
        val keys = SettingsIndex.entries.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun entriesFollowTheListsOrderOfPages() {
        val pages = SettingsIndex.entries.map { it.page.ordinal }
        assertEquals(pages.sorted(), pages)
    }
}
