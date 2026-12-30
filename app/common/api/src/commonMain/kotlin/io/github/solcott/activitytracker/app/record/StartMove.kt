package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.math.abs
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.LocalDate
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone
import kotlinx.datetime.toLocalDateTime

/** The moment [epochSeconds] on the clock [utcOffsetMinutes] from UTC. */
@Immutable
data class ShownStart(val epochSeconds: Long, val utcOffsetMinutes: Int) {
    internal val date: LocalDate
        get() =
            Instant.fromEpochSeconds(epochSeconds)
                .toLocalDateTime(UtcOffset(seconds = utcOffsetMinutes * SECONDS_PER_MINUTE).asTimeZone())
                .date

    internal val time: AppText
        get() = AppText.Time(epochSeconds, utcOffsetMinutes)
}

/**
 * After a picked time zone changed what the clock reads, the start each answer gives to which was right: the [moment], or the time on the
 * [clock], chosen when [keepsClock].
 */
@Immutable data class ZoneQuestion(val moment: ShownStart, val clock: ShownStart, val keepsClock: Boolean)

/**
 * What Edit activity's When strip has for a recording beside its date and start (feed/time-correction): how far it moves, its time zone,
 * and what was [recorded], to restore. A move is always from the recorded start.
 */
@Immutable
data class StartMove(
    /** The activity's sport ([Sport]), which the line under the fields names it by. */
    val sport: String = Sport.OTHER,
    /** From its start to its end, pauses included. */
    val elapsedSeconds: Long = 0,
    /** The recorded start while the start or the time zone is another; null while both are as recorded. */
    val recorded: ShownStart? = null,
    /** How far it starts after the recorded start, before it when negative. */
    val shiftSeconds: Long = 0,
    /** The strip takes an amount ([later], [hours] and [minutes]) in place of a date and time. */
    val byAmount: Boolean = false,
    val later: Boolean = true,
    val hours: TextFieldState = textFieldStateOf(""),
    val minutes: TextFieldState = textFieldStateOf(""),
    /** The zone picked here; null before one is, when only an offset is known ([utcOffsetMinutes]). */
    val zone: TimeZoneOption? = null,
    /** The offset from UTC stored with it, null when it has none. */
    val utcOffsetMinutes: Int? = null,
    /** Every zone the athlete can pick, by id. */
    val zones: ImmutableList<TimeZoneOption> = persistentListOf(),
    val question: ZoneQuestion? = null,
) {
    /** Whether only the time zone is corrected: the moment is the recorded one. */
    val zoneOnly: Boolean
        get() = recorded != null && shiftSeconds == 0L

    companion object {
        /** The most hours an amount takes; a clock further off is put right by picking the time. */
        const val MAX_HOURS: Int = 99
        const val MAX_MINUTES: Int = 59
    }
}

/** What the When strip of a recording says (feed/time-correction), for the shared and the native forms. */
object StartMoveTexts {
    val byAmount: AppText = AppText.named("move_by_amount")
    val byTime: AppText = AppText.named("move_by_time")
    val earlier: AppText = AppText.named("move_direction_earlier")
    val later: AppText = AppText.named("move_direction_later")
    val question: AppText = AppText.named("move_zone_question")
    val restoreSpoken: AppText = AppText.named("move_restore_spoken")

    /** Why a start can't be saved. */
    val endsLaterThanNow: AppText = AppText.named("move_wrong_end")
    val tooEarly: AppText = AppText.named("move_wrong_early")
    val wrongAmount: AppText = AppText.named("move_wrong_amount", AppText.whole(StartMove.MAX_HOURS), AppText.whole(StartMove.MAX_MINUTES))

    /** "Recorded Fri, Dec 26 · 12:10 AM", the date with its year when that isn't the shown start's; null while it's as recorded. */
    fun recorded(fields: EntryFields): AppText? = recordedValue(fields)?.let { AppText.named("move_recorded", it) }

    private fun recordedValue(fields: EntryFields): AppText? =
        fields.move?.recorded?.let {
            val day = if (it.date.year == fields.date.year) DateText.weekdayDate(it.date) else DateText.of(it.date)
            AppText.dotted(day, it.time)
        }

