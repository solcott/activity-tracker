package io.github.solcott.activitytracker.data.inbox

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.auth.AccountCleanup
import io.github.solcott.activitytracker.data.auth.AccountMarks
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.lexicon.Did

/**
 * How far the athlete had read their Inbox on this device goes when they sign out, once their record holds it. A time only this device has,
 * since the session couldn't save it, stays for the session after it: signing in again is what lets it be saved. Leaving drops it anyway.
 */
@ContributesIntoSet(AppScope::class)
@Inject
class InboxCleanup(private val db: AppDatabase) : AccountCleanup {
    override val order: Int = ORDER

    override suspend fun signedOut(did: Did) {
        val onlyHere = db.inboxSeen().get(did.value)?.isAhead == true
        if (!onlyHere || AccountMarks(db).leaving(did) != null) db.inboxSeen().clear(did.value)
    }

    companion object {
        const val ORDER = 60
    }
}
