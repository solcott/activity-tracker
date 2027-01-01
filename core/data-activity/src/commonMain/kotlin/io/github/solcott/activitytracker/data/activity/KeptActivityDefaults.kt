package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.auth.AccountCleanup
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityDefaultsRecord

/**
 * The activity defaults an account last read or saved on this device (feed/activity-visibility, Defaults unreadable), so a new activity
 * started while they can't be read starts from them instead of from a guess. One `key_value` row per account, dropped as it signs out.
 */
internal object KeptActivityDefaults {
    suspend fun read(db: AppDatabase, did: Did): ActivityDefaultsRecord? =
        db.keyValue().get(key(did))?.let { kept ->
            runCatching { AtJson.decodeFromString(ActivityDefaultsRecord.serializer(), kept) }.getOrNull()
        }

    suspend fun keep(db: AppDatabase, did: Did, defaults: ActivityDefaultsRecord) =
        db.keyValue().put(KeyValueEntity(key(did), AtJson.encodeToString(ActivityDefaultsRecord.serializer(), defaults)))

    suspend fun forget(db: AppDatabase, did: Did) = db.keyValue().delete(key(did))

    private fun key(did: Did) = "activityDefaults.${did.value}"
}

/** The defaults kept for an account are its alone, on this device. */
@ContributesIntoSet(AppScope::class)
@Inject
class ActivityDefaultsCleanup(private val db: AppDatabase) : AccountCleanup {
    override suspend fun signedOut(did: Did) = KeptActivityDefaults.forget(db, did)
}
