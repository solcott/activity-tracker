package io.github.solcott.activitytracker.app.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.chart.PeriodBarChart
import io.github.solcott.activitytracker.app.chart.PeriodBarKind
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.ui.ChoiceOptions
import io.github.solcott.activitytracker.app.ui.FutureDatePickerDialog
import io.github.solcott.activitytracker.app.ui.GoalBar
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.SaveWaitingNote
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoice
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoiceList
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppDestructiveButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.chart.PaceChart
import io.github.solcott.activitytracker.app.ui.chart.PeriodBarSwatch
import io.github.solcott.activitytracker.app.ui.chart.PeriodBars
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.goal_change
import io.github.solcott.activitytracker.composeApp.resources.goal_change_line
import io.github.solcott.activitytracker.composeApp.resources.goal_choose_date
import io.github.solcott.activitytracker.composeApp.resources.goal_clear_date
import io.github.solcott.activitytracker.composeApp.resources.goal_end
import io.github.solcott.activitytracker.composeApp.resources.goal_end_confirm
import io.github.solcott.activitytracker.composeApp.resources.goal_end_line
import io.github.solcott.activitytracker.composeApp.resources.goal_end_title
import io.github.solcott.activitytracker.composeApp.resources.goal_history
import io.github.solcott.activitytracker.composeApp.resources.goal_pause_or_skip
import io.github.solcott.activitytracker.composeApp.resources.goal_until
import io.github.solcott.activitytracker.composeApp.resources.goal_until_none
import io.github.solcott.activitytracker.composeApp.resources.goal_who_sees
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * A goal's page (goals/goals-page): the kicker and title, this period, its history (bars against the target for a repeating goal, the
 * running total against even pace for a span), its figures, then for its owner the Who sees it, Pause or skip and Change the goal strips
 * and End this goal in a card of its own.
 */
@CircuitInject(GoalDetailScreen::class, SessionScope::class)
@Composable
fun GoalDetailUi(state: GoalDetailState, modifier: Modifier = Modifier) {
    val send = state.eventSink
    val detail = state.content.data
    val listState = rememberLazyListState()
    // The bar's title shows only once the page's own title has scrolled away, so the name isn't read twice at the top.
    val headGone by remember { computedStateOf { listState.layoutInfo.visibleItemsInfo.none { it.key == HEAD_KEY } } }
    ListScreen(
        title = detail?.takeIf { headGone }?.let { state.name(it).string() }.orEmpty(),
        onBack = { send(GoalDetailEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadGoal,
        onRetry = { send(GoalDetailEvent.Retry) },
        modifier = modifier,
        listState = listState,
        verticalPadding = 12.dp,
    ) { loaded ->
        item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadGoal, { send(GoalDetailEvent.Retry) }) }
        errorItem(state.error, key = "action-error")
        detailItems(state, loaded)
    }
    if (state.confirmingEnd) {
        AppConfirmDialog(
            title = stringResource(Res.string.goal_end_title),
            message = stringResource(Res.string.goal_end_line),
            confirmLabel = stringResource(Res.string.goal_end_confirm),
            destructive = true,
            onConfirm = { send(GoalDetailEvent.ConfirmEnd) },
            onDismiss = { send(GoalDetailEvent.Dismiss) },
        )
    }
}

private fun LazyListScope.detailItems(state: GoalDetailState, detail: GoalHistory) {
    item(key = HEAD_KEY) { Head(state, detail) }
    item(key = "period") { ThisPeriod(state, detail) }
    item(key = "history") { History(state, detail) }
    if (state.offersChanges) {
        item(key = "strips") { Strips(state, detail) }
        item(key = "end") { EndCard(state) }
    }
}

@Composable
private fun Head(state: GoalDetailState, detail: GoalHistory) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        GoalKicker(state.kicker(detail))
        Text(state.name(detail).string(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        if (state.isOwn) GoalAudience(detail.goal.visibility)
        if (detail.saveWaiting) SaveWaitingNote(GoalTexts.saveWaiting)
    }
}

