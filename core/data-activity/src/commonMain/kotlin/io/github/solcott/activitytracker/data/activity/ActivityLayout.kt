package io.github.solcott.activitytracker.data.activity

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.profile.AthleteSpaces
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamsRecord
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.MIME_TYPE
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.capped
import io.github.solcott.activitytracker.lexicon.app.channels
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.lexicon.app.forTier
import io.github.solcott.activitytracker.lexicon.app.heldCategories
import io.github.solcott.activitytracker.lexicon.app.holdsCore
import io.github.solcott.activitytracker.lexicon.app.isNoWiderThan
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.mergeStreams
import io.github.solcott.activitytracker.lexicon.app.narrower
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import io.github.solcott.activitytracker.lexicon.keepingUnknown
import kotlin.time.Clock
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * An activity split by tier, as its [DetailCategory]s' visibilities say: the activity record at [activity]'s place without the fields of
 * narrower categories, a details record in each narrower tier that holds any, and a streams record in each tier that holds any channel. All
 * share the activity's rkey, and where each is stored is its only visibility.
 */
data class ActivityLayout(
    /** The activity's visibility: where [record] goes. */
    val activity: String,
    val record: ActivityRecord,
    /** By tier, each narrower than [activity]. */
    val details: Map<String, ActivityDetailsRecord>,
    /** By tier. */
    val streams: Map<String, ActivityStreamData>,
) {
    /** The tiers this holds anything in, narrowest first: the order a new activity's records are queued in. */
    val tiersNarrowestFirst: List<String>
        get() = Visibility.all.reversed().filter { it == activity || it in details || it in streams }

    companion object {
        /**
         * [record] (the whole activity, every field exact) and [streams] at [activity], with each category at its visibility in
         * [categories] (capped at the activity, the activity's when missing). A hidden start leaves the record the start of its local day,
         * and a hidden map leaves it no polyline; core channels, lengths and lap and leg structure stay at the activity's tier.
         */
        fun split(
            record: ActivityRecord,
            streams: ActivityStreamData?,
            uri: AtUri,
            activity: String,
            categories: Map<String, String>,
        ): ActivityLayout {
            val tier = Visibility.known(activity)
            return ActivityLayout(
                activity = tier,
                record = DetailCategory.recordFor(record, tier, categories),
                details = DetailCategory.detailsFor(record, uri, tier, categories),
                streams = streams?.let { DetailCategory.streamsFor(it, tier, categories) }.orEmpty(),
            )
        }

        /** [draft], as its [record] at [uri], split by its categories; its streams fitted to the blob limit first, so every part fits. */
        fun split(draft: ActivityDraft, record: ActivityRecord, uri: AtUri): ActivityLayout =
            split(record, draft.streams?.let(PdsActivityStreamsStore::fitted), uri, draft.visibility, draft.categories)
    }
}

/** What one place holds of an activity: its record, details record and streams data, each null when it holds none. */
data class PlaceRecords(
    val activity: ActivityRecord? = null,
    val details: ActivityDetailsRecord? = null,
    val streams: ActivityStreamData? = null,
    /** The CID of the blob [streams] were read from; null for ones not read from a place. */
    val streamsBlob: String? = null,
    /** A record is here that this version can't decode, so what it holds of the activity is unknown rather than missing. */
    val unreadable: Boolean = false,
) {
    val isEmpty: Boolean
        get() = activity == null && details == null && streams == null
}

/**
 * Which of an activity's data one place holds: the activity record ([record]), the summary fields of [summary]'s categories (on the record
 * if it's here, else on a details record), the channels and lap and leg fields of [channels]' categories, and the core channels ([core]).
 */
