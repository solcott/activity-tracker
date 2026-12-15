package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.XrpcError
import io.github.solcott.activitytracker.appview.api.courseGrantViewsOf
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.CourseBoardHolds
import io.github.solcott.activitytracker.appview.db.CourseGrantRequests
import io.github.solcott.activitytracker.appview.db.CourseGrants
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.deleteClubEvent
import io.github.solcott.activitytracker.appview.index.dropClubEvents
import io.github.solcott.activitytracker.appview.index.storeClubHandle
import io.github.solcott.activitytracker.appview.index.upsertClubEvent
import io.github.solcott.activitytracker.appview.index.upsertClubEventDetails
import io.github.solcott.activitytracker.appview.index.upsertClubRecord
import io.github.solcott.activitytracker.appview.segments.CourseGrantDecisions
import io.github.solcott.activitytracker.appview.segments.CourseGrantState
import io.github.solcott.activitytracker.appview.segments.StewardshipDecision
import io.github.solcott.activitytracker.appview.segments.pruneCourseGrants
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.GetClubTrails
import io.github.solcott.activitytracker.lexicon.app.GetCourseCrossings
import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/**
 * Race course grants (segments/trail-updates, clubs/race-events, clubs/organization-accounts, admin/segment-tools): a race's request, the
 * operator's decisions, when a grant counts, scheduled updates, and the race organizer's word between the land manager's and the steward's.
 *
 * The clock reads Fri Nov 20, 12:00 UTC. Wasatch Trail Series (a race organizer club, its own domain wasatchtrails.org; bob owns it, carol
 * is a member) holds Corner Canyon Classic on Sat Nov 21, 14:00 to 21:00 UTC, over [seg] and [other]. Draper Trail Alliance stewards [seg];
 * Salt Lake County is its land manager.
 */
class CourseGrantsTest : StewardTestBase() {
    private val wasatch = "did:plc:wasatch"
    private val county = "did:plc:slco"
    private val dave = "did:plc:dave"
    private val grants = CourseGrantDecisions(db, domains, clock)
    private val classic = "at://$wasatch/${Nsid.CALENDAR_EVENT}/3race"
    private val start = Instant.parse("2026-11-21T14:00:00Z")
    private val end = Instant.parse("2026-11-21T21:00:00Z")

    private fun series(handle: String = "wasatchtrails.org", kind: String = ClubKind.RACE_ORGANIZER, org: String? = null) =
        organization(
            wasatch,
            "Wasatch Trail Series",
            handle = handle,
            members = mapOf(bob to listOf(ClubRole.OWNER), carol to listOf(ClubRole.MEMBER)),
            kind = kind,
            org = org,
        )

