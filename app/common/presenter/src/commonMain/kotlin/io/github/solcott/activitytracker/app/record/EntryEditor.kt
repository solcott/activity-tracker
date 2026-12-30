package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.FigureEdit
import io.github.solcott.activitytracker.data.activity.FiguresChange
import io.github.solcott.activitytracker.data.activity.figure
import io.github.solcott.activitytracker.data.activity.recorded
import io.github.solcott.activitytracker.data.activity.withDive
import io.github.solcott.activitytracker.data.units.DistanceFieldValue
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_HOUR
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatDecimal
import io.github.solcott.activitytracker.data.units.parseDecimal
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import io.github.solcott.activitytracker.lexicon.app.activityType
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlin.math.roundToLong
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.collections.immutable.toImmutableList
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
    correctable: MutableState<Set<EntryFigure>?>,
    restored: MutableState<Boolean>,
    private val dive: DiveEditor,
    private val pool: PoolEditor,
    private val move: MoveEditor,
) {
    /** The entry as saved, every detail on it; null for a new one. */
    private var stored by stored
    private var units by units

    /** The figures a recording's form offers (feed/figure-corrections); null for a manual entry, whose every figure is. */
    private var correctable by correctable

    /** The recorded distance was put back, where it reads the same as the corrected one in these units. */
    private var restored by restored

    /** A manual entry's date and start as the athlete picked them, on its clock; null while they haven't. Text, so it can be saved. */
    private var picked by picked
    private var moreOpen by more
    private var filled by filled

    // The type the form last showed, which Edit may have changed from the saved one: it decides whether the pool counts.
    private var shownType: ActivityType? = null

    // Shown on a dive once either held something, so clearing its field doesn't take it away under the keyboard.
    private val heldOnDive = mutableSetOf<EntryFigure>()

    /** Fills the form from [record], the athlete's own entry; again only when [refill], else what they typed before stays. */
    fun seed(record: ActivityRecord, refill: Boolean) = seed(record, null, refill)

    /**
     * Fills the form from [record], a recording of the athlete's whose [correctable] figures ([TypedFigure] tokens,
     * feed/figure-corrections) they may type, and whose start they may correct unless it's a combined activity (feed/time-correction).
     */
    fun seedRecording(record: ActivityRecord, correctable: Set<String>, refill: Boolean) =
        seed(record, EntryFigure.entries.filterTo(mutableSetOf()) { it.token in correctable }, refill)

    private fun seed(record: ActivityRecord, offered: Set<EntryFigure>?, refill: Boolean) {
        stored = record
        correctable = offered
        val fill = !filled || refill
        dive.seed(record, fill, units)
        pool.seed(record, fill)
        if (!fill) return
        filled = true
        restored = false
        picked = null
        move.reset()
        showDuration(record.elapsedTime)
        EntryFigure.entries.forEach { texts[it].setTextAndPlaceCursorAtEnd(storedText(it, units)) }
    }

    /** The recording whose start can be corrected; null for a manual entry and for a combined activity, whose recordings are moved. */
    private val movable: ActivityRecord?
        get() = stored?.takeIf { correctable != null && it.combined == null }

    /** Whether [type]'s temperature is its water's, in the Dive strip: a manual entry's that is a dive or holds dive figures. */
    private fun isDive(type: ActivityType): Boolean = correctable == null && dive.offered(type)

    /** Whether [type]'s form has the Pool strip: a manual entry's that is a pool swim, or holds a pool or lengths. */
    internal fun offersPool(type: ActivityType): Boolean = correctable == null && pool.offered(type)

    /** What the pool's suggestion depends on beside where it is from. */
    internal val poolFollowed: Any
        get() = pool.followed

    /** Starts the Pool strip from [next] until a pool is picked. */
    internal fun suggestPool(next: PoolSuggestion?) = pool.suggest(next)

    /** The figures a manual entry's form has for [type]: a dive has no use for a distance or a climb unless it holds one. */
    private fun offered(type: ActivityType): List<EntryFigure> {
        if (!isDive(type)) {
            heldOnDive.clear()
            return EntryFigure.entries
        }
        LEFT_OFF_DIVES.filterTo(heldOnDive) { texts[it].typed.isNotEmpty() }
        return EntryFigure.entries.filter { it != EntryFigure.Temperature && (it !in LEFT_OFF_DIVES || it in heldOnDive) }
    }

    /** The fields for an activity of [type]. */
    fun fields(type: ActivityType): EntryFields {
        shownType = type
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
            durationSeconds = (if (correctable == null) duration.value else recordingSeconds) ?: 0,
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
            rate = rate(type.sport, distance, duration),
            units = units,
            moreOpen = moreOpen,
            correction =
                correctable?.let { offered ->
                    val recorded = recordedDistance?.takeIf { EntryFigure.Distance in offered && it != distance.value }
                    EntryCorrection(EntryFigure.entries.filter { it in offered }.toImmutableList(), recorded)
                },
            offered = offered(type).toImmutableList(),
            dive = if (isDive(type)) dive.field(type, duration, units) else null,
            pool = if (offersPool(type)) pool.field(units) else null,
            move = movable?.let { move.field(it, move.start(it)) },
            eventSink = ::onEvent,
        )
    }

    /** Whether a saved entry's date or start was changed. */
    val whenChanged: Boolean
        get() = stored != null && start(clock.now(), duration()).changed

    /** Whether any other figure of a saved entry was changed, to one that can be saved or not. */
    val figuresChanged: Boolean
        get() =
            stored != null &&
                (duration().changed ||
                    figures().any { (figure, typed) ->
                        typed.changed && !isWaterTemp(figure) && !(figure == EntryFigure.Distance && locksDistance(editedType))
                    })

    /** Whether the Dive strip of a saved entry was changed, to something that can be saved or not. */
    val diveChanged: Boolean
        get() = storedType?.let(::isDive) == true && dive.changed(duration(), units)

    /** Whether a saved entry's pool or lengths were changed, to something that can be saved or not. */
    val poolChanged: Boolean
        get() = stored != null && editedType?.let(::offersPool) == true && pool.changed

    /** The type a saved entry would be saved as. */
    private val editedType: ActivityType?
        get() = shownType ?: storedType

    private fun locksDistance(type: ActivityType?): Boolean = type != null && offersPool(type) && pool.distance() != null

    /** The saved entry's own sport: Edit never makes a dive of anything else, or anything else of a dive. */
    private val storedType: ActivityType?
        get() = stored?.activityType

    private fun isWaterTemp(figure: EntryFigure) = figure == EntryFigure.Temperature && storedType?.let(::isDive) == true

    /** What a save changes of a saved entry: only the figures the athlete did; null when they changed none. */
    val change: FiguresChange?
        get() {
            val saved = stored ?: return null
            val duration = duration()
            val start = start(clock.now(), duration)
            val figures = figures()
            val pooled = editedType?.let(::offersPool) == true
            fun edit(figure: EntryFigure) =
                figures.getValue(figure).let { typed -> FigureEdit(typed.value).takeIf { typed.changed && !isWaterTemp(figure) } }
            return FiguresChange(
                    startedAt = start.at.takeIf { it != saved.startedAt && correctable == null },
                    start = movable?.let { move.correction(it, move.start(it)) },
                    elapsedTime = duration.value?.takeIf { duration.changed },
                    distance = edit(EntryFigure.Distance),
                    elevationGain = edit(EntryFigure.ElevationGain),
                    avgTemperature = edit(EntryFigure.Temperature),
                    avgHeartRate = edit(EntryFigure.AvgHeartRate),
                    maxHeartRate = edit(EntryFigure.MaxHeartRate),
                    avgPower = edit(EntryFigure.AvgPower),
                    calories = edit(EntryFigure.Calories),
                    dive = if (isDive(saved.activityType)) dive.change(duration, units) else null,
                    poolLength = pool.pool().edit().takeIf { pooled },
                    lengthCount = pool.count().edit().takeIf { pooled },
                )
                .takeUnless { it.isEmpty }
        }

    /** [draft] with a new entry's figures as typed, ending now unless a date or start was picked. */
    fun applyTo(draft: ActivityDraft): ActivityDraft {
        val duration = duration()
        val start = start(clock.now(), duration)
        val figures = figures(draft.type)
        fun value(figure: EntryFigure) = figures.getValue(figure).value
        val seconds = duration.value ?: 0
        val diving = isDive(draft.type)
        val pooled = offersPool(draft.type)
        val entered =
            draft.copy(
                startedAt = start.at,
                // The offset at the start, so the AppView dates it by the athlete's day rather than UTC's, as a recording is.
                utcOffsetMinutes = start.zone.offsetMinutes(start.at),
                elapsed = seconds.seconds,
                movingSeconds = seconds,
                distanceMeters = value(EntryFigure.Distance)?.toDouble(),
                elevationGainMeters = value(EntryFigure.ElevationGain)?.toDouble(),
                // A dive's is its water's.
                avgTemperatureCelsius = if (diving) null else value(EntryFigure.Temperature)?.let { it / TENTHS },
                avgHeartRate = value(EntryFigure.AvgHeartRate)?.toInt(),
                maxHeartRate = value(EntryFigure.MaxHeartRate)?.toInt(),
                avgPowerWatts = value(EntryFigure.AvgPower)?.toInt(),
                calories = value(EntryFigure.Calories)?.toInt(),
                poolLengthCentimeters = pool.pool().value?.toInt()?.takeIf { pooled },
                lengthCount = pool.count().value?.toInt()?.takeIf { pooled },
            )
        return if (diving) entered.withDive(dive.change(duration, units)) else entered
    }

    private fun onEvent(event: EntryEvent) {
        when (event) {
            is EntryEvent.DatePicked -> pick(date = event.date)
            is EntryEvent.TimePicked -> pick(time = LocalTime(event.hour, event.minute))
            is EntryEvent.DurationPicked -> showDuration(event.seconds.coerceIn(0, EntryFields.MAX_SECONDS))
            is EntryEvent.UnitsChanged -> showIn(event.value)
            is EntryEvent.MoreChanged -> moreOpen = event.open
            is EntryEvent.RestoreStart -> movable?.let(move::restore)
            is EntryEvent.ByAmountChanged -> movable?.let { move.byAmount(it, event.value) }
            is EntryEvent.LaterChanged -> move.later(event.value)
            is EntryEvent.ZonePicked -> movable?.let { move.zone(it, event.id) }
            is EntryEvent.KeepsClockChanged -> movable?.let { move.keepsClock(it, event.value) }
            is EntryEvent.RestoreDistance ->
                recordedDistance?.let {
                    texts[EntryFigure.Distance].setTextAndPlaceCursorAtEnd(shownText(EntryFigure.Distance, it, units))
                    restored = true
                }
        }
    }

    /** Fixes the start at [date] and [time], each as shown now when it isn't the one picked. */
    private fun pick(date: LocalDate? = null, time: LocalTime? = null) {
        val now = clock.now()
        movable?.let {
            move.pick(it, date, time, now)
            return
        }
        val start = start(now, duration())
        val shown = start.at.toLocalDateTime(start.zone).toMinute()
        val day = (date ?: shown.date).coerceIn(EntryFields.EPOCH, now.toLocalDateTime(start.zone).date)
        picked = LocalDateTime(day, time ?: shown.time).toString()
    }

    /** Shows the stored figures in [next] units; what the athlete typed keeps its digits. */
    private fun showIn(next: UnitSystem) {
        val putBack = recordedDistance?.takeIf { restored && isRecordedText() }
        EntryFigure.entries
            .filter { texts[it].typed == storedText(it, units) }
            .forEach { texts[it].setTextAndPlaceCursorAtEnd(storedText(it, next)) }
        dive.showIn(units, next)
        if (putBack != null) texts[EntryFigure.Distance].setTextAndPlaceCursorAtEnd(shownText(EntryFigure.Distance, putBack, next))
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
        movable?.let {
            val moved = move.start(it)
            val changed = moved.wrongAmount || move.correction(it, moved) != null
            return Start(moved.start.at, moved.start.zone, changed, move.problem(it, moved, now))
        }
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

    private fun figures(type: ActivityType? = editedType): Map<EntryFigure, Typed> {
        val locked = if (locksDistance(type)) distanceFromLengths() else null
        val typed = EntryFigure.entries.associateWith { if (it == EntryFigure.Distance && locked != null) locked else read(it) }
        val average = typed.getValue(EntryFigure.AvgHeartRate)
        val max = typed.getValue(EntryFigure.MaxHeartRate)
        val below = average.value != null && max.value != null && max.value < average.value && (average.changed || max.changed)
        return if (below) typed + (EntryFigure.MaxHeartRate to max.copy(problem = EntryTexts.maxBelowAverage)) else typed
    }

    /** The distance the lengths come to; the one stored, to the meter, while neither they nor the pool changed. */
    private fun distanceFromLengths(): Typed {
        val saved = storedValue(EntryFigure.Distance)
        if (stored != null && !pool.changed) return Typed(saved)
        return pool.distance().let { Typed(it, changed = it != saved) }
    }

    private fun Map<EntryFigure, Typed>.field(figure: EntryFigure) = EntryFigureField(texts[figure], getValue(figure).problem)

    @Suppress("ReturnCount") // Untouched and cleared fields return before anything is parsed.
    private fun read(figure: EntryFigure): Typed {
        val text = texts[figure].typed
        val saved = storedValue(figure)
        val recorded = recordedDistance.takeIf { figure == EntryFigure.Distance }
        if (recorded != null && restored && isRecordedText()) return Typed(recorded, changed = recorded != saved)
        if (text == storedText(figure, units)) return Typed(saved)
        // What it says of the recorded one is that one, not the digits shown of it.
        if (recorded != null && isRecordedText()) return Typed(recorded, changed = true)
        // A recorded distance can be corrected but not taken away.
        if (text.isEmpty()) return Typed(null, changed = true, problem = recorded?.let { EntryTexts.wrong(figure, units) })
        val value = parsed(figure, text, units)?.takeIf { it != 0L || recorded == null }
        return when {
            value == null || value !in figure.limits -> Typed(null, changed = true, problem = EntryTexts.wrong(figure, units))
            value == saved -> Typed(saved)
            // No distance and no climb are what an activity without them has.
            value == 0L && figure != EntryFigure.Temperature -> Typed(null, changed = saved != null)
            else -> Typed(value, changed = true)
        }
    }

    /** The figure as stored. A device writes 0 for what it doesn't measure, so a recording's is none, but for a temperature. */
    private fun storedValue(figure: EntryFigure): Long? =
        // A dive's temperature is its water's, which shares this field (feed/dive-editor).
        stored?.dive?.minTemperature?.takeIf { figure == EntryFigure.Temperature && correctable == null }
            ?: stored?.figure(figure.token)?.takeIf { it != 0L || correctable == null || figure == EntryFigure.Temperature }

    /** The distance a recording's device measured, whatever it was corrected to; null for a manual entry. */
    private val recordedDistance: Long?
        get() = if (correctable == null) null else stored?.recorded(EntryFigure.Distance.token)

    /** Whether the distance field reads as the recorded one does. */
    private fun isRecordedText(): Boolean =
        recordedDistance?.let { shownText(EntryFigure.Distance, it, units) } == texts[EntryFigure.Distance].typed

    /** How long a recording's athlete was moving, which its pace is over; the elapsed time when that isn't known. */
    private val recordingSeconds: Long?
        get() = stored?.let { it.movingTime?.takeIf { moving -> moving > 0 } ?: it.elapsedTime }

    private fun storedText(figure: EntryFigure, units: UnitSystem): String =
        storedValue(figure)?.let { shownText(figure, it, units) }.orEmpty()

    private fun shownText(figure: EntryFigure, value: Long, units: UnitSystem): String =
        when (figure) {
            EntryFigure.Distance -> DistanceFieldValue.format(value.toDouble(), units, DISTANCE_DECIMALS, trimZeros = true)
            EntryFigure.ElevationGain ->
                formatDecimal(UnitConversions.toElevationUnit(value.toDouble(), units), decimals = 0, grouping = null)
            EntryFigure.Temperature ->
                formatDecimal(UnitConversions.toTemperatureUnit(value, units), decimals = 1, trimZeros = true, grouping = null)
            else -> value.toString()
        }

    /**
     * The pace or speed of what's entered: over the moving time stored while neither figure it comes from changed, and always for a
     * recording, whose times stay.
     */
    private fun rate(sport: String, distance: Typed, duration: Typed): AppText? {
        val seconds =
            if (correctable != null) recordingSeconds
            else stored?.movingTime?.takeIf { !distance.changed && !duration.changed } ?: duration.value
        if (distance.value == null || seconds == null) return null
        return StatText.rate(sport, distance.value.toDouble(), seconds, units)?.value?.takeIf { it != StatText.missing }
    }
}

