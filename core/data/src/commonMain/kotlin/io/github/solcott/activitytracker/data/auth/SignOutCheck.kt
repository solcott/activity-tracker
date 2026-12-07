package io.github.solcott.activitytracker.data.auth

import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.activity.UploadQueue
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.export.DataExports
import io.github.solcott.activitytracker.data.importsave.ImportSaves
import kotlinx.coroutines.flow.first

/** Asks, at the moment the athlete chooses to end the session, what would be left behind (auth/account-page). */
@Inject
class SignOutCheck(
    private val queue: UploadQueue,
    private val saves: ImportSaves,
    private val exports: DataExports,
    private val clients: SessionClients,
) {
    /** What's pending for this account now, or null with nothing to ask about. */
    suspend fun pending(): PendingWork? {
        val summary = queue.summary.first()
        val changes = summary.own + summary.imported + summary.other + summary.refused
        val importSaving = saves.hasSaves(clients.did)
        val exportPending = exports.hasExport(clients.did)
        return if (changes == 0 && !importSaving && !exportPending) null else PendingWork(changes, importSaving, exportPending)
    }
}