data class PlaceShare(
    val record: Boolean = false,
    val summary: Set<String> = emptySet(),
    val channels: Set<String> = emptySet(),
    val core: Boolean = false,
) {
    infix fun union(other: PlaceShare) =
        PlaceShare(record || other.record, summary + other.summary, channels + other.channels, core || other.core)

    /** This share's records, cut from the activity's [full] record and [data]. */
    fun records(full: ActivityRecord, data: ActivityStreamData?, uri: AtUri): PlaceRecords {
        val activity =
            if (record) DetailCategory.SUMMARY_FIELDS.filter { it.category !in summary }.fold(full) { r, f -> f.strip(r) } else null
        val details =
            if (record) null
            else
                DetailCategory.SUMMARY_FIELDS.filter { it.category in summary && it.isSet(full) }
                    .takeIf { it.isNotEmpty() }
                    ?.fold(ActivityDetailsRecord(activity = uri, createdAt = full.createdAt)) { d, f -> f.copy(d, full) }
        return PlaceRecords(activity, details, data?.forTier(channels, core))
    }
}

/** What every place holds of an activity, by tier ([Visibility.all]). */
data class Shares(val byTier: Map<String, PlaceShare>) {
    operator fun get(tier: String): PlaceShare = byTier[tier] ?: PlaceShare()

    infix fun union(other: Shares) = Shares(Visibility.all.associateWith { this[it] union other[it] })

    companion object {
        /**
         * The shares of an activity at [activity] whose categories' summary fields are at [summary]'s tiers and channels at [streams]',
         * with the core channels at [core]'s.
         */
        fun of(activity: String, summary: Map<String, String>, streams: Map<String, String>, core: String = activity) =
            Shares(
                Visibility.all.associateWith { tier ->
                    PlaceShare(
                        record = tier == activity,
                        summary = summary.filterValues { it == tier }.keys,
                        channels = streams.filterValues { it == tier }.keys,
                        core = tier == core,
                    )
                },
            )

        /** Every category of an activity at [activity] at its tier in [tiers], for summary fields and channels alike. */
        fun of(activity: String, tiers: Map<String, String>) = of(activity, tiers, tiers)
    }
}

/**
 * The signed-in athlete's activity as stored now, read from every place ([places], by tier), straight from their PDS rather than the
 * AppView, which may lag a write.
 */
class StoredActivity(val uri: AtUri, val places: Map<String, PlaceRecords>) {
    /** The whole activity: its narrowest record with every details record laid over it, widest first. Null when no place holds it. */
    val full: ActivityRecord? =
        Visibility.all
            .mapNotNull { places[it]?.activity }
            .lastOrNull()
            ?.let { record -> effectiveRecord(record, Visibility.all.mapNotNull { places[it]?.details }) }

    /** Its streams from every place, merged, a narrower place's winning. */
    val data: ActivityStreamData? = mergeStreams(Visibility.all.mapNotNull { places[it]?.streams })

    /** Some place holds a record of it that can't be decoded: a figure absent from [full] may be there. */
    val unreadable: Boolean
        get() = places.values.any { it.unreadable }

    /** The tiers holding its record. */
    val recordTiers: List<String>
        get() = Visibility.all.filter { places[it]?.activity != null }

    /** What each place holds now. */
    val shares: Shares
        get() {
            val exactStart = full?.startedAt
            return Shares(
                Visibility.all.associateWith { tier ->
                    val held = places[tier] ?: PlaceRecords()
                    val summary =
                        held.activity?.let { record ->
                            DetailCategory.SUMMARY_FIELDS.filter { it.category != DetailCategory.START_TIME && it.isSet(record) }
                                .map { it.category }
                                .toSet() + listOfNotNull(DetailCategory.START_TIME.takeIf { record.startedAt == exactStart })
                        } ?: held.details?.let { d -> DetailCategory.SUMMARY_FIELDS.filter { it.inDetails(d) }.map { it.category }.toSet() }
                    PlaceShare(
                        record = held.activity != null,
                        summary = summary.orEmpty(),
                        channels = held.streams?.heldCategories().orEmpty(),
                        core = held.streams?.holdsCore() == true,
                    )
                },
            )
        }

    /**
     * Where each category is stored now, for summary fields and for channels: its narrowest place when it's in several (an interrupted
     * move), so a repair never widens it. A category with no data is absent.
     */
    fun narrowestTiers(): CategoryTiers {
        val now = shares
        fun narrowest(of: (PlaceShare) -> Set<String>) =
            DetailCategory.all.mapNotNull { c -> Visibility.all.lastOrNull { c in of(now[it]) }?.let { c to it } }.toMap()
        val summary = narrowest { it.summary }
        val channels = narrowest { it.channels }
        // Sets and their summaries say the same thing, so a move cut short between the two leaves both at the narrower place.
        val sets = summary[DetailCategory.SETS]?.let { s -> channels[DetailCategory.SETS]?.let { c -> Visibility.narrower(s, c) } }
        val together = sets?.let { mapOf(DetailCategory.SETS to it) }.orEmpty()
        return CategoryTiers(summary + together, channels + together)
    }

