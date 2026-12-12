@file:OptIn(ExperimentalWasmJsInterop::class)

package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable

private fun prefersReducedMotion(): Boolean = js("window.matchMedia('(prefers-reduced-motion: reduce)').matches === true")

@Composable @ReadOnlyComposable actual fun platformReducesMotion(): Boolean = prefersReducedMotion()
