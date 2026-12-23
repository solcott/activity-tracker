package io.github.solcott.activitytracker.data.profile

import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.activity.OutboxDiscards
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid

/**
 * What blocks and mutes forget when the athlete discards a refused one (data/outbox), so nobody is shown as blocked who isn't. Each is
 * keyed by its subject's DID.
 */
@ContributesIntoSet(SessionScope::class)
@Inject
class BlockDiscards(private val blocks: BlockRepository) : OutboxDiscards {
    override suspend fun forget(row: OutboxEntity, uri: AtUri): List<AtUri> {
        when (row.collection) {
            Nsid.GRAPH_BLOCK -> blocks.discardedBlock(Did(row.rkey))
            Nsid.GRAPH_MUTE -> blocks.discardedMute(Did(row.rkey))
        }
        return emptyList()
    }
}
