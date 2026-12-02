package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList

/**
 * One option of an [AppChoiceList]: its [key] (what choosing it sends), its [title], and a [description] of what it means (Followers:
 * "People who follow you"). An option that can't be chosen now gives its [unavailable] reason, shown under the description.
 */
@Immutable data class AppChoice(val key: String, val title: String, val description: String? = null, val unavailable: String? = null)

/**
 * The choices of an open strip (DESIGN.md "Choices in a strip"): one row per option, a radio, its title and its line, the current one
 * ([selected], a [AppChoice.key]) marked. The whole row is the target and reads as one radio button, and labels and lines wrap freely. An
 * unavailable option is dimmed and says why; every option is while [enabled] is false. The rows sit in a strip's body, their highlight
 * bleeding past it as a row beside other content does ([HighlightPlacement.Bleed]).
 */
@Composable
fun AppChoiceList(
    choices: ImmutableList<AppChoice>,
    selected: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(modifier.fillMaxWidth().selectableGroup()) {
        for (choice in choices) {
            val available = enabled && choice.unavailable == null
            val isSelected = choice.key == selected
            Row(
                Modifier.fillMaxWidth()
                    .highlight(placement = HighlightPlacement.Bleed)
                    .selectable(isSelected, enabled = available, role = Role.RadioButton, onClick = { onSelect(choice.key) })
                    .highlightInset(clickable = available, placement = HighlightPlacement.Bleed)
                    .alpha(if (available) 1f else DISABLED_ALPHA),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                RadioButton(isSelected, onClick = null, enabled = available)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(choice.title, style = MaterialTheme.typography.bodyLarge)
                    val muted = MaterialTheme.colorScheme.onSurfaceVariant
                    choice.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = muted) }
                    choice.unavailable?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = muted) }
                }
            }
        }
    }
}

private const val DISABLED_ALPHA = 0.38f
