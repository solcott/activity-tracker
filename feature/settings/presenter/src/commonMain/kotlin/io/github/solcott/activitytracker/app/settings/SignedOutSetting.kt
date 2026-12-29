package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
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
    private val setting: OwnProfileSetting<Boolean>,
) {
    /** Whether Public activities and posts show to people who aren't signed in; null while unknown (not read yet, or unreadable). */
    val shown: Boolean?
        get() = setting.current

    val saving: Boolean
        get() = setting.saving

    /** Reads the setting again; false when it can't be read now. No profile record yet reads as shown, the default. */
    internal suspend fun read(): Boolean = setting.read { profiles.ownProfileRecord()?.hideWhenSignedOut != true }

    fun set(shown: Boolean) = setting.save(shown) { profiles.saveSignedOutShown(shown) }
}

@Composable
internal fun rememberSignedOutSetting(profiles: ProfileRepository, flights: SingleFlight, onError: (UiError?) -> Unit): SignedOutSetting {
    val setting = remember(flights) { OwnProfileSetting<Boolean>("signedOutShown", flights, onError) }
    return remember(profiles, setting) { SignedOutSetting(profiles, setting) }
}
