package io.github.solcott.activitytracker.appview.identity

import com.ibm.icu.lang.UCharacter
import com.ibm.icu.lang.UCharacterCategory
import com.ibm.icu.text.Normalizer2
import com.ibm.icu.text.SpoofChecker

/**
 * The key a name is matched by against reservations (identity/reserved-names): NFKC case folded, decomposed with its accents dropped, every
 * character that isn't a letter, a spacing mark or a digit dropped (spaces, punctuation, symbols, emoji), mapped to its UTS #39 confusable
 * skeleton, and folded again, so "SPECIALIZED", "Speciàlized", "S.P.E.C.I.A.L.I.Z.E.D" and "Ѕpecialized" (a Cyrillic Ѕ) share one key.
 * Whole names only: a key is never searched for inside another.
 *
 * Skeletons may change between ICU releases, so keys are never stored: [ReservedNames] recomputes them from the names as written.
 */
object NameKey {
    private val fold: Normalizer2 = Normalizer2.getNFKCCasefoldInstance()
    private val nfd: Normalizer2 = Normalizer2.getNFDInstance()
    private val spoof: SpoofChecker = SpoofChecker.Builder().build()

    /** [name]'s key, or null when nothing of it is left to match (a name of only spaces, punctuation or emoji). */
    fun of(name: String): String? {
        val kept = kept(nfd.normalize(fold.normalize(name)))
        if (kept.isEmpty()) return null
        // The skeleton maps look-alikes across scripts; folding again (and dropping the accents it may decompose to) makes it canonical.
        return kept(nfd.normalize(fold.normalize(spoof.getSkeleton(kept)))).ifEmpty { null }
    }

    /** [text] with only its letters, spacing marks and digits, accents (non-spacing and enclosing marks) dropped. */
    private fun kept(text: String): String = buildString {
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            if (isKept(cp)) appendCodePoint(cp)
            i += Character.charCount(cp)
        }
    }

    private fun isKept(cp: Int): Boolean =
        UCharacter.isLetter(cp) || UCharacter.isDigit(cp) || UCharacter.getType(cp) == UCharacterCategory.COMBINING_SPACING_MARK.toInt()
}
