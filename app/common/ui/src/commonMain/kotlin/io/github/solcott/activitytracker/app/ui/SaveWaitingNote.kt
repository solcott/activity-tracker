package io.github.solcott.activitytracker.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.solcott.activitytracker.app.text.AppText

/** That a page's last save is still waiting to upload (data/outbox): [text], muted, as a form's other notes. */
@Composable
fun SaveWaitingNote(text: AppText, modifier: Modifier = Modifier) {
    Text(text.string(), modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
