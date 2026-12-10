package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * The last row of a card whose list the athlete grows (DESIGN.md "Create actions"): the add icon and [label] in violet, an action, with an
 * optional muted [help] line under the label when the row needs one (what Add a sport does). It fills the card as a card row. iOS draws
 * `AddRow`.
 */
@Composable
fun AppAddRow(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, help: String? = null, enabled: Boolean = true) {
    val color = MaterialTheme.colorScheme.primary
    Row(
        modifier
            .fillMaxWidth()
            .highlight(placement = HighlightPlacement.Fill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .highlightInset(placement = HighlightPlacement.Fill),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        // The plus stays beside its label, the help wrapping under it.
        verticalAlignment = if (help == null) Alignment.CenterVertically else Alignment.Top,
    ) {
        PlatformIcon(AppIcon.Add, null, tint = color)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = color)
            help?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
