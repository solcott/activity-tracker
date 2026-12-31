package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.DayText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.DistanceFieldValue
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_HOUR
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone
import kotlinx.datetime.toLocalDateTime

/** A figure a manual entry may have beside its duration (record/manual-entry). */
enum class EntryFigure {
    Distance,
    ElevationGain,
    Temperature,
    AvgHeartRate,
    MaxHeartRate,
    AvgPower,
    Calories,
}

/**
 * What of a recording's figures its athlete may type (feed/figure-corrections): only [figures], in order, never its duration. While its
 * distance as typed isn't the one the device recorded, [recordedDistance] is that one, in meters, to restore.
 */
@Immutable data class EntryCorrection(val figures: ImmutableList<EntryFigure> = persistentListOf(), val recordedDistance: Long? = null)

/** One figure's field: its [text] as typed, in the form's units, and why it can't be saved so ([problem]), else null. */
@Immutable data class EntryFigureField(val text: TextFieldState = textFieldStateOf(""), val problem: AppText? = null)

/**
 * When a manual entry happened and its figures, as the activity forms edit them (record/manual-entry): Add activity's figures card, and
 * Edit activity's When and Figures strips. The date and times are on the entry's own clock ([utcOffsetMinutes]). Everything goes to
 * [eventSink], which the fields' holder fills.
 */