/** What a save changes of this figure; null when the athlete didn't. */
private fun Typed.edit(): FigureEdit? = if (changed) FigureEdit(value) else null

private class Start(val at: Instant, val zone: TimeZone, val changed: Boolean = false, val problem: AppText? = null)

/** The record's name for it ([TypedFigure]). */
private val EntryFigure.token: String
    get() =
        when (this) {
            EntryFigure.Distance -> TypedFigure.DISTANCE
            EntryFigure.ElevationGain -> TypedFigure.ELEVATION_GAIN
            EntryFigure.Temperature -> TypedFigure.AVG_TEMPERATURE
            EntryFigure.AvgHeartRate -> TypedFigure.AVG_HEART_RATE
            EntryFigure.MaxHeartRate -> TypedFigure.MAX_HEART_RATE
            EntryFigure.AvgPower -> TypedFigure.AVG_POWER
            EntryFigure.Calories -> TypedFigure.CALORIES
        }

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

private fun durationTexts(total: Long): List<String> =
    listOf(total / SECONDS_PER_HOUR, total % SECONDS_PER_HOUR / SECONDS_PER_MINUTE, total % SECONDS_PER_MINUTE).map(Long::toString)

private fun LocalDateTime.toMinute() = LocalDateTime(date, LocalTime(hour, minute))

