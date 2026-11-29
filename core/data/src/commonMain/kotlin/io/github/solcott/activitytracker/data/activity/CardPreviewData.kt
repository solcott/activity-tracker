package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.Lap
import io.github.solcott.activitytracker.lexicon.app.LapIntensity
import io.github.solcott.activitytracker.lexicon.app.SkiRun
import io.github.solcott.activitytracker.lexicon.app.Sport

/**
 * The small previews a feed card can show in place of a map (feed/feed-cards), built from an activity's streams when it is saved and
 * written on its record: [ActivityRecord.lapSpeeds], [ActivityRecord.depthProfile] and [ActivityRecord.skiRuns]. Each is at most
 * [ActivityRecord.MAX_PREVIEW] numbers, so a record stays small; the record's tiers split them like any summary field.
 */
object CardPreviewData {
    /** Fewer laps than this aren't splits worth drawing. */
    const val MIN_LAPS = 2

    /**
     * Millimeters per second: each active lap's average speed (its own, or its distance over its moving time), rest laps left out; null
     * with fewer than [MIN_LAPS] or when a lap has no speed to give, so a chart never has holes.
     */
    fun lapSpeeds(streams: ActivityStreamData?): List<Long>? {
        val speeds = activeLaps(streams).map(::speedOf)
        return speeds.takeIf { it.size >= MIN_LAPS && null !in it }?.filterNotNull()?.take(ActivityRecord.MAX_PREVIEW)
    }

    private fun activeLaps(streams: ActivityStreamData?): List<Lap> = streams?.laps.orEmpty().filter { it.intensity != LapIntensity.REST }

    private fun speedOf(lap: Lap): Long? {
        val seconds = lap.moving ?: lap.elapsed
        val fromDistance = lap.distance?.takeIf { seconds > 0 }?.let { it.toLong() * MM_PER_M / seconds }
        return lap.avgSpeed?.toLong() ?: fromDistance
    }

    /**
     * Centimeters: the depth at [ActivityRecord.MAX_PREVIEW] evenly spaced moments from the first sample to the last, each the latest
     * reading at or before it; null without a depth stream.
     */
    fun depthProfile(streams: ActivityStreamData?): List<Long>? {
        val depth = streams?.depth.orEmpty()
        val readings = streams?.time.orEmpty().withIndex().mapNotNull { (i, t) -> depth.getOrNull(i)?.let { t to it } }
        val start = readings.firstOrNull()?.first
        val end = readings.lastOrNull()?.first
        if (start == null || end == null || end <= start) return null
        val count = ActivityRecord.MAX_PREVIEW
        var at = 0
        return List(count) { i ->
            val t = start + (end - start).toLong() * i / (count - 1)
            while (at + 1 < readings.size && readings[at + 1].first <= t) at++
            readings[at].second.toLong().coerceAtLeast(0)
        }
    }

    /** A resort ski or snowboard day's run laps (rest laps are the lifts), each its time and descent; null for any other sport. */
    fun skiRuns(sport: String, streams: ActivityStreamData?): List<SkiRun>? =
        activeLaps(streams)
            .takeIf { sport == Sport.SKI || sport == Sport.SNOWBOARD }
            ?.take(ActivityRecord.MAX_PREVIEW)
            ?.map { SkiRun(it.elapsed.toLong(), (it.descent ?: 0).toLong().coerceAtLeast(0)) }
            ?.ifEmpty { null }

    private const val MM_PER_M = 1000L
}
