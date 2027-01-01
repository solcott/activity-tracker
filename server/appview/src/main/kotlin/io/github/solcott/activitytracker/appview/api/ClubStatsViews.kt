package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.AthleteDayTotals
import io.github.solcott.activitytracker.appview.db.AthleteMonthTotals
import io.github.solcott.activitytracker.appview.db.inListIfGiven
import io.github.solcott.activitytracker.appview.db.inWindow
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.STAT_SPORT_REQUIRED
import io.github.solcott.activitytracker.appview.index.Totals
import io.github.solcott.activitytracker.appview.index.countsInStats
import io.github.solcott.activitytracker.appview.index.monthOf
import io.github.solcott.activitytracker.appview.index.sum
import io.github.solcott.activitytracker.appview.viewerToday
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.CLUB_GOAL_MAX_DAYS
import io.github.solcott.activitytracker.lexicon.app.ClubLeaderEntry
import io.github.solcott.activitytracker.lexicon.app.ClubOwnPlace
import io.github.solcott.activitytracker.lexicon.app.ClubRankBy
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.ClubStatsPeriod
import io.github.solcott.activitytracker.lexicon.app.ClubStatsTotal
import io.github.solcott.activitytracker.lexicon.app.GetClubLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetClubSpanTotals
import io.github.solcott.activitytracker.lexicon.app.GetClubStats
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.app.rankings
import java.time.LocalDate
import kotlin.time.Clock
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * A club's stats (clubs/club-stats): its listed members' totals per club sport and period, and its leaderboard. Built from each athlete's
 * day and month totals (`index/ClubStatTotals.kt`) with membership, the stats choices, takedowns and `!hide` labels applied here, when
 * read; served only to the club's confirmed members ([ClubViews.statsScope]), even where its feed is shown to non-members, and never an
 * activity, its start or its own figures.
 */
