package io.github.solcott.activitytracker.data.profile

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.listOwn
import io.github.solcott.activitytracker.data.activity.undoingOnFailure
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.community.AiPreference
import io.github.solcott.activitytracker.lexicon.community.AiPreferenceRecord
import io.github.solcott.activitytracker.lexicon.community.AiPreferenceScope
import io.github.solcott.activitytracker.lexicon.community.AiPreferenceSet
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import io.github.solcott.activitytracker.lexicon.keepingUnknown
import io.github.solcott.dataresult.Outcome
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The public data athletes write in the app, by collection: what an AI preference set here covers (profile/ai-preference). Each gets a
 * record of its own, so a use is declared per collection and never for the whole account.
 */
object AiPreferenceCollections {
    val all: List<String> =
        listOf(
            Nsid.FEED_ACTIVITY,
            Nsid.FEED_POST,
            Nsid.FEED_COMMENT,
            Nsid.FEED_SEGMENT,
            Nsid.FEED_TRAIL_REPORT,
            Nsid.FEED_SITE_REPORT,
            Nsid.FEED_ROUTE,
            Nsid.GEAR_ITEM,
            Nsid.GOAL_GOAL,
        )

    /** The key the app writes [collection]'s record at: the collection's NSID, so a repeat replaces it. */
    fun rkeyOf(collection: String): String = collection
}

/**
 * The athlete's AI preference (profile/ai-preference): public `community.lexicon.preference.ai` records in their repo, one per collection
 * in [AiPreferenceCollections] scoped to it, written and deleted through the outbox (data/outbox). The account-wide record at `self`
 * belongs to whichever app wrote it: this one only reads it, and never writes, changes or deletes it. Until this session's change is sent,
 * [preferences] answers it, so the page shows it at once.
 */
@SingleIn(SessionScope::class)
@Inject
class AiPreferenceRepository(
    private val clients: SessionClients,
    private val writer: OutboxWriter,
    private val outbox: OutboxProcessor,
    private val clock: Clock,
) {
    private val mutex = Mutex()

    /** This session's last choice: the uses written, or [Pending.Cleared] for No preference; null when it changed nothing. */
    private var pending: Pending? = null

    /** The last [preferences] read, with this session's change laid over it; null until one is read (the Settings row's summary). */
    val current: StateFlow<AiPreferences?>
        field = MutableStateFlow<AiPreferences?>(null)

    /** What the athlete's repo says, with this session's change laid over it. A failed read throws. */
    suspend fun preferences(): AiPreferences = read().also { current.value = it }

    private suspend fun read(): AiPreferences {
        val stored = clients.listOwn(Nsid.AI_PREFERENCE, place = null)
        val records = stored.mapNotNull { (rkey, json) -> AtJson.decodeOrNull(AiPreferenceRecord.serializer(), json)?.let { rkey to it } }
        val accountWide = records.firstOrNull { (rkey, record) -> rkey == SELF && record.scope is AiPreferenceScope.Global }?.second
        val shown = accountWide?.preferences?.uses()
        return when (val change = pending) {
            is Pending.Saved -> AiPreferences(ours = change.uses, accountWide = shown)
            Pending.Cleared -> AiPreferences(accountWide = shown)
            null -> ours(records).copy(accountWide = shown)
        }
    }

    /** [preferences], for a screen's load. */
    fun preferencesOutcome(): Flow<Outcome<AiPreferences>> = outcomeFlow { preferences() }

    /**
     * Sets every collection's record to [uses] (a use left null is left out of the records), or deletes them for No preference when [uses]
     * is null or answers nothing. A record another app wrote at the same key keeps the fields this app doesn't know.
     */
    suspend fun set(uses: AiUses?) {
        val chosen = uses?.takeUnless { it.isEmpty }
        mutex.withLock {
            val previous = pending
            val shownBefore = current.value
            pending = chosen?.let(Pending::Saved) ?: Pending.Cleared
            current.value = (shownBefore ?: AiPreferences()).copy(ours = chosen, varies = false)
            undoingOnFailure({
                pending = previous
                current.value = shownBefore
            }) {
                if (chosen == null) {
                    AiPreferenceCollections.all.forEach { writer.delete(Nsid.AI_PREFERENCE, AiPreferenceCollections.rkeyOf(it)) }
                } else {
                    val now = clock.now()
                    val before = runCatchingRead()
                    AiPreferenceCollections.all.forEach { collection ->
                        val rkey = AiPreferenceCollections.rkeyOf(collection)
                        val built =
                            AiPreferenceRecord(
                                updatedAt = now,
                                scope = AiPreferenceScope.Collection(collection = collection),
                                preferences = chosen.toSet(now),
                            )
                        val record = AtJson.keepingUnknown(AiPreferenceRecord.serializer(), built, before[rkey])
                        writer.put(Nsid.AI_PREFERENCE, rkey, AiPreferenceRecord.serializer(), record)
                    }
                }
            }
        }
        outbox.drain()
    }

    /**
     * Forgets this session's change, since a refused write of it was discarded: the repo's records answer again. [current] is read again
     * now, or left unread when that fails.
     */
    suspend fun discarded() {
        mutex.withLock {
            pending = null
            current.value = runSuspendCatching { read() }.getOrNull()
        }
    }

    /** The records at the app's keys as stored, to keep what other apps added to them; none when the read fails (offline). */
    private suspend fun runCatchingRead(): Map<String, AiPreferenceRecord> = runSuspendCatching {
        clients.listOwn(Nsid.AI_PREFERENCE, place = null).mapNotNull { (rkey, json) ->
            AtJson.decodeOrNull(AiPreferenceRecord.serializer(), json)?.let { rkey to it }
        }
    }
        .getOrDefault(emptyList())
        .toMap()

    /** The uses the app's collections declare: per collection its record at the app's key, else the latest another app wrote for it. */
    private fun ours(records: List<Pair<String, AiPreferenceRecord>>): AiPreferences {
        val byCollection =
            AiPreferenceCollections.all.associateWith { collection ->
                val scoped = records.filter { (_, r) -> (r.scope as? AiPreferenceScope.Collection)?.collection == collection }
                (scoped.firstOrNull { (rkey, _) -> rkey == AiPreferenceCollections.rkeyOf(collection) }
                        ?: scoped.maxByOrNull { it.second.updatedAt })
                    ?.second
                    ?.preferences
                    ?.uses()
            }
        val answers = byCollection.values.toSet()
        return when {
            answers == setOf(null) -> AiPreferences()
            answers.size == 1 -> AiPreferences(ours = answers.single())
            else -> AiPreferences(ours = byCollection.values.firstNotNullOfOrNull { it }, varies = true)
        }
    }

    private sealed interface Pending {
        data class Saved(val uses: AiUses) : Pending

        data object Cleared : Pending
    }

    private companion object {
        /** The account-wide record's key, which the app never writes. */
        const val SELF = "self"
    }
}

private fun AiPreferenceSet.uses(): AiUses =
    AiUses(
        training = training?.allow,
        inference = inference?.allow,
        syntheticContent = syntheticContent?.allow,
        embedding = embedding?.allow,
    )

private fun AiUses.toSet(now: Instant): AiPreferenceSet =
    AiPreferenceSet(
        training = training?.let { AiPreference(allow = it, updatedAt = now) },
        inference = inference?.let { AiPreference(allow = it, updatedAt = now) },
        syntheticContent = syntheticContent?.let { AiPreference(allow = it, updatedAt = now) },
        embedding = embedding?.let { AiPreference(allow = it, updatedAt = now) },
    )
