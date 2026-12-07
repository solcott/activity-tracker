package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.Lap
import io.github.solcott.activitytracker.lexicon.app.LapIntensity
import io.github.solcott.activitytracker.lexicon.app.MAX_PREVIEW
import io.github.solcott.activitytracker.lexicon.app.SegmentSport
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SkiRun

/**
 * The small previews a feed card can show in place of a map (feed/feed-cards), built from an activity's streams when it is saved and
 * written on its record: [ActivityRecord.lapSpeeds], [ActivityRecord.depthProfile] and [ActivityRecord.skiRuns]. Each is at most
 * [ActivityRecord.MAX_PREVIEW] numbers, so a record stays small; the record's tiers split them like any summary field.
 */
object CardPreviewData {
    /** Fewer laps than this aren't splits worth drawing. */
    const val MIN_LAPS = 2

    /** Fewer depth points than this aren't a line. */
    const val MIN_DEPTH_POINTS = 2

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
}
