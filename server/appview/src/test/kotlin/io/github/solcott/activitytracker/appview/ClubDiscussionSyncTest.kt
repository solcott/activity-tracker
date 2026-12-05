package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.PdsLookup
import io.github.solcott.activitytracker.appview.db.ClubDiscussionWriters
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.ClubPins
import io.github.solcott.activitytracker.appview.db.ClubThreads
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.SpaceSync
import io.github.solcott.activitytracker.appview.index.HandleLookup
import io.github.solcott.activitytracker.appview.sync.ClubDiscovery
import io.github.solcott.activitytracker.appview.sync.ClubJoiner
import io.github.solcott.activitytracker.appview.sync.ClubSpaces
import io.github.solcott.activitytracker.appview.sync.SpaceSyncer
import io.github.solcott.activitytracker.atproto.space.SpaceMember
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

/**
 * Club discussion spaces synced and indexed (clubs/club-discussions, clubs/club-records, spaces/appview-syncer), against a fake group host:
 * threads, comments and likes from members' copies, pins from the club's own.
 */
class ClubDiscussionSyncTest : SpaceSyncFixture() {
    private val club = Did("did:plc:club")
    private val meta = SpaceUri.of(club, Nsid.ATGRP_META, "self")
    private val members = SpaceUri.of(club, Nsid.ATGRP_MEMBERS, "self")
    private val discussion = SpaceUri.of(club, Nsid.SPACE_CLUB_DISCUSSION, "self")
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
    private val discovery = ClubDiscovery(db, clubSyncer, HandleLookup { "lonepeak.clubs.test" }, joiner, clock)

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

    private fun thread(title: String, text: String? = "Meet at the trailhead") =
        """{"${'$'}type":"${Nsid.CLUB_THREAD}","title":"$title",""" +
            text.let { if (it == null) "" else """"text":"$it",""" } +
            """"createdAt":"2026-10-14T07:00:00Z"}"""

    private fun threadUri(author: String, rkey: String) = "at://$author/${Nsid.CLUB_THREAD}/$rkey"

    private fun discussionComment(threadAuthor: String, threadRkey: String) =
        """{"${'$'}type":"${Nsid.FEED_COMMENT}","subject":{"uri":"${threadUri(threadAuthor, threadRkey)}",""" +
            """"cid":"bafyreihwzzyxpay7qndclffr6usq5te3of4fra7yucklue2b5ckxhq7aeq"},"text":"I'm in","createdAt":"2026-10-14T08:00:00Z"}"""

    private fun discussionLike(subject: String) =
        """{"${'$'}type":"${Nsid.FEED_LIKE}","subject":{"uri":"$subject",""" +
            """"cid":"bafyreihwzzyxpay7qndclffr6usq5te3of4fra7yucklue2b5ckxhq7aeq"},"createdAt":"2026-10-14T08:00:00Z"}"""

    private fun pin(subject: String, kind: String) =
        """{"${'$'}type":"${Nsid.CLUB_PIN}","subject":{"uri":"$subject",""" +
            """"cid":"bafyreihwzzyxpay7qndclffr6usq5te3of4fra7yucklue2b5ckxhq7aeq"},"kind":"$kind","createdAt":"2026-10-14T09:00:00Z"}"""

    /** Thread titles by URI. */
    private fun threads(): Map<String, String> =
        transaction(db) { ClubThreads.selectAll().associate { it[ClubThreads.uri] to it[ClubThreads.title] } }

    /** Pins: (subject, kind) by URI. */
    private fun pins(): Map<String, Pair<String, String>> =
        transaction(db) { ClubPins.selectAll().associate { it[ClubPins.uri] to (it[ClubPins.subjectUri] to it[ClubPins.kind]) } }

    /** Every club space due now. */
    private fun JdbcTransaction.clubDue() {
        SpaceSync.update({ SpaceSync.authorityDid eq club.value }) { it[SpaceSync.nextAttemptAt] = 0 }
    }

    private fun resync() {
        transaction(db) { clubDue() }
        syncClubs()
    }

