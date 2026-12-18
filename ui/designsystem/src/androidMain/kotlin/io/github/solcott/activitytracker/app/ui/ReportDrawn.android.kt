package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable

@Composable actual fun ReportDrawnWhen(predicate: () -> Boolean) = androidx.activity.compose.ReportDrawnWhen(predicate)
