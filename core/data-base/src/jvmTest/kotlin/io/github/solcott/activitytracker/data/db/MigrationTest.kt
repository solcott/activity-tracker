package io.github.solcott.activitytracker.data.db

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A database written by an older version of the app opens with today's schema through [addAppMigrations], keeping its rows. */
class MigrationTest {
    @Test
    fun version1OutboxRowsSurviveAsRepoWrites() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        createVersion1(file)

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        val pending = db.outbox().pending("did:plc:alice")
        assertEquals(listOf("3kold"), pending.map { it.rkey })
        assertEquals(null, pending.single().space, "a write from before spaces goes to the repo")
        db.close()
    }

    @Test
    fun version2OutboxRowsSurviveWithoutASharedBlob() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        createVersion(file, 2)

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        val pending = db.outbox().pending("did:plc:alice")
        assertEquals(listOf("3kold"), pending.map { it.rkey })
        assertEquals(null, pending.single().blobKey)
        assertEquals(emptyList(), db.outbox().blobs())
        db.close()
    }

    @Test
    fun version3GainsAnEmptyDismissalsTable() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        createVersion(file, 3)

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        assertEquals(listOf("3kold"), db.outbox().pending("did:plc:alice").map { it.rkey })
        assertEquals(false, db.combineDismissals().dismissed("did:plc:alice", "at://a", "at://b"))
        db.close()
    }

    @Test
    fun version4GainsEmptyRecordingTables() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        createVersion(file, 4)

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        assertEquals(listOf("3kold"), db.outbox().pending("did:plc:alice").map { it.rkey })
        assertEquals(null, db.recordings().latest("did:plc:alice"))
        val id = db.recordings().begin(RecordingEntity(did = "did:plc:alice", startedAt = 0))
        db.recordings().append(id, RecordingEventEntity.KIND_PAUSED, 1, null, null, null, null, null)
        assertEquals(listOf(0), db.recordings().events(id).map { it.seq })
        db.close()
    }

    @Test
    fun version5OutboxRowsAreStillToSend() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        createVersion(file, 5)

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        val pending = db.outbox().pending("did:plc:alice")
        assertEquals(listOf("3kold"), pending.map { it.rkey })
        assertEquals(null, pending.single().rejectedAt, "a write queued before rejections is sent again, not shown as rejected")
        assertEquals(1, db.outbox().pendingCount("did:plc:alice").first())
        db.close()
    }

    @Test
    fun version6OutboxRowsAreTheAthletesOwn() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        createVersion(file, 6)

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        val pending = db.outbox().pending("did:plc:alice")
        assertEquals(listOf("3kold"), pending.map { it.rkey })
        assertEquals(false, pending.single().bulk, "a write queued before bulk writes goes first, as it did")
        db.close()
    }

    @Test
    fun version7OutboxGainsItsIndexes() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        createVersion(file, 7)

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        assertEquals(listOf("3kold"), db.outbox().pending("did:plc:alice").map { it.rkey })
        assertEquals(1, db.outbox().pendingCount("did:plc:alice").first())
        db.close()
    }

    @Test
    fun version8GainsAnEmptyUploadLog() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        createVersion(file, 8)

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        assertEquals(listOf("3kold"), db.outbox().pending("did:plc:alice").map { it.rkey })
        assertEquals(emptyList(), db.uploads().items("did:plc:alice").first())
        assertEquals(
            1,
            db.uploads().otherChanges("did:plc:alice", "app.activitytracker.feed.segmentTrack").first().changes,
            "a write queued before the log counts as another change",
        )
        db.close()
    }

    @Test
    fun version9GainsEmptySavesAndUncountedImports() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        createVersion(file, 9)

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        assertEquals(listOf("3kold"), db.outbox().pending("did:plc:alice").map { it.rkey })
        assertEquals(emptyList(), db.importSaves().counts("did:plc:alice").first())
        db.uploads().putBatch(UploadBatchEntity("3kbatch", "did:plc:alice", "files", savedAt = 0))
        assertEquals(0, db.uploads().batch("3kbatch")?.total, "an import from before counts no selection, so it's never stopped")
        db.close()
    }

    @Test
    fun version10GainsEmptyDataExports() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        createVersion(file, 10)

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        assertEquals(listOf("3kold"), db.outbox().pending("did:plc:alice").map { it.rkey })
        assertEquals(null, db.dataExports().exportOf("did:plc:alice"))
        db.dataExports().insert(DataExportEntity("3kexport", "did:plc:alice", "alice.test", "pds.test", createdAt = 0))
        assertEquals(DataExportEntity.STATE_RUNNING, db.dataExports().exportOf("did:plc:alice")?.state)
        db.close()
    }

    @Test
    fun version11OutboxSpacesMoveToTheNewUriForm() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        val old = "at://did:plc:alice/space/app.activitytracker.space.athlete/followers"
        val current = "at:space/did:plc:alice/app.activitytracker.space.athlete/mutuals"
        createVersion(file, 11, spaces = listOf("3kold" to old, "3knew" to current, "3krepo" to null))

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        val spaces = db.outbox().pending("did:plc:alice").associate { it.rkey to it.space }
        assertEquals(
            mapOf(
                "3kold" to "at:space/did:plc:alice/app.activitytracker.space.athlete/followers",
                "3knew" to current,
                "3krepo" to null,
            ),
            spaces,
        )
        db.close()
    }

    @Test
    fun version13GainsEmptyRecentSearches() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        createVersion(file, 13)

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        assertEquals(listOf("3kold"), db.outbox().pending("did:plc:alice").map { it.rkey })
        assertEquals(emptyList(), db.recentSearches().observe("did:plc:alice").first())
        db.recentSearches().record(RecentSearchEntity("did:plc:alice", "did:plc:bob", "bob.test", searchedAt = 1))
        assertEquals(listOf("did:plc:bob"), db.recentSearches().observe("did:plc:alice").first().map { it.did })
        db.close()
    }

    @Test
    fun version14GainsEmptyLiveSegments() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        createVersion(file, 14)

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        assertEquals(listOf("3kold"), db.outbox().pending("did:plc:alice").map { it.rkey })
        assertEquals(emptyList(), db.liveSegments().tiles("did:plc:alice", "ride", listOf(1L)))
        val tile = LiveSegmentTileEntity("did:plc:alice", "ride", 1L, fetchedAt = 5)
        db.liveSegments().replace(tile, listOf(LiveSegmentEntity("did:plc:alice", "ride", 1L, "at://s", "Climb", "line", "run", 1000, 400)))
        assertEquals(listOf(400), db.liveSegments().segments("did:plc:alice", "ride", listOf(1L)).map { it.bestSeconds })
        db.liveSegments().expire(before = 6)
        assertEquals(emptyList(), db.liveSegments().segments("did:plc:alice", "ride", listOf(1L)))
        db.close()
    }

    @Test
    fun version15GainsAnEmptyClubDiscussionSeenTable() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        createVersion(file, 15)

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        assertEquals(listOf("3kold"), db.outbox().pending("did:plc:alice").map { it.rkey })
        assertEquals(null, db.clubDiscussionSeen().get("did:plc:alice", "did:plc:club"))
        db.clubDiscussionSeen().put(ClubDiscussionSeenEntity("did:plc:alice", "did:plc:club", 5))
        assertEquals(5, db.clubDiscussionSeen().get("did:plc:alice", "did:plc:club"))
        db.close()
    }

    @Test
    fun version20GainsAnEmptyInboxSeenTable() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        createVersion(file, 20)

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        assertEquals(listOf("3kold"), db.outbox().pending("did:plc:alice").map { it.rkey })
        assertEquals(null, db.inboxSeen().get("did:plc:alice"))
        db.inboxSeen().advance("did:plc:alice", 5)
        db.inboxSeen().advance("did:plc:alice", 3)
        assertEquals(InboxSeenEntity("did:plc:alice", seenAt = 5), db.inboxSeen().get("did:plc:alice"))
        db.close()
    }

    @Test
    fun version16KeepsItsRecordingAndGainsSensors() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        createVersion(file, 16)
        BundledSQLiteDriver().open(file.path).let { connection ->
            connection.execSQL("INSERT INTO recording (id, did, startedAt) VALUES (1, 'did:plc:alice', 0)")
            connection.execSQL(
                "INSERT INTO recording_event (recordingId, seq, kind, at, latitude, longitude) VALUES (1, 0, 'sample', 5, 1.0, 2.0)",
            )
            connection.close()
        }

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        assertEquals(listOf("sample"), db.recordings().events(1).map { it.kind })
        assertEquals(null, db.recordings().events(1).single().value)
        db.recordings().append(1, RecordingEventEntity.KIND_READING, 6, null, null, null, null, null, channel = "HeartRate", value = 140)
        assertEquals(140, db.recordings().events(1).last().value)
        assertEquals(emptyList(), db.recordings().sensors(1))
        assertEquals(emptyList(), db.pairedSensors().observe().first())
        db.close()
    }

    @Test
    fun version17KeepsItsRecordingWithNoSport() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        createVersion(file, 17)
        BundledSQLiteDriver().open(file.path).let { connection ->
            connection.execSQL("INSERT INTO recording (id, did, startedAt) VALUES (1, 'did:plc:alice', 0)")
            connection.close()
        }

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        assertEquals(null, db.recordings().latest("did:plc:alice")?.sport)
        db.recordings().useSport(1, "cycling", "gravelCycling")
        val kept = db.recordings().latest("did:plc:alice")
        assertEquals("cycling" to "gravelCycling", kept?.sport to kept?.subSport)
        db.close()
    }

    @Test
    fun version19GainsAnEmptyKnownAccountsTable() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        createVersion(file, 19)

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        assertEquals(listOf("3kold"), db.outbox().pending("did:plc:alice").map { it.rkey })
        assertEquals(emptyList(), db.knownAccounts().observe().first())
        db.knownAccounts().signedIn(KnownAccountEntity(did = "did:plc:alice", handle = "alice.test", lastSignedInAt = 1))
        assertEquals(listOf("alice.test"), db.knownAccounts().observe().first().map { it.handle })
        db.close()
    }

    @Test
    fun version21KeepsItsQueueAndFindsOperationsByKind() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        createVersion(file, 21)

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        assertEquals(listOf("3kold"), db.outbox().operations("did:plc:alice", "put").first().map { it.rkey })
        assertEquals(emptyList(), db.outbox().operations("did:plc:alice", "other").first())
        db.close()
    }

    @Test
    fun version23GainsANoteOnUploads() = runTest {
        val file = File(createTempDirectory("migration").toFile(), DATABASE_NAME)
        createVersion(file, 23)

        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        assertEquals(listOf("3kold"), db.outbox().pending("did:plc:alice").map { it.rkey })
        assertEquals(emptyList(), db.uploads().items("did:plc:alice").first())
        db.close()
    }

    private fun createVersion1(file: File) = createVersion(file, 1)

    /**
     * The [version] schema, from the committed schema export, with one queued write per rkey of [spaces], to its space (null: the repo).
     */
    private fun createVersion(file: File, version: Int, spaces: List<Pair<String, String?>> = listOf("3kold" to null)) {
        val schema = File("schemas/io.github.solcott.activitytracker.data.db.AppDatabase/$version.json").readText()
        val database = Json.parseToJsonElement(schema).jsonObject.getValue("database").jsonObject
        val connection = BundledSQLiteDriver().open(file.path)
        database.getValue("entities").jsonArray.forEach { entity ->
            val table = entity.jsonObject.getValue("tableName").jsonPrimitive.content
            connection.execSQL(entity.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
            entity.jsonObject["indices"]?.jsonArray?.forEach { index ->
                connection.execSQL(index.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
            }
        }
        database.getValue("setupQueries").jsonArray.forEach { connection.execSQL(it.jsonPrimitive.content) }
        spaces.forEach { (rkey, space) ->
            // Version 1 has no space column.
            val column = if (version == 1) "" else ", space"
            val value = if (version == 1) "" else ", " + (space?.let { "'$it'" } ?: "NULL")
            connection.execSQL(
                "INSERT INTO outbox (did, operation, collection, rkey, recordJson, attempts, createdAt$column) " +
                    "VALUES ('did:plc:alice', 'put', 'app.activitytracker.feed.activity', '$rkey', '{}', 0, 0$value)",
            )
        }
        connection.execSQL("PRAGMA user_version = $version")
        connection.close()
    }
}
