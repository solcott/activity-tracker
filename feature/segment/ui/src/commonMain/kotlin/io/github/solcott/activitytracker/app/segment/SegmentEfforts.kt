package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.PlaceFirstTop
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.mapSheetLead
import io.github.solcott.activitytracker.app.ui.string

/**
 * The viewer's efforts, fastest first, ending with their time goal here or Set a time goal (goals/goal-marks), or on a snowmobile segment
 * with the line saying its rides aren't ranked, or on an unranked lap track the line saying why (segments/lap-tracks); nothing on a sled
 * run.
 */
internal fun LazyListScope.efforts(state: SegmentState) {
    if (!state.showsEfforts) return
    item {
        AppGroupHeader(state.effortsHeading.string(), top = if (state.showsBoards) PageRhythm.SectionGap else PlaceFirstTop, inset = 0.dp)
    }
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
        AppGroupRow(first = index == 0, Modifier.mapSheetLead(index == 0 && !state.showsBoards), inset = 0.dp) {
            EffortRow(
                effort,
                EffortTexts.date(effort).string(),
                EffortTexts.marksOnSegment(effort),
                onClick = { state.eventSink(SegmentEvent.OpenActivity(effort.activity)) },
            )
        }
    }
    if (state.endsUnranked) {
        item(key = "unranked") {
            Text(
                state.unrankedNote(LocalUnitSystem.current)?.string().orEmpty(),
                Modifier.mapSheetLead(state.efforts.isEmpty() && !state.showsBoards).padding(top = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    state.timeGoal?.let { goal ->
        item(key = "time-goal") {
            AppGroupRow(first = state.efforts.isEmpty(), inset = 0.dp) {
                AppListRow(
                    goal.line.string(),
                    onClick = { state.eventSink(SegmentEvent.TimeGoal) },
                    placement = HighlightPlacement.Fill,
                )
            }
        }
    }
}
