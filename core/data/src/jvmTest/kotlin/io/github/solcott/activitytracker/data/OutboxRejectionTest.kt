package io.github.solcott.activitytracker.data

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.activity.BulkWrites
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.RejectedChanges
import io.github.solcott.activitytracker.data.db.OutboxBlobEntity
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.lexicon.Nsid
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject

/**
 * Writes the PDS refuses (data/outbox): kept as rejected, holding back only their own record's writes, while failures that may pass stop
 * the run.
 */
class OutboxRejectionTest {
    private val pds = FakeAthletePds()

    private class Outbox(val session: FakeAthletePds.Session, val writer: OutboxWriter, val processor: OutboxProcessor)

    private suspend fun outbox(): Outbox {
        val session = pds.session()
        return Outbox(
            session,
            OutboxWriter(session.db, session.clients, Clock.System),
            OutboxProcessor(session.db, session.clients, Logger),
        )
    }

    private suspend fun Outbox.put(collection: String, rkey: String) {
        writer.put(collection, rkey, JsonObject.serializer(), TestRecords.minimal(collection))
    }

    private suspend fun Outbox.rows() = session.db.outbox().pending(pds.did.value)

    @Test
    fun aRefusedWriteIsRejectedAndNotSentAgain() = runTest {
        val outbox = outbox()
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        outbox.put(Nsid.FEED_ACTIVITY, "3kact")

        assertEquals(1, outbox.processor.drain(), "a rejected write isn't applied")
        assertNotNull(outbox.rows().single().rejectedAt)
        val puts = pds.writes.size

        outbox.processor.drain()
        assertEquals(puts, pds.writes.size, "a rejected write isn't sent on the next run")
        assertEquals(1, outbox.rows().single().attempts)
    }

    @Test
    fun aRejectedActivityHoldsBackItsDetailsWhileALikeGoesOn() = runTest {
        val outbox = outbox()
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        outbox.put(Nsid.FEED_ACTIVITY, "3kact")
        outbox.put(Nsid.FEED_ACTIVITY_DETAILS, "3kact")
        outbox.put(Nsid.FEED_ACTIVITY_STREAMS, "3kact")
        outbox.put(Nsid.FEED_LIKE, "3klike")

        assertEquals(3, outbox.processor.drain(), "the activity and the two writes it holds back")

        assertEquals(listOf("put repo ${Nsid.FEED_LIKE}/3klike"), pds.writes)
        assertEquals(
            listOf(Nsid.FEED_ACTIVITY, Nsid.FEED_ACTIVITY_DETAILS, Nsid.FEED_ACTIVITY_STREAMS),
            outbox.rows().map { it.collection },
        )
        assertEquals(0, outbox.session.activities.pendingWrites.first(), "nothing is left to upload; the rest waits for the athlete")
    }

    /** 3,000 writes held behind 10 rejected ones, each naming a shared blob, as an import with refused tracks left them. */
    private suspend fun Outbox.holdMany() {
        val dao = session.db.outbox()
        repeat(3_010) { i ->
            val rkey = "3kheld${i % 10}"
            val rejected = i < 10
            dao.insert(
                OutboxEntity(
                    did = pds.did.value,
                    operation = OutboxProcessor.OP_PUT,
                    collection = if (rejected) Nsid.FEED_ACTIVITY else Nsid.FEED_ACTIVITY_SOURCE,
                    rkey = rkey,
                    recordJson = "{}",
                    createdAt = 0,
                    blobKey = "logbook",
                    blobField = "file",
                    rejectedAt = if (rejected) 1 else null,
                    holdKey = rkey,
                ),
            )
        }
        // No write names it, so a run that cleans up the blobs deletes it.
        dao.insertBlob(OutboxBlobEntity("unnamed", pds.did.value, byteArrayOf(1), "application/octet-stream"))
    }

    @Test
    fun aRunWithOnlyHeldWritesChangesNothing() = runTest {
        val outbox = outbox()
        outbox.holdMany()
        val before = outbox.rows()

        assertEquals(3_010, outbox.processor.drain())

        assertEquals(before, outbox.rows())
        assertEquals(listOf("unnamed"), outbox.session.db.outbox().blobs().map { it.key }, "the run wrote nothing, cleanup included")
        assertEquals(emptyList(), pds.writes)
    }

    @Test
    fun aLikeIsSentPastThousandsOfHeldWrites() = runTest {
        val outbox = outbox()
        outbox.holdMany()
        outbox.put(Nsid.FEED_LIKE, "3klike")

        assertEquals(3_010, outbox.processor.drain(), "the held ones still count as not applied")

        assertEquals(listOf("put repo ${Nsid.FEED_LIKE}/3klike"), pds.writes)
        assertEquals(3_010, outbox.rows().size)
    }

    @Test
    fun aFilteredDrainDoesntSendAWriteHeldByOneItSkipped() = runTest {
        val outbox = outbox()
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        outbox.put(Nsid.FEED_ACTIVITY, "3kact")
        outbox.processor.drain()
        pds.failPutsOf = null
        outbox.put(Nsid.FEED_ACTIVITY_ZONES, "3kact")

        assertEquals(1, outbox.processor.drain { it.collection == Nsid.FEED_ACTIVITY_ZONES })
        assertEquals(emptyList(), pds.writes)
    }

