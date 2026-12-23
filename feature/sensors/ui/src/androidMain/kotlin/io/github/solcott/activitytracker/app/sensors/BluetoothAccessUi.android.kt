package io.github.solcott.activitytracker.app.sensors

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext
import io.github.solcott.activitytracker.app.record.rememberOpenAppSettings

/** Android 12+ asks for the scan and connect permissions; the scan never locates the athlete (`neverForLocation` in the manifest). */
@Composable
actual fun rememberBluetoothRequest(onAnswer: () -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onAnswer() }
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            launcher.launch(arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT))
        } else {
            onAnswer()
        }
    }
}

@Composable
@ReadOnlyComposable
actual fun rememberOpenBluetoothSettings(notice: BluetoothNotice): (() -> Unit)? {
    val context = LocalContext.current
    val openAppSettings = rememberOpenAppSettings()
    return when (notice) {
        BluetoothNotice.Off -> {
            { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        BluetoothNotice.NotAllowed -> openAppSettings
    }
}
