package io.github.solcott.activitytracker.data.activity

/** Runs [block], and [undo] if it throws (cancellation included), so a change shown before a write is queued is taken back with it. */
inline fun <T> undoingOnFailure(undo: () -> Unit, block: () -> T): T {
    var done = false
    try {
        return block().also { done = true }
    } finally {
        if (!done) undo()
    }
}
