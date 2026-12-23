package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable

/** Returns a launcher that requests location permission and reports whether it was granted. */
@Composable expect fun rememberLocationPermissionRequest(onResult: (granted: Boolean) -> Unit): () -> Unit

/**
 * Whether the location prompt would show again, asked once it was refused: false when the system now answers for the athlete, so only its
 * Settings can allow location.
 */
@Composable @ReadOnlyComposable expect fun rememberCanAskForLocation(): () -> Boolean

/** Opens the app's page in the system's Settings, where its permissions are. */
@Composable @ReadOnlyComposable expect fun rememberOpenAppSettings(): () -> Unit
