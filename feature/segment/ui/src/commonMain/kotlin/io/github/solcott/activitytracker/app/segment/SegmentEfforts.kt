package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.mapSheetLead
import io.github.solcott.activitytracker.app.ui.string

/**
 * The viewer's efforts, fastest first, ending with their time goal here or Set a time goal (goals/goal-marks), or on a snowmobile segment
 * with the line saying its rides aren't ranked, or on an unranked lap track the line saying why (segments/lap-tracks); nothing on a sled
 * run.
 */
internal fun LazyListScope.efforts(state: SegmentState) {
    if (!state.showsEfforts) return
    // Over the efforts' rows, whose text starts at the list's edge, with more room above it than under it.
    item { AppSectionHeader(state.effortsHeading.string(), Modifier.padding(top = 8.dp), inset = 0.dp) }
    if (state.saysNoEfforts) {
        item {
            Text(
                SegmentPageTexts.noEfforts.string(),
                Modifier.mapSheetLead(!state.showsBoards),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    itemsIndexed(state.efforts, key = { _, row -> "${row.activity.value} ${row.startOffset}" }) { index, effort ->
        Column(Modifier.mapSheetLead(index == 0 && !state.showsBoards)) {
            EffortRow(
                effort,
                EffortTexts.date(effort).string(),
                EffortTexts.marksOnSegment(effort),
                onClick = { state.eventSink(SegmentEvent.OpenActivity(effort.activity)) },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
    if (state.endsUnranked) {
        item(key = "unranked") {
            Text(
                state.unrankedNote(LocalUnitSystem.current)?.string().orEmpty(),
                Modifier.mapSheetLead(state.efforts.isEmpty() && !state.showsBoards),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    state.timeGoal?.let { goal ->
        item(key = "time-goal") { AppListRow(goal.line.string(), onClick = { state.eventSink(SegmentEvent.TimeGoal) }) }
    }
}
