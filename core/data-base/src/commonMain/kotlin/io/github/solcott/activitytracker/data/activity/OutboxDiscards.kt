package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Multibinds
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtUri

/**
 * What a domain forgets when the athlete discards a refused write ([RejectedChanges.discard]): the changes it laid over the screens for a
 * plain `put` or `delete` row, so the screens show what the PDS holds again. A queued operation forgets its own
 * ([OutboxOperation.discarded]). Each domain that lays changes over its reads contributes one (`@ContributesIntoSet(SessionScope::class)`),
 * so the outbox names no domain.
 */
interface OutboxDiscards {
    /** Forgets what [row], a write of [uri], laid over the screens, and returns the activities whose cached views it changed. */
    suspend fun forget(row: OutboxEntity, uri: AtUri): List<AtUri> = emptyList()

    /** The new activity [uri], none of which was published, was dropped: it leaves the athlete's lists. */
    suspend fun droppedNew(uri: AtUri) {}

    /** Reads [activities]' cached views again, once every row is forgotten. */
    suspend fun reload(activities: List<AtUri>) {}
}

/** Declares the discard handlers' set, so a session graph whose domains contribute none still has one. */
@ContributesTo(SessionScope::class)
interface OutboxDiscardHandlers {
    @Multibinds(allowEmpty = true) fun outboxDiscards(): Set<OutboxDiscards>
}
