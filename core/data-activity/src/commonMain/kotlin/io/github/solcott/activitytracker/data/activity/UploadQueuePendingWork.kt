package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.auth.PendingWork
import io.github.solcott.activitytracker.data.auth.PendingWorkCheck
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did
import kotlinx.coroutines.flow.first

/** Changes not yet uploaded, the session's own account's ([UploadQueue] is the session's), are pending work. */
@ContributesIntoSet(SessionScope::class)
@Inject
class UploadQueuePendingWork(private val queue: UploadQueue) : PendingWorkCheck {
    override suspend fun addTo(did: Did, work: PendingWork): PendingWork {
        val summary = queue.summary.first()
        return work.copy(changes = work.changes + summary.own + summary.imported + summary.other + summary.refused)
    }
}
