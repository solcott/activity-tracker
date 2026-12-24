package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.visibility.VisibilityFields

/**
 * The [choices] of who sees an activity, and [gap] under them whom its description mentions that the one chosen leaves out ("You mention
 * Dana, who won't see it."; feed/activity-visibility): muted, since nothing is wrong, and read out as it comes with a choice. Nothing while
 * they all may.
 */
@Composable
fun UnseenMentionsUnder(fields: VisibilityFields, gap: Dp, modifier: Modifier = Modifier, choices: @Composable () -> Unit) {
    val line = fields.unseenMentions?.string()
    Column(modifier) {
        choices()
        // There before the line is, so a screen reader hears the first one too: a dot that takes no room until then.
        Box(
            (if (line != null) Modifier.padding(top = gap) else Modifier.noRoom()).semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = line.orEmpty()
            },
        ) {
            if (line == null) Box(Modifier.size(1.dp))
            else Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Drawn where it is, and counted as no height. */
private fun Modifier.noRoom() = layout { content, constraints ->
    val placed = content.measure(constraints)
    layout(placed.width, 0) { placed.place(0, 0) }
}
