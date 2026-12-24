package io.github.solcott.activitytracker.data.profile

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.applyWrites
import io.github.solcott.activitytracker.data.activity.requireSpacesFor
import io.github.solcott.activitytracker.data.activity.selfSpace
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.readPages
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.FollowApprovalRecord
import io.github.solcott.activitytracker.lexicon.app.FollowDeclineRecord
import io.github.solcott.activitytracker.lexicon.app.GetFollowRequests
import io.github.solcott.activitytracker.lexicon.app.GetFollowers
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.rkey
import io.github.solcott.activitytracker.lexicon.atproto.ApplyWrites
import io.github.solcott.activitytracker.lexicon.atproto.ListRecords
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.pageOf
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * The signed-in athlete's answers to follow requests, while their `followPolicy` is approve. Approvals are public records in their repo,
 * keyed by the follower's DID; declines live only in their `self` tier space, so the AppView never learns of them and [followRequests]
 * splits them off itself. Turning approval on is a profile save ([ProfileRepository.save]), whose executor approves the current followers
 * first. Answers are queued in the outbox ([writer]) and sent by it: an answer refused there waits in the upload queue.
 */
@SingleIn(SessionScope::class)
@Inject
class FollowRequestsRepository(private val clients: SessionClients, private val writer: OutboxWriter, private val clock: Clock) {

    private val tiers = clients.tiers

    /**
     * The requests the athlete approved or declined in this session, on any screen: none of them waits any more, though the AppView lists
     * an approved one until it catches up.
     */
    val answered: StateFlow<Set<Did>>
        field = MutableStateFlow(emptySet())

    /**
     * Everyone asking to follow the signed-in athlete, split into [FollowRequests.pending] and the ones they [FollowRequests.declined].
     * Reads up to [MAX_PAGES] pages, since the AppView can't leave declines out (they're private to the athlete's own space).
     */
    suspend fun followRequests(): FollowRequests {
        val declined =
            try {
                tiers.declined()
            } catch (e: XrpcException) {
                if (e.error != SpaceErrors.SCOPE_MISSING) throw e
                null
            }
        val all =
            readPages(MAX_PAGES) { cursor ->
                val page = clients.appView.query(GetFollowRequests.method, GetFollowRequests.Params(PAGE_SIZE, cursor = cursor))
                pageOf(page.requests, page.cursor)
            }
        val (declinedRequests, pending) = all.items.distinctBy { it.did }.partition { it.did in declined.orEmpty() }
        return FollowRequests(pending, declinedRequests, truncated = all.truncated, needsSignIn = declined == null)
    }

    /** [followRequests] as a stream ([outcomeFlow]): [FollowRequests.needsSignIn] stays on the answer, never a failure. */
    fun followRequestsOutcome(): Flow<Outcome<FollowRequests>> = outcomeFlow { followRequests() }

    /** Whether the athlete can approve or decline [did]: its records are keyed by the DID, which must be a valid record key. */
    fun canAnswer(did: Did): Boolean = isRecordKey(did)

    /**
     * Approves [did]'s follow, and forgets the athlete's decline of them when they were [declined] and this session can write declines. The
     * approval wins either way: a follower no longer pending never shows as declined, so a decline left behind is only stale.
     */
    suspend fun approve(did: Did, declined: Boolean = false) {
        val rkey = FollowApprovalRecord.rkey(did)
        writer.put(Nsid.GRAPH_FOLLOW_APPROVAL, rkey, FollowApprovalRecord.serializer(), FollowApprovalRecord(did, createdAt = clock.now()))
        if (declined && clients.canWriteToSpaces(Nsid.GRAPH_FOLLOW_DECLINE)) {
            writer.delete(Nsid.GRAPH_FOLLOW_DECLINE, FollowDeclineRecord.rkey(did), clients.selfSpace)
        }
        answered.update { it + did }
    }

    /**
     * Declines [did]'s follow request, privately: the decline lives only in the athlete's `self` space, which the outbox creates first if
     * need be. Refused before anything is queued when this session can't write declines there.
     */
    suspend fun decline(did: Did) {
        clients.requireSpacesFor(Visibility.SELF, Nsid.GRAPH_FOLLOW_DECLINE)
        val rkey = FollowDeclineRecord.rkey(did)
        writer.put(
            Nsid.GRAPH_FOLLOW_DECLINE,
            rkey,
            FollowDeclineRecord.serializer(),
            FollowDeclineRecord(did, createdAt = clock.now()),
            space = clients.selfSpace,
        )
        answered.update { it + did }
    }

    /** Removes [did] from the athlete's followers by deleting their approval, so their follow waits for approval again. */
    suspend fun removeFollower(did: Did) {
        writer.delete(Nsid.GRAPH_FOLLOW_APPROVAL, FollowApprovalRecord.rkey(did))
        answered.update { it - did }
    }

    private companion object {
        const val MAX_PAGES = 5
    }
}

/**
 * The signed-in athlete's follow requests. [truncated]: there were more than were read. [needsSignIn]: the session predates the decline
 * collection, so declines couldn't be read and everyone shows as [pending].
 */
data class FollowRequests(
    val pending: List<ProfileViewBasic>,
    val declined: List<ProfileViewBasic>,
    val truncated: Boolean = false,
    val needsSignIn: Boolean = false,
)

/** atproto's record key syntax. */
private val RKEY = Regex("^[A-Za-z0-9._:~-]{1,512}$")

private const val PAGE_SIZE = 100

private fun isRecordKey(did: Did): Boolean = RKEY.matches(did.value)

/**
 * Approves everyone who follows the athlete now, before their policy turns to approve: under an open policy every follow counts, so that's
 * all of their followers. Approvals that already exist are skipped, so a retry after a failure writes only the rest.
 */
internal suspend fun approveCurrentFollowers(clients: SessionClients, clock: Clock) {
    val current = readPages { cursor ->
        val page = clients.appView.query(GetFollowers.method, GetFollowers.Params(clients.did.value, cursor = cursor))
        pageOf(page.followers, page.cursor)
    }
        .items
        .mapTo(mutableSetOf()) { it.did }
    val approved = readPages { cursor ->
        val page =
            clients.pds.query(ListRecords.method, ListRecords.Params(clients.did.value, Nsid.GRAPH_FOLLOW_APPROVAL, PAGE_SIZE, cursor))
        pageOf(page.records, page.cursor)
    }
        .items
        .mapNotNullTo(mutableSetOf()) { it.uri.rkey }
    val now = clock.now()
    val writes =
        current
            .filter { isRecordKey(it) && FollowApprovalRecord.rkey(it) !in approved }
            .map { follower ->
                ApplyWrites.create(
                    Nsid.GRAPH_FOLLOW_APPROVAL,
                    FollowApprovalRecord.rkey(follower),
                    AtJson.encodeToJsonElement(FollowApprovalRecord.serializer(), FollowApprovalRecord(follower, createdAt = now)),
                )
            }
    clients.applyWrites(writes)
}
