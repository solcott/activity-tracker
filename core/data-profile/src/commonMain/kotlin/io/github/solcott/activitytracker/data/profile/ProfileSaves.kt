package io.github.solcott.activitytracker.data.profile

import co.touchlab.kermit.Logger
import com.github.michaelbull.retry.policy.RetryPolicy
import com.github.michaelbull.retry.policy.continueIf
import com.github.michaelbull.retry.policy.plus
import com.github.michaelbull.retry.policy.stopAtAttempts
import com.github.michaelbull.retry.retry
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.StringKey
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.FieldChange
import io.github.solcott.activitytracker.data.activity.OutboxOperation
import io.github.solcott.activitytracker.data.activity.OutboxPayloads
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.RecordMerge
import io.github.solcott.activitytracker.data.activity.RejectedChange
import io.github.solcott.activitytracker.data.activity.TrainingNarrowing
import io.github.solcott.activitytracker.data.activity.readOwnRepoRecord
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.OutboxBlobEntity
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.isInvalidSwap
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.FollowPolicy
import io.github.solcott.activitytracker.lexicon.app.FollowRecord
import io.github.solcott.activitytracker.lexicon.app.ProfileDetails
import io.github.solcott.activitytracker.lexicon.app.ProfileRecord
import io.github.solcott.activitytracker.lexicon.app.RKEY
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.rank
import io.github.solcott.activitytracker.lexicon.atproto.BlobRef
import io.github.solcott.activitytracker.lexicon.atproto.PutRecord
import io.github.solcott.activitytracker.lexicon.keepingUnknown
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * What a queued profile save is to do (profile/private-details, data/outbox): set the `actor.profile` fields in [changes] (every field but
 * `details` and a new avatar), give the [details] groups it owns their values and visibility, and upload [avatar] as the new picture.
 */
@Serializable
internal data class ProfileSavePayload(
    val changes: List<FieldChange> = emptyList(),
    val details: QueuedDetails? = null,
    val avatar: QueuedAvatar? = null,
)

/** The detail [groups] (by [DetailGroup] name) a save owns, their [details], and each one's visibility by group name. */
@Serializable
internal data class QueuedDetails(val groups: List<String>, val details: ProfileDetails, val visibility: Map<String, String> = emptyMap()) {
    val owned: Set<DetailGroup>
        get() = groups.mapNotNullTo(mutableSetOf()) { name -> DetailGroup.entries.firstOrNull { it.name == name } }

    val shownTo: DetailsVisibility
        get() = owned.fold(DetailsVisibility()) { acc, group -> group.withVisibility(acc, visibility[group.name]) }

    companion object {
        fun of(groups: Set<DetailGroup>, details: ProfileDetails, visibility: DetailsVisibility) =
            QueuedDetails(
                groups.map { it.name },
                details.only(groups),
                groups.mapNotNull { group -> group.visibility(visibility)?.let { group.name to it } }.toMap(),
            )
    }
}

/** A new picture, its bytes stored once in the outbox ([OutboxBlobEntity]) under [key]. */
@Serializable internal data class QueuedAvatar(val key: String, val mimeType: String)

/** The athlete's last profile save sent: the [record] as written and every detail it left set ([details], null when it owned none). */
internal class SentProfile(val record: ProfileRecord, val details: ProfileDetails?)

/**
 * The athlete's profile saves, through the outbox (profile/private-details, data/outbox). [queue] queues one and [pending] lays it over the
 * profile until it's sent; the outbox applies it ([apply]) from what the PDS holds on every attempt: each moved detail is written to its
 * new tier first, then the `actor.profile` record with `swapRecord` (merging this save's fields onto another device's write and trying
 * again when one comes between), then the copies left behind are trimmed, so an attempt that stops partway never loses a detail or shows it
 * wider than either of its visibilities, and the next attempt finishes it.
 */
