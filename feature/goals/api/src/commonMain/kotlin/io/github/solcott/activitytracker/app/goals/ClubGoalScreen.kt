package io.github.solcott.activitytracker.app.goals

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.boards.RankBoardTexts
import io.github.solcott.activitytracker.app.chart.LineChart
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ClubGoalStatus
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.ClubLeaderEntry
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.figureOf
import io.github.solcott.activitytracker.lexicon.app.isOpen
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate

/** A club goal's page (goals/club-goals); [uri] is the `club.goal`'s AT-URI. */
@CircuitSerializable(SessionScope::class) data class ClubGoalScreen(val uri: String) : Screen

/** A club goal as its page shows it: the goal, and for a member its first page of riders and their own place. */
@Immutable
data class ClubGoalContent(
    val goal: ClubGoalView,
    val riders: ImmutableList<ClubLeaderEntry> = persistentListOf(),
    /** The viewer's own entry, served with every page while they're listed. */
    val own: ClubLeaderEntry? = null,
)

/** What the page's menu offers: Leave goal to a member who joined; Change, End and Delete to owners and admins. */
enum class ClubGoalAction {
    Leave,
    Change,
    End,
    Delete,
}

/**
 * An item of the page's menu: its [label], what it does, whether it's [destructive] (Leave goal and Delete) and the [event] it sends, so
 * both UIs only loop over [ClubGoalState.menu]. Delete's event asks first.
 */
@Immutable
class ClubGoalMenuItem(val action: ClubGoalAction) {
    val label: AppText
        get() = AppText.named("club_goal_action_${action.name.lowercase()}")

    val destructive: Boolean
        get() = action == ClubGoalAction.Leave || action == ClubGoalAction.Delete

    val event: ClubGoalEvent
        get() =
            when (action) {
                ClubGoalAction.Leave -> ClubGoalEvent.Leave
                ClubGoalAction.Change -> ClubGoalEvent.Change
                ClubGoalAction.End -> ClubGoalEvent.End
                ClubGoalAction.Delete -> ClubGoalEvent.Delete
            }
}

