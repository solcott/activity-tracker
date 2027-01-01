package io.github.solcott.activitytracker.data.db

import androidx.room3.ColumnInfo
import androidx.room3.ConstructedBy
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.room3.Transaction
import androidx.room3.Upsert
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import io.github.solcott.activitytracker.lexicon.Nsid
import kotlinx.coroutines.flow.Flow

const val DATABASE_NAME = "activity-tracker.db"

/**
 * Adds every schema migration to a platform's builder. Hand-written rather than `@Database(autoMigrations = ...)`: Kotlin/Native's backend
 * crashes lowering the `AutoMigration` annotation.
 */
fun <T : RoomDatabase> RoomDatabase.Builder<T>.addAppMigrations(): RoomDatabase.Builder<T> =
    addMigrations(
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
        MIGRATION_5_6,
        MIGRATION_6_7,
        MIGRATION_7_8,
        MIGRATION_8_9,
        MIGRATION_9_10,
        MIGRATION_10_11,
        MIGRATION_11_12,
        MIGRATION_12_13,
        MIGRATION_13_14,
        MIGRATION_14_15,
        MIGRATION_15_16,
        MIGRATION_16_17,
        MIGRATION_17_18,
        MIGRATION_18_19,
        MIGRATION_19_20,
        MIGRATION_20_21,
        MIGRATION_21_22,
        MIGRATION_22_23,
        MIGRATION_23_24,
    )

/** Runs one statement: `execSQL` blocks on most platforms and suspends on the web, so it has no common form. */
internal expect suspend fun SQLiteConnection.runSql(sql: String)

/** 1 → 2: an outbox write can target one of the athlete's tier spaces. */
private val MIGRATION_1_2 = Migration(1, 2) { it.runSql("ALTER TABLE outbox ADD COLUMN space TEXT") }

/** 2 → 3: one blob shared by several outbox writes (a logbook's original file, named by each of its dives' sources). */
private val MIGRATION_2_3 =
    Migration(2, 3) {
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `outbox_blob` (`key` TEXT NOT NULL, `did` TEXT NOT NULL, `bytes` BLOB NOT NULL, " +
                "`mimeType` TEXT NOT NULL, `ref` TEXT, PRIMARY KEY(`key`))",
        )
        it.runSql("ALTER TABLE outbox ADD COLUMN blobKey TEXT")
    }

/** 3 → 4: pairs of activities the athlete said not to combine. */
private val MIGRATION_3_4 =
    Migration(3, 4) {
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `combine_dismissals` (`did` TEXT NOT NULL, `uriA` TEXT NOT NULL, `uriB` TEXT NOT NULL, " +
                "PRIMARY KEY(`did`, `uriA`, `uriB`))",
        )
    }

/** 4 → 5: GPS recordings saved as they happen (record/gps-recording), so a killed app recovers them. */
private val MIGRATION_4_5 =
    Migration(4, 5) {
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `recording` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `did` TEXT NOT NULL, " +
                "`startedAt` INTEGER NOT NULL)",
        )
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `recording_event` (`recordingId` INTEGER NOT NULL, `seq` INTEGER NOT NULL, `kind` TEXT NOT NULL, " +
                "`at` INTEGER NOT NULL, `latitude` REAL, `longitude` REAL, `altitude` REAL, `speed` REAL, `accuracy` REAL, " +
                "PRIMARY KEY(`recordingId`, `seq`))",
        )
    }

/** 5 → 6: a write the PDS refused is kept as rejected (data/outbox), so the writes behind it go on. */
private val MIGRATION_5_6 = Migration(5, 6) { it.runSql("ALTER TABLE outbox ADD COLUMN rejectedAt INTEGER") }

/** 6 → 7: a batch import's writes are bulk (data/outbox), sent after the athlete's own; a write queued before is not. */
private val MIGRATION_6_7 = Migration(6, 7) { it.runSql("ALTER TABLE outbox ADD COLUMN bulk INTEGER NOT NULL DEFAULT 0") }

/**
 * 7 → 8: indexes for the outbox's observed counts and lists ([OutboxEntity]), which otherwise scan every queued row, blob bytes included,
 * after each write.
 */
private val MIGRATION_7_8 =
    Migration(7, 8) {
        it.runSql("CREATE INDEX IF NOT EXISTS `index_outbox_did_rejectedAt_rkey` ON `outbox` (`did`, `rejectedAt`, `rkey`)")
        it.runSql("CREATE INDEX IF NOT EXISTS `index_outbox_did_rkey` ON `outbox` (`did`, `rkey`)")
        it.runSql("CREATE INDEX IF NOT EXISTS `index_outbox_blobKey` ON `outbox` (`blobKey`)")
    }

/**
 * 8 → 9: the upload queue's log beside the outbox (data/upload-queue), and an index for an import's writes left. Writes queued before have
 * no item and count as other changes.
 */
private val MIGRATION_8_9 =
    Migration(8, 9) {
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `upload_batch` (`id` TEXT NOT NULL, `did` TEXT NOT NULL, `source` TEXT NOT NULL, " +
                "`savedAt` INTEGER NOT NULL, `saved` INTEGER NOT NULL, `skipped` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `upload_item` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `did` TEXT NOT NULL, " +
                "`rkey` TEXT, `batchId` TEXT, `kind` TEXT NOT NULL, `title` TEXT, `sport` TEXT, `subSport` TEXT, `startedAt` INTEGER, " +
                "`queuedAt` INTEGER NOT NULL, `sentWrites` INTEGER NOT NULL, `finishedAt` INTEGER, `skipped` INTEGER NOT NULL)",
        )
        it.runSql("CREATE INDEX IF NOT EXISTS `index_upload_item_did_rkey` ON `upload_item` (`did`, `rkey`)")
        it.runSql("CREATE INDEX IF NOT EXISTS `index_upload_item_did_batchId` ON `upload_item` (`did`, `batchId`)")
        it.runSql(
            "CREATE INDEX IF NOT EXISTS `index_outbox_did_bulk_rejectedAt_rkey_collection` ON `outbox` " +
                "(`did`, `bulk`, `rejectedAt`, `rkey`, `collection`)",
        )
    }

