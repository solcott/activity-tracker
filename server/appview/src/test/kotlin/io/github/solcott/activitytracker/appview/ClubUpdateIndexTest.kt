package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.ClubEvents
import io.github.solcott.activitytracker.appview.db.ClubRsvps
import io.github.solcott.activitytracker.appview.db.InboxEventUpdates
import io.github.solcott.activitytracker.appview.index.deleteClubEvent
import io.github.solcott.activitytracker.appview.index.deleteClubEventDetails
import io.github.solcott.activitytracker.appview.index.deleteClubRecord
import io.github.solcott.activitytracker.appview.index.deleteClubRowsOf
import io.github.solcott.activitytracker.appview.index.deleteClubRsvp
import io.github.solcott.activitytracker.appview.index.dropClubSpace
import io.github.solcott.activitytracker.appview.index.fillWaitlists
import io.github.solcott.activitytracker.appview.index.setConfirmation
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetEvent
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import io.ktor.client.statement.bodyAsText
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

/** What members are to be told of the events they plan to go to (clubs/club-updates), as it is written with each change. */
class ClubUpdateIndexTest : ClubEventFixture() {
    private val members = SpaceUri.of(club, Nsid.ATGRP_MEMBERS, "self")
    private val all = listOf(alice, bob, carol, DAVE)

    /** Every row as its member and what they are told, `bob cancelled`, of [rkey]. */
    private fun told(rkey: String = RIDE): Set<String> =
        transaction(db) {
            InboxEventUpdates.selectAll()
                .where { InboxEventUpdates.eventRkey eq rkey }
                .map { "${it[InboxEventUpdates.did].substringAfterLast(':')} ${it[InboxEventUpdates.change]}" }
                .toSet()
        }

    private fun placeOf(member: String) =
        transaction(db) {
            InboxEventUpdates.selectAll().where { InboxEventUpdates.did eq member }.single()[InboxEventUpdates.sortAt]
        }

    /** A ride tomorrow, that bob is going to and dave may be; carol and alice haven't answered, or say no. */
    private fun ride() {
        riders(more = listOf(carol))
        event(RIDE, hoursIn = 24)
        rsvp(bob, RIDE)
        rsvp(DAVE, RIDE, CalendarRsvpStatus.INTERESTED)
        rsvp(alice, RIDE, CalendarRsvpStatus.NOT_GOING)
    }

    /** A ride tomorrow with room for [cap]: alice, bob, carol and dave said Going in that order. */
    private fun full(cap: Int = 2) {
        riders(more = listOf(carol))
        event(RIDE, hoursIn = 24)
        details(RIDE, cap = cap)
        all.forEachIndexed { i, member -> rsvp(member, RIDE, at = now + i) }
        assertWaiting(*all.drop(cap).toTypedArray())
        assertEquals(emptySet(), told(), "nobody is told that they wait")
    }

    /** Who waits is [expected], in the rows and on the event's page alike. */
    private fun assertWaiting(vararg expected: String) {
        val held =
            transaction(db) {
                ClubRsvps.select(ClubRsvps.authorDid).where { ClubRsvps.waiting eq true }.map { it[ClubRsvps.authorDid] }.toSet()
            }
        assertEquals(expected.toSet(), held)
        testApplication {
            application { appView(config, db, verifier, clock = clock) }
            val shown = all.filter { member ->
                val response = client.query(Nsid.CLUB_GET_EVENT, "uri=${eventUri(RIDE).encodeURLParameter()}", member)
                // A member who left isn't shown the event of a club that isn't Public, and waits for nothing.
                response.status.value == 200 &&
                    decode(response.bodyAsText(), GetEvent.Output.serializer()).event.viewer?.waitlistPlace != null
            }
            assertEquals(expected.toSet(), shown.toSet(), "as the event's page has it")
        }
    }

    @Test
    fun thoseGoingAndMaybeAreToldThatAnEventIsCancelled() {
        ride()
        event(RIDE, hoursIn = 24, status = CalendarEventStatus.CANCELLED)
        assertEquals(setOf("bob cancelled", "dave cancelled"), told())
    }

    @Test
    fun thoseGoingAndMaybeAreToldOfANewTime() {
        ride()
        event(RIDE, hoursIn = 25)
        assertEquals(setOf("bob time", "dave time"), told())
        val first = placeOf(bob)
        event(RIDE, hoursIn = 26, status = CalendarEventStatus.RESCHEDULED, at = now + 1_000)
        event(RIDE, hoursIn = 27, status = CalendarEventStatus.RESCHEDULED, at = now + 2_000)
        assertEquals(setOf("bob time", "dave time"), told())
        assertEquals(first + 2_000, placeOf(bob), "a second move takes a new place, whatever the status says")
        event(RIDE, hoursIn = 27, lasting = 3, at = now + 3_000)
        assertEquals(first + 3_000, placeOf(bob), "so does another end")
    }

