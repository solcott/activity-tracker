package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.IngestFailures
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.ops.ErrorSummary
import java.sql.SQLException
import java.sql.SQLNonTransientConnectionException
import java.sql.SQLRecoverableException
import java.sql.SQLTransientException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert

/**
 * Jetstream events the indexer failed on (admin/ingest-health), kept in [IngestFailures] so one bad event never stalls ingestion: the
 * consumer records it here and moves on. Only identifiers, the event's time and the [ErrorSummary] are kept, never the record.
 */
class SkippedEvents(private val db: Database, private val clock: Clock = Clock.System) {
    /** One skipped subject, by identifier. */
    data class Skipped(
        val subject: String,
        val did: String,
        val kind: String,
        val collection: String?,
        val eventTime: Instant,
        val attempts: Int,
        val lastError: String,
        val firstFailedAt: Instant,
        val failedAt: Instant,
    )

    /** Records that indexing [event] failed with [error]; a later failure of the same subject counts another attempt. */
    suspend fun record(event: JetstreamEvent, error: Throwable) {
        val now = clock.now().toEpochMilliseconds()
        val subject = subjectOf(event)
        val summary = ErrorSummary.of(error)
        db.tx {
            val attempts =
                IngestFailures.select(IngestFailures.attempts)
                    .where { IngestFailures.subject eq subject }
                    .singleOrNull()
                    ?.get(IngestFailures.attempts)
            if (attempts == null) {
                IngestFailures.upsert {
                    it[IngestFailures.subject] = subject
                    it[did] = event.did.take(DID_LENGTH)
                    it[kind] = kindOf(event)
                    it[collection] = (event as? JetstreamEvent.Commit)?.collection?.take(COLLECTION_LENGTH)
                    it[eventTimeUs] = event.witnessedAtUs
                    it[IngestFailures.attempts] = 1
                    it[lastError] = summary
                    it[firstFailedAt] = now
                    it[failedAt] = now
                }
            } else {
                IngestFailures.update({ IngestFailures.subject eq subject }) {
                    it[eventTimeUs] = event.witnessedAtUs
                    it[IngestFailures.attempts] = attempts + 1
                    it[lastError] = summary
                    it[failedAt] = now
                }
            }
            // Pruned here, on the failure path only, so a quiet AppView keeps nothing past its retention without another loop.
            IngestFailures.deleteWhere { failedAt less now - IngestFailures.RETENTION.inWholeMilliseconds }
        }
    }

    /** How many subjects are kept. */
    suspend fun count(): Long = db.tx { IngestFailures.selectAll().count() }

    /** The [limit] most recently failed subjects. */
    suspend fun recent(limit: Int = RECENT): List<Skipped> = db.tx {
        IngestFailures.selectAll()
            .orderBy(IngestFailures.failedAt to SortOrder.DESC, IngestFailures.subject to SortOrder.ASC)
            .limit(limit)
            .map {
                Skipped(
                    subject = it[IngestFailures.subject],
                    did = it[IngestFailures.did],
                    kind = it[IngestFailures.kind],
                    collection = it[IngestFailures.collection],
                    eventTime = instantOfUs(it[IngestFailures.eventTimeUs]),
                    attempts = it[IngestFailures.attempts],
                    lastError = it[IngestFailures.lastError],
                    firstFailedAt = Instant.fromEpochMilliseconds(it[IngestFailures.firstFailedAt]),
                    failedAt = Instant.fromEpochMilliseconds(it[IngestFailures.failedAt]),
                )
            }
    }

    /** Forgets [subject]; whether it was kept. */
    suspend fun dismiss(subject: String): Boolean = db.tx { IngestFailures.deleteWhere { IngestFailures.subject eq subject } > 0 }

    companion object {
        const val RECENT = 50
        private const val DID_LENGTH = 255
        private const val COLLECTION_LENGTH = 255
        private const val SUBJECT_LENGTH = 512
        private const val US_PER_SECOND = 1_000_000L
        private const val NANOS_PER_US = 1_000

        /**
         * Whether [e] means the database can't be reached or the failure is the database's passing state (a deadlock, a serialization
         * failure, a shutdown), rather than that this one event can't be indexed: the consumer then lets the connection drop and retries
         * the event, instead of skipping it. PostgreSQL's driver throws a plain `SQLException` for those, so its SQLState is read too.
         */
        fun isUnavailable(e: Throwable): Boolean =
            generateSequence(e) { it.cause?.takeIf { cause -> cause !== it } }
                .take(MAX_CAUSES)
                .any {
                    it is SQLTransientException ||
                        it is SQLRecoverableException ||
                        it is SQLNonTransientConnectionException ||
                        (it as? SQLException)?.sqlState?.let { state -> RETRYABLE_STATES.any(state::startsWith) } == true
                }

        /** Whether indexing should skip past [e]: anything but cancellation, an [Error] and the database being unavailable. */
        fun skippable(e: Throwable): Boolean = e !is CancellationException && e !is Error && !isUnavailable(e)

        private fun subjectOf(event: JetstreamEvent): String =
            when (event) {
                // Built as text, not checked: the event may be the one whose identifiers are malformed.
                is JetstreamEvent.Commit -> "at://${event.did}/${event.collection}/${event.rkey}"
                else -> event.did
            }.take(SUBJECT_LENGTH)

        private fun kindOf(event: JetstreamEvent): String =
            when (event) {
                is JetstreamEvent.Commit -> "commit"
                is JetstreamEvent.Identity -> "identity"
                is JetstreamEvent.Account -> "account"
            }

        private fun instantOfUs(us: Long) = Instant.fromEpochSeconds(us / US_PER_SECOND, (us % US_PER_SECOND) * NANOS_PER_US)

        private const val MAX_CAUSES = 16

        /** SQLState prefixes worth a retry: connection exceptions, transaction rollbacks (deadlock, serialization), operator shutdowns. */
        private val RETRYABLE_STATES = listOf("08", "40", "57P0")
    }
}
