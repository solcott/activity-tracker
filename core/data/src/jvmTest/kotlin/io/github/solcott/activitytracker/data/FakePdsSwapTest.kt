package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.atproto.PutRecord
import io.github.solcott.activitytracker.lexicon.atproto.RepoErrors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The fake PDS's compare and swap, which conflict-aware saves are tested against (data/outbox). */
class FakePdsSwapTest {
    private val pds = FakeAthletePds().apply { contentCids = true }

    private suspend fun FakeAthletePds.Session.put(name: String, swap: Cid?) =
        clients.pds.procedure(
            PutRecord.method,
            PutRecord.Input(
                clients.did,
                Nsid.ACTOR_PROFILE,
                "self",
                buildJsonObject {
                    put("\$type", Nsid.ACTOR_PROFILE)
                    put("displayName", name)
                },
                swapRecord = swap,
            ),
        )

    @Test
    fun aSwapAppliesOnlyOverTheCidItNames() = runTest {
        val s = pds.session()
        val first = s.put("Alice", null)
        val second = s.put("Alice A.", first.cid)
        assertNotEquals(first.cid, second.cid, "a CID follows the record's value")

        val e = assertFailsWith<XrpcException> { s.put("Al", first.cid) }
        assertEquals(RepoErrors.INVALID_SWAP, e.error)
    }
}
