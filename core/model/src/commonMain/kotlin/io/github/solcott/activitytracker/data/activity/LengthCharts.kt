package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.data.units.UnitFactors.CM_PER_M
import io.github.solcott.activitytracker.data.units.UnitFactors.MM_PER_M
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.Lap
import io.github.solcott.activitytracker.lexicon.app.Length
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * A swim's distance and speed as its [lengths] tell them (feed/length-editor): steady from wall to wall and still while resting, each
 * length an equal share of [distance] meters, so charts, laps and the total agree. A watch measures nothing between the walls, so this is
 * all a pool swim's charts can say.
 */
internal class LengthCharts(private val lengths: List<Length>, distance: Long) {
    private val swum = lengths.filter { it.isSwum }
    private val each = if (swum.isEmpty()) 0.0 else distance.toDouble() / swum.size

    /** Millimeters per second of the fastest length; null when none took any time. */
    fun fastest(): Int? = fastest(swum)

    /**
     * [data] with its distance and speed charts, where it has them, and its laps' distances and speeds, from these lengths. [before] are
     * the lengths its laps' moving times count now.
     */
    fun over(data: ActivityStreamData, before: List<Length>): ActivityStreamData =
        data.copy(
            distance = data.distance?.let { data.time.map(::centimetersAt) },
            speed = data.speed?.let { data.time.map(::speedAt) },
            laps = data.laps?.let { laps(it, before) },
        )

    private val walls: List<Double> = lengths.runningFold(0.0) { meters, length -> if (length.isSwum) meters + each else meters }

    private fun centimetersAt(time: Int): Int {
        val index = at(time)
        if (index < 0) return 0
        val length = lengths[index]
        val share = if (!length.isSwum) 0.0 else if (length.elapsed <= 0) 1.0 else ((time - length.start).toDouble() / length.elapsed)
        return ((walls[index] + each * share.coerceIn(0.0, 1.0)) * CM_PER_M).roundToInt()
    }

    private fun speedAt(time: Int): Int {
        val length = lengths.getOrNull(at(time))?.takeIf { time < it.start + it.elapsed } ?: return 0
        return if (length.isSwum) speed(length) ?: 0 else 0
    }

    /** The last length that started by [time], or -1 before the first. */
    private fun at(time: Int): Int {
        val found = lengths.binarySearchBy(time) { it.start }
        return if (found >= 0) lengths.indexOfLast { it.start == time } else -found - 2
    }

    private fun speed(length: Length): Int? = (each * MM_PER_M / length.elapsed).takeIf { length.elapsed > 0 }?.roundToInt()

    private fun fastest(of: List<Length>): Int? = of.mapNotNull(::speed).maxOrNull()

    /** Every length counts in the last of [laps] that had started when it did, so the laps add up to the swim. */
    private fun laps(laps: List<Lap>, before: List<Length>): List<Lap> {
        if (laps.isEmpty()) return laps
        fun byLap(of: List<Length>) = of.groupBy { length -> laps.indexOfLast { it.start <= length.start }.coerceAtLeast(0) }
        fun rests(of: List<Length>?) = of.orEmpty().filterNot { it.isSwum }.sumOf { it.elapsed }
        val now = byLap(lengths)
        val then = byLap(before)
        var total = 0
        return laps.mapIndexed { i, lap ->
            val inLap = now[i].orEmpty().filter { it.isSwum }
            val from = meters(total)
            total += inLap.size
            val distance = (meters(total) - from).toInt()
            val moving = lap.moving?.let { (it + rests(then[i]) - rests(now[i])).coerceAtLeast(0) }
            val average = (distance.toDouble() * MM_PER_M / (moving ?: lap.elapsed).coerceAtLeast(1)).roundToInt()
            lap.copy(
                distance = distance.takeIf { it > 0 || lap.distance != null },
                moving = moving,
                avgSpeed = average.takeIf { lap.avgSpeed != null },
                maxSpeed = lap.maxSpeed?.let { fastest(inLap) ?: 0 },
            )
        }
    }

    private fun meters(count: Int): Long = (each * count).roundToLong()
}
