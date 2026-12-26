package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.xrpc.RateLimit
import io.github.solcott.activitytracker.data.account.getOrPut
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.Serializable

/**
 * Each account's upload pacing, app-wide (data/outbox): a background job's session and the app's are separate session graphs, and they
 * share one [AccountPacing] so only one drains at a time and both honour the same pause. On the web each browser tab has its own, kept in
 * step through [AppTabs].
 */
@SingleIn(AppScope::class)
@Inject
@OptIn(ExperimentalAtomicApi::class)
class OutboxPacing(private val tabs: AppTabs = OneTab) {
    private val accounts = AtomicReference(emptyMap<Did, AccountPacing>())

    fun of(did: Did): AccountPacing = accounts.getOrPut(did) { AccountPacing(did, tabs) }
}

/**
 * One account's drain lock, the PDS's stated [rateLimits], and the pauses it set. With several browser tabs open, one of them uploads
 * ([takeTurnsUploading]), and they tell each other what changed ([shareWithTabs]).
 */
@Suppress("TooManyFunctions") // The pauses, and what the browser's tabs agree on.
class AccountPacing internal constructor(private val did: Did, private val tabs: AppTabs = OneTab) {
    /** Held by every drain of this account, whichever session runs it. */
    val lock = Mutex()

    /**
     * Held briefly to start sending a write, or to cancel one (data/upload-queue): the drain re-checks the write is still queued and marks
     * its rkey [sending] under it, so a cancel either drops all of an activity's writes before one goes, or is refused.
     */
    val claim = Mutex()

    /** The rkey whose write is being sent now, if any. Set under [claim]. */
    val sending: StateFlow<String?>
        field = MutableStateFlow<String?>(null)

    internal fun markSending(rkey: String?) {
        sending.value = rkey
    }

    /**
     * Whether the athlete paused imports (data/upload-queue): no bulk write goes until they resume, whatever the PDS's limit. Null until
     * loaded from the device ([UploadQueue]); a drain loads it first.
     */
    val importsPaused: StateFlow<Boolean?>
        field = MutableStateFlow<Boolean?>(null)

    fun pauseImports(paused: Boolean) {
        importsPaused.value = paused
    }

    /** Held to save the pause of imports, or read it again, so a read never puts back what a save just replaced. */
    val importsPauseSaving = Mutex()

    /** When the latest bulk writes were sent, the last [PACE_WINDOW] of them, for the time left ([UploadQueue.estimate]). */
    val bulkSent: StateFlow<List<Instant>>
        field = MutableStateFlow(emptyList())

    internal fun sentBulk(at: Instant) {
        bulkSent.update { sent -> (sent + at).filter { it > at - PACE_WINDOW } }
    }

    /**
     * Each limit the account's PDS stated, last heard, by its policy: record writes and blob uploads count against different limits, and a
     * response states only the one it counted against.
     */
    val rateLimits: StateFlow<Map<String, RateLimit>>
        field = MutableStateFlow(emptyMap())

    /** Until when the PDS asked for nothing more to be sent: a 429. */
    val pausedUntil: StateFlow<Instant?>
        field = MutableStateFlow<Instant?>(null)

    /** Until when bulk writes wait, leaving the rest of the limit for the athlete's own writes. */
    val bulkPausedUntil: StateFlow<Instant?>
        field = MutableStateFlow<Instant?>(null)

    /** The later pause in effect, for the feed: while the import waits, so does what the athlete sees uploading. */
    val shownPause: Flow<Instant?> = combine(pausedUntil, bulkPausedUntil) { full, bulk -> listOfNotNull(full, bulk).maxOrNull() }

    fun heard(limit: RateLimit) {
        rateLimits.update { it + ((limit.policy ?: "${limit.limit}") to limit) }
    }

    fun pause(until: Instant) {
        pausedUntil.value = until
    }

    fun pauseBulk(until: Instant) {
        bulkPausedUntil.value = until
    }

    /**
     * Whether this tab is the one uploading the account's queue (data/outbox): always, except on the web, where the others send only what
     * the athlete does in them ([OutboxProcessor.drain]).
     */
    val isUploader: StateFlow<Boolean>
        field = MutableStateFlow(!tabs.shared)

    /** Counts what other tabs told this one: they queued, sent or refused writes, or paused imports. Never changes outside the web. */
    val changedElsewhere: StateFlow<Int>
        field = MutableStateFlow(0)

