package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.PdsLookup
import io.github.solcott.activitytracker.appview.db.ClubEventWriters
import io.github.solcott.activitytracker.appview.db.ClubEvents
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.ClubRsvps
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.SpaceSync
import io.github.solcott.activitytracker.appview.sync.ClubDiscovery
import io.github.solcott.activitytracker.appview.sync.ClubJoiner
import io.github.solcott.activitytracker.appview.sync.ClubSpaces
import io.github.solcott.activitytracker.appview.sync.SpaceSyncer
import io.github.solcott.activitytracker.atproto.space.SpaceMember
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

/**
 * Club events spaces synced and indexed (clubs/club-events, clubs/club-records, spaces/appview-syncer), against a fake group host: events
 * and their details from the club's own copy, answers and pace groups from members' copies.
 */
class ClubEventSyncTest : SpaceSyncFixture() {
    private val club = Did("did:plc:club")
    private val meta = SpaceUri.of(club, Nsid.ATGRP_META, "self")
    private val members = SpaceUri.of(club, Nsid.ATGRP_MEMBERS, "self")
    private val events = SpaceUri.of(club, Nsid.SPACE_CLUB_EVENTS, "self")
    private val member = SpaceMember(credentials, pds.client)
    private val clubSyncer = SpaceSyncer(db, indexer, member, clock, clubs = ClubSpaces(db, member, indexer, clock))
    private val joiner =
        ClubJoiner(
            pds.client,
            PdsLookup { did -> "http://${did.value.substringAfterLast(':')}pds.test" },
            Did(service),
            key.jwtAlg,
            key::sign,
        )
    private val discovery = ClubDiscovery(db, clubSyncer, indexer, joiner, clock)

    init {
        indexer.clubSightings = discovery
    }

    private fun syncClubs() = runBlocking { clubSyncer.runDue(this) }

    /** A club with alice (owner) and bob (member), both confirmed; carol has no row at all. */
    private fun seedClub() {
        pds.put(meta, Nsid.ATGRP_ABOUT, "self", """{"${'$'}type":"org.atgrp.about","displayName":"Lone Peak Riders"}""")
        pds.put(meta, POLICY, "self", policy(public = true))
        pds.put(members, POLICY, "self", policy(public = false))
        pds.put(members, Nsid.ATGRP_MEMBERSHIP, alice, membership("owner", "member"))
        pds.put(members, Nsid.ATGRP_MEMBERSHIP, bob, membership("member"))
        pds.putWriter(members, Did(alice), Nsid.ATGRP_CONFIRMATION, "self", CONFIRMATION)
        pds.putWriter(members, Did(bob), Nsid.ATGRP_CONFIRMATION, "self", CONFIRMATION)
    }

    private fun membership(vararg roles: String) =
        """{"${'$'}type":"org.atgrp.membership","roles":[${roles.joinToString { "\"$it\"" }}],"createdAt":"2026-10-14T07:00:00Z"}"""

    private fun policy(public: Boolean) =
        """{"${'$'}type":"$POLICY","policy":{"${'$'}type":"org.atgrp.policy","grants":[],"publicRead":$public}}"""

    private fun declare() = commit(club.value, Nsid.ATGRP_DECLARATION, "self", """{"${'$'}type":"org.atgrp.declaration"}""")

    private fun eventUri(rkey: String) = "at://${club.value}/${Nsid.CALENDAR_EVENT}/$rkey"

    private fun event(name: String) =
        """{"${'$'}type":"${Nsid.CALENDAR_EVENT}","name":"$name","startsAt":"2026-10-20T13:00:00Z","endsAt":"2026-10-20T15:00:00Z",""" +
            """"createdAt":"2026-10-14T07:00:00Z"}"""

    private fun details(cap: Int) =
        """{"${'$'}type":"${Nsid.CLUB_EVENT_DETAILS}","kind":"workout","timeZone":"America/Denver","sportGroup":"ride","cap":$cap,""" +
            """"createdAt":"2026-10-14T07:00:00Z"}"""

    private fun rsvp(rkey: String, status: String = "going") =
        """{"${'$'}type":"${Nsid.CALENDAR_RSVP}","subject":{"uri":"${eventUri(rkey)}",""" +
            """"cid":"bafyreihwzzyxpay7qndclffr6usq5te3of4fra7yucklue2b5ckxhq7aeq"},"status":"${Nsid.CALENDAR_RSVP}#$status"}"""

    private fun paceGroup(id: String) =
        """{"${'$'}type":"${Nsid.CLUB_RSVP_DETAILS}","paceGroup":"$id","createdAt":"2026-10-14T07:00:00Z"}"""

    /** Event names by key. */
    private fun indexedEvents(): Map<String, String?> =
        transaction(db) {
            ClubEvents.selectAll().where { ClubEvents.cid.isNotNull() }.associate { it[ClubEvents.rkey] to it[ClubEvents.name] }
        }

    /** Answers: (status, pace group) by author/key. */
    private fun answers(): Map<String, Pair<String?, String?>> =
        transaction(db) {
            ClubRsvps.selectAll().associate {
                "${it[ClubRsvps.authorDid]}/${it[ClubRsvps.eventRkey]}" to (it[ClubRsvps.status] to it[ClubRsvps.paceGroup])
            }
        }

    /** Every club space due now. */
    private fun JdbcTransaction.clubDue() {
        SpaceSync.update({ SpaceSync.authorityDid eq club.value }) { it[SpaceSync.nextAttemptAt] = 0 }
    }

