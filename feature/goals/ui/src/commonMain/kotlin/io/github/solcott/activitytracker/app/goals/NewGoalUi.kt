package io.github.solcott.activitytracker.app.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.ContentShown
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.ui.ChoiceOptions
import io.github.solcott.activitytracker.app.ui.DiscardChangesDialog
import io.github.solcott.activitytracker.app.ui.EditFormCardGap
import io.github.solcott.activitytracker.app.ui.EditFormScaffold
import io.github.solcott.activitytracker.app.ui.ErrorRetryRow
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoiceRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppDatePickerDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.DateBounds
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.flushEnd
import io.github.solcott.activitytracker.app.ui.pickedDate
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.toPickerMillis
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.goal_choose_date
import io.github.solcott.activitytracker.composeApp.resources.goal_end_label
import io.github.solcott.activitytracker.composeApp.resources.goal_event_date_label
import io.github.solcott.activitytracker.composeApp.resources.goal_event_distance_label
import io.github.solcott.activitytracker.composeApp.resources.goal_event_time_label
import io.github.solcott.activitytracker.composeApp.resources.goal_every_label
import io.github.solcott.activitytracker.composeApp.resources.goal_kind_label
import io.github.solcott.activitytracker.composeApp.resources.goal_mark_distance_label
import io.github.solcott.activitytracker.composeApp.resources.goal_mark_segment_label
import io.github.solcott.activitytracker.composeApp.resources.goal_mark_segments_empty
import io.github.solcott.activitytracker.composeApp.resources.goal_mark_subject_label
import io.github.solcott.activitytracker.composeApp.resources.goal_measure_label
import io.github.solcott.activitytracker.composeApp.resources.goal_name_hint
import io.github.solcott.activitytracker.composeApp.resources.goal_name_label
import io.github.solcott.activitytracker.composeApp.resources.goal_span_label
import io.github.solcott.activitytracker.composeApp.resources.goal_span_once
import io.github.solcott.activitytracker.composeApp.resources.goal_span_repeating
import io.github.solcott.activitytracker.composeApp.resources.goal_sports_label
import io.github.solcott.activitytracker.composeApp.resources.goal_start_label
import io.github.solcott.activitytracker.composeApp.resources.goal_who_sees
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/**
 * The new goal form, and Change the goal (goals/goals-page): Kind, then the kind's fields, then the line comparing the target with the
 * athlete's last periods, then Who sees it on Only me; Add goal (or Save) in the save bar naming the goal and its audience. Back asks
 * before dropping what was entered.
 */
@CircuitInject(NewGoalScreen::class, SessionScope::class)
@Composable
fun NewGoalUi(state: NewGoalState, modifier: Modifier = Modifier) {
    EditFormScaffold(
        title = state.title.string(),
        onBack = { state.eventSink(NewGoalEvent.Back) },
        content = state.content,
        loadError = UiError.Kind.LoadGoal,
        onRetry = { state.eventSink(NewGoalEvent.Retry) },
        showsSaveBar = true,
        saveBar = { inPane ->
            AppSaveBar(
                title = state.changesTitle.string(),
                line = state.changesLine.string(),
                saveLabel = state.saveLabel.string(),
                onSave = { state.eventSink(NewGoalEvent.Save) },
                enabled = state.canSave,
                inPane = inPane,
                busy = state.saving,
            )
        },
        modifier = modifier,
        sidePane = false,
    ) {
        GoalForm(state)
    }
    DiscardChangesDialog(state)
}

@Composable
private fun ColumnScope.GoalForm(state: NewGoalState) {
    val send = state.eventSink
    val enabled = !state.saving
    // An incomplete form says why in the save bar alone: red is kept for a failure.
    state.error?.let { ErrorText(it) }
    AppGroup(top = 0.dp, inset = 0.dp, verticalArrangement = Arrangement.spacedBy(16.dp)) { GoalFields(state, enabled) }
    AppGroup(title = stringResource(Res.string.goal_who_sees), top = PageRhythm.SectionGap - EditFormCardGap, inset = 0.dp) {
        ChoiceOptions(
            remember { VisibilityTexts.options(approvesFollowers = false).toImmutableList() },
            selected = state.visibility,
            onSelect = { send(NewGoalEvent.VisibilityChosen(it)) },
            enabled = enabled,
        )
    }
    if (state.offersSayWhenMet) {
        AppGroup(top = PageRhythm.GroupGap - EditFormCardGap, inset = 0.dp) {
            SayWhenMetSwitch(state.sayWhenMet, state.sayWhenMetLine.string(), enabled, { send(NewGoalEvent.SayWhenMetChanged(it)) })
        }
    }
}