    /** What a screen reader calls [label]'s field, the date's or the start's: "Started, recorded as Fri, Dec 26 · 12:10 AM". */
    fun spoken(label: AppText, fields: EntryFields): AppText =
        recordedValue(fields)?.let { AppText.named("entry_spoken_recorded", label, it) } ?: label

    /** Under an amount, the start it gives: "Starts Fri, Dec 26 · 7:10 AM"; null for one that can't be used. */
    fun result(fields: EntryFields): AppText? {
        if (fields.startProblem == wrongAmount) return null
        val start = ShownStart(fields.startSeconds, fields.utcOffsetMinutes)
        return AppText.named("move_result", AppText.dotted(DateText.weekdayDate(start.date), start.time))
    }

    /** The time zone field: the zone picked, else the stored offset ("UTC-07:00"), or that none was recorded. */
    fun zone(move: StartMove): AppText {
        val offset = move.utcOffsetMinutes
        return when {
            move.zone != null -> TimeZoneTexts.option(move.zone)
            offset == null -> AppText.named("move_zone_none")
            offset == 0 -> AppText.written("UTC")
            else -> AppText.written("UTC${UtcOffset(seconds = offset * SECONDS_PER_MINUTE)}")
        }
    }

    /** Those of [move]'s zones that [query] finds. */
    fun zones(move: StartMove, query: String): List<TimeZoneOption> = TimeZoneTexts.find(move.zones, query)

    /** The two answers: "Same moment, 1:00 AM" and "Same clock time, 9:00 AM", each with its day when they fall on two. */
    fun moment(question: ZoneQuestion): AppText = AppText.named("move_zone_moment", answer(question.moment, question.clock))

    fun clock(question: ZoneQuestion): AppText = AppText.named("move_zone_clock", answer(question.clock, question.moment))

    private fun answer(start: ShownStart, other: ShownStart): AppText =
        if (start.date == other.date) start.time else AppText.named("page_start_value", DateText.weekdayDate(start.date), start.time)

    /**
     * Under the fields, what the correction does: "Moves the whole ride 7 hours later. Its length, laps and charts stay the same.", that
     * race results leave it out, and that whoever sees its start sees it was edited; null while it's as recorded or the amount typed can't
     * be used.
     */
    fun line(fields: EntryFields): AppText? {
        val move = fields.move?.takeIf { it.recorded != null && fields.startProblem != wrongAmount } ?: return null
        val dive = move.sport == Sport.DIVE
        val seen = AppText.named("move_seen")
        val changes =
            if (move.zoneOnly) listOf(AppText.named("move_zone_only"))
            else
                listOfNotNull(
                    AppText.named(if (dive) "move_line_dive" else "move_line", noun(move.sport), amount(move.shiftSeconds)),
                    AppText.named("move_races").takeUnless { dive },
                )
        return AppText.sentences(changes + seen)
    }

    /** "7 hours later", "9,491 days and 7 hours later". */
    private fun amount(shiftSeconds: Long): AppText {
        val minutes = abs(shiftSeconds) / SECONDS_PER_MINUTE
        // A day off reads as 24 hours, as an amount is typed; from there on in days.
        val days = if (minutes > StartMove.MAX_HOURS * MINUTES_PER_HOUR + StartMove.MAX_MINUTES) minutes / MINUTES_PER_DAY else 0
        val left = minutes - days * MINUTES_PER_DAY
        val parts =
            listOf(
                    "duration_days" to days,
                    "stat_spoken_hours" to left / MINUTES_PER_HOUR,
                    "stat_spoken_minutes" to left % MINUTES_PER_HOUR,
                )
                .filter { (_, count) -> count > 0 }
                .map { (name, count) -> AppText.count(name, count) }
        val length = AppText.prose(parts) ?: AppText.named("move_under_a_minute")
        return AppText.named(if (shiftSeconds < 0) "move_amount_earlier" else "move_amount_later", length)
    }

    private const val MINUTES_PER_HOUR = 60L
    private const val MINUTES_PER_DAY = 1440L
}

/** What the line calls an activity of [sport]: "ride", "run", or "activity" for one without a noun of its own. */
private fun noun(sport: String): AppText = AppText.named("move_noun_${sport.takeIf { it in NOUNS } ?: Sport.OTHER}")

private val NOUNS = setOf(Sport.RIDE, Sport.RUN, Sport.WALK, Sport.HIKE, Sport.SWIM, Sport.DIVE)
