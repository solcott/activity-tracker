package io.github.solcott.activitytracker.lexicon.community

import kotlin.math.abs
import kotlin.math.round

/*
 * The Lexicon Community calendar (`community.lexicon.calendar.*`) and the locations it names (`community.lexicon.location.*`), generated
 * from `lexicons/community/lexicon/` (dev/lexicon-mirror): copied from lexicon.community/lexicons on Tangled at the commit
 * `lexicons/upstream.json` pins, MIT. Not
 * ours: they keep their own names, and our fields go in `app.activitytracker.club.eventDetails` and `club.rsvpDetails` instead
 * (clubs/club-events). The records keep fields this mirror doesn't know, so rewriting another calendar app's event never drops what it
 * added. What's here is how we read them, which the generated types can't hold.
 */

/** [status] as a reader treats it: absent or unknown reads as [CalendarEventStatus.SCHEDULED], the lexicon's default. */
fun CalendarEventStatus.of(status: String?): String = status?.takeIf { it in all } ?: SCHEDULED

/** [status] as a reader treats it: absent reads as [CalendarRsvpStatus.GOING], the lexicon's default; null for a value no one knows. */
fun CalendarRsvpStatus.of(status: String?): String? = if (status == null) GOING else status.takeIf { it in all }

/** Our limit on an event's name; the lexicon sets none. */
val CalendarEventRecord.Companion.MAX_NAME_GRAPHEMES: Int
    get() = 120

/** Our limit on an event's description; the lexicon sets none. */
val CalendarEventRecord.Companion.MAX_DESCRIPTION_GRAPHEMES: Int
    get() = 3000

/** The first geo location: where a club event meets. */
val CalendarEventRecord.meetingPoint: CalendarLocation.Geo?
    get() = locations?.firstNotNullOfOrNull { it as? CalendarLocation.Geo }

/**
 * The first address or place another calendar app set, as one line: an address's name, street, locality and region (its country when it has
 * nothing else), or a place's name; null when there's none. Foursquare and H3 locations have no readable line and are skipped.
 */
val CalendarEventRecord.placeLine: String?
    get() = locations?.firstNotNullOfOrNull { it.placeLine() }

private fun CalendarLocation.placeLine(): String? =
    when (this) {
        is CalendarLocation.Address ->
            listOf(name, street, locality, region)
                .mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }
                .distinct()
                .joinToString(", ")
                .ifEmpty { country.trim().ifEmpty { null } }
        is CalendarLocation.Place -> name.trim().ifEmpty { null }
        else -> null
    }

/** [CalendarLocation.Geo.latitude] in 1e-7 degrees, or null when it isn't a number in range. */
val CalendarLocation.Geo.latE7: Int?
    get() = e7(latitude, MAX_LAT_DEGREES)

/** [CalendarLocation.Geo.longitude] in 1e-7 degrees, or null when it isn't a number in range. */
val CalendarLocation.Geo.lngE7: Int?
    get() = e7(longitude, MAX_LNG_DEGREES)

/** A point at [latE7], [lngE7] (1e-7 degrees), written with 7 decimals. */
fun CalendarLocation.Geo.Companion.of(latE7: Int, lngE7: Int, name: String? = null) =
    CalendarLocation.Geo(latitude = degrees(latE7), longitude = degrees(lngE7), name = name)

private const val MAX_LAT_DEGREES = 90.0
private const val MAX_LNG_DEGREES = 180.0
private const val E7 = 1e7
private const val DECIMALS = 7

private fun e7(text: String, max: Double): Int? =
    text.trim().toDoubleOrNull()?.takeIf { it.isFinite() && it in -max..max }?.let { round(it * E7).toInt() }

private fun degrees(e7: Int): String {
    val sign = if (e7 < 0) "-" else ""
    val abs = abs(e7.toLong())
    return "$sign${abs / E7.toLong()}.${(abs % E7.toLong()).toString().padStart(DECIMALS, '0')}"
}
