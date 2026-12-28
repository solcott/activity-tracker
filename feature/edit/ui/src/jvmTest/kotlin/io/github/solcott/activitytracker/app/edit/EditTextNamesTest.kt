package io.github.solcott.activitytracker.app.edit

import io.github.solcott.activitytracker.app.record.CragField
import io.github.solcott.activitytracker.app.record.CragOption
import io.github.solcott.activitytracker.app.record.CragSource
import io.github.solcott.activitytracker.app.record.CragStripTexts
import io.github.solcott.activitytracker.app.record.TicksField
import io.github.solcott.activitytracker.app.record.TicksTexts
import io.github.solcott.activitytracker.app.record.VenueField
import io.github.solcott.activitytracker.app.record.VenueNearby
import io.github.solcott.activitytracker.app.record.VenueNoun
import io.github.solcott.activitytracker.app.record.VenueOption
import io.github.solcott.activitytracker.app.record.VenueStripTexts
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
                cragTexts() +
                venueTexts() +
                tickTexts() +
                EditActivityTexts.categoryOptions(VisibilityFields(activity = Visibility.SELF)).flatMap {
                    listOfNotNull(it.title, it.line, it.unavailable)
                }
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    /** The Venue strip's lines (sites/venues): the summary, each Nearby state for each noun, each option line, its headings. */
    private fun venueTexts(): List<AppText> {
        val option = VenueOption("at://venue/nw", "Northwest Aquatics", persistentListOf("pool", "ice_rink"))
        val field = VenueField(chosen = option)
        return VenueNoun.entries.flatMap { noun ->
            VenueNearby.entries.flatMap { nearby ->
                val shown = field.copy(noun = noun, nearby = nearby)
                listOfNotNull(VenueStripTexts.nearbyTitle(shown), VenueStripTexts.nearbyLine(shown))
            }
        } +
            listOf(
                VenueStripTexts.summary(field),
                VenueStripTexts.summary(field.copy(matchingOff = true)),
                VenueStripTexts.summary(VenueField()),
                VenueStripTexts.line(option.copy(trackStart = true), UnitSystem.Metric),
                VenueStripTexts.line(option.copy(sessions = 14), UnitSystem.Metric),
                VenueStripTexts.line(option.copy(distance = 950), UnitSystem.Imperial),
                VenueStripTexts.line(option.copy(facilities = persistentListOf()), UnitSystem.Metric),
                VenueStripTexts.title,
                VenueStripTexts.none,
                VenueStripTexts.search,
                VenueStripTexts.searchHint,
                VenueStripTexts.yoursTitle,
                VenueStripTexts.nearTitle,
                VenueStripTexts.noResults,
                VenueStripTexts.useLocation,
            )
    }

    /** The Crag strip's lines (sites/crags): each source, each option line, its headings. */
    private fun cragTexts(): List<AppText> {
        val track = CragOption("at://crag/left", "Left Flank", distance = 40, fromTrack = true)
        val near = CragOption("at://crag/driveby", "Drive-By Crag", distance = 310)
        return CragSource.entries.map { CragStripTexts.summary(CragField(chosen = track, source = it)) } +
            CragStripTexts.summary(CragField()) +
            listOfNotNull(
                CragStripTexts.line(track, UnitSystem.Metric),
                CragStripTexts.line(near, UnitSystem.Imperial),
                CragStripTexts.title,
                CragStripTexts.none,
                CragStripTexts.search,
                CragStripTexts.searchHint,
                CragStripTexts.nearbyTitle,
                CragStripTexts.yoursTitle,
                CragStripTexts.noResults,
            )
    }

    /** The Routes strip's and tick sheet's texts (climbing/route-ticks). */
    private fun tickTexts(): List<AppText> {
        val sheets = listOf(EditActivitySamples.tickSheetNew, EditActivitySamples.tickSheetExisting, EditActivitySamples.tickSheetBoulder)
        val add = EditActivitySamples.ticksAdding
        return sheets.flatMap { sheet ->
            listOfNotNull(
                sheet.title,
                sheet.line(UnitSystem.Metric),
                sheet.line(UnitSystem.Imperial),
                sheet.confirmLabel,
                sheet.feltGiven,
            ) + sheet.choices.flatMap { listOf(it.label, it.meaning) }
        } +
            EditActivitySamples.ticksField.ticks.flatMap { listOf(it.name, it.line) } +
            listOfNotNull(
                TicksTexts.summary(EditActivitySamples.ticksField),
                TicksTexts.summary(TicksField()),
                TicksTexts.noteCount("Clipped"),
                add.add?.cragTitle,
                TicksTexts.title,
                TicksTexts.add,
                TicksTexts.addTitle,
                TicksTexts.search,
                TicksTexts.searchHint,
                TicksTexts.noResults,
                TicksTexts.missing,
                TicksTexts.result,
                TicksTexts.felt,
                TicksTexts.feltEasier,
                TicksTexts.feltHarder,
                TicksTexts.note,
                TicksTexts.remove,
                TicksTexts.unlisted,
            ) +
            add.add?.bands.orEmpty().map { it.heading }
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
