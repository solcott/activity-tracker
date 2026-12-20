package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityEdit
import io.github.solcott.activitytracker.data.activity.UploadQueue
import io.github.solcott.activitytracker.data.activity.UploadSource
import io.github.solcott.activitytracker.data.db.ImportSaveEntity
import io.github.solcott.activitytracker.data.db.ImportSaveItemEntity
import io.github.solcott.activitytracker.data.importsave.testImportSaves
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

/**
 * Cancelling in the upload queue (data/upload-queue): a waiting activity's writes are dropped before any is sent, or the cancel is refused.
 */
class UploadCancelTest {
    private val pds = FakeAthletePds()
    private val start = Instant.parse("2026-10-14T09:00:00Z")

    private fun draft(title: String = "Morning ride", importBatch: String? = null) =
        ActivityDraft(
            type = ActivityType(Sport.RIDE),
            title = title,
            description = null,
            startedAt = start,
            elapsed = 60.minutes,
            streams = ActivityStreamData(time = (0..3600 step 10).toList(), heartRate = (0..3600 step 10).map { 140 }),
            importBatch = importBatch,
        )

    private fun FakeAthletePds.Session.uploads() = UploadQueue(db, clients, rejected, Clock.System, testImportSaves(db))

    private fun view(uri: AtUri, title: String = "Morning ride") =
        ActivityView(
            uri = uri,
            cid = Cid("bafyrecx"),
            author = ProfileViewBasic(did = pds.did, handle = Handle("alice.test")),
            record = ActivityRecord(Sport.RIDE, startedAt = start, elapsedTime = 3600, createdAt = start, title = title),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Clock.System.now(),
        )

    private fun sentFor(uri: AtUri) = pds.writes.filter { it.endsWith("/${uri.rkey}") }

    @Test
    fun aCancelledNewActivityIsNeverSentAndLeavesTheLists() = runTest {
        val s = pds.session()
        pds.pdsUnreachable = true
        val uri = s.activities.publish(draft())
        s.cache(view(uri))

        assertTrue(s.uploads().cancel(uri.rkey!!))
        pds.pdsUnreachable = false
        s.activities.sync()

        assertEquals(emptyList(), sentFor(uri))
        assertTrue(s.uploads().queue.first().isEmpty)
        assertEquals(emptyList(), s.feed.timeline().first().map { it.uri }, "it no longer appears in the feed")
    }

