package io.github.solcott.activitytracker.app.ui

import io.github.solcott.activitytracker.app.record.LengthCheck
import io.github.solcott.activitytracker.app.record.LengthsSamples
import io.github.solcott.activitytracker.app.record.LengthsTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.activity.LengthMiscount
import kotlin.test.Test
import kotlin.test.assertTrue

/** Every string the length editor's texts choose exists (feed/length-editor; dev/shared-display-text). */
class LengthsTextNamesTest {
    @Test
    fun everyTextNamesAString() {
        val fields = with(LengthsSamples) { listOf(toCheck, good, many, corrected, wrongPool, unreadable) }
        val sheets = with(LengthsSamples) { listOf(sheetOpened, sheetRemoved, sheetSelecting) }
        val fixes = LengthMiscount.Fix.entries
        val texts =
            fields.flatMap { listOfNotNull(LengthsTexts.summary(it), LengthsTexts.all(it), LengthsTexts.recorded(it), it.blocked) } +
                fixes
                    .map { LengthCheck(3, 4, it, 30, nextSeconds = 12.takeIf { _ -> it == LengthMiscount.Fix.Join }) }
                    .flatMap { listOf(it.title, it.reason, it.action, it.spokenAction) } +
                sheets.flatMap { sheet ->
                    val hinted = fixes.map { sheet.rows.first().copy(hint = it) } + sheet.rows.first().copy(stroke = null)
                    sheet.strokes.map { it.name } +
                        sheet.selectedText +
                        (sheet.rows + hinted).flatMap { row ->
                            listOfNotNull(row.numberText, row.name, row.note, row.time, row.strokesText, row.spoken) +
                                row.actions.map { it.name }
                        }
                } +
                with(LengthsTexts) {
                    listOf(
                        title,
                        pool,
                        checkThese,
                        allSummary,
                        restore,
                        restoreSpoken,
                        selectSeveral,
                        stopSelecting,
                        changeStroke,
                        splitNote,
                    )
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
