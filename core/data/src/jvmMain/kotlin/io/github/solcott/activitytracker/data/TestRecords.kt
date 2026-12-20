package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.lexicon.Nsid
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * The least record of a collection its lexicon accepts, for tests that queue a write only to see how the outbox sends it: every write is
 * checked against its lexicon before it's sent (data/record-validation), so a bare `$type` is refused.
 */
object TestRecords {
    private const val CREATED_AT = "2025-01-01T00:00:00Z"
    private const val SUBJECT = "at://did:plc:bob/app.activitytracker.feed.activity/3kactivityaaa"

    /**
     * A collection it doesn't know gets its `$type` alone: add one here when a test sends it. Blob fields are left for the outbox's blob.
     */
    fun minimal(collection: String): JsonObject = buildJsonObject {
        put("\$type", collection)
        val dated =
            when (collection) {
                Nsid.FEED_ACTIVITY -> {
                    put("sport", "run")
                    put("startedAt", CREATED_AT)
                    put("elapsedTime", 1)
                    true
                }
                Nsid.FEED_ACTIVITY_DETAILS,
                Nsid.FEED_ACTIVITY_ZONES,
                Nsid.FEED_ACTIVITY_TRACK -> {
                    put("activity", SUBJECT)
                    true
                }
                Nsid.FEED_ACTIVITY_STREAMS -> {
                    put("activity", SUBJECT)
                    putJsonArray("channels") {}
                    true
                }
                Nsid.FEED_ACTIVITY_SOURCE -> {
                    put("activity", SUBJECT)
                    put("format", "fit")
                    put("fileName", "a.fit")
                    put("size", 1)
                    put("compressed", true)
                    true
                }
                Nsid.FEED_LIKE -> {
                    subject()
                    true
                }
                Nsid.FEED_COMMENT -> {
                    subject()
                    put("text", "Nice")
                    true
                }
                else -> false
            }
        if (dated) put("createdAt", CREATED_AT)
    }

    private fun kotlinx.serialization.json.JsonObjectBuilder.subject() =
        putJsonObject("subject") {
            put("uri", SUBJECT)
            put("cid", "bafyreiactivity")
        }
}