@Suppress("TooManyFunctions") // One per stats query, plus the club goal totals that read the same day totals.
class ClubStatsViews(
    private val db: Database,
    private val clubs: ClubViews,
    private val avatars: AvatarUrls,
    private val clock: Clock = Clock.System,
) {
    suspend fun stats(viewer: Did, params: GetClubStats.Params): GetClubStats.Output = db.tx {
        val scope = with(clubs) { statsScope(params.club, viewer) }
        val period = periodOf(params.period)
        val window = windowOf(period, params.today)
        // The members the leaderboard shows this viewer, so the totals are theirs.
        val shown = shownMembers(viewer, scope)
        val bySport = sportTotals(viewer, shown, window)
        val sports = bySport.entries.filter { it.value.count > 0 }.sortedByDescending { it.value.count }.map { it.key }
        val sport =
            params.sport?.also(::requireSport)
                ?: ClubStatSport.all.firstOrNull { it in sports && it in scope.clubSports.map { s -> ClubStatSport.of(s, null) } }
                ?: sports.firstOrNull()
                ?: scope.clubSports.firstOrNull()?.let { ClubStatSport.of(it, null) }
                ?: ClubStatSport.RIDE
        val members = memberTotals(viewer, shown, listOf(sport), window).filterValues { it.count > 0 }
        val total = members.values.sum()
        GetClubStats.Output(
            sport = sport,
            period = period,
            total =
                ClubStatsTotal(
                    total.distance,
                    movingTime = total.movingTime,
                    elevationGain = total.elevationGain,
                    count = total.count,
                    members = members.size,
                ),
            sports = sports,
            everCounted = sports.isNotEmpty() || everCounted(shown),
        )
    }

    suspend fun leaderboard(viewer: Did, params: GetClubLeaderboard.Params): GetClubLeaderboard.Output = db.tx {
        val scope = with(clubs) { statsScope(params.club, viewer) }
        requireSport(params.sport)
        val period = periodOf(params.period)
        val rankBy = params.rankBy ?: ClubStatSport.rankings(params.sport).first()
        if (rankBy !in ClubStatSport.rankings(params.sport)) invalidRequest("A ${params.sport} board doesn't rank by $rankBy")
        val totals = memberTotals(viewer, shownMembers(viewer, scope), listOf(params.sport), windowOf(period)).filterValues { it.count > 0 }
        boardPage(
            viewer,
            scope,
            totals,
            rankBy,
            Paging.clamp(params.limit, max = GetClubLeaderboard.MAX_LIMIT, default = LEADERBOARD_DEFAULT_LIMIT),
            params.cursor,
        )
    }

    /**
     * [GetClubSpanTotals]: the club's totals over the two most recent spans as long as `start` to `end`, for the new club goal form
     * (goals/club-goals). Both are past: the recent one ends the day before the earlier of `start` and the viewer's today. Served to the
     * club's confirmed members only and counted as its stats are, so it says no more than its stats could.
     */
    suspend fun spanTotals(viewer: Did, params: GetClubSpanTotals.Params): GetClubSpanTotals.Output = db.tx {
        val scope = with(clubs) { statsScope(params.club, viewer) }
        params.sport?.let(::requireSport)
        val start = dayOf(params.start, "start")
        val end = dayOf(params.end, "end")
        if (end < start) invalidRequest("The span ends before it starts")
        val days = end - start + 1
        if (days > CLUB_GOAL_MAX_DAYS) invalidRequest("A span is at most $CLUB_GOAL_MAX_DAYS days")
        // Absent sport: every one of the club's sports, as a club goal without one counts.
        val sports = params.sport?.let(::listOf) ?: scope.clubSports.map { ClubStatSport.of(it, null) }.distinct()
        val shown = shownMembers(viewer, scope)
        val until = minOf(start, clock.viewerToday(params.today).toEpochDay())
        fun totalOver(window: DayWindow): ClubStatsTotal {
            val members = memberTotals(viewer, shown, sports, window).filterValues { it.count > 0 }
            val total = members.values.sum()
            return ClubStatsTotal(
                total.distance,
                movingTime = total.movingTime,
                elevationGain = total.elevationGain,
                count = total.count,
                members = members.size,
            )
        }
        GetClubSpanTotals.Output(
            days.toInt(),
            recent = totalOver(DayWindow(until - days, until)),
            earlier = totalOver(DayWindow(until - 2 * days, until - days)),
        )
    }

    /**
     * A page of [pageSize] of [totals] ranked by [rankBy], highest first and ties by DID, with [viewer]'s own place on every page while
     * they're a member: the club's board, and a club goal's top riders (goals/club-goals), each query clamping its own limit.
     */
    @Suppress("LongParameterList") // The ranking and its page.
    internal fun JdbcTransaction.boardPage(
        viewer: Did,
        scope: StatsScope,
        totals: Map<String, Totals>,
        rankBy: String,
        pageSize: Int,
        cursor: String?,
    ): GetClubLeaderboard.Output {
        val ranked =
            totals.entries.sortedWith(compareByDescending<Map.Entry<String, Totals>> { metricOf(it.value, rankBy) }.thenBy { it.key })
        val offset = offsetOf(cursor)
        val page = offsetPageAt(ranked, offset, pageSize)
        val ownIndex = ranked.indexOfFirst { it.key == viewer.value }
        val profiles = basicProfiles(page.items.map { it.key } + listOfNotNull(viewer.value.takeIf { ownIndex >= 0 }), avatars)
        fun entryOf(index: Int, entry: Map.Entry<String, Totals>) =
            ClubLeaderEntry(
                rank = index + 1,
                actor = profiles[entry.key] ?: unknownProfile(entry.key),
                distance = entry.value.distance,
                movingTime = entry.value.movingTime,
                elevationGain = entry.value.elevationGain,
                count = entry.value.count,
            )
        val own =
            when {
                !scope.viewerMember -> null
                !scope.viewerListed -> ClubOwnPlace(listed = false)
                else -> ClubOwnPlace(listed = true, entry = ownIndex.takeIf { it >= 0 }?.let { entryOf(it, ranked[it]) })
            }
        return GetClubLeaderboard.Output(page.items.mapIndexed { i, entry -> entryOf(offset + i, entry) }, cursor = page.cursor, own = own)
    }

    /**
     * A club goal's totals for [viewer] (goals/club-goals): each of the club's listed members the board shows them, summed across [sports]
     * over [window] (only those with an activity counted), and the same members' sum by local day for its chart. Counted as the stats are.
     */
    internal fun JdbcTransaction.goalTotals(viewer: Did, scope: StatsScope, sports: List<String>, window: DayWindow): GoalTotals {
        val shown = shownMembers(viewer, scope)
        val members = memberTotals(viewer, shown, sports, window).filterValues { it.count > 0 }
        return GoalTotals(members, dayTotals(viewer, shown, sports, window))
    }

    /** [members]' totals in [sports] by local day over [window], less the activities [leftOut] for [viewer]. */
    private fun JdbcTransaction.dayTotals(
        viewer: Did,
        members: List<String>,
        sports: List<String>,
        window: DayWindow,
    ): Map<Long, Totals> {
        if (members.isEmpty() || sports.isEmpty()) return emptyMap()
        val rows =
            AthleteDayTotals.selectAll()
                .where {
                    (AthleteDayTotals.did inList members) and
                        (AthleteDayTotals.sport inList sports) and
                        inWindow(AthleteDayTotals.day, window.since, window.until)
                }
                .groupBy({ it[AthleteDayTotals.day] }) { Totals.ofDayRow(it) }
                .mapValues { (_, all) -> all.sum() }
        val leftOut =
            leftOut(viewer, members, sports, window) { checkNotNull(it[Activities.startedOn]) { "a counted activity has a start day" } }
        return rows.mapValues { (day, totals) -> leftOut[day]?.let { totals - it } ?: totals }
    }

    /**
     * [scope]'s listed members the board may show [viewer], in the listing's order: in no block with them either way, and without `!hide`
     * (the viewer always sees themselves).
     */
    private fun JdbcTransaction.shownMembers(viewer: Did, scope: StatsScope): List<String> {
        val members = scope.listed
        if (members.isEmpty()) return emptyList()
        val hidden =
            Actors.select(Actors.did)
                .where { (Actors.did inList members) and not(boardShows(viewer, Actors.did)) }
                .map { it[Actors.did] }
                .toSet()
        return members.filter { it !in hidden }
    }

    /** Each club sport's totals over [members] in [window], as [viewer] is shown them. */
    private fun JdbcTransaction.sportTotals(viewer: Did, members: List<String>, window: DayWindow): Map<String, Totals> {
        if (members.isEmpty()) return emptyMap()
        val rows = totalsRows(members, null, window)
        val leftOut = leftOutRows(viewer, members, null, window)
        return (rows.keys + leftOut.keys)
            .map { it.second }
            .toSet()
            .associateWith { sport ->
                rows.filterKeys { it.second == sport }.values.sum() - leftOut.filterKeys { it.second == sport }.values.sum()
            }
    }

    /**
     * Each of [members]' totals across [sports] over [window], less the activities [leftOut] for [viewer] in each sport: one read of the
     * totals and one of those, whatever the number of sports.
     */
    private fun JdbcTransaction.memberTotals(
        viewer: Did,
        members: List<String>,
        sports: List<String>,
        window: DayWindow,
    ): Map<String, Totals> {
        if (members.isEmpty() || sports.isEmpty()) return emptyMap()
        val leftOut = leftOutRows(viewer, members, sports, window)
        return totalsRows(members, sports, window)
            .entries
            .groupBy({ it.key.first }) { (key, totals) -> leftOut[key]?.let { totals - it } ?: totals }
            .mapValues { (_, all) -> all.sum() }
    }

    /**
     * Totals by (member, sport), in [sports] or every sport when null, from the month rows when [window] covers whole months, else the day
     * rows.
     */
    private fun JdbcTransaction.totalsRows(
        members: List<String>,
        sports: List<String>?,
        window: DayWindow,
    ): Map<Pair<String, String>, Totals> =
        if (window.wholeMonths) {
            sumTable(AthleteMonthTotals.did, AthleteMonthTotals.sport, AthleteMonthTotals.month, members, sports, window) {
                Totals.ofMonthRow(it)
            }
        } else {
            sumTable(AthleteDayTotals.did, AthleteDayTotals.sport, AthleteDayTotals.day, members, sports, window) { Totals.ofDayRow(it) }
        }

    @Suppress("LongParameterList") // One table's key columns, and what to read.
    private fun JdbcTransaction.sumTable(
        did: Column<String>,
        sport: Column<String>,
        day: Column<Long>,
        members: List<String>,
        only: List<String>?,
        window: DayWindow,
        totals: (ResultRow) -> Totals,
    ): Map<Pair<String, String>, Totals> =
        did.table
            .selectAll()
            .where {
                (did inList members) and inListIfGiven(sport, only) and inWindow(day, window.since, window.until)
            }
            .groupBy({ it[did] to it[sport] }, totals)
            .mapValues { (_, all) -> all.sum() }

    /** The counted activities a label leaves out for [viewer] ([leftOut]), by (member, sport). */
    private fun JdbcTransaction.leftOutRows(
        viewer: Did,
        members: List<String>,
        sports: List<String>?,
        window: DayWindow,
    ): Map<Pair<String, String>, Totals> =
        leftOut(viewer, members, sports, window) {
            it[Activities.authorDid] to checkNotNull(it[Activities.statSport]) { STAT_SPORT_REQUIRED }
        }

    /**
     * [members]' counted activities in [sports] (every sport when null) over [window] that a label leaves out for [viewer], summed by
     * [key]: a `!takedown` for everyone, a `!hide` for all but its athlete ([unhidden]). The stored totals count them, since a label's
     * effect can lapse without any write and a `!hide` depends on who asks, so they're taken out here instead.
     */
    @Suppress("LongParameterList") // Who asks, what to read, and the key.
    private fun <K> JdbcTransaction.leftOut(
        viewer: Did,
        members: List<String>,
        sports: List<String>?,
        window: DayWindow,
        key: (ResultRow) -> K,
    ): Map<K, Totals> =
        Activities.select(listOf(Activities.authorDid, Activities.statSport, Activities.startedOn) + Totals.ACTIVITY_COLUMNS)
            .where {
                (Activities.authorDid inList members) and
                    countsInStats() and
                    (labelled(Activities.uri, LabelValues.TAKEDOWN, Activities.cid) or
                        not(unhidden(viewer, Activities.authorDid, Activities.uri))) and
                    inListIfGiven(Activities.statSport, sports) and
                    inWindow(Activities.startedOn, window.since, window.until)
            }
            .groupBy(key) { Totals.ofActivity(it) }
            .mapValues { (_, all) -> all.sum() }

    private fun JdbcTransaction.everCounted(members: List<String>): Boolean =
        members.isNotEmpty() &&
            !AthleteMonthTotals.select(AthleteMonthTotals.did).where { AthleteMonthTotals.did inList members }.limit(1).empty()

    /** [period]'s days, against the viewer's [today] when it is within a day of the AppView's date in UTC, else that date. */
    private fun windowOf(period: String, today: String? = null): DayWindow {
        val window = boardWindow(period, clock.viewerToday(today))
        val since = window.since?.let { LocalDate.parse(it).toEpochDay() }
        val until = window.until?.let { LocalDate.parse(it).toEpochDay() }
        return DayWindow(since, until)
    }

    private companion object {
        fun periodOf(period: String?): String =
            (period ?: ClubStatsPeriod.THIS_WEEK).also { if (it !in ClubStatsPeriod.all) invalidRequest("Unknown period: $it") }

        fun requireSport(sport: String) {
            if (sport !in ClubStatSport.all) invalidRequest("Unknown club sport: $sport")
        }

        /** [date] (YYYY-MM-DD) as an epoch day, refused when it doesn't parse. */
        fun dayOf(date: String, name: String): Long =
            runCatching { LocalDate.parse(date).toEpochDay() }.getOrNull() ?: invalidRequest("Not a date: $name")
    }
}

