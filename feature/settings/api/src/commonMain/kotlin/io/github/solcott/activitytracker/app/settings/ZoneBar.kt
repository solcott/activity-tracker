package io.github.solcott.activitytracker.app.settings

import io.github.solcott.activitytracker.data.training.Zone

/**
 * A set of zones drawn as one bar of segments, each as wide as its zone's range, darker toward the hardest; both UIs draw it from these .
 * The bar only pictures the zones: their rows say each one, so screen readers skip it.
 */
object ZoneBar {
    /** How much darker than the first segment each step goes: the last segment is the full brand colour, the first this share of it. */
    private const val FIRST_TONE = 0.2f

    /**
     * Each zone's share of the bar, in the zones' order. A zone open at either end ("0–116 bpm", "180+ bpm", the slowest or fastest pace)
     * has no width of its own, so it takes the median of the bounded ones; with none bounded, every zone is as wide.
     */
    fun weights(zones: List<Zone>): List<Int> {
        val bounded = zones.mapNotNull { zone -> zone.high?.takeIf { zone.low > 0 }?.let { it - zone.low + 1 } }.sorted()
        val open = bounded.getOrNull(bounded.size / 2) ?: 1
        return zones.map { zone ->
            val high = zone.high
            if (high == null || zone.low == 0) open else (high - zone.low + 1).coerceAtLeast(1)
        }
    }

    /** How strong the brand colour is in the segment at [index] of [count], from [FIRST_TONE] for the first to 1 for the last. */
    fun tone(index: Int, count: Int): Float =
        if (count <= 1) 1f else FIRST_TONE + (1f - FIRST_TONE) * index.coerceIn(0, count - 1) / (count - 1)
}
