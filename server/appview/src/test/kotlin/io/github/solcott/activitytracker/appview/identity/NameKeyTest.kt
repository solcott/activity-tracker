package io.github.solcott.activitytracker.appview.identity

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class NameKeyTest {
    private val specialized = NameKey.of("Specialized")

    @Test
    fun caseDoesNotMatter() {
        assertEquals(specialized, NameKey.of("SPECIALIZED"))
        assertEquals(specialized, NameKey.of("specialized"))
    }

    @Test
    fun accentsDoNotMatter() {
        assertEquals(specialized, NameKey.of("Speciàlized"))
        assertEquals(specialized, NameKey.of("Spécialïzed"))
    }

    @Test
    fun spacingAndPunctuationDoNotMatter() {
        assertEquals(specialized, NameKey.of("S P E C I A L I Z E D"))
        assertEquals(specialized, NameKey.of("S.P.E.C.I.A.L.I.Z.E.D"))
        assertEquals(specialized, NameKey.of("  specialized!!  "))
        assertEquals(NameKey.of("Specialized Bicycles"), NameKey.of("specialized-bicycles"))
    }

    @Test
    fun lookAlikesFromOtherScriptsMatch() {
        // A Cyrillic Ѕ (U+0405) and а (U+0430).
        assertEquals(specialized, NameKey.of("Ѕpeciаlized"))
        // Full-width letters fold under NFKC.
        assertEquals(specialized, NameKey.of("Ｓｐｅｃｉａｌｉｚｅｄ"))
    }

    @Test
    fun emojiAndSymbolsAreDropped() {
        assertEquals(specialized, NameKey.of("Specialized 🚲"))
        assertEquals(specialized, NameKey.of("Specialized®"))
        assertNull(NameKey.of("🚲 🏔️ !!"))
        assertNull(NameKey.of("   "))
    }

    @Test
    fun partOfANameIsADifferentKey() {
        assertNotEquals(NameKey.of("Patagonia"), NameKey.of("Patagonia Smith"))
        assertNotEquals(specialized, NameKey.of("Specialized Riders"))
    }

    @Test
    fun digitsCount() {
        assertNotEquals(NameKey.of("Club 1"), NameKey.of("Club 2"))
    }
}
