package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.CardSet
import io.github.solcott.activitytracker.lexicon.app.Lap
import io.github.solcott.activitytracker.lexicon.app.LapIntensity
import io.github.solcott.activitytracker.lexicon.app.MAX_PREVIEW
import io.github.solcott.activitytracker.lexicon.app.SegmentSport
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SkiRun
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import io.github.solcott.activitytracker.lexicon.app.TypedFigureMarks
import io.github.solcott.activitytracker.lexicon.app.WorkoutSet
import kotlin.math.roundToInt

/**
 * The small summaries an activity's picture is drawn from in place of a map (feed/effort-pictures), built from its streams when it is saved
 * and written on its record: its laps' speeds, depth, ski runs, sets, pool lengths, heart rate and power. Each has the lexicon's limit, so
 * a record stays small; the record's tiers split them like any summary field.
 */
@Suppress("TooManyFunctions") // One per summary, each asked for by itself too.
object CardPreviewData {
    /** Fewer laps than this aren't splits worth drawing. */
    const val MIN_LAPS = 2

    /** Fewer depth points than this aren't a line. */
    const val MIN_DEPTH_POINTS = 2

    /**
     * [record] with every summary [streams] give over its elapsed time, and none it held before but a typed [lengthCount][typedCount]: what
     * a save, a combine and a trim write.
     */
    fun summarized(record: ActivityRecord, streams: ActivityStreamData?): ActivityRecord =
        record
            .copy(
                lapSpeeds = lapSpeeds(streams),
                depthProfile = depthProfile(streams, record.elapsedTime),
                skiRuns = skiRuns(record.sport, record.subSport, streams),
                lengthTimes = lengthTimes(streams),
                lengthRests = lengthRests(streams),
                lengthCount = lengthCount(streams) ?: typedCount(record),
                heartRateProfile = heartRateProfile(streams, record.elapsedTime),
                powerProfile = powerProfile(streams, record.elapsedTime),
            )
            .withSets(streams)

    /** This record with [streams]' set summaries in place of its own, or none when they hold no sets. */
    fun ActivityRecord.withSets(streams: ActivityStreamData?): ActivityRecord =
        copy(setPreview = setPreview(streams), setCount = setCount(streams), setVolume = setVolume(streams))

    /**
     * [record] without its lengths' summaries: they are core, at the activity's own tier, so an activity whose lengths are stored narrower
     * than it gives none (feed/effort-pictures), nor says they were corrected (feed/length-editor). A number typed for a manual swim is at
     * the activity's own tier, so it stays, as a corrected pool's recorded length does beside the pool's.
     */
    fun withoutCore(record: ActivityRecord): ActivityRecord =
        record.copy(
            lengthTimes = null,
            lengthRests = null,
            lengthCount = typedCount(record),
            typedFigures = record.typedFigures?.minus(TypedFigure.LENGTHS)?.ifEmpty { null },
        )

    /**
     * [record] with its lengths' summaries from [streams] where it holds none ([withoutCore] took them): for one whose lengths are stored
     * at its own tier. With them comes the mark of corrected ones.
     */
    fun withCore(record: ActivityRecord, streams: ActivityStreamData?): ActivityRecord {
        if (record.lengthTimes != null) return record
        val corrected = streams?.lengths != null && (streams.recordedLengths != null || record.recordedPoolLength != null)
        val marks = if (corrected) record.typedFigures.orEmpty() + TypedFigure.LENGTHS else record.typedFigures
        return record.copy(
            lengthTimes = lengthTimes(streams),
            lengthRests = lengthRests(streams),
            lengthCount = lengthCount(streams) ?: typedCount(record),
            typedFigures = marks?.let(TypedFigureMarks::ordered),
        )
    }

    /** The number of lengths typed for [record]: a count with no lengths behind it; null for a recorded swim's. */
    private fun typedCount(record: ActivityRecord): Int? = record.lengthCount.takeIf { record.lengthTimes == null }