/**
 * 9 → 10: batch saves persisted as they're tapped (feed/batch-import), so one resumes after the app is killed; an import's selected count;
 * the record of each logged activity, for checking imports against with the PDS unreachable (feed/import-duplicates).
 */
private val MIGRATION_9_10 =
    Migration(9, 10) {
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `import_save` (`batchId` TEXT NOT NULL, `did` TEXT NOT NULL, `total` INTEGER NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, `choicesJson` TEXT NOT NULL, `state` TEXT NOT NULL, PRIMARY KEY(`batchId`))",
        )
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `import_save_source` (`batchId` TEXT NOT NULL, `idx` INTEGER NOT NULL, `name` TEXT NOT NULL, " +
                "`size` INTEGER NOT NULL, `kind` TEXT, `handle` BLOB, PRIMARY KEY(`batchId`, `idx`))",
        )
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `import_save_item` (`batchId` TEXT NOT NULL, `position` INTEGER NOT NULL, " +
                "`batchIndex` INTEGER NOT NULL, `sourceIdx` INTEGER NOT NULL, `pathJson` TEXT NOT NULL, `entry` INTEGER NOT NULL, " +
                "`rkey` TEXT NOT NULL, `planJson` TEXT NOT NULL, `groupKey` INTEGER, `done` INTEGER NOT NULL, " +
                "`skipped` INTEGER NOT NULL, PRIMARY KEY(`batchId`, `position`))",
        )
        it.runSql(
            "CREATE INDEX IF NOT EXISTS `index_import_save_item_batchId_done_skipped` ON `import_save_item` (`batchId`, `done`, `skipped`)",
        )
        it.runSql("ALTER TABLE upload_batch ADD COLUMN total INTEGER NOT NULL DEFAULT 0")
        it.runSql("ALTER TABLE upload_item ADD COLUMN recordJson TEXT")
    }

/** 10 → 11: persisted whole-account data exports (auth/data-export), their listings and items. */
private val MIGRATION_10_11 =
    Migration(10, 11) {
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `data_export` (`id` TEXT NOT NULL, `did` TEXT NOT NULL, `handle` TEXT NOT NULL, " +
                "`pdsHost` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `finishedAt` INTEGER, `state` TEXT NOT NULL, `reason` TEXT, " +
                "`unsentChanges` INTEGER NOT NULL, `spacesIncluded` INTEGER NOT NULL, `neededBytes` INTEGER, PRIMARY KEY(`id`))",
        )
        it.runSql("CREATE INDEX IF NOT EXISTS `index_data_export_did` ON `data_export` (`did`)")
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `data_export_list` (`exportId` TEXT NOT NULL, `place` TEXT NOT NULL, `collection` TEXT NOT NULL, " +
                "`cursor` TEXT, `done` INTEGER NOT NULL, `records` INTEGER NOT NULL, PRIMARY KEY(`exportId`, `place`, `collection`))",
        )
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `data_export_item` (`exportId` TEXT NOT NULL, `kind` TEXT NOT NULL, `place` TEXT NOT NULL, " +
                "`key` TEXT NOT NULL, `size` INTEGER, `state` TEXT NOT NULL, `path` TEXT, `reason` TEXT, " +
                "PRIMARY KEY(`exportId`, `kind`, `place`, `key`))",
        )
        it.runSql(
            "CREATE INDEX IF NOT EXISTS `index_data_export_item_exportId_kind_state` ON `data_export_item` (`exportId`, `kind`, `state`)",
        )
    }

/**
 * 11 → 12: queued writes' spaces move to the 2026-11-24 Spaces alpha's URI form, `at://{did}/space/{rest}` to `at:space/{did}/{rest}`. Only
 * values still in the old form change (a DID holds no `/`), so a second run changes nothing.
 */
private val MIGRATION_11_12 =
    Migration(11, 12) {
        it.runSql(
            "UPDATE outbox SET space = 'at:space/' || substr(space, 6, instr(substr(space, 6), '/') - 1) || " +
                "substr(space, 5 + instr(substr(space, 6), '/') + 6) WHERE space LIKE 'at://%/space/%'",
        )
    }

/** 12 → 13: photos taken while recording (record/record-screen-layout), kept with their recording until it's published or discarded. */
private val MIGRATION_12_13 =
    Migration(12, 13) {
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `recording_photo` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`recordingId` INTEGER NOT NULL, `takenAt` INTEGER NOT NULL, `bytes` BLOB NOT NULL, `mimeType` TEXT NOT NULL, " +
                "`width` INTEGER NOT NULL, `height` INTEGER NOT NULL, `latitude` REAL, `longitude` REAL)",
        )
    }

/** 13 → 14: recent athlete searches, per account, on this device only (graph/recent-searches). */
private val MIGRATION_13_14 =
    Migration(13, 14) {
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `recent_searches` (`account` TEXT NOT NULL, `did` TEXT NOT NULL, `handle` TEXT NOT NULL, " +
                "`displayName` TEXT, `avatar` TEXT, `searchedAt` INTEGER NOT NULL, PRIMARY KEY(`account`, `did`))",
        )
        it.runSql("CREATE INDEX IF NOT EXISTS `index_recent_searches_account_searchedAt` ON `recent_searches` (`account`, `searchedAt`)")
    }

/** 14 → 15: live segments Record loaded near the athlete (record/live-segments), per account, on this device for 7 days. */
private val MIGRATION_14_15 =
    Migration(14, 15) {
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `live_segment_tile` (`account` TEXT NOT NULL, `sportGroup` TEXT NOT NULL, " +
                "`tile` INTEGER NOT NULL, " +
                "`fetchedAt` INTEGER NOT NULL, PRIMARY KEY(`account`, `sportGroup`, `tile`))",
        )
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `live_segment` (`account` TEXT NOT NULL, `sportGroup` TEXT NOT NULL, " +
                "`tile` INTEGER NOT NULL, " +
                "`uri` TEXT NOT NULL, `name` TEXT NOT NULL, `line` TEXT NOT NULL, `kind` TEXT NOT NULL, `lengthMeters` INTEGER NOT NULL, " +
                "`bestSeconds` INTEGER, PRIMARY KEY(`account`, `sportGroup`, `tile`, `uri`))",
        )
    }