@Immutable
data class EntryFields(
    /** The day and time of day it started, as the pickers show them. */
    val date: LocalDate = EPOCH,
    val hour: Int = 0,
    val minute: Int = 0,
    /** The start to the second, since 1970. */
    val startSeconds: Long = 0,
    val utcOffsetMinutes: Int = 0,
    /** Today on the entry's clock: the last day the date picker offers. */
    val today: LocalDate = EPOCH,
    /** A new entry whose date and start weren't picked: it ends when it's saved. */
    val endsNow: Boolean = false,
    /** Why the start can't be saved; null when it can. */
    val startProblem: AppText? = null,
    val hours: TextFieldState = textFieldStateOf(""),
    val minutes: TextFieldState = textFieldStateOf(""),
    val seconds: TextFieldState = textFieldStateOf(""),
    /** The three together, carried over; 0 while there is none. */
    val durationSeconds: Long = 0,
    val durationProblem: AppText? = null,
    /** Save waits for a duration: every activity has one. */
    val needsDuration: Boolean = durationSeconds == 0L && durationProblem == null,
    val distance: EntryFigureField = EntryFigureField(),
    val elevationGain: EntryFigureField = EntryFigureField(),
    val temperature: EntryFigureField = EntryFigureField(),
    val avgHeartRate: EntryFigureField = EntryFigureField(),
    val maxHeartRate: EntryFigureField = EntryFigureField(),
    val avgPower: EntryFigureField = EntryFigureField(),
    val calories: EntryFigureField = EntryFigureField(),
    val distanceMeters: Long? = null,
    /** The pace or speed that follows ("5:09 /km"); null without a distance, or for a sport that has neither. */
    val rate: AppText? = null,
    val units: UnitSystem = UnitSystem.Metric,
    /** More figures is open. */
    val moreOpen: Boolean = false,
    /**
     * The figures couldn't be read, or whether it's a manual entry couldn't: the strips say so and can't open, but for the When strip of a
     * recording that still can be moved ([move]).
     */
    val unreadable: Boolean = false,
    /** Set for a recording, of which only some figures can change; null for a manual entry, all of which can. */
    val correction: EntryCorrection? = null,
    /** What a manual entry's form offers of [EntryFigure], in order: for a dive, no temperature, and no distance or climb while empty. */
    val offered: ImmutableList<EntryFigure> = EntryFigure.entries.toImmutableList(),
    /** The Dive strip of a dive typed by hand (feed/dive-editor), whose water temperature is the [temperature]; null when not offered. */
    val dive: DiveField? = null,
    /** The Pool strip of a pool swim typed by hand, whose lengths may give the distance ([locksDistance]); null when not offered. */
    val pool: PoolField? = null,
    /** How a recording's start is corrected (feed/time-correction); null for a manual entry and for a combined activity. */
    val move: StartMove? = null,
    val eventSink: (EntryEvent) -> Unit = {},
) {
    /** Whether the form takes a duration, and with it a start: a manual entry's, never a recording's. */
    val offersTimes: Boolean
        get() = correction == null

    /** Whether Edit has the When strip: a manual entry's date and start, or the move of a recording. */
    val offersWhen: Boolean
        get() = offersTimes || move != null

    /** Whether the When strip can't be opened. */
    val whenUnreadable: Boolean
        get() = unreadable && move == null

    /** Whether Edit has the Figures strip: a recording whose every figure its device wrote has nothing to type. */
    val offersFigures: Boolean
        get() = unreadable || correction?.figures?.isEmpty() != true

    /** The figures the form offers, in order. */
    val figures: List<EntryFigure>
        get() = correction?.figures ?: offered

    /** The distance is what the lengths in the pool come to, so it's shown and not typed. */
    val locksDistance: Boolean
        get() = pool?.givesDistance == true

    /** Whether [figure] is one of [figures]: a list of enums can't reach Swift. */
    fun offers(figure: EntryFigure): Boolean = figure in figures

    fun field(figure: EntryFigure): EntryFigureField =
        when (figure) {
            EntryFigure.Distance -> distance
            EntryFigure.ElevationGain -> elevationGain
            EntryFigure.Temperature -> temperature
            EntryFigure.AvgHeartRate -> avgHeartRate
            EntryFigure.MaxHeartRate -> maxHeartRate
            EntryFigure.AvgPower -> avgPower
            EntryFigure.Calories -> calories
        }

    /** From its start to its end; a recording's duration is its moving time. */
    internal val spanSeconds: Long
        get() = move?.elapsedSeconds ?: durationSeconds

    /** The duration in whole hours, and the minutes and seconds left over, for a picker of the three. */
    val wholeHours: Int
        get() = (durationSeconds / SECONDS_PER_HOUR).toInt()

    val minutesLeft: Int
        get() = (durationSeconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE).toInt()

    val secondsLeft: Int
        get() = (durationSeconds % SECONDS_PER_MINUTE).toInt()

    /** Every field can be saved as typed. An entry that couldn't be read is left as it is, so it holds nothing back. */
    val complete: Boolean
        get() = blocked == null

    /** A field holds something it can't take, beyond a duration not entered yet. */
    val hasProblem: Boolean
        get() = !whenUnreadable && EntryTexts.check(this) != null

    /** Why Save waits: "Check the start time and heart rate", or "Enter a duration to save"; null when it doesn't. */
    val blocked: AppText?
        get() = if (whenUnreadable) null else EntryTexts.check(this) ?: EntryTexts.needsDuration.takeIf { needsDuration }

    companion object {
        /** The first day the date picker offers. */
        val EPOCH: LocalDate = LocalDate(1970, 1, 1)

        /** The longest duration, 720 hours. */
        const val MAX_HOURS: Int = 720
        const val MAX_SECONDS: Long = 2_592_000

        /** 10,000 km. */
        const val MAX_DISTANCE_M: Long = 10_000_000
        const val MAX_ELEVATION_M: Long = 100_000

        /** Tenths of a degree Celsius either side of zero: 100 °C. */
        const val MAX_TEMPERATURE: Long = 1_000
        const val MIN_HEART_RATE: Long = 20
        const val MAX_HEART_RATE: Long = 300
        const val MAX_POWER: Long = 5_000
        const val MAX_CALORIES: Long = 50_000
    }
}

sealed interface EntryEvent {
    data class DatePicked(val date: LocalDate) : EntryEvent

    data class TimePicked(val hour: Int, val minute: Int) : EntryEvent

    /** Sets the hours, minutes and seconds together, as a picker of the three does. */
    data class DurationPicked(val seconds: Long) : EntryEvent

    /** Shows and reads the figures in [value]; figures as stored are shown again in it, typed ones keep their digits. */
    data class UnitsChanged(val value: UnitSystem) : EntryEvent

    data class MoreChanged(val open: Boolean) : EntryEvent

    /** Puts back the distance the device recorded ([EntryCorrection.recordedDistance]). */
    data object RestoreDistance : EntryEvent

    /** Puts back the start and time zone the device recorded ([StartMove.recorded]). */
    data object RestoreStart : EntryEvent

