package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable

/** Desktop and web have no GPS recording (see UnsupportedLocationTracker), so the record screen is never reached. */
@Composable actual fun rememberLocationPermissionRequest(onResult: (granted: Boolean) -> Unit): () -> Unit = { onResult(false) }

@Composable @ReadOnlyComposable actual fun rememberCanAskForLocation(): () -> Boolean = { false }

@Composable @ReadOnlyComposable actual fun rememberOpenAppSettings(): () -> Unit = {}
