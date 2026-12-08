package io.github.solcott.activitytracker.data.segments

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.auth.AccountCleanup
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.lexicon.Did

/** Live segments Record loaded are the account's alone, on this device (record/live-segments). */
@ContributesIntoSet(AppScope::class)
@Inject
class LiveSegmentsCleanup(private val db: AppDatabase) : AccountCleanup {
    override val order: Int = ORDER

    override suspend fun signedOut(did: Did) {
        LiveSegmentStore.signedOut(db, did)
    }

    companion object {
        const val ORDER = 50
    }
}
