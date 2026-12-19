package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.tools.lexicon.KotlinClasses
import io.github.solcott.activitytracker.tools.lexicon.LexiconSet
import io.github.solcott.activitytracker.tools.lexicon.MirrorCheck
import io.github.solcott.activitytracker.tools.lexicon.Overrides
import java.io.File
import kotlin.test.Test
import kotlin.test.fail

/**
 * The drift check (dev/lexicon-mirror) over our namespaces: every `app.activitytracker` def has its Kotlin type here, field for field, or a
 * reasoned entry in `lexicon-overrides.json` says why not. The upstream namespaces it refers to are `:core-lexicon-atproto`'s, checked by
 * that module's own `LexiconMirrorTest`. A failure lists every difference; fix the Kotlin, or add an override with its reason.
 */
class LexiconMirrorTest {
    @Test
    fun mirrorMatchesTheLexicons() {
        val overrides = Overrides.load(File("lexicon-overrides.json"), listOf(File("../lexicon-atproto/lexicon-overrides.json")))
        val findings =
            MirrorCheck(
                    lexicons = LexiconSet.load(File("../../lexicons")),
                    overrides = overrides,
                    classes = KotlinClasses.scan(overrides.packages.values),
                    json = AtJson,
                )
                .run()
        if (findings.isNotEmpty()) fail("${findings.size} differences between the lexicons and the mirror:\n" + findings.joinToString("\n"))
    }
}
