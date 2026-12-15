package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.ActivitySummaryBackfill
import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import io.github.solcott.activitytracker.appview.db.Routes
import io.github.solcott.activitytracker.appview.db.tx
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import org.flywaydb.core.Flyway
import org.h2.jdbcx.JdbcDataSource
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll

/** V132 recomputes route name keys with accents folded, and the routes that now share a key at one crag become duplicates of the first. */
class RouteNameKeyRekeyTest {
    private val source = JdbcDataSource().apply { setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") }

    private fun execute(sql: String) = source.connection.use { it.createStatement().use { s -> s.execute(sql) } }

    /** A route row of the test's crag [crag] under the name [name], keyed as the old rule did, first indexed at [first]. */
    private data class Row(
        val uri: String,
        val crag: String,
        val name: String,
        val key: String,
        val status: String,
        val first: Long,
        val duplicateOf: String? = null,
    ) {
        fun sql(): String {
            val original = duplicateOf?.let { "'at://r/$it'" }
            return "('at://r/$uri', 'c', 'did:plc:a', 'at://$crag', 'c', '$name', '$key', 'sport', '$status', $original, '{}', " +
                "$first, $first)"
        }
    }

    @Test
    fun accentedAndPlainNamesAtOneCragBecomeOneRouteAndItsDuplicates() {
        Flyway.configure()
            .dataSource(source)
            .locations("classpath:db/migration")
            .javaMigrations(ActivitySummaryBackfill)
            .target("130")
            .load()
            .migrate()
        execute(
            "INSERT INTO routes (uri, cid, author_did, crag_uri, crag_cid, route_name, name_key, route_style, status, duplicate_of, " +
                "record, first_indexed_at, indexed_at) VALUES " +
                listOf(
                        Row("cafe", "crag1", "Cafe", "cafe", "active", 10),
                        Row("accent", "crag1", "Café", "café", "proposed", 20),
                        Row("later", "crag1", "CAFE!", "cafe", "duplicate", 30, "cafe"),
                        Row("old", "crag1", "Café ", "café", "archived", 5),
                        Row("other", "crag2", "Café", "café", "proposed", 40),
                        Row("alone", "crag1", "Naive", "naive", "active", 50),
                    )
                    .joinToString(", ") { it.sql() },
        )

        DatabaseFactory.migrate(source)

        runBlocking {
            Database.connect(source).tx {
                val rows = Routes.selectAll().associateBy { it[Routes.uri].removePrefix("at://r/") }
                assertEquals("cafe", rows.getValue("accent")[Routes.nameKey])
                assertEquals("cafe", rows.getValue("old")[Routes.nameKey])
                assertEquals("active", rows.getValue("cafe")[Routes.status])
                assertEquals("duplicate", rows.getValue("accent")[Routes.status])
                assertEquals("at://r/cafe", rows.getValue("accent")[Routes.duplicateOf])
                assertEquals("at://r/cafe", rows.getValue("later")[Routes.duplicateOf])
                assertEquals("archived", rows.getValue("old")[Routes.status])
                assertEquals("proposed", rows.getValue("other")[Routes.status], "another crag is its own group")
                assertNull(rows.getValue("other")[Routes.duplicateOf])
                assertEquals("active", rows.getValue("alone")[Routes.status])
            }
        }
        source.connection.use { it.createStatement().execute("SHUTDOWN") }
    }
}
