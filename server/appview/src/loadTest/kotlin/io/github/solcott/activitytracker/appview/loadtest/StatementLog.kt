package io.github.solcott.activitytracker.appview.loadtest

import java.util.concurrent.ConcurrentLinkedQueue
import org.jetbrains.exposed.v1.core.Transaction
import org.jetbrains.exposed.v1.core.statements.GlobalStatementInterceptor
import org.jetbrains.exposed.v1.core.statements.StatementContext
import org.jetbrains.exposed.v1.core.statements.api.PreparedStatementApi
import org.jetbrains.exposed.v1.core.statements.expandArgs

/**
 * Every SQL statement Exposed runs while [recording], with its arguments inlined and how long its execution took, registered with Exposed
 * through `META-INF/services` so the AppView's own transactions are seen unchanged. The harness runs one request at a time, so one global
 * sink is enough.
 */
class StatementLog : GlobalStatementInterceptor {
    private val started = ThreadLocal<Long>()

    override fun beforeExecution(transaction: Transaction, context: StatementContext) {
        started.set(System.nanoTime())
    }

    override fun afterExecution(transaction: Transaction, contexts: List<StatementContext>, executedStatement: PreparedStatementApi) {
        val began = started.get() ?: return
        if (recording) executed += Executed(contexts.firstOrNull()?.expandArgs(transaction).orEmpty(), System.nanoTime() - began)
    }

    /** A statement as run, and its execution time (not counting reading its rows). */
    data class Executed(val sql: String, val nanos: Long)

    companion object {
        @Volatile var recording = false

        val executed = ConcurrentLinkedQueue<Executed>()

        /** What ran during [block], with [block]'s result. */
        inline fun <T> capture(block: () -> T): Pair<T, List<Executed>> {
            executed.clear()
            recording = true
            try {
                return block() to executed.toList()
            } finally {
                recording = false
            }
        }
    }
}
