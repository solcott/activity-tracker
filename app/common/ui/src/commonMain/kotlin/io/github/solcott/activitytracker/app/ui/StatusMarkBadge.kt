package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.StatusBadge

/** A [StatusMark] as a status badge: its words, its kind's icon, and the error tint when it is an alert. iOS draws `StatusBadge(mark:)`. */
@Composable
fun StatusBadge(mark: StatusMark, modifier: Modifier = Modifier) {
    StatusBadge(mark.text.string(), mark.kind.icon(), modifier, alert = mark.alert)
}

/**
 * Each state's icon: a clock for a wait or a moved time, a cross, two people for a full event, an archive box, a check, a no-entry sign, the closed sign.
 */
fun StatusKind.icon(): AppIcon =
    when (this) {
        StatusKind.Pending,
        StatusKind.TimeChanged -> AppIcon.Schedule
        StatusKind.Cancelled -> AppIcon.Close
        StatusKind.Full -> AppIcon.People
        StatusKind.Retired -> AppIcon.Archive
        StatusKind.Open -> AppIcon.Check
        StatusKind.Banned -> AppIcon.Block
        StatusKind.Closed -> AppIcon.Closed
    }
