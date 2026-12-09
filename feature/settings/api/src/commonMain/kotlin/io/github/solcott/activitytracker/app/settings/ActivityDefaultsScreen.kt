package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.data.di.SessionScope

/** Who new activities and each detail category are shown to unless the athlete chooses otherwise: a page of Settings. */
@CircuitSerializable(SessionScope::class) data object ActivityDefaultsScreen : SettingsPage

@Immutable
data class ActivityDefaultsState(
    /** The defaults, whose pickers send to their own sink; null while they load. */
    val defaults: VisibilityFields?,
    val saving: Boolean,
    val error: UiError?,
    /** A change is queued and not sent yet (data/outbox): it shows already, and the note says it's waiting to upload. */
    val saveWaiting: Boolean = false,
    /**
     * Whether the athlete's Public activities are shared with other apps as for-my.space records (feed/formy-mirror); null while it's
     * unknown (not read yet, or unreadable).
     */
    val shareWithOtherApps: Boolean? = null,
    /** Whether this session can change it: false for one signed in before its `space:` grant listed the setting. */
    val canUseSharing: Boolean = true,
    val savingSharing: Boolean = false,
    val eventSink: (ActivityDefaultsEvent) -> Unit,
) : CircuitUiState {
    /** Whether the defaults can be changed now: loaded, a session that can choose, and no save running. */
    val canChange: Boolean
        get() = defaults?.canChoose == true && !saving

    /**
     * Whether sharing with other apps can be turned on or off now: a session that can use it, the setting read, and no save of it running.
     */
    val canChangeSharing: Boolean
        get() = canUseSharing && shareWithOtherApps != null && !savingSharing
}

sealed interface ActivityDefaultsEvent {
    data object Back : ActivityDefaultsEvent

    /** Shares the athlete's Public activities with other apps ([on]), or withdraws every record this app shared. */
    data class SharingChanged(val on: Boolean) : ActivityDefaultsEvent
}
