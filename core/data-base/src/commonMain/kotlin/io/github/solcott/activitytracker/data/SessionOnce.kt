package io.github.solcott.activitytracker.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A gate for work a session-scoped class runs once: the first [run] runs its block, and every later one (a recomposed session) does
 * nothing, even while the first is still running.
 */
class SessionOnce {
    private val mutex = Mutex()
    private var started = false

    /** Runs [block] if no call has before in this instance's life. */
    suspend fun run(block: suspend () -> Unit) {
        mutex.withLock {
            if (started) return
            started = true
        }
        block()
    }
}
