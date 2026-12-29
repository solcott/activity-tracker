package io.github.solcott.activitytracker.app.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.NotListedRow
import io.github.solcott.activitytracker.app.ui.RankRow
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppChartPanel
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppHighlight
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppMoreMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.chart.PaceChart
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.club_goal_delete_line
import io.github.solcott.activitytracker.composeApp.resources.club_goal_delete_title
import io.github.solcott.activitytracker.composeApp.resources.club_goal_join
import io.github.solcott.activitytracker.composeApp.resources.club_goal_joined_label
import io.github.solcott.activitytracker.composeApp.resources.club_goal_more
import io.github.solcott.activitytracker.composeApp.resources.club_goal_you_gave_label
import io.github.solcott.activitytracker.composeApp.resources.leaderboard_your_place
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubLeaderEntry
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * A club goal's page (goals/club-goals): the kicker over the name, the club's total against its target and the span's running total against
 * even pace, then for members You gave (or Join), how many counted and Joined, and the board's top people (named by the goal's sport) with
 * their own row; the footer says what counts, who sees it and, to a non-member, to join the club. The menu holds Leave goal, and Change,
 * End and Delete for owners and admins.
 */
@CircuitInject(ClubGoalScreen::class, SessionScope::class)
@Composable
fun ClubGoalUi(state: ClubGoalState, modifier: Modifier = Modifier) {
    val send = state.eventSink
    val page = state.content.data
    val menu = page?.let { menuItems(state, it) }
    val listState = rememberLazyListState()
    // The bar's title shows only once the page's own title has scrolled away, so the name isn't read twice at the top.
    val headGone by remember {
        computedStateOf { listState.layoutInfo.visibleItemsInfo.run { isNotEmpty() && none { it.key == HEAD_KEY } } }
    }
    ListScreen(
        title = page?.let { state.name(it) }.orEmpty(),
        titleShown = headGone,
        onBack = { send(ClubGoalEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadGoal,
        onRetry = { send(ClubGoalEvent.Retry) },
        modifier = modifier,
        listState = listState,
        verticalPadding = 12.dp,
        actions = {
            if (!menu.isNullOrEmpty()) {
                AppMoreMenu(stringResource(Res.string.club_goal_more), menu.toImmutableList(), enabled = !state.saving)
            }
        },
    ) { loaded ->
        item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadGoal, { send(ClubGoalEvent.Retry) }) }
        errorItem(state.error, key = "action-error")
        pageItems(state, loaded)
    }
    if (state.confirmingDelete) {
        AppConfirmDialog(
            title = stringResource(Res.string.club_goal_delete_title),
            message = stringResource(Res.string.club_goal_delete_line),
            confirmLabel = state.actionLabel(ClubGoalAction.Delete).string(),
            destructive = true,
            onConfirm = { send(ClubGoalEvent.ConfirmDelete(confirmed = true)) },
            onDismiss = { send(ClubGoalEvent.ConfirmDelete(confirmed = false)) },
        )
    }
}

@Composable
private fun menuItems(state: ClubGoalState, page: ClubGoalContent): List<AppMenuItem> =
    state.menu(page).map { item -> AppMenuItem(item.label.string(), destructive = item.destructive) { state.eventSink(item.event) } }

private fun LazyListScope.pageItems(state: ClubGoalState, page: ClubGoalContent) {
    item(key = HEAD_KEY) { GoalHead(state.kicker(page), state.name(page)) }
    item(key = "total") { Total(state, page) }
    if (state.isMember(page)) {
        item(key = "figures") { Figures(state, page) }
        if (page.riders.isNotEmpty()) item(key = "riders") { TopRiders(state, page) }
    }
    item(key = "footer") { Footer(state, page) }
}

/** The club's total against the target, how it stands, and the span's running total against even pace. */
@Composable
private fun Total(state: ClubGoalState, page: ClubGoalContent) {
    GoalFigureGroup(state.progress(page).string(), state.line(page)?.string()) {
        state.chart(page)?.let { AppChartPanel { PaceChart(it, height = 160.dp, interactive = true) } }
    }
}

/** You gave (or Join, or not listed with List me), how many counted (named by the goal's sport) and Joined. */
@Composable
private fun Figures(state: ClubGoalState, page: ClubGoalContent) {
    val send = state.eventSink
    Column(Modifier.padding(top = PageRhythm.GroupGap), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            val gave = state.gave(page)
            when {
                state.offersJoin(page) ->
                    Column(Modifier.weight(1f)) {
                        AppSecondaryButton(onClick = { send(ClubGoalEvent.Join) }, enabled = !state.saving) {
                            Text(stringResource(Res.string.club_goal_join))
                        }
                    }
                gave != null && !state.notListed(page) ->
                    AppStat(gave.string(), stringResource(Res.string.club_goal_you_gave_label), Modifier.weight(1f))
                else -> Column(Modifier.weight(1f)) {}
            }
            AppStat(state.contributors(page).string(), state.countedLabel(page).string(), Modifier.weight(1f))
            AppStat(state.joined(page).string(), stringResource(Res.string.club_goal_joined_label), Modifier.weight(1f))
        }
        if (state.notListed(page)) {
            NotListedRow(ClubGoalTexts.notListed.string(), onListMe = { send(ClubGoalEvent.ListMe) }.takeIf { state.canListMe(page) })
        }
    }
}

/**
 * The first three ranks (or the first page once All is chosen), the heading and button named by the goal's sport, then the member's own row
 * while it isn't among them.
 */
@Composable
private fun TopRiders(state: ClubGoalState, page: ClubGoalContent) {
    Column {
        AppGroup(title = state.topTitle(page).string(), inset = 0.dp) {
            AppStripRows(state.riders(page)) { _, entry -> RiderRow(state, page, entry) }
            if (state.offersAllRiders(page)) {
                AppStripDivider()
                // Its label starts where the rows' text does.
                AppTextButton(onClick = { state.eventSink(ClubGoalEvent.AllRiders) }, Modifier.offset(x = -AppHighlight.Horizontal)) {
                    Text(state.allLabel(page).string())
                }
            }
        }
        state.ownRow(page)?.let { own ->
            AppGroup(title = stringResource(Res.string.leaderboard_your_place), top = PageRhythm.GroupGap, inset = 0.dp) {
                RiderRow(state, page, own)
            }
        }
    }
}

@Composable
private fun RiderRow(state: ClubGoalState, page: ClubGoalContent, entry: ClubLeaderEntry) {
    RankRow(
        rank = state.rank(entry).string(),
        accented = state.isPodium(entry),
        athlete = entry.actor,
        detail = state.riderDetail(entry).string(),
        value = state.riderValue(page, entry).string(),
        onClick = { state.eventSink(ClubGoalEvent.OpenRider(entry.actor.did.value)) },
        own = state.isOwn(page, entry),
        placement = HighlightPlacement.Row,
    )
}

@Composable
private fun Footer(state: ClubGoalState, page: ClubGoalContent) {
    Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(state.counts.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(state.whoSees(page).string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        state.joinClub(page)?.let {
            Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
