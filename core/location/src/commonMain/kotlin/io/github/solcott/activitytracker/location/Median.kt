package io.github.solcott.activitytracker.location

// Medians shared by the AppView and the segment importer (an effort's climb, a line's fit, a dive site's conditions, a layer's edit date).

/** The median of [values], the mean of the middle two for an even count; null when empty. */
fun medianOf(values: Collection<Double>): Double? {
    if (values.isEmpty()) return null
    val sorted = values.sorted()
    val mid = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2
}

/** The median of [values], the mean of the middle two rounded down (toward negative infinity) for an even count; null when empty. */
fun medianOfLongs(values: Collection<Long>): Long? {
    if (values.isEmpty()) return null
    val sorted = values.sorted()
    val mid = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]).floorDiv(2L)
}
