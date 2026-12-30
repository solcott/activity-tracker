package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.ClubEventRaceCourse
import io.github.solcott.activitytracker.appview.db.ClubEventRaces
import io.github.solcott.activitytracker.appview.db.RaceOptIns
import io.github.solcott.activitytracker.appview.db.SegmentBoardEfforts
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.index.upsertClubEvent
import io.github.solcott.activitytracker.appview.index.upsertClubEventDetails
import io.github.solcott.activitytracker.appview.index.upsertSegment
import io.github.solcott.activitytracker.appview.segments.TIER_FOLLOWERS
import io.github.solcott.activitytracker.appview.segments.TIER_PUBLIC
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetEvent
import io.github.solcott.activitytracker.lexicon.app.GetRaceBoard
import io.github.solcott.activitytracker.lexicon.app.GetRaces
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.RaceState
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.ktor.client.HttpClient
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

/**
 * Races (clubs/race-events) and race boards (segments/race-boards): a race organizer's club marks an event a race with a course and a
 * window; the board lists only racers who chose it, from the efforts segment boards rank, as the viewer may see them.
 *
 * Wasatch Trail Series' club: alice owns it, bob is a member; carol and dave aren't. The fixture's clock reads 12:00 UTC on Oct 14, and
 * Corner Canyon Classic's window runs 07:00 to 14:00 that day.
 */
class RaceEventsTest : ClubFixture() {
    private val club = Did(CLUB)
    private val jobs = indexer.segmentJobs
    private val windowStart = Instant.parse("2026-10-14T07:00:00Z")
    private val windowEnd = Instant.parse("2026-10-14T14:00:00Z")
    private val classic = "at://$CLUB/${Nsid.CALENDAR_EVENT}/3race"
    private val course = (1..4).map { "at://$alice/${Nsid.FEED_SEGMENT}/3seg$it" }

    private fun series(kind: String? = ClubKind.RACE_ORGANIZER, org: String? = null, metaPublic: Boolean = true) {
        listOf(alice, bob, carol, DAVE).forEach(::profile)
        club(
            CLUB,
            "Wasatch Trail Series",
            metaPublic = metaPublic,
            memberships = mapOf(alice to listOf("owner", "member"), bob to listOf("member")),
            kind = kind,
            org = org,
        )
        course.forEachIndexed { i, uri -> segment(uri, "Segment ${i + 1}", sport = "ride", offset = i) }
    }

    /** An active segment of [sport] at [uri], the [offset]-th along the course. */
    private fun segment(uri: String, name: String, sport: String, offset: Int) {
        val base = 40.5 + offset * 0.02
        val points = listOf(GeoPoint(base, -111.9), GeoPoint(base + 0.005, -111.895), GeoPoint(base + 0.01, -111.89))
        transaction(db) {
            upsertSegment(
                json(
                    """{"${'$'}type":"${Nsid.FEED_SEGMENT}","name":"$name","sport":"$sport",""" +
                        """"line":"${SegmentGeometry.encodePolyline(points)}","source":"athlete","license":"CC0-1.0",""" +
                        """"createdAt":"2026-10-01T00:00:00Z"}""",
                ),
                Did(alice),
                AtUri(uri),
                "bafy${uri.takeLast(4)}",
                jobs,
                now,
            )
            Segments.update({ Segments.uri eq uri }) { it[status] = SegmentStatus.ACTIVE }
        }
    }

