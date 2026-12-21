package io.github.solcott.activitytracker.data.auth

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Whether sign-in on this device also searches all Bluesky accounts (auth/handle-typeahead): off until the person turns it on under the
 * handle field, and off again from there or Settings. A device's choice, not an account's, so kept in `key_value`; the AppView never learns
 * it.
 */
@SingleIn(AppScope::class)
@Inject
class BlueskySearchSetting(private val db: AppDatabase) {
    /** Whether the search is on, as it changes. */
    val enabled: Flow<Boolean> = db.keyValue().observe(KEY).map { it == ON }

    suspend fun isEnabled(): Boolean = enabled.first()

    suspend fun set(enabled: Boolean) {
        if (enabled) db.keyValue().put(KeyValueEntity(KEY, ON)) else db.keyValue().delete(KEY)
    }

    private companion object {
        const val KEY = "signIn.searchBluesky"
        const val ON = "on"
    }
}
