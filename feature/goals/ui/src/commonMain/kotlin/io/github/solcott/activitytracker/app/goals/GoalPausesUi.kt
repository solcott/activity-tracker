package io.github.solcott.activitytracker.app.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.EditFormScaffold
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.FutureDatePickerDialog
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppCheckbox
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionInset
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.goal_choose_date
import io.github.solcott.activitytracker.composeApp.resources.goal_clear_date
import io.github.solcott.activitytracker.composeApp.resources.goal_pause_note_label
import io.github.solcott.activitytracker.composeApp.resources.goal_pause_which
import io.github.solcott.activitytracker.composeApp.resources.goal_until
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.GoalView
import org.jetbrains.compose.resources.stringResource

/**
 * Pause goals (goals/goal-pauses): the athlete's goals that can pause, all ticked, then Until (until resumed, or a date) and a note only
 * they see; Pause N goals in the save bar.
 */
@CircuitInject(GoalPausesScreen::class, SessionScope::class)
@Composable
fun GoalPausesUi(state: GoalPausesState, modifier: Modifier = Modifier) {
    val send = state.eventSink
    EditFormScaffold(
        title = state.title.string(),
        onBack = { send(GoalPausesEvent.Back) },
        content = state.content,
        loadError = UiError.Kind.LoadGoals,
        onRetry = { send(GoalPausesEvent.Retry) },
        showsSaveBar = true,
        saveBar = { inPane ->
            AppSaveBar(
                title = state.pauseLabel.string(),
                line = state.untilSummary.string(),
                saveLabel = state.saveLabel.string(),
                onSave = { send(GoalPausesEvent.Pause) },
                enabled = state.canPause,
                inPane = inPane,
                busy = state.saving,
            )
        },
        modifier = modifier,
        sidePane = false,
    ) {
        RefreshStatus(state.content, UiError.Kind.LoadGoals, { send(GoalPausesEvent.Retry) })
        state.error?.let { ErrorText(it) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppSectionHeader(stringResource(Res.string.goal_pause_which))
            AppCard {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    state.goals.forEachIndexed { i, goal ->
                        if (i > 0) AppStripDivider()
                        GoalTick(state, goal)
                    }
                }
            }
            Text(
                state.explanation.string(),
                Modifier.padding(horizontal = AppSectionInset),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Until(state)
        AppTextField(
            state.note,
            Modifier.fillMaxWidth(),
            label = stringResource(Res.string.goal_pause_note_label),
            enabled = !state.saving,
            lineLimits = TextFieldLineLimits.SingleLine,
        )
    }
}

/** A goal with its tick and its line (why an event can't pause): the whole row toggles it, an event's not at all. */
@Composable
private fun GoalTick(state: GoalPausesState, goal: GoalView) {
    val chosen = state.isChosen(goal)
    val available = state.isAvailable(goal)
    Row(
        Modifier.fillMaxWidth()
            .highlight(placement = HighlightPlacement.Fill)
            .toggleable(chosen, enabled = available && !state.saving, role = Role.Checkbox) {
                state.eventSink(GoalPausesEvent.Toggle(goal.uri.value))
            }
            .highlightInset(placement = HighlightPlacement.Fill),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppCheckbox(chosen, onCheckedChange = null, enabled = available)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                state.name(goal).string(),
                style = MaterialTheme.typography.bodyLarge,
                color = if (available) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.help(goal)?.let {
                Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Until: until resumed, or the day they count again, with Choose a date and Clear. */
@Composable
private fun Until(state: GoalPausesState) {
    val send = state.eventSink
    var picking by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(start = AppSectionInset)) {
            Text(stringResource(Res.string.goal_until), style = MaterialTheme.typography.labelMedium)
            Text(state.untilSummary.string(), style = MaterialTheme.typography.bodyLarge)
        }
        if (state.until != null) {
            AppTextButton(onClick = { send(GoalPausesEvent.UntilChanged(null)) }) { Text(stringResource(Res.string.goal_clear_date)) }
        }
        AppTextButton(onClick = { picking = true }, enabled = !state.saving) { Text(stringResource(Res.string.goal_choose_date)) }
    }
    if (picking) FutureDatePickerDialog(state.until, onPick = { send(GoalPausesEvent.UntilChanged(it)) }, onDismiss = { picking = false })
}
