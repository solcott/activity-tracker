package io.github.solcott.activitytracker.data

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.activity.OutboxOperations
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.TrainingNarrowing
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.profile.ProfileSaves
import kotlin.coroutines.CoroutineContext
import kotlin.time.Clock

/**
 * A [ProfileRepository] over [clients] whose saves are queued in a database of their own, which [send] sends (profile/private-details). Its
 * queries run on [queryContext] when given (a test dispatcher keeps them on the test's scheduler), else on Room's own threads.
 */
class TestProfiles(
    clients: SessionClients,
    clock: Clock = Clock.System,
    narrowing: TrainingNarrowing = TrainingNarrowing { _, _ -> },
    queryContext: CoroutineContext? = null,
) {
    private val db = inMemoryDatabase(queryContext)
    val saves = ProfileSaves(db, clients, clock, narrowing, Logger)
    val repository = ProfileRepository(clients, clock, Logger, saves).also { senders[it] = this }
    val outbox = OutboxProcessor(db, clients, Logger, operations = OutboxOperations.of(saves))

    /** Sends the queued saves; returns how many weren't sent. */
    suspend fun send(): Int = outbox.drain()
}

private val senders = java.util.WeakHashMap<ProfileRepository, TestProfiles>()

/** Sends the saves queued by a repository [TestProfiles] made; returns how many weren't sent. */
suspend fun ProfileRepository.send(): Int = checkNotNull(senders[this]) { "Not a TestProfiles repository" }.send()