    @Test
    fun aSaveRefusedForAMissingScopeIsHeldUntilASessionWithItSendsIt() = runTest {
        val outbox = outbox()
        val rejected = RejectedChanges(outbox.session.db, outbox.session.clients, outbox.processor)
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        pds.failPutsStatus = HttpStatusCode.Forbidden
        outbox.put(Nsid.FEED_ACTIVITY, "3kact")
        outbox.put(Nsid.FEED_ACTIVITY_DETAILS, "3kact")

        assertEquals(2, outbox.processor.drain(), "the refused save and the write behind it")
        assertEquals(emptyList(), pds.writes, "later writes to the record wait")
        val held = rejected.changes.first().single()
        assertTrue(held.needsSignIn, "refused for a scope, it asks to sign in again")
        outbox.processor.drain()
        assertEquals(2, outbox.rows().size, "never sent again or discarded on its own")

        // A session started without the scope sends it once more and holds it again.
        assertEquals(2, rejected.retryNeedingSignIn())
        assertTrue(rejected.changes.first().single().needsSignIn)

        // One started with it (the next sign-in) sends it and what waited behind it.
        pds.failPutsOf = null
        assertEquals(0, rejected.retryNeedingSignIn())
        assertEquals(listOf("put repo ${Nsid.FEED_ACTIVITY}/3kact", "put repo ${Nsid.FEED_ACTIVITY_DETAILS}/3kact"), pds.writes)
    }

    @Test
    fun anOtherRefusalIsntRetriedWhenASessionStarts() = runTest {
        val outbox = outbox()
        val rejected = RejectedChanges(outbox.session.db, outbox.session.clients, outbox.processor)
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        outbox.put(Nsid.FEED_ACTIVITY, "3kact")
        outbox.processor.drain()
        val puts = pds.writes.size

        assertEquals(0, rejected.retryNeedingSignIn())
        assertEquals(puts, pds.writes.size)
        assertEquals(false, rejected.changes.first().single().needsSignIn)
    }

    /** An activity record the lexicon refuses: no `createdAt`, which `feed.activity` requires. */
    private fun invalidActivity() = JsonObject(TestRecords.minimal(Nsid.FEED_ACTIVITY) - "createdAt")

    /**
     * data/record-validation: the app's own check refuses an invalid record before sending, so it's rejected as the app's refusal, not the
     * server's, holds back its activity's other writes while an unrelated like goes out, and is sent once its record passes.
     */
    @Test
    fun aRecordTheLexiconRefusesIsRejectedUnsentAndHoldsBackItsActivity() = runTest {
        val outbox = outbox()
        val rejected = RejectedChanges(outbox.session.db, outbox.session.clients, outbox.processor)
        outbox.writer.put(Nsid.FEED_ACTIVITY, "3kact", JsonObject.serializer(), invalidActivity())
        outbox.put(Nsid.FEED_ACTIVITY_DETAILS, "3kact")
        outbox.put(Nsid.FEED_LIKE, "3klike")

        assertEquals(2, outbox.processor.drain(), "the refused activity and the details behind it")
        assertEquals(listOf("put repo ${Nsid.FEED_LIKE}/3klike"), pds.writes, "nothing of the activity reaches the PDS")
        val row = outbox.rows().first()
        assertNotNull(row.rejectedAt)
        assertTrue(row.lastError!!.startsWith("LocalInvalidRecord"), row.lastError)
        assertTrue("createdAt" in row.lastError!!, "names the path, never a value")
        val change = rejected.changes.first().single()
        assertTrue(change.invalidRecord)
        assertEquals(false, change.needsSignIn)

        // Retried as it is, the check refuses it again: still nothing sent.
        assertEquals(2, rejected.retry(change))
        assertEquals(1, pds.writes.size)

        // Once its record passes (as an app update that fixes it rebuilds it), Retry sends it and what waited behind it.
        outbox.session.db.outbox().delete(row.id)
        outbox.session.db.outbox().insert(row.copy(recordJson = TestRecords.minimal(Nsid.FEED_ACTIVITY).toString()))
        assertEquals(0, rejected.retry(change))
        assertEquals(
            listOf(
                "put repo ${Nsid.FEED_LIKE}/3klike",
                "put repo ${Nsid.FEED_ACTIVITY}/3kact",
                "put repo ${Nsid.FEED_ACTIVITY_DETAILS}/3kact",
            ),
            pds.writes,
        )
    }

    /** Puts what a write refused by an earlier version's rules leaves: rejected as the app's refusal, though its record passes now. */
    private suspend fun Outbox.refusedByOldRules(rkey: String) {
        put(Nsid.FEED_ACTIVITY, rkey)
        session.db.outbox().markRejected(rows().last().id, at = 1, error = "LocalInvalidRecord: ${Nsid.FEED_ACTIVITY} track: Accept")
        put(Nsid.FEED_ACTIVITY_DETAILS, rkey)
    }