/** The goal: Kind, the kind's fields, the target with its history line, and the name. */
@Composable
private fun ColumnScope.GoalFields(state: NewGoalState, enabled: Boolean) {
    val send = state.eventSink
    Section(stringResource(Res.string.goal_kind_label)) {
        ChoiceRow(state.kinds.map { state.kindName(it).string() }.toImmutableList(), state.kinds.indexOf(state.kind), state.canChangeKind) {
            send(NewGoalEvent.KindChosen(state.kinds[it]))
        }
    }
    if (state.showsSports) SportsSection(state, enabled)
    if (state.showsMeasure) {
        Section(stringResource(Res.string.goal_measure_label)) {
            ChoiceRow(
                state.measures.map { state.measureName(it).string() }.toImmutableList(),
                state.measures.indexOf(state.measure),
                enabled,
            ) {
                send(NewGoalEvent.MeasureChosen(state.measures[it]))
            }
        }
    }
    when {
        state.showsMark -> MarkFields(state, enabled)
        state.showsSpan -> SpanFields(state, enabled)
        else -> EventFields(state, enabled)
    }
    if (state.showsSpan || state.showsMark) {
        AppTextField(
            state.target,
            Modifier.fillMaxWidth(),
            label = state.targetLabel.string(),
            enabled = enabled,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions =
                KeyboardOptions(
                    keyboardType =
                        when {
                            state.showsMark -> KeyboardType.Text
                            state.wholeTarget -> KeyboardType.Number
                            else -> KeyboardType.Decimal
                        },
                ),
            supportingText = (state.markBestLine ?: state.historyLine)?.string(),
        )
    }
    state.markCountsLine?.let {
        Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (state.showsMark) {
        DateRow(state.markByLabel.string(), state.end, enabled) { send(NewGoalEvent.EndChanged(it)) }
    }
    AppTextField(
        state.name,
        Modifier.fillMaxWidth(),
        label = stringResource(Res.string.goal_name_label),
        enabled = enabled,
        lineLimits = TextFieldLineLimits.SingleLine,
        supportingText = stringResource(Res.string.goal_name_hint),
    )
}

/** Which sports count, as chips; "Every sport" while none is chosen. */
@Composable
private fun SportsSection(state: NewGoalState, enabled: Boolean) {
    val send = state.eventSink
    Section(stringResource(Res.string.goal_sports_label), help = state.sportsLabel.string()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.sportOptions.forEach { sport ->
                AppFilterChip(
                    selected = state.isSportChosen(sport),
                    onClick = { send(NewGoalEvent.SportToggled(sport)) },
                    label = { Text(state.sportName(sport).string()) },
                    enabled = enabled,
                )
            }
        }
    }
}

/** A mark (goals/goal-marks): its subject, then a segment time's segment or a distance time's distance. */
@Composable
private fun MarkFields(state: NewGoalState, enabled: Boolean) {
    val send = state.eventSink
    Section(stringResource(Res.string.goal_mark_subject_label)) {
        ChoiceRow(
            state.subjects.map { state.subjectName(it).string() }.toImmutableList(),
            state.subjects.indexOf(state.subject),
            state.canChangeKind && enabled,
        ) {
            send(NewGoalEvent.SubjectChosen(state.subjects[it]))
        }
    }
    if (state.showsSegment) {
        Section(
            stringResource(Res.string.goal_mark_segment_label),
            help = if (state.showsNoSegments) stringResource(Res.string.goal_mark_segments_empty) else null,
        ) {
            when (val shown = ContentShown.of(state.segmentsContent, UiError.Kind.LoadStarredSegments)) {
                ContentShown.Progress -> AppProgressIndicator(Modifier.testTag(TestTags.LOADING), small = true)
                is ContentShown.Failure ->
                    ErrorRetryRow(shown.error, { send(NewGoalEvent.RetrySegments) }, Modifier.testTag(TestTags.LOAD_ERROR))
                is ContentShown.Content -> Unit
            }
            if (state.segments.isNotEmpty()) {
                AppMenuChip(
                    label = state.segmentShown.string(),
                    selected = state.segment != null,
                    items =
                        state.segments
                            .map { AppMenuItem(it.name, checked = it.uri == state.segment?.uri) { send(NewGoalEvent.SegmentChosen(it)) } }
                            .toImmutableList(),
                )
            }
        }
    }
    if (state.showsDistance) {
        Section(stringResource(Res.string.goal_mark_distance_label)) {
            val names = state.distances.map { state.distanceName(it).string() }
            AppMenuChip(
                label = state.distanceName(state.distance).string(),
                selected = true,
                items =
                    state.distances
                        .mapIndexed { index, meters ->
                            AppMenuItem(names[index], checked = meters == state.distance) { send(NewGoalEvent.DistanceChosen(meters)) }
                        }
                        .toImmutableList(),
            )
        }
    }
}

