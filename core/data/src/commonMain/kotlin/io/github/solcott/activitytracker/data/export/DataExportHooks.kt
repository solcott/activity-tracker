package io.github.solcott.activitytracker.data.export

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.auth.AccountCleanup
import io.github.solcott.activitytracker.data.auth.PendingWork
import io.github.solcott.activitytracker.data.auth.PendingWorkCheck
import io.github.solcott.activitytracker.data.db.DataExportEntity
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did

/** Signing out or leaving stops the account's export and deletes it, staged files and all (auth/data-export). */
@ContributesIntoSet(AppScope::class)
@Inject
class DataExportCleanup(private val exports: DataExports) : AccountCleanup {
    override val order: Int = ORDER

    override suspend fun signedOut(did: Did) {
        exports.signedOut(did)
    }

    /** An export running or paused reads records as leaving deletes them. */
    override suspend fun holdsLeave(did: Did): Boolean =
        exports.current(did)?.state.let { it == DataExportEntity.STATE_RUNNING || it == DataExportEntity.STATE_PAUSED }

    companion object {
        /** After batch saves stop (`ImportSaveCleanup`). */
        const val ORDER = 20
    }
}

/** An export running or waiting to be saved is pending work. */
@ContributesIntoSet(SessionScope::class)
@Inject
class DataExportPendingWork(private val exports: DataExports) : PendingWorkCheck {
    override suspend fun addTo(did: Did, work: PendingWork) = if (exports.hasExport(did)) work.copy(exportPending = true) else work
}
