package io.github.solcott.activitytracker.appview.ops

import java.sql.Connection
import java.sql.DriverManager
import kotlin.coroutines.cancellation.CancellationException
import kotlin.system.exitProcess
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory

/**
 * The one-worker lock (dev/appview-roles): a PostgreSQL session advisory lock, held on a connection of its own for as long as the worker
 * runs, so a second worker (a misconfigured replica, or the next one in a rolling deploy) waits until the first has stopped instead of
 * indexing beside it. The database releases it when that connection ends, however the process ends.
 *
 * A worker that loses the connection can no longer tell whether another took the lock, so [watch] ends the process: it is restarted and
 * waits its turn again.
 */
class WorkerLock private constructor(private val connection: Connection?, private val io: CoroutineDispatcher) : AutoCloseable {
    /** Whether a database lock is held; false where there's none to take (H2 in tests and local runs). */
    val held: Boolean
        get() = connection != null

    /**
     * Checks the lock's connection every [interval] until cancelled; once it fails, logs and calls [onLost], which by default halts the
     * process. Returns at once where no lock is held.
     */
    suspend fun watch(interval: Duration = WATCH_INTERVAL, onLost: () -> Unit = ::halt) {
        val connection = connection ?: return
        while (true) {
            delay(interval)
            val alive = withContext(io) { runCatching { connection.isValid(VALID_TIMEOUT_SECONDS) }.getOrDefault(false) }
            if (!alive) {
                log.error("Lost the worker lock's database connection; stopping so no second worker runs beside this one")
                onLost()
                return
            }
        }
    }

    override fun close() {
        connection?.close()
    }

    companion object {
        private val log = LoggerFactory.getLogger(WorkerLock::class.java)

        /** Any constant every AppView agrees on; the database's advisory locks are keyed by it. */
        internal const val KEY = 0x4154_5752_4b52_4c4bL

        private val WATCH_INTERVAL = 10.seconds
        private val RETRY_INTERVAL = 5.seconds
        private const val VALID_TIMEOUT_SECONDS = 5
        private const val EXIT_LOST_LOCK = 70
        private const val EXIT_NO_LOCK = 1

        /**
         * Waits until this process holds the lock for [url], asking again every few seconds. Only PostgreSQL has advisory locks: for any
         * other database (H2) it returns at once with no lock held, and a single worker is assumed. [connect]'s and the lock's blocking
         * JDBC calls run on [io].
         */
        suspend fun acquire(
            url: String,
            user: String,
            password: String,
            io: CoroutineDispatcher = Dispatchers.IO,
            connect: () -> Connection = { DriverManager.getConnection(url, user, password) },
        ): WorkerLock {
            if (!url.startsWith("jdbc:postgresql:")) return WorkerLock(null, io)
            var waiting = false
            while (true) {
                val connection = withContext(io) { connect() }
                val locked =
                    try {
                        withContext(io) { tryLock(connection) }
                    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                        connection.close()
                        throw e
                    }
                if (locked) {
                    if (waiting) log.info("Took the worker lock")
                    return WorkerLock(connection, io)
                }
                connection.close()
                if (!waiting) log.warn("Another AppView worker holds the worker lock; waiting for it to stop")
                waiting = true
                delay(RETRY_INTERVAL)
            }
        }

        /**
         * [acquire] for the worker role's start-up, which waits in the background while the server is up: a database that can't be reached
         * ends the process, as it did when the lock was taken before the server started.
         */
        suspend fun acquireOrExit(url: String, user: String, password: String): WorkerLock =
            try {
                acquire(url, user, password)
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                if (e is CancellationException) throw e
                log.error("Couldn't take the worker lock; stopping", e)
                exitProcess(EXIT_NO_LOCK)
            }

        private fun tryLock(connection: Connection): Boolean =
            connection.prepareStatement("SELECT pg_try_advisory_lock(?)").use { statement ->
                statement.setLong(1, KEY)
                statement.executeQuery().use { it.next() && it.getBoolean(1) }
            }

        private fun halt() = Runtime.getRuntime().halt(EXIT_LOST_LOCK)
    }
}
