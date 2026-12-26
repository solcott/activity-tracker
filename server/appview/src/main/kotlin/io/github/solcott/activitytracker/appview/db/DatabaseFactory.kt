package io.github.solcott.activitytracker.appview.db

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import javax.sql.DataSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.flywaydb.core.Flyway
import org.flywaydb.core.api.configuration.FluentConfiguration
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction

object DatabaseFactory {
    private const val POOL_SIZE = 10

    /**
     * Connects and migrates; with [meterRegistry], the pool reports its metrics there (dev/worker-telemetry). [sharedDev]: see [migrate].
     */
    fun connect(url: String, user: String, password: String, meterRegistry: Any? = null, sharedDev: Boolean = false): Database {
        val dataSource = dataSource(url, user, password, meterRegistry)
        migrate(dataSource, sharedDev)
        return Database.connect(dataSource)
    }

    /** The AppView's connection pool, which the load harness opens too so it measures the same session settings. */
    fun dataSource(url: String, user: String, password: String, meterRegistry: Any? = null): HikariDataSource =
        HikariDataSource(
            HikariConfig().apply {
                jdbcUrl = url
                username = user
                this.password = password
                maximumPoolSize = POOL_SIZE
                // The privacy predicates inflate plan costs past PostgreSQL's JIT thresholds, and compiling a read cost 2 to 8 s for a
                // statement that runs in under 0.5 s (docs/perf/appview-read-path.md, problem 1). Off changes no results.
                if (url.startsWith("jdbc:postgresql:")) connectionInitSql = "SET jit = off"
                meterRegistry?.let { metricRegistry = it }
            },
        )

    /**
     * Runs the portable migrations, plus `db/vendor/<database>` (e.g. `postgresql`) for SQL only that database can run, and the Kotlin ones
     * (backfills from record JSON).
     */
    fun migrate(dataSource: DataSource, sharedDev: Boolean = false) {
        flyway(dataSource, sharedDev).load().migrate()
    }

    /**
     * [migrate]'s configuration. [sharedDev] is the local stack's database, which every checkout and worktree migrates: a migration applied
     * there by another branch that this one lacks is ignored rather than failing validation, whether below this one's latest (missing) or
     * above it (future, which Flyway ignores by default and listing patterns would otherwise undo), and this branch's own migration below
     * one another branch applied still runs (out of order), so each branch's AppView still starts. Production validates strictly.
     */
    internal fun flyway(dataSource: DataSource, sharedDev: Boolean = false): FluentConfiguration {
        val vendor = dataSource.connection.use { it.metaData.databaseProductName.lowercase() }
        return Flyway.configure()
            .dataSource(dataSource)
            .locations("classpath:db/migration", "classpath:db/vendor/$vendor")
            .javaMigrations(ActivitySummaryBackfill, RouteNameKeyRekey, InboxItemsBackfill, InboxReactionsBackfill)
            .apply {
                if (sharedDev) {
                    ignoreMigrationPatterns("*:missing", "*:future")
                    outOfOrder(true)
                }
            }
    }
}

/**
 * Runs [block] in a transaction on [io], by default [Dispatchers.IO]. Exposed runs a suspend transaction's blocking JDBC calls on the
 * caller's dispatcher, and the workers run on the application's context, which names none (so `Dispatchers.Default`, one thread a core): a
 * slow query there would hold up every coroutine sharing those threads, and two transactions waiting on each other's row locks could
 * deadlock them.
 */
suspend fun <T> Database.tx(io: CoroutineDispatcher = Dispatchers.IO, block: JdbcTransaction.() -> T): T =
    withContext(io) { suspendTransaction(this@tx) { block() } }
