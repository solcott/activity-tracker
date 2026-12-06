package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.BlockRecord
import io.github.solcott.activitytracker.lexicon.app.CheckDiveSites
import io.github.solcott.activitytracker.lexicon.app.CheckSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.FinishSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.FollowApprovalRecord
import io.github.solcott.activitytracker.lexicon.app.FollowDeclineRecord
import io.github.solcott.activitytracker.lexicon.app.FollowRecord
import io.github.solcott.activitytracker.lexicon.app.GearAutoAssignRecord
import io.github.solcott.activitytracker.lexicon.app.GearCollectionRecord
import io.github.solcott.activitytracker.lexicon.app.GearItemRecord
import io.github.solcott.activitytracker.lexicon.app.GetActorGear
import io.github.solcott.activitytracker.lexicon.app.GetBlocks
import io.github.solcott.activitytracker.lexicon.app.GetFollowRequests
import io.github.solcott.activitytracker.lexicon.app.GetFollowers
import io.github.solcott.activitytracker.lexicon.app.GetFollows
import io.github.solcott.activitytracker.lexicon.app.GetGear
import io.github.solcott.activitytracker.lexicon.app.GetGearActivities
import io.github.solcott.activitytracker.lexicon.app.GetHandoffs
import io.github.solcott.activitytracker.lexicon.app.GetModerationRole
import io.github.solcott.activitytracker.lexicon.app.GetMutes
import io.github.solcott.activitytracker.lexicon.app.GetRiddenSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLines
import io.github.solcott.activitytracker.lexicon.app.GetSubject
import io.github.solcott.activitytracker.lexicon.app.MuteRecord
import io.github.solcott.activitytracker.lexicon.app.PutSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.SearchPlaces
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The generated namespaces' names (graph, gear, importer, moderation and place) (dev/lexicon-mirror): each record's encoded `$type` and
 * each query's NSID is the app's named constant, under [Nsid.NAMESPACE], so the lexicon ids and the namespace the hand-written names use
 * can't part.
 */
class GeneratedNsidTest {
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

    @Test
    fun smallNamespacesUseTheirNamedNsids() {
        assertEquals(Nsid.GEAR_ITEM, GearItemRecord.TYPE)
        assertEquals(Nsid.GEAR_AUTO_ASSIGN, GearAutoAssignRecord.TYPE)
        assertEquals(Nsid.GEAR_COLLECTION, GearCollectionRecord.TYPE)
        assertEquals(Nsid.GEAR_GET_GEAR, GetGear.method.nsid)
        assertEquals(Nsid.GEAR_GET_ACTOR_GEAR, GetActorGear.method.nsid)
        assertEquals(Nsid.GEAR_GET_GEAR_ACTIVITIES, GetGearActivities.method.nsid)
        assertEquals(Nsid.IMPORTER_PUT_SEGMENT_CANDIDATES, PutSegmentCandidates.method.nsid)
        assertEquals(Nsid.IMPORTER_FINISH_SEGMENT_CANDIDATES, FinishSegmentCandidates.method.nsid)
        assertEquals(Nsid.IMPORTER_GET_RIDDEN_SEGMENT_CANDIDATES, GetRiddenSegmentCandidates.method.nsid)
        assertEquals(Nsid.IMPORTER_CHECK_SEGMENT_CANDIDATES, CheckSegmentCandidates.method.nsid)
        assertEquals(Nsid.IMPORTER_CHECK_DIVE_SITES, CheckDiveSites.method.nsid)
        assertEquals(Nsid.IMPORTER_GET_HANDOFFS, GetHandoffs.method.nsid)
        assertEquals(Nsid.IMPORTER_GET_SEGMENT_LINES, GetSegmentLines.method.nsid)
        assertEquals(Nsid.MODERATION_GET_SUBJECT, GetSubject.method.nsid)
        assertEquals(Nsid.MODERATION_GET_ROLE, GetModerationRole.method.nsid)
        assertEquals(Nsid.PLACE_SEARCH_PLACES, SearchPlaces.method.nsid)
        val byNamespace =
            mapOf(
                "gear" to
                    listOf(
                        Nsid.GEAR_ITEM,
                        Nsid.GEAR_AUTO_ASSIGN,
                        Nsid.GEAR_COLLECTION,
                        Nsid.GEAR_GET_GEAR,
                        Nsid.GEAR_GET_ACTOR_GEAR,
                        Nsid.GEAR_GET_GEAR_ACTIVITIES,
                    ),
                "importer" to
                    listOf(
                        Nsid.IMPORTER_PUT_SEGMENT_CANDIDATES,
                        Nsid.IMPORTER_FINISH_SEGMENT_CANDIDATES,
                        Nsid.IMPORTER_GET_RIDDEN_SEGMENT_CANDIDATES,
                        Nsid.IMPORTER_CHECK_SEGMENT_CANDIDATES,
                        Nsid.IMPORTER_CHECK_DIVE_SITES,
                        Nsid.IMPORTER_GET_HANDOFFS,
                        Nsid.IMPORTER_GET_SEGMENT_LINES,
                    ),
                "moderation" to listOf(Nsid.MODERATION_GET_SUBJECT, Nsid.MODERATION_GET_ROLE),
                "place" to listOf(Nsid.PLACE_SEARCH_PLACES),
            )
        byNamespace.forEach { (namespace, names) ->
            names.forEach { assertEquals("${Nsid.NAMESPACE}.$namespace", it.substringBeforeLast('.'), it) }
        }
    }
}
