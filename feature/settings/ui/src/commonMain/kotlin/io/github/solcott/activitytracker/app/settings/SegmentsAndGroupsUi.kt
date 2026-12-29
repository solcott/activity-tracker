package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.ErrorRetryRow
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.adaptive.AppExplanationGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.settings_groups_heading
import io.github.solcott.activitytracker.composeApp.resources.settings_segments_and_groups
import io.github.solcott.activitytracker.composeApp.resources.settings_segments_brackets
import io.github.solcott.activitytracker.composeApp.resources.settings_segments_heading
import io.github.solcott.activitytracker.composeApp.resources.settings_segments_leaderboards
import io.github.solcott.activitytracker.composeApp.resources.settings_segments_matching
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.segments.GroupChoice
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Segment matching and its leaderboard choices, then activity grouping (ui/settings-layout): each switch says what it does in one line with
 * More, and grouping is a strip opening to its three choices, each with what it means. Sign-in-again and saving notes stand in for the
 * lines while they apply.
 */
@CircuitInject(SegmentsAndGroupsScreen::class, SessionScope::class)
@Composable
fun SegmentsAndGroupsUi(state: SegmentsAndGroupsState, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = stringResource(Res.string.settings_segments_and_groups),
                onBack = { state.eventSink(SegmentsAndGroupsEvent.Back) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.saveWaiting) SaveWaitingNote()
            state.readError?.let { ErrorRetryRow(it, { state.eventSink(SegmentsAndGroupsEvent.Retry) }) }
            SegmentMatching(state)
            GroupActivities(state)
            state.error?.let { ErrorText(it) }
        }
    }
}

/**
 * Whether a copy of each route without the privacy zones goes to the AppView, so it can find segments, and while it does whether the
 * athlete shows on segment leaderboards and on age, weight and gender boards.
 */
@Composable
private fun SegmentMatching(state: SegmentsAndGroupsState, modifier: Modifier = Modifier) {
    val note = SettingsTexts.segmentsStatus(state)
    // One More for the group's switches (ui/card-pages).
    SettingsGroup(stringResource(Res.string.settings_segments_heading), modifier, first = true) {
        AppExplanationGroup { SegmentSwitches(state, note) }
    }
}

/** The Segments card's switches: matching, and while it's on the leaderboard and bracket-board choices it offers. */
@Composable
private fun SegmentSwitches(state: SegmentsAndGroupsState, note: AppText?) {
    SettingSwitch(
        stringResource(Res.string.settings_segments_matching),
        state.segmentMatching == true,
        state.canChangeMatching,
        { state.eventSink(SegmentsAndGroupsEvent.SegmentMatchingChanged(it)) },
        SettingsTexts.matchingExplanation,
        note,
    )
    val shown = state.showOnLeaderboards
    if (state.offersLeaderboards && shown != null) {
        AppStripDivider()
        SettingSwitch(
            stringResource(Res.string.settings_segments_leaderboards),
            shown,
            state.canChangeLeaderboards,
            { state.eventSink(SegmentsAndGroupsEvent.LeaderboardsChanged(it)) },
            SettingsTexts.leaderboardsExplanation,
            note = null,
        )
    }
    val brackets = state.bracketBoards
    if (state.offersBracketBoards && brackets != null) {
        AppStripDivider()
        SettingSwitch(
            stringResource(Res.string.settings_segments_brackets),
            brackets,
            state.canChangeBracketBoards,
            { state.eventSink(SegmentsAndGroupsEvent.BracketBoardsChanged(it)) },
            SettingsTexts.bracketsExplanation,
            note = null,
        )
    }
}

/** Whose activities the athlete's may be grouped with (feed/group-activities): a strip opening to off, people they follow, or anyone. */
@Composable
private fun GroupActivities(state: SegmentsAndGroupsState, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    val shown = state.groupOptions.first { it.choice == state.shownGroupChoice }
    SettingsGroup(null, modifier) {
        ChoiceStrip(
            stringResource(Res.string.settings_groups_heading),
            shown.label.string(),
            SettingsTexts.groupOptions(state).toImmutableList(),
            state.shownGroupChoice.name,
            state.canChangeGroups,
            isOpen = open,
            onToggle = { open = !open },
            onSelect = { key -> state.eventSink(SegmentsAndGroupsEvent.GroupActivitiesChanged(GroupChoice.valueOf(key))) },
        )
        SettingNote(SettingsTexts.groupsExplanation, SettingsTexts.groupsStatus(state))
    }
}
