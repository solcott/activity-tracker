package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import io.github.solcott.activitytracker.data.activity.RecordingStart
import io.github.solcott.activitytracker.data.activity.RecordingTime
import io.github.solcott.activitytracker.data.activity.StartCorrection
import io.github.solcott.activitytracker.data.activity.StartProblem
import io.github.solcott.activitytracker.data.units.UnitFactors.MINUTES_PER_HOUR
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toLocalDateTime

/** What the athlete chose in a recording's When strip, each kept as the form's texts are; starts as text, so they can be saved. */
@Stable
internal class MoveChoices(
    /** The start as chosen, null while it's the stored one; an amount being typed is laid over it. */
    val chosen: MutableState<String?>,
    /** The start before a zone was picked, which both answers to which was right are worked out from; null until one is. */
    val beforeZone: MutableState<String?>,
    val keepsClock: MutableState<Boolean>,
    val byAmount: MutableState<Boolean>,
    val later: MutableState<Boolean>,
)

/** The When strip's part of a recording's form (feed/time-correction): the rules are [RecordingTime]'s, from the recorded start. */
@Stable
@Suppress("TooManyFunctions") // One per way the start is changed.
internal class MoveEditor(
    private val device: TimeZone,
    private val hours: TextFieldState,
    private val minutes: TextFieldState,
    choices: MoveChoices,
) {
    private var chosen by choices.chosen
    private var beforeZone by choices.beforeZone
    private var keepsClock by choices.keepsClock
    private var byAmount by choices.byAmount
    private var later by choices.later

    // The rules for the record they were last asked for, and the zones on the hour they were last listed for.
    private var rules: Pair<ActivityRecord, RecordingTime>? = null
    private var zones: Pair<LocalDateTime, ImmutableList<TimeZoneOption>>? = null

    private fun rules(record: ActivityRecord): RecordingTime =
        rules?.takeIf { it.first === record }?.second ?: RecordingTime(record, device).also { rules = record to it }

    fun reset() {
        chosen = null
        beforeZone = null
        keepsClock = false
        byAmount = false
        later = true
    }

    /** A start, and why what's typed for it can't be used. */
    class Moved(val start: RecordingStart, val wrongAmount: Boolean = false)

    /** The start to save of [record], a recording. */
    fun start(record: ActivityRecord): Moved {
        val rules = rules(record)
        val base = base(rules)
        if (!byAmount || showsShift(rules.shiftOf(base))) return Moved(base)
        val amount = typedAmount()
        return if (amount == null) Moved(base, wrongAmount = true) else Moved(rules.movedBy(base, if (later) amount else -amount))
    }

    /** Whether the amount typed is still [shift] as it was filled in, whose seconds it doesn't show. */
    private fun showsShift(shift: Duration): Boolean =
        listOf(hours.typed, minutes.typed) == amountTexts(shift) && (later == !shift.isNegative() || shift == Duration.ZERO)

    /** The hours and minutes typed, an empty field as none; null when they aren't an amount in the limits. */
    private fun typedAmount(): Duration? {
        val hour = amountOf(hours.typed, StartMove.MAX_HOURS)
        val minute = amountOf(minutes.typed, StartMove.MAX_MINUTES)
        return if (hour == null || minute == null) null else hour.hours + minute.minutes
    }

    private fun amountOf(typed: String, max: Int): Long? = if (typed.isEmpty()) 0L else wholeOrNull(typed)?.takeIf { it <= max }

    fun problem(record: ActivityRecord, moved: Moved, now: Instant) =
        if (moved.wrongAmount) StartMoveTexts.wrongAmount
        else
            when (rules(record).problem(moved.start, now)) {
                null -> null
                StartProblem.EndsLaterThanNow -> StartMoveTexts.endsLaterThanNow
                StartProblem.TooEarly -> StartMoveTexts.tooEarly
            }

    /** What saving [moved] changes of [record]'s start; null when nothing. */
    fun correction(record: ActivityRecord, moved: Moved): StartCorrection? = rules(record).correction(moved.start)

    fun field(record: ActivityRecord, moved: Moved): StartMove {
        val rules = rules(record)
        val start = moved.start
        val options = zones(start.local)
        val question = beforeZone?.toStart()?.let { question(rules, it, start) }
        return StartMove(
            sport = record.sport,
            elapsedSeconds = record.elapsedTime,
            recorded = rules.recorded.takeUnless { rules.isRecorded(start) }?.shown(),
            shiftSeconds = rules.shiftOf(start).inWholeSeconds,
            byAmount = byAmount,
            later = later,
            hours = hours,
            minutes = minutes,
            zone = if (beforeZone == null) null else options.find { it.id == start.zone.id } ?: zoneOption(start.zone, start.local),
            utcOffsetMinutes = start.offset,
            zones = options,
            question = question,
        )
    }

    /** Which was right, while [start] still is one of the answers: a date or time chosen since leaves nothing to ask. */
    private fun question(rules: RecordingTime, before: RecordingStart, start: RecordingStart): ZoneQuestion? {
        if (!rules.asksWhichWasRight(before, start.zone)) return null
        val moment = rules.inZone(before, start.zone, keepsClock = false)
        val clock = rules.inZone(before, start.zone, keepsClock = true)
        return ZoneQuestion(moment.shown(), clock.shown(), keepsClock).takeIf { start.at == (if (keepsClock) clock else moment).at }
    }

    fun pick(record: ActivityRecord, date: LocalDate?, time: LocalTime?, now: Instant) =
        choose(record) { rules, start ->
            val today = now.toLocalDateTime(start.zone).date
            rules.picked(start, date?.coerceIn(EntryFields.EPOCH, today), time)
        }

    fun restore(record: ActivityRecord) {
        beforeZone = null
        keepsClock = false
        // Even over an amount that can't be read.
        chosen = rules(record).recorded.text()
        showAmount(record)
    }

    fun byAmount(record: ActivityRecord, value: Boolean) {
        choose(record) { _, start -> start }
        byAmount = value
        showAmount(record)
    }

    fun later(value: Boolean) {
        later = value
    }

    fun zone(record: ActivityRecord, id: String) {
        val zone = TimeZone.of(id)
        choose(record) { rules, start ->
            // Another zone before anything else changed is another answer to where it was, from the same start.
            val before = beforeZone?.toStart()?.takeIf { question(rules, it, start) != null } ?: start
            beforeZone = before.text()
            rules.inZone(before, zone, keepsClock)
        }
    }

    fun keepsClock(record: ActivityRecord, value: Boolean) {
        val before = beforeZone?.toStart() ?: return
        choose(record) { rules, start -> rules.inZone(before, start.zone, value) }
        keepsClock = value
    }

    /** Chooses what [change] makes of the start shown, an amount typed included, and shows the amount that is. */
    private fun choose(record: ActivityRecord, change: (RecordingTime, RecordingStart) -> RecordingStart) {
        val rules = rules(record)
        chosen = change(rules, start(record).start).text()
        showAmount(record)
    }

    private fun showAmount(record: ActivityRecord) {
        val rules = rules(record)
        val shift = rules.shiftOf(base(rules))
        val (hour, minute) = amountTexts(shift)
        hours.setTextAndPlaceCursorAtEnd(hour)
        minutes.setTextAndPlaceCursorAtEnd(minute)
        if (shift != Duration.ZERO) later = !shift.isNegative()
    }

    private fun base(rules: RecordingTime): RecordingStart = chosen?.toStart() ?: rules.saved

    /** Every zone with its offset at [local]; listed again only for another hour, since there are hundreds. */
    private fun zones(local: LocalDateTime): ImmutableList<TimeZoneOption> {
        val hour = LocalDateTime(local.date, LocalTime(local.hour, 0))
        return zones?.takeIf { it.first == hour }?.second ?: zoneOptions(hour).also { zones = hour to it }
    }
}

private fun amountTexts(shift: Duration): List<String> {
    val total = abs(shift.inWholeMinutes)
    return listOf(total / MINUTES_PER_HOUR, total % MINUTES_PER_HOUR).map(Long::toString)
}

private fun RecordingStart.shown() = ShownStart(at.epochSeconds, zone.offsetAt(at).totalSeconds / SECONDS_PER_MINUTE)

/** This start as text, which [toStart] reads back whole. */
private fun RecordingStart.text(): String = listOf(at, zone.id, offset ?: "").joinToString("|")

private fun String.toStart(): RecordingStart {
    val (at, zone, offset) = split("|")
    return RecordingStart(Instant.parse(at), TimeZone.of(zone), offset.toIntOrNull())
}
