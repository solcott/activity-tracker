package io.github.solcott.activitytracker.app.ui

import io.github.solcott.activitytracker.app.record.SetEntry
import io.github.solcott.activitytracker.app.record.SetSheet
import io.github.solcott.activitytracker.app.record.SetsField
import io.github.solcott.activitytracker.app.record.SetsSamples
import io.github.solcott.activitytracker.app.record.SetsTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.collections.immutable.toImmutableList

/** Every string the set editor's texts choose exists (feed/set-editor; dev/shared-display-text). */
class SetsTextNamesTest {
    @Test
    fun everyTextNamesAString() {
        val fields = listOf(SetsSamples.none, SetsSamples.three, SetsSamples.circuit, SetsSamples.longNames, SetsSamples.unreadable)
        val sheets = with(SetsSamples) { listOf(sheet, sheetNew, sheetRecorded, sheetTimed, sheetWrong) }
        val pickers = with(SetsSamples) { listOf(picker, picker.copy(changing = true)) }
        val texts =
            fields.flatMap(::fieldTexts) +
                sheets.flatMap { listOf(it, it.copy(timed = !it.timed, canConfirm = false)) }.flatMap(::sheetTexts) +
                pickers.flatMap { picker -> listOf(picker.title) + (picker.recent + picker.all).flatMap { listOf(it.name, it.line) } } +
                with(SetsTexts) {
                    listOf(title, addExercise, changeExercise, removeExercise, addSet, full, reps, time, timeHint, setNumber, recorded) +
                        listOf(search, searchHint, recent, allExercises, category, noResults, exercise(null, null)) +
                        UnitSystem.entries.map(::weight)
                }
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun fieldTexts(field: SetsField): List<AppText> =
        UnitSystem.entries.flatMap { units ->
            listOf(SetsTexts.summary(field.copy(units = units))) + field.rows.flatMap { listOf(it.name, it.summary(units)) }
        }

    private fun sheetTexts(sheet: SetSheet): List<AppText> {
        val wrong: List<(SetEntry) -> SetEntry> =
            listOf({ it.copy(repsWrong = true) }, { it.copy(timeWrong = true) }, { it.copy(weightWrong = true) })
        return listOfNotNull(sheet.title, sheet.confirmLabel, sheet.copies, sheet.problem, sheet.needs) +
            wrong.mapNotNull { mark -> sheet.copy(sets = sheet.sets.map(mark).toImmutableList()).problem } +
            sheet.sets.flatMap { set ->
                listOfNotNull(set.recordedTime, set.recordedLabel, set.repsLabel, set.timeLabel, set.removeLabel) +
                    UnitSystem.entries.map(set::weightLabel)
            }
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            // An exercise is an open set, so one with no string of its own reads as its token (the fallback).
            is AppText.Named -> listOfNotNull(text.name.takeIf { text.fallback == null }) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