    /** The race's event and details: [course] over [from] to [until], asking for a grant with [contact] unless it is null. */
    @Suppress("LongParameterList") // Each field a test varies.
    private fun race(
        rkey: String = "3race",
        name: String = "Corner Canyon Classic",
        course: List<String> = listOf(seg, other),
        from: Instant = start,
        until: Instant = end,
        contact: String? = "races@wasatchtrails.org",
        about: String = "Draper City permit 2026-114",
        status: String? = null,
        withRace: Boolean = true,
        club: String = wasatch,
    ) = runBlocking {
        db.tx {
            val statusJson = status?.let { ""","status":"$it"""" }.orEmpty()
            upsertClubEvent(
                Did(club),
                rkey,
                "bafy$rkey",
                json(
                    """{"${'$'}type":"${Nsid.CALENDAR_EVENT}","name":"$name","createdAt":"2026-11-01T07:00:00Z",""" +
                        """"startsAt":"$from","endsAt":"${from + 2.hours}"$statusJson}""",
                ),
                idx.segmentJobs,
                now(),
            )
            val grant = contact?.let { ""","courseGrant":{"contact":"$it","about":"$about"}""" }.orEmpty()
            val courseJson = course.joinToString { """{"uri":"$it","cid":"bafyc"}""" }
            val raceJson = if (withRace) ""","race":{"course":[$courseJson],"windowStart":"$from","windowEnd":"$until"$grant}""" else ""
            upsertClubEventDetails(
                Did(club),
                rkey,
                json(
                    """{"${'$'}type":"${Nsid.CLUB_EVENT_DETAILS}","kind":"workout","sportGroup":"ride","timeZone":"America/Denver",""" +
                        """"createdAt":"2026-11-01T07:00:00Z"$raceJson}""",
                ),
                idx.segmentJobs,
                now(),
            )
        }
    }

    private fun grant(event: String = classic) = runBlocking { grants.entry(event) }

    private fun seen(event: String = classic) = grant(event)?.seen

    private fun approveRace(event: String = classic) = runBlocking {
        assertEquals(StewardshipDecision.Done, grants.approve(event, operator, seen(event)))
    }

    /** [club]'s trail update [rkey], posted now, with a schedule from [startsAt] to [endsAt] when given. */
    @Suppress("LongParameterList") // Each field a test varies.
    private fun post(
        rkey: String,
        club: String = wasatch,
        subjects: List<String> = listOf(seg),
        status: String? = OfficialTrailState.CLOSED,
        notice: String? = null,
        startsAt: Instant? = null,
        endsAt: Instant? = null,
        reopensAt: Instant? = null,
        expires: Duration = 30.days,
    ) = runBlocking {
        val fields =
            listOfNotNull(
                status?.let { """"status":"$it"""" },
                notice?.let { """"notice":"$it"""" },
                startsAt?.let { """"startsAt":"$it"""" },
                endsAt?.let { """"endsAt":"$it"""" },
                reopensAt?.let { """"reopensAt":"$it"""" },
                """"subjects":[${subjects.joinToString { "\"$it\"" }}]""",
                """"expiresAt":"${clock.now + expires}"""",
                """"createdAt":"${clock.now}"""",
            )
        db.tx {
            upsertClubRecord(
                clubSpace(club, Nsid.SPACE_CLUB_TRAILS),
                Nsid.CLUB_TRAIL_UPDATE,
                rkey,
                json("""{"${'$'}type":"${Nsid.CLUB_TRAIL_UPDATE}",${fields.joinToString(",")}}"""),
                now(),
            )
        }
    }

    /** Salt Lake County, a land manager over [seg]. */
    private fun county() {
        organization(county, "Salt Lake County", handle = "slco.org", kind = "landManager")
        apply(club = county, extra = ""","role":"landManager"""")
        approve(county)
    }

    private fun at(instant: Instant) = run { clock.now = instant }

    private fun holds() = runBlocking {
        db.tx { CourseBoardHolds.selectAll().map { it[CourseBoardHolds.segmentUri] to it[CourseBoardHolds.eventUri] }.toSet() }
    }

    private fun membersOnly(club: String = wasatch) = runBlocking {
        db.tx {
            upsertClubRecord(
                clubSpace(club, Nsid.ATGRP_META),
                POLICY,
                "self",
                json("""{"${'$'}type":"$POLICY","policy":{"${'$'}type":"org.atgrp.policy","grants":[],"publicRead":false}}"""),
                now(),
            )
        }
    }

    private fun stateFor(event: String = classic) = runBlocking { db.tx { courseGrantViewsOf(listOf(event))[event] } }

    @Test
    fun aRaceAsksAndAChangedCourseOrWindowAsksAgainWhileTheTextKeepsTheDecision() {
        series()
        race()
        assertEquals(CourseGrantState.WAITING, grant()?.state, "Asking")
        assertEquals("races@wasatchtrails.org", grant()?.contact)
        assertEquals(end + 6.hours, stateFor()?.windowEnd, "covers the window and 6 hours after")
        assertNull(stateFor()?.changed)
        approveRace()
        assertEquals(CourseGrantState.APPROVED, grant()?.state)

        race(about = "Draper City permit 2026-114, amended")
        assertEquals(CourseGrantState.APPROVED, grant()?.state, "a change to the text keeps the decision")
        assertEquals("Draper City permit 2026-114, amended", grant()?.about)

        race(from = start + 1.hours)
        assertEquals(CourseGrantState.WAITING, grant()?.state, "Window moved")
        assertEquals(true, stateFor()?.changed, "Changed · waiting")
        assertEquals(emptySet(), holds(), "its closures and marks wait for an operator")
        approveRace()
        race(from = start + 1.hours, course = listOf(seg))
        assertEquals(CourseGrantState.WAITING, grant()?.state, "a changed course asks again")
    }

    @Test
    fun aLongChallengeIsCoveredForItsWholeWindow() {
        series()
        race(from = start, until = start + 21.days)
        approveRace()
        at(start + 20.days)
        post("3kcl")
        assertEquals(OfficialTrailState.CLOSED, segmentView().raceOrganizer?.status?.state)
        at(start + 21.days + 5.hours)
        assertNotNull(segmentView().raceOrganizer, "6 hours after the window, it still counts")
        at(start + 21.days + 6.hours)
        assertNull(segmentView().raceOrganizer)
    }

    @Test
    fun removingTheRequestTheRaceOrTheEventOrDroppingTheSpaceWithdrawsIt() {
        series()
        fun gone(context: String) = runBlocking {
            db.tx {
                assertTrue(CourseGrants.selectAll().empty(), context)
                assertTrue(CourseGrantRequests.selectAll().empty(), context)
            }
        }
        race()
        approveRace()
        assertEquals(setOf(seg to classic, other to classic), holds())
        race(contact = null)
        gone("the request removed")
        assertEquals(emptySet(), holds())
        race()
        race(withRace = false)
        gone("the race removed")
        race()
        runBlocking { db.tx { deleteClubEvent(Did(wasatch), "3race") } }
        gone("the event deleted")
        race()
        approveRace()
        runBlocking { db.tx { dropClubEvents(clubSpace(wasatch, Nsid.SPACE_CLUB_EVENTS)) } }
        gone("the events space dropped")
        assertEquals(emptySet(), holds())
    }

    @Test
    fun operatorsDecideAndAreRefusedOnANewerRequestOrAnEndedWindow(): Unit = runBlocking {
        series()
        race()
        val first = seen()
        later(1.minutes)
        race(about = "Now with the county's letter")
        val refused = grants.approve(classic, operator, first)
        assertEquals("changed", (refused as StewardshipDecision.Refused).reason, "Changed meanwhile")
        assertEquals(StewardshipDecision.Done, grants.reject(classic, operator, seen()))
        assertEquals(CourseGrantState.REJECTED, grant()?.state)
        assertEquals("state", (grants.revoke(classic, operator, seen()) as StewardshipDecision.Refused).reason)

        race(from = start + 1.hours)
        approveRace()
        assertEquals(operator, grant()?.decidedBy, "the audit trail names the operator")
        at(start + 2.hours)
        post("3kcl")
        assertNotNull(segmentView().raceOrganizer)
        assertEquals(StewardshipDecision.Done, grants.revoke(classic, operator, seen()), "Revoking")
        assertNull(segmentView().raceOrganizer, "its closures stop applying")
        assertEquals(emptySet(), holds(), "and its efforts are unmarked")

        race(rkey = "3old", from = start - 3.days, until = start - 3.days + 2.hours)
        val ended = grants.approve("at://$wasatch/${Nsid.CALENDAR_EVENT}/3old", operator, null)
        assertEquals("ended", (ended as StewardshipDecision.Refused).reason)
        race(rkey = "3old", from = start - 3.days, until = start - 3.days + 2.hours, contact = "new@wasatchtrails.org")
        assertEquals(CourseGrantState.WAITING, grant("at://$wasatch/${Nsid.CALENDAR_EVENT}/3old")?.state)

        // A rejected or revoked grant is pruned 30 days after its window; an approved one stays while its race does.
        race(rkey = "3next", from = start + 1.days, until = end + 1.days)
        approveRace("at://$wasatch/${Nsid.CALENDAR_EVENT}/3next")
        assertEquals(0, pruneCourseGrants(db, (end + 29.days).toEpochMilliseconds()))
        assertEquals(1, pruneCourseGrants(db, (end + 32.days).toEpochMilliseconds()), "the revoked classic")
        assertNull(grant())
        assertNotNull(grant("at://$wasatch/${Nsid.CALENDAR_EVENT}/3next"))
    }

    @Test
    fun courseGrantsNeedAVerifiedRaceOrganizerAndADomainThatStopsVerifyingEndsIt(): Unit = runBlocking {
        series(handle = "wasatch.clubs.test")
        race()
        val refused = grants.approve(classic, operator, seen())
        assertEquals("not-verified", (refused as StewardshipDecision.Refused).reason)
        assertEquals(false, grant()?.verified)
        db.tx { storeClubHandle(Did(wasatch), "wasatchtrails.org", now() + 1.days.inWholeMilliseconds) }
        approveRace()
        at(start + 1.hours)
        post("3kcl")
        assertEquals(OfficialTrailState.CLOSED, segmentView().raceOrganizer?.status?.state)
        db.tx { storeClubHandle(Did(wasatch), "wasatch.clubs.test", now() + 1.days.inWholeMilliseconds) }
        assertNull(segmentView().raceOrganizer, "Domain stops verifying")
        assertEquals(setOf(seg to classic, other to classic), holds(), "a lapse doesn't unmark a race's efforts")
    }

    @Test
    fun anUnlinkedRaceOrganizersGrantsCountAsNoneAtOnce(): Unit = runBlocking {
        val account = "did:plc:wasatchorg"
        series(kind = "organization", org = account)
        commitAs(
            account,
            Nsid.ACTOR_ORGANIZATION,
            "self",
            """{"${'$'}type":"${Nsid.ACTOR_ORGANIZATION}","kind":"${OrganizationKind.RACE_ORGANIZER}","club":"$wasatch",""" +
                """"createdAt":"2026-10-01T00:00:00Z"}""",
        )
        db.tx { Actors.update({ Actors.did eq account }) { it[handle] = "wasatchtrails.org" } }
        race()
        assertEquals(account, grant()?.org, "the grant is the account's, exercised by its club")
        approveRace()
        at(start + 1.hours)
        post("3kcl")
        assertEquals(OfficialTrailState.CLOSED, segmentView().raceOrganizer?.status?.state)
        commitAs(account, Nsid.ACTOR_ORGANIZATION, "self", null)
        assertNull(segmentView().raceOrganizer, "Unlinked race organizer")
        assertEquals(emptySet(), holds(), "its club is no race organizer any more, so it holds no race")
    }

    @Test
    fun aScheduledStatusAppliesOnlyBetweenItsStartAndEndAndLeadsWhileInEffect() {
        apply()
        approve()
        val sat7 = start
        val sat2 = end
        post("3ks1", club = draper, notice = "Closed Saturday for the race", startsAt = sat7, endsAt = sat2)
        segmentView().stewardship.let {
            assertEquals("Closed Saturday for the race", it?.notice?.text, "Scheduled closure: the notice shows from Wednesday")
            assertEquals(OfficialTrailState.CLOSED, it?.status?.state, "the scheduled status is served ahead of it")
            assertEquals(sat7, it?.status?.startsAt)
            assertEquals(sat2, it?.status?.endsAt)
            assertEquals(sat2, it?.status?.reopensAt, "with an end, the reopening is the end")
        }
        later(6.hours)
        post("3ks2", club = draper, status = OfficialTrailState.OPEN)
        assertEquals(OfficialTrailState.OPEN, segmentView().stewardship?.status?.state, "Open posted before the race reads open")
        at(sat7 + 1.hours)
        assertEquals(OfficialTrailState.CLOSED, segmentView().stewardship?.status?.state, "closed while in effect, leading the Open")
        at(sat2 + 1.minutes)
        assertEquals(OfficialTrailState.OPEN, segmentView().stewardship?.status?.state, "open after")
        assertNull(segmentView().stewardship?.status?.startsAt)
    }

    @Test
    fun aScheduleThatCantHoldSetsNoStatusAndAnEndPastTheExpiryIsTheExpiry() {
        apply()
        approve()
        post("3kbad", club = draper, notice = "Mixed up", startsAt = end, endsAt = start)
        segmentView().stewardship.let {
            assertNull(it?.status, "End before start")
            assertEquals("Mixed up", it?.notice?.text, "its notice still shows")
        }
        post("3kfar", club = draper, startsAt = clock.now + 100.days, endsAt = clock.now + 101.days)
        assertNull(segmentView().stewardship?.status, "a start over 90 days ahead")
        post("3klong", club = draper, endsAt = clock.now + 60.days, expires = 10.days)
        assertEquals(clock.now + 10.days, segmentView().stewardship?.status?.endsAt, "an end after the expiry reads as the expiry")
    }

    @Test
    fun aClosureWithAStartAndNoEndKeepsItsReopeningDate() {
        apply()
        approve()
        val starts = clock.now + 1.hours
        val reopens = clock.now + 3.days
        post("3kre", club = draper, startsAt = starts, reopensAt = reopens, expires = 10.days)
        segmentView().stewardship?.status.let {
            assertEquals(OfficialTrailState.CLOSED, it?.state, "served ahead of its start")
            assertEquals(starts, it?.startsAt)
            assertNull(it?.endsAt, "no end of its own, so none served, not the expiry")
            assertEquals(reopens, it?.reopensAt, "its own reopening date, not the expiry")
        }
        at(starts + 1.hours)
        assertEquals(reopens, segmentView().stewardship?.status?.reopensAt, "in effect, still reopening as it said")
    }

    @Test
    fun theRaceOrganizerRanksBetweenTheLandManagerAndTheStewardOnItsCourseInItsWindow() {
        county()
        apply()
        approve()
        series()
        race(course = listOf(seg))
        approveRace()
        post("3klm", club = county, status = OfficialTrailState.OPEN)
        post("3kdt", club = draper, status = OfficialTrailState.OPEN)
        post("3kcl", subjects = listOf(seg, other))
        assertNull(segmentView().raceOrganizer, "Before the window: it applies from the window's start only")
        at(start + 1.hours)
        segmentView().let {
            assertEquals(OfficialTrailState.OPEN, it.landManager?.status?.state)
            assertEquals(GrantRole.RACE_ORGANIZER, it.raceOrganizer?.role)
            assertEquals(OfficialTrailState.CLOSED, it.raceOrganizer?.status?.state, "Race organizer between them")
            assertEquals(end + 6.hours, it.raceOrganizer?.status?.endsAt, "within the grant window")
            assertEquals(end, it.raceOrganizer?.race?.windowEnd)
            assertEquals(OfficialTrailState.OPEN, it.stewardship?.status?.state)
        }
        assertNull(segmentView(other).raceOrganizer, "Off the course")

        // Grace: a notice at 6 PM about a downed tree shows until 8 PM, then no longer counts.
        at(end + 4.hours)
        post("3ktree", status = null, notice = "Downed tree at mile 3")
        assertEquals("Downed tree at mile 3", segmentView().raceOrganizer?.notice?.text)
        at(end + 6.hours + 1.minutes)
        assertNull(segmentView().raceOrganizer)
    }

    @Test
    fun theEarlierApprovedGrantIsServedWhenTwoCoverASegment() {
        series()
        race(course = listOf(seg))
        approveRace()
        later(1.hours)
        race(rkey = "3second", name = "Second Race", course = listOf(seg))
        approveRace("at://$wasatch/${Nsid.CALENDAR_EVENT}/3second")
        at(start + 1.hours)
        assertEquals(AtUri(classic), segmentView(viewer = bob).raceOrganizer?.race?.event)
    }

    @Test
    fun aRaceClosureNamesItsRaceOnlyToThoseWhoMaySeeIt() {
        series()
        membersOnly()
        race()
        approveRace()
        at(start + 1.hours)
        post("3kcl")
        segmentView(viewer = bob).raceOrganizer?.race.let {
            assertEquals("Corner Canyon Classic", it?.name)
            assertEquals(AtUri(classic), it?.event)
        }
        segmentView(viewer = dave).raceOrganizer.let {
            assertEquals(OfficialTrailState.CLOSED, it?.status?.state, "Members-only club: the closure is public")
            assertNull(it?.race?.name, "no race name")
            assertNull(it?.race?.event, "no link")
            assertEquals(end, it?.race?.windowEnd)
        }
    }

    @Test
    fun ourTrailsListsAHeldGrantsCourseUnderTheRace(): Unit = runBlocking {
        series()
        race()
        val refused = assertFailsWith<XrpcError> { stewards.clubTrails(Did(bob), GetClubTrails.Params(Did(wasatch))) }
        assertEquals(GetClubTrails.NOT_STEWARD, refused.error, "a waiting grant lists nothing")
        approveRace()
        val trails = stewards.clubTrails(Did(bob), GetClubTrails.Params(Did(wasatch))).trails
        assertEquals(listOf(seg, other), trails.map { it.uri.value }, "even before the window, in course order")
        trails.first().race.let {
            assertEquals("Corner Canyon Classic", it?.name)
            assertEquals(start, it?.windowStart)
            assertEquals(end + 6.hours, it?.grantEnd)
            assertEquals(0, it?.position)
        }
        post("3kcl", startsAt = start, endsAt = end)
        assertEquals(start, stewards.clubTrails(Did(bob), GetClubTrails.Params(Did(wasatch))).trails.first().status?.startsAt)
        at(end + 7.hours)
        assertFailsWith<XrpcError> { stewards.clubTrails(Did(bob), GetClubTrails.Params(Did(wasatch))) }
    }

    @Test
    fun theCourseCrossesItsLandManagersAndStewardsEachWithTheSegmentsItCovers(): Unit = runBlocking {
        county()
        apply(subjects = listOf(seg))
        approve()
        val crossings =
            stewards.courseCrossings(Did(bob), GetCourseCrossings.Params(listOf(AtUri(seg), AtUri(other)))).crossings.map {
                Triple(it.org.did.value, it.role, it.segments.map { s -> s.uri.value })
            }
        assertEquals(listOf(Triple(county, GrantRole.LAND_MANAGER, listOf(seg)), Triple(draper, GrantRole.STEWARD, listOf(seg))), crossings)
        assertFailsWith<io.github.solcott.activitytracker.appview.auth.AuthException> {
            stewards.courseCrossings(null, GetCourseCrossings.Params(listOf(AtUri(seg))))
        }
    }

    @Test
    fun aCancelledRaceHoldsNothing() {
        series()
        race()
        approveRace()
        assertEquals(2, holds().size)
        race(status = CalendarEventStatus.CANCELLED)
        assertEquals(emptySet(), holds())
        race()
        assertEquals(2, holds().size, "uncancelled, the approval stands")
    }
}