    private fun resync() {
        transaction(db) { clubDue() }
        syncClubs()
    }

    @Test
    fun aClubsEventsSpaceIsSyncedWithItsEventsFromTheClubAndAnswersFromMembers() {
        seedClub()
        pds.put(events, Nsid.CALENDAR_EVENT, "3e1", event("Dawn patrol"))
        pds.put(events, Nsid.CLUB_EVENT_DETAILS, "3e1", details(cap = 8))
        pds.putWriter(events, Did(bob), Nsid.CALENDAR_RSVP, "3e1", rsvp("3e1"))
        pds.putWriter(events, Did(bob), Nsid.CLUB_RSVP_DETAILS, "3e1", paceGroup("a"))
        // An event in a member's copy isn't the club's, and carol has no row in the club's members.
        pds.putWriter(events, Did(alice), Nsid.CALENDAR_EVENT, "3e2", event("Alice's own"))
        pds.putWriter(events, Did(carol), Nsid.CALENDAR_RSVP, "3e1", rsvp("3e1"))
        // Another calendar app's collection in the same space, in the club's copy and a member's: ignored, the sync still succeeds.
        pds.put(events, OTHER_APP, "3o1", """{"${'$'}type":"$OTHER_APP","note":"from another app"}""")
        pds.putWriter(events, Did(bob), OTHER_APP, "3o2", """{"${'$'}type":"$OTHER_APP","note":"from another app"}""")
        declare()
        syncClubs()
        assertEquals(0, transaction(db) { SpaceSync.selectAll().where { SpaceSync.space eq events.value }.single()[SpaceSync.failures] })

        assertEquals(mapOf("3e1" to "Dawn patrol"), indexedEvents())
        assertEquals(8, transaction(db) { ClubEvents.selectAll().single()[ClubEvents.cap] })
        assertEquals(mapOf("$bob/3e1" to (CalendarRsvpStatus.GOING to "a")), answers())

        // A changed answer is read once notified; a deleted one goes, its pace group with its own record.
        pds.putWriter(events, Did(bob), Nsid.CALENDAR_RSVP, "3e1", rsvp("3e1", "interested"))
        resync()
        assertEquals(mapOf("$bob/3e1" to (CalendarRsvpStatus.INTERESTED to "a")), answers())
        pds.deleteWriter(events, Did(bob), Nsid.CALENDAR_RSVP, "3e1")
        pds.deleteWriter(events, Did(bob), Nsid.CLUB_RSVP_DETAILS, "3e1")
        resync()
        assertEquals(emptyMap(), answers())

        // Replayed from the start, the same rows.
        pds.putWriter(events, Did(bob), Nsid.CALENDAR_RSVP, "3e1", rsvp("3e1"))
        resync()
        transaction(db) {
            ClubEventWriters.deleteAll()
            Clubs.update({ Clubs.did eq club.value }) { it[eventsWritersCursor] = null }
        }
        resync()
        assertEquals(mapOf("$bob/3e1" to (CalendarRsvpStatus.GOING to null)), answers())

        // The club deletes the event: its answers go with it.
        pds.delete(events, Nsid.CALENDAR_EVENT, "3e1")
        resync()
        assertEquals(emptyMap(), indexedEvents())
        assertEquals(emptyMap(), answers())
    }

    @Test
    fun anAnswerReadBeforeTheMembersSpaceSyncedIsKept() {
        seedClub()
        pds.put(events, Nsid.CALENDAR_EVENT, "3e1", event("Dawn patrol"))
        pds.putWriter(events, Did(bob), Nsid.CALENDAR_RSVP, "3e1", rsvp("3e1"))
        declare()
        // The events space syncs first: bob's membership isn't indexed yet, and his copy's revision is recorded all the same.
        transaction(db) { SpaceSync.update({ SpaceSync.space eq members.value }) { it[SpaceSync.nextAttemptAt] = Long.MAX_VALUE } }
        syncClubs()
        assertEquals(mapOf("$bob/3e1" to (CalendarRsvpStatus.GOING to null)), answers(), "his confirmation is read before his answers")
    }

    @Test
    fun aRefusedEventsSpaceBacksOffAndIsDroppedAfterADay() {
        seedClub()
        pds.put(events, Nsid.CALENDAR_EVENT, "3e1", event("Dawn patrol"))
        pds.putWriter(events, Did(bob), Nsid.CALENDAR_RSVP, "3e1", rsvp("3e1"))
        declare()
        syncClubs()
        assertEquals(1, answers().size)

        pds.notFound += events
        clock.now += 15.minutes
        resync()
        assertEquals(1, indexedEvents().size, "kept for now")

        clock.now += 25.hours
        resync()
        assertTrue(indexedEvents().isEmpty())
        assertTrue(answers().isEmpty())
        assertTrue(transaction(db) { ClubEventWriters.selectAll().empty() })
        assertEquals(null, syncState(events))
        assertEquals(2, transaction(db) { ClubMembers.selectAll().count() }, "the members space is still read")
    }

    private companion object {
        const val POLICY = "com.atproto.space.policy"
        const val CONFIRMATION = $$"""{"$type":"org.atgrp.confirmation","createdAt":"2026-10-14T07:00:00Z"}"""

        /** A collection another app writes into calendar spaces, which the AppView doesn't index. */
        const val OTHER_APP = "com.example.calendar.note"
    }
}
