package io.github.solcott.activitytracker.app.detail

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView

/** When an activity ran: from [startEpochSeconds] for [elapsedSeconds], on the clock [utcOffsetMinutes] from UTC when it's known. */
@Immutable
data class ActivitySpan(val startEpochSeconds: Long, val elapsedSeconds: Long, val utcOffsetMinutes: Int? = null) {
    val endEpochSeconds: Long
        get() = startEpochSeconds + elapsedSeconds

    companion object {
        fun of(record: ActivityRecord): ActivitySpan = ActivitySpan(record.startedAt.epochSeconds, record.elapsedTime, record.utcOffset)
    }
}

/** One candidate's two lanes, as fractions of the picker's axis (0 its left end, 1 its right): this activity's and the candidate's. */
@Immutable
data class CombineLane(val ownStart: Double, val ownEnd: Double, val otherStart: Double, val otherEnd: Double) {
    /** Whether the two lanes overlap. */
    val overlaps: Boolean
        get() = otherStart < ownEnd && ownStart < otherEnd
}

/**
 * The combine picker's time bars (feed/combined-activities): every candidate and this activity on one axis, from the earliest start among
 * them to the latest end, so the rows can be compared down the list.
 */
object CombineLanes {
    /** [candidate]'s lanes beside [own], on the axis spanning [own] and every one of [candidates]. */
    fun of(own: ActivitySpan, candidates: List<ActivityView>, candidate: ActivityView): CombineLane {
        val spans = candidates.map { ActivitySpan.of(it.record) } + own
        val from = spans.minOf { it.startEpochSeconds }
        val to = spans.maxOf { it.endEpochSeconds }
        val length = (to - from).coerceAtLeast(1).toDouble()
        fun at(epochSeconds: Long) = ((epochSeconds - from) / length).coerceIn(0.0, 1.0)
        val other = ActivitySpan.of(candidate.record)
        return CombineLane(at(own.startEpochSeconds), at(own.endEpochSeconds), at(other.startEpochSeconds), at(other.endEpochSeconds))
    }
}
