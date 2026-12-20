package io.github.solcott.activitytracker.data.gear

import androidx.compose.runtime.Immutable
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.StringKey
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.OutboxOperation
import io.github.solcott.activitytracker.data.activity.OutboxPayloads
import io.github.solcott.activitytracker.data.activity.RejectedChange
import io.github.solcott.activitytracker.data.activity.deleteOwn
import io.github.solcott.activitytracker.data.activity.listOwn
import io.github.solcott.activitytracker.data.activity.selfSpace
import io.github.solcott.activitytracker.data.activity.writeOwn
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.db.OutboxHold
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.GearCollectionRecord
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import io.github.solcott.activitytracker.lexicon.encodeToJsonObject
import io.github.solcott.activitytracker.lexicon.keepingUnknown
import kotlin.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable

/** One of the athlete's gear collections: its [record] under [rkey]. [items] are its members that still exist, in its order. */
@Immutable data class GearCollection(val rkey: String, val record: GearCollectionRecord, val items: List<AtUri> = record.items.orEmpty())

/**
 * One queued change to the athlete's gear collections (gear/gear-collections): store [record] as the collection [rkey], delete [rkey]
 * ([delete]), or make [item] a member of exactly the collections [members]. Applied to the collections as stored when sent, so applying it
 * again changes nothing.
 */
@Serializable
internal data class GearCollectionChange(
    val rkey: String? = null,
    val record: GearCollectionRecord? = null,
    val delete: Boolean = false,
    val item: AtUri? = null,
    val members: Set<String>? = null,
) {
    /** [collections] with this change made, and the ones it changed (deleted ones with no record). */
    fun applyTo(collections: List<GearCollection>): AppliedCollections {
        if (item != null && members != null) {
            val changed = mutableMapOf<String, GearCollectionRecord?>()
            val after = collections.map { collection ->
                val listed = item in collection.items
                val wanted = collection.rkey in members
                val items =
                    when {
                        wanted && !listed && collection.items.size < GearCollectionRecord.MAX_ITEMS -> collection.items + item
                        !wanted && listed -> collection.items - item
                        else -> return@map collection
                    }
                val record = collection.record.copy(items = items.ifEmpty { null })
                changed[collection.rkey] = record
                GearCollection(collection.rkey, record)
            }
            return AppliedCollections(after, changed)
        }
        val key = requireNotNull(rkey)
        val others = collections.filter { it.rkey != key }
        // An edit built from the form keeps the fields another version or app wrote to the stored collection (data/outbox).
        val kept =
            record
                ?.takeUnless { delete }
                ?.let {
                    AtJson.keepingUnknown(GearCollectionRecord.serializer(), it, collections.firstOrNull { c -> c.rkey == key }?.record)
                }
        return if (kept == null) AppliedCollections(others, mapOf(key to null))
        else AppliedCollections(others + GearCollection(key, kept), mapOf(key to kept))
    }
}

/** The [collections] a [GearCollectionChange] leaves, and the records it [changed] by rkey (null: deleted). */
internal data class AppliedCollections(val collections: List<GearCollection>, val changed: Map<String, GearCollectionRecord?>)

/**
 * The athlete's gear collections (gear/gear-collections): `gear.collection` records in their `self` space only, which the AppView never
 * stores. Membership lives on the collection, so an item's collections are found by scanning them. Saves, deletes and membership changes
 * are queued in the outbox (data/outbox), laid over what's read at once, and applied to the collections as stored when sent ([apply]). A
 * session whose grant predates the record is refused before anything is queued with [GearNeedsSignInException], or one on a PDS without
 * Spaces with [io.github.solcott.activitytracker.data.di.SpacesUnsupportedException].
 */
@SingleIn(SessionScope::class)
@ContributesIntoMap(SessionScope::class)
@StringKey(GearCollections.KIND)
@Inject
@Suppress("TooManyFunctions") // The reads and writes, and membership from the item's side.
class GearCollections(private val db: AppDatabase, private val clients: SessionClients, private val clock: Clock) : OutboxOperation {
    private val payloads = OutboxPayloads(db, clients.did.value, clock, KIND, GearCollectionChange.serializer())

    override val kind = KIND
    override val changeKind = RejectedChange.Kind.Gear

    private val mutex = Mutex()

    /** The collections as last read this session, which stand in for them while they can't be read. */
    private var lastRead: List<GearCollection>? = null

    /** Counts this session's saves and deletes, so screens showing collections read again after each. */
    val changes: StateFlow<Int>
        field = MutableStateFlow(0)

    /** Whether this session can save collections: not one signed in before its `space:` grant listed `gear.collection`. */
    val canSave: Boolean
        get() = clients.canWriteToSpaces(Nsid.GEAR_COLLECTION)

    /**
     * Every collection, by name, its members limited to [items] (the athlete's gear) so a deleted item is never shown. A record that
     * doesn't decode is skipped; a session without the `space:` scope has none.
     */
    suspend fun all(items: List<GearItem>): List<GearCollection> {
        val existing = items.map { it.uri(clients.did) }.toSet()
        return stored().map { it.copy(items = it.items.filter { uri -> uri in existing }) }.sortedBy { it.record.name.lowercase() }
    }

