package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Hooks `activity` declares for higher domains, doing nothing, for tests that build `activity`'s classes without those domains. */
object NoPublishedTypes : PublishedTypes {
    override suspend fun remember(type: ActivityType) = Unit
}

/** Training never set and no profile save queued. */
object NoTrainingVisibility : TrainingVisibility {
    override suspend fun saved(): String? = null

    override suspend fun queued(): String? = null
}

/** No batch saves. */
object NoQueuedSaves : QueuedSaves {
    override val running: StateFlow<Set<String>> = MutableStateFlow(emptySet())

    override suspend fun end(batchId: String) = Unit
}
