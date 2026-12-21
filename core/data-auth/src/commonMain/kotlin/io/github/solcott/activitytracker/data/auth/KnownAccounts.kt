package io.github.solcott.activitytracker.data.auth

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.KnownAccountEntity
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** An account that signed in on this device, as sign-in offers it. */
data class KnownAccount(val did: Did, val handle: Handle, val displayName: String?, val avatarUrl: String?)

/**
 * The accounts signed in on this device (auth/handle-typeahead, design D1), most recent first, at most 10: remembered by every completed
 * sign-in, given a name and avatar once the session reads the athlete's own profile, and forgotten by a sign-out that asks to, by leaving,
 * or from sign-in's list. They stay on this device: nothing here is ever sent anywhere.
 */
@SingleIn(AppScope::class)
@Inject
class KnownAccounts(private val db: AppDatabase, private val clock: Clock = Clock.System) {
    val accounts: Flow<List<KnownAccount>> =
        db.knownAccounts().observe().map { rows ->
            rows.map { KnownAccount(Did(it.did), Handle(it.handle), it.displayName, it.avatarUrl) }
        }

    /** A completed sign-in as [did] with [handle]: newest first, keeping the name and avatar already known for it. */
    suspend fun remember(did: Did, handle: Handle) {
        val known = db.knownAccounts().get(did.value)
        db.knownAccounts()
            .signedIn(
                KnownAccountEntity(
                    did = did.value,
                    handle = handle.value,
                    displayName = known?.displayName,
                    avatarUrl = known?.avatarUrl,
                    lastSignedInAt = clock.now().toEpochMilliseconds(),
                ),
            )
    }

    /** [did]'s handle, name and avatar as its own profile shows them now; nothing when it isn't remembered (it was forgotten meanwhile). */
    suspend fun refresh(did: Did, handle: Handle, displayName: String?, avatarUrl: String?) {
        // An unverified handle keeps the last one that verified; the name and picture still follow the profile.
        val shown = if (handle == Handle.INVALID) db.knownAccounts().get(did.value)?.handle ?: return else handle.value
        db.knownAccounts().refresh(did.value, shown, displayName?.takeIf { it.isNotBlank() }, avatarUrl)
    }

    suspend fun forget(did: Did) = db.knownAccounts().delete(did.value)
}
