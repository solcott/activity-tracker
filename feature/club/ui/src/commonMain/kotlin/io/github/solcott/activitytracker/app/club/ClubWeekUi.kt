package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.ClubEventCardBody
import io.github.solcott.activitytracker.app.ui.ClubIdentityRow
import io.github.solcott.activitytracker.app.ui.GoalBar
import io.github.solcott.activitytracker.app.ui.GoalKicker
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.WeekStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppAddRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppHighlight
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import kotlinx.datetime.LocalDate

// The member's top of the club page (design D2, D3): the identity row and the This week card.

/** A member's club as one identity row with the Member menu at its end (design D2), with what every header has around it. */
internal fun LazyListScope.memberIdentity(state: ClubState, retry: () -> Unit, leave: () -> Unit) =
    identityItems(state, retry, leave, showsAction = false) {
        val basic = state.view?.basic ?: return@identityItems
        ClubIdentityRow(
            basic,
            line = ClubPageTexts.compactLine(state)?.string(),
            spoken = ClubPageTexts.identitySpoken(state)?.string(),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            domain = state.compactDomain,
            steward = state.stewardBadge?.string(),
        ) {
            MemberMenu(state, !state.acting, leave)
        }
    }

/** The This week card, when it shows: on every view but About, and in a [wide] window's side pane on every view. */
internal fun LazyListScope.week(state: ClubState, wide: Boolean) {
    if (!state.showsWeek(wide)) return
    item(key = "week") { WeekCard(state) }
}

/**
 * This week at the club (design D3): under its heading, one card holding the next ride as the Events view's card body (opening the event),
 * then the week strip with its ringed event days and the week line of this week's totals, each only when it has something to show.
 */
@Suppress("CyclomaticComplexMethod") // The totals line, each goal row and the set-a-goal offer, each shown only when it has something.
@Composable
private fun WeekCard(state: ClubState) {
    val week = state.week ?: return
    val line = ClubPageTexts.weekLine(week.total, week.sport, LocalUnitSystem.current)?.string()
    ClubSection(ClubPageTexts.weekHeading.string()) {
        AppCard(Modifier.fillMaxWidth()) {
            Column {
                week.next?.let { next ->
                    ClubEventCardBody(
                        next,
                        Modifier.fillMaxWidth().highlight().clickable {
                            state.eventSink(ClubEvent.OpenEvent(next.uri.value))
                        },
                    )
                }
                if (week.next != null && (week.showsStrip || line != null)) AppStripDivider(Modifier.padding(horizontal = 16.dp))
                if (week.showsStrip || line != null) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (week.showsStrip) {
                            WeekStrip(
                                state.weekDays,
                                spoken = ClubPageTexts.weekSpoken(week).string(),
                                onDay = { day -> state.weekDayEvent(day.date)?.let(state.eventSink) },
                            )
                        }
                        line?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                val above = week.next != null || week.showsStrip || line != null
                // The card's side padding, which its rows fill to the card's edges (DESIGN.md "Card rows").
                Column(Modifier.padding(horizontal = AppHighlight.CardHorizontal)) {
                    week.goals.forEachIndexed { index, goal ->
                        if (above || index > 0) AppStripDivider()
                        GoalRow(state, goal, week.today)
                    }
                    if (week.offersSetGoal) {
                        if (above) AppStripDivider()
                        // The card's list of goals ends with its add row (DESIGN.md "Create actions"), as a card the athlete grows does.
                        AppAddRow(ClubPageTexts.setGoal.string(), onClick = { state.eventSink(ClubEvent.NewGoal) })
                    }
                }
            }
        }
    }
}

/**
 * A club goal in progress (goals/club-goals): its name, "3,920 km · 1 day ahead · 38 joined", its bar with even pace marked, and Join or
 * Joined; the row opens the goal's page.
 */
@Composable
private fun GoalRow(state: ClubState, goal: ClubGoalView, today: LocalDate) {
    val joined = state.isJoined(goal)
    Row(
        // A row spanning the card: its highlight fills it to the edges (DESIGN.md "Card rows").
        Modifier.fillMaxWidth()
            .highlight(placement = HighlightPlacement.Fill)
            .clickable { state.eventSink(ClubEvent.OpenGoal(goal.uri.value)) }
            .highlightInset(placement = HighlightPlacement.Fill),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(goal.record.name, style = MaterialTheme.typography.titleSmall)
            Text(
                ClubPageTexts.goalRow(goal, today, LocalUnitSystem.current).string(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GoalBar(ClubPageTexts.goalShare(goal), ClubPageTexts.goalPaceShare(goal, today))
        }
        AppSecondaryButton({ state.eventSink(ClubEvent.JoinGoal(goal.uri.value)) }, enabled = !joined) {
            Text(ClubPageTexts.joinLabel(joined).string())
        }
    }
}

/**
 * A Public club's goals in progress for a non-member (goals/club-goals), under the main action: a card each with its span's kicker, its
 * name, total and pace, its bar, and where the total comes from; no Join, riders or joined count.
 */
internal fun LazyListScope.visitorGoals(state: ClubState) {
    if (state.visitorGoals.isEmpty()) return
    items(state.visitorGoals, key = { "visitor-goal-${it.uri.value}" }) { goal ->
        val today = state.today ?: return@items
        AppCard(
            onClick = { state.eventSink(ClubEvent.OpenGoal(goal.uri.value)) },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GoalKicker(ClubPageTexts.visitorKicker(goal))
                Text(goal.record.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    ClubPageTexts.visitorLine(goal, today, LocalUnitSystem.current).string(),
                    style = MaterialTheme.typography.bodyMedium,
                )
                GoalBar(ClubPageTexts.goalShare(goal), ClubPageTexts.goalPaceShare(goal, today))
                Text(
                    ClubPageTexts.visitorFrom(goal).string(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
