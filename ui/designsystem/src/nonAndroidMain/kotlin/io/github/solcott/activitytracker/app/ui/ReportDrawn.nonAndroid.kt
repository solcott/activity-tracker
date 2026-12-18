package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable

/** No startup metric to report to. */
@Composable actual fun ReportDrawnWhen(predicate: () -> Boolean) = Unit
