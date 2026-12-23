package io.github.solcott.activitytracker.data.segments

import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.activity.OutboxDiscards
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid

/**
 * What segments forget when the athlete discards a refused write (data/outbox): the stars, the names proposed and voted on, and the trail
 * details suggested, voted on and confirmed that this session laid over what's stored. A proposal's post is the feed's to forget.
 */
@ContributesIntoSet(SessionScope::class)
@Inject
class SegmentDiscards(private val stars: SegmentStars, private val names: SegmentNames, private val details: TrailContributions) :
    OutboxDiscards {
    override suspend fun forget(row: OutboxEntity, uri: AtUri): List<AtUri> {
        when (row.collection) {
            Nsid.FEED_SEGMENT_STAR -> stars.discarded(row.rkey)
            Nsid.FEED_SEGMENT_NAME_PROPOSAL,
            Nsid.FEED_SEGMENT_NAME_VOTE -> names.discarded(uri)
            Nsid.FEED_TRAIL_DETAIL_SUGGESTION,
            Nsid.FEED_TRAIL_DETAIL_VOTE -> details.discarded(uri)
        }
        return emptyList()
    }
}
