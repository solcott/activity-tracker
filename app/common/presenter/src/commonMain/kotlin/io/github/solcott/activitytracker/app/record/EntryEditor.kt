package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.FigureEdit
import io.github.solcott.activitytracker.data.activity.FiguresChange
import io.github.solcott.activitytracker.data.units.DistanceFieldValue
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_HOUR
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatDecimal
import io.github.solcott.activitytracker.data.units.parseDecimal
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlin.math.roundToLong
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/** The texts of a manual entry's fields, which outlive the process as the form's other texts do. */
@Stable
internal class EntryFieldTexts(
    val hours: TextFieldState,
    val minutes: TextFieldState,
    val seconds: TextFieldState,
    private val figures: List<TextFieldState>,
) {
    operator fun get(figure: EntryFigure): TextFieldState = figures[figure.ordinal]
}

/**
 * When a manual entry happened and its figures, as a form edits them (record/manual-entry): a new one's, or a saved one's once [seed]ed. A
 * field the athlete didn't change keeps the exact value stored, whatever units it's shown in, and one outside its limits is refused only
 * once changed.
 */
@Stable
@Suppress("TooManyFunctions") // One per figure rule, over the same fields.
class EntryEditor
@Suppress("LongParameterList") // What the form keeps, each saved apart.
internal constructor(
    private val clock: Clock,
    private val deviceZone: TimeZone,
    private val texts: EntryFieldTexts,
    units: MutableState<UnitSystem>,
    picked: MutableState<String?>,
    more: MutableState<Boolean>,
    filled: MutableState<Boolean>,
    stored: MutableState<ActivityRecord?>,
) {
    /** The entry as saved, every detail on it; null for a new one. */
    private var stored by stored
    private var units by units

    /** The date and start as the athlete picked them, on the entry's clock; null while they haven't. Text, so it can be saved. */
    private var picked by picked
    private var moreOpen by more
    private var filled by filled

    /** Fills the form from [record], the athlete's own entry; again only when [refill], else what they typed before stays. */
    fun seed(record: ActivityRecord, refill: Boolean) {
        stored = record
        if (filled && !refill) return
        filled = true
        picked = null
        showDuration(record.elapsedTime)
        EntryFigure.entries.forEach { texts[it].setTextAndPlaceCursorAtEnd(storedText(it, units)) }
    }

    /** The fields for an activity of [sport]. */
    fun fields(sport: String): EntryFields {
        val now = clock.now()
        val duration = duration()
        val start = start(now, duration)
        val figures = figures()
        val distance = figures.getValue(EntryFigure.Distance)
        val local = start.at.toLocalDateTime(start.zone)
        return EntryFields(
            date = local.date,
            hour = local.hour,
            minute = local.minute,
            startSeconds = start.at.epochSeconds,
            utcOffsetMinutes = start.zone.offsetMinutes(start.at),
            today = now.toLocalDateTime(start.zone).date,
            endsNow = stored == null && picked == null,
            startProblem = start.problem,
            hours = texts.hours,
            minutes = texts.minutes,
            seconds = texts.seconds,
            durationSeconds = duration.value ?: 0,
            durationProblem = duration.problem,
            // One stored without is kept so until it's changed.
            needsDuration = duration.problem == null && (duration.value ?: 0) == 0L && (stored == null || duration.changed),
            distance = figures.field(EntryFigure.Distance),
            elevationGain = figures.field(EntryFigure.ElevationGain),
            temperature = figures.field(EntryFigure.Temperature),
            avgHeartRate = figures.field(EntryFigure.AvgHeartRate),
            maxHeartRate = figures.field(EntryFigure.MaxHeartRate),
            avgPower = figures.field(EntryFigure.AvgPower),
            calories = figures.field(EntryFigure.Calories),
            distanceMeters = distance.value,
            rate = rate(sport, distance, duration),
            units = units,
            moreOpen = moreOpen,
            eventSink = ::onEvent,
        )
    }

    /** Whether a saved entry's date or start was changed. */
    val whenChanged: Boolean
        get() = stored != null && start(clock.now(), duration()).changed

    /** Whether any other figure of a saved entry was changed, to one that can be saved or not. */
    val figuresChanged: Boolean
        get() = stored != null && (duration().changed || figures().values.any { it.changed })

    /** What a save changes of a saved entry: only the figures the athlete did; null when they changed none. */
    val change: FiguresChange?
        get() {
            val saved = stored ?: return null
            val duration = duration()
            val start = start(clock.now(), duration)
            val figures = figures()
            fun edit(figure: EntryFigure) = figures.getValue(figure).let { typed -> FigureEdit(typed.value).takeIf { typed.changed } }
            return FiguresChange(
                    startedAt = start.at.takeIf { it != saved.startedAt },
                    elapsedTime = duration.value?.takeIf { duration.changed },
                    distance = edit(EntryFigure.Distance),
                    elevationGain = edit(EntryFigure.ElevationGain),
                    avgTemperature = edit(EntryFigure.Temperature),
                    avgHeartRate = edit(EntryFigure.AvgHeartRate),
                    maxHeartRate = edit(EntryFigure.MaxHeartRate),
                    avgPower = edit(EntryFigure.AvgPower),
                    calories = edit(EntryFigure.Calories),
                )
                .takeUnless { it.isEmpty }
        }

    /** [draft] with a new entry's figures as typed, ending now unless a date or start was picked. */
    fun applyTo(draft: ActivityDraft): ActivityDraft {
        val duration = duration()
        val start = start(clock.now(), duration)
        val figures = figures()
        fun value(figure: EntryFigure) = figures.getValue(figure).value
        val seconds = duration.value ?: 0
        return draft.copy(
            startedAt = start.at,
            // The offset at the start, so the AppView dates it by the athlete's day rather than UTC's, as a recording is.
            utcOffsetMinutes = start.zone.offsetMinutes(start.at),
            elapsed = seconds.seconds,
            movingSeconds = seconds,
            distanceMeters = value(EntryFigure.Distance)?.toDouble(),
            elevationGainMeters = value(EntryFigure.ElevationGain)?.toDouble(),
            avgTemperatureCelsius = value(EntryFigure.Temperature)?.let { it / TENTHS },
            avgHeartRate = value(EntryFigure.AvgHeartRate)?.toInt(),
            maxHeartRate = value(EntryFigure.MaxHeartRate)?.toInt(),
            avgPowerWatts = value(EntryFigure.AvgPower)?.toInt(),
            calories = value(EntryFigure.Calories)?.toInt(),
        )
    }

    private fun onEvent(event: EntryEvent) {
        when (event) {
            is EntryEvent.DatePicked -> pick(date = event.date)
            is EntryEvent.TimePicked -> pick(time = LocalTime(event.hour, event.minute))
            is EntryEvent.DurationPicked -> showDuration(event.seconds.coerceIn(0, EntryFields.MAX_SECONDS))
            is EntryEvent.UnitsChanged -> showIn(event.value)
            is EntryEvent.MoreChanged -> moreOpen = event.open
        }
    }

    /** Fixes the start at [date] and [time], each as shown now when it isn't the one picked. */
    private fun pick(date: LocalDate? = null, time: LocalTime? = null) {
        val now = clock.now()
        val start = start(now, duration())
        val shown = start.at.toLocalDateTime(start.zone).toMinute()
        val day = (date ?: shown.date).coerceIn(EntryFields.EPOCH, now.toLocalDateTime(start.zone).date)
        picked = LocalDateTime(day, time ?: shown.time).toString()
    }

    /** Shows the stored figures in [next] units; what the athlete typed keeps its digits. */
    private fun showIn(next: UnitSystem) {
        EntryFigure.entries
            .filter { texts[it].typed == storedText(it, units) }
            .forEach { texts[it].setTextAndPlaceCursorAtEnd(storedText(it, next)) }
        units = next
    }

    private fun showDuration(total: Long) {
        val (hours, minutes, seconds) = durationTexts(total)
        texts.hours.setTextAndPlaceCursorAtEnd(hours)
        texts.minutes.setTextAndPlaceCursorAtEnd(minutes)
        texts.seconds.setTextAndPlaceCursorAtEnd(seconds)
    }

    private fun start(now: Instant, duration: Typed): Start {
        val saved = stored
        val zone = saved?.utcOffset?.let { UtcOffset(seconds = it * SECONDS_PER_MINUTE).asTimeZone() } ?: deviceZone
        val chosen = picked?.let(LocalDateTime::parse)
        return when {
            chosen == null -> Start(saved?.startedAt ?: (now - (duration.value ?: 0).seconds), zone)
            // Picked back to what it was, so it keeps its seconds.
            saved != null && chosen == saved.startedAt.toLocalDateTime(zone).toMinute() -> Start(saved.startedAt, zone)
            else -> {
                // A time the clocks skipped moves forward by the gap.
                val at = chosen.toInstant(zone)
                Start(at, zone, changed = true, problem = EntryTexts.startInFuture.takeIf { at > now })
            }
        }
    }

    private fun duration(): Typed {
        val typed = listOf(texts.hours.typed, texts.minutes.typed, texts.seconds.typed)
        val saved = stored?.elapsedTime
        if (saved != null && typed == durationTexts(saved)) return Typed(saved)
        val parts = typed.map { if (it.isEmpty()) 0L else wholeOrNull(it) }
        val total =
            parts
                .zip(DURATION_UNITS) { part, unit -> part?.times(unit) }
                .reduce { sum, part -> if (sum == null || part == null) null else sum + part }
        return when {
            total == null || total > EntryFields.MAX_SECONDS -> Typed(null, changed = true, problem = EntryTexts.wrongDuration)
            total == saved -> Typed(saved)
            else -> Typed(total.takeIf { it > 0 }, changed = true)
        }
    }

    private fun figures(): Map<EntryFigure, Typed> {
        val typed = EntryFigure.entries.associateWith(::read)
        val average = typed.getValue(EntryFigure.AvgHeartRate)
        val max = typed.getValue(EntryFigure.MaxHeartRate)
        val below = average.value != null && max.value != null && max.value < average.value && (average.changed || max.changed)
        return if (below) typed + (EntryFigure.MaxHeartRate to max.copy(problem = EntryTexts.maxBelowAverage)) else typed
    }

    private fun Map<EntryFigure, Typed>.field(figure: EntryFigure) = EntryFigureField(texts[figure], getValue(figure).problem)

    @Suppress("ReturnCount") // Untouched and cleared fields return before anything is parsed.
    private fun read(figure: EntryFigure): Typed {
        val text = texts[figure].typed
        val saved = storedValue(figure)
        if (text == storedText(figure, units)) return Typed(saved)
        if (text.isEmpty()) return Typed(null, changed = true)
        val value = parsed(figure, text, units)
        return when {
            value == null || value !in figure.limits -> Typed(null, changed = true, problem = EntryTexts.wrong(figure, units))
            value == saved -> Typed(saved)
            // No distance and no climb are what an activity without them has.
            value == 0L && figure != EntryFigure.Temperature -> Typed(null, changed = saved != null)
            else -> Typed(value, changed = true)
        }
    }

    private fun storedValue(figure: EntryFigure): Long? = stored?.let { record ->
        when (figure) {
            EntryFigure.Distance -> record.distance
            EntryFigure.ElevationGain -> record.elevationGain
            EntryFigure.Temperature -> record.avgTemperature
            EntryFigure.AvgHeartRate -> record.avgHeartRate?.toLong()
            EntryFigure.MaxHeartRate -> record.maxHeartRate?.toLong()
            EntryFigure.AvgPower -> record.avgPower?.toLong()
            EntryFigure.Calories -> record.calories?.toLong()
        }
    }

    private fun storedText(figure: EntryFigure, units: UnitSystem): String =
        storedValue(figure)
            ?.let { value ->
                when (figure) {
                    EntryFigure.Distance -> DistanceFieldValue.format(value.toDouble(), units, DISTANCE_DECIMALS, trimZeros = true)
                    EntryFigure.ElevationGain ->
                        formatDecimal(UnitConversions.toElevationUnit(value.toDouble(), units), decimals = 0, grouping = null)
                    EntryFigure.Temperature ->
                        formatDecimal(UnitConversions.toTemperatureUnit(value, units), decimals = 1, trimZeros = true, grouping = null)
                    else -> value.toString()
                }
            }
            .orEmpty()

    /** The pace or speed of what's entered: over the moving time stored while neither figure it comes from changed. */
    private fun rate(sport: String, distance: Typed, duration: Typed): AppText? {
        val seconds = stored?.movingTime?.takeIf { !distance.changed && !duration.changed } ?: duration.value
        if (distance.value == null || seconds == null) return null
        return StatText.rate(sport, distance.value.toDouble(), seconds, units)?.value?.takeIf { it != StatText.missing }
    }
}