private fun TimeZone.offsetMinutes(at: Instant): Int = offsetAt(at).totalSeconds / SECONDS_PER_MINUTE

private val DURATION_UNITS = listOf(SECONDS_PER_HOUR, SECONDS_PER_MINUTE, 1)

private val LEFT_OFF_DIVES = setOf(EntryFigure.Distance, EntryFigure.ElevationGain)

private const val DISTANCE_DECIMALS = 2
private const val TENTHS = 10.0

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
    val correctable = rememberRetained { mutableStateOf<Set<EntryFigure>?>(null) }
    val restored = rememberSaveable { mutableStateOf(false) }
    val dive = rememberDiveEditor(texts[EntryFigure.Temperature])
    val pool = rememberPoolEditor()
    val move = rememberMoveEditor(zone)
    return remember { EntryEditor(clock, zone, texts, shownUnits, picked, more, filled, stored, correctable, restored, dive, pool, move) }
}

/** The Dive strip's part of the form, over [waterTemp], the entry's temperature field. */
@Composable
private fun rememberDiveEditor(waterTemp: TextFieldState): DiveEditor {
    val texts = DiveFigure.entries.map { rememberTextFieldState() }
    val choices =
        DiveChoices(
            water = rememberSaveable { mutableStateOf(null) },
            tanks = rememberSaveable { mutableStateOf(null) },
            more = rememberSaveable { mutableStateOf(false) },
            // Kept while another page is on top, not past the process, as a set's sheet is.
            draft = rememberRetained { mutableStateOf(null) },
        )
    return remember { DiveEditor(DiveFigure.entries.map { if (it == DiveFigure.WaterTemp) waterTemp else texts[it.ordinal] }, choices) }
}

