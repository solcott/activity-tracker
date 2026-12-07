package io.github.solcott.activitytracker.data.clubs

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.auth.AccountCleanup
import io.github.solcott.activitytracker.lexicon.Did

/** The athlete's sessions as clubs go with their own (clubs/club-hosting); an expiry keeps them for signing back in. */
@ContributesIntoSet(AppScope::class)
@Inject
class ClubSessionCleanup(private val sessions: GroupSessionStore) : AccountCleanup {
    override val order: Int = ORDER

    override suspend fun signedOut(did: Did) {
        sessions.signedOut(did)
    }

    companion object {
        /** After an export is cancelled (`DataExportCleanup`). */
        const val ORDER = 30
    }
}
