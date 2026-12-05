package io.github.solcott.activitytracker.data

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.activity.OutboxOperations
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.profile.ProfileSaves
import io.github.solcott.activitytracker.data.profile.TrainingNarrowing
import kotlin.time.Clock

/** A [ProfileRepository] over [clients] whose saves are queued in a database of their own, which [send] sends (profile/private-details). */
class TestProfiles(
    clients: SessionClients,
    clock: Clock = Clock.System,
    narrowing: TrainingNarrowing = TrainingNarrowing { _, _ -> },
) {
    private val db = inMemoryDatabase()
    val saves = ProfileSaves(db, clients, clock, narrowing, Logger)
    val repository = ProfileRepository(clients, clock, Logger, saves).also { senders[it] = this }
    val outbox = OutboxProcessor(db, clients, Logger, operations = OutboxOperations.of(saves))

    /** Sends the queued saves; returns how many weren't sent. */
    suspend fun send(): Int = outbox.drain()
}

private val senders = java.util.WeakHashMap<ProfileRepository, TestProfiles>()

/** Sends the saves queued by a repository [TestProfiles] made; returns how many weren't sent. */
suspend fun ProfileRepository.send(): Int = checkNotNull(senders[this]) { "Not a TestProfiles repository" }.send()
