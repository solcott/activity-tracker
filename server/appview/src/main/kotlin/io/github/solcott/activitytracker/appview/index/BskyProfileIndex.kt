package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.Did
import kotlin.time.Clock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.update

/**
 * Athletes' `app.bsky.actor.profile` records, read for one thing only: whether its self-labels carry `!no-unauthenticated`, which hides the
 * athlete from every query without a viewer (profile/signed-out-visibility). Jetstream sends every Bluesky profile on the network, so only
 * an account that already has an [Actors] row is updated, and none is made for it; nothing else of the record is kept.
 */
class BskyProfileIndex(private val db: Database, private val clock: Clock = Clock.System) {

    /** [author]'s Bluesky profile [json] (the `self` record), from Jetstream, the backfill or a reindex. */
    suspend fun put(author: Did, json: JsonObject) = write(author, noUnauthenticated(json))

    /** [author]'s Bluesky profile was deleted, or their repo has none: the label no longer applies. */
    suspend fun clear(author: Did) = write(author, false)

    private suspend fun write(author: Did, hidden: Boolean) {
        db.tx {
            Actors.update({ Actors.did eq author.value }) {
                it[bskyNoUnauthenticated] = hidden
                it[bskyProfileSyncedAt] = clock.now().toEpochMilliseconds()
            }
        }
    }

    companion object {
        /** The self-label Bluesky's "Discourage apps from showing my account to logged-out users" sets. */
        const val NO_UNAUTHENTICATED = "!no-unauthenticated"

        /** The Bluesky profile's rkey. */
        const val RKEY = "self"

        /**
         * Whether [json]'s `labels` (`com.atproto.label.defs#selfLabels`) carry [NO_UNAUTHENTICATED]. Read leniently: the record is
         * untrusted input, and anything not shaped as self-labels counts as no label.
         */
        fun noUnauthenticated(json: JsonObject): Boolean {
            val values = (json["labels"] as? JsonObject)?.get("values") as? JsonArray ?: return false
            return values.any { value ->
                ((value as? JsonObject)?.get("val") as? JsonPrimitive)?.takeIf { it.isString }?.content == NO_UNAUTHENTICATED
            }
        }
    }
}
