package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.GradeScale
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.isBoulder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Each grade system's order and written forms (climbing/route-records). */
class GradeScaleTest {
    private fun order(system: String, vararg grades: String) {
        val indexes = grades.map { assertNotNullIndex(system, it) }
        assertEquals(indexes.sorted(), indexes, "$system order of ${grades.toList()}")
        assertEquals(indexes.size, indexes.toSet().size, "$system has distinct indexes")
    }

    private fun assertNotNullIndex(system: String, grade: String): Int =
        GradeScale.index(system, grade) ?: throw AssertionError("$grade has no index in $system")

    private fun same(system: String, a: String, b: String) =
        assertEquals(GradeScale.index(system, a), GradeScale.index(system, b), "$a = $b")

    @Test
    fun ydsOrderAndWrittenForms() {
        order(GradeSystem.YDS, "5.6", "5.9", "5.10a", "5.10d", "5.11a", "5.11c", "5.15d")
        same(GradeSystem.YDS, "5.10", "5.10b")
        same(GradeSystem.YDS, "5.10-", "5.10a")
        same(GradeSystem.YDS, "5.10+", "5.10c")
        same(GradeSystem.YDS, "5.10a/b", "5.10a")
        same(GradeSystem.YDS, "11c", "5.11c")
        same(GradeSystem.YDS, "5.11C", "5.11c")
        same(GradeSystem.YDS, " 5.11 c ", "5.11c")
        same(GradeSystem.YDS, "5.9+", "5.9")
    }

    @Test
    fun vScaleAndFont() {
        order(GradeSystem.V_SCALE, "VB", "V0", "V3", "V4", "V17")
        same(GradeSystem.V_SCALE, "V0+", "V0")
        same(GradeSystem.V_SCALE, "v4", "V4")
        order(GradeSystem.FONT, "3", "5+", "6A", "6A+", "6B", "7C+", "9A")
        same(GradeSystem.FONT, "6a", "6A")
        assertTrue(GradeSystem.isBoulder(GradeSystem.V_SCALE))
        assertTrue(GradeSystem.isBoulder(GradeSystem.FONT))
        assertFalse(GradeSystem.isBoulder(GradeSystem.FRENCH))
    }

    @Test
    fun otherSystems() {
        order(GradeSystem.FRENCH, "3", "4a", "6a", "6a+", "6b", "7a+", "9c+")
        same(GradeSystem.FRENCH, "6", "6a")
        order(GradeSystem.UIAA, "I", "IV+", "VII-", "VII", "VII+", "XII+")
        same(GradeSystem.UIAA, "7+", "VII+")
        order(GradeSystem.BRITISH, "M", "VD", "HVS", "E1", "E11")
        same(GradeSystem.BRITISH, "E5 6b", "E5")
        order(GradeSystem.EWBANK, "1", "18", "39")
        order(GradeSystem.SAXON, "I", "VI", "VIIa", "VIIc", "XIIIc")
        order(GradeSystem.NORDIC, "3", "6-", "6", "6+", "9+")
    }

    @Test
    fun unknownStringsAndSystemsHaveNoIndex() {
        assertNull(GradeScale.index(GradeSystem.YDS, "5.11-ish"))
        assertNull(GradeScale.index(GradeSystem.YDS, "5.16a"))
        assertNull(GradeScale.index(GradeSystem.YDS, ""))
        assertNull(GradeScale.index(GradeSystem.YDS, null))
        assertNull(GradeScale.index("wi", "WI4"))
        assertNull(GradeScale.index(null, "5.10a"))
        assertEquals("WI4", GradeScale.canonical("wi", "WI4"))
    }

    @Test
    fun stepsHoldAtTheEnds() {
        assertEquals("5.11b", GradeScale.step(GradeSystem.YDS, "5.11c", -1))
        assertEquals("5.11d", GradeScale.step(GradeSystem.YDS, "5.11c", 1))
        assertEquals("V3", GradeScale.step(GradeSystem.V_SCALE, "V4", -1))
        assertEquals("V5", GradeScale.step(GradeSystem.V_SCALE, "V4", 1))
        assertEquals("VB", GradeScale.step(GradeSystem.V_SCALE, "VB", -1))
        assertEquals("5.15d", GradeScale.step(GradeSystem.YDS, "5.15d", 1))
        assertNull(GradeScale.step(GradeSystem.YDS, "5.11-ish", 1))
    }

    @Test
    fun bands() {
        assertEquals("5.10", GradeScale.band(GradeSystem.YDS, "5.10d"))
        assertEquals("5.9", GradeScale.band(GradeSystem.YDS, "5.9"))
        assertEquals("V4", GradeScale.band(GradeSystem.V_SCALE, "V4"))
        assertEquals("6a", GradeScale.band(GradeSystem.FRENCH, "6a+"))
        assertEquals("7A", GradeScale.band(GradeSystem.FONT, "7a+"))
        assertNull(GradeScale.band(GradeSystem.YDS, "hard"))
    }
}