/** A field as read: its [value] in the record's unit (null for none), whether it was [changed], and why it can't be saved. */
private data class Typed(val value: Long?, val changed: Boolean = false, val problem: AppText? = null)

private class Start(val at: Instant, val zone: TimeZone, val changed: Boolean = false, val problem: AppText? = null)

private val EntryFigure.limits: LongRange
    get() =
        when (this) {
            EntryFigure.Distance -> 0..EntryFields.MAX_DISTANCE_M
            EntryFigure.ElevationGain -> 0..EntryFields.MAX_ELEVATION_M
            EntryFigure.Temperature -> -EntryFields.MAX_TEMPERATURE..EntryFields.MAX_TEMPERATURE
            EntryFigure.AvgHeartRate,
            EntryFigure.MaxHeartRate -> EntryFields.MIN_HEART_RATE..EntryFields.MAX_HEART_RATE
            EntryFigure.AvgPower -> 1..EntryFields.MAX_POWER
            EntryFigure.Calories -> 1..EntryFields.MAX_CALORIES
        }

/** [text], typed in [units], in the record's unit; null when it isn't a number the figure can be. */
private fun parsed(figure: EntryFigure, text: String, units: UnitSystem): Long? =
    when (figure) {
        EntryFigure.Distance -> DistanceFieldValue.parse(text, units)?.takeIf { it >= 0 }?.roundToLong()
        EntryFigure.ElevationGain ->
            parseDecimal(text)?.takeIf { it >= 0 }?.let { UnitConversions.fromElevationUnit(it, units).roundToLong() }
        EntryFigure.Temperature -> parseDecimal(text)?.let { (UnitConversions.fromTemperatureUnit(it, units) * TENTHS).roundToLong() }
        else -> wholeOrNull(text)
    }

