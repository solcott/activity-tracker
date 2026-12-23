package io.github.solcott.activitytracker.data.clubs

import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.activity.OutboxDiscards
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid

/**
 * What races forget when the athlete discards a refused choice to be shown on one's results (data/outbox): the choice made this session.
 */
@ContributesIntoSet(SessionScope::class)
@Inject
class RaceOptInDiscards(private val races: RaceOptInRepository) : OutboxDiscards {
    override suspend fun forget(row: OutboxEntity, uri: AtUri): List<AtUri> {
        if (row.collection == Nsid.FEED_RACE_RESULTS_OPT_IN) races.discarded(uri)
        return emptyList()
    }
}