    @Test
    fun aClubsDiscussionSpaceIsSyncedWithItsMembersThreadsCommentsAndLikes() {
        seedClub()
        pds.putWriter(discussion, Did(alice), Nsid.CLUB_THREAD, "3t1", thread("Saturday dawn patrol?"))
        pds.putWriter(discussion, Did(bob), Nsid.FEED_COMMENT, "3c1", discussionComment(alice, "3t1"))
        pds.putWriter(discussion, Did(bob), Nsid.FEED_LIKE, "3l1", discussionLike(threadUri(alice, "3t1")))
        declare()
        syncClubs()

        assertEquals(4, transaction(db) { SpaceSync.selectAll().where { SpaceSync.authorityDid eq club.value }.count() })
        assertEquals(mapOf(threadUri(alice, "3t1") to "Saturday dawn patrol?"), threads())
        assertEquals(mapOf("3c1" to (discussion.value to "public")), comments(), "the space is its origin, with no audience")
        assertEquals(mapOf("3l1" to (bob to discussion.value)), likes())

        // A later write by a member is read once notified, and only that writer's copy is read again.
        pds.putWriter(discussion, Did(bob), Nsid.CLUB_THREAD, "3t2", thread("Kit order"))
        resync()
        assertEquals(setOf("Saturday dawn patrol?", "Kit order"), threads().values.toSet())
    }

    @Test
    fun notifyClubAddsTheDiscussionSpaceAtOnce() {
        pds.joinAnswers[club] = null
        seedClub()
        assertTrue(runBlocking { discovery.notified(club, Did(alice)) })
        syncClubs()
        // An AppView from before discussions: the club is known, but its discussion space isn't synced.
        transaction(db) { SpaceSync.deleteWhere { space eq discussion.value } }

        // Turning discussions on: the club's notice adds the space now, due at once, without waiting for a reconcile.
        clock.now += 1.minutes
        assertTrue(runBlocking { discovery.notified(club, club) })
        val row = transaction(db) { SpaceSync.selectAll().where { SpaceSync.space eq discussion.value }.single() }
        assertTrue(row[SpaceSync.nextAttemptAt] <= clock.now.toEpochMilliseconds())
        pds.putWriter(discussion, Did(bob), Nsid.CLUB_THREAD, "3t1", thread("First"))
        syncClubs()
        assertEquals(listOf("First"), threads().values.toList())
    }

    @Test
    fun threadsAreIndexedOnlyFromMembersCopiesOfTheDiscussionSpace() {
        seedClub()
        // In a repo, in the members space, and in the club's own copy: none is a thread.
        commit(alice, Nsid.CLUB_THREAD, "3r1", thread("From my repo"))
        pds.putWriter(members, Did(alice), Nsid.CLUB_THREAD, "3m1", thread("In members"))
        pds.put(discussion, Nsid.CLUB_THREAD, "3o1", thread("By the club"))
        // Bounds: blank, overlong title and text are dropped; empty or absent text is fine.
        pds.putWriter(discussion, Did(alice), Nsid.CLUB_THREAD, "3b1", thread("   "))
        pds.putWriter(discussion, Did(alice), Nsid.CLUB_THREAD, "3b2", thread("x".repeat(121)))
        pds.putWriter(discussion, Did(alice), Nsid.CLUB_THREAD, "3b3", thread("Long", text = "y".repeat(3001)))
        pds.putWriter(discussion, Did(alice), Nsid.CLUB_THREAD, "3ok1", thread("x".repeat(120), text = ""))
        pds.putWriter(discussion, Did(alice), Nsid.CLUB_THREAD, "3ok2", thread("No text", text = null))
        // Carol has no row in the club's members at all.
        pds.putWriter(discussion, Did(carol), Nsid.CLUB_THREAD, "3n1", thread("Not a member"))
        // Other collections in the space are ignored.
        pds.putWriter(
            discussion,
            Did(bob),
            Nsid.FEED_POST,
            "3p1",
            """{"${'$'}type":"${Nsid.FEED_POST}","text":"hi","createdAt":"2026-10-14T07:00:00Z"}""",
        )
        pds.putWriter(discussion, Did(bob), Nsid.FEED_ACTIVITY, "3a1", activity())
        declare()
        syncClubs()

        assertEquals(setOf(threadUri(alice, "3ok1"), threadUri(alice, "3ok2")), threads().keys)
        assertTrue(activities().isEmpty())

        // An edit that breaks a limit deletes the thread.
        pds.putWriter(discussion, Did(alice), Nsid.CLUB_THREAD, "3ok2", thread("y".repeat(121)))
        resync()
        assertEquals(setOf(threadUri(alice, "3ok1")), threads().keys)
    }

