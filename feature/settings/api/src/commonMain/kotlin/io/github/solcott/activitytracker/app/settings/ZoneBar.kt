package io.github.solcott.activitytracker.app.settings

import io.github.solcott.activitytracker.data.chart.ZoneTone
import io.github.solcott.activitytracker.data.training.Zone

/**
 * A set of zones drawn as one bar of segments, each as wide as its zone's range and in its zone's palette colour, as an activity's zone
 * times colour it (DESIGN.md "The Zone Palette Rule"); both UIs draw it from these. The bar only pictures the zones: their rows say each
 * one, so screen readers skip it.
 */
object ZoneBar {
    /**
     * Each zone's share of the bar, in the zones' order. A zone open at either end ("0–116 bpm", "180+ bpm", the slowest or fastest pace)
     * has no width of its own, so it takes the median of the bounded ones; with none bounded, every zone is as wide.
     */
    fun weights(zones: List<Zone>): List<Int> {
        // Every width is at least 1, since a bar segment can't be 0 wide: two zones starting at one rounded value leave one empty.
        val bounded = zones.mapNotNull { zone -> zone.high?.takeIf { zone.low > 0 }?.let { (it - zone.low + 1).coerceAtLeast(1) } }.sorted()
        val open = bounded.getOrNull(bounded.size / 2) ?: 1
        return zones.map { zone ->
            val high = zone.high
            if (high == null || zone.low == 0) open else (high - zone.low + 1).coerceAtLeast(1)
        }
    }

    /** The palette tone of the zone at [index] of [count]: the one `ZoneTone.of` gives it, named here so Swift reaches it. */
    fun tone(index: Int, count: Int): ZoneTone = ZoneTone.of(index, count)
}
