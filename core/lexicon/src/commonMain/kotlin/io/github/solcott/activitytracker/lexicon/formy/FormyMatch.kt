package io.github.solcott.activitytracker.lexicon.formy

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** A `space.for-my.activity` with its rkey: a record another app wrote, or one of our workouts in its for-my form. */
data class FormyWorkout(val rkey: String, val record: FormyActivityRecord)

/**
 * for-my.space's same-workout rules (`/docs/conventions`, "Same workout"), over two records of one athlete (feed/formy-activities). The
 * first rule that applies decides: the same rkey; the same original file hash; the same source service and id; then the same time and stats
 * by start precision, which [pairs] counts only when the match is unique both ways. Our own activities are compared in their for-my form,
 * as `formy-write` would publish them.
 */
object FormyMatch {
    /** Why two records are one workout. */
    enum class Rule {
        SAME_RKEY,
        SAME_FILE,
        SAME_SOURCE,
        SAME_TIME,
    }

    /** The rule that makes [x] and [w] one workout, or null; [Rule.SAME_TIME] is a candidate until [pairs] finds it unique. */
    fun rule(x: FormyWorkout, w: FormyWorkout): Rule? =
        when {
            x.rkey == w.rkey -> Rule.SAME_RKEY
            sameFile(x.record, w.record) -> Rule.SAME_FILE
            sameSource(x.record, w.record) -> Rule.SAME_SOURCE
            sameTime(x.record, w.record) -> Rule.SAME_TIME
            else -> null
        }

    /**
     * Each of [records] that is one of [workouts], by its rkey to the workout's: any of the first three rules, or the time rule when [x]
     * matches only that workout by time and it only [x].
     */
    fun pairs(records: List<FormyWorkout>, workouts: List<FormyWorkout>): Map<String, String> {
        val paired = mutableMapOf<String, String>()
        val candidates = mutableListOf<Pair<FormyWorkout, FormyWorkout>>()
        for (x in records) {
            val rules = workouts.map { it to rule(x, it) }
            val exact = rules.firstOrNull { (_, r) -> r != null && r != Rule.SAME_TIME }
            if (exact != null) paired[x.rkey] = exact.first.rkey
            else rules.filter { it.second == Rule.SAME_TIME }.forEach { candidates += x to it.first }
        }
        // A workout given at more than one start (a corrected one, at both) is still one workout.
        val distinct = candidates.distinctBy { (x, w) -> x.rkey to w.rkey }
        val byRecord = distinct.groupBy { it.first.rkey }
        val byWorkout = distinct.groupBy { it.second.rkey }
        for ((x, w) in distinct) {
            if (byRecord.getValue(x.rkey).size == 1 && byWorkout.getValue(w.rkey).size == 1) paired[x.rkey] = w.rkey
        }
        return paired
    }

    private fun sameFile(x: FormyActivityRecord, w: FormyActivityRecord): Boolean {
        val hashes = x.sources.orEmpty().mapNotNull { it.originalFileSha256?.lowercase() }.toSet()
        return w.sources.orEmpty().any { it.originalFileSha256?.lowercase() in hashes }
    }

    private fun sameSource(x: FormyActivityRecord, w: FormyActivityRecord): Boolean {
        val ids = x.sources.orEmpty().mapNotNull { s -> s.id?.let { s.service to it } }.toSet()
        return w.sources.orEmpty().any { s -> s.id != null && (s.service to s.id) in ids }
    }

    private fun sameTime(x: FormyActivityRecord, w: FormyActivityRecord): Boolean =
        if (x.isDayPrecision || w.isDayPrecision) sameDay(x, w) else sameInterval(x, w)

    @Suppress("ReturnCount") // Each case of the rule returns as soon as it decides.
    private fun sameInterval(x: FormyActivityRecord, w: FormyActivityRecord): Boolean {
        val durX = x.duration
        val durW = w.duration
        val startGap = (x.startedAt - w.startedAt).absoluteValue
        if (durX == null || durW == null) {
            return startGap <= MISSING_DURATION_START && sameSport(x, w) && distancesAgree(x, w)
        }
        if (durX <= 0 || durW <= 0) return false
        val endX = x.startedAt + durX.seconds
        val endW = w.startedAt + durW.seconds
        val overlap = (minOf(endX, endW) - maxOf(x.startedAt, w.startedAt)).inWholeMilliseconds / MS_PER_SECOND
        if (overlap <= 0 || overlap / min(durX, durW) < MIN_SHORTER_OVERLAP) return false
        if (overlap / max(durX, durW) >= MIN_LONGER_OVERLAP) return true
        return sameSport(x, w) && startGap <= NESTED_START
    }

    @Suppress("ReturnCount") // Each measure either rules the pair out or is skipped.
    private fun sameDay(x: FormyActivityRecord, w: FormyActivityRecord): Boolean {
        if (!sameSport(x, w) || x.localDay != w.localDay) return false
        val bothDistance = FormyValues.decimal(x.distance) != null && FormyValues.decimal(w.distance) != null
        val bothElapsed = x.elapsedTime != null && w.elapsedTime != null
        if (!bothDistance && !bothElapsed) return false
        if (bothDistance && !distancesAgree(x, w)) return false
        val elapsedX = x.elapsedTime
        val elapsedW = w.elapsedTime
        return elapsedX == null || elapsedW == null || within(elapsedX.toDouble(), elapsedW.toDouble(), ELAPSED_TOLERANCE)
    }

    private fun sameSport(x: FormyActivityRecord, w: FormyActivityRecord) = x.sport == w.sport

    /** Distances on both sides within 2%, or both under 100 m; a side with none fails. */
    private fun distancesAgree(x: FormyActivityRecord, w: FormyActivityRecord): Boolean {
        val a = FormyValues.decimal(x.distance)
        val b = FormyValues.decimal(w.distance)
        if (a == null || b == null) return false
        return (a < SHORT_DISTANCE && b < SHORT_DISTANCE) || within(a, b, DISTANCE_TOLERANCE)
    }

    private fun within(a: Double, b: Double, tolerance: Double): Boolean = abs(a - b) <= tolerance * max(a, b)

    /** Seconds: elapsed time, else moving time, as the rule falls back. */
    private val FormyActivityRecord.duration: Double?
        get() = (elapsedTime ?: movingTime)?.toDouble()

    /** The athlete's calendar day, as days since 1970: of a day-precision start, else the start at its offset, or in UTC with none. */
    private val FormyActivityRecord.localDay: Long
        get() {
            val offset = if (isDayPrecision) 0L else utcOffsetMinutes?.takeIf { it in FormyRecords.UTC_OFFSETS } ?: 0L
            return (startedAt.epochSeconds + offset * SECONDS_PER_MINUTE).floorDiv(SECONDS_PER_DAY)
        }

    /** `startedAtPrecision` for a record that gives only its start's day ([FormyRecords.DAY]). */
    const val DAY = FormyRecords.DAY
    private val MISSING_DURATION_START = 60.seconds
    private val NESTED_START = 10.minutes
    private const val MIN_SHORTER_OVERLAP = 0.85
    private const val MIN_LONGER_OVERLAP = 0.5
    private const val DISTANCE_TOLERANCE = 0.02
    private const val ELAPSED_TOLERANCE = 0.05
    private const val SHORT_DISTANCE = 100.0
    private const val MS_PER_SECOND = 1000.0
    private const val SECONDS_PER_MINUTE = 60L
    private const val SECONDS_PER_DAY = 86_400L
}
