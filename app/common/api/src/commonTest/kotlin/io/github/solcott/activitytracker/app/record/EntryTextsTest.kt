package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

/** What a manual entry's fields say (record/manual-entry). */
class EntryTextsTest {
    /** 52:30 from 7:10 AM on December 25, 2026 in Denver, opened the day after. */
    private val start = 1_798_207_800L
    private val fields =
        EntryFields(
            date = LocalDate(2026, 12, 25),
            hour = 7,
            minute = 10,
            startSeconds = start,
            utcOffsetMinutes = -420,
            today = LocalDate(2026, 12, 26),
            durationSeconds = 3_150,
            distanceMeters = 10_200,
        )

    private fun rate(sport: String, units: UnitSystem) = StatText.rate(sport, 10_200.0, 3_150, units)?.value

    private fun time(seconds: Long) = AppText.Time(seconds, -420)

    @Test
    fun theEndAndPaceFollowTheSportAndUnits() {
        val ends = AppText.named("entry_ends", time(start + 3_150))
        for (units in UnitSystem.entries) {
            for (sport in listOf(Sport.RUN, Sport.RIDE)) {
                val rate = checkNotNull(rate(sport, units))
                assertEquals(AppText.dotted(ends, rate), EntryTexts.endsLine(fields.copy(rate = rate, units = units)))
            }
        }
        assertEquals(ends, EntryTexts.endsLine(fields.copy(rate = rate(Sport.YOGA, UnitSystem.Metric))))
        assertEquals(AppText.named("entry_ends_now"), EntryTexts.endsLine(fields.copy(endsNow = true, durationSeconds = 0)))
        assertNull(EntryTexts.endsLine(fields.copy(durationSeconds = 0)))
    }

    @Test
    fun theStripsReadTheDayTheTimesAndTheFigures() {
        assertEquals(
            AppText.dotted(AppText.named("start_yesterday"), AppText.range(time(start), time(start + 3_150))),
            EntryTexts.whenSummary(fields),
        )
        val pace = checkNotNull(rate(Sport.RUN, UnitSystem.Imperial))
        assertEquals(
            AppText.dotted(StatText.distance(10_200.0, UnitSystem.Imperial), AppText.written("52:30"), pace),
            EntryTexts.figuresSummary(fields.copy(units = UnitSystem.Imperial, rate = pace)),
        )
        assertEquals(AppText.written("52:30"), EntryTexts.figuresSummary(fields.copy(distanceMeters = null)))
        val unreadable = EntryFields(unreadable = true)
        assertEquals(AppText.named("entry_unreadable"), EntryTexts.whenSummary(unreadable))
        assertEquals(AppText.named("entry_unreadable"), EntryTexts.figuresSummary(unreadable))
        assertNull(unreadable.blocked, "figures that can't be read hold nothing back")
    }

    @Test
    fun theSaveBarNamesWhatToCheck() {
        assertNull(fields.blocked)
        assertEquals(EntryTexts.needsDuration, fields.copy(durationSeconds = 0, needsDuration = true).blocked)
        val wrong = EntryFigureField(problem = EntryTexts.maxBelowAverage)
        val two = fields.copy(startProblem = EntryTexts.startInFuture, maxHeartRate = wrong)
        val names = AppText.named("text_and_pair", AppText.named("entry_name_start"), AppText.named("entry_name_max_heart_rate"))
        assertEquals(AppText.named("entry_check", names), two.blocked)
        assertEquals(AppText.named("entry_check_many"), two.copy(distance = wrong, calories = wrong).blocked)
    }
}
