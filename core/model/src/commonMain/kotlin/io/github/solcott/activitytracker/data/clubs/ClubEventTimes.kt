package io.github.solcott.activitytracker.data.clubs

import kotlinx.datetime.IllegalTimeZoneException
import kotlinx.datetime.TimeZone

/** How a club event's times read (clubs/club-events): the rules the event screens and the data layer share. */
object ClubEventTimes {
    /** [id] as a zone, UTC when it isn't one: an event without details, or another app's, reads in UTC. */
    fun zoneOf(id: String): TimeZone =
        try {
            TimeZone.of(id)
        } catch (_: IllegalTimeZoneException) {
            TimeZone.UTC
        }
}
