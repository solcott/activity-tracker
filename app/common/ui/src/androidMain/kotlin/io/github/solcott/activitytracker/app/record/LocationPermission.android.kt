package io.github.solcott.activitytracker.app.record

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext

/**
 * Asks for location while in use, and on Android 13+ for notifications too, so the recording's notification shows (record/gps-recording).
 * Only location decides the result: a recording goes on without its notification.
 */
@Composable
actual fun rememberLocationPermissionRequest(onResult: (granted: Boolean) -> Unit): () -> Unit {
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            onResult(grants[Manifest.permission.ACCESS_FINE_LOCATION] == true)
        }
    val permissions =
        listOfNotNull(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU },
        )
    return { launcher.launch(permissions.toTypedArray()) }
}

/** Android offers a rationale only between a first refusal and the one after which it stops asking. */
@Composable
@ReadOnlyComposable
actual fun rememberCanAskForLocation(): () -> Boolean {
    val activity = LocalActivity.current
    return { activity?.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) == true }
}

@Composable
@ReadOnlyComposable
actual fun rememberOpenAppSettings(): () -> Unit {
    val context = LocalContext.current
    return {
        val page = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        context.startActivity(page.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
