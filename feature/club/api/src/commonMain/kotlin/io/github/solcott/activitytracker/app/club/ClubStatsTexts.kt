package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.boards.BoardChoice
import io.github.solcott.activitytracker.app.boards.RankBoardTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatDecimal
import io.github.solcott.activitytracker.lexicon.app.ClubLeaderEntry
import io.github.solcott.activitytracker.lexicon.app.ClubRankBy
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.ClubStatsPeriod
import io.github.solcott.activitytracker.lexicon.app.ClubStatsTotal
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** One figure of a club's totals card: [value] over [label] (`AppStat`, `StatBlock`). */
@Immutable data class ClubFigure(val value: AppText, val label: AppText)

/** What a club's Stats view says (clubs/club-stats, design D9), for the shared and the native UI. */
@Suppress("TooManyFunctions") // One per line of the view, so both UIs ask the same.
object ClubStatsTexts {
    /** A club sport's name, from `ClubStatSport`; an unknown one reads as Other. */
    fun sport(sport: String): AppText = AppText.named("club_stat_sport_${sport.takeIf { it in ClubStatSport.all } ?: ClubStatSport.OTHER}")

    /** A `ClubRankBy` value's name, as the Rank by chip and a figure's label say it. */
    fun rankBy(rankBy: String): AppText = AppText.named("club_rank_$rankBy")

    /** The sports chip: the club sports with activity in the period (or the one shown, with none), [chosen] marked. */
    fun sportChoice(sports: List<String>, chosen: String): BoardChoice =
        BoardChoice.of(sports.ifEmpty { listOf(chosen) }.let { if (chosen in it) it else listOf(chosen) + it }, chosen) { sport(it) }

    /** The period chip: every `ClubStatsPeriod`, [chosen] marked. */
    fun periodChoice(chosen: String): BoardChoice = BoardChoice.of(ClubStatsPeriod.all, chosen) { RankBoardTexts.periodLabel(it) }

    /** The Rank by chip: what a board of [sport] may rank by, [chosen] marked. */
    fun rankByChoice(sport: String, chosen: String): BoardChoice = BoardChoice.of(ClubStatSport.rankings(sport), chosen) { rankBy(it) }

    /** The totals card's title line: the period and its days, "This week · Dec 7 – 13", or the period alone for all time. */
    fun span(period: String, today: LocalDate): AppText {
        val label = RankBoardTexts.periodLabel(period)
        val range = rangeOf(period, today) ?: return label
        return AppText.named("club_stats_span", label, range)
    }

    /** [span] on the day [epochSeconds] falls on in [zone] (an IANA id), for the native view, which reads its clock as both. */
    fun spanAt(period: String, epochSeconds: Long, zone: String): AppText =
        span(period, Instant.fromEpochSeconds(epochSeconds).toLocalDateTime(TimeZone.of(zone)).date)

    private fun rangeOf(period: String, today: LocalDate): AppText? {
        val monday = today.minus(DatePeriod(days = today.dayOfWeek.ordinal - DayOfWeek.MONDAY.ordinal))
        return when (period) {
            ClubStatsPeriod.THIS_WEEK -> days(monday, monday.plus(DatePeriod(days = 6)))
            ClubStatsPeriod.LAST_WEEK -> monday.minus(DatePeriod(days = 7)).let { days(it, it.plus(DatePeriod(days = 6))) }
            ClubStatsPeriod.THIS_MONTH -> DateText.monthYear(today.year, today.month.ordinal + 1)
            ClubStatsPeriod.THIS_YEAR -> AppText.written(today.year.toString())
            else -> null
        }
    }

    private fun days(from: LocalDate, to: LocalDate): AppText =
        AppText.named(
            "club_stats_range",
            DateText.monthDay(from.month.ordinal + 1, from.day),
            DateText.monthDay(to.month.ordinal + 1, to.day),
        )

    /** Hours to one decimal, "12.5 h": a week's or a year's moving time reads as hours, not a clock. */
    fun hours(seconds: Long): AppText =
        AppText.named("club_stats_hours", AppText.written(formatDecimal(seconds / SECONDS_PER_HOUR, 1, trimZeros = true)))