/** A volume or sessions goal: repeating every week, month or year, or once between two dates. */
@Composable
private fun SpanFields(state: NewGoalState, enabled: Boolean) {
    val send = state.eventSink
    Section(stringResource(Res.string.goal_span_label)) {
        val spans = GoalSpan.entries
        ChoiceRow(
            persistentListOf(stringResource(Res.string.goal_span_repeating), stringResource(Res.string.goal_span_once)),
            spans.indexOf(state.span),
            enabled,
        ) {
            send(NewGoalEvent.SpanChosen(spans[it]))
        }
        if (state.span == GoalSpan.Repeating) {
            Text(
                stringResource(Res.string.goal_every_label),
                style = MaterialTheme.typography.labelMedium,
            )
            ChoiceRow(
                state.everyOptions.map { state.everyName(it).string() }.toImmutableList(),
                state.everyOptions.indexOf(state.every),
                enabled,
            ) {
                send(NewGoalEvent.EveryChosen(state.everyOptions[it]))
            }
        } else {
            DateRow(stringResource(Res.string.goal_start_label), state.start, enabled) { send(NewGoalEvent.StartChanged(it)) }
            DateRow(stringResource(Res.string.goal_end_label), state.end, enabled) { send(NewGoalEvent.EndChanged(it)) }
        }
    }
}

/** An event: its date, and an optional distance and target time. */
@Composable
private fun EventFields(state: NewGoalState, enabled: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(EditFormCardGap)) {
        DateRow(stringResource(Res.string.goal_event_date_label), state.eventDate, enabled) {
            state.eventSink(NewGoalEvent.EventDateChanged(it))
        }
        AppTextField(
            state.eventDistance,
            Modifier.fillMaxWidth(),
            label = stringResource(Res.string.goal_event_distance_label),
            enabled = enabled,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        AppTextField(
            state.eventTime,
            Modifier.fillMaxWidth(),
            label = stringResource(Res.string.goal_event_time_label),
            enabled = enabled,
            lineLimits = TextFieldLineLimits.SingleLine,
        )
    }
}

/** A form section: its heading, optional help under it, then its fields. */
@Composable
internal fun Section(title: String, help: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppSectionHeader(title, help = help, inset = 0.dp)
        content()
    }
}

@Composable
internal fun ChoiceRow(labels: ImmutableList<String>, selected: Int, enabled: Boolean, onSelect: (Int) -> Unit) {
    AppChoiceRow(labels, selected.coerceAtLeast(0), onSelect, Modifier.fillMaxWidth(), enabled = enabled)
}

/** A date with its label, and Choose a date opening the calendar. */
@Composable
internal fun DateRow(label: String, date: LocalDate?, enabled: Boolean, onPick: (LocalDate?) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(
                date?.let { DateText.of(it).string() } ?: "—",
                style = MaterialTheme.typography.bodyLarge,
                color = if (date == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
        }
        AppTextButton(onClick = { picking = true }, Modifier.flushEnd(), enabled = enabled) {
            Text(stringResource(Res.string.goal_choose_date))
        }
    }
    if (picking) {
        AppDatePickerDialog(
            initialSelectedDateMillis = date?.toPickerMillis(),
            selectableDates = remember { DateBounds() },
            onConfirm = { millis ->
                onPick(millis?.let(::pickedDate))
                picking = false
            },
            onDismiss = { picking = false },
        )
    }
}
