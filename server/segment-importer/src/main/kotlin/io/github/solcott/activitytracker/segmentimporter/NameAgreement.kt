package io.github.solcott.activitytracker.segmentimporter

import java.text.Normalizer

/**
 * Whether two trail names name the same trail (segments/path-import): once both are normalised, every word of the shorter is among the
 * words of the longer, and the shorter keeps at least one word. So "Rattle Off" agrees with "Rattle Off DH Trail" and "Jacob's Ladder Trail
 * Foot Path (Forest Service)" with "Jacobs Ladder Trail", while "Sadler Trail" and "Saddler Trail" don't.
 */
internal class NameAgreement(private val words: GenericWords) {
    fun agree(a: String, b: String): Boolean {
        val (shorter, longer) = listOf(wordsOf(a), wordsOf(b)).sortedBy { it.size }
        return shorter.isNotEmpty() && longer.containsAll(shorter)
    }

    /**
     * [name]'s words: lowercased, without diacritics, apostrophes or bracketed text, split at any other punctuation or hyphen, and without
     * the region's generic words wherever they stand.
     */
    fun wordsOf(name: String): Set<String> {
        val plain =
            Normalizer.normalize(name.lowercase(), Normalizer.Form.NFD)
                .replace(MARKS, "")
                .replace(BRACKETED, " ")
                .replace(APOSTROPHES, "")
                .replace(SEPARATORS, " ")
        var padded = " ${plain.trim().replace(SPACES, " ")} "
        // Repeated, since a replacement consumes the space a following "trail trail" needs.
        for (phrase in words.phrases) while (" $phrase " in padded) padded = padded.replace(" $phrase ", " ")
        return padded.split(' ').filterTo(mutableSetOf()) { it.isNotEmpty() }
    }

    private companion object {
        val MARKS = Regex("""\p{Mn}+""")
        val BRACKETED = Regex("""\([^()]*\)|\[[^\[\]]*]""")
        val APOSTROPHES = Regex("""['’‘`]""")
        val SEPARATORS = Regex("""[^\p{L}\p{N}]+""")
        val SPACES = Regex("""\s+""")
    }
}
