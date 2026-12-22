package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.tools.lexicon.LexiconGuidelines
import io.github.solcott.activitytracker.tools.lexicon.LexiconSet
import io.github.solcott.activitytracker.tools.lexicon.Overrides
import java.io.File
import kotlin.test.Test
import kotlin.test.fail

/**
 * Our own lexicons follow the atproto lexicon guidelines a file shows (dev/lexicon-mirror): open unions, and alt text beside every image
 * that isn't declared decorative in `lexicon-overrides.json`. Upstream's lexicons are upstream's to decide, so they aren't checked.
 */
class LexiconGuidelinesTest {
    @Test
    fun ourLexiconsFollowTheGuidelines() {
        val overrides = Overrides.load(File("lexicon-overrides.json"), listOf(File("../lexicon-atproto/lexicon-overrides.json")))
        val findings = LexiconGuidelines(LexiconSet.load(File("../../lexicons")), overrides).run()
        if (findings.isNotEmpty()) fail("${findings.size} departures from the lexicon guidelines:\n" + findings.joinToString("\n"))
    }
}