/** This period: its figure large, how it stands, and its bar. */
@Composable
private fun ThisPeriod(state: GoalDetailState, detail: GoalHistory) {
    val progress = state.progress(detail) ?: return
    Column {
        AppSectionHeader(state.periodTitle(detail).string())
        AppCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(progress.string(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                state.periodLine(detail)?.let {
                    Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (state.showsBar(detail)) GoalBar(state.share(detail), state.paceShare(detail), dimmed = state.isDimmed(detail))
            }
        }
    }
}

/** History: the bars with their legend, headline and set-aside periods, or the running total; then the figures. */
@Composable
private fun History(state: GoalDetailState, detail: GoalHistory) {
    val bars = state.bars(detail).takeIf { state.showsBars(detail) }
    val pace = state.paceChart(detail).takeUnless { state.showsBars(detail) }
    val marks = state.markChart(detail)
    val first = state.firstPeriodLine(detail)
    val figures = state.figures(detail)
    val drawn = bars != null || pace != null || marks != null || first != null
    if (!drawn && figures.isEmpty()) return
    Column(Modifier.padding(top = 24.dp)) {
        AppSectionHeader(stringResource(Res.string.goal_history))
        AppCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                first?.let {
                    Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                bars?.let { HistoryBars(state, detail, it) }
                pace?.let { PaceChart(it, height = 160.dp, interactive = true) }
                marks?.let {
                    state.attemptsHeadline(detail)?.let { line ->
                        Text(line.string(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    PaceChart(it, height = 160.dp, interactive = true)
                }
                if (figures.isNotEmpty()) {
                    if (drawn) AppStripDivider()
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        figures.forEach { AppStat(it.value.string(), it.label.string(), Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** A repeating goal's history: the headline, the bars and legend, and the periods set aside. */
@Composable
private fun HistoryBars(state: GoalDetailState, detail: GoalHistory, bars: PeriodBarChart) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HistoryHeadline(state, detail)
        PeriodBars(bars, height = 120.dp)
        Legend(state)
        state.setAside(detail).forEach {
            Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** "Met 7 of 9 counted" over its muted line, "2 skipped · 1 paused · 3 in a row", so neither wraps into the other. */
@Composable
private fun HistoryHeadline(state: GoalDetailState, detail: GoalHistory) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        state.headline(detail)?.let {
            Text(it.string(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        state.headlineDetail(detail)?.let {
            Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Met, Missed, Skipped, Paused, each beside its bar's look. */
@Composable
private fun Legend(state: GoalDetailState) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        state.legend.zip(LegendKinds).forEach { (text, kind) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PeriodBarSwatch(kind)
                Text(text.string(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Who sees it, Pause or skip, and Change the goal. */
@Composable
private fun Strips(state: GoalDetailState, detail: GoalHistory) {
    val send = state.eventSink
    val toggle = { open: Boolean, choose: GoalDetailEvent -> if (open) send(GoalDetailEvent.Dismiss) else send(choose) }
    AppStripCard(Modifier.padding(top = 24.dp)) {
        AppSummaryStrip(
            stringResource(Res.string.goal_who_sees),
            state.visibility(detail).string(),
            isOpen = state.choosingVisibility,
            onToggle = { toggle(state.choosingVisibility, GoalDetailEvent.ChooseVisibility) },
        ) {
            ChoiceOptions(
                remember { VisibilityTexts.options(approvesFollowers = false).toImmutableList() },
                selected = detail.goal.visibility ?: "self",
                onSelect = { send(GoalDetailEvent.VisibilityChosen(it)) },
                Modifier.padding(bottom = 12.dp),
                enabled = !state.saving,
            )
        }
        if (state.offersSayWhenMet(detail)) {
            AppStripDivider()
            SayWhenMetSwitch(
                state.sayWhenMet(detail),
                state.sayWhenMetLine.string(),
                !state.saving,
                { send(GoalDetailEvent.SayWhenMetChanged(it)) },
            )
        }
        if (state.offersPauseOrSkip(detail)) {
            AppStripDivider()
            AppSummaryStrip(
                stringResource(Res.string.goal_pause_or_skip),
                state.pauseSummary(detail).string(),
                isOpen = state.choosingPause,
                onToggle = { toggle(state.choosingPause, GoalDetailEvent.ChoosePause) },
            ) {
                PauseChoices(state, detail)
            }
        }
        AppStripDivider()
        GoalCardRow(onClick = { send(GoalDetailEvent.Edit) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(Res.string.goal_change), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(Res.string.goal_change_line),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                PlatformIcon(AppIcon.Chevron, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Keep counting, Skip this week, and Pause with its optional Until date. */
@Composable
private fun PauseChoices(state: GoalDetailState, detail: GoalHistory) {
    val send = state.eventSink
    val options = state.pauseOptions(detail)
    val choices = options.map { AppChoice(it.choice.name, it.label.string(), it.help?.string()) }.toImmutableList()
    var picking by remember { mutableStateOf(false) }
    Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppChoiceList(
            choices,
            selected = state.pauseChoice(detail).name,
            onSelect = { key -> send(GoalDetailEvent.PauseChosen(GoalPauseChoice.valueOf(key))) },
            enabled = !state.saving,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.goal_until), style = MaterialTheme.typography.labelMedium)
                Text(
                    state.pauseUntil?.let { DateText.of(it).string() } ?: stringResource(Res.string.goal_until_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.pauseUntil != null) {
                AppTextButton(onClick = { send(GoalDetailEvent.PauseUntilChanged(null)) }) {
                    Text(stringResource(Res.string.goal_clear_date))
                }
            }
            AppTextButton(onClick = { picking = true }) { Text(stringResource(Res.string.goal_choose_date)) }
        }
    }
    if (picking) {
        FutureDatePickerDialog(state.pauseUntil, onPick = { send(GoalDetailEvent.PauseUntilChanged(it)) }, onDismiss = { picking = false })
    }
}

@Composable
private fun EndCard(state: GoalDetailState) {
    AppCard(Modifier.padding(top = 24.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(Res.string.goal_end_line),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AppDestructiveButton(onClick = { state.eventSink(GoalDetailEvent.End) }, enabled = !state.saving) {
                Text(stringResource(Res.string.goal_end))
            }
        }
    }
}

private const val HEAD_KEY = "head"

/** The kinds [GoalDetailState.legend] names, in its order. */
private val LegendKinds = listOf(PeriodBarKind.Met, PeriodBarKind.Missed, PeriodBarKind.Skipped, PeriodBarKind.Paused)
