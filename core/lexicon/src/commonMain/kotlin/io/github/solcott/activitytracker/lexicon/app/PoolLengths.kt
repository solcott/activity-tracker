package io.github.solcott.activitytracker.lexicon.app

import kotlin.math.abs
import kotlin.math.roundToInt

/** Pool lengths in centimeters, as `poolLength` holds them on an activity and a venue, in the unit the pool was built in. */
object PoolLengths {
    /**
     * The whole yards a pool of [centimeters] is, or null for one measured in meters: whole meters first, so a 32 m pool isn't 35 yards.
     */
    fun wholeYards(centimeters: Int): Int? {
        val yards = centimeters / CM_PER_YARD
        val whole = yards.roundToInt()
        return whole.takeIf { it > 0 && centimeters % CM_PER_M != 0 && abs(yards - it) < YARD_TOLERANCE }
    }

    /** A pool of [centimeters] in the nearest whole meters. */
    fun wholeMeters(centimeters: Int): Int = (centimeters / CM_PER_M.toDouble()).roundToInt()

    private const val CM_PER_YARD = 91.44
    private const val CM_PER_M = 100
    private const val YARD_TOLERANCE = 0.02
}
