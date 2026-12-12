package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.ClubGoals
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.Goals
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.Totals
import io.github.solcott.activitytracker.appview.utcDate
import io.github.solcott.activitytracker.appview.viewerToday
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubGoalRecord
import io.github.solcott.activitytracker.lexicon.app.ClubGoalStatus
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.ClubGoalViewerState
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.GetClubGoal
import io.github.solcott.activitytracker.lexicon.app.GetClubGoals
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.clampToInt
import io.github.solcott.activitytracker.lexicon.app.goalElapsed
import io.github.solcott.activitytracker.lexicon.app.goalRunningTotals
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.app.ofClubGoal
import io.ktor.http.HttpStatusCode
import java.time.LocalDate
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlinx.datetime.toKotlinLocalDate
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.countDistinct
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.stringParam
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * Club goals (goals/club-goals): a club's goals with the club's total, counted as its stats are ([ClubStatsViews.goalTotals]), served to
 * its confirmed members and, for a Public club, to any signed-in viewer ([eventAudience], the same rule as its events); top riders, the
 * number who joined and the viewer's own share to members only. Never an activity, and never a member's figures to anyone but them, except
 * as a rank on the riders board, as the club board shows.
 */
class ClubGoalViews(
    private val db: Database,
    private val clubs: ClubViews,
    private val stats: ClubStatsViews,
    private val clock: Clock = Clock.System,
) {
    /** [GetClubGoals]: the club's goals in progress, then upcoming, then those that ended in the last 30 days. */
    suspend fun goals(viewer: Did, params: GetClubGoals.Params): GetClubGoals.Output = db.tx {
        val reader = requireEventReader(params.club.value, viewer, refusal = GOALS_REFUSED)
        val club = reader.club[Clubs.did]
        val today = clock.viewerToday(params.today)
        val now = clock.now()
        val recent = today.toEpochDay() - RECENTLY_ENDED.inWholeDays
        val rows =
            ClubGoals.selectAll()
                .where {
                    (ClubGoals.clubDid eq club) and
                        (ClubGoals.endDay greaterEq recent) and
                        (ClubGoals.endedAt.isNull() or (ClubGoals.endedAt greaterEq (now - RECENTLY_ENDED).toEpochMilliseconds()))
                }
                .orderBy(ClubGoals.startDay to SortOrder.ASC, ClubGoals.uri to SortOrder.ASC)
                .toList()
        val listing = with(clubs) { statsListing(Did(club), viewer) }
        val views = rows.map { goalView(it, reader, viewer, listing, today).view }
        GetClubGoals.Output(views.sortedBy { STATUS_ORDER.indexOf(it.status).let { i -> if (i < 0) STATUS_ORDER.size else i } })
    }

    /** [GetClubGoal]: one club goal, with a page of its top riders and the viewer's own place for a member. */
    suspend fun goal(viewer: Did, params: GetClubGoal.Params): GetClubGoal.Output = db.tx {
        val row = ClubGoals.selectAll().where { ClubGoals.uri eq params.uri.value }.singleOrNull() ?: goalNotFound(params.uri)
        val reader = requireEventReader(row[ClubGoals.clubDid], viewer, refusal = GOALS_REFUSED) { goalNotFound(params.uri) }
        val listing = with(clubs) { statsListing(Did(row[ClubGoals.clubDid]), viewer) }
        val built = goalView(row, reader, viewer, listing, clock.viewerToday(params.today))
        if (reader.audience != EventAudience.MEMBERS) return@tx GetClubGoal.Output(built.view, riders = emptyList())
        val board =
            with(stats) {
                boardPage(
                    viewer,
                    listing,
                    built.members,
                    row[ClubGoals.measure],
                    Paging.clamp(params.limit, max = GetClubGoal.MAX_LIMIT, default = DEFAULT_RIDERS),
                    params.cursor,
                )
            }
        GetClubGoal.Output(built.view, riders = board.entries, own = board.own, cursor = board.cursor)
    }

    /**
     * The club goal at [uri] as [viewer] is served it inside their own joined goal (goals/club-goals): null when it's gone or they may no
     * longer read it, with the reason ([ClubGoalRead]).
     */
    @Suppress("ReturnCount") // Each reason it isn't shown returns as soon as it shows.
    internal fun JdbcTransaction.clubGoalFor(uri: String, viewer: Did, today: String?): ClubGoalRead {
        val row = ClubGoals.selectAll().where { ClubGoals.uri eq uri }.singleOrNull() ?: return ClubGoalRead.Removed
        val clubRow = shownClubRow(row[ClubGoals.clubDid], viewer) ?: return ClubGoalRead.Removed
        val audience = eventAudience(clubRow, viewer) ?: return ClubGoalRead.NotMember
        val listing = with(clubs) { statsListing(Did(row[ClubGoals.clubDid]), viewer) }
        val view = goalView(row, EventReader(clubRow, audience), viewer, listing, clock.viewerToday(today)).view
        return ClubGoalRead.Shown(view, asMember = audience == EventAudience.MEMBERS)
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod") // One view, each field from the same totals.
    private fun JdbcTransaction.goalView(row: ResultRow, reader: EventReader, viewer: Did, listing: StatsScope, today: LocalDate): Built {
        val club = row[ClubGoals.clubDid]
        val record = AtJson.decodeFromString(ClubGoalRecord.serializer(), row[ClubGoals.record])
        val start = row[ClubGoals.startDay]
        val end = row[ClubGoals.endDay]
        val day = today.toEpochDay()
        val endedDay = row[ClubGoals.endedAt]?.let { utcDate(it).toEpochDay() }
        val last = minOf(end, day, endedDay ?: end)
        // Absent sport: every one of the club's sports, as they are now.
        val sports = row[ClubGoals.sport]?.let(::listOf) ?: listing.clubSports.map { ClubStatSport.of(it, null) }.distinct()
        val totals = with(stats) { goalTotals(viewer, listing, sports, DayWindow(start, last + 1)) }
        val measure = row[ClubGoals.measure]
        val value = totals.members.values.sumOf { metricOf(it, measure) }
        val target = row[ClubGoals.targetAtEnd] ?: row[ClubGoals.target]
        val status =
            when {
                value >= target -> ClubGoalStatus.MET
                endedDay != null -> ClubGoalStatus.ENDED
                day < start -> ClubGoalStatus.UPCOMING
                day > end -> ClubGoalStatus.MISSED
                else -> ClubGoalStatus.IN_PROGRESS
            }
        val elapsed = if (day in start..end && endedDay == null) goalElapsed(day - start + 1, end - start + 1) else null
        val days =
            if (last < start) {
                null
            } else {
                goalRunningTotals(LocalDate.ofEpochDay(start).toKotlinLocalDate(), LocalDate.ofEpochDay(last).toKotlinLocalDate()) { d ->
                    totals.byDay[d.toEpochDays()]?.let { metricOf(it, measure) } ?: 0
                }
            }
        val member = reader.audience == EventAudience.MEMBERS
        val uri = row[ClubGoals.uri]
        val viewerState =
            if (!member) {
                null
            } else {
                ClubGoalViewerState(
                    listed = listing.viewerListed,
                    joinedGoal =
                        Goals.select(Goals.uri)
                            .where { (Goals.clubGoalUri eq uri) and (Goals.authorDid eq viewer.value) }
                            .orderBy(Goals.uri)
                            .firstOrNull()
                            ?.let { AtUri(it[Goals.uri]) },
                    // Their own figures, to them alone; absent while they've left the club's stats.
                    share = if (listing.viewerListed) metricOf(totals.members[viewer.value] ?: Totals.ZERO, measure).clampToInt() else null,
                    canManage = ownsOrAdmins(confirmedRolesOf(club, viewer)),
                )
            }
        val view =
            ClubGoalView(
                uri = AtUri(uri),
                cid = Cid(row[ClubGoals.cid]),
                club = with(clubs) { basic(reader.club, viewer) },
                record = record,
                status = status,
                period =
                    GoalPeriodView(
                        start = LocalDate.ofEpochDay(start).toString(),
                        end = LocalDate.ofEpochDay(end).toString(),
                        target = target.clampToInt(),
                        value = value.clampToInt(),
                        outcome = GoalOutcome.ofClubGoal(status),
                        elapsed = elapsed,
                    ),
                days = days,
                contributors = if (member) totals.members.size else null,
                joined = if (member) joinedCount(club, uri) else null,
                viewer = viewerState,
            )
        return Built(view, totals.members)
    }

    /**
     * How many of the club's confirmed members joined the goal at [uri], in any tier: a count only, of goals served to anyone, so a goal or
     * account taken down counts for no one.
     */
    private fun JdbcTransaction.joinedCount(club: String, uri: String): Int {
        val authors = Goals.authorDid.countDistinct()
        return Goals.select(authors)
            .where {
                (Goals.clubGoalUri eq uri) and
                    confirmedMemberOf(stringParam(club), Goals.authorDid) and
                    served(null as Did?, Goals.authorDid, Goals.uri, Goals.cid)
            }
            .single()[authors]
            .toInt()
    }

    private class Built(val view: ClubGoalView, val members: Map<String, Totals>)

    private companion object {
        val RECENTLY_ENDED = 30.days
        // getClubGoal#limit default.
        const val DEFAULT_RIDERS = 50
        const val GOALS_REFUSED = "This club's goals aren't shown to you"
        val STATUS_ORDER =
            listOf(ClubGoalStatus.IN_PROGRESS, ClubGoalStatus.UPCOMING, ClubGoalStatus.MET, ClubGoalStatus.MISSED, ClubGoalStatus.ENDED)

        fun goalNotFound(uri: AtUri): Nothing =
            throw XrpcError(HttpStatusCode.BadRequest.value, GetClubGoal.GOAL_NOT_FOUND, "Unknown club goal $uri")
    }
}

/** A joined goal's club goal as its viewer may read it ([ClubGoalViews.clubGoalFor]). */
internal sealed interface ClubGoalRead {
    /** Shown as [view]; [asMember] when the viewer reads the club as a member, who sees its members too. */
    data class Shown(val view: ClubGoalView, val asMember: Boolean) : ClubGoalRead

    /** Deleted, or its club gone or hidden from the viewer. */
    data object Removed : ClubGoalRead

    /** The viewer no longer reads the club (left it, or it went members-only). */
    data object NotMember : ClubGoalRead
}
