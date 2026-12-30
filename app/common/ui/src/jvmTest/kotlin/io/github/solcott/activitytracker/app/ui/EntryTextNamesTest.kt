package io.github.solcott.activitytracker.app.ui

import io.github.solcott.activitytracker.app.record.EntryCorrection
import io.github.solcott.activitytracker.app.record.EntryFields
import io.github.solcott.activitytracker.app.record.EntryFigure
import io.github.solcott.activitytracker.app.record.EntrySamples
import io.github.solcott.activitytracker.app.record.EntryTexts
import io.github.solcott.activitytracker.app.record.StartMoveTexts
import io.github.solcott.activitytracker.app.record.TimeZoneTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Every string a manual entry's fields choose exists (record/manual-entry; dev/shared-display-text). */
class EntryTextNamesTest {
    @Test
    fun everyTextNamesAString() {
        val samples =
            with(EntrySamples) {
                val overnight = run.copy(durationSeconds = 100_000)
                val treadmillOnly = corrected.copy(correction = EntryCorrection(persistentListOf(EntryFigure.Distance)))
                val everyGap = corrected.copy(correction = EntryCorrection(EntryFigure.entries.toImmutableList()))
                val moves =
                    listOf(recording, moved, movedByAmount, wrongAmount, movedFromReset, zoneQuestion, movedTooLate, movedAndCorrected) +
                        listOfNotNull(moved.move, zoneQuestion.move?.copy(zone = null, utcOffsetMinutes = null)).flatMap { move ->
                            listOf(Sport.RIDE, Sport.RUN, Sport.WALK, Sport.HIKE, Sport.SWIM, Sport.DIVE, Sport.ROW).map {
                                moved.copy(move = move.copy(sport = it, shiftSeconds = -move.shiftSeconds))
                            }
                        } +
                        moved.copy(move = moved.move?.copy(shiftSeconds = 30))
                listOf(empty, run, more, imperial, wrong, allWrong, unreadable, overnight, corrected, gaps, treadmillOnly, everyGap) +
                    moves +
                    EntryFigure.entries.map(::onlyWrong)
            }
        val texts =
            samples.flatMap(::fieldTexts) +
                UnitSystem.entries.flatMap { units ->
                    EntryFigure.entries.flatMap { figure ->
                        listOf(EntryTexts.label(figure, units), EntryTexts.spokenLabel(figure, units), EntryTexts.wrong(figure, units))
                    }
                } +
                with(EntryTexts) {
                    listOf(whenTitle, figuresTitle, date, started, chooseDate, chooseStart, duration, hours, minutes, seconds) +
                        listOf(
                            restore,
                            restoreSpoken,
                            optional,
                            more,
                            less,
                            needsDuration,
                            cantSave,
                            startInFuture,
                            wrongDuration,
                            maxBelowAverage,
                        )
                }
        val moveTexts =
            with(StartMoveTexts) {
                listOf(byAmount, byTime, earlier, later, question, restoreSpoken, endsLaterThanNow, tooEarly, wrongAmount) +
                    TimeZoneTexts.label
            }
        val missing =
            (texts + moveTexts).flatMap(::names).distinct().filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    /** One figure marked wrong, so the bar names it. */
    private fun onlyWrong(figure: EntryFigure): EntryFields {
        val field = EntrySamples.run.distance.copy(problem = EntryTexts.wrong(figure, UnitSystem.Metric))
        return with(EntrySamples.run) {
            when (figure) {
                EntryFigure.Distance -> copy(distance = field)
                EntryFigure.ElevationGain -> copy(elevationGain = field)
                EntryFigure.Temperature -> copy(temperature = field)
                EntryFigure.AvgHeartRate -> copy(avgHeartRate = field)
                EntryFigure.MaxHeartRate -> copy(maxHeartRate = field)
                EntryFigure.AvgPower -> copy(avgPower = field)
                EntryFigure.Calories -> copy(calories = field)
            }
        }
    }

    private fun fieldTexts(fields: EntryFields): List<AppText> =
        with(EntryTexts) {
            listOfNotNull(
                day(fields),
                start(fields),
                durationValue(fields),
                endsLine(fields),
                whenSummary(fields),
                figuresSummary(fields),
                keptLine(fields),
                markedLine(fields),
                recordedDistance(fields),
                spokenLabel(EntryFigure.Distance, fields),
                hint(EntryFigure.Calories, fields),
                StartMoveTexts.recorded(fields),
                StartMoveTexts.spoken(started, fields),
                StartMoveTexts.line(fields),
                StartMoveTexts.result(fields),
                fields.move?.let(StartMoveTexts::zone),
                fields.move?.question?.let(StartMoveTexts::moment),
                fields.move?.question?.let(StartMoveTexts::clock),
            ) + listOfNotNull(fields.blocked, fields.rate)
        }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOfNotNull(text.name.takeIf { text.fallback == null }) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
