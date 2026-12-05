package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset

/**
 * The club event an activity is linked to (clubs/club-events, design "Activity page"): a muted line under the author, "Lone Peak Riders ·
 * Saturday dawn patrol", the club's name opening the club and the event's opening the event; nothing for an activity linked to none the
 * viewer may see.
 */
@Composable
internal fun ClubEventLine(state: ActivityDetailPage, modifier: Modifier = Modifier) {
    val linked = state.activity.clubEvent ?: return
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val style = MaterialTheme.typography.labelLarge
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            linked.clubName,
            Modifier.highlight(placement = HighlightPlacement.Bleed)
                .clickable(role = Role.Button) { state.eventSink(ActivityDetailEvent.OpenClubOfEvent) }
                .highlightInset(compact = true),
            style = style,
            color = muted,
            maxLines = 1,
        )
        Text("·", Modifier.padding(horizontal = 2.dp), style = style, color = muted)
        Text(
            linked.name,
            Modifier.weight(1f, fill = false)
                .highlight(placement = HighlightPlacement.Bleed)
                .clickable(role = Role.Button) { state.eventSink(ActivityDetailEvent.OpenClubEvent) }
                .highlightInset(compact = true),
            style = style,
            color = muted,
            maxLines = 1,
        )
    }
}
