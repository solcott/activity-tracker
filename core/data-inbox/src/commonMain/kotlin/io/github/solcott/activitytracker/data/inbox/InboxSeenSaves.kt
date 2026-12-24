package io.github.solcott.activitytracker.data.inbox

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.StringKey
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.OutboxOperation
import io.github.solcott.activitytracker.data.activity.RejectedChange
import io.github.solcott.activitytracker.data.activity.readOwn
import io.github.solcott.activitytracker.data.activity.selfSpace
import io.github.solcott.activitytracker.data.activity.writeOwn
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.db.QuietOperations
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.mayPassIfTried
import io.github.solcott.activitytracker.data.profile.AthleteSpaces
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.RKEY
import io.github.solcott.activitytracker.lexicon.app.SeenRecord
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import io.github.solcott.activitytracker.lexicon.encodeToJsonObject
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Sends how far this device has read the Inbox to the athlete's `notification.seen` record (graph/inbox-updates), which only ever moves
 * later: a stored time as late as this device's is left alone, so a device back from days offline makes nothing new again. What it sends is
 * the device's time when it goes, not when it was queued, so several queued ones cost one write.
 *
 * Quiet ([QuietOperations]): nothing about it shows in Uploads, and a refusal is given up here rather than held, since the device keeps its
 * own time and the next one sends it.
 */
@SingleIn(SessionScope::class)
@ContributesIntoMap(SessionScope::class)
@StringKey(InboxSeenSaves.KIND)
@Inject
class InboxSeenSaves(private val db: AppDatabase, private val clients: SessionClients, private val clock: Clock, logger: Logger) :
    OutboxOperation {
    override val kind = KIND
    override val changeKind = RejectedChange.Kind.Settings

    private val log = logger.withTag("InboxSeenSaves")
    private val did
        get() = clients.did.value

    /** Whether this session may write the record: not one signed in before its grant listed it, nor one on a PDS without Spaces. */
    val canSave: Boolean
        get() = clients.canWriteToSpaces(Nsid.NOTIFICATION_SEEN)

    /** Queues sending this device's time when it's ahead of the record and the session may write it. */
    suspend fun queueIfAhead() {
        if (!canSave || db.inboxSeen().get(did)?.isAhead != true) return
        db.outbox()
            .insert(
                OutboxEntity(
                    did = did,
                    operation = KIND,
                    collection = Nsid.NOTIFICATION_SEEN,
                    rkey = SeenRecord.RKEY,
                    recordJson = null,
                    createdAt = clock.now().toEpochMilliseconds(),
                ),
            )
    }

    override suspend fun apply(row: OutboxEntity) {
        if (!canSave) return
        runSuspendCatching { send() }
            .onFailure { e ->
                // What may pass is the outbox's to try again, and an athlete who left stops it. The rest is given up: a refused time would
                // only hold the next one back.
                if (e.mayPassIfTried() || e.saysTheyLeft()) throw e
                log.w(e) { "Couldn't save how far the Inbox was read" }
            }
    }

    /** Whether the athlete left the app, here or on another device, as the outbox tells it: nothing more may be sent for them. */
    private suspend fun Throwable.saysTheyLeft(): Boolean =
        this is AthleteSpaces.AccountLeftException ||
            this is XrpcException && error == SpaceErrors.SPACE_NOT_FOUND && clients.checkStillHere(again = true)

    /**
     * Writes the time unless the record is as late already. A space has no compare-and-swap, so the record is read back: a device that
     * wrote an earlier one in between is written over, at most [ATTEMPTS] times.
     */
    private suspend fun send() {
        repeat(ATTEMPTS) {
            val seen = db.inboxSeen().get(did)?.takeIf { held -> held.isAhead } ?: return
            val stored = stored()
            if (stored != null && stored >= seen.seenAt) {
                db.inboxSeen().recorded(did, stored)
                return
            }
            val record = SeenRecord(seenAt = Instant.fromEpochMilliseconds(seen.seenAt), updatedAt = clock.now())
            val json = AtJson.encodeToJsonObject(SeenRecord.serializer(), record)
            clients.writeOwn(Nsid.NOTIFICATION_SEEN, SeenRecord.RKEY, json, clients.selfSpace)
        }
    }

    private suspend fun stored(): Long? =
        clients
            .readOwn(Nsid.NOTIFICATION_SEEN, SeenRecord.RKEY, clients.selfSpace)
            ?.let { AtJson.decodeOrNull(SeenRecord.serializer(), it) }
            ?.seenAt
            ?.toEpochMilliseconds()

    companion object {
        const val KIND = QuietOperations.PREFIX + "saveInboxSeen"

        private const val ATTEMPTS = 4
    }
}
