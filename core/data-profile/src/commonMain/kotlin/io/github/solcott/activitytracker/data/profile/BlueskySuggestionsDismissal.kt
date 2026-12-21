package io.github.solcott.activitytracker.data.profile

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.auth.AccountCleanup
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Whether the athlete dismissed their Bluesky suggestions (graph/bluesky-suggestions): one flag per account on this device, which hides
 * them in the feed and Search alike. Never written to a record.
 */
@SingleIn(SessionScope::class)
@Inject
class BlueskySuggestionsDismissal(private val db: AppDatabase, private val clients: SessionClients) {
    val dismissed: Flow<Boolean> = db.keyValue().observe(key(clients.did)).map { it != null }

    suspend fun dismiss() = db.keyValue().put(KeyValueEntity(key(clients.did), DISMISSED))

    companion object {
        private const val DISMISSED = "1"

        internal fun key(did: Did) = "bskySuggestions.dismissed.${did.value}"
    }
}

/** Signing out forgets the account's dismissal on this device; onboarding stays done, so it never opens twice on one device. */
@ContributesIntoSet(AppScope::class)
@Inject
class BlueskySuggestionsCleanup(private val db: AppDatabase) : AccountCleanup {
    override val order: Int = ORDER

    override suspend fun signedOut(did: Did) {
        db.keyValue().delete(BlueskySuggestionsDismissal.key(did))
    }

    companion object {
        const val ORDER = 45
    }
}