/** 15 → 16: when each club's Discussions were last opened, per account, on this device only (clubs/club-discussions). */
private val MIGRATION_15_16 =
    Migration(15, 16) {
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `club_discussion_seen` (`account` TEXT NOT NULL, `club` TEXT NOT NULL, " +
                "`lastOpened` INTEGER NOT NULL, PRIMARY KEY(`account`, `club`))",
        )
    }

/**
 * 16 → 17 (record/sensors): a recording's sensor readings (`reading` events with a channel and value) and the sensors that gave them, and
 * the sensors paired on this phone.
 */
private val MIGRATION_16_17 =
    Migration(16, 17) {
        it.runSql("ALTER TABLE recording_event ADD COLUMN channel TEXT")
        it.runSql("ALTER TABLE recording_event ADD COLUMN value INTEGER")
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `recording_sensor` (`recordingId` INTEGER NOT NULL, `kind` TEXT NOT NULL, " +
                "`identifier` TEXT NOT NULL, `seq` INTEGER NOT NULL, `name` TEXT, `manufacturer` TEXT, `model` TEXT, " +
                "`serialNumber` TEXT, `firmware` TEXT, `batteryPercent` INTEGER, PRIMARY KEY(`recordingId`, `kind`, `identifier`))",
        )
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `paired_sensor` (`kind` TEXT NOT NULL, `identifier` TEXT NOT NULL, `name` TEXT, " +
                "`manufacturer` TEXT, `model` TEXT, `serialNumber` TEXT, `firmware` TEXT, `batteryPercent` INTEGER, " +
                "`pairedAt` INTEGER NOT NULL, PRIMARY KEY(`kind`))",
        )
    }

/** 17 → 18 (record/gps-recording): the sport a recording is of, so a recovered one keeps it. */
private val MIGRATION_17_18 =
    Migration(17, 18) {
        it.runSql("ALTER TABLE recording ADD COLUMN sport TEXT")
        it.runSql("ALTER TABLE recording ADD COLUMN subSport TEXT")
    }

/**
 * 18 → 19: queued operations (data/outbox). A row's `operation` may now name an operation with its [OutboxEntity.payload], each row is held
 * back by a rejected one with its [OutboxEntity.holdKey] (an activity's rkey, else the collection and rkey), and names what it changes for
 * the upload queue ([OutboxEntity.label]). Rows queued before are held as they were, except that two records sharing an rkey, other than an
 * activity's own, no longer hold each other.
 */
private val MIGRATION_18_19 =
    Migration(18, 19) {
        it.runSql("ALTER TABLE outbox ADD COLUMN payload TEXT")
        it.runSql("ALTER TABLE outbox ADD COLUMN label TEXT")
        it.runSql("ALTER TABLE outbox ADD COLUMN holdKey TEXT NOT NULL DEFAULT ''")
        val activityRecords = OutboxHold.ACTIVITY_RECORDS.joinToString { collection -> "'$collection'" }
        it.runSql(
            "UPDATE outbox SET holdKey = CASE WHEN collection IN ($activityRecords) THEN rkey ELSE collection || '/' || rkey END",
        )
        it.runSql("CREATE INDEX IF NOT EXISTS `index_outbox_did_holdKey` ON `outbox` (`did`, `holdKey`)")
        it.runSql("CREATE INDEX IF NOT EXISTS `index_outbox_did_rejectedAt_holdKey` ON `outbox` (`did`, `rejectedAt`, `holdKey`)")
    }

/** 19 → 20 (auth/handle-typeahead): the accounts signed in on this device, which sign-in offers under the handle field. */
private val MIGRATION_19_20 =
    Migration(19, 20) {
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `known_account` (`did` TEXT NOT NULL, `handle` TEXT NOT NULL, `displayName` TEXT, " +
                "`avatarUrl` TEXT, `lastSignedInAt` INTEGER NOT NULL, PRIMARY KEY(`did`))",
        )
        it.runSql("CREATE INDEX IF NOT EXISTS `index_known_account_lastSignedInAt` ON `known_account` (`lastSignedInAt`)")
    }

/** 20 → 21 (graph/inbox-updates): how far each account has read its Inbox on this device. */
private val MIGRATION_20_21 =
    Migration(20, 21) {
        it.runSql(
            "CREATE TABLE IF NOT EXISTS `inbox_seen` (`account` TEXT NOT NULL, `seenAt` INTEGER NOT NULL, `recordedAt` INTEGER, " +
                "PRIMARY KEY(`account`))",
        )
    }

/** 21 → 22 (data/outbox): one kind's queued operations are found by index, so a long import doesn't scan its queue after each write. */
private val MIGRATION_21_22 =
    Migration(21, 22) {
        it.runSql("CREATE INDEX IF NOT EXISTS `index_outbox_did_operation` ON `outbox` (`did`, `operation`)")
    }

/**
 * 22 → 23 (data/outbox): a queued write's own file moves off its row into [OutboxFileEntity]. In the middle of the row it had to be read
 * through to reach the columns after it, so listing a large import's queue read every file in it.
 */
