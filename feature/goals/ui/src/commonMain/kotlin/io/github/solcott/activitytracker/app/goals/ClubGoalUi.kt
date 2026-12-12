package io.github.solcott.activitytracker.app.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.RankRow
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppMoreMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.chart.PaceChart
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.club_goal_all_riders
import io.github.solcott.activitytracker.composeApp.resources.club_goal_delete_line
import io.github.solcott.activitytracker.composeApp.resources.club_goal_delete_title
import io.github.solcott.activitytracker.composeApp.resources.club_goal_join
import io.github.solcott.activitytracker.composeApp.resources.club_goal_joined_label
import io.github.solcott.activitytracker.composeApp.resources.club_goal_more
import io.github.solcott.activitytracker.composeApp.resources.club_goal_not_listed
import io.github.solcott.activitytracker.composeApp.resources.club_goal_riders_counted
import io.github.solcott.activitytracker.composeApp.resources.club_goal_top_riders
import io.github.solcott.activitytracker.composeApp.resources.club_goal_you_gave_label
import io.github.solcott.activitytracker.composeApp.resources.club_stats_list_me
import io.github.solcott.activitytracker.composeApp.resources.leaderboard_your_place
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubLeaderEntry
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * A club goal's page (goals/club-goals): the kicker over the name, the card with the club's total against its target and the span's running
 * total against even pace, then for members You gave (or Join), Riders counted and Joined, and the top riders with their own row; the
 * footer says what counts and who sees it. The menu holds Leave goal, and Change, End and Delete for owners and admins.
 */
@CircuitInject(ClubGoalScreen::class, SessionScope::class)
@Composable
fun ClubGoalUi(state: ClubGoalState, modifier: Modifier = Modifier) {
    val send = state.eventSink
    val page = state.content.data
    val menu = page?.let { menuItems(state, it) }
    ListScreen(
        title = "",
        onBack = { send(ClubGoalEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadGoal,
        onRetry = { send(ClubGoalEvent.Retry) },
        modifier = modifier,
        verticalPadding = 12.dp,
        actions = {
            if (!menu.isNullOrEmpty()) {
                AppMoreMenu(stringResource(Res.string.club_goal_more), menu.toImmutableList(), enabled = !state.saving)
            }
        },
    ) { loaded ->
        item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadGoal, { send(ClubGoalEvent.Retry) }) }
        errorItem(state.error, key = "action-error")
        if (loaded != null) pageItems(state, loaded)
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
    state.actions(page).map { action ->
        AppMenuItem(
            label = state.actionLabel(action).string(),
            destructive = action == ClubGoalAction.Delete || action == ClubGoalAction.Leave,
            onClick = {
                state.eventSink(
                    when (action) {
                        ClubGoalAction.Leave -> ClubGoalEvent.Leave
                        ClubGoalAction.Change -> ClubGoalEvent.Change
                        ClubGoalAction.End -> ClubGoalEvent.End
                        ClubGoalAction.Delete -> ClubGoalEvent.Delete
                    },
                )
            },
        )
    }

private fun LazyListScope.pageItems(state: ClubGoalState, page: ClubGoalContent) {
    item(key = "head") { Head(state, page) }
    item(key = "total") { Total(state, page) }
    if (state.isMember(page)) {
        item(key = "figures") { Figures(state, page) }
        if (page.riders.isNotEmpty()) item(key = "riders") { TopRiders(state, page) }
    }
    item(key = "footer") { Footer(state, page) }
}

@Composable
private fun Head(state: ClubGoalState, page: ClubGoalContent) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        GoalKicker(state.kicker(page))
        Text(state.name(page), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
    }
}

/** The club's total against the target, how it stands, and the span's running total against even pace. */
@Composable
private fun Total(state: ClubGoalState, page: ClubGoalContent) {
    AppCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(state.progress(page).string(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(state.line(page).string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            state.chart(page)?.let { PaceChart(it, height = 160.dp, interactive = true) }
        }
    }
}

/** You gave (or Join, or not listed with List me), Riders counted and Joined. */
@Composable
private fun Figures(state: ClubGoalState, page: ClubGoalContent) {
    val send = state.eventSink
    Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            AppStat(state.contributors(page).string(), stringResource(Res.string.club_goal_riders_counted), Modifier.weight(1f))
            AppStat(state.joined(page).string(), stringResource(Res.string.club_goal_joined_label), Modifier.weight(1f))
        }
        if (state.notListed(page)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.club_goal_not_listed),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AppTextButton(onClick = { send(ClubGoalEvent.ListMe) }) { Text(stringResource(Res.string.club_stats_list_me)) }
            }
        }
    }
}

/** The first three ranks (or the first page once All riders is chosen), then the member's own row while it isn't among them. */
@Composable
private fun TopRiders(state: ClubGoalState, page: ClubGoalContent) {
    Column(Modifier.padding(top = 24.dp)) {
        AppSectionHeader(stringResource(Res.string.club_goal_top_riders))
        AppCard {
            Column {
                state.riders(page).forEachIndexed { i, entry ->
                    if (i > 0) AppStripDivider()
                    RiderRow(state, page, entry)
                }
                if (state.offersAllRiders(page)) {
                    AppStripDivider()
                    AppTextButton(onClick = { state.eventSink(ClubGoalEvent.AllRiders) }, Modifier.padding(horizontal = 8.dp)) {
                        Text(stringResource(Res.string.club_goal_all_riders))
                    }
                }
            }
        }
        state.ownRow(page)?.let { own ->
            AppSectionHeader(stringResource(Res.string.leaderboard_your_place), Modifier.padding(top = 16.dp))
            AppCard { RiderRow(state, page, own) }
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
        placement = HighlightPlacement.Fill,
    )
}

@Composable
private fun Footer(state: ClubGoalState, page: ClubGoalContent) {
    Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(state.counts.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(state.whoSees(page).string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