    /**
     * What each place should hold when every category goes to the narrowest place it's in now, capped at the narrowest copy of the record:
     * what a repair after an interrupted save leaves, never wider than anything is now. Null when no place holds the record.
     */
    fun narrowestShares(): Shares? {
        val activity = recordTiers.lastOrNull() ?: return null
        val (summary, channels) = narrowestTiers()
        fun capped(tiers: Map<String, String>) = tiers.mapValues { (_, t) -> Visibility.capped(t, activity) }
        return Shares.of(activity, capped(summary), capped(channels), coreTier?.let { Visibility.capped(it, activity) } ?: activity)
    }

    /** The narrowest tier holding the core channels, or null when no streams record holds them. */
    val coreTier: String?
        get() = Visibility.all.lastOrNull { shares[it].core }

    /** Whether its lengths and other core charts are stored narrower than its record, as records from before detail categories may be. */
    val coreIsNarrower: Boolean
        get() {
            val core = coreTier ?: return false
            return recordTiers.lastOrNull()?.let { it != core && Visibility.isNoWiderThan(core, it) } == true
        }

    /** Whether it's split: some details record, or streams in more than one place. */
    val isSplit: Boolean
        get() = places.values.any { it.details != null } || places.values.count { it.streams != null } > 1
}

/**
 * Reads the signed-in athlete's activities from every place, and rewrites them by tier ([save]), which the outbox's queued moves
 * ([ActivityMoves]) do on each attempt.
 */
@SingleIn(SessionScope::class)
@Inject
class ActivityPlaces(private val clients: SessionClients, private val clock: Clock, logger: Logger) {
    private val log = logger.withTag("ActivityPlaces")
    private val mutex = Mutex()
    private var repaired = false

    /**
     * Once a session, finds the athlete's activities that an interrupted save (here or on another device) left in two places, split or with
     * the record itself in two, and hands each to [queue], which queues its repair through the outbox (data/outbox): each category to the
     * narrowest place it's in, capped at the activity's narrowest record, so it never widens. Best effort: a failure is logged and left for
     * the next session.
     */
    internal suspend fun repairOnce(queue: suspend (StoredActivity) -> Unit) {
        if (repaired || !clients.canUseSpaces) return
        runSuspendCatching { mutex.withLock { if (!repaired) repair(queue).also { repaired = true } } }
            .onFailure { e -> log.w(e) { "Couldn't repair the athlete's split activities" } }
    }

    private suspend fun repair(queue: suspend (StoredActivity) -> Unit) {
        val streams = Visibility.all.map { clients.listOwn(Nsid.FEED_ACTIVITY_STREAMS, clients.placeOf(it)).keys }
        val details = AthleteSpaces.TIERS.flatMap { clients.listOwn(Nsid.FEED_ACTIVITY_DETAILS, clients.placeOf(it)).keys }.toSet()
        val inTwo = streams.flatten().groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        // A move cut short between writing the new place and deleting the old leaves the record in both, split or not.
        val records = Visibility.all.flatMap { clients.listOwn(Nsid.FEED_ACTIVITY, clients.placeOf(it)).keys }
        val recordsInTwo = records.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        for (rkey in details + inTwo + recordsInTwo) {
            val stored = read(AtUri.of(clients.did, Nsid.FEED_ACTIVITY, rkey))
            val desired = stored.narrowestShares() ?: continue
            if ((stored.isSplit || stored.recordTiers.size > 1) && desired != stored.shares) queue(stored)
        }
    }