    @Test
    fun theEleventhThreadOfADayIsDroppedAndReplaysChangeNothing() {
        seedClub()
        declare()
        syncClubs()
        (1..11).forEach { pds.putWriter(discussion, Did(bob), Nsid.CLUB_THREAD, "3d${'a' + it}", thread("Thread $it")) }
        resync()
        assertEquals((1..10).map { threadUri(bob, "3d${'a' + it}") }.toSet(), threads().keys)
        val indexedAt = transaction(db) { ClubThreads.selectAll().associate { it[ClubThreads.uri] to it[ClubThreads.indexedAt] } }

        // Replayed: every writer read again from the start, an hour later. The same ten, still dated when first indexed.
        clock.now += 1.hours
        transaction(db) {
            ClubDiscussionWriters.deleteAll()
            Clubs.update({ Clubs.did eq club.value }) { it[discussionWritersCursor] = null }
        }
        resync()
        assertEquals(indexedAt, transaction(db) { ClubThreads.selectAll().associate { it[ClubThreads.uri] to it[ClubThreads.indexedAt] } })

        // The next UTC day there's room again.
        clock.now += 1.days
        pds.putWriter(discussion, Did(bob), Nsid.CLUB_THREAD, "3e1", thread("Tomorrow"))
        resync()
        assertTrue(threadUri(bob, "3e1") in threads())
    }

    @Test
    fun aThreadReadBeforeTheMembersSpaceSyncedIsKept() {
        seedClub()
        pds.putWriter(discussion, Did(alice), Nsid.CLUB_THREAD, "3t1", thread("Saturday dawn patrol?"))
        declare()
        // The discussion space syncs first: alice's membership isn't indexed yet, and her copy's revision is recorded all the same.
        transaction(db) { SpaceSync.update({ SpaceSync.space eq members.value }) { it[SpaceSync.nextAttemptAt] = Long.MAX_VALUE } }
        syncClubs()
        assertEquals(listOf("Saturday dawn patrol?"), threads().values.toList(), "her confirmation is read before her threads")
    }

    @Test
    fun aThreadOutlivesItsAuthorsMembership() {
        seedClub()
        pds.putWriter(discussion, Did(bob), Nsid.CLUB_THREAD, "3t1", thread("Before I go"))
        declare()
        syncClubs()
        pds.delete(members, Nsid.ATGRP_MEMBERSHIP, bob)
        pds.deleteWriter(members, Did(bob), Nsid.ATGRP_CONFIRMATION, "self")
        resync()
        assertTrue(transaction(db) { ClubMembers.selectAll().where { ClubMembers.memberDid eq bob }.empty() })

        // Read again in full: kept, since it was accepted while he was a member.
        transaction(db) { ClubDiscussionWriters.deleteAll() }
        transaction(db) { Clubs.update({ Clubs.did eq club.value }) { it[discussionWritersCursor] = null } }
        resync()
        assertEquals(listOf("Before I go"), threads().values.toList())
    }

    @Test
    fun deletingAThreadDropsItsCommentsAndLikes() {
        seedClub()
        pds.putWriter(discussion, Did(alice), Nsid.CLUB_THREAD, "3t1", thread("Saturday?"))
        pds.putWriter(discussion, Did(bob), Nsid.FEED_COMMENT, "3c1", discussionComment(alice, "3t1"))
        pds.putWriter(discussion, Did(bob), Nsid.FEED_LIKE, "3l1", discussionLike(threadUri(alice, "3t1")))
        pds.putWriter(discussion, Did(alice), Nsid.FEED_LIKE, "3l2", discussionLike("at://$bob/${Nsid.FEED_COMMENT}/3c1"))
        // A comment in the space naming an activity, and a like naming a post, aren't indexed.
        pds.putWriter(discussion, Did(bob), Nsid.FEED_COMMENT, "3c2", comment("3kact"))
        pds.putWriter(discussion, Did(bob), Nsid.FEED_LIKE, "3l3", discussionLike("at://$alice/${Nsid.FEED_POST}/3kp"))
        declare()
        syncClubs()
        assertEquals(setOf("3c1"), comments().keys)
        assertEquals(setOf("3l1", "3l2"), likes().keys)

        pds.deleteWriter(discussion, Did(alice), Nsid.CLUB_THREAD, "3t1")
        resync()
        assertTrue(threads().isEmpty())
        assertTrue(comments().isEmpty())
        assertTrue(likes().isEmpty())
    }

