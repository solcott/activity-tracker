package io.github.solcott.activitytracker.data.db

import androidx.room3.Room
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import io.github.solcott.activitytracker.lexicon.Nsid
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Writes queued with their file on the row (version 22) are all still there after it moves off (22 → 23), each with its own file. */
class OutboxFileMigrationTest {
    private val did = "did:plc:alice"

    @Test
    fun queuedWritesKeepEveryFieldAndTheirFiles() = runTest {
        val file = File(createTempDirectory("outbox-file").toFile(), "app.db")
        createVersion22(file)
        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        try {
            val dao = db.outbox()
            val rows = dao.pending(did)
            assertEquals(
                OutboxEntity(
                    id = 5,
                    did = did,
                    operation = "put",
                    collection = Nsid.FEED_ACTIVITY_TRACK,
                    rkey = "3kact",
                    recordJson = "{}",
                    blobMimeType = "application/gpx+xml",
                    blobField = "track",
                    attempts = 2,
                    lastError = "LocalInvalidRecord: no",
                    createdAt = 7,
                    space = "at:space/x",
                    blobKey = "logbook",
                    rejectedAt = 42,
                    bulk = true,
                    payload = "{\"a\":1}",
                    holdKey = "3kact",
                    label = "Track",
                ),
                rows.first(),
            )
            assertEquals(listOf(5L, 9L, 12L), rows.map { it.id })
            assertContentEquals(byteArrayOf(1, 2, 3), dao.inlineBlob(5))
            assertEquals(null, dao.inlineBlob(9), "a write without a file still has none")
            assertContentEquals(byteArrayOf(4), dao.inlineBlob(12))
            assertEquals(listOf("3kact"), dao.rejected(did, Nsid.FEED_ACTIVITY).first().map { it.holdKey })

            dao.delete(5)
            assertEquals(null, dao.inlineBlob(5), "a moved file goes with its write")
            assertEquals(13, dao.insert(rows.last().copy(id = 0)), "a new write never takes an id already used")
        } finally {
            db.close()
        }
    }

    private fun createVersion22(file: File) {
        val connection = BundledSQLiteDriver().open(file.path)
        try {
            createSchema(connection)
            val columns =
                "(id, did, operation, collection, rkey, recordJson, blob, blobMimeType, blobField, attempts, lastError, createdAt, " +
                    "space, blobKey, rejectedAt, bulk, payload, holdKey, label)"
            connection.execSQL(
                "INSERT INTO outbox $columns VALUES (5, '$did', 'put', '${Nsid.FEED_ACTIVITY_TRACK}', '3kact', '{}', x'010203', " +
                    "'application/gpx+xml', 'track', 2, 'LocalInvalidRecord: no', 7, 'at:space/x', 'logbook', 42, 1, '{\"a\":1}', " +
                    "'3kact', 'Track')",
            )
            connection.execSQL(
                "INSERT INTO outbox (id, did, operation, collection, rkey, attempts, createdAt, holdKey) " +
                    "VALUES (9, '$did', 'delete', '${Nsid.FEED_LIKE}', '3klike', 0, 0, 'like')",
            )
            connection.execSQL(
                "INSERT INTO outbox (id, did, operation, collection, rkey, recordJson, blob, attempts, createdAt, holdKey) " +
                    "VALUES (12, '$did', 'put', '${Nsid.FEED_ACTIVITY_STREAMS}', '3kb', '{}', x'04', 0, 0, '3kb')",
            )
            connection.execSQL("PRAGMA user_version = 22")
        } finally {
            connection.close()
        }
    }

    private fun createSchema(connection: SQLiteConnection) {
        val text = File("schemas/io.github.solcott.activitytracker.data.db.AppDatabase/22.json").readText()
        val schema = Json.parseToJsonElement(text).jsonObject.getValue("database").jsonObject
        for (entity in schema.getValue("entities").jsonArray) {
            val table = entity.jsonObject
            val name = table.getValue("tableName").jsonPrimitive.content
            connection.execSQL(table.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", name))
            table["indices"]?.jsonArray?.forEach { index ->
                connection.execSQL(index.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", name))
            }
        }
        schema.getValue("setupQueries").jsonArray.forEach { connection.execSQL(it.jsonPrimitive.content) }
    }
}
