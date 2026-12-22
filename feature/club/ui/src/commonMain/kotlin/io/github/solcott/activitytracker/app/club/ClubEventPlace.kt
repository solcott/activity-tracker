package io.github.solcott.activitytracker.app.club

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.club_event_directions
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import org.jetbrains.compose.resources.stringResource

/**
 * Where the event is: the meeting point opening directions, with the place written under it, or the place alone when another app gave only
 * that; nothing when it has neither.
 */
@Composable
internal fun PlaceRow(state: ClubEventState, event: ClubEventView) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val uris = LocalUriHandler.current
    val point = event.meetingPoint
    val url = state.directionsUrl
    val place = event.place
    if (point != null && url != null) {
        val label = stringResource(Res.string.club_event_directions)
        AppItemRow(
            title = { Text(point.name ?: ClubEventTexts.meetHere.string(), style = MaterialTheme.typography.bodyLarge) },
            onClick = { uris.openUri(url) },
            placement = HighlightPlacement.Bleed,
            leading = { PlatformIcon(AppIcon.Place, label, size = 20.dp, tint = muted) },
            lines = { place?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = muted) } },
        )
    } else if (place != null) {
        AppItemRow(
            title = { Text(place, style = MaterialTheme.typography.bodyLarge) },
            placement = HighlightPlacement.Bleed,
            leading = { PlatformIcon(AppIcon.Place, null, size = 20.dp, tint = muted) },
        )
    }
}
