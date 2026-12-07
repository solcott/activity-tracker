package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventMeetingPoint
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

/** A club event as an iCalendar file (clubs/club-events "Calendar export"): escaping, folding and times in the event's zone. */
class EventIcsTest {
    private val now = Instant.parse("2026-12-04T07:00:00Z")
    private val event =
        ClubEventView(
            uri = AtUri.of(Did("did:plc:club"), Nsid.CALENDAR_EVENT, "3kevent"),
            cid = Cid("bafy"),
            club = Did("did:plc:club"),
            name = "Dawn patrol; coffee, after",
            description = "Bring lights.\nNo-drop pace",
            startsAt = Instant.parse("2026-12-06T13:30:00Z"),
            endsAt = Instant.parse("2026-12-06T15:30:00Z"),
            status = CalendarEventStatus.SCHEDULED,
            meetingPoint = ClubEventMeetingPoint(405_123_456, lng = -1_118_765_432, name = "Corner Canyon trailhead"),
            kind = ClubEventKind.WORKOUT,
            timeZone = "America/Denver",
            paceGroups = emptyList(),
            goingCount = 3,
            canRsvp = true,
            canEdit = false,
            indexedAt = now,
        )

    @Test
    fun anEventIsOneVeventInItsOwnZone() {
        val ics = EventIcs.of(event, now)
        assertTrue(ics.endsWith("END:VCALENDAR\r\n"))
        assertTrue(ics.split("\r\n").dropLast(1).none { '\n' in it || '\r' in it }, "CRLF line endings only")
        val lines = ics.split("\r\n")
        assertTrue("UID:at://did:plc:club/${Nsid.CALENDAR_EVENT}/3kevent" in lines, ics)
        assertTrue("DTSTAMP:20261204T070000Z" in lines, ics)
        assertTrue("DTSTART;TZID=America/Denver:20261206T063000" in lines, ics)
        assertTrue("DTEND;TZID=America/Denver:20261206T083000" in lines, ics)
        assertTrue("SUMMARY:Dawn patrol\\; coffee\\, after" in lines, ics)
        assertTrue("DESCRIPTION:Bring lights.\\nNo-drop pace" in lines, ics)
        assertTrue("LOCATION:Corner Canyon trailhead" in lines, ics)
        assertTrue("GEO:40.5123456;-111.8765432" in lines, ics)
        assertTrue("STATUS:CONFIRMED" in lines, ics)
        assertTrue(lines.none { it.startsWith("ATTENDEE") })
    }

    @Test
    fun utcTimesAndCancelledEvents() {
        val ics = EventIcs.of(event.copy(timeZone = "UTC", status = CalendarEventStatus.CANCELLED, meetingPoint = null), now)
        val lines = ics.split("\r\n")
        assertTrue("DTSTART:20261206T133000Z" in lines, ics)
        assertTrue("STATUS:CANCELLED" in lines, ics)
        assertTrue(lines.none { it.startsWith("GEO") || it.startsWith("LOCATION") })
    }

    @Test
    fun dateTimesPadEveryFieldAndKeepSecondsWithoutFractions() {
        val early = event.copy(startsAt = Instant.parse("2027-03-05T04:07:09.250Z"), endsAt = Instant.parse("2027-03-05T05:00:00Z"))
        val lines = EventIcs.of(early.copy(timeZone = "UTC"), Instant.parse("2027-01-02T03:04:05Z")).split("\r\n")
        assertTrue("DTSTAMP:20270102T030405Z" in lines, lines.joinToString("\n"))
        assertTrue("DTSTART:20270305T040709Z" in lines, lines.joinToString("\n"))
        val zoned = EventIcs.of(early, now).split("\r\n")
        assertTrue("DTSTART;TZID=America/Denver:20270304T210709" in zoned, zoned.joinToString("\n"))
    }

    @Test
    fun escapesBackslashesAndEveryNewline() {
        assertEquals("""a\\b\nc\nd\ne""", EventIcs.escape("a\\b\r\nc\nd\re"))
    }

    @Test
    fun foldsAt75OctetsWithoutSplittingACharacter() {
        val line = "SUMMARY:" + "é".repeat(80) + "🚵".repeat(10)
        val folded = EventIcs.fold(line)
        val pieces = folded.split("\r\n")
        assertTrue(pieces.size > 1)
        assertTrue(pieces.all { it.encodeToByteArray().size <= 75 }, pieces.joinToString("|") { it.encodeToByteArray().size.toString() })
        assertTrue(pieces.drop(1).all { it.startsWith(" ") })
        assertEquals(line, pieces.first() + pieces.drop(1).joinToString("") { it.drop(1) })
        assertEquals("SHORT", EventIcs.fold("SHORT"))
    }

    @Test
    fun fileNamesAreSafeAndNeverEmpty() {
        assertEquals("Dawn patrol coffee after.ics", EventIcs.fileName(event))
        assertEquals("event.ics", EventIcs.fileName(event.copy(name = "/:*?")))
    }
}