    /** Moves a recording by an amount, or back to picking its date and time ([StartMove.byAmount]). */
    data class ByAmountChanged(val value: Boolean) : EntryEvent

    data class LaterChanged(val value: Boolean) : EntryEvent

    /** The zone a recording happened in; a [TimeZoneOption.id]. */
    data class ZonePicked(val id: String) : EntryEvent

    /** The answer to [StartMove.question]. */
    data class KeepsClockChanged(val value: Boolean) : EntryEvent
}

/** What a manual entry's fields say (record/manual-entry), for the shared and the native forms. */
@Suppress("TooManyFunctions") // One per line and field, so both UIs say each the same.
object EntryTexts {
    /** The strips' titles, which the save bar names a change by too. */
    val whenTitle: AppText = AppText.named("entry_when")
    val figuresTitle: AppText = AppText.named("entry_figures")
    val date: AppText = AppText.named("entry_date")
    val started: AppText = AppText.named("entry_started")
    val chooseDate: AppText = AppText.named("entry_choose_date")
    val chooseStart: AppText = AppText.named("entry_choose_start")
    val duration: AppText = AppText.named("entry_duration")
    val hours: AppText = AppText.named("entry_hours")
    val minutes: AppText = AppText.named("entry_minutes")
    val seconds: AppText = AppText.named("entry_seconds")
    val optional: AppText = AppText.named("entry_optional")

    /** What [figure]'s empty field reads: "Optional", but nothing for a distance the device recorded, which can't be left out. */
    fun hint(figure: EntryFigure, fields: EntryFields): AppText? = optional.takeUnless {
        figure == EntryFigure.Distance && fields.correction?.recordedDistance != null
    }

    val more: AppText = AppText.named("entry_more")
    val less: AppText = AppText.named("entry_less")
    val needsDuration: AppText = AppText.named("manual_publish_needs_duration")

    /** The save bar's first line while a field can't be saved, over what to check. */
    val cantSave: AppText = AppText.named("entry_cant_save")

    /** A figure's label with its unit: "Distance (km)". */
    fun label(figure: EntryFigure, units: UnitSystem): AppText {
        val imperial = units == UnitSystem.Imperial
        return AppText.named(
            when (figure) {
                EntryFigure.Distance -> if (imperial) "manual_distance_label_mi" else "manual_distance_label_km"
                EntryFigure.ElevationGain -> if (imperial) "entry_elevation_ft" else "entry_elevation_m"
                EntryFigure.Temperature -> if (imperial) "manual_temperature_label_f" else "manual_temperature_label_c"
                EntryFigure.AvgHeartRate -> "entry_avg_heart_rate"
                EntryFigure.MaxHeartRate -> "entry_max_heart_rate"
                EntryFigure.AvgPower -> "entry_avg_power"
                EntryFigure.Calories -> "entry_calories"
            },
        )
    }

    /** What a screen reader calls it, the unit in full: "Distance in kilometers". */
    fun spokenLabel(figure: EntryFigure, units: UnitSystem): AppText {
        val imperial = units == UnitSystem.Imperial
        return AppText.named(
            when (figure) {
                EntryFigure.Distance -> if (imperial) "entry_spoken_distance_mi" else "entry_spoken_distance_km"
                EntryFigure.ElevationGain -> if (imperial) "entry_spoken_elevation_ft" else "entry_spoken_elevation_m"
                EntryFigure.Temperature -> if (imperial) "entry_spoken_temperature_f" else "entry_spoken_temperature_c"
                EntryFigure.AvgHeartRate -> "entry_spoken_avg_heart_rate"
                EntryFigure.MaxHeartRate -> "entry_spoken_max_heart_rate"
                EntryFigure.AvgPower -> "entry_spoken_avg_power"
                EntryFigure.Calories -> "entry_spoken_calories"
            },
        )
    }

    /** The date field's value beside today: "Yesterday", "June 13". */
    fun day(fields: EntryFields): AppText = DayText.day(fields.date, fields.today)

    /** The start field's value: its time of day on the entry's clock. */
    fun start(fields: EntryFields): AppText = time(fields, fields.startSeconds)

    /** The duration as a line: "52:30". */
    fun durationValue(fields: EntryFields): AppText = AppText.written(StatText.duration(fields.durationSeconds))

