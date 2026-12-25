package io.github.solcott.activitytracker.app.record

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Asks for location while in use, and on Android 13+ for notifications too, so the recording's notification shows (record/gps-recording).
 * Only location decides the result: a recording goes on without its notification.
 */
@Composable
actual fun rememberLocationPermissionRequest(onResult: (granted: Boolean) -> Unit): () -> Unit {
    val activity = LocalActivity.current
    val context = LocalContext.current
    val answers = remember(context) { LocationAnswers(context) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
            val rationale = activity?.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) == true
            answers.add(granted, rationale)
            onResult(granted)
        }
    val permissions =
        listOfNotNull(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU },
        )
    return { launcher.launch(permissions.toTypedArray()) }
}

/** As the latest answer to [rememberLocationPermissionRequest] left it ([LocationAnswers]). */
@Composable
@ReadOnlyComposable
actual fun rememberCanAskForLocation(): () -> Boolean {
    val context = LocalContext.current
    return { !LocationAnswers(context).spent }
}

/**
 * How the location prompt was answered on this device, kept because Android doesn't say when it has stopped asking. It offers a rationale
 * only between a first refusal and the one after which it stops, so an answer without one is either that last refusal or a prompt closed
 * before any refusal, which shows again. Only an answer that follows another without a grant is taken for the last: a prompt closed twice
 * counts too, since Start would do nothing if the system had in fact stopped asking.
 */
private class LocationAnswers(context: Context) {
    private val kept = context.getSharedPreferences("location_prompt", Context.MODE_PRIVATE)

    /** Whether the system now answers for the athlete, so only Settings can allow location. */
    val spent: Boolean
        get() = kept.getBoolean(SPENT, false)

    fun add(granted: Boolean, rationale: Boolean) {
        val last = !granted && !rationale && kept.getBoolean(NOT_GRANTED, false)
        kept.edit().putBoolean(NOT_GRANTED, !granted).putBoolean(SPENT, last).apply()
    }

    private companion object {
        const val NOT_GRANTED = "not_granted"
        const val SPENT = "spent"
    }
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
