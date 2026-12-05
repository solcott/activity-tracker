package io.github.solcott.activitytracker.data.gear

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.atproto.space.SpaceRead
import io.github.solcott.activitytracker.data.activity.OutboxOperation
import io.github.solcott.activitytracker.data.activity.RejectedChange
import io.github.solcott.activitytracker.data.activity.readSelfRecord
import io.github.solcott.activitytracker.data.activity.requireSpacesFor
import io.github.solcott.activitytracker.data.activity.writeSelfRecord
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.GearAutoAssignRecord
import io.github.solcott.activitytracker.lexicon.app.GearProfileLink
import io.github.solcott.activitytracker.lexicon.app.GearSensorLink
import io.github.solcott.activitytracker.lexicon.app.GearSportDefault
import io.github.solcott.activitytracker.lexicon.app.SensorKey
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.dataresult.Outcome
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable

/**
 * One change to the athlete's gear defaults (gear/activity-gear), as the outbox keeps it: make [item] a default for exactly [types], or
 * apply [links]. It's applied to the record as it's stored when sent, so a change on another device to other entries is kept, and applying
 * it again changes nothing.
 */
@Serializable
internal data class GearDefaultsChange(val item: AtUri? = null, val types: List<ActivityType>? = null, val links: GearLinkEdit? = null) {
    fun applyTo(before: GearAutoAssignRecord): GearAutoAssignRecord {
        var after = before
        if (item != null && types != null) after = withTypes(after, item, types)
        if (links != null) after = links.applyTo(after)
        return after
    }
}

/**
 * The gear each activity type starts with (gear/activity-gear): the `gear.autoAssign` record (rkey `self`) in the athlete's `self` space,
 * which the AppView never sees. Read once per session, and empty when it can't be read: defaults only fill in a new activity, so a failed
 * read never stops the athlete saving one. Changes are queued in the outbox (data/outbox): each is laid over the record at once and applied
 * to it as stored when sent ([apply]). A session whose grant predates the record is refused before anything is queued, with the same "sign
 * in again" error as private gear.
 */
@SingleIn(SessionScope::class)
@Inject
@Suppress("TooManyFunctions") // Reads, each kind of edit, and the operation that applies them to the one record.
class GearDefaults(private val db: AppDatabase, private val clients: SessionClients, private val clock: Clock) : OutboxOperation {
    override val kind = KIND
    override val changeKind = RejectedChange.Kind.Gear

    private val mutex = Mutex()

    /** The record as last read this session with the changes still queued laid over, or as last changed; null until it has been read. */
    val current: StateFlow<GearAutoAssignRecord?>
        field = MutableStateFlow<GearAutoAssignRecord?>(null)

    /** The changes still queued, oldest first. */
    private val pending: Flow<List<GearDefaultsChange>> =
        db.outbox().operations(clients.did.value, KIND).map { rows -> rows.mapNotNull { it.payload?.let(::decode) } }

    /** Whether a change is waiting to upload: others' views and imports on other devices don't have it yet. */
    val waiting: Flow<Boolean> = pending.map { it.isNotEmpty() }.distinctUntilChanged()

    /** Whether this session can save defaults: not one signed in before its `space:` grant listed the record. */
    val canSave: Boolean
        get() = clients.canWriteToSpaces(Nsid.GEAR_AUTO_ASSIGN)

    /** The record, read once per session (again after a failed read); empty when there's none or it can't be read now. */
    suspend fun load(): GearAutoAssignRecord = mutex.withLock {
        current.value ?: read()?.let { withQueued(it) }?.also { current.value = it } ?: withQueued(empty())
    }

    /**
     * The record read afresh, as a stream (`ui/content-loading`): loading, then the record (empty when there's none) with the queued
     * changes laid over, or why it couldn't be read. Keeps it as [current].
     */
    fun recordOutcome(): Flow<Outcome<GearAutoAssignRecord>> = outcomeFlow {
        mutex.withLock { withQueued(readOrThrow()).also { current.value = it } }
    }

    /** The gear a new activity of [type] starts with, from [items], the athlete's gear ([forType]). */
    suspend fun forType(type: ActivityType, items: List<GearItem>): List<AtUri> = forType(load(), type, items, clients.did)

