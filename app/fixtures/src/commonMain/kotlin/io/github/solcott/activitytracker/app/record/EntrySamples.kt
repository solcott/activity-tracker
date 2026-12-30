package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate

/** A manual entry's date and figures (record/manual-entry), as Add activity's card and Edit's two strips draw them. */
object EntrySamples {
    private val today = LocalDate(2026, 6, 1)

    private fun figure(text: String, problem: AppText? = null) = EntryFigureField(textFieldStateOf(text), problem)

    /** A form just opened: it ends now, and Save waits for a duration. */
    val empty: EntryFields
        get() =
            EntryFields(
                date = today,
                hour = 12,
                startSeconds = Instant.parse("2026-06-01T12:00:00Z").epochSeconds,
                today = today,
                endsNow = true,
            )

    /** Yesterday's run, 7:10 to 8:02 AM. */
    val run: EntryFields
        get() =
            empty.copy(
                date = LocalDate(2026, 5, 31),
                hour = 7,
                minute = 10,
                startSeconds = Instant.parse("2026-05-31T07:10:00Z").epochSeconds,
                endsNow = false,
                minutes = textFieldStateOf("52"),
                seconds = textFieldStateOf("30"),
                durationSeconds = 3_150,
                needsDuration = false,
                distance = figure("10.2"),
                elevationGain = figure("84"),
                temperature = figure("16"),
                distanceMeters = 10_200,
                rate = AppText.named("unit_pace_per_km", AppText.written("5:09")),
            )

    /** [run] with More figures open and every figure typed. */
    val more: EntryFields
        get() =
            run.copy(
                avgHeartRate = figure("148"),
                maxHeartRate = figure("172"),
                avgPower = figure("265"),
                calories = figure("640"),
                moreOpen = true,
            )

    /** [more] in miles, feet and °F. */
    val imperial: EntryFields
        get() =
            more.copy(
                units = UnitSystem.Imperial,
                distance = figure("6.34"),
                elevationGain = figure("276"),
                temperature = figure("60.8"),
                rate = AppText.named("unit_pace_per_mi", AppText.written("8:17")),
            )

    /** A start later today and a max heart rate under the average. */
    val wrong: EntryFields
        get() =
            more.copy(
                date = today,
                hour = 18,
                startSeconds = Instant.parse("2026-06-01T18:10:00Z").epochSeconds,
                startProblem = EntryTexts.startInFuture,
                maxHeartRate = figure("120", EntryTexts.maxBelowAverage),
            )

    /** Every figure past its limit, and too long. */
    val allWrong: EntryFields
        get() =
            wrong.copy(
                hours = textFieldStateOf("800"),
                durationSeconds = 0,
                durationProblem = EntryTexts.wrongDuration,
                rate = null,
                distance = figure("20000", EntryTexts.wrong(EntryFigure.Distance, UnitSystem.Metric)),
                elevationGain = figure("200000", EntryTexts.wrong(EntryFigure.ElevationGain, UnitSystem.Metric)),
                temperature = figure("900", EntryTexts.wrong(EntryFigure.Temperature, UnitSystem.Metric)),
                avgHeartRate = figure("5", EntryTexts.wrong(EntryFigure.AvgHeartRate, UnitSystem.Metric)),
                avgPower = figure("9000", EntryTexts.wrong(EntryFigure.AvgPower, UnitSystem.Metric)),
                calories = figure("99999", EntryTexts.wrong(EntryFigure.Calories, UnitSystem.Metric)),
            )

    /** The longest values, ending days later, and what's wrong in a language with long words. */
    val long: EntryFields
        get() =
            more.copy(
                hours = textFieldStateOf("719"),
                minutes = textFieldStateOf("59"),
                seconds = textFieldStateOf("59"),
                durationSeconds = 2_591_999,
                distance = figure("9999.99"),
                elevationGain = figure("99999"),
                maxHeartRate =
                    figure(
                        "120",
                        AppText.written("Die maximale Herzfrequenz muss mindestens so hoch wie die durchschnittliche Herzfrequenz sein"),
                    ),
                calories = figure("99999", AppText.written("Geben Sie einen Kalorienverbrauch zwischen 1 und 50.000 Kilokalorien ein")),
                distanceMeters = 9_999_990,
                rate = AppText.written("Durchschnittsgeschwindigkeit 13,9 Kilometer pro Stunde"),
            )

