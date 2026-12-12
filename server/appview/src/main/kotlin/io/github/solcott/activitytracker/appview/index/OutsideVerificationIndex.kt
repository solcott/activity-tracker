package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.OutsideVerifications
import io.github.solcott.activitytracker.appview.db.TrustedVerifiers
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.BskyVerificationRecord
import kotlin.time.Clock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.upsert
import org.slf4j.LoggerFactory

/**
 * `app.bsky.graph.verification` records (identity/outside-verifications). Jetstream sends every verification on the network, so one is kept
 * only while its author is a trusted outside verifier ([TrustedVerifiers]), whatever its subject, and never makes its author an actor here.
 * Deletes go through [Indexer] by URI ([Indexer.HELD_ROWS]), a no-op for one dropped here. Untrusting a verifier deletes its rows
 * (`IdentityOperations.untrustVerifier`); trusting one reindexes the collection from its repo.
 */
class OutsideVerificationIndex(private val db: Database, private val clock: Clock = Clock.System) {
    private val log = LoggerFactory.getLogger(OutsideVerificationIndex::class.java)

    /** [author]'s verification at [uri]. A malformed one is skipped (repos are untrusted input): returns whether it decoded. */
    suspend fun put(author: Did, uri: AtUri, json: JsonObject): Boolean {
        try {
            val record = AtJson.decodeFromJsonElement(BskyVerificationRecord.serializer(), json)
            db.tx {
                if (TrustedVerifiers.select(TrustedVerifiers.did).where { TrustedVerifiers.did eq author.value }.empty()) return@tx
                OutsideVerifications.upsert {
                    it[OutsideVerifications.uri] = uri.value
                    it[verifierDid] = author.value
                    it[subjectDid] = record.subject.value.take(MAX_ID)
                    it[handle] = record.handle.lowercase().take(MAX_ID)
                    it[displayName] = record.displayName.take(MAX_NAME)
                    it[createdAt] = record.createdAt.toEpochMilliseconds()
                    it[indexedAt] = clock.now().toEpochMilliseconds()
                }
            }
            return true
        } catch (e: SerializationException) {
            // Before IllegalArgumentException, which SerializationException extends.
            log.debug("Skipping undecodable verification {}: {}", uri, e.message)
        } catch (e: IllegalArgumentException) {
            log.debug("Skipping invalid verification {}: {}", uri, e.message)
        }
        return false
    }

    private companion object {
        const val MAX_ID = 255
        const val MAX_NAME = 640
    }
}
