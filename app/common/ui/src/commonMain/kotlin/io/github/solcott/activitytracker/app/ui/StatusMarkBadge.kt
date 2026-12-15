package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.StatusBadge
import kotlinx.collections.immutable.ImmutableList

/** A [StatusMark] as a status badge: its words, its kind's icon, and the error tint when it is an alert. iOS draws `StatusBadge(mark:)`. */
@Composable
fun StatusBadge(mark: StatusMark, modifier: Modifier = Modifier, onPanel: Color? = null) {
    StatusBadge(mark.text.string(), mark.kind.icon(), modifier, alert = mark.alert, onPanel = onPanel)
}

/**
 * Each state's icon: a clock for a wait or a moved time, a cross, two people for a full event, an archive box, a check, a no-entry sign,
 * the closed sign, a warning triangle, a race's live dot.
 */
fun StatusKind.icon(): AppIcon =
    when (this) {
        StatusKind.Pending,
        StatusKind.TimeChanged,
        StatusKind.Proposed -> AppIcon.Schedule
        StatusKind.Cancelled -> AppIcon.Close
        StatusKind.Full -> AppIcon.People
        StatusKind.Retired,
        StatusKind.Duplicate,
        StatusKind.Archived -> AppIcon.Archive
        StatusKind.Open -> AppIcon.Check
        StatusKind.Banned -> AppIcon.Block
        StatusKind.Closed -> AppIcon.Closed
        StatusKind.Advisory -> AppIcon.Warning
        StatusKind.Live -> AppIcon.Live
    }

/** [marks] as status badges in a row that wraps (an event's Cancelled, Time changed and Full); nothing when there are none. */
@Composable
fun StatusBadges(marks: ImmutableList<StatusMark>, modifier: Modifier = Modifier) {
    if (marks.isEmpty()) return
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        marks.forEach { StatusBadge(it) }
    }
}
