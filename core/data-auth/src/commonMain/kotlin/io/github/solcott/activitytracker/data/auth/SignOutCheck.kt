package io.github.solcott.activitytracker.data.auth

import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.di.SessionClients

/** Asks, at the moment the athlete chooses to end the session, what would be left behind (auth/account-page). */
@Inject
class SignOutCheck(private val checks: Set<PendingWorkCheck>, private val clients: SessionClients) {
    /** What's pending for this account now, or null with nothing to ask about. */
    suspend fun pending(): PendingWork? {
        val work = checks.fold(NONE) { work, check -> check.addTo(clients.did, work) }
        return work.takeIf { it != NONE }
    }

    private companion object {
        val NONE = PendingWork(changes = 0, importSaving = false, exportPending = false)
    }
}
