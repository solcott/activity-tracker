package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.MarkBadge
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.ImmutableList

/**
 * An effort's [marks] under its name (segments/segment-efforts, DESIGN.md "Small badges"), wrapping when they don't fit: a PR's badge, then
 * the time gained and the leaderboard place as words, a top 3 place after a medal. Each is read by its spoken words. Nothing for none.
 */
@Composable
fun EffortMarks(marks: ImmutableList<EffortMark>, modifier: Modifier = Modifier) {
    if (marks.isEmpty()) return
    FlowRow(
        modifier.padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        marks.forEach { mark ->
            val spoken = mark.spoken.string()
            val said = Modifier.clearAndSetSemantics { contentDescription = spoken }
            when (mark.kind) {
                EffortMarkKind.Solid -> MarkBadge(mark.text.string(), said, icon = AppIcon.Trophy, solid = true)
                EffortMarkKind.Quiet -> MarkBadge(mark.text.string(), said, icon = AppIcon.Trophy)
                EffortMarkKind.Muted ->
                    Text(
                        mark.text.string(),
                        said,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                EffortMarkKind.Place,
                EffortMarkKind.Podium ->
                    Row(said, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (mark.kind == EffortMarkKind.Podium) {
                            PlatformIcon(AppIcon.Medal, null, size = 14.dp, tint = MaterialTheme.colorScheme.tertiary)
                        }
                        Text(mark.text.string(), style = MaterialTheme.typography.labelMedium)
                    }
            }
        }
    }
}
