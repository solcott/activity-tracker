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
    /**
     * Whether the athlete's repo holds a workout another app shared that isn't in the app yet (feed/formy-adoption): the Other apps card
     * then offers Bring in all. False until the PDS answers, and when it can't.
     */
    val offersBringInAll: Boolean = false,
    /**
     * Whether an activity here is deleted when the athlete deletes, in another app, that app's copy of it (feed/formy-adoption); null while
     * unknown. On when never set.
     */
    val followDeletes: Boolean? = null,
    val savingFollowDeletes: Boolean = false,
    /**
     * Whether the forms on this device remind the athlete of photos with no description (feed/photo-descriptions); on unless turned off.
     */
    val remindToDescribe: Boolean = true,
    /** Why some of these settings couldn't be read, which are then left out rather than shown off; Retry reads them again. */
    val readError: UiError? = null,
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

    /** Whether the sharing switch shows on: off until the setting is read. */
    val sharingShownOn: Boolean
        get() = shareWithOtherApps == true

    /** Whether the following-deletes switch shows on: on until it's read, as it is when never set. */
    val followDeletesShownOn: Boolean
        get() = followDeletes != false

    /** Whether following other apps' deletes can be turned on or off now, by the same rule as sharing. */
    val canChangeFollowDeletes: Boolean
        get() = canUseSharing && followDeletes != null && !savingFollowDeletes
}

sealed interface ActivityDefaultsEvent {
    data object Back : ActivityDefaultsEvent

    /** Reads the settings again after a failed read. */
    data object Retry : ActivityDefaultsEvent

    /** Shares the athlete's Public activities with other apps ([on]), or withdraws every record this app shared. */
    data class SharingChanged(val on: Boolean) : ActivityDefaultsEvent

    /** Deletes activities here when deleted in another app ([on]), or stops (feed/formy-adoption). */
    data class FollowDeletesChanged(val on: Boolean) : ActivityDefaultsEvent

    /** Turns the photo-description reminder on this device on or off (feed/photo-descriptions). */
    data class RemindToDescribeChanged(val on: Boolean) : ActivityDefaultsEvent

    /** Opens the batch import of every shared workout from other apps not in the app yet (feed/formy-adoption). */
    data object BringInAll : ActivityDefaultsEvent
}