    /** The activity types [item] is a default for, as the record lists them. */
    suspend fun typesFor(item: AtUri): List<ActivityType> =
        load().sports.orEmpty().filter { item in it.gear }.map { ActivityType(it.sport, it.subSport) }

    /**
     * Makes [item] a default for exactly [types] and returns the record as it now shows. Entries left with no gear are dropped. Queued, and
     * applied to the record as stored when sent, so a change on another device isn't lost; refuses a session that can't write the record.
     */
    suspend fun setTypes(item: AtUri, types: Collection<ActivityType>): GearAutoAssignRecord =
        update(GearDefaultsChange(item = item, types = types.distinct()))

    /**
     * Applies [edit] to the sensor and profile links and the ignored devices, queued like [setTypes], and returns the record as it now
     * shows. A key is kept at most once across links and ignores: linking a key drops its ignore and any other link of it, and ignoring it
     * drops its link. Each list keeps its newest entries up to the lexicon's limit.
     */
    suspend fun editLinks(edit: GearLinkEdit): GearAutoAssignRecord = update(GearDefaultsChange(links = edit))

    /** Lays [change] over the record read afresh (else as last shown), and queues it when it changes anything. */
    private suspend fun update(change: GearDefaultsChange): GearAutoAssignRecord = mutex.withLock {
        clients.requireSpacesFor(Visibility.SELF, Nsid.GEAR_AUTO_ASSIGN)
        val before = read()?.let { withQueued(it) } ?: current.value ?: withQueued(empty())
        val changed = change.applyTo(before)
        val record = changed.copy(updatedAt = clock.now())
        if (changed != before) queue(change)
        current.value = record
        record
    }

    private suspend fun queue(change: GearDefaultsChange) {
        db.outbox()
            .insert(
                OutboxEntity(
                    did = clients.did.value,
                    operation = KIND,
                    collection = Nsid.GEAR_AUTO_ASSIGN,
                    rkey = GearAutoAssignRecord.RKEY,
                    recordJson = null,
                    payload = AtJson.encodeToString(GearDefaultsChange.serializer(), change),
                    createdAt = clock.now().toEpochMilliseconds(),
                ),
            )
    }

    /** Applies [row]'s change to the record as stored now, writing it only when that changes anything. */
    override suspend fun apply(row: OutboxEntity) {
        val change = decode(requireNotNull(row.payload))
        val before =
            when (val read = clients.readSelfRecord(Nsid.GEAR_AUTO_ASSIGN, GearAutoAssignRecord.RKEY, GearAutoAssignRecord.serializer())) {
                is SpaceRead.Found -> read.value ?: empty()
                SpaceRead.NotFound -> empty()
                SpaceRead.NoAccess -> error("The self space refused its own athlete")
            }
        val after = change.applyTo(before)
        if (after != before) {
            val record = after.copy(updatedAt = clock.now())
            clients.writeSelfRecord(Nsid.GEAR_AUTO_ASSIGN, GearAutoAssignRecord.RKEY, GearAutoAssignRecord.serializer(), record)
        }
    }

    /** The athlete gave up a change: the next read shows the record as stored, with what's still queued. */
    override suspend fun discarded(row: OutboxEntity): List<AtUri> {
        current.value = null
        return emptyList()
    }

    private suspend fun withQueued(record: GearAutoAssignRecord): GearAutoAssignRecord =
        pending.first().fold(record) { shown, change -> change.applyTo(shown) }

    private fun decode(payload: String) = AtJson.decodeFromString(GearDefaultsChange.serializer(), payload)

    private fun empty() = GearAutoAssignRecord(updatedAt = clock.now())

    /** The record; empty when there's none, null when it can't be read now (or this session can't read it). */
    private suspend fun read(): GearAutoAssignRecord? = runSuspendCatching { readOrThrow() }.getOrNull()

    /** The record; empty when there's none or this session can't use spaces. Throws when it can't be read, the space refusing included. */
    private suspend fun readOrThrow(): GearAutoAssignRecord {
        if (!clients.canUseSpaces) return empty()
        return when (
            val read = clients.readSelfRecord(Nsid.GEAR_AUTO_ASSIGN, GearAutoAssignRecord.RKEY, GearAutoAssignRecord.serializer())
        ) {
            is SpaceRead.Found -> read.value ?: empty()
            SpaceRead.NotFound -> empty()
            SpaceRead.NoAccess -> error("The self space refused its own athlete")
        }
    }

