package io.github.solcott.activitytracker.app.goals

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ClubGoalMeasure
import io.github.solcott.activitytracker.lexicon.app.ClubGoalRecord
import io.github.solcott.activitytracker.lexicon.app.ClubGoalState
import io.github.solcott.activitytracker.lexicon.app.ClubGoalStatus
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.goalDate
import kotlin.math.roundToInt
import kotlinx.datetime.LocalDate

/** The words of a club's goals (goals/club-goals), shared by the Compose screens and the SwiftUI ones. */
@Suppress("TooManyFunctions") // One per line a club goal shows, on the club page, the goal page and the Goals page.
object ClubGoalTexts {
    private const val PERCENT = 100

    /** A club goal's sport, or "Every club sport" when it counts them all. */
    fun sport(record: ClubGoalRecord): AppText = sport(record.sport)

    /** [sport], a `ClubStatSport` value, or "Every club sport" for null. */
    fun sport(sport: String?): AppText = LabelText.sports(listOfNotNull(sport), AppText.named("club_goal_every_sport"))

    /** A total in the goal's measure: "3,920 km", "120 h", "96 activities". */
    fun value(record: ClubGoalRecord, value: Long, units: UnitSystem): AppText =
        if (record.measure == ClubGoalMeasure.COUNT) GoalTexts.sessions(listOfNotNull(record.sport), value.toInt())
        else GoalTexts.amount(record.measure, value, units)

    /** "3,920 of 10,000 km". */
    fun progress(goal: ClubGoalView, units: UnitSystem): AppText =
        AppText.named("goal_progress", number(goal, units), value(goal.record, goal.period.target.toLong(), units))

    private fun number(goal: ClubGoalView, units: UnitSystem): AppText {
        val value = goal.period.value.toLong()
        return if (goal.record.measure == ClubGoalMeasure.COUNT) AppText.whole(value)
        else GoalTexts.number(goal.record.measure, value, units)
    }

    /**
     * A club goal's line: in progress its total and pace ("3,920 km · 1 day ahead"), before its span when it starts, after it how it ended
     * ("Missed · 9,400 of 10,000 km").
     */
    fun line(goal: ClubGoalView, today: LocalDate, units: UnitSystem): AppText {
        val total = value(goal.record, goal.period.value.toLong(), units)
        return when (goal.status) {
            ClubGoalStatus.UPCOMING -> goalDate(goal.record.start)?.let { AppText.named("goal_starts", DateText.of(it)) } ?: total
            ClubGoalStatus.IN_PROGRESS -> GoalTexts.pace(goal.period, today)?.let { AppText.dotted(total, it) } ?: total
            else -> AppText.dotted(outcome(goal.status), progress(goal, units))
        }
    }

    /**
     * A club goal page's line under the total its card already shows ("3,920 of 10,000 km"), so the total isn't said twice: in progress its
     * pace ("1 day ahead"), before its span when it starts, after it how it ended ("Missed"); null in progress without a pace.
     */
    fun standing(goal: ClubGoalView, today: LocalDate): AppText? =
        when (goal.status) {
            ClubGoalStatus.UPCOMING -> goalDate(goal.record.start)?.let { AppText.named("goal_starts", DateText.of(it)) }
            ClubGoalStatus.IN_PROGRESS -> GoalTexts.pace(goal.period, today)
            else -> outcome(goal.status)
        }

    /** How a club goal ended: "Met", "Missed", or "Ended" when ended early. */
    fun outcome(status: String): AppText = AppText.Named("club_goal_status_$status", fallback = AppText.named("club_goal_status_ended"))

    /** The club page's row: its line and, for a member, how many joined ("3,920 km · 1 day ahead · 38 joined"). */
    fun row(goal: ClubGoalView, today: LocalDate, units: UnitSystem): AppText =
        goal.joined?.let { AppText.dotted(line(goal, today, units), joined(it)) } ?: line(goal, today, units)

    /** "38 joined". */
    fun joined(count: Int): AppText = AppText.count("club_goal_joined", count)