private val MIGRATION_22_23 =
    Migration(22, 23) {
        val columns =
            "`id`, `did`, `operation`, `collection`, `rkey`, `recordJson`, `blobMimeType`, `blobField`, `attempts`, `lastError`, " +
                "`createdAt`, `space`, `blobKey`, `rejectedAt`, `bulk`, `payload`, `holdKey`, `label`"
        it.runSql(
            "CREATE TABLE `outbox_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `did` TEXT NOT NULL, " +
                "`operation` TEXT NOT NULL, `collection` TEXT NOT NULL, `rkey` TEXT NOT NULL, `recordJson` TEXT, `blobMimeType` TEXT, " +
                "`blobField` TEXT, `attempts` INTEGER NOT NULL, `lastError` TEXT, `createdAt` INTEGER NOT NULL, `space` TEXT, " +
                "`blobKey` TEXT, `rejectedAt` INTEGER, `bulk` INTEGER NOT NULL DEFAULT 0, `payload` TEXT, " +
                "`holdKey` TEXT NOT NULL DEFAULT '', `label` TEXT)",
        )
        it.runSql("INSERT INTO `outbox_new` ($columns) SELECT $columns FROM `outbox`")
        it.runSql(
            "CREATE TABLE `outbox_file` (`writeId` INTEGER NOT NULL, `bytes` BLOB NOT NULL, PRIMARY KEY(`writeId`), " +
                "FOREIGN KEY(`writeId`) REFERENCES `outbox`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        it.runSql("INSERT INTO `outbox_file` (`writeId`, `bytes`) SELECT `id`, `blob` FROM `outbox` WHERE `blob` IS NOT NULL")
        it.runSql("DROP TABLE `outbox`")
        it.runSql("ALTER TABLE `outbox_new` RENAME TO `outbox`")
        for ((name, indexed) in
            listOf(
                "did_rejectedAt_rkey" to "`did`, `rejectedAt`, `rkey`",
                "did_rkey" to "`did`, `rkey`",
                "blobKey" to "`blobKey`",
                "did_bulk_rejectedAt_rkey_collection" to "`did`, `bulk`, `rejectedAt`, `rkey`, `collection`",
                "did_holdKey" to "`did`, `holdKey`",
                "did_rejectedAt_holdKey" to "`did`, `rejectedAt`, `holdKey`",
                "did_operation" to "`did`, `operation`",
            )) {
            it.runSql("CREATE INDEX IF NOT EXISTS `index_outbox_$name` ON `outbox` ($indexed)")
        }
    }

/** 23 → 24 (data/upload-queue): what of an edit wasn't saved, because the activity changed elsewhere before it was sent. */
private val MIGRATION_23_24 = Migration(23, 24) { it.runSql("ALTER TABLE upload_item ADD COLUMN note TEXT") }

@Database(
    entities =
        [
            KeyValueEntity::class,
            PendingAuthEntity::class,
            FeedItemEntity::class,
            OutboxEntity::class,
            OutboxBlobEntity::class,
            OutboxFileEntity::class,
            CombineDismissalEntity::class,
            RecordingEntity::class,
            RecordingEventEntity::class,
            RecordingPhotoEntity::class,
            UploadBatchEntity::class,
            UploadItemEntity::class,
            ImportSaveEntity::class,
            ImportSaveSourceEntity::class,
            ImportSaveItemEntity::class,
            DataExportEntity::class,
            DataExportListEntity::class,
            DataExportItemEntity::class,
            RecentSearchEntity::class,
            LiveSegmentTileEntity::class,
            LiveSegmentEntity::class,
            ClubDiscussionSeenEntity::class,
            RecordingSensorEntity::class,
            PairedSensorEntity::class,
            KnownAccountEntity::class,
            InboxSeenEntity::class,
        ],
    version = 24,
)
// One accessor per DAO, which Room needs on the database class.
@Suppress("TooManyFunctions")
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun keyValue(): KeyValueDao

    abstract fun pendingAuth(): PendingAuthDao

    abstract fun feed(): FeedDao

    abstract fun outbox(): OutboxDao

    abstract fun combineDismissals(): CombineDismissalDao

    abstract fun recordings(): RecordingDao

    abstract fun uploads(): UploadDao

    abstract fun importSaves(): ImportSaveDao

    abstract fun dataExports(): DataExportDao

    abstract fun recentSearches(): RecentSearchDao

    abstract fun liveSegments(): LiveSegmentDao

    abstract fun clubDiscussionSeen(): ClubDiscussionSeenDao

    abstract fun pairedSensors(): PairedSensorDao

    abstract fun knownAccounts(): KnownAccountDao

    abstract fun inboxSeen(): InboxSeenDao
}

@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

/** Small persisted values, e.g. the serialized OAuth session. */
@Entity(tableName = "key_value")
data class KeyValueEntity(
    @PrimaryKey val key: String,
    val value: String,
)

@Dao
interface KeyValueDao {
    @Query("SELECT value FROM key_value WHERE `key` = :key") suspend fun get(key: String): String?

    @Query("SELECT value FROM key_value WHERE `key` = :key") fun observe(key: String): Flow<String?>

    @Upsert suspend fun put(entity: KeyValueEntity)

    @Query("DELETE FROM key_value WHERE `key` = :key") suspend fun delete(key: String)

    /** The rows whose key starts with [prefix], in key order, for a domain that keeps one per thing. */
    @Query("SELECT * FROM key_value WHERE substr(`key`, 1, length(:prefix)) = :prefix ORDER BY `key`")
    fun observeAll(prefix: String): Flow<List<KeyValueEntity>>

    @Query("DELETE FROM key_value WHERE substr(`key`, 1, length(:prefix)) = :prefix") suspend fun deleteAll(prefix: String)
}

@Entity(tableName = "pending_auth")
data class PendingAuthEntity(
    @PrimaryKey val state: String,
    val json: String,
    val createdAt: Long,
)

@Dao
interface PendingAuthDao {
    @Upsert suspend fun put(entity: PendingAuthEntity)

    @Query("SELECT * FROM pending_auth WHERE state = :state") suspend fun get(state: String): PendingAuthEntity?

    @Query("DELETE FROM pending_auth WHERE state = :state OR createdAt < :olderThan") suspend fun delete(state: String, olderThan: Long)
}