    @Test
    fun anEventHasOneRowForItsLastChange() {
        ride()
        event(RIDE, hoursIn = 25)
        event(RIDE, hoursIn = 25, status = CalendarEventStatus.CANCELLED, at = now + 1_000)
        assertEquals(setOf("bob cancelled", "dave cancelled"), told())
        assertEquals(now + 1_000, placeOf(bob))
        event(RIDE, hoursIn = 26, status = CalendarEventStatus.CANCELLED, at = now + 2_000)
        assertEquals(now + 1_000, placeOf(bob), "a cancelled event that moves tells nobody again")
    }

    @Test
    fun nothingElseTellsAnyone() {
        ride()
        event(RIDE, hoursIn = 24, name = "Dawn patrol", description = "Bring lights")
        event(RIDE, hoursIn = 24, name = "Dawn patrol", description = "Bring lights")
        event(RIDE, hoursIn = 24, status = CalendarEventStatus.RESCHEDULED)
        assertEquals(emptySet(), told(), "another edit, a replay, a status alone")

        event(RIDE, hoursIn = 30, name = "")
        event(RIDE, hoursIn = 30)
        assertEquals(emptySet(), told(), "an event back after a broken version")

        transaction(db) { deleteClubEvent(club, RIDE) }
        event(RIDE, hoursIn = 40)
        rsvp(bob, RIDE)
        assertEquals(emptySet(), told(), "an event dropped and read again")

        event("3new", hoursIn = 24, status = CalendarEventStatus.CANCELLED)
        assertEquals(emptySet(), told("3new"), "a first index")
    }

    @Test
    fun anEventThatIsOverTellsNobody() {
        riders()
        event(RIDE, hoursIn = -10)
        rsvp(bob, RIDE)
        event(RIDE, hoursIn = -10, status = CalendarEventStatus.CANCELLED)
        event(RIDE, hoursIn = -11)
        event(RIDE, hoursIn = 24)
        assertEquals(emptySet(), told(), "not even when it is put ahead again")
    }

    @Test
    fun aPlaceThatOpensIsToldToWhoeverWaited() {
        full()
        rsvp(bob, RIDE, CalendarRsvpStatus.NOT_GOING)
        assertWaiting(DAVE)
        assertEquals(setOf("carol offWaitlist"), told())

        transaction(db) { deleteClubRsvp(club, Did(alice), RIDE, indexer.segmentJobs, now) }
        assertWaiting()
        assertEquals(setOf("carol offWaitlist", "dave offWaitlist"), told())
    }

    @Test
    fun aMembersOwnChangeTellsThemNothing() {
        full()
        rsvp(carol, RIDE, CalendarRsvpStatus.NOT_GOING)
        assertWaiting(DAVE)
        rsvp(DAVE, RIDE, CalendarRsvpStatus.INTERESTED)
        assertWaiting()
        assertEquals(emptySet(), told())
        // Going again keeps the place first asked for, after alice and bob.
        rsvp(carol, RIDE)
        assertWaiting(carol)
        assertEquals(emptySet(), told())
    }

    @Test
    fun aRaisedRemovedOrDeletedCapTellsAllWhoWaited() {
        full(cap = 1)
        details(RIDE, cap = 2)
        assertWaiting(carol, DAVE)
        assertEquals(setOf("bob offWaitlist"), told())
        details(RIDE, cap = 1)
        assertWaiting(bob, carol, DAVE)
        details(RIDE, cap = null)
        assertWaiting()
        assertEquals(setOf("bob offWaitlist", "carol offWaitlist", "dave offWaitlist"), told())
    }

    @Test
    fun deletedDetailsTellAllWhoWaited() {
        full()
        transaction(db) { deleteClubEventDetails(club, RIDE, indexer.segmentJobs, now) }
        assertWaiting()
        assertEquals(setOf("carol offWaitlist", "dave offWaitlist"), told())
    }