    /** The race event, its details carrying [courseUris] and the window, [status] when given. */
    @Suppress("LongParameterList") // Each field of the event and its race, defaulted, so a test names only those it sets.
    private fun race(
        courseUris: List<String> = course,
        start: Instant = windowStart,
        end: Instant = windowEnd,
        status: String? = null,
        rkey: String = "3race",
        name: String = "Corner Canyon Classic",
        withRace: Boolean = true,
        courseGrant: Boolean = false,
    ) {
        val statusJson = status?.let { ""","status":"$it"""" }.orEmpty()
        transaction(db) {
            upsertClubEvent(
                club,
                rkey,
                "bafy$rkey",
                json(
                    """{"${'$'}type":"${Nsid.CALENDAR_EVENT}","name":"$name","createdAt":"2026-10-01T07:00:00Z",""" +
                        """"startsAt":"$start","endsAt":"${start + 2.hours}"$statusJson}""",
                ),
                jobs,
                now,
            )
            val courseJson = courseUris.joinToString { """{"uri":"$it","cid":"bafyc"}""" }
            val grantJson = if (courseGrant) ""","courseGrant":{"contact":"races@wasatchtrails.org"}""" else ""
            val raceJson = if (withRace) ""","race":{"course":[$courseJson],"windowStart":"$start","windowEnd":"$end"$grantJson}""" else ""
            upsertClubEventDetails(
                club,
                rkey,
                json(
                    """{"${'$'}type":"${Nsid.CLUB_EVENT_DETAILS}","kind":"workout","sportGroup":"ride","timeZone":"America/Denver",""" +
                        """"createdAt":"2026-10-01T07:00:00Z"$raceJson}""",
                ),
                jobs,
                now,
            )
        }
    }

    /**
     * [athlete]'s activity [activity] with board efforts on [segments], the first starting [startMinutes] after 07:00, each 20 minutes long
     * and 5 apart, at [tier].
     */
    @Suppress("LongParameterList") // Who rode, which activity, and how.
    private fun ride(
        athlete: String,
        activity: String,
        startMinutes: Int = 12,
        segments: List<String> = course,
        tier: Short = TIER_PUBLIC,
        board: String = "ride",
    ) =
        transaction(db) {
            val uri = "at://$athlete/${Nsid.FEED_ACTIVITY}/$activity"
            segments.forEachIndexed { i, segment ->
                val started = windowStart + (startMinutes + i * 25).minutes
                SegmentBoardEfforts.insert {
                    it[id] = "$uri#$i"
                    it[segmentUri] = segment
                    it[authorDid] = athlete
                    it[activityUri] = uri
                    it[SegmentBoardEfforts.board] = board
                    it[elapsedS] = 20 * 60
                    it[rankMs] = 20 * 60 * 1000L
                    it[startedOn] = "2026-10-14"
                    it[startedAt] = started.toEpochMilliseconds()
                    it[SegmentBoardEfforts.tier] = tier
                    it[withheldUntil] = null
                }
            }
        }

    private fun optIn(athlete: String, rkey: String = "3opt", event: String = classic) =
        selfWrite(
            SpaceUri.of(Did(athlete), Nsid.SPACE_ATHLETE, "self"),
            Nsid.FEED_RACE_RESULTS_OPT_IN,
            rkey,
            """{"${'$'}type":"${Nsid.FEED_RACE_RESULTS_OPT_IN}","event":"$event","createdAt":"2026-10-14T06:00:00Z"}""",
        )

    private fun optOut(athlete: String, rkey: String = "3opt") = runBlocking {
        indexer.spaceDelete(SpaceUri.of(Did(athlete), Nsid.SPACE_ATHLETE, "self"), Nsid.FEED_RACE_RESULTS_OPT_IN, rkey)
    }

    private suspend fun HttpClient.eventOf(viewer: String, uri: String = classic): GetEvent.Output {
        val response = query(Nsid.CLUB_GET_EVENT, "uri=${uri.encodeURLParameter()}", viewer)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return decode(response.bodyAsText(), GetEvent.Output.serializer())
    }

    private suspend fun HttpClient.board(viewer: String, extra: String = ""): GetRaceBoard.Output {
        val response = query(Nsid.CLUB_GET_RACE_BOARD, "event=${classic.encodeURLParameter()}$extra", viewer)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return decode(response.bodyAsText(), GetRaceBoard.Output.serializer())
    }

    private suspend fun HttpClient.races(viewer: String, actor: String = CLUB): GetRaces.Output {
        val response = query(Nsid.CLUB_GET_RACES, "actor=${actor.encodeURLParameter()}", viewer)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return decode(response.bodyAsText(), GetRaces.Output.serializer())
    }

    private fun listed(output: GetRaceBoard.Output) = output.entries.map { it.athlete.did.value }

    @Test
    fun aRaceIsServedWithItsCourseWindowAndStateKeepingOnlyRankedSegmentsOfItsSport() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        series()
        val run = "at://$alice/${Nsid.FEED_SEGMENT}/3run"
        segment(run, "A run", sport = "run", offset = 5)
        race(courseUris = course.take(2) + run + course.drop(2))
        client.eventOf(bob).event.let { event ->
            val race = assertNotNull(event.race)
            assertEquals(course, race.course.map { it.uri.value })
            assertEquals(listOf("Segment 1", "Segment 2", "Segment 3", "Segment 4"), race.course.map { it.name })
            assertNotNull(race.course.first().line)
            assertEquals(windowStart, race.windowStart)
            assertEquals(RaceState.LIVE, race.state)
            assertEquals(false, race.viewer?.shownOnResults)
            assertNull(event.canRace)
        }
        assertEquals(true, client.eventOf(alice).event.canRace)

        clock.now = windowStart - 3.days
        assertEquals(RaceState.UPCOMING, client.eventOf(bob).event.race?.state)
        clock.now = windowEnd + 1.hours
        assertEquals(RaceState.RESULTS, client.eventOf(bob).event.race?.state)
        race(status = CalendarEventStatus.CANCELLED)
        assertEquals(RaceState.CANCELLED, client.eventOf(bob).event.race?.state)
    }

