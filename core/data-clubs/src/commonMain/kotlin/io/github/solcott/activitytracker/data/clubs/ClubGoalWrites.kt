package io.github.solcott.activitytracker.data.clubs

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.AppSpaceScopes
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubGoalRecord
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri

/**
 * Writes a club's goals (goals/club-goals) into its own copy of its club space as the club, through the group session only owners and
 * admins hold, the way [ClubRepository] writes the profile. The goals domain's `ClubGoalRepository` writes through it, since the group
 * session is this domain's.
 */
@SingleIn(SessionScope::class)
@Inject
class ClubGoalWrites(private val sessions: GroupSessions) {
    /** Whether the athlete holds a session as [club] whose grant covers its goals: without one, set-a-goal isn't offered. */
    suspend fun canWrite(club: Did): Boolean =
        sessions.scope(club)?.let { AppSpaceScopes.canWrite(it, Nsid.SPACE_CLUB, Nsid.CLUB_GOAL) } ?: false

    /**
     * Writes [goal] at [rkey] as [club], first giving owners and admins goals' collection on a club made before them, keeping the rest of
     * the space's policy. A session granted before club goals is refused first ([ClubGoalsScopeMissingException]).
     */
    suspend fun put(club: Did, rkey: String, goal: ClubGoalRecord) {
        requireWrite(club)
        val space = clubSpace(club)
        val record = AtJson.encodeToJsonElement(ClubGoalRecord.serializer(), goal)
        sessions.asClub(club) {
            it.grantClubSpaceWrite(space)
            it.putRecord(space, Nsid.CLUB_GOAL, rkey, record)
        }
    }

    /** Deletes [club]'s goal at [rkey]; the AppView then drops it, and every joined goal naming it reads as removed. */
    suspend fun delete(club: Did, rkey: String) {
        requireWrite(club)
        sessions.asClub(club) { it.deleteRecord(clubSpace(club), Nsid.CLUB_GOAL, rkey) }
    }

    private fun clubSpace(club: Did) = SpaceUri.of(club, Nsid.SPACE_CLUB, "self")

    private suspend fun requireWrite(club: Did) {
        if (!sessions.has(club)) throw GroupSessionRefusedException(club)
        if (!canWrite(club)) throw ClubGoalsScopeMissingException(club)
    }
}