    /** Takes turns with the other tabs at being the uploader ([isUploader]) for as long as it runs. */
    suspend fun takeTurnsUploading() {
        if (tabs.shared) tabs.lead("uploads/${did.value}") { isUploader.value = it }
    }

    /** Runs [block], the sending of a write held by [holdKey], once no other tab is sending or cancelling one of that record's. */
    suspend fun <T> sendingAlone(holdKey: String, block: suspend () -> T): T = tabs.withLock(sendLock(holdKey), block)

    /** Runs [block], the cancelling of the writes held by [holdKey], or returns null at once when any tab is sending one of them. */
    suspend fun <T : Any> unlessSending(holdKey: String, block: suspend () -> T?): T? = tabs.tryLock(sendLock(holdKey), block)

    /** Runs [block], which queues whatever writes it finds missing, while no other tab does the same and queues them twice. */
    suspend fun <T> sweepingAlone(block: suspend () -> T): T = tabs.withLock("sweep/${did.value}", block)

    private fun sendLock(holdKey: String) = "send/${did.value}/$holdKey"

    /**
     * Keeps this tab and the others in step for as long as it runs: [localChanges], this tab's own changes to the queue, are told to them,
     * and theirs count in [changedElsewhere] after [reload] reads what they changed. The uploader's pauses are every tab's, so each says
     * why nothing is uploading. Returns at once where there are no other tabs.
     */
    suspend fun shareWithTabs(localChanges: Flow<*>, reload: suspend () -> Unit) {
        if (!tabs.shared) return
        coroutineScope {
            // Undispatched, so this tab listens before it says it's here and the uploader answers.
            launch(start = CoroutineStart.UNDISPATCHED) {
                tabs.messages
                    .mapNotNull { AtJson.decodeOrNull(TabMessage.serializer(), it) }
                    .filter { it.did == did.value }
                    .collect { message ->
                        heard(message)
                        reload()
                        changedElsewhere.update { it + 1 }
                    }
            }
            launch {
                tellTabs()
                combine(localChanges.onStart { emit(null) }, pausedUntil, bulkPausedUntil, importsPaused) { _, _, _, _ -> }
                    .drop(1)
                    .conflate()
                    .collect {
                        // A follower's copy of the uploader's pauses isn't news, but telling it costs one look at the queue.
                        tellTabs()
                        delay(TELL_EVERY)
                    }
            }
        }
    }

    private fun heard(message: TabMessage) {
        if (message.fromUploader) {
            pausedUntil.value = message.pausedUntil?.let(Instant::fromEpochMilliseconds)
            bulkPausedUntil.value = message.bulkPausedUntil?.let(Instant::fromEpochMilliseconds)
        } else if (isUploader.value && (pausedUntil.value != null || bulkPausedUntil.value != null)) {
            tellTabs()
        }
    }

    private fun tellTabs() {
        val message =
            TabMessage(did.value, isUploader.value, pausedUntil.value?.toEpochMilliseconds(), bulkPausedUntil.value?.toEpochMilliseconds())
        tabs.send(AtJson.encodeToString(TabMessage.serializer(), message))
    }

    /** Whether a pause is in effect at [now]; a pause that ended is cleared. */
    fun isPaused(now: Instant): Boolean = active(pausedUntil, now)

    fun isBulkPaused(now: Instant): Boolean = isPaused(now) || active(bulkPausedUntil, now)

    companion object {
        /** How far back the pace of bulk writes is measured. */
        val PACE_WINDOW = 15.minutes

        /** How often at most a tab tells the others what changed: an import sends several writes a second. */
        val TELL_EVERY = 1.seconds
    }

    private fun active(flow: MutableStateFlow<Instant?>, now: Instant): Boolean {
        val until = flow.value
        val active = until != null && until > now
        if (until != null && !active) flow.compareAndSet(until, null)
        return active
    }
}

/** What one browser tab tells the others ([AccountPacing.shareWithTabs]): its queue changed, and the server's pauses it knows of. */
@Serializable
private data class TabMessage(val did: String, val fromUploader: Boolean, val pausedUntil: Long? = null, val bulkPausedUntil: Long? = null)

/** This flow, read again whenever another tab changed the queue: Room tells a tab only of its own changes. */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> Flow<T>.withOtherTabs(pacing: AccountPacing): Flow<T> = pacing.changedElsewhere.flatMapLatest { this }
