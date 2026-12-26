package io.github.solcott.activitytracker.data.activity

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * What the app's browser tabs share besides their database (data/outbox): locks one tab holds at a time, and messages between them. Each
 * tab is a process of its own, and Room tells a tab only of its own changes. Everywhere but the web there's one process, [OneTab].
 */
interface AppTabs {
    /** Whether another tab can be open on the same database, so what follows does anything. */
    val shared: Boolean

    /** Runs [block] holding [name], waiting while another tab, or another caller in this one, has it. A closed tab lets go of its locks. */
    suspend fun <T> withLock(name: String, block: suspend () -> T): T

    /** [withLock], or null at once, without running [block], when [name] is taken. */
    suspend fun <T : Any> tryLock(name: String, block: suspend () -> T?): T?

    /**
     * Takes part in choosing the one tab that does what [name] names, telling [leads] each time this tab becomes it or stops being it. The
     * tab the athlete looks at takes over, since a browser slows the hidden ones to a crawl, and any other when the leading one closes.
     * Runs until cancelled, which gives it up.
     */
    suspend fun lead(name: String, leads: (Boolean) -> Unit): Nothing

    /** The messages the other tabs [send], from when it's collected. */
    val messages: Flow<String>

    /** Sends [message] to every other tab, not to this one. */
    fun send(message: String)
}

/** The app in one process, whose own mutexes are enough. */
object OneTab : AppTabs {
    override val shared = false

    override suspend fun <T> withLock(name: String, block: suspend () -> T): T = block()

    override suspend fun <T : Any> tryLock(name: String, block: suspend () -> T?): T? = block()

    override suspend fun lead(name: String, leads: (Boolean) -> Unit): Nothing {
        leads(true)
        awaitCancellation()
    }

    override val messages: Flow<String> = emptyFlow()

    override fun send(message: String) = Unit
}
