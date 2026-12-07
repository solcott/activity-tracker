package io.github.solcott.activitytracker.data.profile

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.auth.AccountCleanup
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.lexicon.Did

/** Recent searches are the account's alone, on this device (graph/recent-searches). */
@ContributesIntoSet(AppScope::class)
@Inject
class RecentSearchesCleanup(private val db: AppDatabase) : AccountCleanup {
    override val order: Int = ORDER

    override suspend fun signedOut(did: Did) {
        RecentSearches.signedOut(db, did)
    }

    companion object {
        const val ORDER = 40
    }
}
