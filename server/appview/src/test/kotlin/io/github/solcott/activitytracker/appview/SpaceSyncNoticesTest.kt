package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.sync.SpaceSyncer
import io.github.solcott.activitytracker.atproto.space.SpaceMember
import io.github.solcott.activitytracker.lexicon.Nsid
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

/** A notice reaches the worker's sync from whichever process answered it (dev/appview-roles). */
class SpaceSyncNoticesTest : SpaceSyncFixture() {
    @Test
    fun aNotificationAnApiProcessAnsweredDuringAPullIsNotLost() = testApplication {
        start()
        pds.put(aliceFollowers, Nsid.FEED_ACTIVITY, "3kf0", activity())
        client.notifySpace(aliceFollowers)
        runDue()
        // dev/appview-roles: an API process has its own syncer, which never runs a sync; only the database connects it to the worker's.
        val api = SpaceSyncer(db, indexer, SpaceMember(credentials, pds.client), clock)
        pds.duringNextPull = {
            pds.put(aliceFollowers, Nsid.FEED_ACTIVITY, "3kf1", activity())
            runBlocking { api.notified(aliceFollowers) }
        }
        runBlocking { syncer.notified(aliceFollowers) }
        runDue()
        assertEquals(setOf("3kf0"), activities().keys, "the pull read the log before 3kf1")
        runDue()
        assertEquals(setOf("3kf0", "3kf1"), activities().keys, "pulled again at once, not at the next reconcile")
    }
}
