package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable

/**
 * Tells Android the app is fully drawn once [predicate] holds, so the app's startup time (time to full display) runs to the screen the
 * athlete opened it for rather than its first frame. A no-op elsewhere, and on Android outside an activity (previews, screenshot tests).
 */
@Composable expect fun ReportDrawnWhen(predicate: () -> Boolean)