    /** [uri] as every place holds it now. A session without access to its spaces reads only the repo. */
    suspend fun read(uri: AtUri): StoredActivity = coroutineScope {
        val rkey = requireNotNull(uri.rkey)
        val tiers = if (clients.canUseSpaces) Visibility.all else listOf(Visibility.PUBLIC)
        val places =
            tiers
                .map { tier ->
                    async {
                        val place = clients.placeOf(tier)
                        val activity = clients.readOwn(Nsid.FEED_ACTIVITY, rkey, place)
                        val details = if (place == null) null else clients.readOwn(Nsid.FEED_ACTIVITY_DETAILS, rkey, place)
                        val streams = clients.readOwn(Nsid.FEED_ACTIVITY_STREAMS, rkey, place)
                        val blob = streams?.let(::streamsBlob)
                        val held =
                            PlaceRecords(
                                activity = activity?.let { AtJson.decodeOrNull(ActivityRecord.serializer(), it) },
                                details = details?.let { AtJson.decodeOrNull(ActivityDetailsRecord.serializer(), it) },
                                streams = blob?.let { streamData(it, tier) },
                                streamsBlob = blob?.value,
                            )
                        val lost =
                            (activity != null && held.activity == null) ||
                                (details != null && held.details == null) ||
                                (streams != null && held.streams == null)
                        tier to held.copy(unreadable = lost)
                    }
                }
                .awaitAll()
                .toMap()
        StoredActivity(uri, places)
    }

    /**
     * Rewrites [stored] so each place holds what [desired] says. First, narrowest place first, every place takes the union of what it holds
     * and what it will hold; then, widest first, each place is cut down to what it will hold and the records it won't hold are deleted. So
     * a failure part way leaves every field and channel stored in at least one place, never wider than [desired] or where it was, and
     * saving again (read afresh) finishes it. [full] replaces the activity's whole record when given (an edit of its gear), and [data] its
     * streams (an edit of its sets, or a corrected distance): a place about to lose the sets never holds the edited ones meanwhile. Throws
     * on failure.
     */
    internal suspend fun save(
        stored: StoredActivity,
        desired: Shares,
        full: ActivityRecord? = stored.full,
        data: ActivityStreamData? = stored.data,
    ) {
        full ?: return
        val state = stored.places.toMutableMap()
        val union = stored.shares union desired
        for (tier in Visibility.all.reversed()) {
            val keepsSets = DetailCategory.SETS in desired[tier].channels
            val records =
                union[tier].records(
                    if (keepsSets) full else full.withSetsOf(stored.full),
                    if (keepsSets) data else stored.data?.let { (data ?: it).copy(sets = it.sets, setsEdited = it.setsEdited) },
                    stored.uri,
                )
            write(stored.uri, tier, records, state, prune = false)
        }
        for (tier in Visibility.all) write(stored.uri, tier, desired[tier].records(full, data, stored.uri), state, prune = true)
    }

    /** [stored] with the activity at [activity] and each category at its tier in [tiers]; the core channels move to the activity. */
    internal suspend fun save(stored: StoredActivity, activity: String, tiers: Map<String, String>) =
        save(stored, Shares.of(activity, tiers))

    /**
     * Writes each of [want]'s records [tier]'s place lacks or holds otherwise, and with [prune] deletes the ones [want] doesn't have,
     * keeping [state] to what the place holds after.
     */
    private suspend fun write(uri: AtUri, tier: String, built: PlaceRecords, state: MutableMap<String, PlaceRecords>, prune: Boolean) {
        val have = state[tier] ?: PlaceRecords()
        val want = withOwnUnknown(built, have)
        val place = clients.placeOf(tier)
        val rkey = requireNotNull(uri.rkey)
        var now = have
        if (want.activity != null && want.activity != have.activity) {
            clients.writeOwn(
                Nsid.FEED_ACTIVITY,
                rkey,
                AtJson.encodeToJsonElement(ActivityRecord.serializer(), want.activity).asObject(),
                place,
            )
            now = now.copy(activity = want.activity)
        }
        if (want.details != null && want.details != have.details) {
            val record = AtJson.encodeToJsonElement(ActivityDetailsRecord.serializer(), want.details).asObject()
            clients.writeOwn(Nsid.FEED_ACTIVITY_DETAILS, rkey, record, place)
            now = now.copy(details = want.details)
        }
        if (want.streams != null && want.streams != have.streams) {
            writeStreams(uri, want.streams, place)
            now = now.copy(streams = want.streams)
        }
        state[tier] = if (prune) prune(rkey, place, want, now) else now
    }

