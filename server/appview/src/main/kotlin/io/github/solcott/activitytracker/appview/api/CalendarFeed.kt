package io.github.solcott.activitytracker.appview.api

import java.io.StringWriter
import java.math.BigDecimal
import java.time.DateTimeException
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.Temporal
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import net.fortuna.ical4j.data.CalendarOutputter
import net.fortuna.ical4j.model.Calendar
import net.fortuna.ical4j.model.TimeZone
import net.fortuna.ical4j.model.TimeZoneRegistryFactory
import net.fortuna.ical4j.model.component.VEvent
import net.fortuna.ical4j.model.property.Description
import net.fortuna.ical4j.model.property.DtStamp
import net.fortuna.ical4j.model.property.Geo
import net.fortuna.ical4j.model.property.LastModified
import net.fortuna.ical4j.model.property.Location
import net.fortuna.ical4j.model.property.ProdId
import net.fortuna.ical4j.model.property.Uid
import net.fortuna.ical4j.model.property.XProperty
import net.fortuna.ical4j.model.property.immutable.ImmutableCalScale
import net.fortuna.ical4j.model.property.immutable.ImmutableStatus
import net.fortuna.ical4j.model.property.immutable.ImmutableVersion

/**
 * A club's calendar feed (clubs/club-events "Calendar export"), written with ical4j, which escapes and folds lines. Each event starts and
 * ends at its local time in its own zone (`TZID`, with that zone's `VTIMEZONE` from ical4j's bundled zone data, never fetched); an event in
 * UTC, or whose zone ical4j doesn't know, is written in UTC. Stamps are UTC. No attendee or answer is ever written.
 */
internal object CalendarFeed {
    /** One event as the feed shows it. [lat] and [lng] in 1e-7 degrees. */
    data class Event(
        val uid: String,
        val name: String,
        val description: String?,
        val start: Instant,
        val end: Instant,
        val timeZone: String,
        val place: String?,
        val lat: Int?,
        val lng: Int?,
        val cancelled: Boolean,
        val updatedAt: Instant,
    )

    private const val PROD_ID = "-//Activity Tracker//Club events//EN"
    private const val E7 = 7

    private val registry by lazy { TimeZoneRegistryFactory.getInstance().createRegistry() }

    fun write(calendarName: String, events: List<Event>, stamp: Instant): String {
        val calendar = Calendar()
        calendar.add<Calendar>(ProdId(PROD_ID))
        calendar.add<Calendar>(ImmutableVersion.VERSION_2_0)
        calendar.add<Calendar>(ImmutableCalScale.GREGORIAN)
        calendar.add<Calendar>(XProperty("X-WR-CALNAME", calendarName))
        val zones = mutableSetOf<String>()
        for (event in events) {
            val known = knownZone(event.timeZone)
            val zone = known?.let { event.timeZone }
            if (known != null && zones.add(event.timeZone)) calendar.add<Calendar>(known.vTimeZone)
            val vevent = VEvent(at(event.start, zone), at(event.end, zone), event.name)
            vevent.add<VEvent>(Uid(event.uid))
            vevent.add<VEvent>(DtStamp(stamp.toJavaInstant()))
            vevent.add<VEvent>(LastModified(event.updatedAt.toJavaInstant()))
            event.description?.let { vevent.add<VEvent>(Description(it)) }
            event.place?.let { vevent.add<VEvent>(Location(it)) }
            if (event.lat != null && event.lng != null) {
                vevent.add<VEvent>(Geo(BigDecimal.valueOf(event.lat.toLong(), E7), BigDecimal.valueOf(event.lng.toLong(), E7)))
            }
            vevent.add<VEvent>(if (event.cancelled) ImmutableStatus.VEVENT_CANCELLED else ImmutableStatus.VEVENT_CONFIRMED)
            calendar.add<Calendar>(vevent)
        }
        val out = StringWriter()
        CalendarOutputter(false).output(calendar, out)
        return out.toString()
    }

    /** [instant] at its local time in [zone], or in UTC without one. */
    private fun at(instant: Instant, zone: String?): Temporal =
        if (zone == null) instant.toJavaInstant() else ZonedDateTime.ofInstant(instant.toJavaInstant(), ZoneId.of(zone))

    /** ical4j's [TimeZone] for [zone] when it's a zone other than UTC that both ical4j and java.time know, else null. */
    private fun knownZone(zone: String): TimeZone? =
        try {
            if (zone == "UTC") null else registry.getTimeZone(zone)?.takeIf { ZoneId.of(zone) != null }
        } catch (_: DateTimeException) {
            null
        }
}
