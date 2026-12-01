package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The heading of a group: a card of rows (About, Details), a list's section (Settings), or a run of cards (Segments). It always sits
 * outside, above what it names, as iOS's grouped lists put a section's header. A title that names a card itself (a metric card, a strip
 * that opens, a prompt with its own buttons) stays inside that card instead, as its first line.
 *
 * Drawn one way everywhere: [title] in `titleSmall` and the plain text colour (the brand's violet stays on actions, selection and focus),
 * with [help], one line or two saying what the group is, under it. [trailing] holds a count or a small action at the end of the title's
 * line. [inset] lines the text up with what follows: 16dp, the text of a card's content and of a list's rows; 0dp over controls in a padded
 * column. A note about the whole group goes under it with [AppSectionFooter].
 */
@Composable
fun AppSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    help: String? = null,
    inset: Dp = AppSectionInset,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth().padding(start = inset, end = inset, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                title,
                Modifier.weight(1f).semantics { heading() },
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleSmall,
            )
            trailing?.invoke(this)
        }
        help?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
    }
}

/** A note under a group ([AppSectionHeader]'s), inset as its heading is: who sees the group, why a value is what it is. */
@Composable
fun AppSectionFooter(text: String, modifier: Modifier = Modifier, inset: Dp = AppSectionInset) {
    Text(
        text,
        modifier.fillMaxWidth().padding(horizontal = inset),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}

/** Where a section's heading and footer start: the text of a card's content and of a list's rows. */
val AppSectionInset: Dp = 16.dp
