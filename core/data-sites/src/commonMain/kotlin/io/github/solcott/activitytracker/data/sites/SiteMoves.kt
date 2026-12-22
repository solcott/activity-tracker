package io.github.solcott.activitytracker.data.sites

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.StringKey
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.SessionOnce
import io.github.solcott.activitytracker.data.activity.OutboxOperation
import io.github.solcott.activitytracker.data.activity.OutboxPayloads
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.RejectedChange
import io.github.solcott.activitytracker.data.activity.applyWrites
import io.github.solcott.activitytracker.data.activity.listOwn
import io.github.solcott.activitytracker.data.activity.readOwnRepoRecord
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.DiveSiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.decodeAsSiteOrNull
import io.github.solcott.activitytracker.lexicon.app.withLocation
import io.github.solcott.activitytracker.lexicon.atproto.ApplyWrites
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** What a queued site move is to do (sites/site-moves): move the athlete's `feed.diveSite` at [rkey] to a `feed.site` under it. */
@Serializable internal data class SiteMovePayload(val rkey: String)

/**
 * Moves the signed-in athlete's dive sites to sites of kind dive (sites/site-moves), through the outbox (data/outbox). Once a session
 * [queueOncePerSession] lists the athlete's `feed.diveSite`s and queues a move for each one not queued already; each move ([apply]) reads
 * the dive site and the site under its rkey from the PDS, and writes in one `applyWrites` the site (every field kept, kind dive) and then
 * the dive site's delete, so the AppView takes it as a move and keeps its visits, names and Regulars under the new URI. A dive site is
 * never deleted unless the site is written beside it or already there, and a move that finds the dive site gone has nothing to do, so
 * running one again after any failure finishes it. Once every move is sent, the next session finds no dive site and queues nothing. A dive
 * site this app can't read is left as it is and never queued, so no session reads it again: the AppView still serves it as kind dive.
 */
@SingleIn(SessionScope::class)
@ContributesIntoMap(SessionScope::class)
@StringKey(SiteMoves.KIND)
@Inject
class SiteMoves(db: AppDatabase, private val clients: SessionClients, private val outbox: OutboxProcessor, clock: Clock, logger: Logger) :
    OutboxOperation {
    override val kind = KIND
    override val changeKind = RejectedChange.Kind.Other

    private val log = logger.withTag("SiteMoves")
    private val payloads = OutboxPayloads(db, clients.did.value, clock, KIND, SiteMovePayload.serializer())
    private val once = SessionOnce()

    /** Runs [queueMoves] the first time it's called in the session; later calls (a recomposed session) do nothing. */
    suspend fun queueOncePerSession() = once.run { queueMoves() }

    /**
     * Queues a move for each of the athlete's dive sites that decodes and has none queued, and sends what it can; returns the rkeys queued.
     * A failed listing queues nothing, and the next session lists again. Never throws but for cancellation.
     */
    suspend fun queueMoves(): List<String> {
        val listed =
            runSuspendCatching { clients.listOwn(Nsid.FEED_DIVE_SITE, place = null).filterValues(::readable).keys }
                .onFailure { log.w(it) { "Couldn't list dive sites to move" } }
                .getOrNull() ?: return emptyList()
        val queued = payloads.pending.first().map { it.rkey }.toSet()
        val rkeys = listed.filter { it !in queued }.sorted()
        for (rkey in rkeys) payloads.queue(Nsid.FEED_DIVE_SITE, rkey, SiteMovePayload(rkey))
        if (rkeys.isNotEmpty()) runSuspendCatching { outbox.drain() }.onFailure { log.w(it) { "Couldn't send site moves yet" } }
        return rkeys
    }

    override suspend fun apply(row: OutboxEntity) {
        val rkey = payloads.of(row).rkey
        // Gone: moved already (by this row's earlier attempt, or another device), or deleted. Either way there's nothing to move.
        val old = clients.readOwnRepoRecord(Nsid.FEED_DIVE_SITE, rkey)?.value ?: return
        val writes = buildList {
            if (clients.readOwnRepoRecord(Nsid.FEED_SITE, rkey) == null) {
                // A dive site this app can't read stays as it is: the AppView still serves it as kind dive.
                val site = siteOf(old) ?: return
                add(ApplyWrites.create(Nsid.FEED_SITE, rkey, AtJson.encodeToJsonElement(SiteRecord.serializer(), site)))
            }
            // The site goes first, so the dive site is deleted only beside it or after it.
            add(ApplyWrites.delete(Nsid.FEED_DIVE_SITE, rkey))
        }
        clients.applyWrites(writes)
    }

    private fun siteOf(value: JsonObject): SiteRecord? =
        DiveSiteRecord.decodeAsSiteOrNull(value)?.withLocation().also {
            if (it == null) log.w { "Dive site doesn't decode; left as it is" }
        }

    /** Whether a listed dive site decodes, so a move can write it; one that doesn't is left out of the listing. */
    private fun readable(value: JsonObject): Boolean =
        (DiveSiteRecord.decodeAsSiteOrNull(value) != null).also { if (!it) log.w { "Dive site doesn't decode; left as it is" } }

    companion object {
        const val KIND = "moveSite"
    }
}