/** A club goal's members' totals over its window, and the club's by local day ([ClubStatsViews.goalTotals]). */
internal data class GoalTotals(val members: Map<String, Totals>, val byDay: Map<Long, Totals>)

/** [totals]' figure for [rankBy], a [ClubRankBy] value: a club goal's measures share them (distance, movingTime, elevationGain, count). */
internal fun metricOf(totals: Totals, rankBy: String): Long =
    when (rankBy) {
        ClubRankBy.MOVING_TIME -> totals.movingTime
        ClubRankBy.ELEVATION_GAIN -> totals.elevationGain
        ClubRankBy.COUNT -> totals.count.toLong()
        else -> totals.distance
    }

/** A period's local days, [since] inclusive and [until] exclusive, each null when unbounded. */
internal data class DayWindow(val since: Long?, val until: Long?) {
    /** Whether the window starts and ends on month boundaries, so the month totals answer it. */
    val wholeMonths: Boolean
        get() = (since == null || monthOf(since) == since) && (until == null || monthOf(until) == until)
}

private operator fun Totals.minus(other: Totals) =
    Totals(
        (distance - other.distance).coerceAtLeast(0),
        (movingTime - other.movingTime).coerceAtLeast(0),
        (elevationGain - other.elevationGain).coerceAtLeast(0),
        (count - other.count).coerceAtLeast(0),
    )

/** How many entries a leaderboard page holds when the client asks for no limit: the getClubLeaderboard lexicon's default. */
private const val LEADERBOARD_DEFAULT_LIMIT = 50
