package io.github.solcott.activitytracker.app.sensors

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable

/**
 * Asks the platform for Bluetooth where the UI must (Android's scan and connect permissions), then calls [onAnswer] whatever the answer;
 * elsewhere it calls [onAnswer] at once (iOS asks by itself when the scan starts).
 */
@Composable expect fun rememberBluetoothRequest(onAnswer: () -> Unit): () -> Unit

/** Opens the system's settings for the app (Bluetooth refused) or for Bluetooth (turned off), where the platform can. */
@Composable @ReadOnlyComposable expect fun rememberOpenBluetoothSettings(notice: BluetoothNotice): (() -> Unit)?
