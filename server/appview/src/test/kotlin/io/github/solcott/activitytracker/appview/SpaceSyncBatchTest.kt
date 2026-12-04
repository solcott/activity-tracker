package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.SpaceSync
import io.github.solcott.activitytracker.appview.sync.SpaceSyncer
import io.github.solcott.activitytracker.atproto.space.SpaceMember
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** A round of the space syncer reads a bounded batch of due spaces, longest due first, and later rounds drain the rest. */
class SpaceSyncBatchTest : SpaceSyncFixture() {
    /** One permit, so a round reads at most 4 due spaces. */
    private val oneAtATime = SpaceSyncer(db, indexer, SpaceMember(credentials, pds.client), clock, parallelism = 1)

    private val spaces =
        listOf(alice, bob, carol).flatMap { did -> listOf(AthleteSpace.FOLLOWERS, AthleteSpace.MUTUALS).map { space(did, it) } }

    private fun announceAll() = runBlocking { spaces.forEach { oneAtATime.announce(it) } }

    private fun due(): Set<String> =
        transaction(db) {
            val now = clock.now.toEpochMilliseconds()
            SpaceSync.select(SpaceSync.space).where { SpaceSync.nextAttemptAt lessEq now }.map { it[SpaceSync.space] }.toSet()
        }

    @Test
    fun aRoundLaunchesAtMostABatchAndLaterRoundsSyncTheRest() {
        announceAll()
        assertEquals(6, due().size)

        val first = runBlocking { oneAtATime.launchDue(this).also { it.values.joinAll() } }
        // All six came due at once, so the batch is the first four in space order.
        val ordered = spaces.map { it.value }.sorted()
        assertEquals(ordered.take(4).toSet(), first.keys)
        assertEquals(ordered.drop(4).toSet(), due())

        val second = runBlocking { oneAtATime.launchDue(this).also { it.values.joinAll() } }
        assertEquals(ordered.drop(4).toSet(), second.keys)
        assertEquals(emptySet(), due())
    }

    @Test
    fun runDueSyncsEveryDueSpaceAcrossBatches() {
        announceAll()
        runBlocking { oneAtATime.runDue(this) }
        assertEquals(emptySet(), due())
    }
}
