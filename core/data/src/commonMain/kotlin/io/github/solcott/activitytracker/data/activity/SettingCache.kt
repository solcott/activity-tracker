package io.github.solcott.activitytracker.data.activity

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A setting as a session keeps it: read once ([load]), again when a settings page opens ([refresh]), and changed one change at a time
 * ([locked]). [read] reads it now, null when it can't be read (or the session can't use it), so the next read tries again; every value read
 * or [Locked.show]n is handed to [shown], where its owner shows it. How a setting is read and saved is its owner's: this keeps only when.
 */
internal class SettingCache<V : Any>(private val read: suspend () -> V?, private val shown: (V) -> Unit = {}) {
    private val mutex = Mutex()

    /** The setting as last read or shown this session; null until read, and after [forget]. */
    private var value: V? = null

    /** The setting, read once per session (again after a failed read); null when it can't be read now. */
    suspend fun load(): V? = mutex.withLock { value ?: readNow() }

    /** The setting read again, as a settings page shows it on opening (another device may have changed it), or as last known. */
    suspend fun refresh(): V? = mutex.withLock { readNow() ?: value }

    /** Runs [block] while no other read or change of this setting runs. */
    suspend fun <R> locked(block: suspend Locked.() -> R): R = mutex.withLock { Locked().block() }

    /** Drops the value kept, so the next [load] reads it again. */
    fun forget() {
        value = null
    }

    /** What a change can do while it holds the setting. */
    inner class Locked {
        /** The setting as this session knows it, or null before it's read. */
        val known: V?
            get() = value

        /** The setting read now, kept and shown; null when it can't be read. */
        suspend fun read(): V? = readNow()

        /** Keeps and shows [saved] as the setting from now on. */
        fun show(saved: V) {
            value = saved
            shown(saved)
        }
    }

    private suspend fun readNow(): V? =
        read()?.also {
            value = it
            shown(it)
        }
}
