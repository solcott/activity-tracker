package io.github.solcott.activitytracker.data.profile

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did

/**
 * Whether onboarding opens (profile/onboarding): once per account on this device, while the app profile has no name, bio or avatar and the
 * athlete has a Bluesky profile to start it from. Finished or skipped is remembered in `key_value`, on this device alone.
 */
@SingleIn(SessionScope::class)
@Inject
class OnboardingCheck(
    private val db: AppDatabase,
    private val clients: SessionClients,
    private val profiles: ProfileRepository,
    private val bluesky: BlueskyProfileReader,
) {
    /** Whether to open onboarding now. A failed read answers no: it's asked again at the next session. */
    suspend fun shouldOpen(): Boolean = runSuspendCatching {
        if (db.keyValue().get(doneKey(clients.did)) != null) return@runSuspendCatching false
        val own = profiles.ownProfileRecord()
        val filled = own != null && (!own.displayName.isNullOrBlank() || !own.description.isNullOrBlank() || own.avatar != null)
        !filled && bluesky.ownProfile() != null
    }
        .getOrDefault(false)

    /** Records onboarding as finished or skipped for this account on this device. */
    suspend fun markDone() = db.keyValue().put(KeyValueEntity(doneKey(clients.did), DONE))

    companion object {
        private const val DONE = "1"

        internal fun doneKey(did: Did) = "onboarding.done.${did.value}"
    }
}