    /** The totals card's figures for [sport]: Distance, Time and Elevation, or Time and Activities for Other. */
    fun figures(total: ClubStatsTotal, sport: String, units: UnitSystem): ImmutableList<ClubFigure> =
        figureKinds(sport)
            .map {
                ClubFigure(
                    figure(it, total.distance, total.movingTime, total.elevationGain, total.count, units, TOTAL_DECIMALS),
                    rankBy(it),
                )
            }
            .toImmutableList()

    /** The line under the figures: "48 activities · 17 members". */
    fun summary(total: ClubStatsTotal): AppText =
        AppText.named(
            "club_stats_summary",
            AppText.count("club_stats_activities", total.count),
            AppText.count("club_stats_members", total.members),
        )

    /** What the totals card holds for a sport: three figures, or Other's two. */
    private fun figureKinds(sport: String): List<String> =
        if (ClubStatSport.hasDistance(sport)) listOf(ClubRankBy.DISTANCE, ClubRankBy.MOVING_TIME, ClubRankBy.ELEVATION_GAIN)
        else listOf(ClubRankBy.MOVING_TIME, ClubRankBy.COUNT)

    @Suppress("LongParameterList") // The four figures of a total or an entry, and how finely a distance reads.
    private fun figure(
        kind: String,
        distance: Long,
        movingTime: Long,
        elevation: Long,
        count: Int,
        units: UnitSystem,
        decimals: Int = ENTRY_DECIMALS,
    ): AppText =
        when (kind) {
            ClubRankBy.MOVING_TIME -> hours(movingTime)
            ClubRankBy.ELEVATION_GAIN -> StatText.elevation(elevation.toDouble(), units)
            ClubRankBy.COUNT -> AppText.count("club_stats_activities", count)
            else -> StatText.distance(distance.toDouble(), units, decimals)
        }

    /** A board row's trailing figure: the one it's ranked by. */
    fun entryValue(entry: ClubLeaderEntry, rankBy: String, units: UnitSystem): AppText =
        if (rankBy == ClubRankBy.COUNT) AppText.whole(entry.count)
        else figure(rankBy, entry.distance, entry.movingTime, entry.elevationGain, entry.count, units)

    /** A board row's detail line: the sport's other figures, "4:12 h · 380 m". */
    fun entryDetail(entry: ClubLeaderEntry, sport: String, rankBy: String, units: UnitSystem): AppText {
        val others = (figureKinds(sport) + ClubRankBy.COUNT).distinct().filter { it != rankBy }.take(2)
        val texts = others.map { figure(it, entry.distance, entry.movingTime, entry.elevationGain, entry.count, units) }
        return texts.reduce { a, b -> AppText.named("club_stats_summary", a, b) }
    }

    /** A board row's rank. */
    fun rank(entry: ClubLeaderEntry): AppText = RankBoardTexts.rank(entry.rank)

    /** Whether a rank takes the podium accent: the first three (design D9). */
    fun isPodium(entry: ClubLeaderEntry): Boolean = entry.rank <= PODIUM

    val leaderboard: AppText = AppText.named("club_stats_leaderboard")

    /** What the board says with nobody on it in [period]. */
    fun empty(period: String): AppText =
        AppText.named("club_stats_empty_${period.takeIf { it in ClubStatsPeriod.all } ?: ClubStatsPeriod.ALL_TIME}")

    /** What the view says for a club that has never had an activity count. */
    val never: AppText = AppText.named("club_stats_never")

    /** The note under the board: what counts, and for a member that Only me never does. */
    fun footer(member: Boolean): AppText = AppText.named(if (member) "club_stats_footer_member" else "club_stats_footer")

    /** The own place of a member who left this club's stats. */
    val notListed: AppText = AppText.named("club_stats_not_listed")

    /** The text button beside [notListed]. */
    val listMe: AppText = AppText.named("club_stats_list_me")

    /** The Member menu's check item for this club's stats. */
    val listMeHere: AppText = AppText.named("club_list_me_here")

    private const val SECONDS_PER_HOUR = 3600.0
    private const val PODIUM = 3

    /** A total reads in whole kilometres or miles, so five digits fit a third of the card; a member's row to one place. */
    private const val TOTAL_DECIMALS = 0
    private const val ENTRY_DECIMALS = 1

    /** No figures, for a state with no stats loaded. */
    val noFigures: ImmutableList<ClubFigure> = persistentListOf()
}
