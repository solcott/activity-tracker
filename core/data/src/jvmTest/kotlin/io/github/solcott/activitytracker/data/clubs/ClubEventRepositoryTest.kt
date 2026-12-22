package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.activity.clubEventsSpace
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.ClubEventDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubEventViewerState
import io.github.solcott.activitytracker.lexicon.app.ClubRsvpDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.CourseGrantRequest
import io.github.solcott.activitytracker.lexicon.app.GetEvents
import io.github.solcott.activitytracker.lexicon.app.PaceGroupView
import io.github.solcott.activitytracker.lexicon.app.rkey
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.lexicon.community.CalendarEventRecord
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.lexicon.community.CalendarLocation
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpRecord
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import io.github.solcott.activitytracker.lexicon.community.latE7
import io.github.solcott.activitytracker.lexicon.community.meetingPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A club's events in the data layer (clubs/club-events): writing as the club, weekly series keys and answering in one's own copy. */
class ClubEventRepositoryTest : ClubRepositoryFixture() {
    private val denver = TimeZone.of("America/Denver")
    private val space = clubEventsSpace(club).value

    /** The scope as granted before events: no grant for the events space. */
    private val userScopeBeforeEvents =
        AppScopes.DEFAULT_SCOPE.split(' ').filterNot { it.startsWith("space:${Nsid.SPACE_CLUB_EVENTS}") }.joinToString(" ")

    private fun events(clock: Clock = Clock.System) = ClubEventRepository(test.clients, sessions, clock)

    private fun fixedClock(at: String) =
        object : Clock {
            override fun now() = Instant.parse(at)
        }

    /** The club's records as written so far, by (collection, rkey), which the repository then reads back as the host would. */
    private fun ClubEventRepository.readingWhatWasWritten(extra: Map<Pair<String, String>, JsonObject> = emptyMap()) {
        val written =
            bodies("host.test", "com.atproto.space.putRecord").associate {
                (it.str("collection") to it.str("rkey")) to it.getValue("record").jsonObject
            } + extra
        readStored = { _, collection, rkey -> written[collection to rkey] }
    }

    private fun serveEvents(vararg events: ClubEventView) {
        appViewAnswers[Nsid.CLUB_GET_EVENTS] = AtJson.encodeToString(GetEvents.Output.serializer(), GetEvents.Output(events.toList()))
    }

    /** The series' occurrences as the AppView would list them from what was written. */
    private fun writtenSeries(goingCount: (Int) -> Int = { 0 }): List<ClubEventView> {
        val writes = bodies("host.test", "com.atproto.space.putRecord")
        val details = writes.filter { it.str("collection") == Nsid.CLUB_EVENT_DETAILS }.associateBy { it.str("rkey") }
        return writes
            .filter { it.str("collection") == Nsid.CALENDAR_EVENT }
            .mapIndexed { index, put ->
                val record = AtJson.decodeFromJsonElement(CalendarEventRecord.serializer(), put.getValue("record"))
                val detail =
                    AtJson.decodeFromJsonElement(ClubEventDetailsRecord.serializer(), details.getValue(put.str("rkey")).getValue("record"))
                view(put.str("rkey"))
                    .copy(
                        startsAt = record.startsAt!!,
                        endsAt = record.endsAt!!,
                        status = record.status ?: CalendarEventStatus.SCHEDULED,
                        seriesId = detail.seriesId,
                        goingCount = goingCount(index),
                    )
            }
    }

    private val eventDraft =
        ClubEventDraft(
            name = "  Tuesday night ride ",
            description = "Lights required.",
            kind = ClubEventKind.WORKOUT,
            sportGroup = "ride",
            // Tuesday 3 March 2026, 6:00 PM in Denver: daylight saving starts on the 8th.
            startsAt = Instant.parse("2026-03-04T01:00:00Z"),
            duration = 2.hours,
            timeZone = "America/Denver",
            meetingPoint = MeetingPointDraft(405_123_456, -1_118_765_432, " Corner Canyon trailhead "),
            paceGroups = listOf(PaceGroupDraft("nodrop", "No-drop", 6944), PaceGroupDraft("fast", "Fast")),
            cap = 20,
        )

