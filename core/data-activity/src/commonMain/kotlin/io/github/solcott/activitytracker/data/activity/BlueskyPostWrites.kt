package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.StringKey
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.OutboxBlobEntity
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.BskyPostRecord
import io.github.solcott.activitytracker.lexicon.atproto.BlobRef
import io.github.solcott.activitytracker.lexicon.atproto.CreateRecord
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** The record field naming an activity's Bluesky post (`feed.activity#blueskyPost`, design D5). */
internal const val BLUESKY_POST_FIELD = "blueskyPost"

/** A Bluesky post queued for the activity at [activityRkey], at [postRkey], built again on each attempt from what the athlete chose. */
@Serializable
internal data class BlueskyPostPayload(
    val activityRkey: String,
    val postRkey: String,
    val text: String,
    val uri: String,
    val title: String,
    val description: String,
    val createdAt: Instant,
    val language: String? = null,
    /** The card's image, stored once in the outbox ([OutboxBlobEntity]) under this key; null for a card without one. */
    val thumbKey: String? = null,
    val thumbMimeType: String? = null,
)

/** A queued delete of the Bluesky post at [postRkey] that the activity at [activityRkey] names. */
@Serializable internal data class BlueskyPostDeletePayload(val activityRkey: String, val postRkey: String)

/**
 * The `bluesky-post` operation (feed/bluesky-cross-post, design D4): posts an athlete's Public activity to Bluesky. Each attempt reads what
 * the PDS holds: the activity must still be Public (in the repo), or nothing is posted; the post goes at its own rkey with `createRecord`
 * once (uploading the card's image first, since the PDS keeps no blob until a record names it), and then the activity record gets the
 * post's strong ref, so a retry after any step finishes the rest and never posts twice. Not `putRecord`, which a PDS also wants the update
 * permission for: the session may only create and delete posts (`AppScopes.BSKY_POST_SCOPE`).
 */
@SingleIn(SessionScope::class)
@ContributesIntoMap(SessionScope::class)
@StringKey(BlueskyPostOperation.KIND)
@Inject
class BlueskyPostOperation(private val db: AppDatabase, private val clients: SessionClients, private val clock: Clock) : OutboxOperation {
    override val kind = KIND
    override val changeKind = RejectedChange.Kind.Activity

    private val payloads = OutboxPayloads(db, clients.did.value, clock, KIND, BlueskyPostPayload.serializer())
    private val deletes = OutboxPayloads(db, clients.did.value, clock, BlueskyPostDelete.KIND, BlueskyPostDeletePayload.serializer())

    /** The rkeys of activities whose post is still queued. */
    val pending: Flow<List<String>>
        get() = payloads.pendingRkeys { it.activityRkey }

    /** The posts still queued, by their activity's rkey: the last one queued for each. */
    val queued: Flow<Map<String, AtUri>> =
        payloads.pending.map { waiting ->
            waiting.associate { it.activityRkey to AtUri.of(clients.did, Nsid.BSKY_FEED_POST, it.postRkey) }
        }

    /**
     * Queues a post of the Public activity at [activityRkey]: [text] with [card] as its link card, the card's image (if any) stored beside
     * the row. Returns the post's URI.
     */
    suspend fun queue(activityRkey: String, text: String, card: LinkCard, language: String?): AtUri {
        val postRkey = Tid.next(clock)
        val image = card.image
        val blob = image?.let { OutboxBlobEntity("bsky-thumb/$postRkey", clients.did.value, it.bytes, it.mimeType) }
        val payload =
            BlueskyPostPayload(
                activityRkey = activityRkey,
                postRkey = postRkey,
                text = text,
                uri = card.uri,
                title = card.title,
                description = card.description,
                createdAt = clock.now(),
                language = language,
                thumbKey = blob?.key,
                thumbMimeType = blob?.mimeType,
            )
        payloads.queue(Nsid.FEED_ACTIVITY, activityRkey, payload, label = null, blob = blob)
        return AtUri.of(clients.did, Nsid.BSKY_FEED_POST, postRkey)
    }

    /**
     * Queues the post of the activity at [activityRkey] again behind a rewrite of its record just queued, while the post is still queued:
     * the rewrite was built from the record before the post, so without this it would drop the post's ref. Applied again, the post is found
     * written and only the ref is put back. A post whose delete is queued too is left alone: applied after it, this would post it again.
     */
    suspend fun relinkAfterRewrite(activityRkey: String) {
        val deleted = deletes.pending.first().map { it.postRkey }.toSet()
        payloads.pending
            .first()
            .filter { it.activityRkey == activityRkey && it.postRkey !in deleted }
            .distinctBy { it.postRkey }
            .forEach { payloads.queue(Nsid.FEED_ACTIVITY, activityRkey, it) }
    }

