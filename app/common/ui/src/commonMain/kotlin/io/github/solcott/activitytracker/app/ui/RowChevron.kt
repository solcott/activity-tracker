package io.github.solcott.activitytracker.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon

/** The ink-muted chevron of a row that opens a page. */
@Composable
fun RowChevron() {
    PlatformIcon(AppIcon.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}