private fun wholeOrNull(text: String): Long? = text.takeIf { it.length <= MAX_DIGITS && it.all { c -> c in '0'..'9' } }?.toLongOrNull()

private val TextFieldState.typed: String
    get() = this.text.toString().trim()

private fun durationTexts(total: Long): List<String> =
    listOf(total / SECONDS_PER_HOUR, total % SECONDS_PER_HOUR / SECONDS_PER_MINUTE, total % SECONDS_PER_MINUTE).map(Long::toString)

private fun LocalDateTime.toMinute() = LocalDateTime(date, LocalTime(hour, minute))

private fun TimeZone.offsetMinutes(at: Instant): Int = offsetAt(at).totalSeconds / SECONDS_PER_MINUTE

private val DURATION_UNITS = listOf(SECONDS_PER_HOUR, SECONDS_PER_MINUTE, 1)

private const val DISTANCE_DECIMALS = 2
private const val TENTHS = 10.0

/** Longer numbers than any figure takes, which could overflow. */
private const val MAX_DIGITS = 9

/** The fields of a manual entry, read and shown in [units] until the athlete switches; a saved one's once it's [EntryEditor.seed]ed. */
@Composable
fun rememberEntryEditor(clock: Clock, zone: TimeZone, units: UnitSystem): EntryEditor {
    val texts =
        EntryFieldTexts(
            rememberTextFieldState(),
            rememberTextFieldState(),
            rememberTextFieldState(),
            EntryFigure.entries.map { rememberTextFieldState() },
        )
    val shownUnits = rememberSaveable { mutableStateOf(units) }
    val picked = rememberSaveable { mutableStateOf<String?>(null) }
    val more = rememberSaveable { mutableStateOf(false) }
    val filled = rememberSaveable { mutableStateOf(false) }
    // Kept while another page is on top, as the form that seeded it is; after process death the form seeds it again.
    val stored = rememberRetained { mutableStateOf<ActivityRecord?>(null) }
    return remember { EntryEditor(clock, zone, texts, shownUnits, picked, more, filled, stored) }
}
