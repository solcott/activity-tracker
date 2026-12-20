package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.tools.lexicon.DefId
import io.github.solcott.activitytracker.tools.lexicon.KotlinClasses
import io.github.solcott.activitytracker.tools.lexicon.LexiconSet
import io.github.solcott.activitytracker.tools.lexicon.MirrorCheck
import io.github.solcott.activitytracker.tools.lexicon.Overrides
import io.github.solcott.activitytracker.tools.lexicon.UnknownFieldKeepers
import java.io.File
import kotlin.test.Test
import kotlin.test.fail

/**
 * The drift check (dev/lexicon-mirror) over our namespaces: every `app.activitytracker` def has its Kotlin type here, field for field, or a
 * reasoned entry in `lexicon-overrides.json` says why not. The upstream namespaces it refers to are `:core-lexicon-atproto`'s, checked by
 * that module's own `LexiconMirrorTest`. A failure lists every difference; fix the Kotlin, or add an override with its reason.
 */
class LexiconMirrorTest {
    private val overrides = Overrides.load(File("lexicon-overrides.json"), listOf(File("../lexicon-atproto/lexicon-overrides.json")))
    private val lexicons = LexiconSet.load(File("../../lexicons"))

    private fun check() =
        MirrorCheck(lexicons = lexicons, overrides = overrides, classes = KotlinClasses.scan(overrides.packages.values), json = AtJson)

    @Test
    fun mirrorMatchesTheLexicons() {
        val findings = check().run()
        if (findings.isNotEmpty()) fail("${findings.size} differences between the lexicons and the mirror:\n" + findings.joinToString("\n"))
    }

    /**
     * Every record of ours the app writes keeps the fields it doesn't know, so an edit drops nothing a newer version or another app wrote
     * (dev/lexicon-mirror), unless its override opts out with a reason. Upstream records are their own lexicons' business.
     */
    @Test
    fun everyRecordWeWriteKeepsUnknownFields() {
        val check = check().also { it.run() }
        val mapping = check.mapping()
        val keepers = UnknownFieldKeepers(lexicons, overrides)
        val missing =
            Nsid.writtenCollections
                .filter { overrides.keepsUnknownByDefault(it) }
                .map { DefId(it, DefId.MAIN) }
                .filter { id -> keepers.keeps(id) && mapping[id]?.java?.declaredFields?.any { it.name == "unknownFields" } != true }
        if (missing.isNotEmpty()) fail("Records we write that drop unknown fields on an edit:\n" + missing.joinToString("\n"))
    }
}