    @Test
    fun aMemberWhoGoesLeavesTheirPlace() {
        full()
        transaction(db) { setConfirmation(club, Did(alice), "3m2", present = false, now = now) }
        assertWaiting(DAVE)
        assertEquals(setOf("carol offWaitlist"), told(), "left")
        transaction(db) { deleteClubRecord(members, Nsid.ATGRP_MEMBERSHIP, bob, now) }
        assertWaiting()
        assertEquals(setOf("carol offWaitlist", "dave offWaitlist"), told(), "removed")
        transaction(db) { setConfirmation(club, Did(alice), "3m3", present = true, now = now) }
        assertWaiting(DAVE)
    }

    @Test
    fun aBannedMemberLeavesTheirPlaceAndTakesItBack() {
        full()
        assertEquals(true, clubLabel(members, "3ban", alice, "banned"))
        assertWaiting(DAVE)
        assertEquals(setOf("carol offWaitlist"), told())
        transaction(db) { deleteClubRecord(members, Nsid.LABEL_RECORD, "3ban", now) }
        assertWaiting(carol, DAVE)
    }

    @Test
    fun aBanRewrittenToNameAnotherLetsTheFirstBackIn() {
        full()
        clubLabel(members, "3ban", alice, "banned")
        assertWaiting(DAVE)
        clubLabel(members, "3ban", "did:plc:someoneelse", "banned")
        assertWaiting(carol, DAVE)
    }

    @Test
    fun aDeletedAccountLeavesItsPlaceAndItsRows() {
        full()
        transaction(db) { deleteClubRowsOf(Did(alice), now) }
        assertWaiting(DAVE)
        assertEquals(setOf("carol offWaitlist"), told())
        transaction(db) { deleteClubRowsOf(Did(carol), now) }
        assertEquals(setOf("dave offWaitlist"), told())
        transaction(db) { deleteClubRowsOf(club, now) }
        assertEquals(emptySet(), told(), "the club's own account")
    }

    @Test
    fun aPlaceAtACancelledEventIsNotNewsAndLeavesTheCancellation() {
        full()
        event(RIDE, hoursIn = 24, status = CalendarEventStatus.CANCELLED)
        val cancelled = all.map { "${it.substringAfterLast(':')} cancelled" }.toSet()
        assertEquals(cancelled, told(), "those who wait are told too")
        rsvp(alice, RIDE, CalendarRsvpStatus.NOT_GOING)
        assertWaiting(DAVE)
        assertEquals(cancelled, told())
    }

    @Test
    fun rowsGoWithTheEventItsSpaceAndTheMembership() {
        ride()
        fun cancelled() = event(RIDE, hoursIn = 24, status = CalendarEventStatus.CANCELLED).also { check(told().size == 2) }
        cancelled()
        transaction(db) { setConfirmation(club, Did(bob), "3m2", present = false, now = now) }
        assertEquals(setOf("dave cancelled"), told())
        transaction(db) { dropClubSpace(members, now) }
        assertEquals(emptySet(), told(), "nobody is a member any more")
    }

    @Test
    fun rowsGoWithADeletedEventAndADroppedSpace() {
        ride()
        event(RIDE, hoursIn = 25)
        transaction(db) { deleteClubEvent(club, RIDE) }
        assertEquals(emptySet(), told())
        event(RIDE, hoursIn = 24)
        rsvp(bob, RIDE)
        event(RIDE, hoursIn = 25)
        assertEquals(setOf("bob time"), told())
        transaction(db) { dropClubSpace(events, now) }
        assertEquals(emptySet(), told())
    }

    @Test
    fun aMembersSpaceDroppedAndReadAgainTellsNobody() {
        full()
        transaction(db) { dropClubSpace(members, now) }
        assertEquals(emptySet(), told(), "the places the others left are not news")
        riders(more = listOf(carol))
        assertWaiting(carol, DAVE)
        assertEquals(emptySet(), told())
    }

    @Test
    fun startingFillsInWhoWaitsAndTellsNobody() {
        full()
        event("3over", hoursIn = -10)
        details("3over", cap = 1)
        event("3open", hoursIn = 24)
        transaction(db) { ClubRsvps.update { it[waiting] = false } }
        assertEquals(1, runBlocking { fillWaitlists(db, clock) }, "only events ahead with a cap")
        assertWaiting(carol, DAVE)
        // The other way round too: a ban that ran out, or a row left as it was.
        transaction(db) {
            ClubEvents.update({ ClubEvents.rkey eq RIDE }) { it[cap] = 4 }
        }
        runBlocking { fillWaitlists(db, clock) }
        assertWaiting()
        assertEquals(emptySet(), told())
    }

    private companion object {
        const val RIDE = "3ride"
    }
}
