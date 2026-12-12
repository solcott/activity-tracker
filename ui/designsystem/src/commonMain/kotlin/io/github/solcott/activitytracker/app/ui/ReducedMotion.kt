package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

/** Whether motion is reduced, when a preview or test fixes it; `null` follows the device ([platformReducesMotion]). */
val LocalReducedMotion = staticCompositionLocalOf<Boolean?> { null }

/** Whether the viewer asked for less motion: [LocalReducedMotion] when set, else the device's setting. */
@Composable @ReadOnlyComposable fun reducesMotion(): Boolean = LocalReducedMotion.current ?: platformReducesMotion()

/** The device's reduce-motion setting where it has one: the browser's `prefers-reduced-motion`, Android's animator scale at 0. */
@Composable @ReadOnlyComposable expect fun platformReducesMotion(): Boolean
