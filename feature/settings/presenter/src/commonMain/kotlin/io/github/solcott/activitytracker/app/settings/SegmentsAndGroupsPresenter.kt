package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.segments.GroupPrefsRepository
import io.github.solcott.activitytracker.data.segments.LeaderboardBracketsRepository
import io.github.solcott.activitytracker.data.segments.SegmentPrefsRepository
import kotlinx.coroutines.flow.combine

@CircuitInject(SegmentsAndGroupsScreen::class, SessionScope::class)
@Composable
fun SegmentsAndGroupsPresenter(
    navigator: Navigator,
    segmentPrefs: SegmentPrefsRepository,
    leaderboardBrackets: LeaderboardBracketsRepository,
    groupPrefs: GroupPrefsRepository,
): SegmentsAndGroupsState {
    var error by remember { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()
    val segments = rememberSegmentMatchingSetting(segmentPrefs, leaderboardBrackets, flights) { error = it }
    val groups = rememberGroupActivitiesSetting(groupPrefs, flights) { error = it }
    val read = rememberSettingsRead(segments::read, groups::read)
    val saveWaiting by
        remember(segmentPrefs, leaderboardBrackets) { combine(segmentPrefs.waiting, leaderboardBrackets.waiting) { a, b -> a || b } }
            .collectAsState(false)
    return segmentsAndGroupsState(segments, groups, error, saveWaiting) { event ->
            when (event) {
                SegmentsAndGroupsEvent.Back -> navigator.pop()
                SegmentsAndGroupsEvent.Retry -> read.retry()
                is SegmentsAndGroupsEvent.SegmentSettingEvent -> segments.onEvent(event)
                is SegmentsAndGroupsEvent.GroupActivitiesChanged -> groups.set(event.choice)
            }
        }
        .copy(readError = read.error)
}

/** The page's state from its holders, as Settings' search reads its switches and choice too. */
internal fun segmentsAndGroupsState(
    segments: SegmentMatchingSetting,
    groups: GroupActivitiesSetting,
    error: UiError?,
    saveWaiting: Boolean = false,
    eventSink: (SegmentsAndGroupsEvent) -> Unit = {},
): SegmentsAndGroupsState =
    SegmentsAndGroupsState(
        error = error,
        segmentMatching = segments.matching,
        canUseSegments = segments.canUse,
        savingSegments = segments.saving,
        showOnLeaderboards = segments.shownOnLeaderboards,
        savingLeaderboards = segments.savingLeaderboards,
        bracketBoards = segments.bracketBoards,
        canUseBracketBoards = segments.canUseBracketBoards,
        savingBracketBoards = segments.savingBracketBoards,
        groupActivities = groups.choice,
        canUseGroups = groups.canUse,
        savingGroups = groups.saving,
        saveWaiting = saveWaiting,
        eventSink = eventSink,
    )
