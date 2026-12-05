package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.gear.GearCollections
import io.github.solcott.activitytracker.data.gear.GearDefaults
import io.github.solcott.activitytracker.data.gear.GearSaves
import io.github.solcott.activitytracker.data.profile.ProfileSaves
import io.github.solcott.activitytracker.lexicon.AtUri

/**
 * A kind of queued operation (data/outbox): a change that may take several writes, queued as one outbox row whose `operation` names the
 * kind and whose `payload` says what the athlete wants. [OutboxProcessor] runs [apply] on every attempt, which reads what the PDS holds now
 * and makes the writes left, so running it again after a failure at any point finishes the change. A failure is classified as a single
 * write's is: one that may pass stops the run and is tried again, a refusal holds the row's hold key until the athlete retries or discards
 * it.
 */
interface OutboxOperation {
    /** The `operation` value of this kind's rows. */
    val kind: String

    /** What a refused one is listed as in the upload queue. */
    val changeKind: RejectedChange.Kind

    /** Applies [row]'s payload to what the PDS holds now. Must reach the same end state from any point an earlier attempt stopped at. */
    suspend fun apply(row: OutboxEntity)

    /**
     * The athlete discarded [row] ([RejectedChanges.discard]): forgets what it laid over the screens, and returns the activities whose
     * cached views should be read again.
     */
    suspend fun discarded(row: OutboxEntity): List<AtUri> = emptyList()
}

/** The session's operation kinds, by [OutboxOperation.kind]. */
interface OutboxOperations {
    /** The kind [kind], or null if this session has none by that name. */
    fun of(kind: String): OutboxOperation?

    companion object {
        /** No operations: a processor that sends only `put` and `delete` rows, as tests that queue nothing else build. */
        val None: OutboxOperations =
            object : OutboxOperations {
                override fun of(kind: String): OutboxOperation? = null
            }

        /** [kinds] by kind. */
        fun of(vararg kinds: OutboxOperation): OutboxOperations = of { kinds.toList() }

        /**
         * The kinds [kinds] lists, asked for when a row is first applied: a kind may itself need the processor (a move's zones write
         * through it), so the processor is made before them.
         */
        fun of(kinds: () -> List<OutboxOperation>): OutboxOperations {
            val byKind by lazy { kinds().associateBy { it.kind } }
            return object : OutboxOperations {
                override fun of(kind: String) = byKind[kind]
            }
        }
    }
}

/** The signed-in session's operation kinds, each made when a row of it is first applied, since some need the processor themselves. */
@SingleIn(SessionScope::class)
@ContributesBinding(SessionScope::class)
@Inject
class SessionOutboxOperations(
    moves: Lazy<ActivityMoves>,
    gear: Lazy<GearSaves>,
    profile: Lazy<ProfileSaves>,
    gearDefaults: Lazy<GearDefaults>,
    gearCollections: Lazy<GearCollections>,
    selfRecords: Lazy<SelfRecordSaves>,
) : OutboxOperations {
    private val kinds = OutboxOperations.of {
        listOf(moves.value, gear.value, profile.value, gearDefaults.value, gearCollections.value, selfRecords.value)
    }

    override fun of(kind: String): OutboxOperation? = kinds.of(kind)
}
