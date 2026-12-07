package io.github.solcott.activitytracker.data

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.activity.OutboxOperation
import io.github.solcott.activitytracker.data.activity.OutboxOperations
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.RejectedChange
import io.github.solcott.activitytracker.data.activity.RejectedChanges
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.feed.FeedDiscards
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.atproto.RepoErrors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

/**
 * Queued operations (data/outbox): one row whose kind plans its writes from what's done on every attempt, so a run that stops between them
 * finishes on the next, and a refused one is held, retried whole or discarded whole.
 */
class OutboxOperationTest {
    private val pds = FakeAthletePds()

    /** Two writes, "a" then "b", each made once: what an attempt finds done it doesn't write again. */
    private class TwoWrites : OutboxOperation {
        override val kind = "twoWrites"
        override val changeKind = RejectedChange.Kind.Other
        val done = mutableListOf<String>()
        var failBefore: String? = null
        var refuse = false
        val discarded = mutableListOf<Long>()

        override suspend fun apply(row: OutboxEntity) {
            for (step in listOf("a", "b")) {
                if (step in done) continue
                if (refuse) throw XrpcException(400, "InvalidRequest", "refused")
                if (failBefore == step) {
                    failBefore = null
                    throw IOException("connection lost")
                }
                done += step
            }
        }

        override suspend fun discarded(row: OutboxEntity): List<AtUri> {
            discarded += row.id
            return emptyList()
        }
    }

    private suspend fun FakeAthletePds.Session.queue(label: String? = null) =
        db.outbox()
            .insert(
                OutboxEntity(
                    did = pds.did.value,
                    operation = "twoWrites",
                    collection = Nsid.ACTOR_ACTIVITY_DEFAULTS,
                    rkey = "self",
                    recordJson = null,
                    payload = "{}",
                    createdAt = 0,
                    label = label,
                ),
            )

    @Test
    fun aStoppedOperationFinishesOnTheNextRun() = runTest {
        val s = pds.session()
        val op = TwoWrites().apply { failBefore = "b" }
        val outbox = OutboxProcessor(s.db, s.clients, Logger, operations = OutboxOperations.of(op))
        s.queue()

        val first = outbox.run()
        assertEquals(listOf("a"), op.done, "the run stopped after the first write")
        assertTrue(first.failed)
        assertEquals(1, s.db.outbox().pending(pds.did.value).size, "the operation stays queued")

        assertEquals(0, outbox.drain())
        assertEquals(listOf("a", "b"), op.done, "the next run makes only the write left")
        assertEquals(emptyList(), s.db.outbox().pending(pds.did.value))
    }

    @Test
    fun aRefusedOperationIsHeldThenRetriedWhole() = runTest {
        val s = pds.session()
        val op = TwoWrites().apply { refuse = true }
        val outbox = OutboxProcessor(s.db, s.clients, Logger, operations = OutboxOperations.of(op))
        val rejected = RejectedChanges(s.db, s.clients, outbox, setOf(FeedDiscards(s.feed, LocalLikes(), s.db)), OutboxOperations.of(op))
        s.queue(label = "Activity defaults")

        assertEquals(1, outbox.drain())
        val change = rejected.changes.first().single()
        assertEquals("${Nsid.ACTOR_ACTIVITY_DEFAULTS}/self", change.holdKey)
        assertEquals("Activity defaults", change.label)
        assertEquals(RejectedChange.Kind.Other, change.kind)

        op.refuse = false
        assertEquals(0, rejected.retry(change))
        assertEquals(listOf("a", "b"), op.done)
        assertEquals(emptyList(), rejected.changes.first())
    }

    @Test
    fun aConflictIsTriedAgainNotRefused() = runTest {
        val s = pds.session()
        val conflict =
            object : OutboxOperation {
                override val kind = "twoWrites"
                override val changeKind = RejectedChange.Kind.Other
                var conflicts = 1

                override suspend fun apply(row: OutboxEntity) {
                    if (conflicts-- > 0) throw XrpcException(400, RepoErrors.INVALID_SWAP, "record changed")
                }
            }
        val outbox = OutboxProcessor(s.db, s.clients, Logger, operations = OutboxOperations.of(conflict))
        s.queue()

        assertTrue(outbox.run().failed, "another device's write is a failure that may pass")
        assertEquals(null, s.db.outbox().pending(pds.did.value).single().rejectedAt)
        assertEquals(0, outbox.drain())
    }

    @Test
    fun discardingARefusedOperationDropsItAndForgetsItsOverlay() = runTest {
        val s = pds.session()
        val op = TwoWrites().apply { refuse = true }
        val outbox = OutboxProcessor(s.db, s.clients, Logger, operations = OutboxOperations.of(op))
        val rejected = RejectedChanges(s.db, s.clients, outbox, setOf(FeedDiscards(s.feed, LocalLikes(), s.db)), OutboxOperations.of(op))
        val id = s.queue()
        outbox.drain()

        rejected.discard(rejected.changes.first().single())

        assertEquals(listOf(id), op.discarded)
        assertEquals(emptyList(), s.db.outbox().pending(pds.did.value))
        assertEquals(emptyList(), rejected.changes.first())
    }
}
