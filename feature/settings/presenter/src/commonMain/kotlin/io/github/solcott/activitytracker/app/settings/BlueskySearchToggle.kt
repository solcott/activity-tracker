package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.data.auth.BlueskySearchSetting

/**
 * Settings' "Search Bluesky when signing in" switch (auth/handle-typeahead): this device's choice, the one the login screen's offer sets,
 * changed at once with nothing to save.
 */
@Stable
class BlueskySearchToggle
internal constructor(
    private val setting: BlueskySearchSetting,
    private val current: State<Boolean?>,
    private val flights: SingleFlight,
) {
    /** Whether sign-in on this device also searches Bluesky; null until read. */
    val on: Boolean?
        get() = current.value

    fun set(on: Boolean) {
        if (on == current.value) return
        flights.launch(KEY) { setting.set(on) }
    }

    private companion object {
        const val KEY = "blueskySearch"
    }
}

@Composable
internal fun rememberBlueskySearchToggle(setting: BlueskySearchSetting, flights: SingleFlight): BlueskySearchToggle {
    val current = remember(setting) { setting.enabled }.collectAsState(null)
    return remember(setting, flights) { BlueskySearchToggle(setting, current, flights) }
}
