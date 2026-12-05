package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer

/**
 * One of the athlete's one-record settings in their `self` space (rkey `self`), as a session keeps it: read once ([load]), again when a
 * settings page opens ([refresh]), and saved through [save], one at a time. What it reads or saves is [V], decoded from the record [T]
 * ([found]; [notFound] when there is none) with the changes still queued laid over it ([SelfRecordSaves.read]), and handed to [shown],
 * where its owner shows it. A read that fails, or a session that can't use the setting ([canUse]), reads nothing, so the next read tries
 * again.
 */
@Suppress("LongParameterList") // The record, how it reads, and where it's shown: each setting differs in all of them.
internal class SelfSetting<T, V : Any>(
    private val clients: SessionClients,
    private val saves: SelfRecordSaves,
    private val collection: String,
    private val serializer: KSerializer<T>,
    private val canUse: () -> Boolean,
    private val notFound: V,
    private val shown: (V) -> Unit,
    private val found: (T?) -> V,
) {
    private val mutex = Mutex()

    /** The setting as last read or saved this session; null until read. */
    private var value: V? = null

    /** The setting, read once per session (again after a failed read); null when it can't be read now. */
    suspend fun load(): V? = mutex.withLock { value ?: read() }

    /** The setting read again, as a settings page shows it on opening (another device may have changed it), or as last known. */
    suspend fun refresh(): V? = mutex.withLock { read() ?: value }

    /**
     * Runs [block], one save at a time, after refusing a session that can't write the record. [Saving.known] is the setting as the athlete
     * last saw it, which a change is made from.
     */
    suspend fun <R> save(block: suspend Saving.() -> R): R = mutex.withLock {
        clients.requireSpacesFor(Visibility.SELF, collection)
        Saving().block()
    }

    /** What a save can do: read what it changes from, queue the change, and show what was saved. */
    inner class Saving {
        /** The setting as this session knows it, read first if it hasn't been; throws when it can't be read now. */
        suspend fun known(): V = value ?: read() ?: error("$collection can't be read now")

        /** The setting as this session knows it, or null before it's read. */
        val shownNow: V?
            get() = value

        /** Queues the change from [before] (null: none stored) to [after], named by [page] in the upload queue. */
        suspend fun queue(before: T?, after: T, page: RejectedChange.SettingsPage) = saves.save(collection, serializer, before, after, page)

        /** Queues deleting the record, named by [page] in the upload queue. */
        suspend fun delete(page: RejectedChange.SettingsPage) = saves.delete(collection, page)

        /** Shows [saved] as the setting from now on. */
        fun show(saved: V) {
            value = saved
            shown(saved)
        }
    }

    private suspend fun read(): V? {
        if (!canUse()) return null
        return saves.readSetting(collection, RKEY, serializer, notFound, found)?.also {
            value = it
            shown(it)
        }
    }

    private companion object {
        const val RKEY = "self"
    }
}