/** Cached AppView views per feed (`timeline`, `author:<did>`), in display order. */
@Entity(tableName = "feed_item", primaryKeys = ["feedKey", "uri"])
data class FeedItemEntity(
    val feedKey: String,
    val uri: String,
    val position: Int,
    /** Serialized `ActivityView`. */
    val json: String,
)

@Dao
interface FeedDao {
    @Query("SELECT * FROM feed_item WHERE feedKey = :feedKey ORDER BY position") fun observe(feedKey: String): Flow<List<FeedItemEntity>>

    @Query("SELECT * FROM feed_item WHERE uri = :uri") suspend fun byUri(uri: String): List<FeedItemEntity>

    /** Every cached item whose URI starts with [prefix] (compared literally, not as a LIKE pattern): an author's activities. */
    @Query("SELECT * FROM feed_item WHERE substr(uri, 1, length(:prefix)) = :prefix")
    suspend fun byUriPrefix(prefix: String): List<FeedItemEntity>

    @Upsert suspend fun upsert(items: List<FeedItemEntity>)

    @Query("DELETE FROM feed_item WHERE feedKey = :feedKey") suspend fun clear(feedKey: String)

    @Query("DELETE FROM feed_item WHERE uri = :uri") suspend fun deleteByUri(uri: String)

    @Transaction
    suspend fun replace(feedKey: String, items: List<FeedItemEntity>) {
        clear(feedKey)
        upsert(items)
    }

    @Query("DELETE FROM feed_item") suspend fun clearAll()
}

/**
 * Pending writes for the signed-in account, applied in order by `OutboxProcessor`: to their repo, or to one of their tier spaces ([space]).
 * Keys are client-generated TIDs so retries are idempotent (`putRecord` overwrites). A write the PDS refused is kept with [rejectedAt] set
 * until the athlete retries or discards it, and holds back the later writes with its [rkey] (data/outbox).
 *
 * Room re-runs every observed query on the table after each write, so those read indexes, never the rows: a batch import queues thousands
 * of writes, and scanning them on every write idles the drain on the web, where one SQLite worker runs it all. For the same reason a
 * write's file is never a column here but a row of its own ([OutboxFileEntity]): listing or updating the queue would read every one. The
 * indexes cover the counts and the pending count ([OutboxDao.pendingCount]), find the rejected writes and an rkey's writes, and the shared
 * blobs still named ([OutboxDao.deleteUnreferencedBlobs]), an import's writes left ([UploadDao.bulkLeft]), and one kind's queued operations
 * ([OutboxDao.operations]).
 */
@Entity(
    tableName = "outbox",
    indices =
        [
            Index("did", "rejectedAt", "rkey"),
            Index("did", "rkey"),
            Index("blobKey"),
            Index("did", "bulk", "rejectedAt", "rkey", "collection"),
            Index("did", "holdKey"),
            Index("did", "rejectedAt", "holdKey"),
            Index("did", "operation"),
        ],
)
data class OutboxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val did: String,
    /** `put` or `delete`, or the kind of a queued operation ([OutboxOperations]), whose [payload] says what the athlete wants. */
    val operation: String,
    val collection: String,
    val rkey: String,
    val recordJson: String?,
    /** The type of the file to upload first ([OutboxFileEntity]), whose ref is written into the record's [blobField]. */
    val blobMimeType: String? = null,
    val blobField: String? = null,
    val attempts: Int = 0,
    val lastError: String? = null,
    val createdAt: Long,
    /** The athlete's tier space to write to (a space URI), or null for their repo. */
    val space: String? = null,
    /** A shared blob ([OutboxBlobEntity.key]) to write into [blobField] instead of a file of its own. */
    val blobKey: String? = null,
    /** When the PDS refused this write (epoch millis), or null while it's still to send. */
    val rejectedAt: Long? = null,
    /** Queued by a batch import (`BulkWrites`): sent after the athlete's own writes, and only while the PDS's limit has room to spare. */
    @ColumnInfo(defaultValue = "0") val bulk: Boolean = false,
    /**
     * What a queued operation is to do (JSON), read again on every attempt: its executor plans the writes left from what the PDS holds then
     * (data/outbox). Null for a `put` or `delete`.
     */
    val payload: String? = null,
    /**
     * The record this write belongs to, for holding (data/outbox): a rejected write holds back the later writes with its hold key, and the
     * upload queue retries, discards and shows a change by it. An activity's rkey for its own records ([OutboxHold.ACTIVITY_RECORDS]), else
     * the collection and rkey ([OutboxHold.of]). A post sharing a name proposal the PDS doesn't hold yet has the proposal's.
     */
    @ColumnInfo(defaultValue = "''") val holdKey: String = OutboxHold.of(collection, rkey),
    /** What the change is called in the upload queue ("Visibility of Morning ride"), when its record doesn't say. */
    val label: String? = null,
)

/** How outbox writes are held together (data/outbox): see [OutboxEntity.holdKey]. */
object OutboxHold {
    /** An activity's own records, which share its rkey and so stand for it. */
    val ACTIVITY_RECORDS =
        setOf(
            Nsid.FEED_ACTIVITY,
            Nsid.FEED_ACTIVITY_DETAILS,
            Nsid.FEED_ACTIVITY_STREAMS,
            Nsid.FEED_ACTIVITY_TRACK,
            Nsid.FEED_ACTIVITY_SOURCE,
            Nsid.FEED_ACTIVITY_DEVICES,
            Nsid.FEED_ACTIVITY_ZONES,
            Nsid.FEED_SEGMENT_TRACK,
            // Its shared copy for other apps (feed/formy-mirror), at the same rkey.
            Nsid.FORMY_ACTIVITY,
        )

    /** The hold key of a write of [collection]/[rkey]. */
    fun of(collection: String, rkey: String): String = if (collection in ACTIVITY_RECORDS) rkey else "$collection/$rkey"
}

/** [OutboxDao.queueState]: how many writes are queued and the newest's id. */
data class OutboxQueueState(val size: Int, val latest: Long?)

