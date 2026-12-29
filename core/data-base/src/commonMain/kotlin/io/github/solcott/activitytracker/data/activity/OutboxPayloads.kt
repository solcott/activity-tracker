package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.OutboxBlobEntity
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.lexicon.AtJson
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer

/**
 * The queued rows of one outbox operation ([kind]) of [did]'s (data/outbox), each carrying a payload [P]: queued with [queue], read back
 * with [pending] and [of]. Every [OutboxOperation] that plans its writes from a payload keeps its rows through one of these.
 */
class OutboxPayloads<P>(
    private val db: AppDatabase,
    private val did: String,
    private val clock: Clock,
    private val kind: String,
    private val serializer: KSerializer<P>,
) {
    /** The payloads still queued, oldest first. */
    val pending: Flow<List<P>> = db.outbox().operations(did, kind).map { rows -> rows.mapNotNull { it.payload?.let(::decode) } }

    /** Whether a payload [where] picks (any, by default) is still queued: true from [queue] until its row is sent or discarded. */
    fun waiting(where: (P) -> Boolean = { true }): Flow<Boolean> = pending.map { queued -> queued.any(where) }.distinctUntilChanged()

    /** [base] with every payload still queued laid over it by [apply], oldest first: what screens show until they're sent. */
    suspend fun <B> overlay(base: B, apply: (B, P) -> B): B = pending.first().fold(base, apply)

    /** The payloads still queued with [holdKey], refused ones included, oldest first. */
    suspend fun held(holdKey: String): List<P> =
        db.outbox().pendingHeld(did, holdKey).filter { it.operation == kind }.mapNotNull { it.payload?.let(::decode) }

    /** [row]'s payload. */
    fun of(row: OutboxEntity): P = decode(requireNotNull(row.payload))

    /**
     * Queues [payload] for the record at [collection] and [rkey], named [label] in the upload queue, with [blob] stored beside it when the
     * write uploads one.
     */
    suspend fun queue(collection: String, rkey: String, payload: P, label: String? = null, blob: OutboxBlobEntity? = null) {
        val row =
            OutboxEntity(
                did = did,
                operation = kind,
                collection = collection,
                rkey = rkey,
                recordJson = null,
                payload = AtJson.encodeToString(serializer, payload),
                createdAt = clock.now().toEpochMilliseconds(),
                label = label,
                blobKey = blob?.key,
            )
        if (blob != null) db.outbox().insert(row, blob) else db.outbox().insert(row)
    }

    /** Replaces [row]'s payload with [payload]: what an attempt worked out that a later one, after it's cut short, must know. */
    suspend fun update(row: OutboxEntity, payload: P) = db.outbox().setPayload(row.id, AtJson.encodeToString(serializer, payload))

    private fun decode(payload: String): P = AtJson.decodeFromString(serializer, payload)
}
