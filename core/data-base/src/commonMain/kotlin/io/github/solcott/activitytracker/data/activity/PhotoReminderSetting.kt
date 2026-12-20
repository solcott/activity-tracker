package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Whether forms on this device remind the athlete of photos they're about to post with no description (feed/photo-descriptions): on until
 * Don't remind me turns it off, and Activity defaults turns it back on. A device's choice, not the account's, so kept in `key_value`.
 */
@SingleIn(AppScope::class)
@Inject
class PhotoReminderSetting(private val db: AppDatabase) {
    /** Whether the reminder shows, as it changes. */
    val enabled: Flow<Boolean> = db.keyValue().observe(KEY).map { it != OFF }

    suspend fun set(enabled: Boolean) {
        if (enabled) db.keyValue().delete(KEY) else db.keyValue().put(KeyValueEntity(KEY, OFF))
    }

    private companion object {
        const val KEY = "photos.describeReminder"
        const val OFF = "off"
    }
}
