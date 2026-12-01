package io.github.solcott.activitytracker.segmentimporter

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Trail names that agree (segments/path-import, "An agency trail OSM maps under an agreeing name gives one path"). */
class NameAgreementTest {
    private val names = NameAgreement(GenericWords.ENGLISH)

    @Test
    fun draperAgainstOsm() {
        assertTrue(names.agree("Spring Hollow Trail", "Spring Hollow Trail"))
        assertTrue(names.agree("Rattle Off", "Rattle Off DH Trail"))
        assertTrue(names.agree("Jacob's Ladder Trail Foot Path (Forest Service)", "Jacobs Ladder Trail"))
        assertTrue(names.agree("Little Valley C Trail (Intermediate)", "Little Valley C-Line Trail"))
        assertTrue(names.agree("Mercer Hollow Trail (North)", "Mercer Hollow Trail"))
        assertTrue(names.agree("Cherry Canyon Trail", "Cherry Canyon Logging Trail"))
        assertTrue(names.agree("Maple Hollow Downhill Trail", "Maple Hollow Downhill Bike Trail"))
        assertTrue(names.agree("Limelight Trail", "Limelight"), "an agency trail and a section of an OSM family")
    }

    @Test
    fun differentTrails() {
        assertFalse(names.agree("Sadler Trail", "Saddler Trail"), "a spelling variant")
        assertFalse(names.agree("Oak Hollow Trail", "Bonneville Shoreline Trail"))
        assertFalse(names.agree("Limelight Trail", "Rush Trail"))
    }

    @Test
    fun nothingLeftAgreesWithNothing() {
        assertFalse(names.agree("Trail", "Spring Hollow Trail"), "only a generic word is left")
        assertFalse(names.agree("(Lower)", "Lower Trail"))
    }

    @Test
    fun normalising() {
        assertEquals(setOf("pena", "blanca"), names.wordsOf("Peña-Blanca Trail Trail"))
        assertEquals(setOf("jacobs", "ladder"), names.wordsOf("Jacob’s Ladder Foot Path [FS 123]"))
    }

    @Test
    fun aLanguageWithNoListKeepsEveryWord() {
        val kept = NameAgreement(GenericWords.forLanguage("xx"))
        assertFalse(kept.agree("Spring Hollow Trail", "Spring Hollow Path"))
        assertTrue(kept.agree("Spring Hollow", "Spring Hollow Trail"))
    }
}