/** A rejected outbox write ([OutboxDao.rejected]), without its record or blob. */
data class RejectedOutboxWrite(
    val rkey: String,
    val holdKey: String,
    val collection: String,
    val operation: String,
    val rejectedAt: Long,
    val label: String?,
    /** The record of the activity this write belongs to, while its `put` is queued. */
    val activityJson: String?,
    /** Why the PDS refused it, as kept in the outbox: `OutboxProcessor.NEEDS_SIGN_IN_ERROR` first when it needs the athlete to sign in. */
    val lastError: String? = null,
)

/**
 * A blob several outbox writes share, stored once ([OutboxEntity.blobKey]). [ref] is its `BlobRef` JSON once a write naming it succeeded,
 * so later writes reuse it rather than upload it again. Deleted once no pending write names it.
 */
@Entity(tableName = "outbox_blob")
data class OutboxBlobEntity(
    @PrimaryKey val key: String,
    val did: String,
    val bytes: ByteArray,
    val mimeType: String,
    val ref: String? = null,
)

/** The file of the outbox write [writeId], uploaded before its record. It goes with the write, however that is deleted. */
@Entity(
    tableName = "outbox_file",
    foreignKeys =
        [
            ForeignKey(
                entity = OutboxEntity::class,
                parentColumns = ["id"],
                childColumns = ["writeId"],
                onDelete = ForeignKey.CASCADE,
            ),
        ],
)
class OutboxFileEntity(@PrimaryKey val writeId: Long, val bytes: ByteArray)

/**
 * Queued operations the athlete is never told of: their upload isn't counted, listed or asked about at sign-out, since there's nothing to
 * decide about them. A kind says so by starting with [PREFIX], and its operation gives up a refused write itself, so none is ever held.
 */
object QuietOperations {
    const val PREFIX = "quiet:"
}

/** An outbox row whose operation isn't one of the [QuietOperations]. */
internal const val NOT_QUIET = "operation NOT LIKE '${QuietOperations.PREFIX}%'"

@Dao
@Suppress("TooManyFunctions") // One query per use: the queue, its shared blobs, and the writes the PDS rejected (data/outbox).
interface OutboxDao {
    @Insert suspend fun insert(entity: OutboxEntity): Long

    @Insert suspend fun insertFile(file: OutboxFileEntity)

    /** Queues [entity] with [file], its own to upload first. */
    @Transaction
    suspend fun insert(entity: OutboxEntity, file: ByteArray): Long {
        val id = insert(entity)
        insertFile(OutboxFileEntity(id, file))
        return id
    }

    /**
     * The account's queued writes in order, without their files, which [inlineBlob] reads one at a time: a batch import's queue holds
     * hundreds of megabytes of them.
     */
    @Query("SELECT * FROM outbox WHERE did = :did ORDER BY id") suspend fun pending(did: String): List<OutboxEntity>

    /** [pending] for one [rkey]: an activity's queued writes, in order. */
    @Query("SELECT * FROM outbox WHERE did = :did AND rkey = :rkey ORDER BY id")
    suspend fun pending(did: String, rkey: String): List<OutboxEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM outbox WHERE id = :id)") suspend fun exists(id: Long): Boolean

    /** Whether write [id] is still queued, and nothing with its hold key was rejected since the run that has it began. */
    @Query(
        "SELECT EXISTS(SELECT 1 FROM outbox o WHERE o.id = :id AND NOT EXISTS(" +
            "SELECT 1 FROM outbox r WHERE r.did = o.did AND r.holdKey = o.holdKey AND r.rejectedAt IS NOT NULL))",
    )
    suspend fun maySend(id: Long): Boolean

    /** The file of write [id], to upload before its record ([OutboxFileEntity]); null when it has none of its own. */
    @Query("SELECT bytes FROM outbox_file WHERE writeId = :id") suspend fun inlineBlob(id: Long): ByteArray?

    @Query("SELECT COUNT(*) FROM outbox WHERE did = :did") fun count(did: String): Flow<Int>

    /** The account's queue at a glance: changes whenever a write is queued or leaves it. */
    @Query("SELECT COUNT(*) AS size, MAX(id) AS latest FROM outbox WHERE did = :did") fun queueState(did: String): Flow<OutboxQueueState>

    /** Replaces an operation's payload, with what an attempt worked out for the ones after it. */
    @Query("UPDATE outbox SET payload = :payload WHERE id = :id") suspend fun setPayload(id: Long, payload: String)

    /** Write [id] as it is now: an operation sent before it may have changed its record since a run listed it. */
    @Query("SELECT * FROM outbox WHERE id = :id") suspend fun write(id: Long): OutboxEntity?

    /** Replaces a queued record, for one made on a change that couldn't be saved. */
    @Query("UPDATE outbox SET recordJson = :recordJson WHERE id = :id") suspend fun setRecord(id: Long, recordJson: String)

    @Query("UPDATE outbox SET attempts = attempts + 1, lastError = :error WHERE id = :id") suspend fun markFailed(id: Long, error: String)

    @Query("UPDATE outbox SET attempts = attempts + 1, lastError = :error, rejectedAt = :at WHERE id = :id")
    suspend fun markRejected(id: Long, at: Long, error: String)

    /** Writes still to send: not rejected, not held back by a rejected write with their hold key, and not quiet ([QuietOperations]). */
    @Query(
        "SELECT COUNT(*) FROM outbox WHERE did = :did AND rejectedAt IS NULL AND $NOT_QUIET " +
            "AND holdKey NOT IN (SELECT holdKey FROM outbox WHERE did = :did AND rejectedAt IS NOT NULL)",
    )
    fun pendingCount(did: String): Flow<Int>

    /**
     * The account's rejected writes, oldest first, each with the record of the latest `put` of [activityCollection] under its rkey, if any:
     * the activity it belongs to.
     */
    @Query(
        "SELECT o.rkey, o.holdKey, o.collection, o.operation, o.rejectedAt, o.label, o.lastError, " +
            "(SELECT a.recordJson FROM outbox a WHERE a.did = o.did AND a.rkey = o.rkey AND a.collection = :activityCollection " +
            "AND a.operation = 'put' ORDER BY a.id DESC LIMIT 1) AS activityJson " +
            "FROM outbox o WHERE o.did = :did AND o.rejectedAt IS NOT NULL ORDER BY o.id",
    )
    fun rejected(did: String, activityCollection: String): Flow<List<RejectedOutboxWrite>>

    @Query("UPDATE outbox SET rejectedAt = NULL WHERE did = :did AND holdKey = :holdKey")
    suspend fun clearRejected(did: String, holdKey: String)

    /** Sends again every rejected write the PDS refused for a missing scope ([lastErrorPrefix]), so the next run tries them. */
    @Query("UPDATE outbox SET rejectedAt = NULL WHERE did = :did AND rejectedAt IS NOT NULL AND lastError LIKE :lastErrorPrefix || '%'")
    suspend fun clearRejectedWith(did: String, lastErrorPrefix: String): Int

    /** [pending] for one [holdKey]: the writes of one record, or of an activity, in order. */
    @Query("SELECT * FROM outbox WHERE did = :did AND holdKey = :holdKey ORDER BY id")
    suspend fun pendingHeld(did: String, holdKey: String): List<OutboxEntity>

    /** Whether any write with one of [holdKeys] is queued. */
    @Query("SELECT EXISTS(SELECT 1 FROM outbox WHERE did = :did AND holdKey IN (:holdKeys))")
    suspend fun anyHeld(did: String, holdKeys: List<String>): Boolean

    @Query("DELETE FROM outbox WHERE did = :did AND holdKey = :holdKey") suspend fun deleteGroupRows(did: String, holdKey: String)

    /** Deletes every write with [holdKey], and the shared blobs no write names any more. */
    @Transaction
    suspend fun deleteGroup(did: String, holdKey: String) {
        deleteGroupRows(did, holdKey)
        deleteUnreferencedBlobs()
    }

    /** The queued operations of [operation], in order: what screens lay over what they read. */
    @Query("SELECT * FROM outbox WHERE did = :did AND operation = :operation ORDER BY id")
    fun operations(did: String, operation: String): Flow<List<OutboxEntity>>

    @Query("DELETE FROM outbox WHERE id = :id") suspend fun delete(id: Long)

    /** Stores a shared blob; a blob already stored under its key is kept, so each write naming it adds nothing. */
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertBlob(blob: OutboxBlobEntity)

    /** Queues [entity] naming [blob], storing the blob first if it isn't yet. */
    @Transaction
    suspend fun insert(entity: OutboxEntity, blob: OutboxBlobEntity): Long {
        insertBlob(blob)
        return insert(entity)
    }

    @Query("SELECT * FROM outbox_blob WHERE `key` = :key") suspend fun blob(key: String): OutboxBlobEntity?

    @Query("SELECT * FROM outbox_blob") suspend fun blobs(): List<OutboxBlobEntity>

    @Query("UPDATE outbox_blob SET ref = :ref WHERE `key` = :key") suspend fun setBlobRef(key: String, ref: String?)

    @Query("DELETE FROM outbox_blob WHERE `key` NOT IN (SELECT blobKey FROM outbox WHERE blobKey IS NOT NULL)")
    suspend fun deleteUnreferencedBlobs()
}

