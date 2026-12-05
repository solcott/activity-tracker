package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.atproto.space.SpaceRead
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * One queued change to a one-record setting in the athlete's `self` space (data/outbox): the fields it [set] and those it [unset], the
 * members it [added] to and [removed] from list fields, or the record's [delete]. A field holding an object merges into the stored one key
 * by key, so a change to one detail category's default keeps another device's change to another. A top-level list is a set of choices (the
 * clubs whose feeds leave the athlete out): only the members this save added or removed change, so a club another device hid stays hidden,
 * and a list left empty is dropped. Any other value replaces the stored one.
 */
@Serializable
internal data class SelfRecordChange(
    val collection: String,
    val rkey: String,
    val set: JsonObject = JsonObject(emptyMap()),
    val unset: List<String> = emptyList(),
    val added: Map<String, JsonArray> = emptyMap(),
    val removed: Map<String, JsonArray> = emptyMap(),
    val delete: Boolean = false,
    /** The whole record as saved, which stands for it when none is stored: a first save writes it all. */
    val whole: JsonObject? = null,
) {
    /** [record] (null: none stored) with this change made; null when the record is deleted. */
    fun applyTo(record: JsonObject?): JsonObject? {
        if (delete) return null
        val merged = merge(record ?: whole ?: JsonObject(emptyMap()), set).toMutableMap()
        unset.forEach(merged::remove)
        for (field in added.keys + removed.keys) {
            val members = ((merged[field] as? JsonArray).orEmpty() - removed[field].orEmpty().toSet() + added[field].orEmpty()).distinct()
            if (members.isEmpty()) merged.remove(field) else merged[field] = JsonArray(members)
        }
        return JsonObject(merged)
    }

    companion object {
        /**
         * What changed from [before] (null: none) to [after], or null when nothing did. [ALWAYS] fields (when the record was saved) go with
         * any change.
         */
        fun of(collection: String, rkey: String, before: JsonObject?, after: JsonObject): SelfRecordChange? {
            val old = before ?: JsonObject(emptyMap())
            val lists = (old.keys + after.keys).filter { old[it] is JsonArray || after[it] is JsonArray }.toSet()
            val changed = diff(JsonObject(old - lists), JsonObject(after - lists))
            val unset = old.keys.filter { it !in after && it !in lists }
            val added = lists.associateWith { members(after, it) - members(old, it).toSet() }.filterValues { it.isNotEmpty() }
            val removed = lists.associateWith { members(old, it) - members(after, it).toSet() }.filterValues { it.isNotEmpty() }
            if (changed.isEmpty() && unset.isEmpty() && (added + removed).isEmpty()) return null
            val set = JsonObject(changed + after.filterKeys { it in ALWAYS })
            return SelfRecordChange(
                collection,
                rkey,
                set,
                unset,
                added.mapValues { JsonArray(it.value) },
                removed.mapValues { JsonArray(it.value) },
                whole = after,
            )
        }

        /** Fields sent with every change: when the record was saved. */
        private val ALWAYS = setOf("updatedAt")

        /** A change deleting the record. */
        fun deleting(collection: String, rkey: String) = SelfRecordChange(collection, rkey, delete = true)

        private fun members(record: JsonObject, field: String): List<JsonElement> = (record[field] as? JsonArray).orEmpty()

        private fun diff(before: JsonObject, after: JsonObject): JsonObject =
            JsonObject(
                after
                    .mapNotNull { (key, value) ->
                        val old = before[key]
                        when {
                            old == value -> null
                            old is JsonObject && value is JsonObject -> key to diff(old, value)
                            else -> key to value
                        }
                    }
                    .toMap(),
            )

        private fun merge(into: JsonObject, change: JsonObject): Map<String, JsonElement> =
            into +
                change.mapValues { (key, value) ->
                    val old = into[key]
                    if (old is JsonObject && value is JsonObject) JsonObject(merge(old, value)) else value
                }
    }
}

/**
 * Saves of the athlete's one-record settings in their `self` space (activity defaults, segment and club choices, leaderboard brackets),
 * queued in the outbox and shown at once (data/outbox, design §4). Each save queues only the fields it changed; when sent, they're laid
 * over the record as stored then, so another device's change to other fields is kept, while two devices changing one field keeps the later.
 * Reads lay the changes still queued over the record ([read]), so every screen shows them until they're sent. A refused one is listed in
 * the upload queue by its settings page ([RejectedChange.SettingsPage]).
 */
