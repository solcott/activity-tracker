package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveRecorded
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTankRecorded
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.CombinedActivity
import io.github.solcott.activitytracker.lexicon.app.RecordedStart
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TypedDiveFigure
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import io.github.solcott.activitytracker.lexicon.app.TypedTankFigure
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

    // A recorded dive (feed/dive-editor)

    private val air = ActivityDiveGas(21, helium = 0)
    private val ean32 = ActivityDiveGas(32, helium = 0)

    private fun line(dive: ActivityDive) = line(run.copy(sport = Sport.DIVE, distance = null, calories = null, dive = dive))

    private fun added(vararg names: AppText) = AppText.named("typed_added", AppText.prose(names.toList())!!)

    private val numberEdited = AppText.named("typed_dive_number_recorded", AppText.written("14"))

    /** Another viewer: the number was edited, what the computer said, and that the visibility was added. */
    @Test
    fun aCorrectedNumberAndAnAddedVisibilitySaySo() {
        val dive =
            ActivityDive(
                diveNumber = 212,
                visibility = 2_500,
                typedFigures = listOf(TypedDiveFigure.DIVE_NUMBER, TypedDiveFigure.VISIBILITY),
                recorded = ActivityDiveRecorded(diveNumber = 14),
            )
        assertEquals(AppText.sentences(listOf(numberEdited, added(AppText.named("typed_first_visibility")))), line(dive))
        val replaced = dive.copy(recorded = ActivityDiveRecorded(visibility = 1_200))
        val sight = AppText.named("typed_dive_visibility")
        assertEquals(AppText.sentences(listOf(sight, added(AppText.named("typed_first_dive_number")))), line(replaced))
        // Some computers write what they don't have as 0.
        val zeros = dive.copy(recorded = ActivityDiveRecorded(diveNumber = 0, visibility = 0))
        assertEquals(added(AppText.named("typed_first_dive_number"), AppText.named("dive_name_visibility")), line(zeros))
    }

    @Test
    fun theWaterAndTanksAreNamedInOrder() {
        val tank = ActivityDiveTank(volume = 5_700, typedFigures = listOf(TypedTankFigure.TANK))
        val filled = ActivityDiveTank(volume = 11_100, startPressure = 200_000, typedFigures = listOf(TypedTankFigure.VOLUME))
        val dive =
            ActivityDive(
                tanks = listOf(filled, tank),
                rmv = 16_600,
                typedFigures = listOf(TypedDiveFigure.MIN_TEMPERATURE, TypedDiveFigure.WATER_TYPE, TypedDiveFigure.RMV),
            )
        val names =
            added(
                AppText.named("typed_first_water_temp"),
                AppText.named("dive_name_water"),
                AppText.named("typed_tank_details", AppText.written("1")),
                AppText.named("dive_name_tank", AppText.written("2")),
            )
        assertEquals(AppText.sentences(listOf(AppText.named("typed_dive_rmv"), names)), line(dive))
        val alone = ActivityDive(tanks = listOf(filled.copy(recorded = ActivityDiveTankRecorded(volume = 11_600))))
        assertEquals(AppText.named("typed_dive_size", AppText.written("1")), line(alone))
    }

    /** The computer left on air: its deco and oxygen figures, when it has some, are for the gas it was set to. */
    @Test
    fun aCorrectedGasSaysWhatTheComputerWasSetTo() {
        fun tank(from: ActivityDiveGas) =
            ActivityDiveTank(gas = ean32, typedFigures = listOf(TypedTankFigure.GAS), recorded = ActivityDiveTankRecorded(gas = from))
        val dive =
            ActivityDive(
                gases = listOf(ean32),
                tanks = listOf(tank(air)),
                typedFigures = listOf(TypedDiveFigure.GASES),
                recorded = ActivityDiveRecorded(gases = listOf(air)),
            )
        val was = DiveText.gasName(21, 0)
        val gas = AppText.named("typed_dive_gas", was)
        assertEquals(gas, line(dive), "no deco figures")
        val deco = AppText.named("typed_dive_deco", was)
        assertEquals(AppText.sentences(listOf(gas, deco)), line(dive.copy(endCns = 12)))
        val ean50 = ActivityDiveGas(50, helium = 0)
        val two = dive.copy(tanks = listOf(tank(air), tank(ean50)), recorded = ActivityDiveRecorded(gases = listOf(air, ean50)))
        val both = AppText.prose(listOf(was, DiveText.gasName(50, 0)))!!
        assertEquals(AppText.named("typed_dive_gases", both), line(two))
    }
}
