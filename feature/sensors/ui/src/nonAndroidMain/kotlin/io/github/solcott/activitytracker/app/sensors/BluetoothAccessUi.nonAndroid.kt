package io.github.solcott.activitytracker.app.sensors

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable

/** Desktop and web read no sensors (their hub is unsupported), so nothing is asked. */
@Composable actual fun rememberBluetoothRequest(onAnswer: () -> Unit): () -> Unit = onAnswer

@Composable @ReadOnlyComposable actual fun rememberOpenBluetoothSettings(notice: BluetoothNotice): (() -> Unit)? = null
