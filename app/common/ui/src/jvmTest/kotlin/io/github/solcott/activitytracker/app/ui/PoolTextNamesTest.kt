package io.github.solcott.activitytracker.app.ui

import io.github.solcott.activitytracker.app.record.EntryFields
import io.github.solcott.activitytracker.app.record.EntryFigure
import io.github.solcott.activitytracker.app.record.EntrySamples
import io.github.solcott.activitytracker.app.record.EntryTexts
import io.github.solcott.activitytracker.app.record.PoolField
import io.github.solcott.activitytracker.app.record.PoolKind
import io.github.solcott.activitytracker.app.record.PoolSamples
import io.github.solcott.activitytracker.app.record.PoolSource
import io.github.solcott.activitytracker.app.record.PoolSuggestion
import io.github.solcott.activitytracker.app.record.PoolTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import kotlin.test.Test
import kotlin.test.assertTrue

/** Every string the Pool strip chooses exists (record/manual-entry; dev/shared-display-text). */
class PoolTextNamesTest {
    @Test
    fun everyTextNamesAString() {
        val fields = with(PoolSamples) { listOf(none, yards, imperial, meters, alone, other, suggested, noPool, wrong) }
        val sources =
            PoolSource.entries.flatMap { source ->
                listOf(null, "Kearns").map { PoolTexts.source(PoolField(suggested = PoolSuggestion(2_500, source, it))) }
            }
        val swim = EntrySamples.swim()
        val texts =
            fields.flatMap { listOf(PoolTexts.summary(it), PoolTexts.sum(it), EntryFields(pool = it).blocked) } +
                PoolKind.entries.flatMap { listOf(PoolTexts.name(it), PoolTexts.spokenName(it)) } +
                listOf(true, false).flatMap {
                    val field = PoolField(otherInYards = it)
                    listOf(PoolTexts.otherLabel(field), PoolTexts.otherSpoken(field), PoolTexts.wrongOther(it))
                } +
                sources +
                with(PoolTexts) { listOf(title, lengths, meters, yards, unit, clear, choosePool, wrongLengths) } +
                listOf(EntryTexts.spokenLabel(EntryFigure.Distance, swim), EntryTexts.endsLine(swim)) +
                EntryTexts.endsLine(swim.copy(durationSeconds = 0, rate = null))
        val missing =
            texts.filterNotNull().flatMap(::names).distinct().filterNot {
                it in Res.allStringResources || it in Res.allPluralStringResources
            }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOfNotNull(text.name.takeIf { text.fallback == null }) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