/**
 * Two activities the athlete said not to combine (`feed/combine-suggestions`), stored on the device only: [uriA] sorts before [uriB], so
 * either order finds it. Build one with [CombineDismissalEntity.of].
 */
@Entity(tableName = "combine_dismissals", primaryKeys = ["did", "uriA", "uriB"])
data class CombineDismissalEntity(val did: String, val uriA: String, val uriB: String) {
    companion object {
        fun of(did: String, x: String, y: String) = if (x <= y) CombineDismissalEntity(did, x, y) else CombineDismissalEntity(did, y, x)
    }
}

@Dao
interface CombineDismissalDao {
    @Upsert suspend fun put(entity: CombineDismissalEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM combine_dismissals WHERE did = :did AND uriA = :uriA AND uriB = :uriB)")
    suspend fun exists(did: String, uriA: String, uriB: String): Boolean
}

/** Whether the athlete [did] said not to combine [x] and [y], in either order. */
suspend fun CombineDismissalDao.dismissed(did: String, x: String, y: String): Boolean =
    CombineDismissalEntity.of(did, x, y).let { exists(it.did, it.uriA, it.uriB) }

/** A GPS recording saved as it happens (record/gps-recording), for the account [did] that started it, until it's published or discarded. */
@Entity(tableName = "recording")
data class RecordingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val did: String,
    val startedAt: Long,
    /** The sport it's of, with [subSport]; null for a recording kept before sports were (version 17 and earlier). */
    val sport: String? = null,
    val subSport: String? = null,
)

/**
 * One event of a [RecordingEntity], in [seq] order: a [KIND_SAMPLE] with its position, or a [KIND_PAUSED]/[KIND_RESUMED] with none. [at] is
 * epoch millis, a sample's time for a sample.
 */
@Entity(tableName = "recording_event", primaryKeys = ["recordingId", "seq"])
data class RecordingEventEntity(
    val recordingId: Long,
    val seq: Int,
    val kind: String,
    val at: Long,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitude: Double? = null,
    val speed: Double? = null,
    val accuracy: Double? = null,
    /** A [KIND_READING]'s channel and value. */
    val channel: String? = null,
    val value: Int? = null,
) {
    companion object {
        const val KIND_SAMPLE = "sample"
        const val KIND_PAUSED = "paused"
        const val KIND_RESUMED = "resumed"
        const val KIND_LAP = "lap"
        const val KIND_READING = "reading"
    }
}