    private fun view(rkey: String = "3kevent", viewer: ClubEventViewerState? = null) =
        ClubEventView(
            uri = AtUri.of(club, Nsid.CALENDAR_EVENT, rkey),
            cid = Cid("bafyrei$rkey"),
            club = club,
            name = "Tuesday night ride",
            startsAt = Instant.parse("2026-03-04T01:00:00Z"),
            endsAt = Instant.parse("2026-03-04T03:00:00Z"),
            status = CalendarEventStatus.SCHEDULED,
            kind = ClubEventKind.WORKOUT,
            timeZone = "America/Denver",
            paceGroups =
                listOf(PaceGroupView("nodrop", name = "No-drop", goingCount = 0), PaceGroupView("fast", name = "Fast", goingCount = 0)),
            goingCount = 0,
            viewer = viewer,
            canRsvp = true,
            canEdit = false,
            indexedAt = Instant.parse("2026-03-01T00:00:00Z"),
        )

    private fun bodies(host: String, method: String): List<JsonObject> =
        calls.filter { it.first == host && it.second == method }.map { AtJson.parseToJsonElement(it.third).jsonObject }

    @Test
    fun aNewEventIsWrittenAsTheClubWithItsDetailsUnderOneKey() = runTest {
        repository().create("https://host.test", draft)
        val events = events()
        assertTrue(events.canOrganise(club))
        calls.clear()

        val uri = events.save(club, eventDraft)
        val writes = bodies("host.test", "com.atproto.space.putRecord")
        assertEquals(listOf(Nsid.CALENDAR_EVENT, Nsid.CLUB_EVENT_DETAILS), writes.map { it.str("collection") })
        assertTrue(writes.all { it.str("space") == space && it.str("rkey") == uri.rkey }, "the event's key keys its details")
        assertTrue(bodies("pds.test", "com.atproto.space.putRecord").isEmpty(), "never in the athlete's copy")

        val event = AtJson.decodeFromJsonElement(CalendarEventRecord.serializer(), writes[0].getValue("record"))
        assertEquals("Tuesday night ride", event.name)
        assertEquals(CalendarEventStatus.SCHEDULED, event.status)
        assertEquals(eventDraft.startsAt + 2.hours, event.endsAt)
        val point = assertIs<CalendarLocation.Geo>(event.meetingPoint)
        assertEquals("Corner Canyon trailhead", point.name)
        assertEquals(405_123_456, point.latE7)
        val details = AtJson.decodeFromJsonElement(ClubEventDetailsRecord.serializer(), writes[1].getValue("record"))
        assertEquals("America/Denver", details.timeZone)
        assertEquals(listOf("nodrop", "fast"), details.paceGroups?.map { it.id })
        assertNull(details.seriesId)
    }

    @Test
    fun aWeeklySeriesWritesEightWeeksAtTheSameLocalTimeUnderDerivedKeys() = runTest {
        repository().create("https://host.test", draft)
        calls.clear()

        events().save(club, eventDraft.copy(weekly = true))
        val writes = bodies("host.test", "com.atproto.space.putRecord").filter { it.str("collection") == Nsid.CALENDAR_EVENT }
        assertEquals(ClubEventDraft.SERIES_WEEKS, writes.size)
        val starts = writes.map { AtJson.decodeFromJsonElement(CalendarEventRecord.serializer(), it.getValue("record")).startsAt!! }
        assertTrue(starts.all { it.toLocalDateTime(denver).hour == 18 }, "6:00 PM local across the change to daylight time: $starts")
        assertEquals(Instant.parse("2026-03-11T00:00:00Z"), starts[1], "an hour earlier in UTC once daylight time starts")

        val details =
            bodies("host.test", "com.atproto.space.putRecord")
                .filter { it.str("collection") == Nsid.CLUB_EVENT_DETAILS }
                .map { AtJson.decodeFromJsonElement(ClubEventDetailsRecord.serializer(), it.getValue("record")) }
        val series = details.map { it.seriesId }.distinct().single()!!
        assertEquals(starts.map { ClubEventRepository.seriesRkey(series, it, denver) }, writes.map { it.str("rkey") })
    }

