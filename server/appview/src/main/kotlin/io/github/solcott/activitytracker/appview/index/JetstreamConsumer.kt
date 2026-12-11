package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.JetstreamCursor
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.ops.ErrorSummary
import io.github.solcott.activitytracker.appview.ops.WorkerHandle
import io.github.solcott.activitytracker.appview.ops.reconnecting
import io.github.solcott.activitytracker.lexicon.Nsid
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert
import org.slf4j.LoggerFactory

/**
 * Tails Jetstream's `subscribeEvents` stream filtered to our collections and feeds [Indexer]. The cursor is the last event's `witnessedAt`
 * in unix µs, which Jetstream accepts as a timestamp cursor (portable across instances, unlike its seq). It is persisted periodically; on
 * reconnect we rewind a few seconds, relying on idempotent indexing.
 */
class JetstreamConsumer(
    private val url: String,
    private val db: Database,
    private val indexer: Indexer,
    /** What [lastReceivedAtMs] is read from. */
    private val clock: Clock = Clock.System,
    /** Opens [url] with its query and calls the handler with each text message until the stream ends. */
    private val frames: suspend (url: String, onText: suspend (String) -> Unit) -> Unit,
) {
    /** Over Ktor websockets. */
    constructor(
        http: HttpClient,
        url: String,
        db: Database,
        indexer: Indexer,
    ) : this(
        url,
        db,
        indexer,
        Clock.System,
        { target, onText -> http.webSocket(target) { for (frame in incoming) if (frame is Frame.Text) onText(frame.readText()) } },
    )

    private val log = LoggerFactory.getLogger(JetstreamConsumer::class.java)

    /** Logs how far behind the stream indexing is while it has a backlog. */
    private val lag = IndexingLag(clock)

    /** The events indexing failed on and skipped (admin/ingest-health). */
    val skipped = SkippedEvents(db, clock)

    /**
     * The `time_us` of the last event indexed, or 0 before the first: the Jetstream lag the metrics show is now minus this
     * (dev/worker-telemetry).
     */
    val lastEventUs = AtomicLong(0)

    /**
     * When the event at [lastEventUs] was received, in unix ms, or 0 before the first. The catch-up lag the admin site shows is this minus
     * the event's own time, so a quiet stream doesn't read as falling behind (admin/ingest-health).
     */
    val lastReceivedAtMs = AtomicLong(0)

    /** Runs until cancelled, reporting each indexed event and each failed connection to [worker]. */
    suspend fun run(worker: WorkerHandle = WorkerHandle.None): Nothing =
        worker.reconnecting(
            60.seconds,
            { e, backoff -> log.warn("Jetstream connection failed ({}); retrying in {}", e.message, backoff) },
        ) {
            consume(worker)
        }

    private suspend fun consume(worker: WorkerHandle) {
        val cursor = loadCursor()?.let { it - REWIND_US }
        val query = buildString {
            JetstreamEvent.kinds.forEach { append("kinds=").append(it).append('&') }
            Nsid.indexedCollections.forEach { append("collections=").append(it).append('&') }
            if (cursor != null) append("cursor=").append(cursor)
        }
        log.info("Connecting to Jetstream {} (cursor={})", url, cursor)
        var processed = 0
        var lastUs = cursor ?: 0L
        frames("$url?$query") { text ->
            val event = decode(text) ?: return@frames
            val receivedAt = clock.now().toEpochMilliseconds()
            index(event)
            lastUs = event.witnessedAtUs
            lastReceivedAtMs.set(receivedAt)
            lastEventUs.set(lastUs)
            lag.indexed(lastUs, (event as? JetstreamEvent.Commit)?.collection)
            worker.success()
            if (++processed % CURSOR_SAVE_INTERVAL == 0) saveCursor(lastUs)
        }
        // A cancelled connection (shutdown, or a restart that rewinds the cursor) never gets here, so it can't overwrite a rewind.
        if (processed > 0) saveCursor(lastUs)
    }

    /**
     * Indexes [event], or records it in [skipped] and moves on when indexing it fails: one bad event must never stall the stream, which a
     * reconnect from the stored cursor would replay forever. Cancellation, an [Error] and the database being unreachable still end the
     * connection, so the event is retried after the reconnect instead of skipped.
     */
    private suspend fun index(event: JetstreamEvent) {
        try {
            indexer.handle(event)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            if (!SkippedEvents.skippable(e)) throw e
            log.warn("Skipped a Jetstream {} event for {} that failed to index: {}", event::class.simpleName, event.did, ErrorSummary.of(e))
            skipped.record(event, e)
        }
    }

    /** The stored cursor in unix µs, or null before the first save (admin/ingest-health). */
    suspend fun storedCursorUs(): Long? = loadCursor()

    /**
     * Stores [timeUs] as the cursor. Only while the consumer is stopped, as a `WorkerSupervisor.restart` step: a running connection would
     * save over it.
     */
    suspend fun storeCursor(timeUs: Long) = saveCursor(timeUs)

    /** Null for skipped message types and undecodable frames; a terminal error frame throws to force a reconnect. */
    private fun decode(text: String): JetstreamEvent? =
        try {
            // Touch the cursor timestamp so a malformed one is dropped here rather than failing the connection.
            JetstreamEvent.decodeFrame(text)?.also { it.witnessedAtUs }
        } catch (e: JetstreamEvent.StreamError) {
            throw e
        } catch (e: IllegalArgumentException) {
            log.debug("Undecodable Jetstream event: {}", e.message)
            null
        }

    private suspend fun loadCursor(): Long? = db.tx {
        JetstreamCursor.selectAll().where { JetstreamCursor.id eq 1 }.singleOrNull()?.get(JetstreamCursor.timeUs)
    }

    private suspend fun saveCursor(timeUs: Long) = db.tx {
        JetstreamCursor.upsert {
            it[id] = 1
            it[JetstreamCursor.timeUs] = timeUs
        }
    }

    companion object {
        private const val CURSOR_SAVE_INTERVAL = 100

        /** How far before the stored cursor each connection starts, replaying a little rather than missing anything. */
        const val REWIND_US = 5_000_000L
    }
}
