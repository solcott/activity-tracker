package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.BEST_EFFORT_DISTANCES
import io.github.solcott.activitytracker.lexicon.app.BestEffort
import kotlin.math.roundToLong

/**
 * An activity's fastest elapsed time over each standard distance it covers ([ActivityRecord.bestEfforts], goals/goal-marks), worked out
 * from its distance and time streams when it is saved, imported, combined or trimmed. Elapsed time counts stops along the way, as a race
 * clock does.
 */
object BestEfforts {
    private const val CM_PER_M = 100L

    /** The bests over each of [ActivityRecord.BEST_EFFORT_DISTANCES] the streams cover, shortest first; null without a distance stream. */
    fun of(streams: ActivityStreamData?): List<BestEffort>? {
        val samples = samples(streams) ?: return null
        return ActivityRecord.BEST_EFFORT_DISTANCES.mapNotNull { meters ->
                fastest(samples, meters * CM_PER_M)?.let { BestEffort(distance = meters, seconds = it) }
            }
            .ifEmpty { null }
    }

    /** The (seconds, centimeters) readings with a distance, in time order, its distance never going back; null with fewer than two. */
    private fun samples(streams: ActivityStreamData?): List<Pair<Long, Long>>? {
        val distance = streams?.distance ?: return null
        var furthest = Long.MIN_VALUE
        val out = ArrayList<Pair<Long, Long>>()
        streams.time.forEachIndexed { i, t ->
            val d = distance.getOrNull(i)?.toLong() ?: return@forEachIndexed
            if (d > furthest) {
                furthest = d
                out += t.toLong() to d
            }
        }
        return out.takeIf { it.size >= 2 }
    }

    /**
     * The fewest whole seconds (at least 1) between any reading and the moment, interpolated between readings, the activity had gone
     * [centimeters] further; null when it never did. One sweep: the end only moves forward as the start does.
     */
    private fun fastest(samples: List<Pair<Long, Long>>, centimeters: Long): Int? {
        var best: Double? = null
        var end = 1
        for (start in samples.indices) {
            val (startTime, startDistance) = samples[start]
            val goal = startDistance + centimeters
            if (end <= start) end = start + 1
            while (end < samples.size && samples[end].second < goal) end++
            if (end >= samples.size) break
            val (beforeTime, beforeDistance) = samples[end - 1]
            val (afterTime, afterDistance) = samples[end]
            val share = (goal - beforeDistance).toDouble() / (afterDistance - beforeDistance)
            val elapsed = beforeTime + (afterTime - beforeTime) * share - startTime
            if (best == null || elapsed < best) best = elapsed
        }
        return best?.roundToLong()?.coerceIn(1L, Int.MAX_VALUE.toLong())?.toInt()
    }
}