    companion object {
        const val KIND = "saveGearDefaults"

        /**
         * The gear a new activity of [type] starts with under [record], from [items] (the athlete's gear; anything else is ignored, as are
         * retired items). For each gear type, the items of the entry for [type]'s sport and sub-sport win when it has any of that type,
         * else those of the entry for its sport alone. Sub-sport items come first, each entry's in its order, at most
         * [ActivityRecord.MAX_GEAR]. [did] is the athlete's.
         */
        fun forType(record: GearAutoAssignRecord, type: ActivityType, items: List<GearItem>, did: Did): List<AtUri> {
            val active = items.filter { it.record.retiredAt == null }.associateBy { it.uri(did) }
            fun itemsOf(entry: GearSportDefault?) = entry?.gear.orEmpty().mapNotNull { active[it] }
            val entries = record.sports.orEmpty().filter { it.sport == type.sport }
            val sport = itemsOf(entries.firstOrNull { it.subSport == null })
            val sub = if (type.subSport == null) emptyList() else itemsOf(entries.firstOrNull { it.subSport == type.subSport })
            val subTypes = sub.map { it.record.type }.toSet()
            return (sub + sport.filter { it.record.type !in subTypes })
                .distinctBy { it.rkey }
                .take(ActivityRecord.MAX_GEAR)
                .map { it.uri(did) }
        }
    }
}

/** [before] with [item] a default for exactly [types] ([GearDefaults.setTypes]); entries left with no gear are dropped. */
private fun withTypes(before: GearAutoAssignRecord, item: AtUri, types: Collection<ActivityType>): GearAutoAssignRecord {
    val wanted = types.toSet()
    val kept =
        before.sports.orEmpty().map { entry ->
            val type = ActivityType(entry.sport, entry.subSport)
            if (type in wanted) entry.copy(gear = (entry.gear - item + item).takeLast(ActivityRecord.MAX_GEAR))
            else entry.copy(gear = entry.gear - item)
        }
    val listed = kept.map { ActivityType(it.sport, it.subSport) }.toSet()
    val added = wanted.filter { it !in listed }.map { GearSportDefault(it.sport, listOf(item), it.subSport) }
    return before.copy(sports = (kept + added).filter { it.gear.isNotEmpty() }.take(GearAutoAssignRecord.MAX_SPORTS).ifEmpty { null })
}

/** One round of changes to the athlete's sensor and profile links ([GearDefaults.editLinks]). */
@Serializable
data class GearLinkEdit(
    val link: List<GearSensorLink> = emptyList(),
    val ignore: List<SensorKey> = emptyList(),
    val linkProfiles: List<GearProfileLink> = emptyList(),
    val unlink: List<SensorKey> = emptyList(),
    val unignore: List<SensorKey> = emptyList(),
    val unlinkProfiles: Set<String> = emptySet(),
) {
    /** Whether it changes nothing. */
    val isEmpty: Boolean
        get() = this == GearLinkEdit()

    /** [before] with this edit applied, as [GearDefaults.editLinks] saves it. */
    fun applyTo(before: GearAutoAssignRecord): GearAutoAssignRecord {
        fun SensorKey.isIn(keys: Collection<SensorKey>) = keys.any { it.matches(this) }
        val linked = link.map { it.key }
        val sensors = before.sensors.orEmpty().filterNot { it.key.isIn(linked + ignore + unlink) } + link.distinctBy { it.key.normalized() }
        val ignored = before.ignored.orEmpty().filterNot { it.isIn(linked + ignore + unignore) } + ignore
        val names = linkProfiles.map { it.name }.toSet() + unlinkProfiles
        val profiles = before.profiles.orEmpty().filterNot { it.name in names } + linkProfiles.distinctBy { it.name }
        return before.copy(
            sensors = sensors.takeLast(GearAutoAssignRecord.MAX_SENSORS).ifEmpty { null },
            ignored = ignored.distinctBy { it.normalized() }.takeLast(GearAutoAssignRecord.MAX_IGNORED).ifEmpty { null },
            profiles = profiles.takeLast(GearAutoAssignRecord.MAX_PROFILES).ifEmpty { null },
        )
    }
}
