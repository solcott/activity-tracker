package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.data.activity.CommentDeletes
import io.github.solcott.activitytracker.data.activity.CommentDeletesCleanup
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.feedstate.InteractionSubject
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest

/** The viewer's comment deletes, held so they can be taken back, then written whatever the app does (feed/comments). */
class CommentDeletesTest {
    private val pds = FakeAthletePds()
    private val bob = Did("did:plc:bob")
    private val ride = InteractionSubject(AtUri.of(bob, Nsid.FEED_ACTIVITY, "3kbob"), Cid("bafyrecx"), bob, Visibility.PUBLIC)
    private val mine = AtUri.of(pds.did, Nsid.FEED_COMMENT, "3kmine")

    /** The test's virtual time, which the holds are counted in. */
    private fun TestScope.clock() =
        object : Clock {
            override fun now() = Instant.parse("2026-10-14T08:00:00Z") + currentTime.milliseconds
        }

    private suspend fun FakeAthletePds.Session.rows() = db.keyValue().observeAll("commentDelete.").first()

    private fun deleted() = pds.writes.filter { it.startsWith("delete") && mine.rkey!! in it }

    @Test
    fun aDeleteIsWrittenOnceItCantBeTakenBack() = runTest {
        val s = pds.session(clock = clock())
        s.commentDeletes.delete(ride, mine)
        s.commentDeletes.queueHeld()
        assertEquals(emptyList(), deleted(), "still held")
        val running = launch { s.commentDeletes.run(flowOf(true)) }
        s.db.keyValue().observeAll("commentDelete.").first { it.isEmpty() }
        s.commentDeletes.undoable.first { it.isEmpty() }
        running.cancel()
        assertTrue(currentTime.milliseconds >= CommentDeletes.UNDO_WINDOW, "held for its whole window")
        s.outbox.drain()
        assertTrue(deleted().isNotEmpty())
        assertFalse(s.commentDeletes.undo(mine), "too late")
    }

    @Test
    fun anUndoneDeleteIsNeverWritten() = runTest {
        val s = pds.session(clock = clock())
        s.commentDeletes.delete(ride, mine)
        assertEquals(-1, s.feed.localComments.delta(ride.uri))
        assertTrue(s.commentDeletes.undo(mine))
        assertEquals(0, s.feed.localComments.delta(ride.uri), "listed and counted again")
        s.commentDeletes.queueHeld(all = true)
        assertEquals(emptyList(), deleted())
        assertEquals(emptyList(), s.rows())
    }

    @Test
    fun leavingTheAppWritesItAtOnce() = runTest {
        val s = pds.session(clock = clock())
        s.commentDeletes.delete(ride, mine)
        val running = launch { s.commentDeletes.run(flowOf(false)) }
        s.db.keyValue().observeAll("commentDelete.").first { it.isEmpty() }
        running.cancel()
        assertTrue(currentTime.milliseconds < CommentDeletes.UNDO_WINDOW)
        assertEquals(emptyList(), s.commentDeletes.undoable.value)
    }

    @Test
    fun aDeleteTheAppWasClosedOnIsWrittenByTheNextSession() = runTest {
        val s = pds.session(clock = clock())
        s.commentDeletes.delete(ride, mine)
        // A new session over the same device's database.
        val next = FakeAthletePds.athleteSession(s.db, s.clients, clock())
        val running = launch { next.commentDeletes.run(flowOf(true)) }
        next.db.keyValue().observeAll("commentDelete.").first { it.isEmpty() }
        running.cancel()
        assertEquals(-1, next.feed.localComments.delta(ride.uri), "gone from the list until the AppView drops it")
        next.outbox.drain()
        assertTrue(deleted().isNotEmpty())
    }

    @Test
    fun someoneElsesCommentIsLeftAlone() = runTest {
        val s = pds.session(clock = clock())
        s.commentDeletes.delete(ride, AtUri.of(bob, Nsid.FEED_COMMENT, "3kbobs"))
        assertEquals(emptyList(), s.rows())
    }

    @Test
    fun signingOutDropsOnlyThatAccountsHeldDeletes() = runTest {
        val s = pds.session(clock = clock())
        s.commentDeletes.delete(ride, mine)
        CommentDeletesCleanup(s.db).signedOut(bob)
        assertEquals(1, s.rows().size)
        CommentDeletesCleanup(s.db).signedOut(pds.did)
        assertEquals(emptyList(), s.rows())
        assertEquals(0, s.db.outbox().pending(pds.did.value).count { it.operation == OutboxProcessor.OP_DELETE })
    }
}
