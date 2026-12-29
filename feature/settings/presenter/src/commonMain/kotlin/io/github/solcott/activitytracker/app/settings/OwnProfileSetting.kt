package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.coroutines.runSuspendCatching

/**
 * One setting kept in the athlete's own profile record: read once on opening, and saved through the outbox as soon as it's chosen, one save
 * at a time under [key]. [current] is the saved value, so a failed save leaves it as it was.
 */
@Stable
internal class OwnProfileSetting<T : Any>(
    private val key: Any,
    private val flights: SingleFlight,
    private val onError: (UiError?) -> Unit,
) {
    /** Null while unknown: not read yet, or unreadable. */
    var current by mutableStateOf<T?>(null)
        private set

    val saving: Boolean
        get() = flights.isRunning(key)

    /** Reads the setting, or keeps what is known; false when it can't be read now. */
    suspend fun read(read: suspend () -> T): Boolean = runSuspendCatching { read() }.onSuccess { current = it }.isSuccess

    /** Saves [chosen] by [write], unless it's what holds already. */
    fun save(chosen: T, write: suspend () -> Unit) {
        if (chosen == current) return
        onError(null)
        flights.launchAction(key, UiError.Kind.SaveSettings, onError) {
            write()
            current = chosen
        }
    }
}
