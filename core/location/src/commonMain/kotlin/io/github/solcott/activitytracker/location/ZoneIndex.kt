package io.github.solcott.activitytracker.location

/** The zone [value] falls in, of zones starting at [lows] (ascending): the last whose low it reaches, the first below them all. */
fun zoneIndex(value: Int, lows: List<Int>): Int = lows.indexOfLast { value >= it }.coerceAtLeast(0)
