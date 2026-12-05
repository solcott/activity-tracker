package io.github.solcott.activitytracker.data.gear

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.activity.HeldPhotos
import io.github.solcott.activitytracker.data.activity.OutboxOperation
import io.github.solcott.activitytracker.data.activity.RejectedChange
import io.github.solcott.activitytracker.data.activity.deleteOwn
import io.github.solcott.activitytracker.data.activity.ownBlob
import io.github.solcott.activitytracker.data.activity.placeOf
import io.github.solcott.activitytracker.data.activity.readOwn
import io.github.solcott.activitytracker.data.activity.writeOwn
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityMedia
import io.github.solcott.activitytracker.lexicon.app.GearItemRecord
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * What a queued gear change is to do (gear/gear-items): store [record] as the item [rkey] at [to] and remove it from every other place in
 * [from], or, with no [record], remove it from every place in [from]. [photoFrom] is where a kept photo's blob is when the item moves, so
 * it's uploaded again where the item goes.
 */
@Serializable
internal data class GearSavePayload(
    val rkey: String,
    val to: String,
    val record: JsonObject? = null,
    val from: List<String> = emptyList(),
    val photoFrom: String? = null,
)

/**
 * The athlete's gear item saves and deletes, through the outbox (data/outbox): [queue] queues one and [pending] lays it over the gear list
 * until it's sent; the outbox applies it ([apply]) by writing the item's new place first and then deleting it from the others, so an
 * attempt that stops between them leaves it in both, at the narrower, and the next attempt finishes it.
 */
@SingleIn(SessionScope::class)
@Inject
class GearSaves(
    private val db: AppDatabase,
    private val clients: SessionClients,
    feed: FeedRepository,
    private val clock: Clock,
) : OutboxOperation {
    override val kind = KIND
    override val changeKind = RejectedChange.Kind.Gear

    private val held: HeldPhotos = feed.heldPhotos

    /** The gear changes still queued, oldest first. */
    internal val pending: Flow<List<GearSavePayload>> =
        db.outbox().operations(clients.did.value, KIND).map { rows -> rows.mapNotNull { it.payload?.let(::decode) } }

    internal suspend fun queue(payload: GearSavePayload, label: String?) {
        db.outbox()
            .insert(
                OutboxEntity(
                    did = clients.did.value,
                    operation = KIND,
                    collection = Nsid.GEAR_ITEM,
                    rkey = payload.rkey,
                    recordJson = null,
                    payload = AtJson.encodeToString(GearSavePayload.serializer(), payload),
                    createdAt = clock.now().toEpochMilliseconds(),
                    label = label,
                ),
            )
    }

    override suspend fun apply(row: OutboxEntity) {
        val payload = decode(requireNotNull(row.payload))
        val record = payload.record
        if (record == null) {
            for (place in payload.from) clients.deleteOwn(Nsid.GEAR_ITEM, payload.rkey, clients.placeOf(place))
            return
        }
        val there = clients.readOwn(Nsid.GEAR_ITEM, payload.rkey, clients.placeOf(payload.to))
        val saved = withPhoto(record, payload, there)
        clients.writeOwn(Nsid.GEAR_ITEM, payload.rkey, saved, clients.placeOf(payload.to))
        for (place in payload.from - payload.to) clients.deleteOwn(Nsid.GEAR_ITEM, payload.rkey, clients.placeOf(place))
    }

    /**
     * [record] with its kept photo uploaded where the item goes, when it moves: the photo an earlier attempt already put there, else the
     * bytes held this session or read from where it was. Kept as it is when neither can be read.
     */
    private suspend fun withPhoto(record: JsonObject, payload: GearSavePayload, there: JsonObject?): JsonObject {
        val from = payload.photoFrom
        val item = from?.let { AtJson.decodeFromJsonElement(GearItemRecord.serializer(), record) }
        val moved =
            item?.photo?.let { photo ->
                there?.let { AtJson.decodeFromJsonElement(GearItemRecord.serializer(), it).photo } ?: upload(photo, requireNotNull(from))
            }
        return if (item == null || moved == null) record
        else AtJson.encodeToJsonElement(GearItemRecord.serializer(), item.copy(photo = moved)) as JsonObject
    }

    private suspend fun upload(photo: ActivityMedia.Image, from: String): ActivityMedia.Image? {
        val cid = photo.image.ref.link
        val bytes = held[cid]?.bytes ?: clients.ownBlob(Cid(cid), clients.placeOf(from)) ?: return null
        return photo.copy(image = clients.pds.uploadBlob(bytes, photo.image.mimeType))
    }

    private fun decode(payload: String) = AtJson.decodeFromString(GearSavePayload.serializer(), payload)

    companion object {
        const val KIND = "saveGearItem"
    }
}