@SingleIn(SessionScope::class)
@Inject
class SelfRecordSaves(private val db: AppDatabase, private val clients: SessionClients, private val clock: Clock) : OutboxOperation {
    override val kind = KIND
    override val changeKind = RejectedChange.Kind.Settings

    private val queued: Flow<List<SelfRecordChange>> =
        db.outbox().operations(clients.did.value, KIND).map { rows -> rows.mapNotNull { it.payload?.let(::decode) } }

    /** Whether a change to [collection] is waiting to upload. */
    fun waiting(collection: String): Flow<Boolean> =
        queued.map { changes -> changes.any { it.collection == collection } }.distinctUntilChanged()

    /**
     * Queues the change from [before] (the record as the athlete last saw it; null when none) to [after] of [collection]'s one record (rkey
     * `self`), named by [page] in the upload queue. Nothing is queued when nothing changed.
     */
    internal suspend fun <T> save(
        collection: String,
        serializer: KSerializer<T>,
        before: T?,
        after: T,
        page: RejectedChange.SettingsPage,
    ) {
        val change = SelfRecordChange.of(collection, RKEY, before?.let { encode(serializer, it) }, encode(serializer, after)) ?: return
        queue(change, page)
    }

    /** Queues deleting [collection]'s one record, named by [page] in the upload queue. */
    internal suspend fun delete(collection: String, page: RejectedChange.SettingsPage) {
        queue(SelfRecordChange.deleting(collection, RKEY), page)
    }

    private suspend fun queue(change: SelfRecordChange, page: RejectedChange.SettingsPage) {
        db.outbox()
            .insert(
                OutboxEntity(
                    did = clients.did.value,
                    operation = KIND,
                    collection = change.collection,
                    rkey = change.rkey,
                    recordJson = null,
                    payload = AtJson.encodeToString(SelfRecordChange.serializer(), change),
                    createdAt = clock.now().toEpochMilliseconds(),
                    label = page.name,
                ),
            )
    }

    /**
     * The record as [readSelfRecord] reads it, with the changes still queued laid over: found (null when it doesn't decode) once anything
     * is stored or queued. Throws when the PDS can't be reached.
     */
    internal suspend fun <T> read(collection: String, rkey: String, serializer: KSerializer<T>): SpaceRead<T?> {
        val pending = queued.first().filter { it.collection == collection && it.rkey == rkey }
        val read = clients.spaces.getRecord(self(), clients.did, collection, rkey)
        if (read == SpaceRead.NoAccess) return SpaceRead.NoAccess
        val stored = (read as? SpaceRead.Found)?.value?.value
        val shown = if (stored == null && pending.isEmpty()) null else pending.fold(stored) { record, change -> change.applyTo(record) }
        return if (shown == null) SpaceRead.NotFound else SpaceRead.Found(AtJson.decodeOrNull(serializer, shown))
    }

    /** As [readSelfSetting], over [read]: queued changes show. Null when it can't be read now. */
    internal suspend fun <T, V : Any> readSetting(
        collection: String,
        rkey: String,
        serializer: KSerializer<T>,
        notFound: V,
        found: (T?) -> V,
    ): V? =
        when (val read = runSuspendCatching { read(collection, rkey, serializer) }.getOrNull()) {
            is SpaceRead.Found -> found(read.value)
            SpaceRead.NotFound -> notFound
            SpaceRead.NoAccess,
            null -> null
        }

    /** Lays [row]'s fields over the record as stored now and writes it, creating the `self` space if need be. */
    override suspend fun apply(row: OutboxEntity) {
        val change = decode(requireNotNull(row.payload))
        val stored = clients.readOwn(change.collection, change.rkey, self())
        when (val updated = change.applyTo(stored)) {
            null -> if (stored != null) clients.deleteOwn(change.collection, change.rkey, self())
            stored -> Unit
            else -> clients.writeOwn(change.collection, change.rkey, updated, self())
        }
    }

    private fun self() = clients.tiers.uri(AthleteSpace.SELF)

    private fun <T> encode(serializer: KSerializer<T>, value: T): JsonObject = AtJson.encodeToJsonElement(serializer, value) as JsonObject

    private fun decode(payload: String) = AtJson.decodeFromString(SelfRecordChange.serializer(), payload)

    companion object {
        const val KIND = "saveSelfRecord"

        /** The rkey of every record these saves write: each setting is one record. */
        private const val RKEY = "self"
    }
}
