package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.GetMembers

/**
 * Those of [athletes] who are members of [club], asked of the AppView in batches of [GetMembers.MAX_ACTORS] (Invite people leaves them
 * out), so a club of any size is checked; empty when the viewer can't see its members.
 */
suspend fun ClubRepository.membersAmong(club: Did, athletes: List<Did>): Set<Did> =
    athletes.distinct().chunked(GetMembers.MAX_ACTORS).flatMapTo(HashSet()) { batch ->
        members(club, batch.size, actors = batch).map { it.actor.did }
    }