/** The Pool strip's part of the form. */
@Composable
private fun rememberPoolEditor(): PoolEditor {
    val lengths = rememberTextFieldState()
    val other = rememberTextFieldState()
    val choices =
        PoolChoices(
            picked = rememberSaveable { mutableStateOf(null) },
            inYards = rememberSaveable { mutableStateOf(false) },
            held = rememberSaveable(stateSaver = SUGGESTION_SAVER) { mutableStateOf(null) },
        )
    return remember { PoolEditor(lengths, other, choices) }
}

/** The When strip's part of a recording's form, on a device in [zone]. */
@Composable
private fun rememberMoveEditor(zone: TimeZone): MoveEditor {
    val hours = rememberTextFieldState()
    val minutes = rememberTextFieldState()
    val choices =
        MoveChoices(
            chosen = rememberSaveable { mutableStateOf(null) },
            beforeZone = rememberSaveable { mutableStateOf(null) },
            keepsClock = rememberSaveable { mutableStateOf(false) },
            byAmount = rememberSaveable { mutableStateOf(false) },
            later = rememberSaveable { mutableStateOf(true) },
        )
    return remember { MoveEditor(zone, hours, minutes, choices) }
}

/** A suggestion as the three values it holds. */
private val SUGGESTION_SAVER =
    listSaver<PoolSuggestion?, Any?>(
        save = { if (it == null) emptyList() else listOf(it.centimeters, it.source.name, it.venue) },
        restore = { (centimeters, source, venue) ->
            PoolSuggestion(centimeters as Int, PoolSource.valueOf(source as String), venue as String?)
        },
    )