    /**
     * The word a club goal's board calls its people by, from the goal's `ClubStatSport` [sport]: riders for ride and e-bike, runners,
     * swimmers, hikers, paddlers, skiers for nordic and alpine, athletes for other, and members for every club sport (null or unknown).
     * Each word names its own complete strings, so a translation never assembles them from pieces.
     */
    private fun people(sport: String?): String =
        when (sport) {
            ClubStatSport.RIDE,
            ClubStatSport.E_BIKE -> "riders"
            ClubStatSport.RUN -> "runners"
            ClubStatSport.SWIM -> "swimmers"
            ClubStatSport.HIKE -> "hikers"
            ClubStatSport.PADDLE -> "paddlers"
            ClubStatSport.NORDIC,
            ClubStatSport.ALPINE -> "skiers"
            ClubStatSport.OTHER -> "athletes"
            else -> "members"
        }

    /** The label under how many counted, by the goal's [sport]: "Riders counted", "Runners counted", "Members counted". */
    fun counted(sport: String?): AppText = AppText.named("club_goal_counted_${people(sport)}")

    /** The board's title, by the goal's [sport]: "Top riders", "Top runners", "Top members". */
    fun topPeople(sport: String?): AppText = AppText.named("club_goal_top_${people(sport)}")

    /** The button showing the board's whole first page, by the goal's [sport]: "All riders", "All runners", "All members". */
    fun allPeople(sport: String?): AppText = AppText.named("club_goal_all_${people(sport)}")

    /** "You gave 214 km": the viewer's own share. */
    fun gave(goal: ClubGoalView, share: Int, units: UnitSystem): AppText =
        AppText.named("club_goal_you_gave", value(goal.record, share.toLong(), units))

    /** The label over the viewer's share among a page's figures. */
    val youGave: AppText = AppText.named("club_goal_you_gave_label")

    /** What an unlisted member sees in place of a share, with List me beside it. */
    val notListed: AppText = AppText.named("club_stats_not_listed")

    /** The club goal page's kicker: "Wasatch Riders · Ride · December"; UIs set it in capitals. */
    fun kicker(clubName: String, record: ClubGoalRecord): AppText =
        AppText.dotted(AppText.written(clubName), sport(record), GoalTexts.spanTitle(record.start, record.end))

    /** Under the goal's name on the Goals page's Club card: "Wasatch Riders · Ride". */
    fun clubLine(clubName: String, record: ClubGoalRecord): AppText = AppText.dotted(AppText.written(clubName), sport(record))

    /**
     * A joined goal's word for a club goal it can't show: "This club goal was removed", "You're no longer in this club"; null when shown.
     */
    fun state(state: String?): AppText? =
        when (state) {
            null,
            ClubGoalState.SHOWN -> null
            ClubGoalState.NOT_MEMBER -> AppText.named("club_goal_not_member")
            ClubGoalState.HIDDEN -> AppText.named("club_goal_hidden")
            else -> AppText.named("club_goal_removed")
        }

    /** The New club goal form's who-sees line, following the club's visibility. */
    fun whoSees(public: Boolean): AppText = AppText.named(if (public) "club_goal_who_public" else "club_goal_who_members")

    /** The page's footer: which activities count. */
    val counts: AppText = AppText.named("club_goal_counts")

    /** What a non-member of a Public club reads under the goal: "Join the club to take part." */
    val joinClub: AppText = AppText.named("club_goal_join_club")

    /** The empty Goals page's section of the athlete's clubs' goals, and its line. */
    val fromYourClubs: AppText = AppText.named("club_goal_from_your_clubs")
    val fromYourClubsLine: AppText = AppText.named("club_goal_from_your_clubs_line")

    /** "Wasatch Riders · 39% there", on the empty Goals page; at most 100%, as its bar. */
    fun there(clubName: String, goal: ClubGoalView): AppText {
        val percent = (GoalTexts.share(goal.period) * PERCENT).roundToInt()
        return AppText.dotted(AppText.written(clubName), AppText.named("club_goal_there", AppText.whole(percent)))
    }

    /** What a screen reader says for a club goal's chart: "10,000 km in December: 3,920 km, 1 day ahead". */
    fun chart(goal: ClubGoalView, today: LocalDate, units: UnitSystem): AppText {
        val head =
            AppText.named("goal_chart_pace", AppText.written(goal.record.name), value(goal.record, goal.period.value.toLong(), units))
        val pace = if (goal.status == ClubGoalStatus.IN_PROGRESS) GoalTexts.pace(goal.period, today) else null
        return pace?.let { AppText.named("goal_chart_pace_standing", head, it) } ?: head
    }
}
