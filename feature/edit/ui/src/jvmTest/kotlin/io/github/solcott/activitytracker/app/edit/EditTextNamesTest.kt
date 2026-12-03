package io.github.solcott.activitytracker.app.edit

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** Every string the edit form's texts choose exists (dev/shared-display-text): `SharedTextNamesTest` can't see a feature's contracts. */
class EditTextNamesTest {
    @Test
    fun everyNameTheFormChoosesHasItsString() {
        val changes = EditChange.of(EditPart.entries.toSet())
        val recording =
            EditRecording(
                offersTrim = true,
                offersCombine = true,
                offersPeople = true,
                elapsedSeconds = 3_600,
                distanceMeters = 20_000,
                device = null,
                members = 2,
                invitees = persistentListOf(),
            )
        val texts =
            Visibility.all.map(EditActivityTexts::coreChartsBody) +
                Visibility.all.map(EditActivityTexts::previewTitle) +
                changes.map { it.name } +
                listOfNotNull(
                    EditActivityTexts.changesTitle(changes),
                    EditActivityTexts.changesTitle(emptyList()),
                    EditActivityTexts.changesLine(changes),
                    EditActivityTexts.changesLine(emptyList()),
                    EditActivityTexts.saveFirst,
                    recording.trimSummary(UnitSystem.Metric),
                    recording.combineSummary(),
                    recording.peopleSummary(),
                    EditActivityTexts.aboutTitle,
                    EditActivityTexts.audienceTitle,
                    EditActivityTexts.recordingTitle,
                    EditActivityTexts.activityAudienceTitle,
                    EditActivityTexts.trimTitle,
                    EditActivityTexts.combineTitle,
                    EditActivityTexts.peopleTitle,
                ) +
                EditActivityTexts.categoryOptions(VisibilityFields(activity = Visibility.SELF)).flatMap {
                    listOfNotNull(it.title, it.line, it.unavailable)
                }
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
