package io.github.solcott.activitytracker.data.clubs

import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.activity.OutboxDiscards
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid

/** What club discussions forget when the athlete discards a refused write (data/outbox): the thread they posted or deleted. */
@ContributesIntoSet(SessionScope::class)
@Inject
class ClubDiscussionDiscards(private val discussions: ClubDiscussionRepository) : OutboxDiscards {
    override suspend fun forget(row: OutboxEntity, uri: AtUri): List<AtUri> {
        if (row.collection == Nsid.CLUB_THREAD) discussions.discarded(uri)
        return emptyList()
    }
}
