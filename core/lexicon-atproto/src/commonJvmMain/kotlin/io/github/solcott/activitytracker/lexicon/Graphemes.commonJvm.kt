package io.github.solcott.activitytracker.lexicon

import java.text.BreakIterator

actual fun graphemeEnds(text: String): List<Int> {
    val breaks = BreakIterator.getCharacterInstance().apply { setText(text) }
    return generateSequence { breaks.next().takeIf { it != BreakIterator.DONE } }.toList()
}