/** A sensor that connected during a recording (record/sensors), in the order [seq] they first did, with what it last reported. */
@Entity(tableName = "recording_sensor", primaryKeys = ["recordingId", "kind", "identifier"])
@Suppress("LongParameterList") // One column per field of the sensor.
class RecordingSensorEntity(
    val recordingId: Long,
    override val kind: String,
    override val identifier: String,
    val seq: Int,
    override val name: String? = null,
    override val manufacturer: String? = null,
    override val model: String? = null,
    override val serialNumber: String? = null,
    override val firmware: String? = null,
    override val batteryPercent: Int? = null,
) : SensorRow {
    fun withSeq(seq: Int) =
        RecordingSensorEntity(recordingId, kind, identifier, seq, name, manufacturer, model, serialNumber, firmware, batteryPercent)
}

/** The sensor paired on this phone for [kind] (record/sensors), for every account; kept across sign-out until forgotten. */
@Entity(tableName = "paired_sensor")
@Suppress("LongParameterList") // One column per field of the sensor.
class PairedSensorEntity(
    @PrimaryKey override val kind: String,
    override val identifier: String,
    override val name: String? = null,
    override val manufacturer: String? = null,
    override val model: String? = null,
    override val serialNumber: String? = null,
    override val firmware: String? = null,
    override val batteryPercent: Int? = null,
    val pairedAt: Long,
) : SensorRow

/** The columns every sensor table shares: one per field of a `SensorDevice`, its kind by name. */
interface SensorRow {
    val kind: String
    val identifier: String
    val name: String?
    val manufacturer: String?
    val model: String?
    val serialNumber: String?
    val firmware: String?
    val batteryPercent: Int?
}

@Dao
interface PairedSensorDao {
    @Query("SELECT * FROM paired_sensor ORDER BY kind") fun observe(): Flow<List<PairedSensorEntity>>

    @Query("SELECT * FROM paired_sensor WHERE kind = :kind") suspend fun get(kind: String): PairedSensorEntity?

    @Upsert suspend fun put(entity: PairedSensorEntity)

    @Query("DELETE FROM paired_sensor WHERE kind = :kind") suspend fun delete(kind: String)
}

/**
 * A photo taken while recording, already compressed (WebP, no metadata), with where the last fix put it: shown on the device's map only,
 * never written into the photo or published.
 */
@Entity(tableName = "recording_photo")
@Suppress("LongParameterList") // One column per field of the photo.
class RecordingPhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordingId: Long,
    val takenAt: Long,
    val bytes: ByteArray,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val latitude: Double? = null,
    val longitude: Double? = null,
)

@Dao
@Suppress("TooManyFunctions") // The recording, its events and photos, and the sensors it read, each with its own queries (record/sensors).
interface RecordingDao {
    @Insert suspend fun begin(entity: RecordingEntity): Long

    /** Saves an event after the recording's last one. */
    @Query(
        "INSERT INTO recording_event (recordingId, seq, kind, at, latitude, longitude, altitude, speed, accuracy, channel, value) " +
            "SELECT :recordingId, COALESCE(MAX(seq) + 1, 0), :kind, :at, :latitude, :longitude, :altitude, :speed, :accuracy, " +
            ":channel, :value FROM recording_event WHERE recordingId = :recordingId",
    )
    @Suppress("LongParameterList") // One bind parameter per column.
    suspend fun append(
        recordingId: Long,
        kind: String,
        at: Long,
        latitude: Double?,
        longitude: Double?,
        altitude: Double?,
        speed: Double?,
        accuracy: Double?,
        channel: String? = null,
        value: Int? = null,
    )

    @Upsert suspend fun putSensor(entity: RecordingSensorEntity)

    @Query("SELECT seq FROM recording_sensor WHERE recordingId = :recordingId AND kind = :kind AND identifier = :identifier")
    suspend fun sensorSeq(recordingId: Long, kind: String, identifier: String): Int?

    @Query("SELECT COALESCE(MAX(seq) + 1, 0) FROM recording_sensor WHERE recordingId = :recordingId")
    suspend fun nextSensorSeq(recordingId: Long): Int

    /** Keeps a sensor of the recording: a new one after those already kept, a known one updated where it was. */
    @Transaction
    suspend fun useSensor(sensor: RecordingSensorEntity) {
        val seq = sensorSeq(sensor.recordingId, sensor.kind, sensor.identifier) ?: nextSensorSeq(sensor.recordingId)
        putSensor(sensor.withSeq(seq))
    }

    @Query("SELECT * FROM recording_sensor WHERE recordingId = :recordingId ORDER BY seq")
    suspend fun sensors(recordingId: Long): List<RecordingSensorEntity>

    @Query("DELETE FROM recording_sensor WHERE recordingId = :recordingId") suspend fun deleteSensors(recordingId: Long)

    @Query("SELECT * FROM recording WHERE did = :did ORDER BY id DESC LIMIT 1") suspend fun latest(did: String): RecordingEntity?

    @Query("UPDATE recording SET sport = :sport, subSport = :subSport WHERE id = :recordingId")
    suspend fun useSport(recordingId: Long, sport: String, subSport: String?)

    @Query("SELECT * FROM recording_event WHERE recordingId = :recordingId ORDER BY seq")
    suspend fun events(recordingId: Long): List<RecordingEventEntity>

    @Query("DELETE FROM recording_event WHERE recordingId = :recordingId") suspend fun deleteEvents(recordingId: Long)

    @Query("DELETE FROM recording WHERE id = :recordingId") suspend fun deleteRecording(recordingId: Long)

    @Insert suspend fun addPhoto(photo: RecordingPhotoEntity): Long

    @Query("DELETE FROM recording_photo WHERE id = :photoId") suspend fun removePhoto(photoId: Long)

    @Query("SELECT * FROM recording_photo WHERE recordingId = :recordingId ORDER BY id")
    suspend fun photos(recordingId: Long): List<RecordingPhotoEntity>

    @Query("DELETE FROM recording_photo WHERE recordingId = :recordingId") suspend fun deletePhotos(recordingId: Long)

    @Transaction
    suspend fun delete(recordingId: Long) {
        deleteEvents(recordingId)
        deletePhotos(recordingId)
        deleteSensors(recordingId)
        deleteRecording(recordingId)
    }
}