    /**
     * Under the fields, when it ends and its pace or speed: "Ends 8:02 AM · 5:09 /km", or "Ends now" for an entry that ends as it's saved,
     * then that its lengths give its distance; null with nothing to say, and for a recording.
     */
    fun endsLine(fields: EntryFields): AppText? {
        if (!fields.offersTimes) return null
        val ends =
            when {
                fields.endsNow -> AppText.named("entry_ends_now")
                fields.durationSeconds == 0L -> null
                else -> AppText.named("entry_ends", end(fields))
            }
        val line = AppText.dotted(listOfNotNull(ends, fields.rate))
        return when {
            !fields.locksDistance -> line
            line == null -> AppText.named("pool_gives_distance")
            else -> AppText.named("pool_gives_distance_after", line)
        }
    }

    /** The distance its lengths give, in the label's unit: "1.46". */
    fun distanceValue(fields: EntryFields): AppText =
        AppText.written(
            fields.distanceMeters?.let { DistanceFieldValue.format(it.toDouble(), fields.units, 2, trimZeros = false) }.orEmpty(),
        )

    /** The closed When strip: "Yesterday · 7:10 AM – 8:02 AM", or that it couldn't be loaded. */
    fun whenSummary(fields: EntryFields): AppText {
        if (fields.whenUnreadable) return AppText.named("entry_unreadable")
        val times = if (fields.spanSeconds == 0L) start(fields) else AppText.range(start(fields), end(fields))
        return AppText.dotted(day(fields), times)
    }

    /** Under a recording's corrected distance: "Recorded 8.2 km"; null while it's as recorded. */
    fun recordedDistance(fields: EntryFields): AppText? = recorded(fields)?.let { AppText.named("entry_recorded_distance", it) }

    private fun recorded(fields: EntryFields): AppText? =
        fields.correction?.recordedDistance?.let { StatText.distance(it.toDouble(), fields.units) }

    /** The button beside it, and what a screen reader calls it: "Restore the recorded distance". */
    val restore: AppText = AppText.named("entry_restore")
    val restoreSpoken: AppText = AppText.named("entry_restore_spoken")

    /**
     * What a screen reader calls [figure]'s field on this form: a corrected distance with the recorded one after it, or that it's from the
     * lengths.
     */
    fun spokenLabel(figure: EntryFigure, fields: EntryFields): AppText {
        val label = spokenLabel(figure, fields.units)
        val recorded = if (figure == EntryFigure.Distance) recorded(fields) else null
        return when {
            recorded != null -> AppText.named("entry_spoken_recorded", label, recorded)
            figure == EntryFigure.Distance && fields.locksDistance -> AppText.named("pool_spoken_distance", label)
            else -> label
        }
    }

    /**
     * Under a recording's fields, why the others aren't there: "Your device recorded the duration and heart rate, so those stay as they
     * are."; null for a manual entry.
     */
    fun keptLine(fields: EntryFields): AppText? {
        val offered = fields.correction?.figures ?: return null
        val kept = EntryFigure.entries - offered.toSet()
        val heartRates = setOf(EntryFigure.AvgHeartRate, EntryFigure.MaxHeartRate)
        val names =
            if (kept.containsAll(heartRates)) {
                kept.filter { it != EntryFigure.MaxHeartRate }.map { if (it in heartRates) "entry_name_heart_rate" else name(it) }
            } else {
                kept.map(::name)
            }
        return when {
            names.isEmpty() -> AppText.named("entry_kept_duration")
            names.size >= MAX_NAMED -> AppText.named("entry_kept_rest")
            else ->
                AppText.prose((listOf("entry_name_duration") + names).map { AppText.named(it) })?.let { AppText.named("entry_kept", it) }
        }
    }

    /** After it: that whoever sees a figure sees that it was typed. Null for a manual entry. */
    fun markedLine(fields: EntryFields): AppText? = if (fields.correction == null) null else AppText.named("entry_marked")

    /** The closed Figures strip, what it has of: "10.20 km · 52:30 · 5:09 /km". */
    fun figuresSummary(fields: EntryFields): AppText {
        if (fields.unreadable) return AppText.named("entry_unreadable")
        val distance = fields.distanceMeters?.let { StatText.distance(it.toDouble(), fields.units) }
        return AppText.dotted(listOfNotNull(distance, durationValue(fields), fields.rate)) ?: durationValue(fields)
    }