    /** Every collection, by name, with its members as stored: for its name and whether it lists an item, never to show its members. */
    suspend fun all(): List<GearCollection> = stored().sortedBy { it.record.name.lowercase() }

    /** The collection at [rkey] ([all]), or null when there's none. */
    suspend fun collection(rkey: String, items: List<GearItem>): GearCollection? = all(items).firstOrNull { it.rkey == rkey }

    /**
     * Saves [record] as [existing] (null: a new collection under a new TID) and returns it. Its items are de-duplicated and capped at
     * [GearCollectionRecord.MAX_ITEMS].
     */
    suspend fun save(existing: GearCollection?, record: GearCollectionRecord): GearCollection = mutex.withLock {
        if (!canSave) throw clients.gearRefused()
        val rkey = existing?.rkey ?: Tid.next(clock)
        val saved = record.copy(items = record.items?.distinct()?.take(GearCollectionRecord.MAX_ITEMS)?.ifEmpty { null })
        queue(GearCollectionChange(rkey = rkey, record = saved), rkey, saved.name)
        changes.update { it + 1 }
        GearCollection(rkey, saved)
    }

    /** Deletes the collection at [rkey]. Its items, and every activity's gear, are untouched. */
    suspend fun delete(rkey: String) {
        if (!canSave) throw clients.gearRefused()
        queue(GearCollectionChange(rkey = rkey, delete = true), rkey, null)
        changes.update { it + 1 }
    }

    /** The rkeys of the collections listing [item]. */
    suspend fun collectionsOf(item: AtUri): Set<String> = stored().filter { item in it.items }.map { it.rkey }.toSet()

    /**
     * Makes [item] a member of exactly the collections in [rkeys]: it's added at the end of each it joins, while that collection has room,
     * and removed from the others. Queued, and applied to the collections as stored when sent, so a change on another device isn't lost.
     */
    suspend fun setMembership(item: AtUri, rkeys: Set<String>) = mutex.withLock {
        if (!canSave) throw clients.gearRefused()
        val change = GearCollectionChange(item = item, members = rkeys)
        if (change.applyTo(stored()).changed.isEmpty()) return@withLock
        queue(change, "${MEMBERSHIP}${item.rkey ?: item.value}", null)
        changes.update { it + 1 }
    }

    /** Removes [item], just deleted, from every collection listing it. */
    suspend fun removeItem(item: AtUri) = setMembership(item, emptySet())

    /** Makes [row]'s change to the collections as stored now, writing only the ones it changes. */
    override suspend fun apply(row: OutboxEntity) {
        val change = payloads.of(row)
        val stored = read()
        checkJoinsSaved(change, stored)
        val changed = change.applyTo(stored).changed
        for ((rkey, record) in changed) {
            if (record == null) clients.deleteOwn(Nsid.GEAR_COLLECTION, rkey, clients.selfSpace) else write(rkey, record)
        }
    }

    /**
     * Refuses a membership change that joins a collection not stored yet whose own save is still in the outbox (refused, so held): applied
     * now, it would find no such collection and be lost. Refused too, it waits beside that save until the athlete retries both.
     */
    private suspend fun checkJoinsSaved(change: GearCollectionChange, stored: List<GearCollection>) {
        val missing = change.members.orEmpty() - stored.map { it.rkey }.toSet()
        if (missing.isEmpty()) return
        val saves = missing.map { OutboxHold.of(Nsid.GEAR_COLLECTION, it) }
        check(!db.outbox().anyHeld(clients.did.value, saves)) { "A collection this item joins isn't saved yet" }
    }

    override suspend fun discarded(row: OutboxEntity): List<AtUri> {
        changes.update { it + 1 }
        return emptyList()
    }

    private suspend fun queue(change: GearCollectionChange, rkey: String, label: String?) =
        payloads.queue(Nsid.GEAR_COLLECTION, rkey, change, label)

    /**
     * The collections as stored, with the changes still queued laid over. When they can't be read now (offline), the last read stands in,
     * so a change made offline still shows; with none this session, the failure is thrown.
     */
    private suspend fun stored(): List<GearCollection> {
        val base = runSuspendCatching { read() }.getOrElse { lastRead ?: throw it }
        return payloads.overlay(base) { shown, change -> change.applyTo(shown).collections }
    }

    /** The collections as stored now, remembered as [lastRead]. */
    private suspend fun read(): List<GearCollection> {
        if (!clients.canUseSpaces) return emptyList()
        return clients
            .listOwn(Nsid.GEAR_COLLECTION, clients.selfSpace)
            .mapNotNull { (rkey, value) -> AtJson.decodeOrNull(GearCollectionRecord.serializer(), value)?.let { GearCollection(rkey, it) } }
            .also { lastRead = it }
    }

    private suspend fun write(rkey: String, record: GearCollectionRecord) =
        clients.writeOwn(
            Nsid.GEAR_COLLECTION,
            rkey,
            AtJson.encodeToJsonObject(GearCollectionRecord.serializer(), record),
            clients.selfSpace,
        )

    companion object {
        const val KIND = "saveGearCollection"

        /** The start of a membership change's key in the outbox: one per item, so an item's changes stay in order. */
        private const val MEMBERSHIP = "member:"
    }
}
