package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.RecordedStart
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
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
import kotlinx.serialization.Serializable

/**
 * A corrected start of a recording as an edit carries it (feed/time-correction): [shiftMillis] from when it was recorded, never where to,
 * so applying it twice moves it once and a trim made meanwhile is kept. [utcOffset] is the offset it leaves, in minutes east of UTC, and
 * [recordedOffset] the one the device wrote, each null for none.
 */
@Serializable data class StartCorrection(val shiftMillis: Long, val utcOffset: Int?, val recordedOffset: Int?)

/** This recording with [correction] applied, or as it is when that is null. A combined activity has no recorded start to move from. */
fun ActivityRecord.withStart(correction: StartCorrection?): ActivityRecord {
    if (correction == null || combined != null) return this
    val recordedAt = recordedStart?.at ?: startedAt
    val restored = correction.shiftMillis == 0L && correction.utcOffset == correction.recordedOffset
    return copy(
        startedAt = recordedAt + correction.shiftMillis.milliseconds,
        utcOffset = correction.utcOffset,
        // What another app wrote in it is kept.
        recordedStart =
            if (restored) null else (recordedStart ?: RecordedStart()).copy(at = recordedAt, utcOffset = correction.recordedOffset),
    )
}

/** How far this recording was moved from when it was recorded: what its full track, kept on the recorded clock, is behind by. */
val ActivityRecord.startShift: Duration
    get() = recordedStart?.at?.let { startedAt - it } ?: Duration.ZERO

/**
 * Whether this activity's moment was corrected, not only its time zone: it starts at another moment than it was recorded, or it's a
 * combined activity holding a recording that does, which has no one recorded start to say.
 */
val ActivityRecord.isMoved: Boolean
    get() = recordedStart?.let { it.at != startedAt } == true

/** A start as the form has it: the moment [at], read in [zone], and the [offset] stored for it, null while none is. */
data class RecordingStart(val at: Instant, val zone: TimeZone, val offset: Int?) {
    val local: LocalDateTime
        get() = at.toLocalDateTime(zone)

    /** This start at the moment [at] in the same zone, whose offset there may be another one. */
    internal fun movedTo(at: Instant) = copy(at = at, offset = offset?.let { zone.minutesAt(at) })
}

/** Why a corrected start is refused. */
enum class StartProblem {
    EndsLaterThanNow,
    TooEarly,
}

/**
 * The rules for moving [record], a recording, to the right time (feed/time-correction). Where its stored offset is the [device] zone's own
 * at its start, it's read by that zone's rules, so a date across a daylight saving change gets the offset of its own day; any other offset
 * stays as it is.
 */
class RecordingTime(private val record: ActivityRecord, private val device: TimeZone) {
    /** As the device wrote it. */
    val recorded: RecordingStart =
        startOf(
            record.recordedStart?.at ?: record.startedAt,
            if (record.recordedStart != null) record.recordedStart?.utcOffset else record.utcOffset,
        )

    /** As stored now. */
    val saved: RecordingStart = startOf(record.startedAt, record.utcOffset)

    private fun startOf(at: Instant, offset: Int?) =
        RecordingStart(
            at,
            if (offset == null || device.minutesAt(at) == offset) device else UtcOffset(seconds = offset * SECONDS_PER_MINUTE).asTimeZone(),
            offset,
        )

    /**
     * [from] on [date] and at [time] of its clock, each as it was when null. The recorded seconds are kept, so the recorded minute again is
     * the recorded start, exactly; a time the clocks skipped moves forward by the gap.
     */
    fun picked(from: RecordingStart, date: LocalDate? = null, time: LocalTime? = null): RecordingStart {
        val shown = from.local
        val minute = LocalDateTime(date ?: shown.date, (time ?: shown.time).toMinute())
        val recordedThere = recorded.at.toLocalDateTime(from.zone)
        return when (minute) {
            shown.toMinute() -> from
            recordedThere.toMinute() -> from.movedTo(recorded.at)
            else -> {
                val seconds = LocalTime(minute.hour, minute.minute, recordedThere.second, recordedThere.nanosecond)
                from.movedTo(LocalDateTime(minute.date, seconds).toInstant(from.zone))
            }
        }
    }

    /** [from] moved to [shift] from the recorded start. */
    fun movedBy(from: RecordingStart, shift: Duration): RecordingStart = from.movedTo(recorded.at + shift)

    /** [from] in [zone]: at the same moment, or with [keepsClock] at the same time on the clock. */
    fun inZone(from: RecordingStart, zone: TimeZone, keepsClock: Boolean): RecordingStart {
        val at = if (keepsClock) from.local.toInstant(zone) else from.at
        return RecordingStart(at, zone, zone.minutesAt(at))
    }

    /** Whether putting [from] in [zone] changes what its clock reads, so the form asks which was right. */
    fun asksWhichWasRight(from: RecordingStart, zone: TimeZone): Boolean = from.local != from.at.toLocalDateTime(zone)

    /** How far [start] is from the recorded one. */
    fun shiftOf(start: RecordingStart): Duration = start.at - recorded.at

    /** Whether [start] is as recorded, moment and offset. */
    fun isRecorded(start: RecordingStart): Boolean = start.at == recorded.at && start.offset == recorded.offset

    /** What saving [start] changes, or null when that is what's stored. */
    fun correction(start: RecordingStart): StartCorrection? =
        if (start.at == saved.at && start.offset == saved.offset) null
        else StartCorrection(shiftOf(start).inWholeMilliseconds, start.offset, recorded.offset)

    /** Why [start] can't be saved at [now]; null when it can, as the stored and the recorded start always can. */
    fun problem(start: RecordingStart, now: Instant): StartProblem? =
        when {
            start.at == saved.at || start.at == recorded.at -> null
            start.at + record.elapsedTime.seconds > now -> StartProblem.EndsLaterThanNow
            start.at < EARLIEST -> StartProblem.TooEarly
            else -> null
        }

    private companion object {
        val EARLIEST = Instant.fromEpochSeconds(0)
    }
}

private fun TimeZone.minutesAt(at: Instant): Int = offsetAt(at).totalSeconds / SECONDS_PER_MINUTE

private fun LocalTime.toMinute() = LocalTime(hour, minute)

private fun LocalDateTime.toMinute() = LocalDateTime(date, time.toMinute())
