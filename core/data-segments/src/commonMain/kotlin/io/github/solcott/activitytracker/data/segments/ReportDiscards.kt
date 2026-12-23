package io.github.solcott.activitytracker.data.segments

import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.activity.OutboxDiscards
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid

/**
 * What trail and site reports forget when the athlete discards a refused write of one (data/outbox): the post, delete or removed photo laid
 * over the AppView's reports.
 */
@ContributesIntoSet(SessionScope::class)
@Inject
class ReportDiscards(private val trails: TrailReports, private val sites: SiteReports) : OutboxDiscards {
    override suspend fun forget(row: OutboxEntity, uri: AtUri): List<AtUri> {
        when (row.collection) {
            Nsid.FEED_TRAIL_REPORT -> trails.discarded(uri)
            Nsid.FEED_SITE_REPORT -> sites.discarded(uri)
        }
        return emptyList()
    }
}
