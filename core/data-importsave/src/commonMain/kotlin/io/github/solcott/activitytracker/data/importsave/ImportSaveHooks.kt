package io.github.solcott.activitytracker.data.importsave

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.auth.AccountCleanup
import io.github.solcott.activitytracker.data.auth.PendingWork
import io.github.solcott.activitytracker.data.auth.PendingWorkCheck
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did

/** Signing out stops the account's batch saves and drops them (feed/batch-import). */
@ContributesIntoSet(AppScope::class)
@Inject
class ImportSaveCleanup(private val saves: ImportSaves) : AccountCleanup {
    override val order: Int = ORDER

    override suspend fun signedOut(did: Did) {
        saves.signedOut(did)
    }

    companion object {
        /** Before an export is cancelled. */
        const val ORDER = 10
    }
}

/** A save not yet finished is pending work. */
@ContributesIntoSet(SessionScope::class)
@Inject
class ImportSavePendingWork(private val saves: ImportSaves) : PendingWorkCheck {
    override suspend fun addTo(did: Did, work: PendingWork) = if (saves.hasSaves(did)) work.copy(importSaving = true) else work
}
