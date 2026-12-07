package io.github.solcott.activitytracker.data.activity

import kotlinx.coroutines.flow.StateFlow

/** The batch saves the upload queue lists beside its imports (`importsave`'s `ImportSaves`). */
interface QueuedSaves {
    /** Batch saves whose runner is working on them now, by batch id. */
    val running: StateFlow<Set<String>>

    /** Ends save [batchId]: lets go of its files and drops it. */
    suspend fun end(batchId: String)
}
