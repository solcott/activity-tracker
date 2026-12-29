@file:Suppress("TooManyFunctions") // The page and each of its sections.

package io.github.solcott.activitytracker.app.goals

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ClubAvatar
import io.github.solcott.activitytracker.app.ui.GoalBar
import io.github.solcott.activitytracker.app.ui.GoalKicker
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.NotListedRow
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.WeekStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppChartPanel
import io.github.solcott.activitytracker.app.ui.adaptive.AppDestructiveButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppMoreMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppRowGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTileDefaults
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.flushEnd
import io.github.solcott.activitytracker.app.ui.chart.PaceChart
import io.github.solcott.activitytracker.app.ui.chart.PeriodBars
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.club_goal_delete
import io.github.solcott.activitytracker.composeApp.resources.club_goal_from_your_clubs
import io.github.solcott.activitytracker.composeApp.resources.club_goal_from_your_clubs_line
import io.github.solcott.activitytracker.composeApp.resources.club_goal_join
import io.github.solcott.activitytracker.composeApp.resources.goal_more
import io.github.solcott.activitytracker.composeApp.resources.goal_new
import io.github.solcott.activitytracker.composeApp.resources.goal_paused_strip
import io.github.solcott.activitytracker.composeApp.resources.goal_pauses_title
import io.github.solcott.activitytracker.composeApp.resources.goal_undo
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.GoalView
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * An athlete's Goals page (goals/goals-page): This week (what's left, the week strip, a row per weekly goal and the last 8 weeks), then a
 * group per kind of longer goal with its chart or date block, then the Paused strip. One readable column at any width. With no goals, Set
 * your first goal and a strip per kind. New goal and Pause goals are the athlete's own.
 */
@CircuitInject(GoalsScreen::class, SessionScope::class)
@Composable
fun GoalsUi(state: GoalsState, modifier: Modifier = Modifier) {
    val send = state.eventSink
    ListScreen(
        title = state.title.string(),
        onBack = { send(GoalsEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadGoals,
        onRetry = { send(GoalsEvent.Retry) },
        modifier = modifier,
        verticalPadding = 12.dp,
        actions = { Actions(state) },
    ) { page ->
        item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadGoals, { send(GoalsEvent.Retry) }) }
        errorItem(state.error, key = "action-error")
        if (page.isEmpty) {
            item(key = "empty") { GoalsEmpty(state, page) }
        } else {
            pageItems(state, page)
        }
    }
}

@Composable
private fun Actions(state: GoalsState) {
    val send = state.eventSink
    if (state.offersNew) AppIconButton(AppIcon.Add, stringResource(Res.string.goal_new), { send(GoalsEvent.New()) })
    val page = state.content.data
    if (page != null && state.offersPauseSeveral(page)) {
        AppMoreMenu(
            stringResource(Res.string.goal_more),
            persistentListOf(AppMenuItem(stringResource(Res.string.goal_pauses_title)) { send(GoalsEvent.PauseSeveral) }),
        )
    }
}

private fun LazyListScope.pageItems(state: GoalsState, page: GoalsPage) {
    page.week?.let { week -> item(key = "week") { WeekGroup(state, page, week) } }
    page.cards.forEach { card ->
        item(key = "card-${card.kind}") {
            AppRowGroup(card.goals, title = state.cardTitle(card).string(), inset = 0.dp) { _, goal ->
                when (card.kind) {
                    GoalCardKind.Events -> EventRow(state, goal)
                    GoalCardKind.Marks -> MarkRow(state, goal)
                    GoalCardKind.Club -> ClubGoalRow(state, goal)
                    else -> LongerGoalRow(state, page, goal)
                }
            }
        }
    }
    if (page.paused.isNotEmpty()) item(key = "paused") { PausedStrip(state, page) }
}