    /** Offline, or a failed read: both strips say so and don't open. */
    val unreadable: EntryFields
        get() = EntryFields(unreadable = true)

    /** Yesterday's dive with [dive] in its strip (feed/dive-editor): no temperature here, nor a distance or climb while they're empty. */
    fun dive(dive: DiveField = DiveSamples.twoTanks): EntryFields =
        run.copy(
            minutes = textFieldStateOf("48"),
            seconds = textFieldStateOf("0"),
            durationSeconds = 2_880,
            distance = figure(""),
            elevationGain = figure(""),
            temperature = dive.waterTemp,
            distanceMeters = null,
            rate = null,
            offered =
                (EntryFigure.entries - setOf(EntryFigure.Distance, EntryFigure.ElevationGain, EntryFigure.Temperature)).toImmutableList(),
            dive = dive,
        )

    /** Yesterday's swim with [pool] in its strip (record/manual-entry), its distance what its lengths come to. */
    fun swim(pool: PoolField = PoolSamples.yards, units: UnitSystem = UnitSystem.Metric): EntryFields {
        val meters = pool.count?.let { pool.pool?.meters(it) }
        return run.copy(
            minutes = textFieldStateOf("32"),
            seconds = textFieldStateOf("30"),
            durationSeconds = SWIM_SECONDS,
            distance = figure(""),
            elevationGain = figure(""),
            distanceMeters = meters,
            rate = meters?.let { StatText.rate(Sport.SWIM, it.toDouble(), SWIM_SECONDS, units)?.value },
            units = units,
            pool = pool.copy(units = units),
        )
    }

    /** A treadmill run corrected from 8.2 to 8.5 km, its calories added (feed/figure-corrections). */
    val corrected: EntryFields
        get() =
            empty.copy(
                endsNow = false,
                durationSeconds = 2_712,
                needsDuration = false,
                distance = figure("8.5"),
                calories = figure("540"),
                distanceMeters = 8_500,
                rate = AppText.named("unit_pace_per_km", AppText.written("5:19")),
                correction =
                    EntryCorrection(
                        persistentListOf(
                            EntryFigure.Distance,
                            EntryFigure.ElevationGain,
                            EntryFigure.Temperature,
                            EntryFigure.AvgPower,
                            EntryFigure.Calories,
                        ),
                        recordedDistance = 8_200,
                    ),
            )

    /** A GPS ride recorded without a heart rate strap: only what its device left out. */
    val gaps: EntryFields
        get() =
            corrected.copy(
                durationSeconds = 6_130,
                distance = figure("42.3"),
                calories = figure(""),
                distanceMeters = 42_300,
                rate = AppText.named("unit_speed_kmh", AppText.written("24.8")),
                correction = EntryCorrection(persistentListOf(EntryFigure.AvgHeartRate, EntryFigure.MaxHeartRate, EntryFigure.Calories)),
            )

    /** A corrected distance that was cleared, which it can't be. */
    val correctedWrong: EntryFields
        get() =
            corrected.copy(
                distance = figure("", EntryTexts.wrong(EntryFigure.Distance, UnitSystem.Metric)),
                distanceMeters = null,
                rate = null,
            )

    /** A recording whose charts couldn't be read: its one strip says so. */
    val unreadableRecording: EntryFields
        get() = EntryFields(unreadable = true, correction = EntryCorrection())

    /** 32:30. */
    private const val SWIM_SECONDS = 1_950L

