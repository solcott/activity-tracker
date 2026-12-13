package io.github.solcott.activitytracker.appview.sync

import io.github.solcott.activitytracker.appview.api.PdsLookup
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.BskyBlockBackfillFailures
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.BskyProfileIndex
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.ops.ErrorSummary
import io.github.solcott.activitytracker.appview.ops.WorkerHandle
import io.github.solcott.activitytracker.appview.ops.doublingPause
import io.github.solcott.activitytracker.appview.ops.everyRound
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.atproto.GetRecord
import io.github.solcott.activitytracker.lexicon.atproto.ListRecords
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.delay
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert
import org.slf4j.LoggerFactory

/**
 * Indexes the `app.bsky.graph.block` records athletes already had before the AppView knew them, which Jetstream will never resend: each
 * actor whose `bsky_blocks_synced_at` is null (new ones, and everyone indexed before blocks existed) has their repo's blocks listed from
 * their PDS and indexed like Jetstream's, then is stamped. Later blocks arrive through Jetstream. Likewise their `app.bsky.actor.profile`'s
 * self-labels (profile/signed-out-visibility), read once while `bsky_profile_synced_at` is null, which [BskyProfileIndex] stamps. A failing
 * actor is retried after a pause doubling from [RETRY_AFTER] to [MAX_RETRY_AFTER] with each failure, kept with its last error in
 * `bsky_block_backfill_failures`, so a restart keeps it (graph/blocks), without holding up the others or indexing.
 */
