package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.ClubCalendarTokens
import io.github.solcott.activitytracker.appview.db.ClubEvents
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.ClubRsvps
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.SegmentMatchJobs
import io.github.solcott.activitytracker.appview.index.deleteClubEvent
import io.github.solcott.activitytracker.appview.index.deleteClubEventDetails
import io.github.solcott.activitytracker.appview.index.deleteClubRsvp
import io.github.solcott.activitytracker.appview.index.setConfirmation
import io.github.solcott.activitytracker.appview.index.upsertClubEvent
import io.github.solcott.activitytracker.appview.index.upsertClubEventDetails
import io.github.solcott.activitytracker.appview.index.upsertClubRsvp
import io.github.solcott.activitytracker.appview.index.upsertClubRsvpDetails
import io.github.solcott.activitytracker.appview.index.upsertSegment
import io.github.solcott.activitytracker.appview.segments.SegmentJobs
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.GetCalendarFeed
import io.github.solcott.activitytracker.lexicon.app.GetEvent
import io.github.solcott.activitytracker.lexicon.app.GetEvents
import io.github.solcott.activitytracker.lexicon.app.GetUpcomingEvents
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.cancelled
import io.github.solcott.activitytracker.lexicon.app.full
import io.github.solcott.activitytracker.lexicon.app.rkey
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.TrackMath
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** Club events (clubs/club-events) indexed from a club's events space and served per viewer, and the calendar feeds. */
class ClubEventsTest : ClubFixture() {
    private val club = Did(CLUB)
    private val events = SpaceUri.of(club, Nsid.SPACE_CLUB_EVENTS, "self")
    private val jobs = indexer.segmentJobs

    /** Lone Peak Riders: alice owns it, bob and dave are members; carol isn't one. */
    private fun riders(metaPublic: Boolean = true, unlisted: Boolean = false) {
        listOf(alice, bob, carol, DAVE).forEach(::profile)
        club(
            CLUB,
            "Lone Peak Riders",
            metaPublic = metaPublic,
            unlisted = unlisted,
            memberships = mapOf(alice to listOf("owner", "member"), bob to listOf("member"), DAVE to listOf("member")),
        )
    }

    private fun eventUri(rkey: String) = "at://$CLUB/${Nsid.CALENDAR_EVENT}/$rkey"

