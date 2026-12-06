package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.BlockRecord
import io.github.solcott.activitytracker.lexicon.app.FollowApprovalRecord
import io.github.solcott.activitytracker.lexicon.app.FollowDeclineRecord
import io.github.solcott.activitytracker.lexicon.app.FollowRecord
import io.github.solcott.activitytracker.lexicon.app.GetBlocks
import io.github.solcott.activitytracker.lexicon.app.GetFollowRequests
import io.github.solcott.activitytracker.lexicon.app.GetFollowers
import io.github.solcott.activitytracker.lexicon.app.GetFollows
import io.github.solcott.activitytracker.lexicon.app.GetMutes
import io.github.solcott.activitytracker.lexicon.app.MuteRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The generated graph namespace's names (dev/lexicon-mirror): each record's encoded `$type` and each query's NSID is the app's named
 * constant, under [Nsid.NAMESPACE], so the lexicon ids and the namespace the hand-written names use can't part.
 */
class GraphNsidTest {
    private val bob = Did("did:plc:bob")
    private val at = Instant.parse("2026-12-05T09:00:00Z")

    private fun <T> typeOf(serializer: KSerializer<T>, value: T): String? =
        AtJson.encodeToJsonElement(serializer, value).jsonObject["\$type"]?.jsonPrimitive?.content

    @Test
    fun recordsEncodeTheirNamedType() {
        assertEquals(Nsid.GRAPH_FOLLOW, typeOf(FollowRecord.serializer(), FollowRecord(bob, createdAt = at)))
        assertEquals(Nsid.GRAPH_FOLLOW_APPROVAL, typeOf(FollowApprovalRecord.serializer(), FollowApprovalRecord(bob, createdAt = at)))
        assertEquals(Nsid.GRAPH_FOLLOW_DECLINE, typeOf(FollowDeclineRecord.serializer(), FollowDeclineRecord(bob, createdAt = at)))
        assertEquals(Nsid.GRAPH_BLOCK, typeOf(BlockRecord.serializer(), BlockRecord(bob, createdAt = at)))
        assertEquals(Nsid.GRAPH_MUTE, typeOf(MuteRecord.serializer(), MuteRecord(bob, createdAt = at)))
    }

    @Test
    fun queriesUseTheirNamedNsid() {
        assertEquals(Nsid.GRAPH_GET_FOLLOWERS, GetFollowers.method.nsid)
        assertEquals(Nsid.GRAPH_GET_FOLLOWS, GetFollows.method.nsid)
        assertEquals(Nsid.GRAPH_GET_FOLLOW_REQUESTS, GetFollowRequests.method.nsid)
        assertEquals(Nsid.GRAPH_GET_BLOCKS, GetBlocks.method.nsid)
        assertEquals(Nsid.GRAPH_GET_MUTES, GetMutes.method.nsid)
    }

    @Test
    fun generatedNamesSitUnderTheNamespace() {
        val names =
            listOf(Nsid.GRAPH_FOLLOW, Nsid.GRAPH_FOLLOW_APPROVAL, Nsid.GRAPH_FOLLOW_DECLINE, Nsid.GRAPH_BLOCK, Nsid.GRAPH_MUTE) +
                listOf(
                    Nsid.GRAPH_GET_FOLLOWERS,
                    Nsid.GRAPH_GET_FOLLOWS,
                    Nsid.GRAPH_GET_FOLLOW_REQUESTS,
                    Nsid.GRAPH_GET_BLOCKS,
                    Nsid.GRAPH_GET_MUTES,
                )
        names.forEach { assertEquals("${Nsid.NAMESPACE}.graph", it.substringBeforeLast('.'), it) }
    }
}
