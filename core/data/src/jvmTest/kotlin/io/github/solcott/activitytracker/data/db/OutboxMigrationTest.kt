package io.github.solcott.activitytracker.data.db

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import io.github.solcott.activitytracker.lexicon.Nsid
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

/** Rows queued before operations (data/outbox) mean the same after the 18 → 19 migration, held by their record. */
class OutboxMigrationTest {
    private val did = "did:plc:alice"

    @Test
    fun queuedWritesKeepTheirMeaning() = runTest {
        val file = File(createTempDirectory("outbox-migration").toFile(), "app.db")
        createAtVersion18(file)
        val db = Room.databaseBuilder<AppDatabase>(file.path).addAppMigrations().setDriver(BundledSQLiteDriver()).build()
        try {
            val dao = db.outbox()
            val rows = dao.pending(did)
            assertEquals(listOf("put", "put", "put", "delete"), rows.map { it.operation })
            assertEquals(listOf("3kact", "3kact", "${Nsid.FEED_LIKE}/3klike", "${Nsid.FEED_LIKE}/3klike"), rows.map { it.holdKey })
            assertEquals(listOf(null, null, null, null), rows.map { it.payload })
            assertEquals(
                listOf("3kact"),
                dao.rejected(did, Nsid.FEED_ACTIVITY).first().map { it.holdKey },
                "the rejected activity write stays rejected",
            )
            assertEquals(2, dao.pendingCount(did).first(), "its details are held, as before; the like and its delete are still to send")
        } finally {
            db.close()
        }
    }

    /** Creates the version 18 schema from its exported JSON, and queues what that version could. */
    private fun createAtVersion18(file: File) {
        val schema =
            Json.parseToJsonElement(File("schemas/io.github.solcott.activitytracker.data.db.AppDatabase/18.json").readText())
                .jsonObject
                .getValue("database")
                .jsonObject
        val connection = BundledSQLiteDriver().open(file.path)
        try {
            for (entity in schema.getValue("entities").jsonArray) {
                val table = entity.jsonObject
                val name = table.getValue("tableName").jsonPrimitive.content
                connection.execSQL(table.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", name))
                table["indices"]?.jsonArray?.forEach { index ->
                    connection.execSQL(index.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", name))
                }
            }
            schema.getValue("setupQueries").jsonArray.forEach { connection.execSQL(it.jsonPrimitive.content) }
            val columns = "(did, operation, collection, rkey, recordJson, attempts, createdAt, rejectedAt, bulk)"
            connection.execSQL(
                "INSERT INTO outbox $columns VALUES ('$did', 'put', '${Nsid.FEED_ACTIVITY}', '3kact', '{}', 1, 0, 42, 0)",
            )
            connection.execSQL(
                "INSERT INTO outbox $columns VALUES ('$did', 'put', '${Nsid.FEED_ACTIVITY_DETAILS}', '3kact', '{}', 0, 0, NULL, 0)",
            )
            connection.execSQL("INSERT INTO outbox $columns VALUES ('$did', 'put', '${Nsid.FEED_LIKE}', '3klike', '{}', 0, 0, NULL, 0)")
            connection.execSQL(
                "INSERT INTO outbox $columns VALUES ('$did', 'delete', '${Nsid.FEED_LIKE}', '3klike', NULL, 0, 0, NULL, 0)",
            )
            connection.execSQL("PRAGMA user_version = 18")
        } finally {
            connection.close()
        }
    }
}