    /** The club's event [rkey], starting [hoursIn] hours after the fixture's now and lasting [lasting] hours. */
    @Suppress("LongParameterList")
    private fun event(
        rkey: String,
        hoursIn: Int,
        name: String = "Ride $rkey",
        lasting: Int = 2,
        status: String? = null,
        description: String? = null,
        startsAt: String? = (clock.now + hoursIn.hours).toString(),
        endsAt: String? = (clock.now + (hoursIn + lasting).hours).toString(),
        otherLocations: String = "",
    ) {
        val fields =
            listOfNotNull(
                    startsAt?.let { """"startsAt":"$it"""" },
                    endsAt?.let { """"endsAt":"$it"""" },
                    status?.let { """"status":"$it"""" },
                    description?.let { """"description":"$it"""" },
                    """"locations":[$TRAILHEAD$otherLocations]""",
                )
                .joinToString("") { ",$it" }
        transaction(db) {
            upsertClubEvent(
                club,
                rkey,
                "bafy$rkey",
                json("""{"${'$'}type":"${Nsid.CALENDAR_EVENT}","name":"$name","createdAt":"2026-10-01T07:00:00Z"$fields}"""),
                jobs,
                now,
            )
        }
    }

    @Suppress("LongParameterList")
    private fun details(
        rkey: String,
        kind: String = ClubEventKind.WORKOUT,
        timeZone: String = "America/Denver",
        sportGroup: String? = "ride",
        cap: Int? = null,
        seriesId: String? = null,
        paceGroups: String? = null,
        route: String? = null,
    ) {
        val fields =
            listOfNotNull(
                    sportGroup?.let { """"sportGroup":"$it"""" },
                    route?.let { """"route":{"uri":"$it","cid":"bafyroute"}""" },
                    cap?.let { """"cap":$it""" },
                    seriesId?.let { """"seriesId":"$it"""" },
                    paceGroups?.let { """"paceGroups":$it""" },
                )
                .joinToString("") { ",$it" }
        transaction(db) {
            upsertClubEventDetails(
                club,
                rkey,
                json(
                    """{"${'$'}type":"${Nsid.CLUB_EVENT_DETAILS}","kind":"$kind","timeZone":"$timeZone",""" +
                        """"createdAt":"2026-10-01T07:00:00Z"$fields}""",
                ),
                jobs,
                now,
            )
        }
    }

    /** [author]'s answer to [rkey], naming [subject] (the event by default), at [at] ms. */
    private fun rsvp(
        author: String,
        rkey: String,
        status: String? = CalendarRsvpStatus.GOING,
        subject: String = eventUri(rkey),
        at: Long = now,
    ) =
        transaction(db) {
            upsertClubRsvp(
                events,
                Did(author),
                rkey,
                json(
                    """{"${'$'}type":"${Nsid.CALENDAR_RSVP}","subject":{"uri":"$subject","cid":"$CID"}""" +
                        status.let { if (it == null) "}" else ""","status":"$it"}""" },
                ),
                jobs,
                at,
            )
        }

    private fun paceGroup(author: String, rkey: String, group: String) =
        transaction(db) {
            upsertClubRsvpDetails(
                events,
                Did(author),
                rkey,
                json("""{"${'$'}type":"${Nsid.CLUB_RSVP_DETAILS}","paceGroup":"$group","createdAt":"2026-10-01T07:00:00Z"}"""),
                now,
            )
        }

    private fun indexedEvents(): Map<String, String?> =
        transaction(db) {
            ClubEvents.selectAll().where { ClubEvents.cid.isNotNull() }.associate { it[ClubEvents.rkey] to it[ClubEvents.name] }
        }

    private fun rsvps(): Map<String, String?> =
        transaction(db) {
            ClubRsvps.selectAll().associate { "${it[ClubRsvps.authorDid]}/${it[ClubRsvps.eventRkey]}" to it[ClubRsvps.status] }
        }

    private fun block(author: String, subject: String) =
        commit(
            author,
            Nsid.BSKY_GRAPH_BLOCK,
            "3kb${subject.last()}",
            """{"${'$'}type":"app.bsky.graph.block","subject":"$subject","createdAt":"2026-10-14T07:00:00Z"}""",
        )

    private suspend fun HttpClient.events(viewer: String, query: String = ""): GetEvents.Output {
        val response = query(Nsid.CLUB_GET_EVENTS, "club=$CLUB$query", viewer)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return decode(response.bodyAsText(), GetEvents.Output.serializer())
    }

    private suspend fun HttpClient.event(viewer: String, rkey: String): HttpResponse =
        query(Nsid.CLUB_GET_EVENT, "uri=${eventUri(rkey).encodeURLParameter()}", viewer)

    private suspend fun HttpClient.eventOk(viewer: String, rkey: String): GetEvent.Output {
        val response = event(viewer, rkey)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return decode(response.bodyAsText(), GetEvent.Output.serializer())
    }

    private suspend fun HttpClient.feedUrl(viewer: String, reset: Boolean = false): HttpResponse {
        val nsid = if (reset) Nsid.CLUB_RESET_CALENDAR_FEED else Nsid.CLUB_GET_CALENDAR_FEED
        return post("/xrpc/$nsid") {
            header(HttpHeaders.Authorization, "Bearer ${keys.getValue(viewer).serviceJwt(viewer, service, nsid)}")
            contentType(ContentType.Application.Json)
            setBody("""{"club":"$CLUB"}""")
        }
    }

    private suspend fun HttpClient.token(viewer: String, reset: Boolean = false): String {
        val response = feedUrl(viewer, reset)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        val url = decode(response.bodyAsText(), GetCalendarFeed.Output.serializer()).url
        assertTrue(url.contains("/club/$CLUB/events.ics?t="), url)
        return url.substringAfter("?t=")
    }

    private suspend fun HttpClient.ics(token: String? = null) = get("/club/$CLUB/events.ics" + token?.let { "?t=$it" }.orEmpty())

    private fun GetEvents.Output.rkeys() = events.map { it.rkey }

    // Indexing (2.3, 2.4).

    @Test
    fun anEventIsIndexedOnlyWhenItsNameAndTimesHold() {
        riders()
        event("3e1", hoursIn = 24)
        event("3e2", hoursIn = 24, name = "")
        event("3e3", hoursIn = 24, name = "x".repeat(121))
        event("3e4", hoursIn = 24, startsAt = (clock.now + 24.hours).toString(), endsAt = (clock.now + 23.hours).toString())
        event("3e5", hoursIn = 24, startsAt = null)
        event("3e6", hoursIn = 24, description = "d".repeat(3001))
        assertEquals(mapOf("3e1" to "Ride 3e1"), indexedEvents())

        // A rewrite that breaks a rule stops it being served; a replay of the good one brings it back once.
        event("3e1", hoursIn = 24, name = "")
        assertEquals(emptyMap(), indexedEvents())
        event("3e1", hoursIn = 24)
        event("3e1", hoursIn = 24)
        assertEquals(mapOf("3e1" to "Ride 3e1"), indexedEvents())
        assertEquals(1, transaction(db) { ClubEvents.selectAll().count() }, "a broken event's row is gone, not kept empty")
    }

    @Test
    fun anEventWithoutDetailsReadsAsAWorkoutInUtcAndDetailsAreHeldToTheirLimits() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        riders()
        event("3e1", hoursIn = 24)
        client.eventOk(bob, "3e1").event.let {
            assertEquals(ClubEventKind.WORKOUT, it.kind)
            assertEquals("UTC", it.timeZone)
            assertNull(it.sportGroup)
            assertEquals(405_000_000, it.meetingPoint?.lat)
            assertEquals("Trailhead", it.meetingPoint?.name)
        }

        details("3e1", kind = "potluck", timeZone = "Mars/Olympus", cap = 10)
        client.eventOk(bob, "3e1").event.let {
            assertEquals(ClubEventKind.WORKOUT, it.kind, "an unknown kind reads as a workout")
            assertEquals("UTC", it.timeZone, "an unknown zone reads as UTC")
            assertEquals(10, it.cap)
        }
        details("3e1", cap = 501)
        assertNull(client.eventOk(bob, "3e1").event.cap, "a cap past 500 drops the details")
        details("3e1", sportGroup = "jetpack")
        assertNull(client.eventOk(bob, "3e1").event.sportGroup)
        val seven = (1..7).joinToString(prefix = "[", postfix = "]") { """{"id":"g$it","name":"Group $it"}""" }
        details("3e1", paceGroups = seven)
        assertEquals(emptyList(), client.eventOk(bob, "3e1").event.paceGroups)
        details("3e1", kind = ClubEventKind.SOCIAL, paceGroups = """[{"id":"a","name":"Fast"},{"id":"b","name":"Chatty"}]""")
        assertEquals(listOf("a", "b"), client.eventOk(bob, "3e1").event.paceGroups.map { it.id })
        assertEquals("America/Denver", client.eventOk(bob, "3e1").event.timeZone)

        transaction(db) { deleteClubEventDetails(club, "3e1", jobs, now) }
        assertEquals(ClubEventKind.WORKOUT, client.eventOk(bob, "3e1").event.kind)
    }

    /** clubs/club-events: the first address or place another calendar app set is served as one line; FSQ and H3 have none. */
    @Test
    fun theFirstAddressOrPlaceAnotherAppSetIsServedUnderTheMeetingPoint() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        riders()
        val t = "${'$'}type"
        val fsq = """{"$t":"community.lexicon.location.fsq","fsq_place_id":"4b0","name":"Cafe"}"""
        val address =
            """{"$t":"community.lexicon.location.address","country":"US","street":"1 Trailhead Rd","locality":"Draper","region":"UT"}"""
        event("3p1", hoursIn = 24, otherLocations = ",$fsq,$address")
        event("3p2", hoursIn = 25, otherLocations = """,{"$t":"community.lexicon.location.address","country":"US"}""")
        event("3p3", hoursIn = 26)
        assertEquals("1 Trailhead Rd, Draper, UT", client.eventOk(bob, "3p1").event.place, "the Foursquare place has no line")
        assertEquals("Trailhead", client.eventOk(bob, "3p1").event.meetingPoint?.name)
        assertEquals("US", client.eventOk(bob, "3p2").event.place, "an address of a country alone")
        assertNull(client.eventOk(bob, "3p3").event.place)
        event("3p1", hoursIn = 24)
        assertNull(client.eventOk(bob, "3p1").event.place, "an edit that drops it clears it")
    }

    @Test
    fun anEventsRouteIsServedWithItsNameAndItsLineAtPrecisionFive() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        riders()
        val points = listOf(GeoPoint(40.5, -111.9), GeoPoint(40.51, -111.89), GeoPoint(40.52, -111.88))
        val segment = "at://$alice/${Nsid.FEED_SEGMENT}/3seg"
        transaction(db) {
            upsertSegment(
                json(
                    """{"${'$'}type":"${Nsid.FEED_SEGMENT}","name":"Corner Canyon climb","sport":"ride",""" +
                        """"line":"${SegmentGeometry.encodePolyline(points)}","source":"athlete","license":"CC0-1.0",""" +
                        """"createdAt":"2026-10-01T00:00:00Z"}""",
                ),
                Did(alice),
                AtUri(segment),
                "bafyseg",
                jobs,
                now,
            )
        }
        event("3e1", hoursIn = 24)
        details("3e1", route = segment)
        val route = assertNotNull(client.eventOk(bob, "3e1").event.route)
        assertEquals("Corner Canyon climb", route.name)
        assertEquals(TrackMath.encodePoints(points), route.line)

        // A take-down withholds the segment everywhere it's named: the event keeps only which route it was.
        label(segment, "!takedown")
        val withheld = assertNotNull(client.eventOk(bob, "3e1").event.route)
        assertEquals(AtUri(segment), withheld.uri)
        assertNull(withheld.name)
        assertNull(withheld.line)
    }

    @Test
    fun anEventsPathRouteIsWithheldWhenTakenDown() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        riders()
        val path = "at://$alice/${Nsid.FEED_PATH}/3path"
        val line = SegmentGeometry.encodePolyline(listOf(GeoPoint(40.5, -111.9), GeoPoint(40.51, -111.89)))
        transaction(db) {
            Paths.insert {
                it[uri] = path
                it[cid] = "bafypath"
                it[authorDid] = alice
                it[kind] = PathKind.TRAIL
                it[name] = "Rush Trail"
                it[lines] = line
                it[lengthM] = 1_400
                it[minLatE7] = 0
                it[maxLatE7] = 0
                it[minLngE7] = 0
                it[maxLngE7] = 0
                it[dataSource] = "osm"
                it[license] = "ODbL-1.0"
                it[indexedAt] = now
            }
        }
        event("3e1", hoursIn = 24)
        details("3e1", route = path)
        assertEquals("Rush Trail", client.eventOk(bob, "3e1").event.route?.name)

        label(path, "!takedown")
        val withheld = assertNotNull(client.eventOk(bob, "3e1").event.route)
        assertNull(withheld.name)
        assertNull(withheld.line)
    }

    @Test
    fun rsvpsAreKeptOnlyForThisClubsEventUnderItsKeyFromMembers() {
        riders()
        event("3e1", hoursIn = 24)
        rsvp(bob, "3e1")
        rsvp(DAVE, "3e1", subject = "at://$OTHER/${Nsid.CALENDAR_EVENT}/3e1")
        rsvp(alice, "3e1", subject = eventUri("3e2"))
        rsvp(carol, "3e1")
        rsvp(alice, "3e9", subject = eventUri("3e9"))
        assertEquals(mapOf("$bob/3e1" to CalendarRsvpStatus.GOING), rsvps())

        rsvp(bob, "3e1", status = "${Nsid.CALENDAR_RSVP}#perhaps")
        assertEquals(emptyMap(), rsvps(), "an unknown answer drops the earlier one")
    }

    @Test
    fun aChangedAnswerKeepsItsFirstGoingTimeAndAPaceGroupOutlivesTheAnswer() {
        riders()
        event("3e1", hoursIn = 24)
        rsvp(bob, "3e1", at = now)
        rsvp(bob, "3e1", status = CalendarRsvpStatus.INTERESTED, at = now + 1000)
        rsvp(bob, "3e1", at = now + 2000)
        val row = transaction(db) { ClubRsvps.selectAll().single() }
        assertEquals(CalendarRsvpStatus.GOING, row[ClubRsvps.status])
        assertEquals(now, row[ClubRsvps.firstGoingAt])

        paceGroup(bob, "3e1", "a")
        transaction(db) { deleteClubRsvp(club, Did(bob), "3e1", jobs, now) }
        val kept = transaction(db) { ClubRsvps.selectAll().single() }
        assertNull(kept[ClubRsvps.status])
        assertEquals("a", kept[ClubRsvps.paceGroup])
    }

    @Test
    fun anEventsChangeQueuesItsLinksAndItsDeleteTakesItsAnswers() {
        riders()
        event("3e1", hoursIn = 24)
        assertEquals(
            listOf(eventUri("3e1")),
            transaction(db) {
                SegmentMatchJobs.selectAll().where { SegmentMatchJobs.kind eq SegmentJobs.EVENT }.map { it[SegmentMatchJobs.subjectUri] }
            },
        )
        rsvp(bob, "3e1")
        transaction(db) { deleteClubEvent(club, "3e1") }
        assertEquals(emptyMap(), indexedEvents())
        assertEquals(emptyMap(), rsvps())
    }

    // Who sees them (3.1).

    @Test
    fun membersSeeEventsAndAPublicClubShowsThemToSignedInViewersWithoutAnswers() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        riders()
        event("3e1", hoursIn = 24)
        rsvp(bob, "3e1")

        val member = client.events(alice)
        assertEquals(listOf("3e1"), member.rkeys())
        assertEquals(1, member.events.single().goingCount)
        assertTrue(member.events.single().canRsvp)
        assertTrue(member.events.single().canEdit, "alice owns the club")
        assertFalse(client.events(bob).events.single().canEdit)

        val stranger = client.events(carol)
        assertEquals(listOf("3e1"), stranger.rkeys())
        assertNull(stranger.events.single().viewer)
        assertFalse(stranger.events.single().canRsvp)
        assertNull(client.eventOk(carol, "3e1").attendees, "answers are for members")
        assertEquals(listOf(bob), client.eventOk(alice, "3e1").attendees?.map { it.actor.did.value })
        assertEquals(HttpStatusCode.Forbidden, client.query(Nsid.CLUB_GET_EVENT_ACTIVITIES, "uri=${eventUri("3e1")}", carol).status)
        assertEquals(HttpStatusCode.Unauthorized, client.query(Nsid.CLUB_GET_EVENTS, "club=$CLUB", null).status)
    }

    @Test
    fun aMembersOnlyClubsEventsAreHiddenFromOthersAndATakenDownClubsFromEveryone() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        riders(metaPublic = false)
        event("3e1", hoursIn = 24)
        assertEquals(HttpStatusCode.Forbidden, client.query(Nsid.CLUB_GET_EVENTS, "club=$CLUB", carol).status)
        val single = client.event(carol, "3e1")
        assertEquals(HttpStatusCode.BadRequest, single.status)
        assertTrue(single.bodyAsText().contains("NotFound"), "as unknown as a deleted one")
        assertEquals(listOf("3e1"), client.events(bob).rkeys())

        label(CLUB, "!takedown")
        assertNotEquals(HttpStatusCode.OK, client.query(Nsid.CLUB_GET_EVENTS, "club=$CLUB", bob).status)
        assertTrue(client.event(bob, "3e1").bodyAsText().contains("NotFound"))
    }

