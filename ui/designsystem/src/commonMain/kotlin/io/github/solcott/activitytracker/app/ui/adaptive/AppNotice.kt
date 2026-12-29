package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Why the athlete is on this page (DESIGN.md "Notices"): a filled tile with a semibold [title] and one [line] in ink, with More opening
 * [more] in place ([AppExplanation]), and an optional [action] under it (Sign in again). It takes the place of the page's intro, so the
 * field and the main action never move. A notice is never in the error colour: a failure shows under what failed, in the error colour.
 */
@Composable
fun AppNotice(
    title: String,
    line: String,
    modifier: Modifier = Modifier,
    more: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    AppTile(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                title,
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            AppExplanation(
                line,
                more = more,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
            )
            action?.invoke()
        }
    }
}
