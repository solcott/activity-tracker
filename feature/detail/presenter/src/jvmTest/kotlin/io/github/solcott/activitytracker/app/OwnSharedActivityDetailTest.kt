package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.app.detail.ActivityDetailEvent
import io.github.solcott.activitytracker.app.detail.ActivityPageTexts
import io.github.solcott.activitytracker.lexicon.Nsid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** The athlete's own activity shared by another app (feed/formy-adoption): theirs to see, never ours to change. */
class OwnSharedActivityDetailTest : ActivityDetailTestBase() {
    override val activityUri: String
        get() = "at://did:plc:alice/${Nsid.FORMY_ACTIVITY}/3kshared1"

    @Test
    fun theOwnersSharedPageOffersNoOwnerTools() = runTest {
        author = staleAlice
        viewExtra = """"sharedFrom":{"name":"Kimbia","url":"https://kimbia.example/a/3kshared1"},"""
        val r = repos()
        detail(r) {
            val page = awaitLoaded()
            assertTrue(page.isOwn, "it's the athlete's own workout")
            assertNull(page.manage, "no Edit, Delete, Combine or Split")
            assertTrue(ActivityPageTexts.ownerMenu(page).isEmpty())
            assertNull(page.export)
            assertNull(page.dataSources)
            assertFalse(page.canTrim)
            assertFalse(page.canCreateSegment)
            assertFalse(page.canAddPeople)

            // Even a Delete sent anyway queues nothing: the other app's record is never deleted from here.
            page.eventSink(ActivityDetailEvent.Delete(withRecordings = false))
            testScheduler.runCurrent()
            assertEquals(0, r.db.outbox().pending(alice.value).count { it.collection == Nsid.FORMY_ACTIVITY })
            assertTrue(r.db.outbox().pending(alice.value).isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
