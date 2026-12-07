package io.github.solcott.activitytracker.data.activity

/**
 * Runs as a queued profile save (`profile`'s `ProfileSaves`) is about to store the athlete's training at a narrower visibility: whatever
 * reveals it more widely (their activities' zones) is narrowed first, so a failure leaves it narrower than the training rather than wider.
 * Throws to stop the save; [queuedBefore] is the save's outbox row, so writes queued before it that are still unsent stop it too.
 */
fun interface TrainingNarrowing {
    suspend fun narrowTo(visibility: String, queuedBefore: Long)
}

/** Where the signed-in athlete's training details are, which zones go no wider than (`profile` implements it). */
interface TrainingVisibility {
    /** As saved now, from their PDS rather than the AppView: a visibility, or null when they have none. */
    suspend fun saved(): String?

    /** As the athlete's queued profile saves leave it, the last one that sets training winning; null when none does. */
    suspend fun queued(): String?
}