    /** "Check the start time and heart rate", from the fields that can't be saved; null when all can. */
    internal fun check(fields: EntryFields): AppText? {
        val names =
            listOfNotNull(
                "entry_name_start".takeIf { fields.startProblem != null },
                "entry_name_duration".takeIf { fields.durationProblem != null },
            ) +
                EntryFigure.entries.filter { fields.offers(it) && fields.field(it).problem != null }.map(::name) +
                fields.dive?.let(DiveTexts::problems).orEmpty() +
                fields.pool?.let(PoolTexts::problems).orEmpty()
        return check(names)
    }

    /** "Check the visibility and dive number", from what those that can't be saved are called; null for none. */
    internal fun check(names: List<String>): AppText? =
        if (names.size > MAX_NAMED) AppText.named("entry_check_many")
        else AppText.prose(names.map { AppText.named(it) })?.let { AppText.named("entry_check", it) }

    /** Why each can't be saved as typed, with what it takes. */
    val startInFuture: AppText = AppText.named("entry_wrong_start")
    val wrongDuration: AppText = AppText.named("entry_wrong_duration", AppText.whole(EntryFields.MAX_HOURS))
    val maxBelowAverage: AppText = AppText.named("entry_wrong_max_heart_rate")

    fun wrong(figure: EntryFigure, units: UnitSystem): AppText =
        when (figure) {
            EntryFigure.Distance ->
                AppText.named("entry_wrong_distance", StatText.distance(EntryFields.MAX_DISTANCE_M.toDouble(), units, decimals = 0))
            EntryFigure.ElevationGain ->
                AppText.named("entry_wrong_elevation", StatText.elevation(EntryFields.MAX_ELEVATION_M.toDouble(), units))
            EntryFigure.Temperature ->
                AppText.named(
                    "entry_wrong_temperature",
                    StatText.wholeTemperature(-EntryFields.MAX_TEMPERATURE, units),
                    StatText.wholeTemperature(EntryFields.MAX_TEMPERATURE, units),
                )
            EntryFigure.AvgHeartRate,
            EntryFigure.MaxHeartRate ->
                AppText.named(
                    "entry_wrong_heart_rate",
                    AppText.whole(EntryFields.MIN_HEART_RATE),
                    StatText.heartRate(EntryFields.MAX_HEART_RATE.toInt()),
                )
            EntryFigure.AvgPower ->
                AppText.named(
                    "entry_wrong_power",
                    AppText.whole(1),
                    AppText.named("unit_watts", AppText.whole(EntryFields.MAX_POWER)),
                )
            EntryFigure.Calories -> AppText.named("entry_wrong_calories", AppText.whole(1), AppText.whole(EntryFields.MAX_CALORIES))
        }

    private fun name(figure: EntryFigure): String =
        when (figure) {
            EntryFigure.Distance -> "entry_name_distance"
            EntryFigure.ElevationGain -> "entry_name_elevation"
            EntryFigure.Temperature -> "entry_name_temperature"
            EntryFigure.AvgHeartRate -> "entry_name_avg_heart_rate"
            EntryFigure.MaxHeartRate -> "entry_name_max_heart_rate"
            EntryFigure.AvgPower -> "entry_name_power"
            EntryFigure.Calories -> "entry_name_calories"
        }

    /** When it ends: its time of day, with its date when that isn't the day it started. */
    private fun end(fields: EntryFields): AppText {
        val end = fields.startSeconds + fields.spanSeconds
        val clock = UtcOffset(seconds = fields.utcOffsetMinutes * SECONDS_PER_MINUTE).asTimeZone()
        val day = Instant.fromEpochSeconds(end).toLocalDateTime(clock).date
        val time = time(fields, end)
        return if (day == fields.date) time else AppText.named("page_start_value", DateText.weekdayDate(day), time)
    }

    private fun time(fields: EntryFields, epochSeconds: Long): AppText = AppText.Time(epochSeconds, fields.utcOffsetMinutes)

    /** How many fields the save bar names before it says to check them all. */
    private const val MAX_NAMED = 3
}