    /**
     * Millimeters per second: each active lap's average speed ([averageSpeed], as the lap table reads it), rest laps left out; null with
     * fewer than [MIN_LAPS] or when a lap has no speed to give, so a chart never has holes.
     */
    fun lapSpeeds(streams: ActivityStreamData?): List<Long>? {
        val speeds = activeLaps(streams).map(Lap::averageSpeed)
        return speeds.takeIf { it.size >= MIN_LAPS && null !in it }?.filterNotNull()?.take(ActivityRecord.MAX_PREVIEW)
    }

    private fun activeLaps(streams: ActivityStreamData?): List<Lap> = streams?.laps.orEmpty().filter { it.intensity != LapIntensity.REST }

    /**
     * Centimeters: the depth at [ActivityRecord.MAX_PREVIEW] evenly spaced moments from the activity's start to its end ([elapsed]
     * seconds), as the card spreads it over its elapsed time: each the latest reading at or before it, the surface before the first; null
     * without a depth stream.
     */
    fun depthProfile(streams: ActivityStreamData?, elapsed: Long): List<Long>? {
        val depth = streams?.depth.orEmpty()
        val readings = streams?.time.orEmpty().withIndex().mapNotNull { (i, t) -> depth.getOrNull(i)?.let { t.toLong() to it } }
        if (readings.isEmpty() || elapsed <= 0) return null
        val count = ActivityRecord.MAX_PREVIEW
        var next = 0
        return List(count) { i ->
            val t = elapsed * i / (count - 1)
            while (next < readings.size && readings[next].first <= t) next++
            if (next == 0) 0L else readings[next - 1].second.toLong().coerceAtLeast(0)
        }
    }

    /**
     * A resort ski or snowboard day's run laps (rest laps are the lifts), each its time and descent; null for any other sport or sub-sport,
     * a backcountry day's laps included: resort days are the ones that match alpine segments ([SegmentSport]).
     */
    fun skiRuns(sport: String, subSport: String?, streams: ActivityStreamData?): List<SkiRun>? =
        activeLaps(streams)
            .takeIf { SegmentSport.of(sport, subSport)?.group == SegmentSportGroup.ALPINE }
            ?.take(ActivityRecord.MAX_PREVIEW)
            ?.map { SkiRun(it.elapsed.toLong(), descent = (it.descent ?: 0).toLong().coerceAtLeast(0)) }
            ?.ifEmpty { null }

    private fun activeSets(streams: ActivityStreamData?): List<WorkoutSet> = streams?.sets.orEmpty().filter { it.rest != true }

    /** A workout's first [ActivityRecord.MAX_SET_PREVIEW] sets, rests left out; null without sets. */
    fun setPreview(streams: ActivityStreamData?): List<CardSet>? =
        activeSets(streams)
            .take(ActivityRecord.MAX_SET_PREVIEW)
            .map {
                CardSet(
                    category = it.category?.take(CardSet.MAX_CATEGORY_LENGTH),
                    exercise = it.exercise?.take(CardSet.MAX_EXERCISE_LENGTH),
                    reps = it.reps?.coerceAtLeast(0),
                    weight = it.weight?.coerceAtLeast(0),
                )
            }
            .ifEmpty { null }

    /** All a workout's sets, rests left out, those past [setPreview]'s included; null without sets. */
    fun setCount(streams: ActivityStreamData?): Int? = activeSets(streams).size.takeIf { it > 0 }

    /** Grams: weight times reps over every set that has both; null when that's nothing. */
    fun setVolume(streams: ActivityStreamData?): Long? =
        activeSets(streams).sumOf { (it.weight ?: 0).coerceAtLeast(0).toLong() * (it.reps ?: 0).coerceAtLeast(0) }.takeIf { it > 0 }

    /**
     * Seconds each length of a pool swim took, rests left out; past [ActivityRecord.MAX_LENGTH_TIMES], neighbors averaged evenly into that
     * many so they still span the swim. Null without lengths.
     */
    fun lengthTimes(streams: ActivityStreamData?): List<Int>? {
        val times = streams?.lengths.orEmpty().filter { it.rest != true }.map { it.elapsed.coerceAtLeast(0) }
        val groups = times.indices.groupBy { lengthBar(it, times.size) }
        return groups.values.map { bar -> bar.map { times[it] }.average().roundToInt() }.ifEmpty { null }
    }

