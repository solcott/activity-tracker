package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.profile.ProfileRepository

/**
 * Settings' "Show to people who aren't signed in" switch (profile/signed-out-visibility): read from the athlete's own profile record (with
 * what is queued laid over it) on opening, and saved through the outbox as soon as it's flipped. It shows the saved setting, so a failed
 * save leaves it as it was.
 */
@Stable
class SignedOutSetting
internal constructor(
    private val profiles: ProfileRepository,
    private val current: MutableState<Boolean?>,
    private val flights: SingleFlight,
    private val onError: (UiError?) -> Unit,
) {
    /** Whether Public activities and posts show to people who aren't signed in; null while unknown (not read yet, or unreadable). */
    val shown: Boolean?
        get() = current.value

    val saving: Boolean
        get() = flights.isRunning(KEY)

    fun set(shown: Boolean) {
        if (shown == current.value) return
        onError(null)
        flights.launchAction(KEY, UiError.Kind.SaveSettings, onError) {
            profiles.saveSignedOutShown(shown)
            current.value = shown
        }
    }

    private companion object {
        const val KEY = "signedOutShown"
    }
}

@Composable
internal fun rememberSignedOutSetting(profiles: ProfileRepository, flights: SingleFlight, onError: (UiError?) -> Unit): SignedOutSetting {
    val current = remember { mutableStateOf<Boolean?>(null) }
    // No profile record yet reads as shown, the default.
    LaunchedEffect(Unit) { current.value = runSuspendCatching { profiles.ownProfileRecord()?.hideWhenSignedOut != true }.getOrNull() }
    return remember(profiles, flights) { SignedOutSetting(profiles, current, flights, onError) }
}