@Immutable
@Suppress("TooManyFunctions") // The page's text choices, which both UIs ask.
data class ClubGoalState(
    val content: ContentState<ClubGoalContent?>,
    val units: UnitSystem,
    val today: LocalDate,
    /** A join, leave, end or delete under way. */
    val saving: Boolean = false,
    /** Every rider of the first page shown, not only the first three. */
    val allRiders: Boolean = false,
    /** Delete asked, waiting for the athlete's answer. */
    val confirmingDelete: Boolean = false,
    /** Whether the viewer left every club's stats, which List me doesn't change (Settings does). */
    val statsHiddenEverywhere: Boolean = false,
    val error: UiError? = null,
    val eventSink: (ClubGoalEvent) -> Unit = {},
) : CircuitUiState {
    private val ClubGoalContent.clubName: String
        get() = goal.club.displayName

    /** "LONE PEAK RIDERS · RIDE · DECEMBER": the club, sport and span over the name. */
    fun kicker(page: ClubGoalContent): AppText = ClubGoalTexts.kicker(page.clubName, page.goal.record)

    fun name(page: ClubGoalContent): String = page.goal.record.name

    /** The total against the target, "3,920 of 10,000 km". */
    fun progress(page: ClubGoalContent): AppText = ClubGoalTexts.progress(page.goal, units)

    /** How it stands, under [progress] and without repeating it: "1 day ahead", "Met", "Starts Dec 1". */
    fun line(page: ClubGoalContent): AppText? = ClubGoalTexts.standing(page.goal, today)

    fun chart(page: ClubGoalContent): LineChart? = GoalCharts.clubPace(page.goal, today, units)

    /** A member is served their own state on the goal; a non-member sees only the kicker, name, card and footer. */
    fun isMember(page: ClubGoalContent): Boolean = page.goal.viewer != null

    /** You gave, while the member joined and their share is served. */
    fun gave(page: ClubGoalContent): AppText? = page.goal.viewer?.share?.let { ClubGoalTexts.value(page.goal.record, it.toLong(), units) }

    /** Join, in You gave's place, for a member who hasn't joined while the goal isn't over. */
    fun offersJoin(page: ClubGoalContent): Boolean =
        page.goal.viewer?.let { it.joinedGoal == null } == true && ClubGoalStatus.isOpen(page.goal.status)

    /** The member isn't listed in the club's stats, so no share counts. */
    fun notListed(page: ClubGoalContent): Boolean = page.goal.viewer?.listed == false

    /** Whether List me goes beside [notListed]'s note: not while the viewer left every club's stats, as on the club page. */
    fun canListMe(page: ClubGoalContent): Boolean = notListed(page) && !statsHiddenEverywhere

    fun contributors(page: ClubGoalContent): AppText = AppText.whole((page.goal.contributors ?: 0).toLong())

    fun joined(page: ClubGoalContent): AppText = AppText.whole((page.goal.joined ?: 0).toLong())

    /** The label under [contributors], naming the people by the goal's sport: "Riders counted", "Runners counted". */
    fun countedLabel(page: ClubGoalContent): AppText = ClubGoalTexts.counted(page.goal.record.sport)

    /** The board's title, by the goal's sport: "Top riders", "Top runners", "Top members". */
    fun topTitle(page: ClubGoalContent): AppText = ClubGoalTexts.topPeople(page.goal.record.sport)

    /** [offersAllRiders]' button, by the goal's sport: "All riders", "All runners", "All members". */
    fun allLabel(page: ClubGoalContent): AppText = ClubGoalTexts.allPeople(page.goal.record.sport)

    /** The people the board ([topTitle]) lists: the first three, or the whole first page once [allLabel] is chosen. */
    fun riders(page: ClubGoalContent): ImmutableList<ClubLeaderEntry> =
        if (allRiders) page.riders else page.riders.take(TOP_RIDERS).toImmutableList()

    /** The viewer's own row under the top riders, while it isn't among them. */
    fun ownRow(page: ClubGoalContent): ClubLeaderEntry? = page.own?.takeIf { own -> riders(page).none { it.actor.did == own.actor.did } }

    fun isOwn(page: ClubGoalContent, entry: ClubLeaderEntry): Boolean = page.own?.actor?.did == entry.actor.did

    /** [allLabel]'s button, while the first page holds more than three. */
    fun offersAllRiders(page: ClubGoalContent): Boolean = !allRiders && page.riders.size > TOP_RIDERS

    fun riderValue(page: ClubGoalContent, entry: ClubLeaderEntry): AppText =
        ClubGoalTexts.value(page.goal.record, entry.figureOf(page.goal.record.measure), units)

    /** Under a rider's name: how many of their activities counted, "12 activities". */
    fun riderDetail(entry: ClubLeaderEntry): AppText = AppText.count("club_goal_rider_activities", entry.count)

    /** Whether a rider's rank is drawn in the accent colour: the first three. */
    fun isPodium(entry: ClubLeaderEntry): Boolean = RankBoardTexts.isPodium(entry.rank)

    /** A rider's rank: a label, so never grouped, as every board writes it. */
    fun rank(entry: ClubLeaderEntry): AppText = RankBoardTexts.rank(entry.rank)

    /** The footer's first line: which activities count. */
    val counts: AppText
        get() = ClubGoalTexts.counts

    /** The footer's second line: who sees the goal, by the club's visibility. */
    fun whoSees(page: ClubGoalContent): AppText = ClubGoalTexts.whoSees(public = page.goal.club.visibility == ClubVisibility.PUBLIC)

    /** The footer's last line for a non-member, who is shown no Join: "Join the club to take part." */
    fun joinClub(page: ClubGoalContent): AppText? = ClubGoalTexts.joinClub.takeUnless { isMember(page) }

    /** The menu, in order: Leave goal to a member who joined, then Change (before the goal ends), End and Delete to owners and admins. */
    fun actions(page: ClubGoalContent): ImmutableList<ClubGoalAction> {
        val viewer = page.goal.viewer ?: return persistentListOf()
        val manages = viewer.canManage == true
        val open = ClubGoalStatus.isOpen(page.goal.status)
        return listOfNotNull(
                ClubGoalAction.Leave.takeIf { viewer.joinedGoal != null },
                ClubGoalAction.Change.takeIf { manages && open },
                ClubGoalAction.End.takeIf { manages && open },
                ClubGoalAction.Delete.takeIf { manages },
            )
            .toImmutableList()
    }

    /** The menu's items, in [actions]' order, each with its label, whether it's destructive and its event. */
    fun menu(page: ClubGoalContent): ImmutableList<ClubGoalMenuItem> = actions(page).map(::ClubGoalMenuItem).toImmutableList()

    /** Whether the menu offers [action]: asked per action, since a list of enums can't reach Swift. */
    fun offers(page: ClubGoalContent, action: ClubGoalAction): Boolean = action in actions(page)

    fun actionLabel(action: ClubGoalAction): AppText = ClubGoalMenuItem(action).label

    companion object {
        const val TOP_RIDERS: Int = 3
    }
}

sealed interface ClubGoalEvent {
    data object Back : ClubGoalEvent

    data object Retry : ClubGoalEvent

    data object Join : ClubGoalEvent

    data object Leave : ClubGoalEvent

    data object Change : ClubGoalEvent

    data object End : ClubGoalEvent

    /** Delete chosen: asks first. */
    data object Delete : ClubGoalEvent

    data class ConfirmDelete(val confirmed: Boolean) : ClubGoalEvent

    data object ListMe : ClubGoalEvent

    data object AllRiders : ClubGoalEvent

    data class OpenRider(val did: String) : ClubGoalEvent

    data object DismissError : ClubGoalEvent
}
