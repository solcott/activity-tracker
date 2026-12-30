package io.github.solcott.activitytracker.data.goals

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.auth.AccountCleanup
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.metPeriod
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/**
 * Which met goals this device has already celebrated (goals/goals-page "A met goal's moment plays once a period"): per goal, the start of
 * the last period whose moment played. Kept in one `key_value` row per account, on this device only. Whether a goal is met is never kept:
 * the AppView decides that on every read. The row holds one entry per goal, overwritten by its next period, so it can't outgrow the goals.
 */
@SingleIn(SessionScope::class)
@Inject
class GoalCelebrations(private val db: AppDatabase, private val clients: SessionClients) {
    private val lock = Mutex()

    /**
     * The goals of [goals] whose met moment is still to play. [goals] must be every goal the AppView just served, paused ones included, and
     * never what a failed load left: entries of goals not among them are dropped. The first call on a device counts what is already met as
     * played, so a new install, a sign-in or an update never plays them.
     */
    suspend fun due(goals: List<GoalView>): Set<AtUri> = lock.withLock {
        val met = goals.mapNotNull { goal -> goal.metPeriod?.let { goal.uri to it } }.toMap()
        val held = read()
        if (held == null) {
            write(met.mapKeys { it.key.value })
            return@withLock emptySet()
        }
        val served = goals.mapTo(HashSet()) { it.uri.value }
        val kept = held.filterKeys { it in served }
        if (kept.size != held.size) write(kept)
        met.filter { (uri, period) -> kept[uri.value] != period }.keys
    }

    /** Remembers that [goal]'s moment played for the period it is met in. Finishes even when the screen that played it goes away. */
    suspend fun played(goal: GoalView) {
        val period = goal.metPeriod ?: return
        withContext(NonCancellable) { lock.withLock { write(read().orEmpty() + (goal.uri.value to period)) } }
    }

    /** What is held, or null when nothing is or it can't be read as it was written. */
    private suspend fun read(): Map<String, String>? =
        db.keyValue().get(keyOf(clients.did))?.let { runCatching { AtJson.decodeFromString(PLAYED, it) }.getOrNull() }

    private suspend fun write(played: Map<String, String>) =
        db.keyValue().put(KeyValueEntity(keyOf(clients.did), AtJson.encodeToString(PLAYED, played)))

    companion object {
        private val PLAYED = MapSerializer(String.serializer(), String.serializer())

        fun keyOf(account: Did) = "goal.celebrated:${account.value}"
    }
}

/** Which goals this device celebrated goes when the athlete signs out or leaves; signing in again counts met goals as played. */
@ContributesIntoSet(AppScope::class)
@Inject
class GoalCelebrationsCleanup(private val db: AppDatabase) : AccountCleanup {
    override val order: Int = ORDER

    override suspend fun signedOut(did: Did) = db.keyValue().delete(GoalCelebrations.keyOf(did))

    companion object {
        const val ORDER = 70
    }
}