    @Test
    fun seriesKeysAreStablePerDateAndApartAcrossSeries() {
        val start = Instant.parse("2026-03-04T01:00:00Z")
        val key = ClubEventRepository.seriesRkey("3kseries", start, denver)
        assertEquals(key, ClubEventRepository.seriesRkey("3kseries", start + 3.hours, denver), "the same local date, the same key")
        assertNotEquals(key, ClubEventRepository.seriesRkey("3kother", start, denver))
        assertNotEquals(key, ClubEventRepository.seriesRkey("3kseries", start + 24.hours, denver))
        assertEquals(13, key.length)
        val weeks = ClubEventRepository.weeklyStarts(start, denver, ClubEventDraft.SERIES_WEEKS)
        val keys = weeks.map { ClubEventRepository.seriesRkey("3kseries", it, denver) }
        assertEquals(keys.sorted(), keys, "later dates sort later")
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun weeklyStartsKeepTheLocalTimeAcrossDaylightSaving() {
        val first = Instant.parse("2026-10-27T00:30:00Z") // Monday 26 October, 6:30 PM in Denver; standard time from 1 November.
        val starts = ClubEventRepository.weeklyStarts(first, denver, 2)
        assertEquals(Instant.parse("2026-11-03T01:30:00Z"), starts[1])
        assertEquals(TimeZone.UTC, ClubEventTimes.zoneOf("Not/AZone"))
    }

    @Test
    fun aClubSessionWithoutTheEventsGrantWritesNothing() = runTest {
        provisionScope = AppScopes.CLUB_SCOPE.split(' ').filterNot { it.startsWith("space:${Nsid.SPACE_CLUB_EVENTS}") }.joinToString(" ")
        val repository = repository()
        assertFailsWith<ClubEventsScopeMissingException> { repository.create("https://host.test", draft) }
        val events = events()
        assertFalse(events.canOrganise(club))
        calls.clear()
        assertFailsWith<ClubEventsScopeMissingException> { events.save(club, eventDraft) }
        assertFailsWith<ClubEventsScopeMissingException> { events.delete(view()) }
        assertTrue(calls.none { it.second == "com.atproto.space.putRecord" || it.second == "com.atproto.space.deleteRecord" })
    }

    @Test
    fun anInvalidDraftIsRefused() = runTest {
        repository().create("https://host.test", draft)
        assertFalse(eventDraft.copy(name = " ").isValid)
        assertFalse(eventDraft.copy(cap = 0).isValid)
        assertFalse(eventDraft.copy(paceGroups = List(7) { PaceGroupDraft("g$it", "G$it") }).isValid)
        assertFailsWith<IllegalArgumentException> { events().save(club, eventDraft.copy(name = "")) }
    }

    private fun courseRef(rkey: String, cid: String = "bafy$rkey") = StrongRef(AtUri.of(alice, Nsid.FEED_SEGMENT, rkey), Cid(cid))

    private val raceWindowStart = Instant.parse("2026-05-16T13:00:00Z")

    private val raceDraft =
        RaceDraft(
            course = listOf(courseRef("ghost"), courseRef("clarks"), courseRef("rush"), courseRef("hollow")),
            windowStart = raceWindowStart,
            windowEnd = raceWindowStart + 7.hours,
        )

    @Test
    fun anEventSavedAsARaceCarriesItsCourseInOrderAndItsWindow() = runTest {
        repository().create("https://host.test", draft)
        calls.clear()

        events().save(club, eventDraft.copy(race = raceDraft))
        val put = bodies("host.test", "com.atproto.space.putRecord").single { it.str("collection") == Nsid.CLUB_EVENT_DETAILS }
        val race = assertNotNull(AtJson.decodeFromJsonElement(ClubEventDetailsRecord.serializer(), put.getValue("record")).race)
        assertEquals(listOf("ghost", "clarks", "rush", "hollow"), race.course.map { it.uri.rkey })
        assertEquals(raceWindowStart, race.windowStart)
        assertEquals(raceWindowStart + 7.hours, race.windowEnd)
    }

    @Test
    fun editingARaceKeepsTheStoredCourseRefsTheFormNamesWithoutCids() = runTest {
        repository().create("https://host.test", draft)
        calls.clear()
        val events = events()
        events.save(club, eventDraft.copy(race = raceDraft))
        events.readingWhatWasWritten()
        val rkey = bodies("host.test", "com.atproto.space.putRecord").first().str("rkey")
        calls.clear()

        // The form knows the stored segments by URI alone, reorders them and adds one it found by search.
        val edited = raceDraft.copy(course = listOf(courseRef("clarks", cid = ""), courseRef("ghost", cid = ""), courseRef("canyon")))
        events.save(club, eventDraft.copy(race = edited), editing = view(rkey))
        val put = bodies("host.test", "com.atproto.space.putRecord").single { it.str("collection") == Nsid.CLUB_EVENT_DETAILS }
        val race = assertNotNull(AtJson.decodeFromJsonElement(ClubEventDetailsRecord.serializer(), put.getValue("record")).race)
        assertEquals(listOf(courseRef("clarks"), courseRef("ghost"), courseRef("canyon")), race.course)
    }

    @Test
    fun aRaceMustBeAWorkoutWithASportACourseAndAWindowOfAtMost31Days() {
        assertTrue(eventDraft.copy(race = raceDraft).isValid)
        assertFalse(eventDraft.copy(race = raceDraft.copy(course = emptyList())).isValid)
        assertFalse(eventDraft.copy(race = raceDraft.copy(windowEnd = raceWindowStart)).isValid)
        assertFalse(eventDraft.copy(race = raceDraft.copy(windowEnd = raceWindowStart + RaceDraft.MAX_WINDOW + 1.hours)).isValid)
        assertFalse(eventDraft.copy(race = raceDraft, sportGroup = null).isValid)
        assertFalse(eventDraft.copy(race = raceDraft, kind = ClubEventKind.SOCIAL).isValid)
    }

    private fun savedRace(): ClubEventDetailsRecord.Race {
        val put = bodies("host.test", "com.atproto.space.putRecord").single { it.str("collection") == Nsid.CLUB_EVENT_DETAILS }
        return assertNotNull(AtJson.decodeFromJsonElement(ClubEventDetailsRecord.serializer(), put.getValue("record")).race)
    }

    @Test
    fun askingForACourseGrantSavesTheRequestTrimmedWithTheRace() = runTest {
        repository().create("https://host.test", draft)
        calls.clear()

        val asking = raceDraft.copy(courseGrant = CourseGrantRequest(" ops@wasatchtrails.org ", about = "  "))
        events().save(club, eventDraft.copy(race = asking))
        val request = assertNotNull(savedRace().courseGrant)
        assertEquals("ops@wasatchtrails.org", request.contact)
        assertNull(request.about, "a blank note is left out")
    }

    @Test
    fun withdrawingSavesTheRaceWithoutItsRequestAndEditingReadsTheStoredOne() = runTest {
        repository().create("https://host.test", draft)
        calls.clear()
        val events = events()
        val asking = raceDraft.copy(courseGrant = CourseGrantRequest("ops@wasatchtrails.org", about = "Draper City permit 26-114"))
        events.save(club, eventDraft.copy(race = asking))
        events.readingWhatWasWritten()
        val rkey = bodies("host.test", "com.atproto.space.putRecord").first().str("rkey")

        // The form fills Contact and About from the club's own copy: the AppView serves their text to no client.
        assertEquals(asking.courseGrant, events.courseGrantRequest(club, rkey))
        calls.clear()

        events.save(club, eventDraft.copy(race = raceDraft), editing = view(rkey))
        assertNull(savedRace().courseGrant, "the race no longer asks")
        assertEquals(4, savedRace().course.size)
    }

    @Test
    fun aCourseGrantRequestNeedsAContactWithinTheLimits() {
        assertFalse(eventDraft.copy(race = raceDraft.copy(courseGrant = CourseGrantRequest(" "))).isValid)
        assertFalse(
            eventDraft
                .copy(race = raceDraft.copy(courseGrant = CourseGrantRequest("x".repeat(CourseGrantRequest.MAX_CONTACT_GRAPHEMES + 1))))
                .isValid,
        )
        assertTrue(eventDraft.copy(race = raceDraft.copy(courseGrant = CourseGrantRequest("ops@wasatchtrails.org"))).isValid)
    }

    @Test
    fun aSaveThatFailsAsksAgainWhenSavedAgain() = runTest {
        // Event saves are written as the club at once, not queued (clubs/club-events): a failed one writes nothing, and the form keeps the
        // request for the organizer to save again.
        repository().create("https://host.test", draft)
        calls.clear()
        val asking = eventDraft.copy(race = raceDraft.copy(courseGrant = CourseGrantRequest("ops@wasatchtrails.org")))
        failing += "com.atproto.space.putRecord" to Nsid.CLUB_EVENT_DETAILS
        assertFails { events().save(club, asking) }

        failing.clear()
        calls.clear()
        events().save(club, asking)
        assertEquals("ops@wasatchtrails.org", savedRace().courseGrant?.contact)
    }

    @Test
    fun deletingRemovesTheDetailsThenTheEventAsTheClub() = runTest {
        repository().create("https://host.test", draft)
        calls.clear()
        events().delete(view())
        val deletes = bodies("host.test", "com.atproto.space.deleteRecord")
        assertEquals(listOf(Nsid.CLUB_EVENT_DETAILS, Nsid.CALENDAR_EVENT), deletes.map { it.str("collection") })
        assertTrue(deletes.all { it.str("rkey") == "3kevent" && it.str("space") == space })
    }

    @Test
    fun anAnswerGoesIntoTheMembersCopyKeyedByTheEventAndReplacesTheLast() = runTest {
        repository()
        val events = events()
        assertTrue(events.canRsvp)

        events.rsvp(view(), RsvpAnswer.GOING, "fast")
        val puts = bodies("pds.test", "com.atproto.space.putRecord")
        assertEquals(listOf(Nsid.CALENDAR_RSVP, Nsid.CLUB_RSVP_DETAILS), puts.map { it.str("collection") })
        assertTrue(puts.all { it.str("rkey") == "3kevent" && it.str("space") == space && it.str("repo") == alice.value })
        val rsvp = AtJson.decodeFromJsonElement(CalendarRsvpRecord.serializer(), puts[0].getValue("record"))
        assertEquals(CalendarRsvpStatus.GOING, rsvp.status)
        assertEquals(view().uri, rsvp.subject.uri)
        assertEquals("fast", AtJson.decodeFromJsonElement(ClubRsvpDetailsRecord.serializer(), puts[1].getValue("record")).paceGroup)

        calls.clear()
        events.rsvp(view(viewer = ClubEventViewerState(CalendarRsvpStatus.GOING, paceGroup = "fast")), RsvpAnswer.NOT_GOING, "fast")
        assertEquals(listOf(Nsid.CALENDAR_RSVP), bodies("pds.test", "com.atproto.space.putRecord").map { it.str("collection") })
        assertEquals(
            listOf(Nsid.CLUB_RSVP_DETAILS to "3kevent"),
            bodies("pds.test", "com.atproto.space.deleteRecord").map { it.str("collection") to it.str("rkey") },
            "no pace group when not going",
        )

        calls.clear()
        events.rsvp(view(), RsvpAnswer.MAYBE, "no-such-group")
        assertEquals(listOf(Nsid.CALENDAR_RSVP), bodies("pds.test", "com.atproto.space.putRecord").map { it.str("collection") })
        assertEquals(RsvpAnswer.MAYBE, RsvpAnswer.of(CalendarRsvpStatus.INTERESTED))
    }

    @Test
    fun aSessionFromBeforeEventsIsAskedToSignInAgainBeforeAnswering() = runTest {
        repository(scope = userScopeBeforeEvents)
        val events = events()
        assertFalse(events.canRsvp)
        calls.clear()
        val refused = assertFailsWith<XrpcException> { events.rsvp(view(), RsvpAnswer.GOING, null) }
        assertEquals(SpaceErrors.SCOPE_MISSING, refused.error)
        assertTrue(calls.none { it.second.startsWith("com.atproto.space.") })
    }

    @Test
    fun aTopUpAddsTheNextWeekUnderTheKeyAWeeklySaveWouldHaveGivenIt() = runTest {
        repository().create("https://host.test", draft)
        calls.clear()
        val events = events(fixedClock("2026-03-10T00:00:00Z"))
        events.save(club, eventDraft.copy(weekly = true))
        events.readingWhatWasWritten()
        val series = writtenSeries()
        serveEvents(*series.toTypedArray())
        val seriesId = series.first().seriesId!!
        calls.clear()

        // Eight weeks from 10 March reach 5 May: one more Tuesday, 28 April (local), after the last written on the 21st.
        assertEquals(1, events.topUpSeries(club))
        val puts = bodies("host.test", "com.atproto.space.putRecord")
        val nineWeeks = ClubEventRepository.weeklyStarts(eventDraft.startsAt, denver, ClubEventDraft.SERIES_WEEKS + 1)
        assertEquals(ClubEventRepository.seriesRkey(seriesId, nineWeeks.last(), denver), puts.first().str("rkey"))
        val added = AtJson.decodeFromJsonElement(CalendarEventRecord.serializer(), puts.first().getValue("record"))
        assertEquals(nineWeeks.last(), added.startsAt)
        assertEquals("Tuesday night ride", added.name)
        val addedDetails = AtJson.decodeFromJsonElement(ClubEventDetailsRecord.serializer(), puts[1].getValue("record"))
        assertEquals(seriesId, addedDetails.seriesId)

        // A series whose last date was cancelled has ended.
        serveEvents(*(series.dropLast(1) + series.last().copy(status = CalendarEventStatus.CANCELLED)).toTypedArray())
        calls.clear()
        assertEquals(0, events.topUpSeries(club))
        assertTrue(calls.none { it.second == "com.atproto.space.putRecord" })
    }

    @Test
    fun readingEveryEventStopsAtAnEmptyPageOrACursorThatDoesNotMove() = runTest {
        repository().create("https://host.test", draft)
        val events = events()
        fun eventReads() = calls.count { it.first == "appview.test" && it.second == Nsid.CLUB_GET_EVENTS }

        appViewAnswers[Nsid.CLUB_GET_EVENTS] =
            AtJson.encodeToString(GetEvents.Output.serializer(), GetEvents.Output(emptyList(), cursor = "more"))
        calls.clear()
        assertEquals(0, events.topUpSeries(club))
        assertEquals(1, eventReads(), "an empty page with a cursor ends the read")

        appViewAnswers[Nsid.CLUB_GET_EVENTS] =
            AtJson.encodeToString(GetEvents.Output.serializer(), GetEvents.Output(listOf(view()), cursor = "same"))
        calls.clear()
        assertEquals(0, events.topUpSeries(club))
        assertEquals(2, eventReads(), "the second page answers the cursor it was read with")
    }

    @Test
    fun editingThisAndFollowingMovesLaterDatesAndKeepsWhatOtherAppsAdded() = runTest {
        repository().create("https://host.test", draft)
        calls.clear()
        val events = events()
        events.save(club, eventDraft.copy(weekly = true))
        val series = writtenSeries(goingCount = { if (it == 2) 3 else 0 }).take(3)
        serveEvents(*series.toTypedArray())
        val ticket =
            AtJson.parseToJsonElement(
                    $$"""{"$type":"$${Nsid.CALENDAR_EVENT}","name":"Old","createdAt":"2026-01-01T00:00:00Z",""" +
                        """"ticketUrl":"https://t.example","locations":[""" +
                        $$"""{"$type":"community.lexicon.location.geo","latitude":"40.0000000","longitude":"-111.0000000"},""" +
                        $$"""{"$type":"community.lexicon.location.address","country":"US","street":"1 Trailhead Rd",""" +
                        """"locality":"Draper","region":"UT"}]}""",
                )
                .jsonObject
        events.readingWhatWasWritten(mapOf((Nsid.CALENDAR_EVENT to series[2].rkey) to ticket))
        calls.clear()

        val moved = eventDraft.copy(name = "Tuesday night ride, later", startsAt = series[1].startsAt + 1.hours)
        events.save(club, moved, editing = series[1], scope = SeriesScope.THIS_AND_FOLLOWING)
        val puts = bodies("host.test", "com.atproto.space.putRecord").filter { it.str("collection") == Nsid.CALENDAR_EVENT }
        assertEquals(listOf(series[1].rkey, series[2].rkey), puts.map { it.str("rkey") }, "the first date stays")
        val records = puts.map { AtJson.decodeFromJsonElement(CalendarEventRecord.serializer(), it.getValue("record")) }
        assertEquals(listOf(series[1].startsAt + 1.hours, series[2].startsAt + 1.hours), records.map { it.startsAt })
        assertEquals(CalendarEventStatus.SCHEDULED, records[0].status, "no one had answered")
        assertEquals(CalendarEventStatus.RESCHEDULED, records[1].status, "three had answered")
        assertEquals("https://t.example", puts[1].getValue("record").jsonObject["ticketUrl"]?.jsonPrimitive?.content)
        assertEquals(Instant.parse("2026-01-01T00:00:00Z"), records[1].createdAt)
        assertEquals(
            listOf(CalendarLocation.Address(country = "US", street = "1 Trailhead Rd", locality = "Draper", region = "UT")),
            records[1].locations.orEmpty().filterNot { it is CalendarLocation.Geo },
            "the address another app set stays; the meeting point is the form's",
        )
        assertEquals(1, records[1].locations.orEmpty().count { it is CalendarLocation.Geo })
        assertTrue(records.all { it.name == "Tuesday night ride, later" })

        calls.clear()
        events.save(club, moved.copy(name = "Just this one"), editing = series[0], scope = SeriesScope.THIS)
        assertEquals(
            listOf(series[0].rkey),
            bodies("host.test", "com.atproto.space.putRecord")
                .filter { it.str("collection") == Nsid.CALENDAR_EVENT }
                .map { it.str("rkey") },
        )
    }

    @Test
    fun endingASeriesDeletesUnansweredDatesAndCancelsAnsweredOnes() = runTest {
        repository().create("https://host.test", draft)
        calls.clear()
        val events = events()
        events.save(club, eventDraft.copy(weekly = true))
        events.readingWhatWasWritten()
        val series = writtenSeries(goingCount = { if (it == 1) 2 else 0 }).take(3)
        serveEvents(*series.toTypedArray())
        val basic = AtJson.parseToJsonElement(clubView).jsonObject.getValue("club").jsonObject.getValue("basic")
        appViewAnswers[Nsid.CLUB_GET_EVENT] =
            """{"event":${AtJson.encodeToString(ClubEventView.serializer(), series[0])},"club":$basic,"attendees":[]}"""
        calls.clear()

        events.endSeries(club, series[0].seriesId!!)
        val deleted = bodies("host.test", "com.atproto.space.deleteRecord").filter { it.str("collection") == Nsid.CALENDAR_EVENT }
        assertEquals(listOf(series[0].rkey, series[2].rkey), deleted.map { it.str("rkey") })
        val cancelled = bodies("host.test", "com.atproto.space.putRecord").single()
        assertEquals(series[1].rkey, cancelled.str("rkey"))
        val record = AtJson.decodeFromJsonElement(CalendarEventRecord.serializer(), cancelled.getValue("record"))
        assertEquals(CalendarEventStatus.CANCELLED, record.status)
        assertEquals("Tuesday night ride", record.name, "the rest as the club wrote it")
    }
}
