package io.github.solcott.activitytracker.appview.db

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import javax.sql.DataSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction

object DatabaseFactory {
    /** Connects and migrates; with [meterRegistry], the pool reports its metrics there (dev/worker-telemetry). */
    fun connect(url: String, user: String, password: String, meterRegistry: Any? = null): Database {
        val dataSource =
            HikariDataSource(
                HikariConfig().apply {
                    jdbcUrl = url
                    username = user
                    this.password = password
                    maximumPoolSize = 10
                    meterRegistry?.let { metricRegistry = it }
                },
            )
        migrate(dataSource)
        return Database.connect(dataSource)
    }

    /**
     * Runs the portable migrations, plus `db/vendor/<database>` (e.g. `postgresql`) for SQL only that database can run, and the Kotlin ones
     * (backfills from record JSON).
     */
    fun migrate(dataSource: DataSource) {
        val vendor = dataSource.connection.use { it.metaData.databaseProductName.lowercase() }
        Flyway.configure()
            .dataSource(dataSource)
            .locations("classpath:db/migration", "classpath:db/vendor/$vendor")
            .javaMigrations(ActivitySummaryBackfill)
            .load()
            .migrate()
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
