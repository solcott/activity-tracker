package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.CombinedActivity
import io.github.solcott.activitytracker.lexicon.app.RecordedStart
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/** What an activity's page says of typed figures (feed/figure-corrections). */
class TypedFigureTextsTest {
    private val at = Instant.parse("2026-12-26T00:41:23Z")
    private val run =
        ActivityRecord(sport = Sport.RUN, startedAt = at, elapsedTime = 2_712, createdAt = at, distance = 8_500, calories = 540)
    private val edited = AppText.named("typed_distance_recorded", StatText.distance(8_200.0, UnitSystem.Metric))

    private fun line(record: ActivityRecord, units: UnitSystem = UnitSystem.Metric) = TypedFigureTexts.line(record, units, TimeZone.UTC)

    @Test fun nothingTypedSaysNothing() = assertNull(line(run))

    @Test
    fun anEditedDistanceNamesTheRecordedOneInTheViewersUnits() {
        val record = run.copy(recordedDistance = 8_200, typedFigures = listOf(TypedFigure.DISTANCE))
        assertEquals(edited, line(record))
        assertEquals(
            AppText.named("typed_distance_recorded", StatText.distance(8_200.0, UnitSystem.Imperial)),
            line(record, UnitSystem.Imperial),
        )
    }

    @Test
    fun addedFiguresAreNamedInOrderTheFirstWithACapital() {
        val record = run.copy(avgPower = 210, typedFigures = listOf(TypedFigure.CALORIES, TypedFigure.AVG_POWER))
        val names = AppText.prose(listOf(AppText.named("typed_first_power"), AppText.named("entry_name_calories")))!!
        assertEquals(AppText.named("typed_added", names), line(record))
        val distance = line(run.copy(typedFigures = listOf(TypedFigure.DISTANCE)))
        assertEquals(AppText.named("typed_added", AppText.named("typed_first_distance")), distance, "with none recorded, it was added")
    }

    @Test
    fun editedAndAddedAreTwoSentences() {
        val record = run.copy(recordedDistance = 8_200, typedFigures = listOf(TypedFigure.DISTANCE, TypedFigure.CALORIES))
        val added = AppText.named("typed_added", AppText.named("typed_first_calories"))
        assertEquals(AppText.sentences(listOf(edited, added)), line(record))
    }

    /** Its members hold what was recorded, and keep it to themselves. */
    @Test
    fun aCombinedActivitysTypedDistanceIsJustEdited() {
        val record =
            run.copy(
                combined = CombinedActivity(members = emptyList()),
                recordedDistance = 8_200,
                typedFigures = listOf(TypedFigure.DISTANCE),
            )
        assertEquals(AppText.named("typed_distance_edited"), line(record))
    }

    /** A mark for a figure the viewer isn't served, or that this version doesn't know, says nothing. */
    @Test
    fun aFigureNotServedIsNotNamed() {
        assertNull(line(run.copy(calories = null, typedFigures = listOf(TypedFigure.CALORIES, "app.other#cadence"))))
    }

    /** feed/length-editor: the recorded distance when that is another one, and none for strokes alone or a combined swim. */
    @Test
    fun editedLengthsNameTheRecordedDistance() {
        val swim = run.copy(sport = Sport.SWIM, distance = 1_550, typedFigures = listOf(TypedFigure.LENGTHS))
        val corrected = swim.copy(recordedDistance = 1_500)
        assertEquals(AppText.named("typed_lengths_recorded", AppText.named("unit_pool_m", AppText.whole(1_500))), line(corrected))
        val yards = TypedFigureTexts.line(corrected.copy(recordedDistance = 1_372), UnitSystem.Imperial, TimeZone.UTC)
        assertEquals(AppText.named("typed_lengths_recorded", AppText.named("unit_pool_yd", AppText.whole(1_500))), yards)
        assertEquals(AppText.named("typed_lengths_edited"), line(swim))
        assertEquals(AppText.named("typed_lengths_edited"), line(swim.copy(recordedDistance = 0)), "none was recorded")
        assertEquals(AppText.named("typed_lengths_edited"), line(corrected.copy(combined = CombinedActivity(members = emptyList()))))
        assertNull(line(corrected.copy(typedFigures = null)), "a viewer not served the lengths is told nothing")
        // Lengths stored narrower than the record: only the streams say so, to whoever is served them.
        val told = TypedFigureTexts.line(corrected.copy(typedFigures = null), UnitSystem.Metric, TimeZone.UTC, lengthsEdited = true)
        assertEquals(line(corrected), told)
    }

    private fun moved(recorded: String?) = run.copy(recordedStart = RecordedStart(at = recorded?.let(Instant::parse)))

    /** feed/time-correction: the recorded time, with its day when that was another one, before any figure. */
    @Test
    fun aCorrectedStartNamesTheRecordedOne() {
        val sameDay = Instant.parse("2026-12-26T07:10:00Z")
        assertEquals(
            AppText.named("typed_time_recorded_at", AppText.Time(sameDay.epochSeconds, null)),
            line(moved("2026-12-26T07:10:00Z")),
        )
        val before = Instant.parse("2026-12-25T23:50:00Z")
        val day = AppText.named("page_start_value", DateText.of(LocalDate(2026, 12, 25)), AppText.Time(before.epochSeconds, null))
        assertEquals(AppText.named("typed_time_recorded_on", day), line(moved("2026-12-25T23:50:00Z")))
        val both = moved(null).copy(recordedDistance = 8_200, typedFigures = listOf(TypedFigure.DISTANCE))
        assertEquals(AppText.sentences(listOf(AppText.named("typed_time_edited"), edited)), line(both))
    }

    @Test
    fun onlyTheZoneIsSaidSo() = assertEquals(AppText.named("typed_zone_edited"), line(run.copy(recordedStart = RecordedStart(at = at))))
}
