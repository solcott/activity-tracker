package io.github.solcott.activitytracker.data.sites

import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.activity.OutboxDiscards
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid

/**
 * What routes forget when the athlete discards a refused route write (climbing/route-records, data/outbox): the route as published this
 * session ([RouteRepository.discarded]), so adding it again writes it again rather than handing back one that was never sent.
 */
@ContributesIntoSet(SessionScope::class)
@Inject
class RouteDiscards(private val routes: RouteRepository) : OutboxDiscards {
    override suspend fun forget(row: OutboxEntity, uri: AtUri): List<AtUri> {
        if (row.collection == Nsid.FEED_ROUTE) routes.discarded(uri)
        return emptyList()
    }
}
