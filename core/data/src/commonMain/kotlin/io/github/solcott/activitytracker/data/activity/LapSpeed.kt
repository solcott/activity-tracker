package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.Lap
import kotlin.math.roundToLong

/**
 * Millimeters per second: the lap's own average speed, else its distance over its moving time (its elapsed time without one), the way the
 * lap table and the feed card's splits both read it; null with neither. TCX laps carry speed only in the optional LX extension, so most of
 * theirs come from distance and time.
 */
fun Lap.averageSpeed(): Long? = avgSpeed?.toLong() ?: distance?.let { (it * MM_PER_M / (moving ?: elapsed).coerceAtLeast(1)).roundToLong() }

private const val MM_PER_M = 1000.0
