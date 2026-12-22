package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.tools.lexicon.DefId
import io.github.solcott.activitytracker.tools.lexicon.LexType
import io.github.solcott.activitytracker.tools.lexicon.LexiconSet
import java.io.File
import kotlin.test.Test
import kotlin.test.fail

/**
 * Every record type the app defines says, at the end of its description, whether it adopts, extends or keeps its own lexicon beside the
 * community and Bluesky ones, and why (dev/lexicon-reuse). The table of decisions is `lexicons/README.md`.
 */
class LexiconReuseTest {
    @Test
    fun everyRecordLexiconSaysWhyItIsOurs() {
        val missing =
            LexiconSet.load(File("../../lexicons"))
                .defs
                .filter { it.id.name == DefId.MAIN && it.type is LexType.Record && it.id.nsid.startsWith("app.activitytracker.") }
                .filter { def -> !reuseNote.containsMatchIn(def.type.description.orEmpty()) }
                .map { it.id.nsid }
                .sorted()
        if (missing.isNotEmpty()) {
            fail(
                "${missing.size} record lexicons have no reuse note (\"Reuse: adopt|extend|keep ours ...\") in their description:\n" +
                    missing.joinToString("\n"),
            )
        }
    }

    private companion object {
        val reuseNote = Regex("""Reuse: (adopt|extend|keep ours)\b""")
    }
}