    /** A morning ride as it was recorded, every figure from its device: only its start can be corrected (feed/time-correction). */
    val recording: EntryFields
        get() =
            empty.copy(
                date = LocalDate(2026, 5, 31),
                hour = 0,
                minute = 10,
                startSeconds = RECORDED,
                utcOffsetMinutes = DENVER,
                endsNow = false,
                durationSeconds = 5_890,
                needsDuration = false,
                correction = EntryCorrection(),
                move = StartMove(sport = Sport.RIDE, elapsedSeconds = 6_126, utcOffsetMinutes = DENVER, zones = zones),
            )

    /** [recording] moved 7 hours later, to 7:10 AM. */
    val moved: EntryFields
        get() =
            recording.copy(
                hour = 7,
                startSeconds = RECORDED + SEVEN_HOURS,
                move = recording.move?.copy(recorded = ShownStart(RECORDED, DENVER), shiftSeconds = SEVEN_HOURS),
            )

    /** [moved] by an amount instead of a time. */
    val movedByAmount: EntryFields
        get() = moved.copy(move = moved.move?.copy(byAmount = true, hours = textFieldStateOf("7"), minutes = textFieldStateOf("0")))

    /** An amount no clock is off by. */
    val wrongAmount: EntryFields
        get() =
            movedByAmount.copy(startProblem = StartMoveTexts.wrongAmount, move = movedByAmount.move?.copy(hours = textFieldStateOf("120")))

    /** [recording] on a clock that reset to 2000, moved to where it belongs: thousands of days. */
    val movedFromReset: EntryFields
        get() {
            val reset = Instant.parse("2000-01-01T07:10:37Z").epochSeconds
            return moved.copy(
                move = moved.move?.copy(recorded = ShownStart(reset, -420), shiftSeconds = RECORDED + SEVEN_HOURS - reset),
            )
        }

    /** A run recorded at 9:00 AM in Denver that was in Tokyo: the zone is picked, and which was right is asked. */
    val zoneQuestion: EntryFields
        get() {
            val at = Instant.parse("2026-05-31T15:00:00Z").epochSeconds
            val moment = ShownStart(at, TOKYO)
            return recording.copy(
                date = LocalDate(2026, 6, 1),
                hour = 0,
                minute = 0,
                startSeconds = at,
                utcOffsetMinutes = TOKYO,
                move =
                    StartMove(
                        sport = Sport.RUN,
                        elapsedSeconds = 3_000,
                        recorded = ShownStart(at, DENVER),
                        zone = zones.last(),
                        utcOffsetMinutes = TOKYO,
                        zones = zones,
                        question = ZoneQuestion(moment, ShownStart(at - FIFTEEN_HOURS, TOKYO), keepsClock = false),
                    ),
            )
        }

    /** [moved] to later today, so it would end after now. */
    val movedTooLate: EntryFields
        get() =
            moved.copy(
                date = today,
                hour = 11,
                startSeconds = Instant.parse("2026-06-01T17:10:37Z").epochSeconds,
                startProblem = StartMoveTexts.endsLaterThanNow,
            )

    /** [corrected] with its start to correct too: both strips. */
    val movedAndCorrected: EntryFields
        get() = moved.copy(correction = corrected.correction, distance = figure("8.5"), distanceMeters = 8_500, rate = corrected.rate)

    /** A recording whose charts couldn't be read, but whose start still can be corrected. */
    val movableUnreadable: EntryFields
        get() = moved.copy(unreadable = true)

    private val zones =
        persistentListOf(
            TimeZoneOption("America/Cancun", "UTC-05:00"),
            TimeZoneOption("America/Denver", "UTC-06:00"),
            TimeZoneOption("Asia/Tokyo", "UTC+09:00"),
        )

    /** 12:10:37 AM in Denver on May 31. */
    private val RECORDED = Instant.parse("2026-05-31T06:10:37Z").epochSeconds
    private const val SEVEN_HOURS = 25_200L
    private const val FIFTEEN_HOURS = 54_000L
    private const val DENVER = -360
    private const val TOKYO = 540
}
