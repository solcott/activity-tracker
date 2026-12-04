package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Follows
import io.github.solcott.activitytracker.appview.db.IngestFailures
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.JetstreamConsumer
import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.appview.index.SkippedEvents
import io.github.solcott.activitytracker.lexicon.Nsid
import java.sql.SQLException
import java.sql.SQLTransientConnectionException
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll

/** A Jetstream event that fails to index is skipped and kept for operators, and never stalls the stream (admin/ingest-health). */
class JetstreamSkipTest {
    private val h2 = TestH2()
    private val db = h2.db
    private val start = Instant.parse("2026-11-18T12:00:00Z")
    private var clockNow = start
    private val clock =
        object : Clock {
            override fun now() = clockNow
        }

    @AfterTest fun close() = h2.close()

    /** [author]'s follow of bob, witnessed [n] seconds after [start]. */
    private fun follow(author: String, n: Int): String {
        val at = start + n.seconds
        return """{"${'$'}type":"message","payload":{"${'$'}type":"network.bsky.jetstream.subscribeEvents#commit",""" +
            """"did":"$author","time":"$at","witnessedAt":"$at","operation":"create","collection":"${Nsid.GRAPH_FOLLOW}",""" +
            """"rkey":"3kf$n","cid":"bafyf$n","record":{"${'$'}type":"${Nsid.GRAPH_FOLLOW}","subject":"did:plc:bob","createdAt":"$at"}}}"""
    }

    /** An indexer whose writes of carol's follows break a constraint, the way a bug in a record handler would. */
    private suspend fun indexer(): Indexer {
        db.tx { exec("ALTER TABLE follows ADD CONSTRAINT no_carol CHECK (author_did <> '$CAROL')") }
        return Indexer(db, handles = { did -> "${did.value.substringAfterLast(':')}.test" }, clock = clock)
    }

    @Test
    fun aFailingEventIsSkippedAndTheNextIndexedOnTheSameConnection() = runBlocking {
        val connections = CopyOnWriteArrayList<String>()
        val consumer =
            JetstreamConsumer("ws://jetstream.test", db, indexer(), clock) { url, onText ->
                connections += url
                onText(follow(CAROL, 0))
                onText(follow(ALICE, 1))
                awaitCancellation()
            }
        val job = launch { consumer.run() }
        withTimeout(10.seconds) { while (consumer.lastEventUs.get() < us(start + 1.seconds)) delay(5) }
        job.cancel()

        assertEquals(1, connections.size, "no reconnect")
        assertTrue(db.tx { Follows.selectAll().where { Follows.authorDid eq ALICE }.any() }, "the next event was indexed")
        assertFalse(db.tx { Actors.selectAll().where { Actors.did eq CAROL }.any() }, "rolled back with the follow")
        val skipped = consumer.skipped.recent().single()
        assertEquals("at://$CAROL/${Nsid.GRAPH_FOLLOW}/3kf0", skipped.subject)
        assertEquals(CAROL, skipped.did)
        assertEquals("commit", skipped.kind)
        assertEquals(Nsid.GRAPH_FOLLOW, skipped.collection)
        assertEquals(start, skipped.eventTime)
        assertEquals(1, skipped.attempts)
        assertTrue(skipped.lastError.contains("NO_CAROL", ignoreCase = true), skipped.lastError)
    }

    @Test
    fun aDatabaseOutageEndsTheConnectionInsteadOfSkipping() {
        val down = SQLException("wrapped", SQLTransientConnectionException("Connection is not available"))
        assertFalse(SkippedEvents.skippable(down))
        assertFalse(SkippedEvents.skippable(CancellationException("stopping")))
        assertTrue(SkippedEvents.skippable(IllegalStateException("bug")))
        assertTrue(SkippedEvents.skippable(SQLException("duplicate key", "23505")))
    }

    @Test
    fun aReplayCountsAnotherAttemptAndOldFailuresArePruned() = runBlocking {
        val skipped = SkippedEvents(db, clock)
        val event = JetstreamEvent.decodeFrame(follow(CAROL, 0))!!
        skipped.record(event, IllegalStateException("first"))
        clockNow += 1.days
        skipped.record(event, IllegalStateException("second"))
        val row = skipped.recent().single()
        assertEquals(2, row.attempts)
        assertEquals("IllegalStateException: second", row.lastError)
        assertEquals(start, row.firstFailedAt)

        clockNow += IngestFailures.RETENTION + 1.days
        skipped.record(JetstreamEvent.decodeFrame(follow(ALICE, 2))!!, IllegalStateException("later"))
        assertEquals(listOf(ALICE), skipped.recent().map { it.did }, "carol's failure is past its retention")
        assertTrue(skipped.dismiss(skipped.recent().single().subject))
        assertEquals(0, skipped.count())
    }

    private fun us(at: Instant) = at.epochSeconds * 1_000_000 + at.nanosecondsOfSecond / 1_000

    private companion object {
        const val ALICE = "did:plc:alice"
        const val CAROL = "did:plc:carol"
    }
}