class BskyBlockBackfill(
    private val db: Database,
    private val indexer: Indexer,
    private val http: HttpClient,
    private val pds: PdsLookup,
    private val clock: Clock = Clock.System,
) {
    private val log = LoggerFactory.getLogger(BskyBlockBackfill::class.java)

    /** Runs until cancelled, backfilling a batch of actors every [POLL_INTERVAL] and reporting each round to [worker]. */
    suspend fun run(worker: WorkerHandle = WorkerHandle.None): Nothing {
        worker.everyRound(log, "Reading the actors due for a Bluesky block backfill", { delay(POLL_INTERVAL) }) { runDue() }
    }

    /** Backfills every actor that is due, one at a time. Exposed for tests. */
    suspend fun runDue() {
        val now = clock.now().toEpochMilliseconds()
        // Actors backing off are left out of the query, so they never crowd the others out of a batch.
        val due = db.tx {
            Actors.join(BskyBlockBackfillFailures, JoinType.LEFT, Actors.did, BskyBlockBackfillFailures.did)
                .select(Actors.did, BskyBlockBackfillFailures.failures)
                .where {
                    (Actors.bskyBlocksSyncedAt.isNull() or Actors.bskyProfileSyncedAt.isNull()) and
                        (BskyBlockBackfillFailures.nextAttemptAt.isNull() or (BskyBlockBackfillFailures.nextAttemptAt lessEq now))
                }
                .limit(BATCH)
                .map { it[Actors.did] to (it.getOrNull(BskyBlockBackfillFailures.failures) ?: 0) }
        }
        for ((did, failures) in due) {
            try {
                backfillOne(Did(did), failures)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                // Recorded by backfillOne; the next actor goes on.
            }
        }
    }

    /**
     * Backfills [did]'s Bluesky blocks now, whether or not they were backfilled before or are backing off (admin/account-tools), recording
     * the outcome as [runDue] does, and returns how many blocks it put. Throws after recording a failure; throws [NotIndexedException],
     * recording nothing, when [did] has no `actors` row.
     */
    suspend fun backfillNow(did: Did): Int {
        val failures =
            db.tx {
                if (Actors.select(Actors.did).where { Actors.did eq did.value }.empty()) null
                else
                    BskyBlockBackfillFailures.select(BskyBlockBackfillFailures.failures)
                        .where { BskyBlockBackfillFailures.did eq did.value }
                        .singleOrNull()
                        ?.get(BskyBlockBackfillFailures.failures) ?: 0
            } ?: throw NotIndexedException(did)
        return backfillOne(did, failures, everything = true)
    }

    /**
     * One actor's backfill: on success clears its failure row (each part stamps itself once read); on failure records [failures] + 1 with
     * the doubled pause, then rethrows. Returns the blocks put.
     */
    private suspend fun backfillOne(did: Did, failures: Int, everything: Boolean = false): Int =
        try {
            val put = backfill(did, everything)
            db.tx { BskyBlockBackfillFailures.deleteWhere { BskyBlockBackfillFailures.did eq did.value } }
            put
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            val pause = pauseAfter(failures + 1)
            log.info("Backfilling {}'s Bluesky blocks failed; retrying in {}: {}", did.value, pause, e.message)
            db.tx {
                BskyBlockBackfillFailures.upsert {
                    it[BskyBlockBackfillFailures.did] = did.value
                    it[BskyBlockBackfillFailures.failures] = failures + 1
                    it[lastError] = ErrorSummary.of(e)
                    it[nextAttemptAt] = (clock.now() + pause).toEpochMilliseconds()
                }
            }
            throw e
        }

    /**
     * Reads [did]'s Bluesky profile's self-labels from their PDS ([BskyProfileIndex]), when not read yet, and lists their Bluesky blocks
     * and indexes each, when not listed yet, or both again with [everything]; returns how many blocks were put.
     */
    private suspend fun backfill(did: Did, everything: Boolean): Int {
        val (blocksSynced, profileSynced) =
            db.tx {
                Actors.select(Actors.bskyBlocksSyncedAt, Actors.bskyProfileSyncedAt)
                    .where { Actors.did eq did.value }
                    .singleOrNull()
                    ?.let { (it[Actors.bskyBlocksSyncedAt] != null) to (it[Actors.bskyProfileSyncedAt] != null) } ?: (false to false)
            }
        val host = pds.pdsFor(did) ?: error("no PDS for $did")
        val put = if (blocksSynced && !everything) 0 else backfillBlocks(host, did)
        if (everything || !profileSynced) backfillProfile(host, did)
        return put
    }

    /** Reads [did]'s `app.bsky.actor.profile/self` from [host]: its label is set or cleared, and none clears it. */
    private suspend fun backfillProfile(host: String, did: Did) {
        val response =
            http.get("$host/xrpc/${GetRecord.method.nsid}") {
                parameter("repo", did.value)
                parameter("collection", Nsid.BSKY_ACTOR_PROFILE)
                parameter("rkey", BskyProfileIndex.RKEY)
            }
        val body = response.bodyAsText()
        when {
            response.status == HttpStatusCode.OK ->
                indexer.bskyProfiles.put(did, AtJson.decodeFromString(GetRecord.Output.serializer(), body).value)
            // An account with no Bluesky profile has no label.
            response.status == HttpStatusCode.BadRequest && "RecordNotFound" in body -> indexer.bskyProfiles.clear(did)
            else -> error("getRecord answered ${response.status}")
        }
    }

    /** Lists [did]'s Bluesky blocks from [host] and indexes each; returns how many were put. */
    private suspend fun backfillBlocks(host: String, did: Did): Int {
        var put = 0
        var cursor: String? = null
        do {
            val response =
                http.get("$host/xrpc/${ListRecords.method.nsid}") {
                    parameter("repo", did.value)
                    parameter("collection", Nsid.BSKY_GRAPH_BLOCK)
                    parameter("limit", PAGE)
                    cursor?.let { parameter("cursor", it) }
                }
            check(response.status == HttpStatusCode.OK) { "listRecords answered ${response.status}" }
            val page = AtJson.decodeFromString(ListRecords.Output.serializer(), response.bodyAsText())
            page.records.forEach { record -> record.uri.rkey?.let { if (indexer.bskyBlocks.put(did, it, record.value)) put++ } }
            cursor = page.cursor?.takeIf { page.records.isNotEmpty() }
        } while (cursor != null)
        // Stamped as soon as the blocks are read, so a profile read failing after them doesn't list them again.
        db.tx { Actors.update({ Actors.did eq did.value }) { it[bskyBlocksSyncedAt] = clock.now().toEpochMilliseconds() } }
        return put
    }

    private companion object {
        val POLL_INTERVAL = 1.minutes
        val RETRY_AFTER = 10.minutes
        val MAX_RETRY_AFTER = 1.days
        const val BATCH = 50
        const val MAX_DOUBLINGS = 20

        /** The pause after an actor's [failures]th failure in a row: [RETRY_AFTER], doubling each time, at most [MAX_RETRY_AFTER]. */
        fun pauseAfter(failures: Int) = doublingPause(RETRY_AFTER, failures - 1, MAX_DOUBLINGS, MAX_RETRY_AFTER)

        const val PAGE = 100
    }
}

/** The account has no `actors` row, so there is nothing of it to repair. */
class NotIndexedException(val did: Did) : Exception("$did isn't indexed")
