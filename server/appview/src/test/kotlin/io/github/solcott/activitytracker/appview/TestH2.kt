package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import java.util.UUID
import org.h2.jdbcx.JdbcDataSource
import org.jetbrains.exposed.v1.jdbc.Database
import org.junit.rules.ExternalResource

/**
 * A fresh in-memory H2 database in PostgreSQL mode, [migrated] unless a test runs the migrations itself. Hold it as a rule, which drops the
 * database after the test and its `@AfterTest` functions, whether or not it passed:
 * ```
 * @get:Rule val h2 = TestH2()
 * private val db = h2.db
 * ```
 *
 * `DB_CLOSE_DELAY=-1` keeps the database while no connection is open, so one that nothing drops stays in the test JVM's heap, some 2 MB of
 * schema, until the run ends: about a thousand of them filled 2 GB. Detekt's `UseTestH2` keeps every test on this rule.
 */
class TestH2(migrated: Boolean = true) : ExternalResource() {
    val dataSource =
        JdbcDataSource().apply {
            setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
            if (migrated) DatabaseFactory.migrate(this)
        }
    val db: Database = Database.connect(dataSource)

    override fun after() {
        dataSource.connection.use { it.createStatement().execute("SHUTDOWN") }
    }
}