    /**
     * [built] with the fields the place's own records ([have]) hold that this version doesn't know (data/outbox), so a rewrite drops none,
     * keeps another tier's out of this place, and compares equal to what's stored when what this version knows is the same. A record new to
     * the place keeps what it was built with: the activity the fields of the record it came from, its details none.
     */
    private fun withOwnUnknown(built: PlaceRecords, have: PlaceRecords) =
        built.copy(
            activity =
                built.activity?.let { activity -> have.activity?.let { activity.copy(unknownFields = it.unknownFields) } ?: activity },
            details = built.details?.let { AtJson.keepingUnknown(ActivityDetailsRecord.serializer(), it, have.details) },
        )

    /** Deletes the records [place] holds ([have]) that [want] doesn't, and returns what it holds after. */
    private suspend fun prune(rkey: String, place: SpaceUri?, want: PlaceRecords, have: PlaceRecords): PlaceRecords {
        val gone =
            listOfNotNull(
                Nsid.FEED_ACTIVITY.takeIf { want.activity == null && have.activity != null },
                Nsid.FEED_ACTIVITY_DETAILS.takeIf { want.details == null && have.details != null },
                Nsid.FEED_ACTIVITY_STREAMS.takeIf { want.streams == null && have.streams != null },
            )
        gone.forEach { clients.deleteOwn(it, rkey, place) }
        return PlaceRecords(
            activity = have.activity.takeIf { Nsid.FEED_ACTIVITY !in gone },
            details = have.details.takeIf { Nsid.FEED_ACTIVITY_DETAILS !in gone },
            streams = have.streams.takeIf { Nsid.FEED_ACTIVITY_STREAMS !in gone },
        )
    }

    private suspend fun writeStreams(uri: AtUri, data: ActivityStreamData, place: SpaceUri?) {
        val ref = clients.pds.uploadBlob(PdsActivityStreamsStore.encode(data), ActivityStreamsRecord.MIME_TYPE)
        val record = ActivityStreamsRecord(activity = uri, channels = data.channels, createdAt = clock.now(), data = ref)
        clients.writeOwn(
            Nsid.FEED_ACTIVITY_STREAMS,
            requireNotNull(uri.rkey),
            AtJson.encodeToJsonElement(ActivityStreamsRecord.serializer(), record).asObject(),
            place,
        )
    }

    /** The CID of the data a stored streams record names; null when the record doesn't decode. */
    private fun streamsBlob(value: JsonObject): Cid? =
        AtJson.decodeOrNull(ActivityStreamsRecord.serializer(), value)?.data?.ref?.link?.let(::Cid)

    /**
     * The data at [cid] a stored streams record names, from the repo's blobs or the tier space's; null when it doesn't decode. Throws when
     * the blob can't be had: read as no streams, a save would write this tier's streams without the channels it holds.
     */
    private suspend fun streamData(cid: Cid, tier: String): ActivityStreamData? {
        val bytes = clients.ownBlob(cid, clients.placeOf(tier)) ?: throw StreamsUnreadableException(tier)
        return AtJson.decodeOrNull(ActivityStreamData.serializer(), bytes.decodeToString())
    }
}

/** This record with [other]'s set summaries in place of its own. */
private fun ActivityRecord.withSetsOf(other: ActivityRecord?): ActivityRecord =
    copy(setPreview = other?.setPreview, setCount = other?.setCount, setVolume = other?.setVolume)

/** A streams record at [tier] names data its space doesn't have, so the activity can't be rewritten without losing channels. */
class StreamsUnreadableException(tier: String) : IllegalStateException("The streams data at $tier can't be read")

/** Something stored of the activity can't be decoded, so which figures its device recorded isn't known and none may be typed over. */
class FiguresUnreadableException : IllegalStateException("The activity's stored figures can't be read")

private fun JsonElement.asObject() = this as JsonObject

/** Each [DetailCategory]'s tier as stored: [summary] for its summary fields, [channels] for its stream channels. */
data class CategoryTiers(val summary: Map<String, String>, val channels: Map<String, String>)