@SingleIn(SessionScope::class)
@ContributesIntoMap(SessionScope::class)
@StringKey(ProfileSaves.KIND)
@Inject
@Suppress("TooManyFunctions") // Queueing, the overlay, and each step of an attempt: details, the record, the trim.
class ProfileSaves(
    private val db: AppDatabase,
    private val clients: SessionClients,
    private val clock: Clock,
    private val narrowing: TrainingNarrowing,
    logger: Logger,
) : OutboxOperation {
    private val log = logger.withTag("ProfileSaves")
    private val writer = OutboxWriter(db, clients, clock)
    private val payloads = db.profileSavePayloads(clients.did.value, clock)

    /** Queues a follow ([record], at [rkey]) as a put the outbox sends (graph/follows). */
    internal suspend fun queueFollow(rkey: String, record: FollowRecord) {
        writer.put(Nsid.GRAPH_FOLLOW, rkey, FollowRecord.serializer(), record)
    }

    /** Queues deleting the follow at [rkey]: after its put if that's still queued, since both share a hold key. */
    internal suspend fun queueUnfollow(rkey: String) {
        writer.delete(Nsid.GRAPH_FOLLOW, rkey)
    }

    override val kind = KIND
    override val changeKind = RejectedChange.Kind.Profile

    /** The profile saves still queued, oldest first. */
    internal val pending: Flow<List<ProfileSavePayload>> = payloads.pending

    /** Whether a profile save is waiting to upload: true from [queue] until its last write is sent. */
    val waiting: Flow<Boolean> = payloads.waiting()

    /** The last save sent this session, until the AppView shows it. */
    internal var lastSent: SentProfile? = null

    /** Every detail the last save sent left set, whatever their visibility; null before one that owned details. */
    val sentDetails: StateFlow<ProfileDetails?>
        field = MutableStateFlow<ProfileDetails?>(null)

    internal suspend fun queued(): List<ProfileSavePayload> = pending.first()

    /** Queues [payload], storing [avatarBytes] for its [ProfileSavePayload.avatar]. */
    internal suspend fun queue(payload: ProfileSavePayload, avatarBytes: ByteArray? = null) {
        val avatar = payload.avatar
        val blob =
            if (avatar != null && avatarBytes != null) OutboxBlobEntity(avatar.key, clients.did.value, avatarBytes, avatar.mimeType)
            else null
        payloads.queue(Nsid.ACTOR_PROFILE, ProfileRecord.RKEY, payload, blob = blob)
    }

    override suspend fun apply(row: OutboxEntity) {
        val payload = payloads.of(row)
        // Another device's write between this read and the put: read again and merge onto it.
        retry(swapPolicy) {
            runSuspendCatching { applyOnce(row, payload) }
                .onFailure { if (it.isInvalidSwap()) log.i { "The profile changed while saving; merging again" } }
                .getOrThrow()
        }
    }

    private suspend fun applyOnce(row: OutboxEntity, payload: ProfileSavePayload) {
        val stored = clients.readOwnRepoRecord(Nsid.ACTOR_PROFILE, ProfileRecord.RKEY)
        val current = stored?.value
        val cid = stored?.cid
        val existing = current?.let { AtJson.decodeFromJsonElement(ProfileRecord.serializer(), it) }
        val plan = payload.details?.let { plan(row, existing, it) }
        // 1. Every detail into its new home, keeping the copy in a tier it's moving out of (a cleared detail goes in step 3).
        val written = plan?.writeFirst()
        // 2. The public record: this save's fields over the record as it is now.
        var record = RecordMerge.apply(current ?: newRecord(), payload.changes)
        if (plan != null) record = record.with("details", plan.public?.let { AtJson.encodeToJsonElement(ProfileDetails.serializer(), it) })
        payload.avatar?.let { record = record.with("avatar", uploadAvatar(it)) }
        val saved = AtJson.decodeFromJsonElement(ProfileRecord.serializer(), record)
        if (saved.followPolicy == FollowPolicy.APPROVE && existing?.followPolicy.toFollowPolicy() != FollowPolicy.APPROVE) {
            // Everyone who follows now is approved before the policy turns, so a failure leaves it open.
            approveCurrentFollowers(clients, clock)
        }
        clients.pds.procedure(
            PutRecord.method,
            PutRecord.Input(clients.did, Nsid.ACTOR_PROFILE, ProfileRecord.RKEY, record, swapRecord = cid),
        )
        // 3. Trim the copies left behind, and drop what was cleared.
        if (plan != null && written != null) plan.trim(written)
        lastSent = SentProfile(saved, plan?.all)
        if (plan != null) sentDetails.value = plan.all
    }

    /** Where every detail goes once [queued] is laid over what [existing] and the tier spaces hold now. */
    private suspend fun plan(row: OutboxEntity, existing: ProfileRecord?, queued: QueuedDetails): DetailsPlan {
        val current = clients.tiers.own()
        val groups = queued.owned
        // The groups this save doesn't own keep their current values and visibility.
        val (currentDetails, currentVisibility) = ownDetails(existing, current)
        val (all, visibility) =
            (DetailGroup.entries - groups).fold(queued.details to queued.shownTo) { (details, shown), group ->
                group.copy(currentDetails, details) to group.withVisibility(shown, group.visibility(currentVisibility))
            }
        narrowTrainingFirst(row, currentDetails, currentVisibility, all, visibility)
        return DetailsPlan(current, all, visibility)
    }

    /**
     * When this save narrows the training's visibility (or sets training that isn't Public where none is saved), narrows what reveals it
     * more widely first ([TrainingNarrowing]), so a failure stops the save with the training still at its old visibility.
     */
    private suspend fun narrowTrainingFirst(
        row: OutboxEntity,
        savedDetails: ProfileDetails,
        savedVisibility: DetailsVisibility,
        details: ProfileDetails,
        visibility: DetailsVisibility,
    ) {
        if (!DetailGroup.Training.isSet(details)) return
        // Without saved training (cleared, or never set), zones from earlier training may be anywhere, so any tier but Public narrows them.
        val from =
            if (DetailGroup.Training.isSet(savedDetails)) DetailGroup.Training.visibility(savedVisibility) ?: Visibility.SELF
            else Visibility.PUBLIC
        val to = DetailGroup.Training.visibility(visibility) ?: Visibility.SELF
        if (Visibility.rank(to) > Visibility.rank(from)) narrowing.narrowTo(to, queuedBefore = row.id)
    }

    /** Each detail's tier record now ([current]) and once saved: [all] the details, each group at its [visibility]. */
    private inner class DetailsPlan(
        val current: Map<String, ProfileDetails>,
        val all: ProfileDetails,
        visibility: DetailsVisibility,
    ) {
        private val placed = DetailGroup.entries.filter { it.isSet(all) }.groupBy { it.visibility(visibility) ?: Visibility.SELF }
        private val final = AthleteSpaces.TIERS.associateWith { tier -> all.only(placed[tier].orEmpty()) }

        /** The record's details: only the public ones, null when there are none. */
        val public: ProfileDetails? = all.only(placed[Visibility.PUBLIC].orEmpty()).takeUnless { it == ProfileDetails() }

        suspend fun writeFirst(): Map<String, ProfileDetails> {
            // Every tier left holding details gets a current managing app, even when this save doesn't change its record: re-saving is how
            // an athlete whose mutuals were refused (the AppView's DID changed) lets them back in.
            for (tier in AthleteSpaces.TIERS) if (final.getValue(tier) != ProfileDetails()) clients.tiers.ensure(tier)
            return AthleteSpaces.TIERS.associateWith { tier ->
                val now = current.getValue(tier)
                val target = final.getValue(tier)
                val leaving = DetailGroup.entries.filter { it.isSet(now) && !it.isSet(target) && it.isSet(all) }
                val first = kept(tier, leaving.fold(target) { acc, group -> group.copy(now, acc) })
                if (first != now && !first.isEmpty()) clients.tiers.put(tier, first) else now
            }
        }

        suspend fun trim(written: Map<String, ProfileDetails>) {
            for (tier in AthleteSpaces.TIERS) {
                val target = kept(tier, final.getValue(tier))
                when {
                    target == written.getValue(tier) -> Unit
                    target.isEmpty() -> clients.tiers.delete(tier)
                    else -> clients.tiers.put(tier, target)
                }
            }
        }

        /**
         * [details] with the fields [tier]'s stored details hold that this version doesn't know, so a save drops none and they stay in that
         * tier (data/outbox); compared with what's stored, it differs only in what this version knows.
         */
        private fun kept(tier: String, details: ProfileDetails): ProfileDetails =
            AtJson.keepingUnknown(ProfileDetails.serializer(), details, current.getValue(tier))

        /** No detail this version knows: what's left would be only fields it doesn't. */
        private fun ProfileDetails.isEmpty(): Boolean = copy(unknownFields = JsonObject(emptyMap())) == ProfileDetails()
    }

    private fun newRecord(): JsonObject =
        AtJson.encodeToJsonElement(ProfileRecord.serializer(), ProfileRecord(createdAt = clock.now())).jsonObject

    /**
     * Uploads the queued picture on each attempt: a blob no record names yet isn't kept by the PDS, so an earlier upload can't be reused.
     */
    private suspend fun uploadAvatar(avatar: QueuedAvatar) =
        AtJson.encodeToJsonElement(
            BlobRef.serializer(),
            clients.pds.uploadBlob(checkNotNull(db.outbox().blob(avatar.key)) { "The queued picture is missing" }.bytes, avatar.mimeType),
        )

    private fun JsonObject.with(key: String, value: JsonElement?) = RecordMerge.apply(this, listOf(FieldChange(listOf(key), value)))

    internal fun newAvatarKey(): String = "avatar/${Tid.next(clock)}"

    companion object {
        const val KIND = "saveProfile"
        private const val SWAP_ATTEMPTS = 3

        /** Tries a save up to [SWAP_ATTEMPTS] times while it meets another device's write, at once each time. */
        private val swapPolicy: RetryPolicy<Throwable> =
            stopAtAttempts<Throwable>(SWAP_ATTEMPTS) + continueIf { it.failure.isInvalidSwap() }
    }
}