    @Test
    fun whatOldRecordRulesRefusedGoesOnceTheRulesChange() = runTest {
        val outbox = outbox()
        val rejected = RejectedChanges(outbox.session.db, outbox.session.clients, outbox.processor)
        outbox.refusedByOldRules("3kact")
        assertEquals(2, outbox.processor.drain(), "held until then")

        assertEquals(1, rejected.releaseRefusedByOtherRules("new"), "no rules known yet counts as others")
        assertEquals(0, outbox.processor.drain())
        assertEquals(listOf("put repo ${Nsid.FEED_ACTIVITY}/3kact", "put repo ${Nsid.FEED_ACTIVITY_DETAILS}/3kact"), pds.writes)
    }

    @Test
    fun sameRecordRulesReleaseNothing() = runTest {
        val outbox = outbox()
        val rejected = RejectedChanges(outbox.session.db, outbox.session.clients, outbox.processor)
        rejected.releaseRefusedByOtherRules("same")
        outbox.refusedByOldRules("3kact")

        assertEquals(0, rejected.releaseRefusedByOtherRules("same"))
        assertEquals(2, outbox.processor.drain())
        assertEquals(emptyList(), pds.writes)
    }

    @Test
    fun aRecordNewRulesRefuseTooWaitsForTheNextChange() = runTest {
        val outbox = outbox()
        val rejected = RejectedChanges(outbox.session.db, outbox.session.clients, outbox.processor)
        outbox.writer.put(Nsid.FEED_ACTIVITY, "3kact", JsonObject.serializer(), invalidActivity())
        outbox.processor.drain()

        assertEquals(1, rejected.releaseRefusedByOtherRules("new"))
        outbox.processor.drain()
        assertTrue(rejected.changes.first().single().invalidRecord, "refused again")
        assertEquals(0, rejected.releaseRefusedByOtherRules("new"), "tried once per change of rules")
        assertEquals(1, rejected.releaseRefusedByOtherRules("newer"))
    }

    @Test
    fun newRecordRulesLeaveWhatTheServerRefused() = runTest {
        val outbox = outbox()
        val rejected = RejectedChanges(outbox.session.db, outbox.session.clients, outbox.processor)
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        outbox.put(Nsid.FEED_ACTIVITY, "3kact")
        outbox.processor.drain()

        assertEquals(0, rejected.releaseRefusedByOtherRules("new"))
        assertNotNull(outbox.rows().single().rejectedAt)
    }

    /** An import's writes keep waiting behind the athlete's own (data/outbox) once let go. */
    @Test
    fun releasedImportWritesGoAfterTheAthletesOwn() = runTest {
        val outbox = outbox()
        val rejected = RejectedChanges(outbox.session.db, outbox.session.clients, outbox.processor)
        BulkWrites.run { outbox.refusedByOldRules("3kact") }
        outbox.put(Nsid.FEED_LIKE, "3klike")

        rejected.releaseRefusedByOtherRules("new")
        assertEquals(0, outbox.processor.drain())
        assertEquals("put repo ${Nsid.FEED_LIKE}/3klike", pds.writes.first())
        assertEquals(3, pds.writes.size)
    }

    @Test
    fun aServerErrorStopsTheRunWithNothingRejected() = runTest {
        val outbox = outbox()
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        pds.failPutsStatus = HttpStatusCode.InternalServerError
        outbox.put(Nsid.FEED_ACTIVITY, "3kact")
        outbox.put(Nsid.FEED_LIKE, "3klike")

        assertEquals(2, outbox.processor.drain())
        assertEquals(emptyList(), pds.writes, "the like waits behind the activity")
        assertEquals(listOf(null, null), outbox.rows().map { it.rejectedAt })
    }

    @Test
    fun beingAskedToWaitStopsTheRunWithNothingRejected() = runTest {
        val outbox = outbox()
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        pds.failPutsStatus = HttpStatusCode.TooManyRequests
        outbox.put(Nsid.FEED_ACTIVITY, "3kact")

        assertEquals(1, outbox.processor.drain())
        assertNull(outbox.rows().single().rejectedAt)
    }

    @Test
    fun anExpiredSessionIsntARejection() = runTest {
        val outbox = outbox()
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        pds.failPutsStatus = HttpStatusCode.Unauthorized
        outbox.put(Nsid.FEED_ACTIVITY, "3kact")

        outbox.processor.drain()
        assertNull(outbox.rows().single().rejectedAt)
    }

    @Test
    fun noConnectionStopsTheRunWithNothingRejected() = runTest {
        val outbox = outbox()
        outbox.put(Nsid.FEED_ACTIVITY, "3kact")
        outbox.put(Nsid.FEED_LIKE, "3klike")
        pds.pdsUnreachable = true

        assertEquals(2, outbox.processor.drain())
        assertEquals(listOf(null, null), outbox.rows().map { it.rejectedAt })

        pds.pdsUnreachable = false
        assertEquals(0, outbox.processor.drain())
        assertEquals(listOf("put repo ${Nsid.FEED_ACTIVITY}/3kact", "put repo ${Nsid.FEED_LIKE}/3klike"), pds.writes)
    }
}
