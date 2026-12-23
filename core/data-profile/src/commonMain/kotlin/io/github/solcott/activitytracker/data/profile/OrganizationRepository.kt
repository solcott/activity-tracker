package io.github.solcott.activitytracker.data.profile

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.readOwnRepoRecord
import io.github.solcott.activitytracker.data.activity.undoingOnFailure
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.GetProfile
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationRecord
import io.github.solcott.activitytracker.lexicon.app.clampText
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import io.github.solcott.activitytracker.lexicon.keepingUnknown
import io.github.solcott.dataresult.Outcome
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The account's own organization declaration (clubs/organization-accounts): a public `actor.organization` at rkey `self` in its repo,
 * written and deleted through the outbox (data/outbox). Until the write is sent, [own] answers what this session saved, so the settings
 * show it at once; the profile shows it once the AppView indexes it.
 */
@SingleIn(SessionScope::class)
@Inject
class OrganizationRepository(
    private val clients: SessionClients,
    private val writer: OutboxWriter,
    private val outbox: OutboxProcessor,
    private val clock: Clock,
) {
    private val names = NameChecks(clients)

    /**
     * The reservation the account's [name] falls under for someone else (identity/reserved-names), for the settings' notice; null when none
     * or the check fails.
     */
    suspend fun reservedName(name: String): String? = names.reservedFor(name, clients.did)

    /**
     * The reservation the account's display name, as its profile record holds it, falls under for someone else, or null: none, no name, or
     * a read or check that failed.
     */
    suspend fun reservedOwnName(): String? = runSuspendCatching {
        clients.ownProfileRecord()?.displayName
    }
        .getOrNull()
        ?.let { reservedName(it) }

    /**
     * Where the account's brand review stands (clubs/organization-accounts), from its own profile view, the one view that carries it: a
     * `BrandReview` value, or null when it declares no brand or the AppView hasn't indexed it as one. A failed read throws.
     */
    suspend fun brandReview(): String? =
        clients.appView.query(GetProfile.method, GetProfile.Params(clients.did.value)).organization?.brandReview

    /** The signed-in account's handle, as the session holds it. */
    val handle: String
        get() = clients.handle.value

    private val mutex = Mutex()

    /** The signed-in account, which the record declares. */
    val self: Did
        get() = clients.did

    /** This session's last change: the record saved, or [Undeclared]; null when it changed nothing. */
    private var pending: Pending? = null

    /** The account's declaration as its PDS holds it, with this session's change laid over it; null when it declares none. */
    suspend fun own(): OrganizationRecord? {
        val change = pending
        return if (change != null) {
            (change as? Pending.Saved)?.record
        } else {
            clients.readOwnRepoRecord(Nsid.ACTOR_ORGANIZATION, RKEY)?.let { AtJson.decodeOrNull(OrganizationRecord.serializer(), it.value) }
        }
    }

    /** [own], for a screen's load. */
    fun ownOutcome(): Flow<Outcome<OrganizationRecord?>> = outcomeFlow { own() }

    /**
     * Declares the account an organization of [kind] (an unknown one saved as a trail organization), with [about] and [contact] trimmed and
     * held to their limits (blank ones left out), naming [club] as the club that posts its trail updates (never for a brand). A rewrite
     * keeps the first `createdAt`.
     */
    suspend fun save(kind: String, about: String?, contact: String?, club: Did?) {
        val before = own()
        val built =
            OrganizationRecord(
                kind = kind.takeIf { it in OrganizationKind.all } ?: OrganizationKind.TRAIL_ORGANIZATION,
                createdAt = before?.createdAt ?: clock.now(),
                about = about?.trim()?.let { ActivityRecord.clampText(it, OrganizationRecord.MAX_ABOUT_GRAPHEMES) }?.ifEmpty { null },
                contact = contact?.trim()?.let { ActivityRecord.clampText(it, OrganizationRecord.MAX_CONTACT_GRAPHEMES) }?.ifEmpty { null },
                // A brand never links a club (clubs/organization-accounts).
                club = club?.takeIf { it != clients.did && kind != OrganizationKind.BRAND },
            )
        // The fields another version or app wrote stay (data/outbox).
        val record = AtJson.keepingUnknown(OrganizationRecord.serializer(), built, before)
        change(Pending.Saved(record)) { writer.put(Nsid.ACTOR_ORGANIZATION, RKEY, OrganizationRecord.serializer(), record) }
    }

    /** Ends the declaration: deletes the record, which ends any link and grant the organization had. */
    suspend fun undeclare() {
        change(Pending.Undeclared) { writer.delete(Nsid.ACTOR_ORGANIZATION, RKEY) }
    }

    /** Forgets this session's change, since its refused write was discarded: [own] reads the PDS again. */
    suspend fun discarded() {
        mutex.withLock { pending = null }
    }

    private suspend fun change(next: Pending, queue: suspend () -> Unit) {
        mutex.withLock {
            val previous = pending
            pending = next
            undoingOnFailure({ pending = previous }) { queue() }
        }
        outbox.drain()
    }

    private sealed interface Pending {
        data class Saved(val record: OrganizationRecord) : Pending

        data object Undeclared : Pending
    }

    companion object {
        /** The record's one key. */
        const val RKEY = "self"
    }
}