/**
 * [record] with [queued] saves' fields laid over it, in order: what the athlete's own screens show until they're sent. Pictures not yet
 * uploaded aren't shown; a removed one is.
 */
internal fun ProfileRecord?.withQueued(queued: List<ProfileSavePayload>, clock: Clock): ProfileRecord? {
    if (queued.isEmpty()) return this
    val base = AtJson.encodeToJsonElement(ProfileRecord.serializer(), this ?: ProfileRecord(createdAt = clock.now())).jsonObject
    return AtJson.decodeFromJsonElement(ProfileRecord.serializer(), RecordMerge.apply(base, queued.flatMap { it.changes }))
}

/** [details] and [visibility] with each [queued] save's owned groups laid over them, in order. */
internal fun OwnDetails.withQueued(queued: List<ProfileSavePayload>): OwnDetails =
    queued
        .mapNotNull { it.details }
        .fold(this) { acc, saved ->
            saved.owned.fold(acc) { (details, visibility), group ->
                OwnDetails(
                    group.copy(saved.details, details),
                    // As the save applies it ([QueuedDetails.shownTo]): a group with no visibility is one left unset.
                    group.withVisibility(visibility, saved.visibility[group.name]),
                )
            }
        }

/**
 * The training's visibility the athlete's queued profile saves give it, the last one that sets training winning; null when none does. Zones
 * placed meanwhile go no wider than this ([ActivityZonesStore][io.github.solcott.activitytracker.data.activity.ActivityZonesStore]).
 */
internal suspend fun AppDatabase.queuedTrainingVisibility(did: String, clock: Clock): String? =
    profileSavePayloads(did, clock)
        .pending
        .first()
        .mapNotNull { it.details }
        .lastOrNull { DetailGroup.Training in it.owned && DetailGroup.Training.isSet(it.details) }
        ?.let { it.visibility[DetailGroup.Training.name] ?: Visibility.SELF }

/** [did]'s queued [ProfileSaves.KIND] operations. */
internal fun AppDatabase.profileSavePayloads(did: String, clock: Clock): OutboxPayloads<ProfileSavePayload> =
    OutboxPayloads(this, did, clock, ProfileSaves.KIND, ProfileSavePayload.serializer())