    /** The positions in [lengthTimes] of the lengths rested after, before another; null without any. */
    fun lengthRests(streams: ActivityStreamData?): List<Int>? {
        val lengths = streams?.lengths.orEmpty()
        val count = lengths.count { it.rest != true }
        var swum = 0
        val rests = buildSet {
            for (length in lengths) {
                if (length.rest != true) swum++ else if (swum in 1..<count) add(lengthBar(swum - 1, count))
            }
        }
        return rests.toList().ifEmpty { null }
    }

    /** All a swim's lengths, rests left out; null without any. */
    fun lengthCount(streams: ActivityStreamData?): Int? = streams?.lengths.orEmpty().count { it.rest != true }.takeIf { it > 0 }

    /** Where the length at [index] of [count] falls among at most [ActivityRecord.MAX_LENGTH_TIMES]. */
    private fun lengthBar(index: Int, count: Int): Int =
        if (count <= ActivityRecord.MAX_LENGTH_TIMES) index else (index.toLong() * ActivityRecord.MAX_LENGTH_TIMES / count).toInt()

    /** Beats per minute over the activity's [elapsed] seconds, as [profile] reads it. A reading of 0 is a strap that lost contact. */
    fun heartRateProfile(streams: ActivityStreamData?, elapsed: Long): List<Int>? =
        profile(streams?.time, streams?.heartRate?.map { bpm -> bpm?.takeIf { it > 0 } }, elapsed)

    /** Watts over the activity's [elapsed] seconds, as [profile] reads it. */
    fun powerProfile(streams: ActivityStreamData?, elapsed: Long): List<Int>? = profile(streams?.time, streams?.power, elapsed)

    /**
     * [values]' average over each of [PROFILE_PARTS] equal parts of [elapsed]: 0 where nothing was recorded, and at least 1 where something
     * was, so coasting isn't a gap. A reading holds until the next sample, for at most [MAX_HOLD_SECONDS], so a file that skips seconds has
     * no holes and a pause or a dropout does. Null with fewer than [MIN_PROFILE_PARTS] parts recorded, or nothing above 0.
     */
    private fun profile(time: List<Int>?, values: List<Int?>?, elapsed: Long): List<Int>? {
        val readings = values.orEmpty().filterNotNull()
        if (readings.size < 2 || readings.none { it > 0 }) return null
        val part = elapsed.toDouble() / PROFILE_PARTS
        val sums = DoubleArray(PROFILE_PARTS)
        val held = DoubleArray(PROFILE_PARTS)
        for (hold in holds(time.orEmpty(), values.orEmpty(), elapsed)) {
            for (p in (hold.from / part).toInt()..minOf((hold.until / part).toInt(), PROFILE_PARTS - 1)) {
                val seconds = (minOf(hold.until, (p + 1) * part) - maxOf(hold.from, p * part)).coerceAtLeast(0.0)
                sums[p] += hold.value * seconds
                held[p] += seconds
            }
        }
        return List(PROFILE_PARTS) { p -> if (held[p] > 0) (sums[p] / held[p]).roundToInt().coerceAtLeast(1) else 0 }
            .takeIf { held.count { seconds -> seconds > 0 } >= MIN_PROFILE_PARTS }
    }

    /** A reading and the seconds it held, [from] until [until]. */
    private class Hold(val value: Int, val from: Double, val until: Double)

    /** Each of [values]' readings over the seconds it held, none before the start or past [elapsed]. */
    private fun holds(time: List<Int>, values: List<Int?>, elapsed: Long): List<Hold> =
        time.indices.mapNotNull { i ->
            val from = time[i].toDouble()
            val until = minOf(time.getOrNull(i + 1)?.toDouble() ?: (from + 1), from + MAX_HOLD_SECONDS, elapsed.toDouble())
            values.getOrNull(i)?.takeIf { from >= 0 && until > from }?.let { Hold(it.coerceAtLeast(0), from, until) }
        }

    private const val PROFILE_PARTS = ActivityRecord.MAX_HEART_RATE_PROFILE

    /** Fewer recorded parts than this aren't a line. */
    const val MIN_PROFILE_PARTS = 2

    private const val MAX_HOLD_SECONDS = 30.0
}
