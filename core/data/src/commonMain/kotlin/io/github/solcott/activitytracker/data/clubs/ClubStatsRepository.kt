package io.github.solcott.activitytracker.data.clubs

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubLeaderEntry
import io.github.solcott.activitytracker.lexicon.app.ClubOwnPlace
import io.github.solcott.activitytracker.lexicon.app.ClubStatsTotal
import io.github.solcott.activitytracker.lexicon.app.GetClubLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetClubStats
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import kotlinx.coroutines.flow.Flow

/**
 * A club's totals for one club sport and period (clubs/club-stats): [sport] and [period] as the AppView chose them when asked for none,
 * [sports] with activity in the period, busiest first, and whether the club has [everCounted] any activity.
 */
data class ClubStats(
    val sport: String,
    val period: String,
    val total: ClubStatsTotal,
    val sports: List<String>,
    val everCounted: Boolean,
)

/** A club's stats and leaderboard, from the AppView, which serves them to the viewers it serves the club's feed to (clubs/club-stats). */
@SingleIn(SessionScope::class)
@Inject
class ClubStatsRepository(private val clients: SessionClients) {
    /** [club]'s totals in [sport] (null: the AppView's choice) over [period], a `ClubStatsPeriod` value. */
    fun clubStats(club: Did, sport: String?, period: String): Flow<Outcome<ClubStats>> = outcomeFlow {
        val output = clients.appView.query(GetClubStats.method, GetClubStats.Params(club, sport = sport, period = period))
        ClubStats(output.sport, output.period, output.total, output.sports, output.everCounted ?: output.sports.isNotEmpty())
    }

    /**
     * One page of [club]'s leaderboard in [sport] over [period], ranked by [rankBy] (a `ClubRankBy` value, null for the sport's default),
     * with the athlete's own place as the page's meta: null when they aren't a member.
     */
    suspend fun clubLeaderboardPage(
        club: Did,
        sport: String,
        period: String,
        rankBy: String?,
        cursor: String? = null,
    ): Outcome<Page<ClubLeaderEntry, ClubOwnPlace?>> = outcomeOf {
        val output =
            clients.appView.query(
                GetClubLeaderboard.method,
                GetClubLeaderboard.Params(club, sport = sport, period = period, rankBy = rankBy, cursor = cursor),
            )
        Page(output.entries, output.own, output.cursor)
    }
}
