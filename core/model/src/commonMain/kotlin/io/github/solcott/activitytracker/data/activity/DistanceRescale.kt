package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.Lap
import kotlin.math.roundToLong

/**
 * A distance corrected [from] one total [to] another, in meters (feed/figure-corrections), and what it does to the figures and charts that
 * come from distance: all scaled by the same share, so laps, charts, trims and exports agree with the total. Times, heart rate, power,
 * cadence and altitude are as recorded.
 *
 * Everything is stored in whole units, so each value goes back to what it was at the [recorded] total first and from there to the new one:
 * that undoes an earlier correction's rounding, where scaling straight on would add to it each time.
 */
class DistanceRescale(val from: Long, val to: Long, val recorded: Long = from) {
    init {
        require(from > 0 && to > 0 && recorded > 0) { "Nothing to rescale from $from to $to m, recorded as $recorded m" }
    }

    private val back = recorded.toDouble() / from
    private val on = to.toDouble() / recorded

    /** [data] with its distance and speed charts, and its laps' and legs' distances and speeds, rescaled. */
    fun streams(data: ActivityStreamData): ActivityStreamData {
        val laps = data.laps?.let { laps -> laps.zip(totalled(laps.map(Lap::distance))) { lap, meters -> lap.copy(distance = meters) } }
        val legs = data.legs?.let { legs -> legs.zip(totalled(legs.map { it.distance })) { leg, meters -> leg.copy(distance = meters) } }
        return data.copy(
            distance = data.distance?.map(::scaled),
            speed = data.speed?.map(::scaled),
            laps = laps?.map { it.copy(avgSpeed = scaled(it.avgSpeed), maxSpeed = scaled(it.maxSpeed)) },
            legs = legs?.map { it.copy(avgSpeed = scaled(it.avgSpeed), maxSpeed = scaled(it.maxSpeed)) },
        )
    }

    /** [record] at the new total, with its fastest speed and distance per stroke rescaled; its averages and bests are the caller's. */
    fun record(record: ActivityRecord): ActivityRecord =
        record.copy(
            distance = to,
            maxSpeed = record.maxSpeed?.let(::scaled),
            avgStrokeDistance = scaled(record.avgStrokeDistance),
        )

    private fun scaled(value: Long): Long = ((value * back).roundToLong() * on).roundToLong()

    private fun scaled(value: Int?): Int? = value?.let { scaled(it.toLong()).toInt() }

    /** [parts] scaled so that, however each is rounded, they still add up to their total scaled. */
    private fun totalled(parts: List<Int?>): List<Int?> {
        var total = 0L
        return parts.map { part ->
            if (part == null) return@map null
            val before = scaled(total)
            total += part
            (scaled(total) - before).toInt()
        }
    }
}