    @Test
    fun aCancelledEditLeavesTheActivityAsLastUploaded() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft())
        // The edit reads the record, then can't send it.
        pds.onRequest = { path -> if (path.endsWith("putRecord")) throw IOException("Connection refused") }
        s.manager.edit(view(uri), ActivityEdit(title = "Evening ride", description = "", diveSite = null, media = emptyList()))

        assertTrue(s.uploads().cancel(uri.rkey!!))
        pds.onRequest = null
        s.activities.sync()

        val stored =
            AtJson.decodeFromJsonElement(
                ActivityRecord.serializer(),
                pds.stored.getValue(pds.repo).getValue("${Nsid.FEED_ACTIVITY}/${uri.rkey}"),
            )
        assertEquals("Morning ride", stored.title)
        assertEquals(listOf("Morning ride"), s.uploads().queue.first().finished.map { it.title })
    }

    @Test
    fun anActivityBeingSentCantBeCancelled() = runTest {
        val s = pds.session()
        pds.pdsUnreachable = true
        val uri = s.activities.publish(draft())
        pds.pdsUnreachable = false
        var refused: Boolean? = null
        pds.onRequest = { path -> if (path.endsWith("putRecord") && refused == null) refused = !s.uploads().cancel(uri.rkey!!) }

        s.activities.sync()

        assertEquals(true, refused)
        assertTrue(s.uploads().queue.first().finished.single().sent > 1, "every write of it was sent")
    }

    @Test
    fun anActivityWithAWriteSentCantBeCancelled() = runTest {
        val s = pds.session()
        pds.pdsUnreachable = true
        val uri = s.activities.publish(draft())
        pds.pdsUnreachable = false
        val first = s.db.outbox().pending(pds.did.value).first().id
        s.outbox.drain { it.id == first }

        assertFalse(s.uploads().cancel(uri.rkey!!))
        assertTrue(s.db.outbox().pending(pds.did.value, uri.rkey!!).isNotEmpty())
    }

    @Test
    fun aWriteCancelledDuringADrainIsSkipped() = runTest {
        val s = pds.session()
        pds.pdsUnreachable = true
        val first = s.activities.publish(draft("First"))
        val second = s.activities.publish(draft("Second"))
        pds.pdsUnreachable = false
        var cancelled = false
        pds.onRequest = { if (!cancelled) cancelled = s.uploads().cancel(second.rkey!!) }

        s.activities.sync()

        assertTrue(cancelled)
        assertTrue(sentFor(first).isNotEmpty())
        assertEquals(emptyList(), sentFor(second), "the drain listed it before the cancel, and skipped it")
    }

    @Test
    fun aRefusedActivityCanBeCancelled() = runTest {
        val s = pds.session()
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        val uri = s.activities.publish(draft())

        assertTrue(s.uploads().cancel(uri.rkey!!))
        assertEquals(emptyList(), s.rejected.changes.first())
    }

    @Test
    fun cancellingTheRestOfAnImportKeepsWhatStarted() = runTest {
        val s = pds.session()
        val uploads = s.uploads()
        pds.pdsUnreachable = true
        s.activities.startImport("3kbatchaaaaaa", UploadSource.Export(listOf("Strava")))
        val uris =
            s.activities.publishBatch(
                flowOf(draft("One", "3kbatchaaaaaa"), draft("Two", "3kbatchaaaaaa"), draft("Three", "3kbatchaaaaaa")),
                drain = false,
            )
        pds.pdsUnreachable = false
        val first = s.db.outbox().pending(pds.did.value, uris.first().rkey!!).first().id
        s.outbox.drain { it.id == first }

        assertEquals(2, uploads.cancelRest("3kbatchaaaaaa"))
        s.activities.sync()

        assertEquals(listOf("One"), uploads.queue.first().imports.single().finished.map { it.title })
        uris.drop(1).forEach { assertEquals(emptyList(), sentFor(it)) }
    }

    @Test
    @Suppress("InjectDispatcher") // A real-time wait for work off the test's dispatcher.
    fun aCancelWhileAnActivityIsQueuedDropsAllOfIt() = runTest {
        val s = pds.session()
        pds.pdsUnreachable = true
        val rkey = "3kqueued22222"

        // Cancelled as soon as its first write is queued, while the rest of it may still be on the way.
        val save = launch { s.activities.publishBatch(flowOf(draft().copy(rkey = rkey)), drain = false) }
        while (s.db.outbox().pending(pds.did.value, rkey).isEmpty()) {
            yield()
            withContext(Dispatchers.Default) { delay(1) }
        }
        val cancelled = async { s.uploads().cancel(rkey) }
        save.join()

        assertTrue(cancelled.await())
        assertEquals(emptyList(), s.db.outbox().pending(pds.did.value, rkey), "the cancel came after every write, details and streams too")
        assertNull(s.db.uploads().live(pds.did.value, rkey))
    }

    @Test
    fun aConfirmedCancelFinishesWhenItsScreenCloses() = runTest {
        val s = pds.session()
        pds.pdsUnreachable = true
        val uri = s.activities.publish(draft())
        val claim = s.clients.pacing.claim

        // Waiting for the activity being sent when the screen that asked closes.
        claim.lock()
        val cancel = launch { s.uploads().cancel(uri.rkey!!) }
        testScheduler.runCurrent()
        cancel.cancel()
        claim.unlock()
        cancel.join()

        assertTrue(s.uploads().queue.first().isEmpty)
        assertEquals(emptyList(), s.db.outbox().pending(pds.did.value, uri.rkey!!))
    }

    /** A save of [total] activities under [batchId], the first [done] of them saved, still running. */
    private suspend fun FakeAthletePds.Session.plan(batchId: String, total: Int, done: Int) {
        val items =
            (0 until total).map { position ->
                ImportSaveItemEntity(batchId, position, position, 0, "[]", position, "3krkey$position", "{}", done = position < done)
            }
        db.importSaves().plan(ImportSaveEntity(batchId, pds.did.value, total, createdAt = 0, choicesJson = "{}"), emptyList(), items)
    }

    @Test
    fun cancellingTheRestOfAnImportStillSavingStopsItsSave() = runTest {
        val s = pds.session()
        val saves = testImportSaves(s.db)
        val uploads = UploadQueue(s.db, s.clients, s.rejected, Clock.System, saves)
        pds.pdsUnreachable = true
        s.activities.startImport("3kbatchaaaaaa", UploadSource.Export(listOf("Strava")), total = 4)
        s.plan("3kbatchaaaaaa", total = 4, done = 2)
        val uris = s.activities.publishBatch(flowOf(draft("One", "3kbatchaaaaaa"), draft("Two", "3kbatchaaaaaa")), drain = false)
        // A runner is on it: it stops before its next activity and drops the save itself.
        saves.started("3kbatchaaaaaa")

        assertEquals(2, uploads.cancelRest("3kbatchaaaaaa"))

        assertEquals(ImportSaveEntity.STATE_CANCELLED, s.db.importSaves().save("3kbatchaaaaaa")?.state)
        pds.pdsUnreachable = false
        s.activities.sync()
        uris.forEach { assertEquals(emptyList(), sentFor(it)) }
        assertNull(uploads.queue.first().imports.singleOrNull()?.save, "neither saving nor stopped")
    }

    @Test
    fun cancellingTheRestOfAnImportWhoseSaveIsntRunningEndsIt() = runTest {
        val s = pds.session()
        val uploads = s.uploads()
        pds.pdsUnreachable = true
        s.activities.startImport("3kbatchaaaaaa", UploadSource.Export(listOf("Strava")), total = 4)
        s.plan("3kbatchaaaaaa", total = 4, done = 1)
        s.activities.publishBatch(flowOf(draft("One", "3kbatchaaaaaa")), drain = false)

        assertEquals(1, uploads.cancelRest("3kbatchaaaaaa"))

        assertNull(s.db.importSaves().save("3kbatchaaaaaa"), "the save is dropped")
        assertNull(uploads.queue.first().imports.singleOrNull()?.save, "and the import isn't shown stopped")
    }
}
