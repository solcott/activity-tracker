package io.github.solcott.activitytracker.app.ui

import java.util.Date
import java.util.Locale
import java.util.TimeZone

// java.util's names, which Android and the JVM both have: java.time's generic names ("v") aren't on every Android version.
actual fun zoneName(zoneId: String, epochSeconds: Long, long: Boolean): String {
    if (zoneId !in TimeZone.getAvailableIDs()) return zoneId
    val zone = TimeZone.getTimeZone(zoneId)
    val daylight = zone.inDaylightTime(Date(epochSeconds * MILLIS_PER_SECOND))
    return zone.getDisplayName(daylight, if (long) TimeZone.LONG else TimeZone.SHORT, Locale.getDefault())
}

private const val MILLIS_PER_SECOND = 1000L
