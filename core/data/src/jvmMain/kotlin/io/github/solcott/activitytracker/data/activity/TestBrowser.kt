package io.github.solcott.activitytracker.data.activity

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A browser's locks and channel, as its tabs see them. */
class TestBrowser {
    private val locks = ConcurrentHashMap<String, Mutex>()
    private val sent = MutableSharedFlow<Pair<AppTabs, String>>(extraBufferCapacity = 1_000)

    private val waiting = mutableListOf<AppTabs>()
    private val leads = mutableMapOf<AppTabs, (Boolean) -> Unit>()
    private var leader: AppTabs? = null

    /** The athlete switches to [tab], which takes over from the leader. */
    fun show(tab: AppTabs) = appoint(tab)

    private fun appoint(tab: AppTabs?) {
        if (tab === leader) return
        leader?.let { old -> leads[old]?.invoke(false) }
        leader = tab
        tab?.let { leads.getValue(it)(true) }
    }

    fun tab(): AppTabs =
        object : AppTabs {
            override suspend fun lead(name: String, leads: (Boolean) -> Unit): Nothing {
                this@TestBrowser.leads[this] = leads
                waiting += this
                if (leader == null) appoint(this)
                try {
                    awaitCancellation()
                } finally {
                    waiting -= this
                    if (leader === this) appoint(waiting.firstOrNull())
                }
            }

            override val shared = true

            override suspend fun <T> withLock(name: String, block: suspend () -> T): T = lock(name).withLock { block() }

            override suspend fun <T : Any> tryLock(name: String, block: suspend () -> T?): T? {
                val lock = lock(name)
                if (!lock.tryLock()) return null
                try {
                    return block()
                } finally {
                    lock.unlock()
                }
            }

            override val messages: Flow<String>
                get() = sent.filter { (from, _) -> from !== this }.map { it.second }

            override fun send(message: String) {
                check(sent.tryEmit(this to message))
            }
        }

    private fun lock(name: String) = locks.getOrPut(name) { Mutex() }
}
