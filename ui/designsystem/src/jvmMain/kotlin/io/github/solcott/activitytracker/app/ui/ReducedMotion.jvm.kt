package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable

// The JVM has no portable reduce-motion setting to read.
@Composable @ReadOnlyComposable actual fun platformReducesMotion(): Boolean = false
