package io.github.solcott.activitytracker.app.settings

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.profile.AiPreferences
import io.github.solcott.activitytracker.data.profile.AiUses
import kotlin.test.Test
import kotlin.test.assertTrue

/** Every string the AI use page and its Settings row can choose exists (profile/ai-preference, dev/shared-display-text). */
class AiUseTextNamesTest {
    @Test
    fun everyAiUseTextNamesAString() {
        val texts = AiUseTexts
        val accountWide = AiUseState(AiUseSamples.variants.getValue("accountWide").preferences)
        val chosen =
            listOf(texts.title, texts.intro.line, texts.mixedNote, texts.advanced, texts.noticeTitle, texts.noticeMore) +
                listOfNotNull(texts.intro.more, texts.noticeLine(accountWide), texts.status(AiUseState(saving = true))) +
                (texts.choices + texts.segments).flatMap { listOfNotNull(it.title, it.line) } +
                AiUseState().uses.flatMap { listOf(it.title, it.line) } +
                listOf(
                        AiPreferences(),
                        AiPreferences(ours = AiUses.every(true)),
                        AiPreferences(ours = AiUses.every(false)),
                        AiPreferences(ours = AiUses(training = true), varies = true),
                    )
                    .mapNotNull(texts::summary)
        val missing = chosen.flatMap(::names).distinct().filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