    // Lists (3.2, 3.2a).

    @Test
    fun upcomingEventsAreInOrderAndPagedWithCancelledOnesInPlace() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        riders()
        event("3e3", hoursIn = 72)
        event("3e1", hoursIn = 24)
        event("3e2", hoursIn = 48, status = CalendarEventStatus.CANCELLED)
        event("3e0", hoursIn = -5)
        event("3e4", hoursIn = -1)

        assertEquals(listOf("3e4", "3e1", "3e2", "3e3"), client.events(bob).rkeys(), "under way counts as upcoming, ended doesn't")
        val first = client.events(bob, "&limit=2")
        assertEquals(listOf("3e4", "3e1"), first.rkeys())
        assertEquals(listOf("3e2", "3e3"), client.events(bob, "&limit=2&cursor=${first.cursor}").rkeys())
        assertTrue(client.events(bob).events.first { it.rkey == "3e2" }.cancelled)
        assertEquals(listOf("3e0"), client.events(bob, "&when=past").rkeys())
        assertEquals(HttpStatusCode.BadRequest, client.query(Nsid.CLUB_GET_EVENTS, "club=$CLUB&when=soon", bob).status)
    }

    @Test
    fun aSeriesIsListedOnceAtItsNextUncancelledDateWithItsOtherDatesCounted() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        riders()
        listOf("3s1" to 24, "3s2" to 24 * 8, "3s3" to 24 * 15).forEach { (rkey, hours) ->
            event(rkey, hoursIn = hours)
            details(rkey, seriesId = "tuesdays")
        }
        event("3s1", hoursIn = 24, status = CalendarEventStatus.CANCELLED)
        event("3e1", hoursIn = 30)

        val listed = client.events(bob)
        assertEquals(listOf("3e1", "3s2"), listed.rkeys())
        assertEquals(2, listed.events.first { it.rkey == "3s2" }.moreDates)
        assertNull(listed.events.first { it.rkey == "3e1" }.moreDates)
        assertEquals(listOf("3s1", "3s2", "3s3"), client.events(bob, "&series=tuesdays").rkeys())
    }

    @Test
    fun countsLeaveOutABlockedAttendeeAndUpcomingSpansTheViewersClubs() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        riders()
        event("3e1", hoursIn = 24)
        details("3e1", paceGroups = """[{"id":"a","name":"Fast"}]""")
        event("3e2", hoursIn = 48, status = CalendarEventStatus.CANCELLED)
        event("3e3", hoursIn = 72)
        event("3e4", hoursIn = 96)
        event("3e5", hoursIn = 120)
        rsvp(bob, "3e1")
        rsvp(DAVE, "3e1")
        paceGroup(DAVE, "3e1", "a")
        block(alice, DAVE)

        val shown = client.eventOk(alice, "3e1")
        assertEquals(1, shown.event.goingCount)
        assertEquals(0, shown.event.paceGroups.single().goingCount)
        assertEquals(listOf(bob), shown.attendees?.map { it.actor.did.value })
        assertEquals(2, client.eventOk(bob, "3e1").event.goingCount)

        val upcoming =
            decode(client.query(Nsid.CLUB_GET_UPCOMING_EVENTS, "", bob).bodyAsText(), GetUpcomingEvents.Output.serializer()).events
        assertEquals(listOf("3e1", "3e3", "3e4"), upcoming.map { it.event.rkey }, "the next three, none cancelled")
        assertEquals("Lone Peak Riders", upcoming.first().club.displayName)
        assertEquals(
            emptyList(),
            decode(client.query(Nsid.CLUB_GET_UPCOMING_EVENTS, "", carol).bodyAsText(), GetUpcomingEvents.Output.serializer()).events,
        )
    }

    // Cap and waitlist (3.3).

    @Test
    fun goingPastTheCapWaitsInTheOrderPeopleFirstSaidGoing() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        riders()
        event("3e1", hoursIn = 24)
        details("3e1", cap = 1)
        rsvp(bob, "3e1", at = now + 2)
        rsvp(alice, "3e1", at = now + 1)
        rsvp(DAVE, "3e1", status = CalendarRsvpStatus.INTERESTED, at = now + 3)

        val event = client.eventOk(alice, "3e1")
        assertEquals(1, event.event.goingCount)
        assertTrue(event.event.full)
        assertEquals(listOf(alice to false, DAVE to false, bob to true), event.attendees?.map { it.actor.did.value to it.waitlisted })
        assertEquals(1, client.eventOk(bob, "3e1").event.viewer?.waitlistPlace)
        assertNull(client.eventOk(alice, "3e1").event.viewer?.waitlistPlace)

        // Alice steps back: Bob moves up.
        rsvp(alice, "3e1", status = CalendarRsvpStatus.NOT_GOING)
        val going = client.eventOk(alice, "3e1").attendees?.filter { !it.waitlisted && it.rsvp == CalendarRsvpStatus.GOING }
        assertEquals(listOf(bob), going?.map { it.actor.did.value })

        // A member who left counts no more.
        transaction(db) { ClubMembers.deleteWhere { (clubDid eq CLUB) and (memberDid eq bob) } }
        assertEquals(0, client.eventOk(alice, "3e1").event.goingCount)

        transaction(db) { deleteClubEvent(club, "3e1") }
        assertTrue(client.event(alice, "3e1").bodyAsText().contains("NotFound"))
    }

    // Calendar feeds (3.6).

    @Test
    fun aPublicClubsFeedNeedsNoTokenAndAMembersOnlyClubsNeedsAMembersCurrentOne() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        riders(metaPublic = false)
        event("3e1", hoursIn = 24, description = "Bring lights")
        details("3e1")
        rsvp(bob, "3e1")

        assertEquals(HttpStatusCode.NotFound, client.ics().status)
        assertEquals(HttpStatusCode.NotFound, client.ics("nonsense").status)
        assertEquals(HttpStatusCode.Forbidden, client.feedUrl(carol).status)

        val token = client.token(bob)
        assertEquals(token, client.token(bob), "the same URL until it's reset")
        val feed = client.ics(token)
        assertEquals(HttpStatusCode.OK, feed.status)
        assertEquals(ContentType.parse("text/calendar; charset=utf-8"), feed.headers[HttpHeaders.ContentType]?.let(ContentType::parse))
        val text = feed.bodyAsText()
        assertTrue(text.contains("UID:${eventUri("3e1")}"), text)
        assertTrue(text.contains("DTSTART;TZID=America/Denver:20261015T"), text)
        assertTrue(text.contains("BEGIN:VTIMEZONE"), text)
        assertTrue(text.contains("X-WR-CALNAME:Lone Peak Riders"), text)
        assertTrue(text.contains("DESCRIPTION:Bring lights"), text)
        assertTrue(text.contains("STATUS:CONFIRMED"), text)
        assertFalse(text.contains("ATTENDEE"), "no answers ever")
        assertFalse(text.contains(bob))
        assertTrue(transaction(db) { ClubCalendarTokens.selectAll().none { it[ClubCalendarTokens.tokenHash] == token } }, "only its hash")

        val reset = client.token(bob, reset = true)
        assertNotEquals(token, reset)
        assertEquals(HttpStatusCode.NotFound, client.ics(token).status)
        assertEquals(HttpStatusCode.OK, client.ics(reset).status)

        // Leaving the club deletes the token.
        transaction(db) { setConfirmation(club, Did(bob), "3m1", present = false, now = now) }
        assertEquals(HttpStatusCode.NotFound, client.ics(reset).status)
        assertTrue(transaction(db) { ClubCalendarTokens.selectAll().empty() })
    }

    @Test
    fun aPublicClubsFeedIsServedToAnyone() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        riders()
        event("3e1", hoursIn = 24, status = CalendarEventStatus.CANCELLED)
        val text = client.ics().bodyAsText()
        assertTrue(text.contains("STATUS:CANCELLED"), text)
        assertTrue(text.contains("DTSTART:20261015T120000Z"), "an event without details is in UTC: $text")
    }

    private companion object {
        const val CID = "bafyreihwzzyxpay7qndclffr6usq5te3of4fra7yucklue2b5ckxhq7aeq"

        /** Every test event's first location: a community geo. */
        val TRAILHEAD = $$"""{"$type":"$${Nsid.LOCATION_GEO}","latitude":"40.5","longitude":"-111.8","name":"Trailhead"}"""
    }
}
