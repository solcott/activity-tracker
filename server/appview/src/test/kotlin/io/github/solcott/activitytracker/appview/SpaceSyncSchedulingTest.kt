package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.SpaceSync
import io.github.solcott.activitytracker.appview.sync.SpaceSyncer
import io.github.solcott.activitytracker.atproto.space.SpaceMember
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

/** Which due spaces are synced first, how often a quiet one is polled and what a poll of an unchanged one costs (spaces/appview-syncer). */
class SpaceSyncSchedulingTest : SpaceSyncFixture() {
    /** One permit, so at most 4 syncs are unfinished and notices take at most 3 of them while polls wait. */
    private val oneAtATime = SpaceSyncer(db, indexer, SpaceMember(credentials, pds.client), clock, parallelism = 1)

    private fun spaces(count: Int) = (0 until count).map { space("did:plc:${'a' + it}", AthleteSpace.FOLLOWERS) }

    /** Announces [spaces] and syncs them, so each is next due a poll. */
    private fun settle(spaces: List<SpaceUri>) = runBlocking {
        spaces.forEach { oneAtATime.announce(it) }
        oneAtATime.runDue(this)
    }

    private fun round(): Set<String> = runBlocking { oneAtATime.launchDue(this).also { it.values.joinAll() } }.keys

    private fun nextPoll(space: SpaceUri): Duration =
        (syncState(space)!![SpaceSync.nextAttemptAt] - clock.now.toEpochMilliseconds()).milliseconds

    /** The XRPC methods asked of a PDS since the last call. */
    private fun calls(): List<String> =
        pds.requests
            .map { it.url.encodedPath }
            .filter { it.startsWith("/xrpc/") }
            .map { it.substringAfterLast('.') }
            .also { pds.requests.clear() }

    private fun poll(space: SpaceUri = aliceFollowers): List<String> {
        pds.requests.clear()
        runBlocking { syncer.sync(space) }
        return calls()
    }

    @Test
    fun noticesGoBeforeLongerOverduePollsWhichKeepAShare() {
        val all = spaces(10)
        settle(all)
        clock.now += 2.hours
        val noticed = all.takeLast(4)
        runBlocking { noticed.forEach { oneAtATime.notified(it) } }
        val first = round()
        assertEquals(noticed.take(3).map { it.value }.toSet() + all.first().value, first)
        assertTrue(noticed.last().value in round(), "the notice left over goes in the next round")
    }

    @Test
    fun noticesAloneFillTheRound() {
        val all = spaces(5)
        settle(all)
        runBlocking { all.forEach { oneAtATime.notified(it) } }
        assertEquals(4, round().size)
    }

    @Test
    fun aPollOfAnUnchangedSpaceOnlyReauthorizesIt() {
        pds.put(aliceFollowers, Nsid.FEED_ACTIVITY, "3kf1", activity())
        runBlocking { syncer.announce(aliceFollowers) }
        runDue()
        clock.now += 5.minutes
        assertEquals(listOf("authorizeSpaceSync"), poll())
        assertEquals(clock.now.toEpochMilliseconds(), syncState(aliceFollowers)!![SpaceSync.syncedAt])

        // A write whose notice was lost moves the space's revision, so the next poll reads it.
        pds.put(aliceFollowers, Nsid.FEED_ACTIVITY, "3kf2", activity())
        clock.now += 5.minutes
        assertTrue("listRepoOps" in poll())
        assertEquals(setOf("3kf1", "3kf2"), activities().keys)
    }

    @Test
    fun aSpaceNeverWrittenToOnlyReauthorizes() {
        runBlocking { syncer.announce(aliceFollowers) }
        runDue()
        clock.now += 5.minutes
        assertEquals(listOf("authorizeSpaceSync"), poll())
    }

    @Test
    fun anUnchangedSpaceIsStillPulledOnceAnHour() {
        pds.put(aliceFollowers, Nsid.FEED_ACTIVITY, "3kf1", activity())
        runBlocking { syncer.announce(aliceFollowers) }
        runDue()
        clock.now += 50.minutes
        assertEquals(listOf("authorizeSpaceSync"), poll())
        // The host committed a write and stopped before moving the space's revision on.
        pds.staleSpaceRev[aliceFollowers] = pds.rev(aliceFollowers)
        pds.put(aliceFollowers, Nsid.FEED_ACTIVITY, "3kf2", activity())
        clock.now += 11.minutes
        assertEquals(listOf("authorizeSpaceSync", "listRepoOps"), poll())
        assertEquals(setOf("3kf1", "3kf2"), activities().keys)
    }

    @Test
    fun aNoticeAlwaysPulls() {
        pds.put(aliceFollowers, Nsid.FEED_ACTIVITY, "3kf1", activity())
        runBlocking { syncer.announce(aliceFollowers) }
        runDue()
        pds.staleSpaceRev[aliceFollowers] = pds.rev(aliceFollowers)
        pds.delete(aliceFollowers, Nsid.FEED_ACTIVITY, "3kf1")
        clock.now += 5.minutes
        runBlocking { syncer.notified(aliceFollowers) }
        runDue()
        assertEquals(emptySet(), activities().keys)
    }

    @Test
    fun aFailedSyncOfANoticeWaitsWithThePollsAndStillPulls() {
        pds.put(aliceFollowers, Nsid.FEED_ACTIVITY, "3kf1", activity())
        runBlocking { syncer.announce(aliceFollowers) }
        runDue()
        runBlocking { syncer.notified(aliceFollowers) }
        pds.unreachable += aliceFollowers.authority
        runDue()
        assertEquals(false, syncState(aliceFollowers)!![SpaceSync.urgent])
        pds.unreachable.clear()
        pds.staleSpaceRev[aliceFollowers] = pds.rev(aliceFollowers)
        clock.now += 5.minutes
        assertTrue("listRepoOps" in poll())
    }

    @Test
    fun aQuietSpaceIsPolledLessOftenUntilItChanges() {
        pds.put(aliceFollowers, Nsid.FEED_ACTIVITY, "3kf1", activity())
        runBlocking { syncer.announce(aliceFollowers) }
        runDue()
        assertEquals(5.minutes, nextPoll(aliceFollowers))
        clock.now += 1.hours
        poll()
        assertEquals(5.minutes, nextPoll(aliceFollowers))
        clock.now += 2.hours
        poll()
        assertEquals(15.minutes, nextPoll(aliceFollowers))
        clock.now += 24.hours
        poll()
        assertEquals(30.minutes, nextPoll(aliceFollowers))

        pds.put(aliceFollowers, Nsid.FEED_ACTIVITY, "3kf2", activity())
        runBlocking { syncer.notified(aliceFollowers, reauthorize = true) }
        runDue()
        assertEquals(setOf("3kf1", "3kf2"), activities().keys)
        assertEquals(5.minutes, nextPoll(aliceFollowers))
    }

    @Test
    fun aSpaceFromBeforeTheScheduleIsPulledAndCountsAsActive() {
        pds.put(aliceFollowers, Nsid.FEED_ACTIVITY, "3kf1", activity())
        runBlocking { syncer.announce(aliceFollowers) }
        runDue()
        transaction(db) {
            SpaceSync.update({ SpaceSync.space eq aliceFollowers.value }) {
                it[spaceRev] = null
                it[pulledAt] = null
                it[changedAt] = null
            }
        }
        clock.now += 5.minutes
        assertTrue("listRepoOps" in poll())
        assertEquals(5.minutes, nextPoll(aliceFollowers))
    }
}