    override suspend fun apply(row: OutboxEntity) {
        val payload = payloads.of(row)
        // Only a Public activity is posted: one since narrowed or deleted isn't, and a post already written stays for the athlete to
        // delete (design D7).
        val record = clients.readOwnRepoRecord(Nsid.FEED_ACTIVITY, payload.activityRkey)?.value ?: return
        val ref = postedRef(payload)
        if (ref != null && record.postRef() != ref) clients.writeOwn(Nsid.FEED_ACTIVITY, payload.activityRkey, record.withPost(ref), null)
    }

    /** The post's strong ref, writing it first unless an earlier attempt did; null when its image went missing. */
    private suspend fun postedRef(payload: BlueskyPostPayload): StrongRef? {
        val uri = AtUri.of(clients.did, Nsid.BSKY_FEED_POST, payload.postRkey)
        clients.readOwnRepoRecord(Nsid.BSKY_FEED_POST, payload.postRkey)?.let { stored ->
            return StrongRef(uri, checkNotNull(stored.cid) { "The post at $uri has no CID" })
        }
        val thumb = payload.thumbKey?.let { key -> db.outbox().blob(key)?.let { uploadThumb(it.bytes, payload.thumbMimeType) } }
        val post =
            BlueskyPosts.post(
                text = payload.text,
                card = LinkCard(payload.uri, payload.title, payload.description, image = null),
                thumb = thumb,
                createdAt = payload.createdAt,
                language = payload.language,
            )
        val written =
            clients.pds.procedure(
                CreateRecord.method,
                CreateRecord.Input(
                    repo = clients.did,
                    collection = Nsid.BSKY_FEED_POST,
                    rkey = payload.postRkey,
                    record = AtJson.encodeToJsonElement(BskyPostRecord.serializer(), post),
                ),
            )
        return StrongRef(uri, written.cid)
    }

    private suspend fun uploadThumb(bytes: ByteArray, mimeType: String?): BlobRef = clients.pds.uploadBlob(bytes, mimeType ?: "image/png")

    companion object {
        const val KIND = "bluesky-post"
    }
}

/**
 * The `bluesky-post-delete` operation (feed/bluesky-cross-post, design D7): deletes the athlete's Bluesky post of an activity, then clears
 * the post's ref from the activity wherever it's stored now (its repo record, or the tier space it was narrowed to). A post already gone
 * counts as deleted, and a record naming another post is left alone, so a retry after either step finishes the other.
 */
@SingleIn(SessionScope::class)
@ContributesIntoMap(SessionScope::class)
@StringKey(BlueskyPostDelete.KIND)
@Inject
class BlueskyPostDelete(db: AppDatabase, private val clients: SessionClients, clock: Clock) : OutboxOperation {
    override val kind = KIND
    override val changeKind = RejectedChange.Kind.Activity

    private val payloads = OutboxPayloads(db, clients.did.value, clock, KIND, BlueskyPostDeletePayload.serializer())

    /** The rkeys of activities whose post's delete is still queued. */
    val pending: Flow<List<String>>
        get() = payloads.pendingRkeys { it.activityRkey }

    /** The posts whose delete is still queued, each with its activity's rkey. */
    val queued: Flow<Map<AtUri, String>> =
        payloads.pending.map { waiting ->
            waiting.associate { AtUri.of(clients.did, Nsid.BSKY_FEED_POST, it.postRkey) to it.activityRkey }
        }

    /** Queues deleting [post], the Bluesky post the activity at [activityRkey] names. */
    suspend fun queue(activityRkey: String, post: AtUri) {
        val postRkey = requireNotNull(post.rkey) { "Not a post: $post" }
        payloads.queue(Nsid.FEED_ACTIVITY, activityRkey, BlueskyPostDeletePayload(activityRkey, postRkey))
    }

    override suspend fun apply(row: OutboxEntity) {
        val payload = payloads.of(row)
        clients.deleteOwn(Nsid.BSKY_FEED_POST, payload.postRkey, null)
        for (place in clients.activityPlaces()) {
            val record = clients.readOwn(Nsid.FEED_ACTIVITY, payload.activityRkey, place)
            if (record == null || record.postRef()?.uri?.rkey != payload.postRkey) continue
            clients.writeOwn(Nsid.FEED_ACTIVITY, payload.activityRkey, JsonObject(record - BLUESKY_POST_FIELD), place)
        }
    }

    companion object {
        const val KIND = "bluesky-post-delete"
    }
}

/** The Bluesky post this stored activity record names, or null. */
internal fun JsonObject.postRef(): StrongRef? = this[BLUESKY_POST_FIELD]?.let { AtJson.decodeOrNull(StrongRef.serializer(), it.jsonObject) }

private fun JsonObject.withPost(ref: StrongRef): JsonObject =
    JsonObject(this + (BLUESKY_POST_FIELD to AtJson.encodeToJsonElement(StrongRef.serializer(), ref)))

private fun <P> OutboxPayloads<P>.pendingRkeys(rkey: (P) -> String): Flow<List<String>> = pending.map { queued -> queued.map(rkey) }
