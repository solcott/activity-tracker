package io.github.solcott.activitytracker.data.profile

import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.activity.OutboxDiscards
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid

/**
 * What the AI use and organization pages forget when the athlete discards a refused write of theirs (data/outbox): the change laid over
 * what the repo holds, so the page shows what the PDS has again.
 */
@ContributesIntoSet(SessionScope::class)
@Inject
class ProfileDiscards(private val ai: AiPreferenceRepository, private val organization: OrganizationRepository) : OutboxDiscards {
    override suspend fun forget(row: OutboxEntity, uri: AtUri): List<AtUri> {
        when (row.collection) {
            Nsid.AI_PREFERENCE -> ai.discarded()
            Nsid.ACTOR_ORGANIZATION -> organization.discarded()
        }
        return emptyList()
    }
}
