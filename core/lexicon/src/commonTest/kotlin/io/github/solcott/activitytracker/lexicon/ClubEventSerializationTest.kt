package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.ActivityClubEvent
import io.github.solcott.activitytracker.lexicon.app.ClubEventDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubRsvpDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.GetCalendarFeed
import io.github.solcott.activitytracker.lexicon.app.GetEvent
import io.github.solcott.activitytracker.lexicon.app.GetEventActivities
import io.github.solcott.activitytracker.lexicon.app.GetEvents
import io.github.solcott.activitytracker.lexicon.app.GetUpcomingEvents
import io.github.solcott.activitytracker.lexicon.app.PaceGroupView
import io.github.solcott.activitytracker.lexicon.app.ResetCalendarFeed
import io.github.solcott.activitytracker.lexicon.app.cancelled
import io.github.solcott.activitytracker.lexicon.app.full
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.app.rescheduled
import io.github.solcott.activitytracker.lexicon.app.rkey
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.lexicon.community.CalendarEventMode
import io.github.solcott.activitytracker.lexicon.community.CalendarEventRecord
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.lexicon.community.CalendarLocation
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpRecord
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import io.github.solcott.activitytracker.lexicon.community.CalendarUri
import io.github.solcott.activitytracker.lexicon.community.PlaceCategory
import io.github.solcott.activitytracker.lexicon.community.PlaceLevel
import io.github.solcott.activitytracker.lexicon.community.latE7
import io.github.solcott.activitytracker.lexicon.community.lngE7
import io.github.solcott.activitytracker.lexicon.community.meetingPoint
import io.github.solcott.activitytracker.lexicon.community.of
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** The community calendar's records, the club event details and the event queries as `AtJson` writes and reads them (clubs/club-events). */
class ClubEventSerializationTest {
    private val at = Instant.parse("2026-12-04T07:00:00Z")
    private val event = StrongRef(AtUri("at://did:plc:club/${Nsid.CALENDAR_EVENT}/3kabc"), Cid("bafyevent"))

