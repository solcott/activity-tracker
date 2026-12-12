package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.AthleteDayTotals
import io.github.solcott.activitytracker.appview.db.AthleteMonthTotals
import io.github.solcott.activitytracker.appview.db.eqIfGiven
import io.github.solcott.activitytracker.appview.db.inWindow
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.STAT_SPORT_REQUIRED
import io.github.solcott.activitytracker.appview.index.Totals
import io.github.solcott.activitytracker.appview.index.countsInStats
import io.github.solcott.activitytracker.appview.index.monthOf
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubLeaderEntry
import io.github.solcott.activitytracker.lexicon.app.ClubOwnPlace
import io.github.solcott.activitytracker.lexicon.app.ClubRankBy
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.ClubStatsPeriod
import io.github.solcott.activitytracker.lexicon.app.ClubStatsTotal
import io.github.solcott.activitytracker.lexicon.app.GetClubLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetClubStats
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.app.rankings
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.time.Clock
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * A club's stats (clubs/club-stats): its listed members' totals per club sport and period, and its leaderboard. Built from each athlete's
 * day and month totals (`index/ClubStatTotals.kt`) with membership, the stats choices and takedowns applied here, when read; served only to
 * the club's confirmed members ([ClubViews.statsScope]), even where its feed is shown to non-members, and never an activity, its start or
 * its own figures.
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
        val shown = shownTo(viewer, scope.listed).let { shown -> scope.listed.filter { it in shown } }
        val bySport = sportTotals(shown, window)
        val sports = bySport.entries.filter { it.value.count > 0 }.sortedByDescending { it.value.count }.map { it.key }
        val sport =
            params.sport?.also(::requireSport)
                ?: ClubStatSport.all.firstOrNull { it in sports && it in scope.clubSports.map { s -> ClubStatSport.of(s, null) } }
                ?: sports.firstOrNull()
                ?: scope.clubSports.firstOrNull()?.let { ClubStatSport.of(it, null) }
                ?: ClubStatSport.RIDE
        val members = memberTotals(shown, sport, window).filterValues { it.count > 0 }
        val total = members.values.fold(Totals.ZERO, Totals::plus)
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
        val shown = shownTo(viewer, scope.listed)
        val totals = memberTotals(scope.listed.filter { it in shown }, params.sport, windowOf(period)).filterValues { it.count > 0 }
        boardPage(viewer, scope, totals, rankBy, params.limit, params.cursor)
    }

    /**
     * A page of [totals] ranked by [rankBy], highest first and ties by DID, with [viewer]'s own place on every page while they're a member:
     * the club's board, and a club goal's top riders (goals/club-goals).
     */
    @Suppress("LongParameterList") // The ranking and its page.
    internal fun JdbcTransaction.boardPage(
        viewer: Did,
        scope: StatsScope,
        totals: Map<String, Totals>,
        rankBy: String,
        limit: Int?,
        cursor: String?,
    ): GetClubLeaderboard.Output {
        val ranked =
            totals.entries.sortedWith(compareByDescending<Map.Entry<String, Totals>> { metricOf(it.value, rankBy) }.thenBy { it.key })
        val page = offsetPage(ranked, limit, cursor)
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
        val offset = offsetOf(cursor)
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
        val shown = shownTo(viewer, scope.listed).let { shown -> scope.listed.filter { it in shown } }
        val members =
            sports
                .map { memberTotals(shown, it, window) }
                .fold(emptyMap<String, Totals>()) { sum, more ->
                    (sum.keys + more.keys).associateWith { (sum[it] ?: Totals.ZERO) + (more[it] ?: Totals.ZERO) }
                }
                .filterValues { it.count > 0 }
        return GoalTotals(members, dayTotals(shown, sports, window))
    }

    /** [members]' totals in [sports] by local day over [window], less their taken-down activities. */
    private fun JdbcTransaction.dayTotals(members: List<String>, sports: List<String>, window: DayWindow): Map<Long, Totals> {
        if (members.isEmpty() || sports.isEmpty()) return emptyMap()
        val rows =
            AthleteDayTotals.selectAll()
                .where {
                    (AthleteDayTotals.did inList members) and
                        (AthleteDayTotals.sport inList sports) and
                        inWindow(AthleteDayTotals.day, window.since, window.until)
                }
                .groupBy({ it[AthleteDayTotals.day] }) {
                    Totals(
                        it[AthleteDayTotals.distance],
                        it[AthleteDayTotals.movingTime],
                        it[AthleteDayTotals.elevationGain],
                        it[AthleteDayTotals.count],
                    )
                }
                .mapValues { (_, all) -> all.fold(Totals.ZERO, Totals::plus) }
        val takenDown =
            Activities.select(
                    Activities.startedOn,
                    Activities.distance,
                    Activities.movingTime,
                    Activities.elapsedTime,
                    Activities.elevationGain,
                )
                .where {
                    (Activities.authorDid inList members) and
                        countsInStats() and
                        labelled(Activities.uri, LabelValues.TAKEDOWN, Activities.cid) and
                        (Activities.statSport inList sports) and
                        inWindow(Activities.startedOn, window.since, window.until)
                }
                .groupBy({ checkNotNull(it[Activities.startedOn]) { "a counted activity has a start day" } }) {
                    Totals(
                        it[Activities.distance] ?: 0,
                        it[Activities.movingTime] ?: it[Activities.elapsedTime] ?: 0,
                        it[Activities.elevationGain] ?: 0,
                        1,
                    )
                }
                .mapValues { (_, all) -> all.fold(Totals.ZERO, Totals::plus) }
        return rows.mapValues { (day, totals) -> takenDown[day]?.let { totals - it } ?: totals }
    }

    /** [members] the board may show [viewer]: in no block with them either way, and without `!hide` (the viewer always sees themselves). */
    private fun JdbcTransaction.shownTo(viewer: Did, members: List<String>): Set<String> =
        if (members.isEmpty()) {
            emptySet()
        } else {
            val hidden =
                Actors.select(Actors.did)
                    .where {
                        (Actors.did inList members) and not(boardShows(viewer, Actors.did))
                    }
                    .map { it[Actors.did] }
                    .toSet()
            members.toSet() - hidden
        }

    /** Each club sport's totals over [members] in [window]. */
    private fun JdbcTransaction.sportTotals(members: List<String>, window: DayWindow): Map<String, Totals> {
        if (members.isEmpty()) return emptyMap()
        val rows = totalsRows(members, null, window)
        val takenDown = takenDownRows(members, null, window)
        return (rows.keys + takenDown.keys)
            .map { it.second }
            .toSet()
            .associateWith { sport ->
                rows.filterKeys { it.second == sport }.values.fold(Totals.ZERO, Totals::plus) -
                    takenDown.filterKeys { it.second == sport }.values.fold(Totals.ZERO, Totals::plus)
            }
    }

    /** Each of [members]' totals in [sport] over [window], less their taken-down activities. */
    private fun JdbcTransaction.memberTotals(members: List<String>, sport: String, window: DayWindow): Map<String, Totals> {
        if (members.isEmpty()) return emptyMap()
        val rows = totalsRows(members, sport, window).mapKeys { it.key.first }
        val takenDown = takenDownRows(members, sport, window).mapKeys { it.key.first }
        return rows.mapValues { (did, totals) -> takenDown[did]?.let { totals - it } ?: totals }
    }

    /** Totals by (member, sport) from the month rows when [window] covers whole months, else the day rows. */
    private fun JdbcTransaction.totalsRows(members: List<String>, sport: String?, window: DayWindow): Map<Pair<String, String>, Totals> =
        if (window.wholeMonths) {
            sum(AthleteMonthTotals.did, AthleteMonthTotals.sport, AthleteMonthTotals.month, members, sport, window) {
                Totals(
                    it[AthleteMonthTotals.distance],
                    it[AthleteMonthTotals.movingTime],
                    it[AthleteMonthTotals.elevationGain],
                    it[AthleteMonthTotals.count],
                )
            }
        } else {
            sum(AthleteDayTotals.did, AthleteDayTotals.sport, AthleteDayTotals.day, members, sport, window) {
                Totals(
                    it[AthleteDayTotals.distance],
                    it[AthleteDayTotals.movingTime],
                    it[AthleteDayTotals.elevationGain],
                    it[AthleteDayTotals.count],
                )
            }
        }

    @Suppress("LongParameterList") // One table's key columns, and what to read.
    private fun JdbcTransaction.sum(
        did: Column<String>,
        sport: Column<String>,
        day: Column<Long>,
        members: List<String>,
        only: String?,
        window: DayWindow,
        totals: (org.jetbrains.exposed.v1.core.ResultRow) -> Totals,
    ): Map<Pair<String, String>, Totals> =
        did.table
            .selectAll()
            .where {
                (did inList members) and eqIfGiven(sport, only) and inWindow(day, window.since, window.until)
            }
            .groupBy({ it[did] to it[sport] }, totals)
            .mapValues { (_, all) -> all.fold(Totals.ZERO, Totals::plus) }

    /**
     * The counted activities a `!takedown` label holds back, by (member, sport): the totals count them, since a label's effect can lapse
     * without any write, so they're taken out here instead.
     */
    private fun JdbcTransaction.takenDownRows(members: List<String>, sport: String?, window: DayWindow): Map<Pair<String, String>, Totals> =
        Activities.select(
                Activities.authorDid,
                Activities.statSport,
                Activities.distance,
                Activities.movingTime,
                Activities.elapsedTime,
                Activities.elevationGain,
            )
            .where {
                (Activities.authorDid inList members) and
                    countsInStats() and
                    labelled(Activities.uri, LabelValues.TAKEDOWN, Activities.cid) and
                    eqIfGiven(Activities.statSport, sport) and
                    inWindow(Activities.startedOn, window.since, window.until)
            }
            .groupBy({ it[Activities.authorDid] to checkNotNull(it[Activities.statSport]) { STAT_SPORT_REQUIRED } }) {
                Totals(
                    it[Activities.distance] ?: 0,
                    it[Activities.movingTime] ?: it[Activities.elapsedTime] ?: 0,
                    it[Activities.elevationGain] ?: 0,
                    1,
                )
            }
            .mapValues { (_, all) -> all.fold(Totals.ZERO, Totals::plus) }

    private fun JdbcTransaction.everCounted(members: List<String>): Boolean =
        members.isNotEmpty() &&
            !AthleteMonthTotals.select(AthleteMonthTotals.did).where { AthleteMonthTotals.did inList members }.limit(1).empty()

    /** [period]'s days, against the viewer's [today] when it is within a day of the AppView's date in UTC, else that date. */
    private fun windowOf(period: String, today: String? = null): DayWindow {
        val window = boardWindow(period, todayOf(today))
        val since = window.since?.let { LocalDate.parse(it).toEpochDay() }
        val until = window.until?.let { LocalDate.parse(it).toEpochDay() }
        return DayWindow(since, until)
    }

    /** The viewer's [today] when it is within a day of the AppView's date in UTC, else that date. */
    internal fun todayOf(today: String?): LocalDate {
        val utc = LocalDate.ofInstant(java.time.Instant.ofEpochMilli(clock.now().toEpochMilliseconds()), ZoneOffset.UTC)
        return today?.let { runCatching { LocalDate.parse(it) }.getOrNull() }?.takeIf { abs(it.toEpochDay() - utc.toEpochDay()) <= 1 }
            ?: utc
    }

    private companion object {
        fun periodOf(period: String?): String =
            (period ?: ClubStatsPeriod.THIS_WEEK).also { if (it !in ClubStatsPeriod.all) invalidRequest("Unknown period: $it") }

        fun requireSport(sport: String) {
            if (sport !in ClubStatSport.all) invalidRequest("Unknown club sport: $sport")
        }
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