    @Test
    fun aMemberLeavingTheWriterSetLeavesTheirLastCopyAndAReturnReadsItAgain() {
        seedClub()
        pds.putWriter(discussion, Did(alice), Nsid.CLUB_THREAD, "3t9", thread("Saturday?"))
        pds.putWriter(discussion, Did(bob), Nsid.CLUB_THREAD, "3t1", thread("Mine"))
        pds.putWriter(discussion, Did(bob), Nsid.FEED_COMMENT, "3c1", discussionComment(alice, "3t9"))
        pds.putWriter(discussion, Did(bob), Nsid.FEED_LIKE, "3l1", discussionLike(threadUri(alice, "3t9")))
        declare()
        syncClubs()
        assertEquals(2, threads().size)

        // He left: the host stops syncing his copy, and what was last read of it stays.
        pds.removeWriter(discussion, Did(bob))
        resync()
        assertEquals(setOf("Saturday?", "Mine"), threads().values.toSet())
        assertEquals(setOf("3c1"), comments().keys)
        assertEquals(setOf("3l1"), likes().keys)

        // He's back with a different copy: it's read again in full and replaces what was kept.
        pds.putWriter(discussion, Did(bob), Nsid.CLUB_THREAD, "3t2", thread("Back again"))
        resync()
        assertEquals(setOf("Saturday?", "Back again"), threads().values.toSet())
        assertTrue(comments().isEmpty())
        assertTrue(likes().isEmpty())
    }

    @Test
    fun pinsCountOnlyFromTheClubsOwnCopyAndALaterOneReplacesAnEarlier() {
        seedClub()
        val subject = threadUri(alice, "3t1")
        pds.putWriter(discussion, Did(alice), Nsid.CLUB_THREAD, "3t1", thread("Kit order closes Friday"))
        // An owner's own copy isn't the club's: ignored, like any member's.
        pds.putWriter(discussion, Did(alice), Nsid.CLUB_PIN, "3pm", pin(subject, "announcement"))
        pds.put(discussion, Nsid.CLUB_PIN, "3p1", pin(subject, "pin"))
        declare()
        syncClubs()
        assertEquals(mapOf("at://${club.value}/${Nsid.CLUB_PIN}/3p1" to (subject to "pin")), pins())

        clock.now += 1.minutes
        pds.put(discussion, Nsid.CLUB_PIN, "3p2", pin(subject, "announcement"))
        resync()
        val latest = transaction(db) { ClubPins.selectAll().maxBy { it[ClubPins.indexedAt] } }
        assertEquals("announcement", latest[ClubPins.kind])

        pds.delete(discussion, Nsid.CLUB_PIN, "3p1")
        pds.delete(discussion, Nsid.CLUB_PIN, "3p2")
        resync()
        assertTrue(pins().isEmpty())
    }

    @Test
    fun aRefusedDiscussionSpaceBacksOffAndIsDroppedAfterADay() {
        seedClub()
        pds.putWriter(discussion, Did(alice), Nsid.CLUB_THREAD, "3t1", thread("Saturday?"))
        pds.putWriter(discussion, Did(bob), Nsid.FEED_COMMENT, "3c1", discussionComment(alice, "3t1"))
        pds.putWriter(discussion, Did(bob), Nsid.FEED_LIKE, "3l1", discussionLike(threadUri(alice, "3t1")))
        pds.put(discussion, Nsid.CLUB_PIN, "3p1", pin(threadUri(alice, "3t1"), "pin"))
        declare()
        syncClubs()
        assertEquals(1, threads().size)

        // The host stops admitting the AppView to the discussion space.
        pds.notFound += discussion
        clock.now += 15.minutes
        resync()
        assertEquals(1, threads().size, "kept for now")
        val state = syncState(discussion)!!
        assertTrue(state[SpaceSync.failures] > 0 && state[SpaceSync.nextAttemptAt] > clock.now.toEpochMilliseconds(), "backing off")

        clock.now += 25.hours
        resync()
        assertTrue(threads().isEmpty())
        assertTrue(pins().isEmpty())
        assertTrue(comments().isEmpty())
        assertTrue(likes().isEmpty())
        assertEquals(null, syncState(discussion))
        assertEquals(2, transaction(db) { ClubMembers.selectAll().count() }, "the members space is still read")
    }

    private companion object {
        const val POLICY = "com.atproto.space.policy"
        const val CONFIRMATION = $$"""{"$type":"org.atgrp.confirmation","createdAt":"2026-10-14T07:00:00Z"}"""
    }
}