    @Test
    fun eventRoundTripsWithEveryLocationKind() {
        val record =
            CalendarEventRecord(
                name = "Saturday dawn patrol",
                createdAt = at,
                description = "Bring lights.",
                startsAt = Instant.parse("2026-12-06T13:30:00Z"),
                endsAt = Instant.parse("2026-12-06T15:30:00Z"),
                mode = CalendarEventMode.IN_PERSON,
                status = CalendarEventStatus.SCHEDULED,
                locations =
                    listOf(
                        CalendarLocation.Geo.of(latE7 = 405_123_456, lngE7 = -1_118_765_432, name = "Corner Canyon trailhead"),
                        CalendarLocation.Uri("https://example.com/map", name = "Map"),
                        CalendarLocation.Address(country = "US", locality = "Draper", region = "UT"),
                        CalendarLocation.Fsq(fsqPlaceId = "4b0588", latitude = "40.5", longitude = "-111.8"),
                        CalendarLocation.HThree(value = "8a2a1072b59ffff"),
                    ),
                uris = listOf(CalendarUri("https://example.com")),
                rsvpExpected = true,
            )
        val json = AtJson.encodeToJsonElement(CalendarEventRecord.serializer(), record).jsonObject
        assertEquals(Nsid.CALENDAR_EVENT, json[$$"$type"]?.jsonPrimitive?.content)
        val locations = json["locations"].toString()
        assertTrue(""""fsq_place_id":"4b0588"""" in locations, locations)
        assertTrue($$""""$type":"$${Nsid.LOCATION_GEO}"""" in locations, locations)
        assertTrue($$""""$type":"$${CalendarUri.TYPE}"""" in locations, locations)
        val back = AtJson.decodeFromJsonElement(CalendarEventRecord.serializer(), json)
        assertEquals(record, back)
        val geo = assertIs<CalendarLocation.Geo>(back.meetingPoint)
        assertEquals("40.5123456", geo.latitude)
        assertEquals("-111.8765432", geo.longitude)
        assertEquals(405_123_456, geo.latE7)
        assertEquals(-1_118_765_432, geo.lngE7)
    }

    @Test
    fun eventKeepsUnknownFieldsAndLocations() {
        val written = buildJsonObject {
            put($$"$type", Nsid.CALENDAR_EVENT)
            put("name", "Ride")
            put("createdAt", "2026-12-04T07:00:00Z")
            put("ticketUrl", "https://tickets.example")
            put(
                "locations",
                kotlinx.serialization.json.JsonArray(
                    listOf(
                        buildJsonObject {
                            put($$"$type", "community.lexicon.location.what3words")
                            put("words", "a.b.c")
                        },
                    ),
                ),
            )
        }
        val record = AtJson.decodeFromJsonElement(CalendarEventRecord.serializer(), written)
        assertEquals(JsonPrimitive("https://tickets.example"), record.unknownFields["ticketUrl"])
        assertIs<CalendarLocation.Unknown>(record.locations?.single())
        assertNull(record.meetingPoint)
        val rewritten = AtJson.encodeToJsonElement(CalendarEventRecord.serializer(), record.copy(name = "Night ride")).jsonObject
        assertEquals("https://tickets.example", rewritten["ticketUrl"]?.jsonPrimitive?.content)
        assertEquals("Night ride", rewritten["name"]?.jsonPrimitive?.content)
        assertEquals(written["locations"], rewritten["locations"])
    }

    /** Another calendar app's event naming its venue as a `location.place`, added upstream after the first vendored copy. */
    @Test
    fun eventReadsAndKeepsAPlaceLocation() {
        val place = buildJsonObject {
            put($$"$type", "community.lexicon.location.place")
            put("name", "Corner Canyon trailhead")
            put("level", PlaceLevel.VENUE)
            put("category", PlaceCategory.NATURE)
            put(
                "locations",
                kotlinx.serialization.json.JsonArray(
                    listOf(
                        buildJsonObject {
                            put($$"$type", Nsid.LOCATION_GEO)
                            put("latitude", "40.5123")
                            put("longitude", "-111.8765")
                        },
                    ),
                ),
            )
        }
        val written = buildJsonObject {
            put($$"$type", Nsid.CALENDAR_EVENT)
            put("name", "Ride")
            put("createdAt", "2026-12-04T07:00:00Z")
            put("locations", kotlinx.serialization.json.JsonArray(listOf(place)))
        }
        val record = AtJson.decodeFromJsonElement(CalendarEventRecord.serializer(), written)
        val read = assertIs<CalendarLocation.Place>(record.locations?.single())
        assertEquals("Corner Canyon trailhead", read.name)
        assertEquals(PlaceCategory.NATURE, read.category)
        // The meeting point is a top-level geo location: an event naming only a place has none.
        assertNull(record.meetingPoint)
        val rewritten = AtJson.encodeToJsonElement(CalendarEventRecord.serializer(), record.copy(name = "Night ride")).jsonObject
        assertEquals(written["locations"], rewritten["locations"])
    }

    @Test
    fun geoOutOfRangeHasNoPoint() {
        assertNull(CalendarLocation.Geo("91", longitude = "0").latE7)
        assertNull(CalendarLocation.Geo("north", longitude = "0").latE7)
        assertEquals(-5_000_000, CalendarLocation.Geo.of(-5_000_000, 0).latE7)
        assertEquals("-0.5000000", CalendarLocation.Geo.of(-5_000_000, 0).latitude)
    }

    @Test
    fun statusesReadAsTheLexiconDefaults() {
        assertEquals(CalendarEventStatus.SCHEDULED, CalendarEventStatus.of(null))
        assertEquals(CalendarEventStatus.SCHEDULED, CalendarEventStatus.of("someday"))
        assertEquals(CalendarEventStatus.CANCELLED, CalendarEventStatus.of(CalendarEventStatus.CANCELLED))
        assertEquals(CalendarRsvpStatus.GOING, CalendarRsvpStatus.of(null))
        assertNull(CalendarRsvpStatus.of("maybe-later"))
        assertEquals(ClubEventKind.WORKOUT, ClubEventKind.of("party"))
        assertEquals(ClubEventKind.WORKDAY, ClubEventKind.of(ClubEventKind.WORKDAY))
    }

    @Test
    fun rsvpRoundTripsAndKeepsUnknownFields() {
        val rsvp = CalendarRsvpRecord(subject = event, status = CalendarRsvpStatus.INTERESTED)
        val json = AtJson.encodeToJsonElement(CalendarRsvpRecord.serializer(), rsvp).jsonObject
        assertEquals(Nsid.CALENDAR_RSVP, json[$$"$type"]?.jsonPrimitive?.content)
        assertEquals(rsvp, AtJson.decodeFromJsonElement(CalendarRsvpRecord.serializer(), json))

        val other =
            AtJson.decodeFromString(
                CalendarRsvpRecord.serializer(),
                """{"${'$'}type":"${Nsid.CALENDAR_RSVP}","subject":{"uri":"${event.uri}","cid":"bafyevent"},"note":"late"}""",
            )
        assertEquals(CalendarRsvpStatus.GOING, other.status)
        val rewritten = AtJson.encodeToJsonElement(CalendarRsvpRecord.serializer(), other.copy(status = CalendarRsvpStatus.NOT_GOING))
        assertEquals("late", rewritten.jsonObject["note"]?.jsonPrimitive?.content)
    }

    @Test
    fun detailsRoundTrip() {
        val details =
            ClubEventDetailsRecord(
                kind = ClubEventKind.WORKOUT,
                timeZone = "America/Denver",
                createdAt = at,
                sportGroup = "ride",
                route = StrongRef(AtUri("at://did:plc:alice/${Nsid.FEED_SEGMENT}/3kseg"), Cid("bafyseg")),
                paceGroups =
                    listOf(
                        ClubEventDetailsRecord.PaceGroup("nodrop", name = "No-drop", pace = 6944),
                        ClubEventDetailsRecord.PaceGroup("fast", name = "Fast"),
                    ),
                cap = 12,
                seriesId = "tue-night",
            )
        val json = AtJson.encodeToJsonElement(ClubEventDetailsRecord.serializer(), details).jsonObject
        assertEquals(Nsid.CLUB_EVENT_DETAILS, json[$$"$type"]?.jsonPrimitive?.content)
        assertFalse("pace\":null" in json.toString())
        assertEquals(details, AtJson.decodeFromJsonElement(ClubEventDetailsRecord.serializer(), json))

        val rsvp = ClubRsvpDetailsRecord(paceGroup = "fast", createdAt = at)
        val rsvpJson = AtJson.encodeToJsonElement(ClubRsvpDetailsRecord.serializer(), rsvp).jsonObject
        assertEquals(Nsid.CLUB_RSVP_DETAILS, rsvpJson[$$"$type"]?.jsonPrimitive?.content)
        assertEquals(rsvp, AtJson.decodeFromJsonElement(ClubRsvpDetailsRecord.serializer(), rsvpJson))
    }

    @Test
    fun eventViewReadsItsFlags() {
        val view =
            AtJson.decodeFromString(
                ClubEventView.serializer(),
                """
                {"uri":"${event.uri}","cid":"bafyevent","club":"did:plc:club","name":"Ride","startsAt":"2026-12-06T13:30:00Z",
                 "endsAt":"2026-12-06T15:30:00Z","status":"${CalendarEventStatus.RESCHEDULED}","kind":"workout","timeZone":"UTC",
                 "paceGroups":[{"id":"fast","name":"Fast","goingCount":2}],"goingCount":12,"cap":12,"canRsvp":true,"canEdit":false,
                 "indexedAt":"2026-12-04T07:00:00Z","viewer":{"rsvp":"${CalendarRsvpStatus.GOING}","waitlistPlace":2},"moreDates":7,
                 "somethingNew":1}
                """
                    .trimIndent(),
            )
        assertTrue(view.rescheduled)
        assertFalse(view.cancelled)
        assertTrue(view.full)
        assertEquals("3kabc", view.rkey)
        assertEquals(listOf(PaceGroupView("fast", name = "Fast", goingCount = 2)), view.paceGroups)
        assertEquals(2, view.viewer?.waitlistPlace)
        assertEquals(7, view.moreDates)
    }

    @Test
    fun queryDescriptors() {
        assertEquals(Nsid.CLUB_GET_EVENTS, GetEvents.method.nsid)
        assertEquals(Nsid.CLUB_GET_EVENT, GetEvent.method.nsid)
        assertEquals(Nsid.CLUB_GET_EVENT_ACTIVITIES, GetEventActivities.method.nsid)
        assertEquals(Nsid.CLUB_GET_UPCOMING_EVENTS, GetUpcomingEvents.method.nsid)
        assertEquals(Nsid.CLUB_GET_CALENDAR_FEED, GetCalendarFeed.method.nsid)
        assertEquals(Nsid.CLUB_RESET_CALENDAR_FEED, ResetCalendarFeed.method.nsid)
        val params = AtJson.encodeToJsonElement(GetEvents.Params.serializer(), GetEvents.Params(Did("did:plc:club"), whenListed = "past"))
        assertEquals("past", params.jsonObject["when"]?.jsonPrimitive?.content)
        assertNull(params.jsonObject["series"])
        val linked = ActivityClubEvent(event.uri, name = "Ride", club = Did("did:plc:club"), clubName = "Lone Peak Riders")
        assertEquals(
            linked,
            AtJson.decodeFromString(ActivityClubEvent.serializer(), AtJson.encodeToString(ActivityClubEvent.serializer(), linked)),
        )
    }
}