/** This week: the kicker, the sentence, the week strip, a row per weekly goal and the last 8 weeks. */
@Composable
private fun WeekGroup(state: GoalsState, page: GoalsPage, week: GoalWeek) {
    AppGroup(top = 0.dp, inset = 0.dp, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            GoalKicker(state.weekKicker(week))
            Text(state.weekSentence(week).string(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
        if (state.showsWeekStrip) WeekStrip(state.weekDays(week), state.weekStripSpoken(week).string(), onDay = {})
        Column { AppStripRows(week.goals) { _, goal -> WeekGoalRow(state, goal) } }
        state.recentBars(page)?.let { bars ->
            // The last 8 weeks on the tile tone, set apart from this week's rows above.
            Column(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(AppTileDefaults.color).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    bars.description.string(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PeriodBars(bars, height = 56.dp, labelled = false)
            }
        }
    }
}

/** A weekly goal: its name and figure (with a check once met) over its bar; skipped, it's dimmed with Skipped this week and Undo. */
@Composable
private fun WeekGoalRow(state: GoalsState, goal: GoalView) {
    val send = state.eventSink
    val skipped = state.isSetAside(goal)
    val spoken = state.spoken(goal).string()
    // A weekly goal shows only here, so its row is the way to its page.
    GoalRow(onClick = { send(GoalsEvent.Open(goal.uri.value)) }, placement = HighlightPlacement.Row) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = spoken },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        state.name(goal).string(),
                        Modifier.weight(1f).alpha(if (skipped) DIMMED else 1f),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    val badge = state.setAsideBadge(goal)
                    if (badge != null) {
                        Text(
                            badge.string(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        state.progress(goal)?.let {
                            Text(it.string(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                        if (state.isMet(goal)) PlatformIcon(AppIcon.Check, contentDescription = null, Modifier.size(18.dp))
                    }
                }
                if (state.offersUndoSkip(goal)) {
                    AppTextButton(onClick = { send(GoalsEvent.Skip(goal.uri.value, undo = true)) }, Modifier.flushEnd()) {
                        Text(stringResource(Res.string.goal_undo))
                    }
                }
            }
            GoalBar(state.share(goal), state.paceShare(goal).takeUnless { skipped }, dimmed = skipped)
            MarkedBy(state, goal)
        }
    }
}

/** A met goal's mark, to its athlete: "Saturday's run said so" and where it shows, opening the activity. */
@Composable
private fun MarkedBy(state: GoalsState, goal: GoalView) {
    val saidSo = state.saidSo(goal) ?: return
    val uri = state.markedBy(goal)?.uri?.value ?: return
    GoalRow(
        onClick = { state.eventSink(GoalsEvent.OpenActivity(uri)) },
        Modifier.testTag(GoalTags.MARKED_BY),
        placement = HighlightPlacement.Bleed,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PlatformIcon(AppIcon.GoalMet, null, size = 16.dp, tint = MaterialTheme.colorScheme.onSurface)
                Text(saidSo.string(), style = MaterialTheme.typography.labelLarge)
            }
            state.markLine(goal)?.let {
                Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** A longer goal: name, its line ("248 km · 3 days ahead"), and its chart once its running total loads, else its bar. */
@Composable
private fun LongerGoalRow(state: GoalsState, page: GoalsPage, goal: GoalView) {
    val dimmed = goal.isPaused
    GoalRow(onClick = { state.eventSink(GoalsEvent.Open(goal.uri.value)) }) {
        Column(Modifier.alpha(if (dimmed) DIMMED else 1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(state.name(goal).string(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                if (state.isOwn) GoalAudience(goal.visibility)
            }
            state.line(goal)?.let {
                Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val chart = state.paceChart(page, goal)
            when {
                chart != null -> AppChartPanel { PaceChart(chart, height = PACE_HEIGHT) }
                // A chart still loading keeps its panel's height, so the page doesn't jump when it arrives.
                state.chartsTotal(page, goal) ->
                    Box(Modifier.fillMaxWidth().height(PACE_PANEL_HEIGHT), contentAlignment = Alignment.BottomStart) {
                        GoalBar(state.share(goal), state.paceShare(goal), dimmed = dimmed)
                    }
                goal.current != null -> GoalBar(state.share(goal), state.paceShare(goal), dimmed = dimmed)
            }
        }
    }
}

/** An event: its date block, name and line ("Under 3:30 · 21 weeks to go"). */
@Composable
private fun EventRow(state: GoalsState, goal: GoalView) {
    GoalRow(onClick = { state.eventSink(GoalsEvent.Open(goal.uri.value)) }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GoalDateBlock(state.eventMonth(goal), state.eventDay(goal))
            GoalNameAndLine(state, goal)
            if (state.isOwn) GoalAudience(goal.visibility)
        }
    }
}

/** A mark: its name and line ("Best 4:05 · 5 s to go · by Jan 31"), and its best at the trailing end, with a check once met. */
@Composable
private fun MarkRow(state: GoalsState, goal: GoalView) {
    GoalRow(onClick = { state.eventSink(GoalsEvent.Open(goal.uri.value)) }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoalNameAndLine(state, goal)
            Text(state.markFigure(goal).string(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            if (state.isMet(goal)) PlatformIcon(AppIcon.Check, contentDescription = null, Modifier.size(18.dp))
            if (state.isOwn) GoalAudience(goal.visibility)
        }
    }
}

/**
 * A joined club goal (goals/club-goals), drawn as a Distance & time goal is: the club's avatar, the name, the club and sport under it, the
 * club's total against pace and its chart, and the athlete's share or the not-listed line with List me. A goal whose club goal is gone says
 * why, with Delete.
 */
@Composable
private fun ClubGoalRow(state: GoalsState, goal: GoalView) {
    val clubGoal = goal.clubGoal
    // A goal whose club goal is gone has no page to open: its row isn't a control, so only Delete answers a tap.
    GoalRow(onClick = { clubGoal?.let { state.eventSink(GoalsEvent.OpenClubGoal(it.uri.value)) } }, enabled = clubGoal != null) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                clubGoal?.let { ClubAvatar(it.club, size = 36.dp) }
                Column(Modifier.weight(1f)) {
                    Text(state.name(goal).string(), style = MaterialTheme.typography.bodyLarge)
                    state.clubLine(goal)?.let {
                        Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (state.offersDeleteGone(goal)) {
                    AppDestructiveButton(onClick = { state.eventSink(GoalsEvent.DeleteGone(goal.uri.value)) }) {
                        Text(stringResource(Res.string.club_goal_delete))
                    }
                }
            }
            state.clubTotal(goal)?.let { Text(it.string(), style = MaterialTheme.typography.bodyMedium) }
            state.clubChart(goal)?.let { AppChartPanel { PaceChart(it, height = PACE_HEIGHT) } }
            state.clubGave(goal)?.let {
                Text(it.string(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
            if (state.isNotListed(goal)) {
                NotListedRow(
                    ClubGoalTexts.notListed.string(),
                    onListMe = { state.eventSink(GoalsEvent.ListMe(goal.uri.value)) }.takeIf { state.canListMe(goal) },
                )
            }
        }
    }
}

/** Goals paused until resumed, folded: the strip names them and opens to a row each. */
@Composable
private fun PausedStrip(state: GoalsState, page: GoalsPage) {
    var open by rememberSaveable { mutableStateOf(false) }
    AppGroup(inset = 0.dp) {
        AppSummaryStrip(
            stringResource(Res.string.goal_paused_strip),
            state.pausedLine(page)?.string(),
            isOpen = open,
            onToggle = { open = !open },
        ) {
            page.paused.forEach { goal ->
                GoalRow(onClick = { state.eventSink(GoalsEvent.Open(goal.uri.value)) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(state.name(goal).string(), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            GoalTexts.paused(goal.pausedUntil).string(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Set your first goal: the line that goals count as activities come in and stay Only me, then a strip per kind with its example; on someone
 * else's page, only that there are no goals to show.
 */
@Composable
private fun GoalsEmpty(state: GoalsState, page: GoalsPage) {
    Column(Modifier.fillMaxWidth().padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(state.emptyTitle.string(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(
                state.emptyLine.string(),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.offersKinds) {
            AppRowGroup(goalKinds, top = 0.dp, inset = 0.dp) { _, kind ->
                GoalRow(onClick = { state.eventSink(GoalsEvent.New(kind)) }, enabled = state.offersNew) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(state.kindName(kind).string(), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            state.kindExample(kind).string(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        if (page.fromClubs.isNotEmpty()) FromYourClubs(state, page)
    }
}

/** From your clubs: the athlete's clubs' goals in progress, each with an outlined Join (goals/club-goals). */
@Composable
private fun FromYourClubs(state: GoalsState, page: GoalsPage) {
    AppRowGroup(
        page.fromClubs,
        title = stringResource(Res.string.club_goal_from_your_clubs),
        help = stringResource(Res.string.club_goal_from_your_clubs_line),
        top = PageRhythm.GroupGap,
        inset = 0.dp,
    ) { _, goal ->
        GoalRow(onClick = { state.eventSink(GoalsEvent.OpenClubGoal(goal.uri.value)) }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ClubAvatar(goal.club, size = 36.dp)
                Column(Modifier.weight(1f)) {
                    Text(goal.record.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        state.fromClubsLine(goal).string(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AppSecondaryButton(onClick = { state.eventSink(GoalsEvent.JoinClubGoal(goal.uri.value)) }) {
                    Text(stringResource(Res.string.club_goal_join))
                }
            }
        }
    }
}

private const val DIMMED = 0.55f

/** A longer goal's running total on the Goals page. */
private val PACE_HEIGHT = 96.dp

/** That chart with its panel's 12dp above and below. */
private val PACE_PANEL_HEIGHT = PACE_HEIGHT + 24.dp
