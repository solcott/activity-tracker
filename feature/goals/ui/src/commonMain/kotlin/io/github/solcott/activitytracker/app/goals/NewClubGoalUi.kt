package io.github.solcott.activitytracker.app.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.club.ClubSignInNote
import io.github.solcott.activitytracker.app.ui.DiscardChangesDialog
import io.github.solcott.activitytracker.app.ui.EditFormScaffold
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.club_goal_club_label
import io.github.solcott.activitytracker.composeApp.resources.club_goal_name_label
import io.github.solcott.activitytracker.composeApp.resources.club_goal_sport_label
import io.github.solcott.activitytracker.composeApp.resources.goal_end_label
import io.github.solcott.activitytracker.composeApp.resources.goal_measure_label
import io.github.solcott.activitytracker.composeApp.resources.goal_start_label
import io.github.solcott.activitytracker.data.di.SessionScope
import org.jetbrains.compose.resources.stringResource

/**
 * The new club goal form, and Change (goals/club-goals): the club, then the goal's name, sport, measure, target and span with what the club
 * did in the two spans as long before it, then who will see it; Add goal (or Save) in the save bar naming the goal and its sport. Back asks
 * before dropping what was entered. A goal whose span has passed says it can't be changed and offers no Save.
 */
@CircuitInject(NewClubGoalScreen::class, SessionScope::class)
@Composable
fun NewClubGoalUi(state: NewClubGoalState, modifier: Modifier = Modifier) {
    EditFormScaffold(
        title = state.title.string(),
        onBack = { state.eventSink(NewClubGoalEvent.Back) },
        content = state.content,
        loadError = UiError.Kind.LoadGoal,
        onRetry = { state.eventSink(NewClubGoalEvent.Retry) },
        showsSaveBar = !state.isEnded,
        saveBar = { inPane ->
            AppSaveBar(
                title = state.changesTitle.string(),
                line = state.changesLine.string(),
                saveLabel = state.saveLabel.string(),
                onSave = { state.eventSink(NewClubGoalEvent.Save) },
                enabled = state.canSave,
                inPane = inPane,
                busy = state.saving,
            )
        },
        modifier = modifier,
        sidePane = false,
    ) {
        ClubGoalForm(state)
    }
    DiscardChangesDialog(state)
}

@Composable
private fun ColumnScope.ClubGoalForm(state: NewClubGoalState) {
    val send = state.eventSink
    val enabled = !state.saving && !state.isEnded
    state.error?.let { ErrorText(it) }
    if (state.needsClubSignIn) {
        ClubSignInNote(state.signingIn, { state.eventSink(NewClubGoalEvent.SignInAsClub) }, contentPadding = PaddingValues(0.dp))
    }
    if (state.isEnded) Muted(state.endedLine.string())
    AppCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            state.clubName?.let { club -> Section(stringResource(Res.string.club_goal_club_label)) { Text(club.string()) } }
            AppTextField(
                state.name,
                Modifier.fillMaxWidth(),
                label = stringResource(Res.string.club_goal_name_label),
                enabled = enabled,
                lineLimits = TextFieldLineLimits.SingleLine,
            )
            Section(stringResource(Res.string.club_goal_sport_label)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (listOf<String?>(null) + state.clubSports).forEach { sport ->
                        AppFilterChip(
                            selected = state.isSportChosen(sport),
                            onClick = { send(NewClubGoalEvent.SportChosen(sport)) },
                            label = { Text(state.sportName(sport).string()) },
                            enabled = enabled,
                        )
                    }
                }
            }
            Section(stringResource(Res.string.goal_measure_label)) {
                // Four measures don't fit a phone's segmented control, so they wrap as chips, as the sports do.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.measures.forEach { measure ->
                        AppFilterChip(
                            selected = measure == state.measure,
                            onClick = { send(NewClubGoalEvent.MeasureChosen(measure)) },
                            label = { Text(state.measureName(measure).string()) },
                            enabled = enabled,
                        )
                    }
                }
            }
            AppTextField(
                state.target,
                Modifier.fillMaxWidth(),
                label = state.targetLabel.string(),
                enabled = enabled,
                lineLimits = TextFieldLineLimits.SingleLine,
                // Tenths too, which Change shows for a target set in the other units (6,213.7 mi).
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            DateRow(stringResource(Res.string.goal_start_label), state.start, enabled) { send(NewClubGoalEvent.StartChanged(it)) }
            DateRow(stringResource(Res.string.goal_end_label), state.end, enabled) { send(NewClubGoalEvent.EndChanged(it)) }
            // What the club did in spans as long as this one, to judge the target by: under the dates it follows.
            state.recentLine?.let { line ->
                Text(line.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    // A note about the whole form, under its card as a group's footer (DESIGN.md "Section headings").
    state.whoSees?.let { AppSectionFooter(it.string()) }
}

@Composable
private fun Muted(text: String) {
    Text(
        text,
        Modifier.padding(horizontal = 4.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