    @Test
    fun anInvalidWindowOrAnEmptyCourseReadsAsAnOrdinaryEvent() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        series()
        race(end = windowStart + 40.days)
        assertNull(client.eventOf(bob).event.race)
        race(end = windowStart - 1.hours)
        assertNull(client.eventOf(bob).event.race)
        race(courseUris = listOf("at://$alice/${Nsid.FEED_SEGMENT}/3missing"))
        assertNull(client.eventOf(bob).event.race)
        race()
        assertNotNull(client.eventOf(bob).event.race)
        race(withRace = false)
        assertNull(client.eventOf(bob).event.race)
        assertTrue(transaction(db) { ClubEventRaces.selectAll().empty() && ClubEventRaceCourse.selectAll().empty() })
    }

    @Test
    fun onlyARaceOrganizersClubHoldsRacesAndALinkEndingEndsThem() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        val org = "did:plc:wasatchtrails"
        series(kind = null, org = org)
        race()
        assertNull(client.eventOf(bob).event.race, "a plain club's race reads as a workout")
        assertNull(client.eventOf(alice).event.canRace)

        commit(
            org,
            Nsid.ACTOR_ORGANIZATION,
            "self",
            """{"${'$'}type":"${Nsid.ACTOR_ORGANIZATION}","kind":"${OrganizationKind.RACE_ORGANIZER}","club":"$CLUB",""" +
                """"createdAt":"2026-10-01T00:00:00Z"}""",
        )
        assertNotNull(client.eventOf(bob).event.race, "linked to a race organizer account")
        assertEquals(true, client.eventOf(alice).event.canRace)
        assertEquals(listOf(classic), client.races(carol, actor = org).races.map { it.uri.value })

        commit(org, Nsid.ACTOR_ORGANIZATION, "self", null)
        assertNull(client.eventOf(bob).event.race, "the link ended")
    }

    @Test
    fun theBoardListsOnlyOptedInFullCourseFinishesStartedInTheWindow() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        series()
        race()
        ride(alice, "3a1", startMinutes = 12)
        ride(bob, "3b1", startMinutes = 30)
        ride(carol, "3c1", segments = course.take(3))
        ride(DAVE, "3d1", startMinutes = -10)
        listOf(alice, carol, DAVE).forEach { optIn(it) }

        client.board(bob).let { board ->
            assertEquals(listOf(alice), listed(board), "bob never chose; carol missed a segment; dave started before the window")
            assertEquals("ride", board.board)
            val entry = board.entries.single()
            assertEquals(1, entry.rank)
            // 07:12 to the end of the fourth effort, 75 + 20 minutes later.
            assertEquals(95 * 60, entry.finish.elapsedSeconds)
            assertEquals(false, board.viewer?.shownOnResults)
            assertEquals(95 * 60, board.viewer?.finish?.elapsedSeconds, "bob's own finish, though he isn't listed")
            assertNull(board.viewer?.rank)
        }
        assertEquals(1, client.eventOf(bob).event.race?.listedCount)

        optIn(bob)
        client.board(bob).let { board ->
            assertEquals(listOf(alice, bob), listed(board))
            assertEquals(true, board.viewer?.shownOnResults)
            assertEquals(1, board.viewer?.rank, "same time, same rank")
        }
        optOut(bob)
        assertEquals(listOf(alice), listed(client.board(bob)))
    }

    @Test
    fun aStrayDuplicateOptInChangesNothingAndARepoCopyIsIgnored() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        series()
        race()
        ride(bob, "3b1")
        commit(
            bob,
            Nsid.FEED_RACE_RESULTS_OPT_IN,
            "3repo",
            """{"${'$'}type":"${Nsid.FEED_RACE_RESULTS_OPT_IN}","event":"$classic","createdAt":"2026-10-14T06:00:00Z"}""",
        )
        assertEquals(emptyList(), listed(client.board(bob)), "a repo copy is never read")
        optIn(bob, rkey = "3opt1")
        optIn(bob, rkey = "3opt2")
        assertEquals(listOf(bob), listed(client.board(alice)))
        optOut(bob, rkey = "3opt2")
        assertEquals(listOf(bob), listed(client.board(alice)), "still one record naming the race")
        optOut(bob, rkey = "3opt1")
        assertEquals(emptyList(), listed(client.board(alice)))
        assertTrue(transaction(db) { RaceOptIns.selectAll().empty() })
    }

    @Test
    fun theBoardShowsOnlyFinishesTheViewerMaySeeAndNeverAcrossABlock() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        series()
        race()
        ride(alice, "3a1")
        ride(carol, "3c1", startMinutes = 20, tier = TIER_FOLLOWERS)
        optIn(alice)
        optIn(carol)
        follow(bob, carol)

        assertEquals(listOf(alice, carol), listed(client.board(bob)), "bob follows carol")
        assertEquals(listOf(alice), listed(client.board(DAVE)), "dave doesn't")
        assertEquals(listOf(carol), listed(client.board(bob, "&scope=following")), "bob follows only carol")
        commit(
            carol,
            Nsid.BSKY_GRAPH_BLOCK,
            "3kbb",
            """{"${'$'}type":"app.bsky.graph.block","subject":"$bob","createdAt":"2026-10-14T07:00:00Z"}""",
        )
        assertEquals(listOf(alice), listed(client.board(bob)), "carol blocked bob")
    }

    @Test
    fun theBoardFiltersByBracketAndType() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        series()
        race()
        ride(alice, "3a1")
        ride(bob, "3b1", startMinutes = 20)
        ride(carol, "3c1", board = "eBike")
        listOf(alice, bob, carol).forEach { optIn(it) }
        selfWrite(
            SpaceUri.of(Did(bob), Nsid.SPACE_ATHLETE, "self"),
            Nsid.ACTOR_LEADERBOARD_BRACKETS,
            "self",
            """{"${'$'}type":"${Nsid.ACTOR_LEADERBOARD_BRACKETS}","ageGroup":"0-19","updatedAt":"2026-10-14T06:00:00Z"}""",
        )
        client.board(bob).let {
            assertEquals(listOf("ride", "eBike"), it.boards)
            assertEquals(listOf(alice, bob), listed(it))
        }
        assertEquals(listOf(bob), listed(client.board(alice, "&ageGroup=0-19")))
        assertEquals(listOf(carol), listed(client.board(alice, "&board=eBike")))
        assertEquals(
            HttpStatusCode.BadRequest,
            client.query(Nsid.CLUB_GET_RACE_BOARD, "event=${classic.encodeURLParameter()}&board=x", bob).status,
        )
    }

    @Test
    fun aRaceIsServedExactlyToThoseWhoMaySeeItsEvent() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        series(metaPublic = false)
        race()
        assertEquals(HttpStatusCode.OK, client.query(Nsid.CLUB_GET_RACE_BOARD, "event=${classic.encodeURLParameter()}", bob).status)
        assertTrue(
            client.query(Nsid.CLUB_GET_RACE_BOARD, "event=${classic.encodeURLParameter()}", carol).bodyAsText().contains("NotFound"),
            "refused as getEvent refuses",
        )
        assertEquals(emptyList(), client.races(carol).races, "No races yet, to a non-member of a members-only club")
        assertEquals(listOf(classic), client.races(bob).races.map { it.uri.value })
    }

    @Test
    fun theRacesTabListsUpcomingAndLiveFirstThenPastMostRecentFirst() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        series()
        race()
        race(rkey = "3next", name = "Next", start = windowStart + 7.days, end = windowEnd + 7.days)
        race(rkey = "3old", name = "Old", start = windowStart - 30.days, end = windowEnd - 30.days)
        race(rkey = "3older", name = "Older", start = windowStart - 60.days, end = windowEnd - 60.days)
        race(rkey = "3ride", name = "Not a race", withRace = false)
        assertEquals(listOf("Corner Canyon Classic", "Next", "Old", "Older"), client.races(carol).races.map { it.name })
    }

    @Test
    fun theAthletesOwnActivityNamesTheRacesItFinishedAndNoOneElsesDoes() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        series()
        race()
        post(bob, "3b1", day = 14, sport = "ride")
        ride(bob, "3b1")
        val uri = "at://$bob/${Nsid.FEED_ACTIVITY}/3b1".encodeURLParameter()
        suspend fun races(viewer: String) =
            decode(client.query(Nsid.FEED_GET_ACTIVITY, "uri=$uri", viewer).bodyAsText(), GetActivity.Output.serializer())
                .activity
                .viewer
                ?.races
        val own = assertNotNull(races(bob)).single()
        assertEquals("Corner Canyon Classic", own.name)
        assertEquals(95 * 60, own.elapsedSeconds)
        assertFalse(own.shownOnResults)
        optIn(bob)
        assertEquals(true, races(bob)?.single()?.shownOnResults)
        assertNull(races(alice), "another viewer sees no Race card")
    }

    @Test
    fun theCourseGrantsStateIsForTheClubsOrganizersAlone() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        series()
        race(courseGrant = true)
        client.eventOf(alice).event.race?.courseGrant.let {
            assertEquals("waiting", it?.state, "the owner sees where the operator stands")
            assertEquals(windowEnd + 6.hours, it?.windowEnd)
        }
        assertNull(client.eventOf(bob).event.race?.courseGrant, "A member: no course-grant state")
        assertFalse(client.query(Nsid.CLUB_GET_EVENT, "uri=${classic.encodeURLParameter()}", alice).bodyAsText().contains("races@"))
        race()
        assertNull(client.eventOf(alice).event.race?.courseGrant, "withdrawn")
    }

    /** [athlete]'s indexed ride [rkey] started at [start], and [recorded] when given is its `recordedStart`. */
    private fun indexed(athlete: String, rkey: String, start: Instant = windowStart, recorded: String? = null, extra: String = "") =
        commit(
            athlete,
            Nsid.FEED_ACTIVITY,
            rkey,
            """{"sport":"ride","startedAt":"$start","elapsedTime":7200,$extra""" +
                recorded?.let { """"recordedStart":$it,""" }.orEmpty() +
                """"createdAt":"2026-10-14T09:00:00Z"}""",
        )

    @Test
    fun aMovedRideIsNoFinishAndOnlyItsAthleteIsTold() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        series()
        race()
        listOf(alice, bob).forEach { optIn(it) }
        indexed(alice, "3a1")
        ride(alice, "3a1")
        // Bob's clock was an hour behind; he set it right.
        indexed(bob, "3b1", recorded = """{"at":"${windowStart - 1.hours}"}""")
        ride(bob, "3b1")
        client.board(bob).let { board ->
            assertEquals(listOf(alice), listed(board))
            assertNull(board.viewer?.finish)
            assertEquals(true, board.viewer?.movedFinish)
        }
        assertEquals(true, client.eventOf(bob).event.race?.viewer?.movedFinish)
        assertNull(client.board(alice).viewer?.movedFinish, "nobody else hears of it")

        indexed(bob, "3b1", recorded = """{"at":"$windowStart","utcOffset":-420}""")
        ride(bob, "3b1")
        client.board(bob).let { board ->
            assertEquals(listOf(alice, bob), listed(board), "only the time zone was wrong")
            assertNull(board.viewer?.movedFinish)
        }

        // The move is in his Only me details alone: nothing public says so, and it still counts.
        indexed(bob, "3b1")
        // Any change to the activity works its board rows out again from its efforts, which this fixture has none of.
        selfWrite(
            SpaceUri.of(Did(bob), Nsid.SPACE_ATHLETE, "self"),
            Nsid.FEED_ACTIVITY_DETAILS,
            "3b1",
            """{"activity":"at://$bob/${Nsid.FEED_ACTIVITY}/3b1","startedAt":"$windowStart",""" +
                """"recordedStart":{"at":"${windowStart - 1.hours}"},"createdAt":"2026-10-14T09:00:00Z"}""",
        )
        ride(bob, "3b1")
        assertEquals(listOf(alice), listed(client.board(alice)))
        runBlocking { indexer.spaceDelete(SpaceUri.of(Did(bob), Nsid.SPACE_ATHLETE, "self"), Nsid.FEED_ACTIVITY_DETAILS, "3b1") }
        ride(bob, "3b1")
        assertEquals(listOf(alice, bob), listed(client.board(alice)), "restored")
    }

    @Test
    fun aCombinedRideWithAMovedMemberIsNoFinish() = testApplication {
        application { appView(config, db, verifier, clock = clock) }
        series()
        race()
        optIn(alice)
        val refs = listOf("3m1", "3m2").joinToString(",") { """"at://$alice/${Nsid.FEED_ACTIVITY}/$it"""" }
        val members = """"combined":{"members":[$refs],"sources":[]},"""
        indexed(alice, "3m1")
        indexed(alice, "3m2")
        indexed(alice, "3a1", extra = members)
        ride(alice, "3a1")
        assertEquals(listOf(alice), listed(client.board(bob)))
        indexed(alice, "3m2", recorded = """{"at":"${windowStart - 1.hours}"}""")
        assertEquals(emptyList(), listed(client.board(bob)), "though the combined ride doesn't say so")
        assertEquals(true, client.board(alice).viewer?.movedFinish)
        indexed(alice, "3m2")
        assertEquals(listOf(alice), listed(client.board(bob)))
        indexed(alice, "3a1", recorded = "{}", extra = members)
        ride(alice, "3a1")
        assertEquals(emptyList(), listed(client.board(bob)), "or when only it does")
    }
}
