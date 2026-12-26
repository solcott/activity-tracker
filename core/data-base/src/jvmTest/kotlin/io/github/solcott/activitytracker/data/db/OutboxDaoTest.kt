package io.github.solcott.activitytracker.data.db

import io.github.solcott.activitytracker.lexicon.Nsid
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** Rejected writes (data/outbox): what they hold back, and what the counts and the rejected list say. */
class OutboxDaoTest {
    private val did = "did:plc:alice"

    @Test
    fun aRejectedWriteHoldsBackOnlyItsRkey() = runTest {
        val dao = inMemoryDatabase().outbox()
        val activity = dao.insert(row(Nsid.FEED_ACTIVITY, "3kact", """{"title":"Morning ride"}"""))
        dao.insert(row(Nsid.FEED_ACTIVITY_DETAILS, "3kact"))
        dao.insert(row(Nsid.FEED_LIKE, "3klike"))
        dao.insert(row(Nsid.FEED_LIKE, "3kbob", did = "did:plc:bob"))
        assertEquals(3, dao.pendingCount(did).first())

        dao.markRejected(activity, at = 42, error = "XRPC 400 InvalidRecord")

        assertEquals(1, dao.pendingCount(did).first(), "the activity is rejected and its details are held; the like is still to send")
        val rejected = dao.rejected(did, Nsid.FEED_ACTIVITY).first().single()
        assertEquals(
            RejectedOutboxWrite(
                "3kact",
                "3kact",
                Nsid.FEED_ACTIVITY,
                "put",
                42,
                null,
                """{"title":"Morning ride"}""",
                lastError = "XRPC 400 InvalidRecord",
            ),
            rejected,
        )
        assertEquals(1, dao.pendingCount("did:plc:bob").first(), "another account's writes aren't held")
    }

    @Test
    fun aRefusedSettingHoldsBackOnlyItsOwnRecord() = runTest {
        val dao = inMemoryDatabase().outbox()
        val defaults = dao.insert(row(Nsid.ACTOR_ACTIVITY_DEFAULTS, "self"))
        dao.insert(row(Nsid.ACTOR_ACTIVITY_DEFAULTS, "self"))
        dao.insert(row(Nsid.ACTOR_CLUB_PREFS, "self"))
        dao.markRejected(defaults, at = 1, error = "refused")

        assertEquals(1, dao.pendingCount(did).first(), "the club choice isn't held by the defaults, though both are at rkey self")
        assertEquals(listOf("${Nsid.ACTOR_ACTIVITY_DEFAULTS}/self"), dao.rejected(did, Nsid.FEED_ACTIVITY).first().map { it.holdKey })
        assertEquals(2, dao.pendingHeld(did, "${Nsid.ACTOR_ACTIVITY_DEFAULTS}/self").size)
    }

    @Test
    fun aRejectedDetailsWriteNamesItsQueuedActivity() = runTest {
        val dao = inMemoryDatabase().outbox()
        dao.insert(row(Nsid.FEED_ACTIVITY, "3kact", """{"title":"Old"}"""))
        dao.insert(row(Nsid.FEED_ACTIVITY, "3kact", """{"title":"New"}"""))
        val details = dao.insert(row(Nsid.FEED_ACTIVITY_DETAILS, "3kact"))
        dao.markRejected(details, at = 1, error = "refused")

        assertEquals("""{"title":"New"}""", dao.rejected(did, Nsid.FEED_ACTIVITY).first().single().activityJson)
    }

    @Test
    fun clearingAndDeletingAGroup() = runTest {
        val dao = inMemoryDatabase().outbox()
        val activity = dao.insert(row(Nsid.FEED_ACTIVITY, "3kact"))
        dao.insert(row(Nsid.FEED_ACTIVITY_DETAILS, "3kact"), OutboxBlobEntity("shared", did, byteArrayOf(1), "application/octet-stream"))
        dao.insert(row(Nsid.FEED_LIKE, "3klike"))
        dao.markRejected(activity, at = 1, error = "refused")

        dao.clearRejected(did, "3kact")
        assertEquals(3, dao.pendingCount(did).first())
        assertEquals(emptyList(), dao.rejected(did, Nsid.FEED_ACTIVITY).first())

        dao.deleteGroup(did, "3kact")
        assertEquals(listOf("3klike"), dao.pending(did).map { it.rkey })
        assertEquals(emptyList(), dao.blobs(), "the group's shared blob goes with it")
    }

    @Test
    fun aWritesFileIsKeptApartAndReadOnItsOwn() = runTest {
        val dao = inMemoryDatabase().outbox()
        val track = dao.insert(trackRow("3kact"), byteArrayOf(1, 2, 3))
        dao.insert(row(Nsid.FEED_ACTIVITY, "3kact"))
        dao.insert(row(Nsid.FEED_LIKE, "3klike"))

        val listed = dao.pending(did)
        assertEquals("track", listed.first().blobField)
        assertContentEquals(byteArrayOf(1, 2, 3), dao.inlineBlob(track))
        assertEquals(null, dao.inlineBlob(listed.last().id))
        assertEquals(listOf(Nsid.FEED_ACTIVITY_TRACK, Nsid.FEED_ACTIVITY), dao.pending(did, "3kact").map { it.collection })
    }

    @Test
    fun aWritesFileGoesWithItHoweverItIsDeleted() = runTest {
        val db = inMemoryDatabase()
        val dao = db.outbox()
        suspend fun queued(rkey: String) = dao.insert(trackRow(rkey), byteArrayOf(1))
        val kept = queued("3kkept")
        val gone = listOf("3kdelete", "3ksent", "3kdropped", "3kgroup", "3kcancel").associateWith { queued(it) }

        dao.delete(gone.getValue("3kdelete"))
        db.uploads().sent(gone.getValue("3ksent"), did, "3ksent", at = 1)
        db.uploads().dropped(gone.getValue("3kdropped"), did, "3kdropped", at = 1)
        dao.deleteGroup(did, "3kgroup")
        db.uploads().cancel(did, "3kcancel")

        assertEquals(gone.mapValues { null }, gone.mapValues { (_, id) -> dao.inlineBlob(id)?.size })
        assertEquals(1, dao.inlineBlob(kept)?.size)
        db.uploads().discardAll(did)
        assertEquals(null, dao.inlineBlob(kept))
    }

    private fun trackRow(rkey: String) = row(Nsid.FEED_ACTIVITY_TRACK, rkey).copy(blobMimeType = "application/gpx+xml", blobField = "track")

    private fun row(collection: String, rkey: String, json: String = "{}", did: String = this.did) =
        OutboxEntity(did = did, operation = "put", collection = collection, rkey = rkey, recordJson = json, createdAt = 0)
}
