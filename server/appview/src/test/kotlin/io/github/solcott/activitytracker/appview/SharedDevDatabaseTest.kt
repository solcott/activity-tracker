package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import java.util.UUID
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.flywaydb.core.api.exception.FlywayValidateException
import org.h2.jdbcx.JdbcDataSource

/**
 * The local stack's database, which every checkout and worktree migrates: a migration another branch applied there doesn't stop this
 * branch's AppView, while any other database still validates strictly.
 */
class SharedDevDatabaseTest {
    private val dataSource =
        JdbcDataSource().apply {
            setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
            DatabaseFactory.migrate(this)
        }

    /** Records [version] as applied, as another branch's AppView would have. */
    private fun applyAnotherBranchsMigration(version: String, to: DataSource = dataSource) {
        to.connection.use { connection ->
            connection.createStatement().use {
                it.execute(
                    """
                    INSERT INTO "flyway_schema_history"
                        ("installed_rank", "version", "description", "type", "script", "checksum", "installed_by", "execution_time", "success")
                    SELECT MAX("installed_rank") + 1, '$version', 'another branch', 'SQL', 'V${version.replace('.', '_')}__another_branch.sql', 0, 'sa', 0, TRUE
                    FROM "flyway_schema_history"
                    """
                        .trimIndent(),
                )
            }
        }
    }

    @Test
    fun anotherBranchsMigrationBelowThisOnesLatestFailsValidationOutsideTheSharedDevDatabase() {
        // Between V1 and V2, as V110 on another branch sits below this one's V111.
        applyAnotherBranchsMigration("1.5")
        assertFailsWith<FlywayValidateException> { DatabaseFactory.migrate(dataSource) }
    }

    @Test
    fun anotherBranchsMigrationBelowThisOnesLatestIsLetBeInTheSharedDevDatabase() {
        applyAnotherBranchsMigration("1.5")
        DatabaseFactory.migrate(dataSource, sharedDev = true)
    }

    @Test
    fun anotherBranchsMigrationAboveThisOnesLatestIsLetBeInTheSharedDevDatabase() {
        applyAnotherBranchsMigration("99999")
        DatabaseFactory.migrate(dataSource, sharedDev = true)
    }

    @Test
    fun thisBranchsOwnMigrationBelowAnotherBranchsRunsInTheSharedDevDatabase() {
        val fresh = JdbcDataSource().apply { setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") }
        val versions = DatabaseFactory.flyway(fresh).load().info().all().map { it.version }
        // Everything but this branch's latest, then another branch's above it, as the goals worktree's V112 above main's new V111.
        DatabaseFactory.flyway(fresh).target(versions[versions.size - 2]).load().migrate()
        applyAnotherBranchsMigration("99999", to = fresh)
        assertFailsWith<FlywayValidateException> { DatabaseFactory.migrate(fresh) }
        DatabaseFactory.migrate(fresh, sharedDev = true)
        val applied = DatabaseFactory.flyway(fresh, sharedDev = true).load().info().applied().map { it.version }
        assertTrue(versions.last() in applied)
    }
}
