package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.AiPreferences
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.community.AiPreferenceRecord
import io.github.solcott.activitytracker.lexicon.community.AiPreferenceScope
import kotlin.time.Clock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.upsert
import org.slf4j.LoggerFactory

/**
 * `community.lexicon.preference.ai` records (privacy/ai-preference). Jetstream sends every one on the network, so one is kept only while
 * its author already has an [Actors] row, and never makes one. A record scoped to a collection is kept under that collection's NSID, the
 * global one only at rkey `self` ([AiPreferences.SELF_SCOPE]); one scoped to an AI consumer, or a global one at another rkey, isn't kept.
 * Deletes go through [Indexer] by URI ([Indexer.HELD_ROWS]), and the rows go with the account.
 */
class AiPreferenceIndex(private val db: Database, private val clock: Clock = Clock.System) {
    private val log = LoggerFactory.getLogger(AiPreferenceIndex::class.java)

    /** [author]'s preference at [uri]. A malformed one is skipped (repos are untrusted input): returns whether it decoded. */
    suspend fun put(author: Did, uri: AtUri, json: JsonObject): Boolean {
        val record = decode(uri, json) ?: return false
        val scope = scopeOf(record.scope, uri.rkey.orEmpty())
        db.tx {
            // A record whose scope changed to one not kept drops the row it had.
            if (scope == null || Actors.select(Actors.did).where { Actors.did eq author.value }.empty()) {
                AiPreferences.deleteWhere { AiPreferences.uri eq uri.value }
                return@tx
            }
            val uses = record.preferences
            AiPreferences.upsert {
                it[AiPreferences.uri] = uri.value
                it[did] = author.value
                it[AiPreferences.scope] = scope
                it[training] = uses.training?.allow
                it[inference] = uses.inference?.allow
                it[syntheticContent] = uses.syntheticContent?.allow
                it[embedding] = uses.embedding?.allow
                it[updatedAt] = record.updatedAt.toEpochMilliseconds()
                it[indexedAt] = clock.now().toEpochMilliseconds()
            }
        }
        return true
    }

    private fun decode(uri: AtUri, json: JsonObject): AiPreferenceRecord? =
        try {
            AtJson.decodeFromJsonElement(AiPreferenceRecord.serializer(), json)
        } catch (e: SerializationException) {
            // Before IllegalArgumentException, which SerializationException extends.
            log.debug("Skipping undecodable AI preference {}: {}", uri, e.message)
            null
        } catch (e: IllegalArgumentException) {
            log.debug("Skipping invalid AI preference {}: {}", uri, e.message)
            null
        }

    private fun scopeOf(scope: AiPreferenceScope, rkey: String): String? =
        when (scope) {
            is AiPreferenceScope.Global -> AiPreferences.SELF_SCOPE.takeIf { rkey == AiPreferences.SELF_SCOPE }
            // Its NSID format is checked with the record (RecordValidation); the length only bounds the column.
            is AiPreferenceScope.Collection -> scope.collection.takeIf { it.length <= MAX_NSID }
            else -> null
        }

    private companion object {
        /** The longest NSID atproto allows, the scope column's width. */
        const val MAX_NSID = 317
    }
}
