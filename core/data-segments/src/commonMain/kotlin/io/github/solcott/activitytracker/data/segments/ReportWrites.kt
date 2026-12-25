package io.github.solcott.activitytracker.data.segments

import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.undoingOnFailure
import io.github.solcott.activitytracker.data.updateAt
import io.github.solcott.activitytracker.lexicon.AtUri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * What the athlete changed of their reports this session, by the segment or site they're on ([changes]), each written through the [outbox]
 * and shown at once: a [T] of [none] until something changes.
 */
internal class ReportWrites<T>(private val none: T, private val outbox: OutboxProcessor) {
    private val mutex = Mutex()

    val changes: StateFlow<Map<String, T>>
        field = MutableStateFlow(emptyMap())

    /** Lays [change] over [place]'s reports and [queue]s its write, taking it back if that fails, then lets the outbox send it. */
    suspend fun write(place: AtUri, change: (T) -> T, queue: suspend () -> Unit) {
        mutex.withLock {
            val previous = changes.value
            changes.updateAt(place.value, none, change)
            undoingOnFailure({ changes.value = previous }) { queue() }
        }
        outbox.drain()
    }

    /** Changes every place's by what [forget] gives, which runs alone, as [write]'s queueing does. */
    suspend fun forget(forget: () -> (T) -> T) {
        mutex.withLock {
            val change = forget()
            changes.update { all -> all.mapValues { (_, held) -> change(held) } }
        }
    }
}
